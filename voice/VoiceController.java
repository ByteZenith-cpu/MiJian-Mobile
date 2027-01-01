package fun.mijian.ime.voice;

import java.util.Arrays;

/**
 * Voice state machine. Commands (start/stop/cancel/destroy) are issued on the main thread.
 * The single worker thread exclusively owns the engine and the recorder; only that thread
 * calls release(). Callbacks are always posted through the main dispatcher.
 */
public final class VoiceController {
    public interface EngineFactory { VoiceEngine create(); }
    public interface RecorderFactory { VoiceRecorder create(); }
    /** Main-thread notification issued after the worker released both native owners. */
    public interface ReleaseHook { void onReleased(long session); }

    private final Object lock = new Object();
    private final VoiceDispatcher dispatcher;
    private final VoiceCallback callback;
    private final EngineFactory engines;
    private final RecorderFactory recorders;
    private final long maxNanos;
    private final int frameSamples;

    private long session;
    private int state = VoiceCodes.IDLE;
    private boolean delivered;
    private boolean abort;
    private boolean stopping;
    private boolean workerAlive;
    private VoiceEngine engine;
    private VoiceRecorder recorder;
    /** Posted to the main thread only after the worker released both native owners. */
    private volatile ReleaseHook releaseHook;

    public VoiceController(VoiceDispatcher dispatcher, VoiceCallback callback,
                           EngineFactory engines, RecorderFactory recorders,
                           long maxMillis, int frameSamples) {
        this.dispatcher = dispatcher;
        this.callback = callback;
        this.engines = engines;
        this.recorders = recorders;
        this.maxNanos = maxMillis * 1_000_000L;
        this.frameSamples = frameSamples > 0 ? frameSamples : 1600;
    }

    /** Wired by the host so the model guard stays held until background release is complete. */
    public void setReleaseHook(ReleaseHook hook) { this.releaseHook = hook; }

    public long session() { synchronized (lock) { return session; } }
    public int state() { synchronized (lock) { return state; } }
    public boolean idle() { synchronized (lock) { return state == VoiceCodes.IDLE && !workerAlive; } }

    private void notifyState(long id, int s) {
        dispatcher.main(() -> callback.onState(id, s));
    }
    private void notifyError(long id, int code) {
        dispatcher.main(() -> callback.onError(id, code));
    }
    private void notifyFinal(long id, String text) {
        dispatcher.main(() -> callback.onFinal(id, text));
    }

    /** Main thread. */
    public void start(long id, String modelDir) {
        synchronized (lock) {
            if (state != VoiceCodes.IDLE || workerAlive) {
                notifyError(id, VoiceCodes.BUSY);
                return;
            }
            session = id;
            delivered = false;
            abort = false;
            stopping = false;
            state = VoiceCodes.PREPARING;
            workerAlive = true;
        }
        notifyState(id, VoiceCodes.PREPARING);
        dispatcher.work(() -> run(id, modelDir));
    }

    /** Main thread. Ends capture, allows exactly one final result. Idempotent. */
    public void stop() {
        long id;
        int next;
        VoiceRecorder r;
        synchronized (lock) {
            // FINALIZING / CANCELLING / FAILED / IDLE ignore further stops.
            if (state != VoiceCodes.PREPARING && state != VoiceCodes.RECORDING) return;
            id = session;
            r = recorder;
            if (state == VoiceCodes.PREPARING) {
                // Nothing captured yet: leaving initialisation discards the result and
                // the worker's start gate must never open the microphone.
                abort = true;
                next = VoiceCodes.CANCELLING;
            } else {
                stopping = true;
                next = VoiceCodes.FINALIZING;
            }
            state = next;
        }
        if (r != null) r.stop();
        notifyState(id, next);
    }

    /** Main thread. Never delivers a result. Cancelling during finalising still wins. */
    public void cancel() {
        long id;
        VoiceRecorder r;
        synchronized (lock) {
            if (state == VoiceCodes.IDLE) return;
            id = session;
            r = recorder;
            abort = true;
            stopping = false;
            state = VoiceCodes.CANCELLING;
        }
        if (r != null) r.stop();
        notifyState(id, VoiceCodes.CANCELLING);
    }

    /** Main thread. Synchronous invalidation before unblocking the worker; no waiting. */
    public void destroy() {
        VoiceRecorder r;
        synchronized (lock) {
            r = recorder;
            abort = true;
            stopping = false;
            session = 0;
            state = VoiceCodes.IDLE;
        }
        if (r != null) r.stop();
    }

    private boolean aborted(long id) {
        synchronized (lock) { return abort || session != id; }
    }
    /** True only while this worker still owns the current session. */
    private boolean currentSession(long id) {
        synchronized (lock) { return session == id; }
    }
    private boolean stopRequested() {
        synchronized (lock) { return stopping || abort || session == 0; }
    }
    private boolean shouldFinalize(long id) {
        synchronized (lock) { return !abort && stopping && session == id && !delivered; }
    }
    private boolean claimDelivery(long id) {
        synchronized (lock) {
            if (abort || session != id || delivered || !stopping) return false;
            delivered = true;
            return true;
        }
    }
    private void markTimeoutStop() {
        VoiceRecorder r;
        synchronized (lock) {
            r = recorder;
            stopping = true;
            if (state == VoiceCodes.RECORDING) state = VoiceCodes.FINALIZING;
        }
        if (r != null) r.stop();
    }

    private void run(final long id, final String modelDir) {
        VoiceEngine e = null;
        VoiceRecorder r = null;
        int error = VoiceCodes.OK;
        String text = null;
        try {
            e = engines.create();
            r = recorders.create();
            synchronized (lock) { engine = e; recorder = r; }
            // Model loading / native initialisation stays outside the controller lock:
            // cancel() on the main thread must never wait for it.
            e.open(modelDir);
            // Atomic start gate. cancel()/destroy()/stop() take the same lock, so a
            // session already cancelled (or destroyed) while the model was loading
            // cannot reach r.start(). Only the short recorder start is inside the lock.
            // A declined gate must NOT return here: every exit path has to reach the
            // common tail below, otherwise the IDLE notification is skipped and the
            // toolbar stays stuck on "recording".
            boolean gated;
            synchronized (lock) {
                gated = abort || session != id || state != VoiceCodes.PREPARING;
                if (!gated) {
                    if (!r.start()) throw new VoiceFailure(VoiceCodes.RECORDER_FAILED);
                    state = VoiceCodes.RECORDING;
                }
            }
            if (!gated) {
                notifyState(id, VoiceCodes.RECORDING);

                float[] buffer = new float[frameSamples];
                long began = System.nanoTime();
                while (true) {
                    if (aborted(id) || stopRequested()) break;
                    if (System.nanoTime() - began >= maxNanos) { markTimeoutStop(); break; }
                    int n = r.read(buffer);
                    if (n < 0) {
                        // AndroidRecorder.stop() unblocks a pending read(), which then
                        // returns -1. Three distinct cases:
                        //  * cancel/destroy  -> discard audio, no result, no error
                        //  * graceful stop   -> keep the already fed audio, decode tail frames
                        //  * no stop request -> genuine capture fault, report RECORDER_FAILED
                        if (!aborted(id) && !stopRequested()) error = VoiceCodes.RECORDER_FAILED;
                        break;
                    }
                    if (n == 0) continue;
                    if (n > buffer.length) n = buffer.length;
                    e.feed(buffer, n);
                    Arrays.fill(buffer, 0, n, 0f);
                }
                if (error == VoiceCodes.OK && shouldFinalize(id)) {
                    notifyState(id, VoiceCodes.FINALIZING);
                    try { text = e.finish(); }
                    catch (Exception failed) { error = VoiceCodes.DECODE_FAILED; }
                }
            }
        } catch (VoiceFailure failed) {
            error = failed.code;
        } catch (Exception failed) {
            error = VoiceCodes.ENGINE_FAILED;
        } finally {
            // Sole owner releases everything before the controller becomes re-entrant.
            try { if (e != null) e.release(); } catch (Exception ignored) {}
            try { if (r != null) r.release(); } catch (Exception ignored) {}
            synchronized (lock) {
                engine = null;
                recorder = null;
                workerAlive = false;
                if (session == id) state = VoiceCodes.IDLE;
            }
            // The model operation guard is released on the main thread only after
            // both native owners are gone; no main-thread wait on model load or release.
            // The session id travels with the hook so a late hook cannot free a guard
            // that a newer session already owns.
            final ReleaseHook hook = releaseHook;
            if (hook != null) dispatcher.main(() -> hook.onReleased(id));
        }
        if (error != VoiceCodes.OK && !aborted(id)) {
            synchronized (lock) { if (session == id) state = VoiceCodes.FAILED; }
            notifyState(id, VoiceCodes.FAILED);
            notifyError(id, error);
        } else if (text != null && !text.isEmpty() && claimDelivery(id)) {
            notifyFinal(id, text);
        }
        // Common tail: reached by the declined start gate, cancellation, destroy,
        // failures and normal completion alike, after both native owners were freed.
        // A stale worker must not send IDLE once a newer session owns the controller.
        if (currentSession(id)) notifyState(id, VoiceCodes.IDLE);
        // The controller becomes re-entrant even on the failure path; the UI sees the
        // FAILED/IDLE notifications in order on the main thread.
        synchronized (lock) { if (session == id) state = VoiceCodes.IDLE; }
    }
}
