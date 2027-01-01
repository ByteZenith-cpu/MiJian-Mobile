package fun.mijian.ime.voice;

/** Streaming ASR boundary. Implementations own their native objects until release(). */
public interface VoiceEngine {
    void open(String modelDir);
    void feed(float[] pcm, int length);
    /** Tail-frame processing and decoding; returns final text or empty string. */
    String finish();
    /** Idempotent; must be called by the same thread that owned feed()/finish(). */
    void release();
}
