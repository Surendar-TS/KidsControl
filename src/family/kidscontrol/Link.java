package family.kidscontrol;

import android.security.keystore.*;
import java.net.*;
import java.io.*;
import java.security.*;
import java.security.cert.*;
import java.util.*;
import javax.net.ssl.*;
import javax.security.auth.x500.X500Principal;
import org.json.JSONObject;

/** Device key never leaves Android Keystore. Initial connections require out-of-band verification. */
class Link extends X509ExtendedKeyManager {
    static final int PORT = 38461;
    private final String alias, algorithm;
    final X509Certificate cert;
    private final PrivateKey key;
    Link(boolean server) throws Exception {
        algorithm=server?"EC":"RSA";
        alias="kidscontrol-"+algorithm+"-v2";
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (!store.containsAlias(alias)) {
            KeyPairGenerator g = KeyPairGenerator.getInstance(algorithm,"AndroidKeyStore");
            // Android's TLS provider supplies the already-hashed handshake to the keystore.
            KeyGenParameterSpec.Builder builder=new KeyGenParameterSpec.Builder(alias,
                    server ? KeyProperties.PURPOSE_SIGN : KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_DECRYPT)
                    .setCertificateSubject(new X500Principal("CN=KidsControl"))
                    .setDigests(KeyProperties.DIGEST_NONE,"SHA-256","SHA-384","SHA-512");
            if(server)builder.setAlgorithmParameterSpec(new java.security.spec.ECGenParameterSpec("secp256r1"));
            else {
                // Android TV Remote Service mandates an RSA client identity.
                builder.setKeySize(2048)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1,KeyProperties.SIGNATURE_PADDING_RSA_PSS)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE);
            }
            g.initialize(builder.build());
            g.generateKeyPair();
        }
        cert = (X509Certificate)store.getCertificate(alias);
        key = (PrivateKey)store.getKey(alias,null);
    }
    public String[] getClientAliases(String t, Principal[] p){return new String[]{alias};}
    public String[] getServerAliases(String t, Principal[] p){return algorithm.equals(t) ? new String[]{alias}:null;}
    public String chooseClientAlias(String[] t, Principal[] p, Socket s){return alias;}
    public String chooseServerAlias(String t, Principal[] p, Socket s){return algorithm.equals(t)?alias:null;}
    public String chooseEngineServerAlias(String t,Principal[] p, SSLEngine e){return chooseServerAlias(t,p,null);}
    public String chooseEngineClientAlias(String[] t,Principal[] p, SSLEngine e){return alias;}
    public X509Certificate[] getCertificateChain(String a){return new X509Certificate[]{cert};}
    public PrivateKey getPrivateKey(String a){return key;}

    static String hex(byte[] bytes){
        StringBuilder b = new StringBuilder();
        for(byte v:bytes) b.append(String.format(Locale.US,"%02X",v & 255));
        return b.toString();
    }
    static String fingerprint(java.security.cert.Certificate c) throws Exception {
        return hex(MessageDigest.getInstance("SHA-256").digest(c.getEncoded()));
    }
    SSLContext context(String pin) throws Exception {
        SSLContext ctx=SSLContext.getInstance("TLS");
        ctx.init(new KeyManager[]{this},new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] c,String a)throws CertificateException{
                throw new CertificateException();
            }
            public void checkServerTrusted(X509Certificate[] c,String a)throws CertificateException{
                try {
                    // null is reserved for the unauthenticated identity probe and Google TV PIN exchange.
                    if(pin!=null && !pin.equals(fingerprint(c[0]))) throw new CertificateException("TV identity changed");
                } catch(Exception e){throw new CertificateException(e);}
            }
        }},null);
        return ctx;
    }
    SSLSocket connect(String ip,int port,String pin)throws Exception {
        if(!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}") || !InetAddress.getByName(ip).isSiteLocalAddress())
            throw new IOException("Use a private IPv4 address");
        SSLSocket s=(SSLSocket)context(pin).getSocketFactory().createSocket();
        try {
            s.connect(new InetSocketAddress(ip,port),2800);
            s.setSoTimeout(5000);
            s.startHandshake();
            return s;
        }catch(Exception e){s.close();throw e;}
    }
    static void send(Socket s,JSONObject data)throws IOException {
        byte[] bytes=data.toString().getBytes("UTF-8");
        DataOutputStream out=new DataOutputStream(s.getOutputStream());
        out.writeInt(bytes.length);
        out.write(bytes);
        out.flush();
    }
    static JSONObject receive(Socket s,int max)throws Exception {
        DataInputStream in=new DataInputStream(s.getInputStream());
        int n=in.readInt();
        if(n<2 || n>max) throw new IOException();
        byte[] b=new byte[n];
        in.readFully(b);
        return new JSONObject(new String(b,"UTF-8"));
    }
}
