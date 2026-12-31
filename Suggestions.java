package fun.mijian.ime;

import java.io.*;
import java.util.*;

// Immutable after preparation. No editor or session history.
final class Suggestions {
    private final Map<String,List<String>> table = new HashMap<>();
    void load(InputStream in) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in,"UTF-8"))) {
            String line;
            while ((line=reader.readLine())!=null) {
                String[] fields=line.split("\t");
                table.put(fields[0],Arrays.asList(fields).subList(1,fields.length));
            }
        }
    }
    List<String> idle(String selected,boolean predict) {
        List<String> words=predict ? next(selected) : Collections.emptyList();
        return words.isEmpty() ? Arrays.asList("我","你","的","是","不","了","在","有","他","好","这","就","也","都","吗","要") : words;
    }
    List<String> next(String selected) {
        if (selected==null || selected.isEmpty()) return Collections.emptyList();
        return table.getOrDefault("+"+selected.substring(selected.offsetByCodePoints(selected.length(),-1)),Collections.emptyList());
    }
    static String remaining(String raw,String preedit) {
        if (preedit==null || preedit.isEmpty() || !Character.isIdeographic(preedit.codePointAt(0))) return null;
        int count=0;
        for (int i=preedit.length()-1;i>=0;i--) {
            char c=preedit.charAt(i);
            if (c==' ' || c==39) continue;
            if ((c>='a' && c<='z') || c=='ü') count++;
            else break;
        }
        if (count==0 || count>=raw.length()) return null;
        String suffix=raw.substring(raw.length()-count);
        return suffix.matches("[a-z]+") ? suffix : null;
    }
    List<String> completion(String code) {
        return table.getOrDefault("~"+code,Collections.emptyList());
    }
    Set<String> merge(String[] data,List<String> hints,List<String> mixed,boolean full) {
        Set<String> result=new LinkedHashSet<>();
        if (full) result.addAll(table.getOrDefault("="+data[1],Collections.emptyList()));
        result.addAll(hints);
        if (data.length>2 && data[2].length()>1 && !mixed.contains(data[2])) result.add(data[2]);
        result.addAll(mixed);
        for (int i=2;i<data.length;i++) result.add(data[i]);
        return result;
    }
}
