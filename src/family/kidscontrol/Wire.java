package family.kidscontrol;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

/** Small protobuf subset for Android TV Remote Service v2. */
final class Wire {
    static void number(OutputStream out,int v)throws IOException{
        while((v & ~127)!=0){out.write(128|(v&127));v>>>=7;}
        out.write(v);
    }
    static int number(InputStream in)throws IOException{
        int result=0;
        for(int shift=0;shift<35;shift+=7){
            int b=in.read();
            if(b<0)throw new EOFException();
            result|=(b&127)<<shift;
            if(b<128)return result;
        }
        throw new IOException("Invalid varint");
    }
    static byte[] message(Object... fields)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        for(int i=0;i<fields.length;i+=2){
            int tag=(int)fields[i]<<3;
            Object value=fields[i+1];
            if(value instanceof Integer){
                number(out,tag);
                number(out,(int)value);
            }else{
                byte[] bytes=value instanceof String ? ((String)value).getBytes(StandardCharsets.UTF_8):(byte[])value;
                number(out,tag|2);
                number(out,bytes.length);
                out.write(bytes);
            }
        }
        return out.toByteArray();
    }
    static byte[] read(InputStream in)throws IOException{
        int len=number(in);
        if(len<0 || len>262144)throw new IOException();
        byte[] bytes=new byte[len];
        new DataInputStream(in).readFully(bytes);
        return bytes;
    }
    static Map<Integer,Object> parse(byte[] bytes)throws IOException{
        InputStream in=new ByteArrayInputStream(bytes);
        Map<Integer,Object> result=new HashMap<>();
        while(in.available()>0){
            int tag=number(in);
            switch(tag&7){
                case 0: result.put(tag>>3,number(in));break;
                case 2: result.put(tag>>3,read(in));break;
                case 1: in.skip(8);break;
                case 5: in.skip(4);break;
                default: throw new IOException();
            }
        }
        return result;
    }
}
