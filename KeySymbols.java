package fun.mijian.ime;

final class KeySymbols {
    static String forKey(String key,boolean chinese) {
        if (key.length()!=1) return null;
        int i="qwertyuiopasdfghjklzxcvbnm".indexOf(Character.toLowerCase(key.charAt(0)));
        if (i<0) return null;
        String symbols=chinese ? "1234567890@#￥%&-+（）！？’：；、～" : "1234567890@#$%&-+()!?':;/~";
        return String.valueOf(symbols.charAt(i));
    }
}
