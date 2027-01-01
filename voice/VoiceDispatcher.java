package fun.mijian.ime.voice;

/** main() delivers callbacks on the UI thread; work() runs the single serial capture task. */
public interface VoiceDispatcher {
    void main(Runnable task);
    void work(Runnable task);
}
