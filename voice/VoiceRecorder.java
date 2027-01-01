package fun.mijian.ime.voice;

/** Capture boundary. read() may block; stop() must unblock it from another thread. */
public interface VoiceRecorder {
    boolean start();
    /** Returns sample count, 0 for nothing yet, or -1 for a terminal error. */
    int read(float[] buffer);
    /** Safe to call from the main thread while read() is blocked. */
    void stop();
    void release();
}
