package fun.mijian.ime.voice;

/** Internal failure carrying only a code. Never carries recognised text. */
public final class VoiceFailure extends RuntimeException {
    public final int code;

    public VoiceFailure(int code) {
        super("voice error " + code);
        this.code = code;
    }
}
