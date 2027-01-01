package fun.mijian.ime.voice;

/**
 * Pure-Java binding of one voice session to the input context that created it.
 * Bound on the main thread; every callback is checked against the binding.
 * The keyboard instance is an opaque identity token, never an InputConnection.
 */
public final class VoiceSession {
    private long id;
    private int generation;
    private boolean privateMode;
    private String modelVersion = "";
    private Object keyboard;
    private boolean valid;
    private boolean delivered;

    public void bind(long id, int generation, boolean privateMode, String modelVersion, Object keyboard) {
        this.id = id;
        this.generation = generation;
        this.privateMode = privateMode;
        this.modelVersion = modelVersion == null ? "" : modelVersion;
        this.keyboard = keyboard;
        this.delivered = false;
        this.valid = true;
    }

    public void invalidate() { valid = false; }

    public boolean active() { return valid; }
    public long id() { return id; }
    public int generation() { return generation; }
    public String version() { return modelVersion; }

    public boolean is(long sessionId) { return valid && id == sessionId; }
    /** Identity match even after the session was consumed or invalidated. */
    public boolean matches(long sessionId) { return id == sessionId; }

    /** All context checks needed before delivering a final result. */
    public boolean accepts(long sessionId, int currentGeneration, boolean currentPrivate,
                           String currentVersion, Object currentKeyboard,
                           boolean windowVisible, boolean inputReady, boolean inputAllowed,
                           boolean keyguardLocked) {
        return valid && !delivered && id == sessionId
                && generation == currentGeneration
                && privateMode == currentPrivate
                && modelVersion.equals(currentVersion == null ? "" : currentVersion)
                && keyboard == currentKeyboard
                && windowVisible && inputReady && inputAllowed && !keyguardLocked;
    }

    /** Atomically marks this session consumed. Returns false for stale or repeated callbacks. */
    public boolean claim(long sessionId) {
        if (!valid || delivered || id != sessionId) return false;
        delivered = true;
        valid = false;
        return true;
    }
}
