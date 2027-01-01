package fun.mijian.ime.voice;

/** State and error codes only. No text, no model data, no host objects. */
public final class VoiceCodes {
    public static final int IDLE = 0;
    public static final int PREPARING = 1;
    public static final int RECORDING = 2;
    public static final int FINALIZING = 3;
    public static final int CANCELLING = 4;
    public static final int FAILED = 5;

    public static final int OK = 0;
    public static final int NO_MODEL = 1;
    public static final int UNSUPPORTED_ABI = 2;
    public static final int ENGINE_FAILED = 3;
    public static final int PERMISSION_DENIED = 4;
    public static final int RECORDER_FAILED = 5;
    public static final int BUSY = 6;
    public static final int MODEL_INVALID = 7;
    public static final int DECODE_FAILED = 8;
    public static final int CANCELLED = 9;
    public static final int STORAGE_FAILED = 10;
    public static final int NOT_ALLOWED = 11;
    public static final int COMPOSING = 12;
    public static final int PERMISSION_NEEDED = 13;
    public static final int MIC_MUTED = 14;

    private VoiceCodes() {}
}
