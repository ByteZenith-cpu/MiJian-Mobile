package fun.mijian.ime.voice;

/** Outputs of the voice module. onError carries no text body. */
public interface VoiceCallback {
    void onState(long session, int state);
    void onFinal(long session, String text);
    void onError(long session, int code);
}
