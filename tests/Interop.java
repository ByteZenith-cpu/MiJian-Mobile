package fun.mijian.ime;
import java.util.Base64;
public class Interop {
    public static void main(String[] args) throws Exception {
        Mail me = new Mail(Base64.getDecoder().decode(args[0]));
        String[] result = me.read(args[1]);
        if (!result[1].equals("电脑发给手机🙂")) throw new AssertionError();
        System.out.println(me.send("手机回复电脑📩",result[0]));
    }
}
