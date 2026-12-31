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
    private static native String[] step(int code);
    interface Ready { void accept(boolean ready); }

    static void prepare(Context context, Ready callback) {
        Context app = context.getApplicationContext();
        worker.execute(() -> {
            if (!loaded) {
                try {
                    System.loadLibrary("ime");
                    File root = new File(app.getFilesDir(), "rime100");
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
            new Handler(Looper.getMainLooper()).post(() -> callback.accept(loaded));
        });
    }

    static String[] press(int code) { return step(code); }
    static void clear() { if (loaded) step(0); }
}
