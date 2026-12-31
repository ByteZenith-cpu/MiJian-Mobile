package fun.mijian.ime;

import java.io.*;

public class English {
    public static void main(String[] args) throws Exception {
        EnglishWords dict=new EnglishWords();
        dict.load(new FileInputStream(args[0]));
        EnglishInput input=new EnglishInput();
        for (char c='a';c<='z';c++) assert !dict.complete(""+c).isEmpty();
        input.letter('h');
        assert input.choices(dict,true).get(0).equals("hello");
        input.letter('e');
        assert input.select("hello").equals("llo ");
        assert input.choices(dict,false).contains("I");
        assert input.choices(dict,true).contains("world");
        assert input.select("world").equals("world ");
        input.clear();
        for (char c:"thank".toCharArray()) input.letter(c);
        input.space();
        assert input.choices(dict,true).contains("you");
        assert input.select("you").equals("you ");
        input.erase();
        assert input.choices(dict,false).contains("you");
        assert input.select("you").equals(" ");
        assert !input.space();
        input.letter('h');
        assert input.select("hello").equals("ello ");
        input.clear();
        assert input.choices(dict,true).contains("hello");
        assert input.select("I").equals("I ");
        assert input.select("am").equals("am ");
        input.clear();
        input.letter('x');
        input.erase();
        assert input.choices(dict,false).contains("you");
        assert dict.complete("H").contains("Hello");
        assert dict.complete("HE").contains("HELLO");
        System.out.println("English OK");
    }
}
