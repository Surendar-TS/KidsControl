package family.kidscontrol;
import java.io.*;
import java.util.Arrays;

public class Checks {
    public static void main(String[] args) throws Exception {
        Rules r=new Rules();
        r.tick("Mon",0,true);
        r.tick("Mon",60000,false);
        r.tick("Mon",300000,true);
        assert r.used==60000;
        assert r.left(1)==0;
        assert r.reason("kids",420,420,1200,1).equals("Time’s up");
        r.bonus=15;
        assert r.left(1)==900000;
        assert r.reason("kids",420,420,1200,1).isEmpty();
        assert r.reason("kids",419,420,1200,1).equals("Before viewing hours");
        assert r.reason("kids",1200,420,1200,1).equals("Bedtime");
        assert r.reason("paused",500,420,1200,1).equals("Paused by parent");
        assert r.reason("off",1300,420,1200,1).isEmpty();
        r.tick("Tue",400000,true);
        assert r.bonus==0 && r.used==0;
        r.tick("Tue",430000,false);
        assert r.used==30000;

        byte[] chUp=Wire.message(10,Wire.message(1,166,2,3));
        assert Arrays.equals(chUp,new byte[]{82,5,8,(byte)166,1,16,3});
        assert Wire.parse((byte[])Wire.parse(chUp).get(10)).get(1).equals(166);
        assert Wire.parse(new byte[]{(byte)194,2,2,8,1}).containsKey(40);
        try {
            Wire.read(new ByteArrayInputStream(new byte[]{(byte)255,(byte)255,127}));
            throw new AssertionError("Oversized frame accepted");
        }catch(IOException expected){}
        try {
            Wire.parse(new byte[]{82,5,8});
            throw new AssertionError("Short frame accepted");
        }catch(EOFException expected){}
        System.out.println("Rules and remote framing checks passed");
    }
}
