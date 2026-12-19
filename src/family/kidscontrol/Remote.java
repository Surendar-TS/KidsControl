package family.kidscontrol;

import java.io.*;
import java.util.*;
import java.security.MessageDigest;
import java.security.interfaces.RSAPublicKey;
import javax.net.ssl.SSLSocket;
import static family.kidscontrol.Wire.*;

/** Optional second pairing, directly with Google's TV remote service. */
class Remote {
    private SSLSocket pair, control;
    private volatile boolean ready;
    private final Link link;
    Remote(Link link){this.link=link;}

    private static void write(SSLSocket socket,byte[] data)throws IOException{
        OutputStream out=socket.getOutputStream();
        number(out,data.length);
        out.write(data);
        out.flush();
    }
    private void exchange(int field,byte[] body,int expected)throws Exception{
        write(pair,message(1,2,2,200,field,body));
        Map<Integer,Object> response=parse(read(pair.getInputStream()));
        if(!Integer.valueOf(200).equals(response.get(2)) || !response.containsKey(expected))
            throw new IOException("Pairing failed");
    }
    void begin(String ip)throws Exception{
        close();
        pair=link.connect(ip,6467,null);
        exchange(10,message(1,"atvremote",2,"KidsControl"),11);
        byte[] encoding=message(1,3,2,6);
        exchange(20,message(1,encoding,3,1),20);
        exchange(30,message(1,encoding,2,1),31);
    }
    String finish(String code)throws Exception{
        if(pair==null || !code.matches("[A-Fa-f0-9]{6}"))throw new IOException();
        java.security.cert.Certificate peer=pair.getSession().getPeerCertificates()[0];
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        for(java.security.cert.Certificate cert:new java.security.cert.Certificate[]{link.cert,peer}){
            RSAPublicKey pub=(RSAPublicKey)cert.getPublicKey();
            for(byte[] b:new byte[][]{pub.getModulus().toByteArray(),pub.getPublicExponent().toByteArray()}){
                int start=b[0]==0?1:0;
                digest.update(b,start,b.length-start);
            }
        }
        digest.update((byte)Integer.parseInt(code.substring(2,4),16));
        digest.update((byte)Integer.parseInt(code.substring(4),16));
        byte[] secret=digest.digest();
        if((secret[0]&255)!=Integer.parseInt(code.substring(0,2),16))throw new IOException();
        exchange(40,message(1,secret),41);
        pair.close();
        pair=null;
        return Link.fingerprint(peer);
    }
    private void respond(SSLSocket s,Map<Integer,Object> frame)throws Exception{
        if(frame.containsKey(8)){
            Object value=parse((byte[])frame.get(8)).getOrDefault(1,0);
            write(s,message(9,message(1,value)));
        }
        if(frame.containsKey(3)) throw new IOException();
    }
    private void open(String ip,String pin)throws Exception{
        SSLSocket s=link.connect(ip,6466,pin);
        control=s;
        int features=99; // ping, key, power and volume
        for(int i=0;i<30;i++){
            Map<Integer,Object> frame=parse(read(s.getInputStream()));
            if(frame.containsKey(1)){
                features&=(int)parse((byte[])frame.get(1)).get(1);
                write(s,message(1,message(1,features,2,message(3,1,4,"1",5,"atvremote",6,"1.0.0"))));
            }else if(frame.containsKey(2)){
                write(s,message(2,message(1,features)));
            }else if(frame.containsKey(40)){
                ready=true;
                s.setSoTimeout(45000);
                new Thread(()->{
                    try{
                        while(!s.isClosed()){
                            Map<Integer,Object> m=parse(read(s.getInputStream()));
                            synchronized(s){respond(s,m);}
                        }
                    }catch(Exception ignored){}finally{
                        synchronized(Remote.this){if(control==s)close();}
                    }
                }).start();
                return;
            }else respond(s,frame);
        }
        throw new IOException();
    }
    synchronized void press(String ip,String pin,int code)throws Exception{
        try{
            if(!ready)open(ip,pin);
            synchronized(control){write(control,message(10,message(1,code,2,3)));}
        }catch(Exception e){close();throw e;}
    }
    synchronized void close(){
        ready=false;
        for(SSLSocket s:new SSLSocket[]{control,pair})
            if(s!=null)try{s.close();}catch(IOException ignored){}
        pair=control=null;
    }
}
