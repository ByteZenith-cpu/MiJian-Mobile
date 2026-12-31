package fun.mijian.ime;
import java.util.Base64;
public class Interop {
    public static void main(String[] args) throws Exception {
        Mail me = new Mail(Base64.getDecoder().decode(args[0]));
        String[] result = me.read(args[1]);
        if (!result[1].equals("电脑发给手机🙂")) throw new AssertionError();
        String longText=String.join("",java.util.Collections.nCopies(746,"信\n"))+"ok";
        String token=me.send(longText,me.mine());
        if (!me.read(token)[1].equals(longText)) throw new AssertionError("long letter");
        boolean rejected=false;
        try { me.read(token.substring(0,token.length()-8)); }
        catch (Exception expected) { rejected=true; }
        if (!rejected) throw new AssertionError("truncated letter");
        System.out.println(me.send("手机回复电脑📩",result[0]));
    }
}
