package family.kidscontrol;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.webkit.*;
import java.util.concurrent.*;
import java.security.SecureRandom;
import javax.net.ssl.SSLSocket;
import org.json.*;

public class Main extends Activity {
    private WebView web;
    private boolean tv;
    private SharedPreferences prefs;
    private final ExecutorService calls=Executors.newSingleThreadExecutor();
    private Link link;
    private Remote remote;
    private String candidate, address;

    @SuppressLint("SetJavaScriptEnabled")
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        tv=getPackageName().endsWith(".tv");
        prefs=getSharedPreferences("devices",0);
        if(tv)Hub.get(this);
        web=new WebView(this);
        web.setBackgroundColor(Color.parseColor(tv?"#12123a":"#f6f6fc"));
        if(tv)getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            web.setOnApplyWindowInsetsListener((v,insets)->{
                v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
                return insets.consumeSystemWindowInsets();
            });
        }
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setAllowContentAccess(false);
        s.setAllowFileAccess(false);
        s.setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
        });
        web.addJavascriptInterface(new Bridge(),"Device");
        setContentView(web);
        web.loadUrl("file:///android_asset/"+(tv?"tv":"phone")+".html");
        web.requestFocus();
    }
    @Override protected void onResume(){
        super.onResume();
        if(tv){
            Hub hub=Hub.get(this);
            hub.visible=true;
            hub.refresh();
            hub.foreground("");
            getWindow().getDecorView().setSystemUiVisibility(5894);
        }
        web.onResume();
        web.evaluateJavascript("window.wake && wake()",null);
    }
    @Override protected void onPause(){
        if(tv)Hub.get(this).visible=false;
        web.onPause();
        super.onPause();
    }
    @Override public void onBackPressed(){
        web.evaluateJavascript("window.back && back()",r->{if(!"true".equals(r))moveTaskToBack(true);});
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(tv){
            String key=null;
            switch(event.getKeyCode()){
                case KeyEvent.KEYCODE_DPAD_UP:key="Up";break;
                case KeyEvent.KEYCODE_DPAD_DOWN:key="Down";break;
                case KeyEvent.KEYCODE_DPAD_LEFT:key="Left";break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:key="Right";break;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:key="Enter";break;
            }
            if(key!=null){
                if(event.getAction()==KeyEvent.ACTION_DOWN)
                    web.evaluateJavascript("window.nav && nav('"+key+"')",null);
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }
    @Override protected void onDestroy(){
        calls.execute(()->{if(remote!=null)remote.close();});
        calls.shutdown();
        web.destroy();
        super.onDestroy();
    }

    public class Bridge {
        @JavascriptInterface public void call(int id,String request){
            Runnable action=()->{
                String answer;
                try{
                    JSONObject q=new JSONObject(request);
                    if(tv && "settings".equals(q.optString("op"))){
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                        answer="{}";
                    }else answer=(tv?Hub.get(Main.this).command(q,true):phone(q)).toString();
                }catch(Exception ex){
                    answer=tv?"{\"error\":\"Could not open this on your TV.\"}":
                        "{\"error\":\"No response. Check the TV, pairing and home Wi-Fi.\"}";
                }
                final String script="receive("+id+","+answer+")";
                runOnUiThread(()->{if(!isDestroyed())web.evaluateJavascript(script,null);});
            };
            if(tv)runOnUiThread(action);else calls.execute(action);
        }
    }
    private JSONObject phone(JSONObject q)throws Exception{
        String op=q.getString("op"),ip=prefs.getString("ip",""),pin=prefs.getString("pin","");
        if(op.equals("info"))return new JSONObject().put("ip",ip).put("remote",prefs.contains("remote"));
        if(link==null){link=new Link(false);remote=new Remote(link);}
        if(op.equals("probe")){
            address=q.getString("ip");
            candidate=null;
            try(SSLSocket s=link.connect(address,Link.PORT,null)){
                candidate=Link.fingerprint(s.getSession().getPeerCertificates()[0]);
                return new JSONObject().put("fingerprint",candidate.substring(0,16));
            }
        }
        if(op.equals("remoteBegin") || op.equals("remoteFinish") || op.equals("key")){
            try{
                if(op.equals("remoteBegin"))remote.begin(ip);
                else if(op.equals("remoteFinish")){
                    String peer=remote.finish(q.getString("code"));
                    prefs.edit().putString("remote",peer).apply();
                }else remote.press(ip,prefs.getString("remote",""),q.getInt("key"));
                return new JSONObject().put("remote",prefs.contains("remote"));
            }catch(Exception e){
                remote.close();
                return Hub.fail("Remote unavailable. Check Android TV Remote Service and pair again.");
            }
        }
        String token=prefs.getString("token","");
        if(op.equals("pair")){
            if(candidate==null)return Hub.fail("Check the TV identity first.");
            pin=candidate;
            ip=address;
            byte[] bytes=new byte[32];
            new SecureRandom().nextBytes(bytes);
            token=Link.hex(bytes);
            prefs.edit().putString("pending",token).putString("pendingPin",pin).putString("pendingIp",ip).apply();
        }
        if(op.equals("recover")){
            pin=prefs.getString("pendingPin","");
            ip=prefs.getString("pendingIp","");
            token=prefs.getString("pending","");
            q.put("op","state");
        }
        if(op.equals("move")){
            ip=q.getString("ip");
            q.put("op","state");
            remote.close();
        }
        try(SSLSocket s=link.connect(ip,Link.PORT,pin)){
            Link.send(s,q.put("token",token));
            JSONObject data=Link.receive(s,8388608);
            if(!data.has("error")){
                if(op.equals("pair") || op.equals("recover") || op.equals("move"))
                    prefs.edit().putString("ip",ip).putString("pin",pin).putString("token",token)
                        .remove("pending").remove("pendingPin").remove("pendingIp").apply();
                if(op.equals("unpair")){
                    remote.close();
                    prefs.edit().clear().apply();
                }
            }
            return data;
        }
    }
}
