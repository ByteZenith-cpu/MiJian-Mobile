package fun.mijian.ime;

import java.util.Base64;

final class LetterCheck {
    static final String EMPTY="剪贴板为空，请先复制密信";
    static final String PLAIN="剪贴板内容不是密笺密文，请复制完整的 MJA1. 消息";
    static final String FORMAT="密文格式错误或内容不完整，请重新复制";
    static final String VERSION="暂不支持此密信版本，请检查更新";
    static final String FAILED="无法解密，请确认密信发给本机且内容未被修改";

    static String error(String text) {
        if (text==null || text.isEmpty()) return EMPTY;
        if (!text.startsWith("MJA")) return PLAIN;
        if (text.length()>4096) return FORMAT;
        if (!text.startsWith("MJA1.")) {
            int dot=text.indexOf('.');
            return dot>3 && text.substring(3,dot).matches("[0-9]+") ? VERSION : FORMAT;
        }
        try {
            if (Base64.getDecoder().decode(text.substring(5)).length<81) return FORMAT;
            return null;
        } catch (IllegalArgumentException bad) { return FORMAT; }
    }

    static boolean same(long stamp,String text,long currentStamp,String current,int count) {
        return count==1 && stamp>0 && stamp==currentStamp && text!=null && text.equals(current);
    }
}
