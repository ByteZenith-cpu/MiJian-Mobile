package fun.mijian.ime;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class CustomWords {
    private static final int MAX=5000;
    private final LinkedHashSet<String> rows=new LinkedHashSet<>();
    private final Map<String,List<String>> index=new HashMap<>();
    static String entry(String code,String word) {
        code=code.trim().toLowerCase(Locale.ROOT);
        word=word.trim();
        if (!code.matches("[a-z]{1,48}")) throw new IllegalArgumentException("编码须为 1–48 个英文字母");
        if (word.isEmpty() || word.codePointCount(0,word.length())>64 ||
            word.codePoints().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("词条须为 1–64 个字符，不能含控制符");
        return code+"\t"+word;
    }
    static CustomWords parse(String text) {
        CustomWords result=new CustomWords();
        int number=0;
        for (String line:text.replaceFirst("^\uFEFF","").split("\\r\\n?|\\n")) {
            number++;
            line=line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] pair=line.split("[ \\t]+",2);
            if (pair.length!=2) throw new IllegalArgumentException("第 "+number+" 行缺少编码或词条");
            if (!pair[0].matches("[a-zA-Z]+") && pair[1].matches("[a-zA-Z]+"))
                Collections.reverse(Arrays.asList(pair));
            try { result.add(entry(pair[0],pair[1])); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException("第 "+number+" 行："+e.getMessage()); }
        }
        return result;
    }
    static CustomWords read(InputStream in) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192];
        int n;
        while ((n=in.read(buffer))!=-1) {
            if (out.size()+n>2*1024*1024) throw new IllegalArgumentException("文件不能超过 2 MB");
            out.write(buffer,0,n);
        }
        CustomWords words=parse(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(out.toByteArray())).toString());
        if (words.rows.isEmpty()) throw new IllegalArgumentException("没有可导入的词条");
        return words;
    }
    private void add(String row) {
        if (!rows.add(row)) return;
        if (rows.size()>MAX) throw new IllegalArgumentException("最多保存 5000 条");
        int tab=row.indexOf('\t');
        index.computeIfAbsent(row.substring(0,tab),k->new ArrayList<>()).add(row.substring(tab+1));
    }
    CustomWords change(String old,String replacement) {
        CustomWords result=new CustomWords();
        if (replacement!=null) result.add(replacement);
        for (String row:rows) if (!row.equals(old)) result.add(row);
        return result;
    }
    CustomWords merge(CustomWords imported) {
        CustomWords result=new CustomWords();
        for (String row:rows) result.add(row);
        for (String row:imported.rows) result.add(row);
        return result;
    }
    int size() { return rows.size(); }
    String text() { return String.join("\n",rows); }
    List<String> search(String query) {
        String key=query.trim().toLowerCase(Locale.ROOT);
        List<String> result=new ArrayList<>();
        for (String row:rows) if (row.toLowerCase(Locale.ROOT).contains(key)) result.add(row);
        return result;
    }
    List<String> find(String code) { return index.getOrDefault(code,Collections.emptyList()); }
}
