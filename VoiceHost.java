package fun.mijian.ime;

import fun.mijian.ime.voice.ModelManifest;
import fun.mijian.ime.voice.ModelStore;
import fun.mijian.ime.voice.VoiceCallback;
import fun.mijian.ime.voice.VoiceCodes;
import fun.mijian.ime.voice.VoiceController;
import fun.mijian.ime.voice.VoiceSession;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Main-thread bridge between the keyboard and the independent voice module.
 * Binds a unique session to the keyboard instance, input generation, mode and model version,
 * and re-checks the whole context before the single delivery. Pure Java, no Android imports,
 * so the same logic can be exercised by JVM tests.
 */
public final class VoiceHost implements VoiceCallback {
    private final VoiceEnvironment env;
    private final ModelStore store;
    private VoiceController controller;
    private final VoiceSession binding = new VoiceSession();
    private final AtomicLong ids = new AtomicLong(1);

    private VoiceTarget target;
    private boolean guardHeld;
    private int state = VoiceCodes.IDLE;

    public VoiceHost(VoiceEnvironment env, ModelStore store) {
        this.env = env;
        this.store = store;
    }

    /** Wired once in Keyboard.onCreate, before any callback can arrive. */
    public void attachController(VoiceController controller) {
        this.controller = controller;
        // hold the model guard until the worker has released the engine and recorder
        controller.setReleaseHook(this::onWorkerReleased);
    }

    /** Package-visible so JVM tests can inject a late release callback. */
    void onWorkerReleased(long session) {
        // A hook from a superseded session must not free the guard of a newer one.
        if (binding.matches(session)) releaseGuard();
    }

    public int state() { return state; }
    public boolean active() { return state != VoiceCodes.IDLE; }

    private String version() { ModelStore.ModelFiles model = store.ready();
        return model == null ? ModelManifest.ENGINE_VERSION : ModelManifest.ENGINE_VERSION + model.revision; }

    /** A rebuilt input view invalidates by identity as well as by generation. */
    public void attach(VoiceTarget next) {
        if (target != null && target != next) cancel();
        target = next;
    }

    public void detach(VoiceTarget old) {
        if (target == old) { cancel(); target = null; }
    }

    /** Synchronous invalidation for any context change: mode switch, editor change, read, hide. */
    public void invalidate() {
        binding.invalidate();
        cancel();
    }

    /** Main-thread entry from the long-press space gesture. No silent rejection. */
    public int requestStart() {
        if (target == null) return reject(VoiceCodes.NOT_ALLOWED);
        if (!controller.idle()) return reject(VoiceCodes.BUSY);
        if (env.keyguardLocked() || !env.windowVisible() || !env.inputReady())
            return reject(VoiceCodes.NOT_ALLOWED);
        if (!target.voiceInputAllowed()) return reject(target.voiceBlockCode());
        ModelStore.ModelFiles files = store.ready();
        if (files == null) return reject(VoiceCodes.NO_MODEL);
        if (!env.microphoneGranted()) {
            env.requestMicrophone();
            return reject(VoiceCodes.PERMISSION_NEEDED);
        }
        if (!store.tryAcquire()) return reject(VoiceCodes.BUSY);
        guardHeld = true;
        long id = ids.getAndIncrement();
        binding.bind(id, env.inputGeneration(), target.voicePrivateMode(), version(), target);
        controller.start(id, files.dir.getAbsolutePath());
        return VoiceCodes.OK;
    }

    private int reject(int code) {
        VoiceTarget current = target;
        if (current != null) current.voiceState(VoiceCodes.IDLE, code);
        return code;
    }

    /** Retained for JVM tests; callers that need the reason use requestStart(). */
    public void start() { requestStart(); }

    public void stop() { controller.stop(); }

    /** Never delivers a result; does not touch the draft. */
    public void cancel() {
        binding.invalidate();
        controller.cancel();
        // If a worker still owns native objects, its release hook frees the guard.
        if (controller.idle()) releaseGuard();
    }

    /** Full teardown: no result, no UI callback re-entry, no waiting on the worker. */
    public void destroy() {
        binding.invalidate();
        controller.destroy();
        state = VoiceCodes.IDLE;
        if (controller.idle()) releaseGuard();
    }

    private void releaseGuard() {
        if (guardHeld) { guardHeld = false; store.release(); }
    }

    @Override public void onState(long session, int next) {
        if (next == VoiceCodes.IDLE) {
            // A queued IDLE from an old session must not hide a newly started one,
            // nor free a model guard that the new session already acquired.
            if (!binding.matches(session)) return;
            state = VoiceCodes.IDLE;
            releaseGuard();
        } else {
            if (!binding.is(session)) return;
            state = next;
        }
        VoiceTarget current = target;
        if (current != null) current.voiceState(next, VoiceCodes.OK);
    }

    @Override public void onFinal(long session, String text) {
        VoiceTarget current = target;
        if (current == null || text == null || text.isEmpty()) return;
        boolean accepted = binding.accepts(session, env.inputGeneration(),
                current.voicePrivateMode(), version(), current,
                env.windowVisible(), env.inputReady(), current.voiceInputAllowed(),
                env.keyguardLocked());
        if (!accepted || !binding.claim(session)) return;
        current.voiceDeliver(text);
    }

    @Override public void onError(long session, int code) {
        VoiceTarget current = target;
        if (!binding.is(session) && current != null) return;
        binding.invalidate();
        state = VoiceCodes.FAILED;
        if (current != null) current.voiceState(VoiceCodes.FAILED, code);
        releaseGuard();
    }
}
