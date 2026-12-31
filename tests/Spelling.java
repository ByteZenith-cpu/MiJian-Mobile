package fun.mijian.ime;
import java.io.*;
import java.util.*;
public class Spelling {
    public static void main(String[] args) throws Exception {
        MixedWords words = new MixedWords();
        words.load(new FileInputStream(args[0]));
        for (String code : new String[]{"cgong","chengong","chenggong","cg","zgr","zhongguoren","cenggong","nisi","fehua","nihao","chengg"}) {
            List<String> hits=words.find(code,true,true);
            System.out.println(code+" "+hits);
            if (code.endsWith("gong") && !hits.contains("成功")) throw new AssertionError(code);
        }
        if (!words.find("cgong",false,true).contains("成功") ||
            !words.find("chengong",false,true).contains("成功") ||
            !words.find("cgong",false,false).isEmpty()) throw new AssertionError();
    }
}
