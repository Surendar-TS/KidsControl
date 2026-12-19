package family.kidscontrol;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.os.*;
import android.view.KeyEvent;
import android.util.Base64;
import java.net.*;
import java.io.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.security.SecureRandom;
import org.json.*;

/** TV state and command processing stay on the main thread, including accessibility callbacks. */
final class Hub {
    private static Hub instance;
    static Hub get(Context c){
        if(instance==null)instance=new Hub(c.getApplicationContext());
        return instance;
    }
    private final Context app;
    private final SharedPreferences prefs;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Rules rules=new Rules();
    private final Map<String,String> names=new LinkedHashMap<>();
    private final Set<String> allowed;
    private final SecureRandom random=new SecureRandom();
    private final PowerManager power;
    private String homePackage="";
    private String current="",code="",mode,owner;
    private volatile String fingerprint="",error="";
    private long expires, saved, lastReturn, lastScan;
    private int failures;
    private boolean requested;
    Guard guard;
    boolean visible;
    private int start,end,limit;
    private Hub(Context context){
        app=context;
        power=app.getSystemService(PowerManager.class);
        prefs=app.getSharedPreferences("family",0);
        owner=prefs.getString("owner","");
        mode=prefs.getString("mode","off");
        allowed=new HashSet<>(prefs.getStringSet("allowed",Collections.emptySet()));
        rules.day=prefs.getString("day","");
        rules.used=prefs.getLong("used",0);
        rules.bonus=prefs.getInt("bonus",0);
        refresh();
        rotate();
        main.post(new Runnable(){
            public void run(){
                tick();
                main.postDelayed(this,1000);
            }
        });
        new Thread(this::serve).start();
    }
    private void rotate(){
        code=String.format(Locale.US,"%06d",random.nextInt(1000000));
        expires=SystemClock.elapsedRealtime()+300000;
        failures=0;
    }
    void refresh(){
        PackageManager pm=app.getPackageManager();
        ResolveInfo home=pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0);
        if(home!=null)homePackage=home.activityInfo.packageName;
        names.clear();
        for(String cat:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}){
            for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat),0)){
                String id=r.activityInfo.packageName;
                if(r.activityInfo.exported && !id.equals(app.getPackageName()) && !id.equals(homePackage) &&
                    !id.equals("com.android.settings") && !id.equals("com.android.tv.settings") &&
                    !id.equals("com.android.systemui"))
                    names.put(id,r.loadLabel(pm).toString());
            }
        }
        lastScan=SystemClock.elapsedRealtime();
    }
    private String icon(String id){
        try{
            Drawable d=app.getPackageManager().getApplicationIcon(id);
            Bitmap b=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);
            d.setBounds(0,0,80,80);
            d.draw(new Canvas(b));
            ByteArrayOutputStream buf=new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.PNG,100,buf);
            b.recycle();
            return Base64.encodeToString(buf.toByteArray(),Base64.NO_WRAP);
        }catch(Exception e){return "";}
    }
    void foreground(String id){
        if(!names.containsKey(id) && !id.equals(app.getPackageName()) && !id.isEmpty()){
            // System overlays (volume, keyboard, notifications) must not stop the clock.
            if(homePackage.equals(id) || id.contains(".settings"))id="";
            else if(app.getPackageManager().getLeanbackLaunchIntentForPackage(id)!=null ||
                    app.getPackageManager().getLaunchIntentForPackage(id)!=null)refresh();
            else return;
        }
        current=names.containsKey(id)?id:"";
        tick();
    }
    private String reason="";
    private void tick(){
        long elapsed=SystemClock.elapsedRealtime();
        LocalDateTime now=LocalDateTime.now();
        String prefix=now.getDayOfWeek().getValue()>5?"we":"wd";
        start=prefs.getInt(prefix+"start",420);
        end=prefs.getInt(prefix+"end",1200);
        limit=prefs.getInt(prefix+"limit",60);
        boolean watching=!current.isEmpty() && !mode.equals("off") && power.isInteractive();
        boolean old=rules.counting;
        String day=now.toLocalDate().toString();
        if(!day.equals(rules.day))requested=false;
        rules.tick(day,elapsed,watching);
        reason=rules.reason(mode,now.getHour()*60+now.getMinute(),start,end,limit);
        if(old!=watching || elapsed-saved>=10000)saveClock();
        if(watching && (!reason.isEmpty() || !allowed.contains(current)) && elapsed-lastReturn>2000){
            lastReturn=elapsed;
            returnHome();
        }
        if(elapsed>expires)rotate();
    }
    private void saveClock(){
        prefs.edit().putLong("used",rules.used).putString("day",rules.day)
            .putInt("bonus",rules.bonus).apply();
        saved=SystemClock.elapsedRealtime();
    }
    private void returnHome(){
        AudioManager audio=app.getSystemService(AudioManager.class);
        for(int action:new int[]{KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP})
            audio.dispatchMediaKeyEvent(new KeyEvent(action,KeyEvent.KEYCODE_MEDIA_PAUSE));
        show(new Intent(app,Main.class));
    }
    private void show(Intent i){
        Context c=guard==null?app:guard;
        c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }
    private static String ip(){
        try{
            for(NetworkInterface ni:Collections.list(NetworkInterface.getNetworkInterfaces()))
                for(InetAddress a:Collections.list(ni.getInetAddresses()))
                    if(a instanceof Inet4Address && a.isSiteLocalAddress())return a.getHostAddress();
        }catch(Exception ignored){}
        return "";
    }
    private JSONObject schedule(String p)throws Exception{
        return new JSONObject().put("start",prefs.getInt(p+"start",420)).put("end",prefs.getInt(p+"end",1200))
            .put("limit",prefs.getInt(p+"limit",60));
    }
    private void schedule(SharedPreferences.Editor e,String p,JSONObject v)throws Exception{
        int a=v.getInt("start"),b=v.getInt("end"),l=v.getInt("limit");
        if(a<0 || b>1440 || a>=b || l<0 || l>1440)throw new IllegalArgumentException();
        e.putInt(p+"start",a).putInt(p+"end",b).putInt(p+"limit",l);
    }
    private JSONObject state(boolean local,boolean icons)throws Exception{
        tick();
        JSONObject data=new JSONObject().put("paired",!owner.isEmpty()).put("guard",guard!=null)
            .put("mode",mode).put("reason",reason).put("used",rules.used).put("left",rules.left(limit))
            .put("limit",limit).put("bonus",rules.bonus).put("start",start).put("end",end)
            .put("wd",schedule("wd")).put("we",schedule("we")).put("requested",requested)
            .put("watching",power.isInteractive()?names.getOrDefault(current,""):"");
        if(local){
            data.put("ip",ip()).put("fingerprint",fingerprint).put("problem",error);
            if(owner.isEmpty())data.put("code",code);
        }
        JSONArray apps=new JSONArray();
        for(String id:names.keySet()){
            if(local && !allowed.contains(id))continue;
            JSONObject item=new JSONObject().put("name",names.get(id)).put("id",id).put("allow",allowed.contains(id));
            if(icons)item.put("icon",icon(id));
            apps.put(item);
        }
        return data.put("apps",apps);
    }
    static JSONObject fail(String msg)throws JSONException{return new JSONObject().put("error",msg);}
    JSONObject command(JSONObject q,boolean local)throws Exception{
        String op=q.getString("op");
        tick();
        if(!local){
            if(op.equals("pair") && visible && owner.isEmpty()){
                if(!code.equals(q.optString("code"))){
                    if(++failures>=5)rotate();
                    return fail("Check the latest six digits on the TV.");
                }
                owner=q.getString("token");
                if(!owner.matches("[A-F0-9]{64}")){owner="";return fail("Invalid phone identity");}
                prefs.edit().putString("owner",owner).apply();
            }
            if(owner.isEmpty() || !owner.equals(q.optString("token")))return fail("Pair this phone from the TV setup screen.");
        }else if(!Arrays.asList("state","open","request").contains(op))return fail("Phone only");
        switch(op){
            case "mode":
                String next=q.getString("value");
                if(!Arrays.asList("off","kids","paused").contains(next))return fail("Unknown mode");
                mode=next;
                prefs.edit().putString("mode",mode).apply();
                if(next.equals("paused")){
                    lastReturn=SystemClock.elapsedRealtime();
                    returnHome();
                }
                break;
            case "allow":
                String id=q.getString("id");
                if(!names.containsKey(id))return fail("Refresh the app list.");
                if(q.getBoolean("value"))allowed.add(id);else allowed.remove(id);
                prefs.edit().putStringSet("allowed",new HashSet<>(allowed)).apply();
                break;
            case "schedule":
                SharedPreferences.Editor e=prefs.edit();
                try{
                    for(String p:new String[]{"wd","we"})schedule(e,p,q.getJSONObject(p));
                }catch(JSONException | IllegalArgumentException invalid){
                    return fail("Use a valid start time, bedtime and daily limit.");
                }
                e.apply();
                break;
            case "bonus":
                int minutes=q.getInt("minutes");
                if(minutes<=0 || minutes>120)return fail("Choose 1–120 minutes.");
                rules.bonus=Math.min(1440,rules.bonus+minutes);
                requested=false;
                saveClock();
                break;
            case "request": requested=true;break;
            case "dismiss": requested=false;break;
            case "home": returnHome();break;
            case "open":
                String target=q.getString("id");
                if(!allowed.contains(target) || !names.containsKey(target))return fail("Allow this app first.");
                if(!reason.isEmpty())return fail(reason);
                PackageManager pm=app.getPackageManager();
                Intent launch=pm.getLeanbackLaunchIntentForPackage(target);
                if(launch==null)launch=pm.getLaunchIntentForPackage(target);
                if(launch==null)return fail("App unavailable.");
                show(launch);
                break;
            case "unpair":
                owner="";
                mode="off";
                prefs.edit().remove("owner").putString("mode",mode).apply();
                requested=false;
                rotate();
                break;
        }
        if(q.optBoolean("icons") || SystemClock.elapsedRealtime()-lastScan>120000)refresh();
        return state(local,q.optBoolean("icons"));
    }
    private void serve(){
        ThreadPoolExecutor clients=new ThreadPoolExecutor(2,4,30,TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(4));
        while(true){
            try{
                Link link=new Link(true);
                fingerprint=Link.fingerprint(link.cert).substring(0,16);
                try(ServerSocket server=link.context("").getServerSocketFactory().createServerSocket(Link.PORT)){
                    error="";
                    while(true){
                        Socket socket=server.accept();
                        try{clients.execute(()->handle(socket));}
                        catch(RejectedExecutionException busy){socket.close();}
                    }
                }
            }catch(Exception e){
                error="Connection unavailable. Retrying…";
                android.util.Log.w("KidsControl","Server unavailable",e);
                SystemClock.sleep(5000);
            }
        }
    }
    private void handle(Socket socket){
        try(Socket s=socket){
            if(!s.getInetAddress().isSiteLocalAddress())return;
            s.setSoTimeout(5000);
            JSONObject q=Link.receive(s,4096);
            FutureTask<JSONObject> result=new FutureTask<>(()->command(q,false));
            main.post(result);
            Link.send(s,result.get(6,TimeUnit.SECONDS));
        }catch(Exception ignored){/* bad request, disconnected or identity-only probe */}
    }
}
