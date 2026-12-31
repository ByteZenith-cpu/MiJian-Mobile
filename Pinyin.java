package fun.mijian.ime;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.concurrent.*;

final class Pinyin {
    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static volatile boolean loaded;
    private static native boolean start(String folder);
    private static native boolean choose(String file,String schema);
    private static volatile String active = "";
    private static volatile boolean busy;
    static final EnglishWords english = new EnglishWords();
    static final Suggestions dictionary = new Suggestions();
    private static final MixedWords mixed = new MixedWords();
    static final String[] layouts = {"全拼","自然码双拼","小鹤双拼","微软双拼","智能 ABC 双拼","拼音加加双拼","四通双拼"};
    static String profile(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("typing",0);
        return "mj"+p.getInt("layout",0)+((p.getBoolean("fuzzy",false)?1:0)+(p.getBoolean("smart",true)?2:0));
    }
    private static native String[] step(int code);
    interface Ready { void accept(boolean ready); }

    static void prepare(Context context, Ready callback) {
        Context app = context.getApplicationContext();
        worker.execute(() -> {
            File root = new File(app.getFilesDir(), "profiles101b");
            if (!loaded) {
                try {
                    System.loadLibrary("ime");
                    english.load(app.getAssets().open("english.txt"));
                    dictionary.load(app.getAssets().open("suggest.tsv"));
                    mixed.load(app.getAssets().open("mixed.tsv"));
                    root.mkdirs();
                    if (!new File(root,"ready").exists()) {
                        for (String name : app.getAssets().list("")) {
                            if (!name.endsWith(".yaml") && !name.endsWith(".json") &&
                                    !name.equals("essay.txt") && !name.startsWith("TS") && !name.startsWith("CJK_")) continue;
                            File folder = name.startsWith("TS") || name.startsWith("CJK_") || name.equals("t2s.json")
                                    ? new File(root,"opencc") : root;
                            folder.mkdirs();
                            try (InputStream in = app.getAssets().open(name);
                                 OutputStream out = new FileOutputStream(new File(folder,name))) {
                                byte[] buffer = new byte[32768];
                                int n;
                                while ((n=in.read(buffer)) != -1) out.write(buffer,0,n);
                            }
                        }
                    }
                    loaded = start(root.getAbsolutePath());
                    if (loaded) new File(root,"ready").createNewFile();
                } catch (IOException | LinkageError error) {
                    android.util.Log.e("MiJianIME","Engine initialization",error);
                }
            }
            String desired = profile(app);
            if (loaded && !desired.equals(active)) {
                synchronized (Pinyin.class) { busy = true; }
                try {
                    if (choose(new File(root,desired+".schema.yaml").getPath(),desired)) active=desired;
                } finally { busy=false; }
            }
            boolean ready = loaded && desired.equals(active);
            new Handler(Looper.getMainLooper()).post(() -> callback.accept(ready));
        });
    }

    private static native String[] candidates();
    static synchronized String[] page() {
        return busy || !loaded ? new String[0] : candidates();
    }
    private static native String preedit();
    static synchronized String[] select(int position,String word) {
        String[] data=press(-1-position);
        if (data[0]!=null || data[1]==null || data[1].isEmpty() || !active.startsWith("mj0")) return data;
        String tail=Suggestions.remaining(data[1],preedit());
        if (tail==null) return data;
        // Detach the confirmed prefix so later selection cannot commit it twice.
        step(0);
        for (int i=0;i<tail.length();i++) data=step(tail.charAt(i));
        data[0]=word;
        return data;
    }
    static boolean completion() { return active.startsWith("mj0") && (active.charAt(3)&2)!=0; }

    static synchronized String[] press(int code) {
        return busy || !loaded ? new String[2] : step(code);
    }
    static java.util.List<String> suggestions(String input) {
        if (!active.startsWith("mj0")) return java.util.Collections.emptyList();
        int flags=active.charAt(3)-'0';
        return mixed.find(input,(flags&1)!=0,(flags&2)!=0);
    }
    static void clear() { press(0); }
}
