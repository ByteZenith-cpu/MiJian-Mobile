package fun.mijian.ime;

import java.io.*;
import java.util.*;

public class Candidates {
    public static void main(String[] args) throws Exception {
        Suggestions s=new Suggestions();
        s.load(new FileInputStream(args[0]+"/suggest.tsv"));
        if (!"ha".equals(Suggestions.remaining("niha","你ha")) ||
            !"haoma".equals(Suggestions.remaining("nihaoma","你 hao ma")) ||
            Suggestions.remaining("niha","ni ha")!=null ||
            !s.completion("niha").contains("你好") || !s.completion("nihao").isEmpty())
            throw new AssertionError("partial selection");
        MixedWords m=new MixedWords();
        m.load(new FileInputStream(args[0]+"/mixed.tsv"));
        for (String pair : new String[]{"ni 你","hao 好","nihao 你好","cg 成功","cgong 成功","zgr 中国人","chengong 成功"}) {
            String code=pair.split(" ")[0];
            List<String> mixed=m.find(code,false,true);
            List<String> result=new ArrayList<>(s.merge(new String[]{null,code,"泥","逆"},Collections.emptyList(),mixed,true));
            System.out.println(code+" "+result);
            if (!result.get(0).equals(pair.split(" ")[1]) || !result.containsAll(mixed) || !result.contains("逆")) throw new AssertionError(code);
        }
        if (!s.idle(null,true).subList(0,4).equals(Arrays.asList("我","你","的","是")) ||
            !s.idle("你",false).equals(s.idle(null,true)) ||
            !s.idle("你",true).get(0).equals("好")) throw new AssertionError();
        if (!s.next("你").subList(0,3).equals(Arrays.asList("好","们","的")) ||
            !s.next("你好").contains("的") || !s.next(null).isEmpty()) throw new AssertionError();
        if (!s.merge(new String[]{null,"ni","泥"},Collections.emptyList(),Collections.emptyList(),false)
              .equals(Collections.singleton("泥"))) throw new AssertionError();
    }
}
