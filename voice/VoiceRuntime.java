package fun.mijian.ime.voice;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** Wires the pure state machine to the Android main thread, one serial worker, and the real adapters. */
public final class VoiceRuntime {
    private static final long MAX_SESSION_MS = 60_000L; // timeout behaves like a user stop: one final result
    private static final int FRAME_SAMPLES = 1600;     // 100 ms at 16 kHz

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override public Thread newThread(Runnable task) {
            Thread t = new Thread(task, "mijian-voice");
            t.setDaemon(true);
            return t;
        }
    });

    private VoiceRuntime() {}

    public static VoiceController create(Context context, VoiceCallback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        VoiceDispatcher dispatcher = new VoiceDispatcher() {
            @Override public void main(Runnable task) { main.post(task); }
            @Override public void work(Runnable task) { WORKER.execute(task); }
        };
        return new VoiceController(dispatcher, callback,
                SherpaEngine::new,
                () -> new AndroidRecorder(context),
                MAX_SESSION_MS, FRAME_SAMPLES);
    }
}
