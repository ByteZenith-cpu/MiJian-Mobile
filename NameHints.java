package fun.mijian.ime;

import android.content.*;
import android.database.Cursor;
import android.provider.ContactsContract.Contacts;
import java.io.*;
import java.util.*;

final class NameHints {
    private final Map<String,List<String>> index = new HashMap<>();
    private int generation;
    private boolean learning;
    private final Map<Character,String> readings = new HashMap<>();
    private final Map<String,String> codes = new HashMap<>();
    private String lastSingle="";
    private long lastTime;
    private SharedPreferences memory;
    void remember(String word) {
        if (!learning || word==null || !word.matches("[一-鿿]{1,6}")) {
            lastSingle="";
            return;
        }
        long now=android.os.SystemClock.elapsedRealtime();
        String phrase=word;
        if (word.length()==1 && now-lastTime<5000) phrase=lastSingle+word;
        lastSingle=word.length()==1?word:"";
        lastTime=now;
        if (phrase.length()<2) return;
        int count=memory.getInt(phrase,0);
        if (count==0 && memory.getAll().size()>=500) return;
        memory.edit().putInt(phrase,Math.min(count+1,100000)).apply();
        indexWord(index,phrase,readings,codes);
    }

    static boolean enabled(Context c) {
        return c.getSharedPreferences("typing",0).getBoolean("names",false) &&
            c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS)==0;
    }
    void clear() {
        generation++; index.clear(); codes.clear(); readings.clear();
        learning=false;
        lastSingle="";
    }
    List<String> find(Context context,String spelling) {
        if (spelling==null || spelling.length()<2) return Collections.emptyList();
        List<String> result=new ArrayList<>(index.getOrDefault(spelling,Collections.emptyList()));
        if (learning) result.sort((a,b)->Integer.compare(memory.getInt(b,0),memory.getInt(a,0)));
        return result.subList(0,Math.min(3,result.size()));
    }
    void load(Context context,boolean sensitive,boolean ordinary) {
        clear();
        if (sensitive) return;
        memory=context.getSharedPreferences("learned",0);
        learning=ordinary && context.getSharedPreferences("typing",0).getBoolean("learn",false);
        boolean contacts=enabled(context), learn=learning;
        if (!contacts && !learn) return;
        final int request = generation;
        Context app = context.getApplicationContext();
        int layout = app.getSharedPreferences("typing",0).getInt("layout",0);
        new Thread(() -> {
            Map<String,List<String>> result = new HashMap<>();
            Map<String,String> syllables = new HashMap<>();
            Map<Character,String> letters = new HashMap<>();
            try (BufferedReader codes = reader(app,"codes"+layout+".txt");
                 BufferedReader words = reader(app,"names.txt")) {
                String line;
                while ((line=codes.readLine())!=null) {
                    int split = line.indexOf(' ');
                    syllables.put(line.substring(0,split),line.substring(split+1));
                }
                while ((line=words.readLine())!=null)
                    letters.put(line.charAt(0),line.substring(1));
                if (learn) for (String word:memory.getAll().keySet()) indexWord(result,word,letters,syllables);
                if (contacts) try (Cursor cursor=app.getContentResolver().query(Contacts.CONTENT_URI,
                        new String[]{Contacts.DISPLAY_NAME_PRIMARY},null,null,null)) {
                    while (cursor!=null && cursor.moveToNext()) indexWord(result,cursor.getString(0),letters,syllables);
                }
            } catch (IOException | RuntimeException unavailable) { return; }
            new android.os.Handler(app.getMainLooper()).post(() -> {
                if (generation!=request || (contacts && !enabled(app))) return;
                index.putAll(result);
                readings.putAll(letters);
                this.codes.putAll(syllables);
            });
        },"LocalNameHints").start();
    }
    private static void indexWord(Map<String,List<String>> result,String name,Map<Character,String> letters,Map<String,String> syllables) {
        if (name==null || name.length()>24) return;
        StringBuilder full = new StringBuilder(), initials = new StringBuilder();
        for (char c:name.toCharArray()) {
            String py=letters.get(c);
            if (py==null || !syllables.containsKey(py)) return;
            full.append(syllables.get(py));
            initials.append(py.charAt(0));
        }
        add(result,full.toString(),name);
        add(result,initials.toString(),name);
    }
    private static BufferedReader reader(Context app,String name) throws IOException {
        return new BufferedReader(new InputStreamReader(app.getAssets().open(name),"UTF-8"));
    }
    private static void add(Map<String,List<String>> map,String code,String name) {
        List<String> names = map.computeIfAbsent(code,key -> new ArrayList<>());
        if (!names.contains(name)) names.add(name);
    }
}
