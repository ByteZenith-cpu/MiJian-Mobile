package fun.mijian.ime;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class LocalInput {
    private static CustomWords load(String text) throws IOException {
        return CustomWords.read(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }
    public static void main(String[] args) throws Exception {
        CustomWords words=load("\ufeffZXY\t张小艺\r\nzxy 张小艺\n张小雨 zxy\nabc Hello world");
        assert words.size()==3 && words.find("zxy").get(0).equals("张小艺");
        assert words.search("小").size()==2 && words.search("ZXY").size()==2;
        assert words.merge(load(words.text())).size()==3;
        String first=CustomWords.entry("zxy","张小艺");
        CustomWords edited=words.change(first,CustomWords.entry("xy","小艺"));
        assert edited.find("xy").get(0).equals("小艺");
        assert edited.change("xy\t小艺",null).find("xy").isEmpty();
        assert words.find("abc").contains("Hello world");
        try { load("zxy 张小艺\ninvalid"); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
        try { CustomWords.read(new ByteArrayInputStream(new byte[]{(byte)255})); throw new AssertionError(); }
        catch (IOException expected) {}
        assert LetterCheck.EMPTY.equals(LetterCheck.error(""));
        assert LetterCheck.PLAIN.equals(LetterCheck.error("普通文字"));
        assert LetterCheck.VERSION.equals(LetterCheck.error("MJA2.abcd"));
        assert LetterCheck.FORMAT.equals(LetterCheck.error("MJA1.%%%"));
        assert LetterCheck.FORMAT.equals(LetterCheck.error("MJA1.YQ=="));
        assert LetterCheck.same(5,"a",5,"a",1);
        assert !LetterCheck.same(5,"a",6,"a",1);
        assert !LetterCheck.same(5,"a",5,"b",1);
        assert !LetterCheck.same(5,"a",5,"a",2);
        assert !LetterCheck.same(0,"a",0,"a",1);
        byte[] seed=new byte[32]; new java.security.SecureRandom().nextBytes(seed);
        Mail recipient=new Mail(seed);
        String token=recipient.send("虚构测试",recipient.mine());
        assert LetterCheck.error(token)==null && recipient.read(token)[1].equals("虚构测试");
        new java.security.SecureRandom().nextBytes(seed);
        Mail other=new Mail(seed);
        try { other.read(token); throw new AssertionError(); } catch (Exception expected) {}
        System.out.println("dictionary, UTF-8, clipboard guards, MJA1 recipient checks OK");
    }
}
