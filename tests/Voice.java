package fun.mijian.ime;

import fun.mijian.ime.voice.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.zip.*;

/**
 * Standalone JVM test for the voice module. No Android runtime, no real microphone,
 * no real model inference: fake engine, fake recorder, queued dispatcher, fake target.
 * Usage: java -ea -cp <build/test> fun.mijian.ime.Voice <upstream-model-dir> <temp-root>
 */
public final class Voice {
    private static int checks;
    private static int failures;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) { failures++; System.out.println("FAIL: " + what); }
    }

    // ---------- fakes ----------
    static final class QueueDispatcher implements VoiceDispatcher {
        final List<Runnable> main = new ArrayList<>();
        final List<Runnable> work = new ArrayList<>();
        @Override public void main(Runnable task) { main.add(task); }
        @Override public void work(Runnable task) { work.add(task); }
        void drainWork() { while (!work.isEmpty()) work.remove(0).run(); }
        void drainMain() { while (!main.isEmpty()) main.remove(0).run(); }
        void drain() { while (!main.isEmpty() || !work.isEmpty()) { drainMain(); drainWork(); } }
    }

    static final class Env implements VoiceEnvironment {
        int generation = 7;
        boolean visible = true, ready = true, locked = false, granted = true;
        int requests;
        @Override public int inputGeneration() { return generation; }
        @Override public boolean windowVisible() { return visible; }
        @Override public boolean inputReady() { return ready; }
        @Override public boolean keyguardLocked() { return locked; }
        @Override public boolean microphoneGranted() { return granted; }
        @Override public void requestMicrophone() { requests++; }
    }

    /** Instrumented sinks for the production routing core (VoiceDelivery). */
    static final class Sinks implements VoiceDelivery.Host, VoiceDelivery.Memory {
        final List<String> hostTexts = new ArrayList<>();   // InputConnection.commitText
        final List<String> learned = new ArrayList<>();     // NameHints.remember
        final StringBuilder draft = new StringBuilder();    // in-memory draft only
        int memoryCalls;
        @Override public void insert(String text) { hostTexts.add(text); }
        @Override public void append(String text) { memoryCalls++; draft.append(text); }
        void learn(String text) { learned.add(text); }      // positive control only
    }

    static final class Target implements VoiceTarget {
        boolean allowed = true, privateMode;
        int blockCode = VoiceCodes.NOT_ALLOWED;
        final Sinks sinks = new Sinks();
        int commits, hostPlaintextCalls, draftAppends, learningWrites;
        int lastState = VoiceCodes.IDLE, lastCode = VoiceCodes.OK;
        final List<Integer> codes = new ArrayList<>();
        final List<Integer> states = new ArrayList<>();
        // Mirrors SecureBar.recording() and the voice.active() gate in checkClipboard().
        boolean toolbarRecording, autoReadBlocked;
        String delivered = "";
        @Override public boolean voiceInputAllowed() { return allowed; }
        @Override public int voiceBlockCode() { return blockCode; }
        @Override public boolean voicePrivateMode() { return privateMode; }
        @Override public void voiceDeliver(String text) {
            int hostBefore = sinks.hostTexts.size();
            // Same routing core as SecureBar.insert(String), so a leak is observable.
            VoiceDelivery.deliver(false, privateMode, sinks, sinks, text);
            delivered += text;
            commits = sinks.hostTexts.size();
            draftAppends = sinks.memoryCalls;
            // Can increment: counts host writes that happen while in private mode.
            if (privateMode) hostPlaintextCalls += sinks.hostTexts.size() - hostBefore;
            learningWrites = sinks.learned.size();
        }
        @Override public void voiceState(int state, int code) {
            lastState = state; lastCode = code;
            codes.add(code); states.add(state);
            toolbarRecording = state == VoiceCodes.PREPARING || state == VoiceCodes.RECORDING
                    || state == VoiceCodes.FINALIZING;
            autoReadBlocked = state != VoiceCodes.IDLE;
        }
    }

    static final class FakeEngine implements VoiceEngine {
        String text;
        int openCount, feedCount, finishCount, releaseCount;
        boolean failOpen;
        Runnable onFinish;
        FakeEngine(String text) { this.text = text; }
        @Override public void open(String modelDir) {
            openCount++;
            if (failOpen) throw new VoiceFailure(VoiceCodes.ENGINE_FAILED);
        }
        @Override public void feed(float[] pcm, int length) { feedCount++; }
        @Override public String finish() {
            finishCount++;
            if (onFinish != null) onFinish.run();
            return text;
        }
        @Override public void release() { releaseCount++; }
    }

    static class FakeRecorder implements VoiceRecorder {
        int reads, releases, stops;
        boolean started;
        int stopAfter = 2;
        Runnable onFrame;
        @Override public boolean start() { started = true; return true; }
        @Override public int read(float[] buffer) {
            reads++;
            if (onFrame != null) onFrame.run();
            if (reads >= stopAfter) return -2; // sentinel handled below
            Arrays.fill(buffer, 0, 160, 0f);
            return 160;
        }
        @Override public void stop() { stops++; }
        @Override public void release() { releases++; }
    }

    /** Recorder that requests a stop through the host after a few frames. */
    static final class StopRecorder extends FakeRecorder {
        Runnable stopTask;
        @Override public int read(float[] buffer) {
            reads++;
            if (onFrame != null) onFrame.run();
            if (reads == stopAfter && stopTask != null) stopTask.run();
            if (reads > stopAfter) return 0;
            return 160;
        }
    }

    static final class Case {
        final QueueDispatcher dispatcher = new QueueDispatcher();
        final Env env = new Env();
        final Target target = new Target();
        final ModelStore store;
        FakeEngine engine;
        StopRecorder recorder;
        VoiceController controller;
        VoiceHost host;
        long session;

        Case(ModelStore store, String text) {
            this.store = store;
            this.engine = new FakeEngine(text);
            final Case self = this;
            recorder = new StopRecorder();
            controller = new VoiceController(dispatcher, new VoiceCallback() {
                @Override public void onState(long s, int state) { if (host != null) host.onState(s, state); }
                @Override public void onFinal(long s, String t) { if (host != null) host.onFinal(s, t); }
                @Override public void onError(long s, int code) { if (host != null) host.onError(s, code); }
            }, () -> engine, () -> recorder, 60_000L, 1600);
            host = new VoiceHost(env, store);
            host.attachController(controller);
            host.attach(target);
            recorder.stopTask = () -> { self.session = controller.session(); host.stop(); };
        }
        void run() { host.start(); dispatcher.drain(); }
        void runWorkOnly() { host.start(); dispatcher.drainWork(); }
    }

    // ---------- live-thread fakes: real worker thread, explicit main queue ----------
    static final class LiveDispatcher implements VoiceDispatcher {
        private final List<Runnable> pending = new ArrayList<>();
        volatile Thread worker;
        @Override public void main(Runnable task) { synchronized (pending) { pending.add(task); } }
        @Override public void work(Runnable task) {
            Thread t = new Thread(task, "mijian-voice-live-test");
            t.setDaemon(true);
            worker = t;
            t.start();
        }
        void drainMain() {
            while (true) {
                Runnable r;
                synchronized (pending) { if (pending.isEmpty()) return; r = pending.remove(0); }
                r.run();
            }
        }
        void awaitWorker() throws InterruptedException {
            Thread t = worker;
            if (t != null) { t.join(10_000); check(!t.isAlive(), "live worker finished"); }
        }
    }

    static final class BlockingEngine implements VoiceEngine {
        final CountDownLatch openEntered = new CountDownLatch(1);
        volatile CountDownLatch openRelease = new CountDownLatch(1);
        final CountDownLatch finishEntered = new CountDownLatch(1);
        volatile CountDownLatch finishRelease = new CountDownLatch(1);
        volatile String text;
        volatile int openCount, feedCount, finishCount, releaseCount;
        volatile Boolean guardAtRelease;
        java.util.function.BooleanSupplier guard;
        Runnable onOpenReturn;
        BlockingEngine(String text) {
            this.text = text;
            openRelease.countDown();
            finishRelease.countDown();
        }
        @Override public void open(String modelDir) {
            openCount++;
            openEntered.countDown();
            await(openRelease, "engine open release");
            if (onOpenReturn != null) onOpenReturn.run();
        }
        @Override public void feed(float[] pcm, int length) { feedCount++; }
        @Override public String finish() {
            finishCount++;
            finishEntered.countDown();
            await(finishRelease, "engine finish release");
            return text;
        }
        @Override public void release() {
            releaseCount++;
            if (guard != null) guardAtRelease = guard.getAsBoolean();
        }
    }

    /** read() blocks until stop() unblocks it, then returns -1 exactly like AndroidRecorder. */
    static class BlockingRecorder implements VoiceRecorder {
        final CountDownLatch readEntered = new CountDownLatch(1);
        final CountDownLatch unblock = new CountDownLatch(1);
        volatile int starts, stops, releases, reads;
        Runnable onRead;
        @Override public boolean start() { starts++; return true; }
        @Override public int read(float[] buffer) {
            reads++;
            readEntered.countDown();
            if (onRead != null) onRead.run();
            await(unblock, "read unblock");
            return -1;
        }
        @Override public void stop() { stops++; unblock.countDown(); }
        @Override public void release() { releases++; }
    }

    /** Genuine capture fault: -1 with no stop/cancel requested. */
    static final class FaultRecorder extends BlockingRecorder {
        @Override public int read(float[] buffer) { reads++; readEntered.countDown(); return -1; }
    }

    static final class LiveCase {
        final LiveDispatcher dispatcher = new LiveDispatcher();
        final Env env = new Env();
        final Target target = new Target();
        final ModelStore store;
        BlockingEngine engine;
        BlockingRecorder recorder;
        final VoiceController controller;
        VoiceHost host;
        LiveCase(ModelStore store, String text, boolean fault) {
            this.store = store;
            engine = new BlockingEngine(text);
            engine.guard = store::occupied;
            recorder = fault ? new FaultRecorder() : new BlockingRecorder();
            controller = new VoiceController(dispatcher, new VoiceCallback() {
                @Override public void onState(long s, int state) { if (host != null) host.onState(s, state); }
                @Override public void onFinal(long s, String t) { if (host != null) host.onFinal(s, t); }
                @Override public void onError(long s, int code) { if (host != null) host.onError(s, code); }
            }, () -> engine, () -> recorder, 60_000L, 1600);
            host = new VoiceHost(env, store);
            host.attachController(controller);
            host.attach(target);
        }
        void start() { host.start(); }
        void settle() throws Exception { dispatcher.awaitWorker(); dispatcher.drainMain(); }
        long sessionId() { return controller.session(); }
        /** Fresh fake owners so the same host/controller can be restarted. */
        void rearm(String text) {
            engine = new BlockingEngine(text);
            engine.guard = store::occupied;
            recorder = new BlockingRecorder();
        }
    }

    private static boolean await(CountDownLatch latch, String what) {
        try {
            boolean ok = latch.await(10, java.util.concurrent.TimeUnit.SECONDS);
            if (!ok) check(false, "timeout waiting for " + what);
            return ok;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            check(false, "interrupted waiting for " + what);
            return false;
        }
    }

    // ---------- tests ----------
    private static void sessionTests(ModelStore store) {
        // 1. ordinary: exactly one commit, zero host plaintext in private, zero learning writes
        Case a = new Case(store, "测试文本");
        a.run();
        check(a.target.commits == 1, "ordinary commit exactly once");
        check(a.target.draftAppends == 0, "ordinary does not touch draft");
        check(a.target.hostPlaintextCalls == 0, "no host plaintext call in ordinary voice path");
        check(a.target.learningWrites == 0, "no learning writes");
        check("测试文本".equals(a.target.delivered), "ordinary text delivered once");
        check(a.engine.finishCount == 1 && a.engine.releaseCount == 1, "engine finish/release once");
        check(a.recorder.releases == 1, "recorder released once");
        check(a.controller.idle(), "controller idle again");
        check(!a.store.occupied(), "store guard released");

        // duplicate / stale / out-of-order / post-destroy callbacks
        long id = a.session;
        a.host.onFinal(id, "重复");
        a.host.onFinal(id + 1, "乱序");
        a.host.destroy();
        a.host.onFinal(id, "销毁后回调");
        check(a.target.commits == 1, "duplicate, stale and post-destroy finals dropped");
        check("测试文本".equals(a.target.delivered), "no extra text appended");

        // 2. private: append to draft only, never host plaintext
        Case b = new Case(store, "密信内容");
        b.target.privateMode = true;
        b.run();
        check(b.target.draftAppends == 1, "private appends draft once");
        check(b.target.commits == 0, "private never commits plaintext");
        check(b.target.hostPlaintextCalls == 0, "private never calls host with plaintext");
        check(b.target.learningWrites == 0, "private never learns");

        // 3. mode switch during recording invalidates the session
        Case c = new Case(store, "切换模式");
        c.recorder.onFrame = () -> { c.target.privateMode = true; c.host.invalidate(); };
        c.run();
        check(c.target.commits == 0 && c.target.draftAppends == 0, "mode switch drops result");

        // 4. input restart (generation bump) during recording
        Case d = new Case(store, "重启输入");
        d.recorder.onFrame = () -> { d.env.generation++; d.host.cancel(); };
        d.run();
        check(d.target.commits == 0, "input restart drops result");

        // 5. cancel keeps any existing draft and discards result
        Case e = new Case(store, "取消结果");
        e.target.privateMode = true;
        e.recorder.onFrame = () -> e.host.cancel();
        e.run();
        check(e.target.draftAppends == 0, "cancel does not append draft");
        check(e.target.commits == 0, "cancel does not commit");
        e.host.onFinal(e.session, "取消后返回");
        check(e.target.draftAppends == 0, "late callback after cancel dropped");

        // 6. delayed final: context changed before the main-thread callback
        Case f = new Case(store, "延迟回调");
        f.runWorkOnly();
        f.env.generation++;
        f.dispatcher.drainMain();
        check(f.target.commits == 0, "delayed final re-checks generation");

        // 7. init failure: safe degradation, both native owners released
        Case g = new Case(store, "失败");
        g.engine.failOpen = true;
        g.run();
        check(g.target.commits == 0 && g.target.draftAppends == 0, "init failure delivers nothing");
        check(g.target.codes.contains(VoiceCodes.ENGINE_FAILED), "error carries a code only");
        check(g.engine.releaseCount == 1 && g.recorder.releases == 1, "init failure releases owners");
        check(g.controller.idle() && !g.store.occupied(), "init failure re-entrant");

        // 8. repeated stop / cancel / destroy and duplicate release
        Case h = new Case(store, "重复释放");
        h.recorder.onFrame = () -> { h.host.stop(); h.host.stop(); h.host.cancel(); h.host.destroy(); };
        h.run();
        check(h.target.commits == 0, "destroy while recording drops result");
        check(!h.store.occupied(), "destroy releases guard");
        h.controller.destroy();
        check(h.controller.idle(), "repeated destroy safe");

        // 9. busy re-entry: while guard held, a second host cannot start
        check(store.tryAcquire(), "guard can be acquired");
        check(!store.tryAcquire(), "guard is exclusive");
        Case i = new Case(store, "占用");
        i.run();
        check(i.target.commits == 0, "busy guard blocks recognition");
        check(i.target.lastCode == VoiceCodes.BUSY, "busy reported by code");
        store.release();

        // 10. permission / model / editor preconditions
        Case j = new Case(store, "无权限");
        j.env.granted = false;
        j.run();
        check(j.env.requests == 1, "permission requested once");
        check(j.target.commits == 0 && j.engine.openCount == 0, "no recording before grant");

        Case k = new Case(store, "无编辑器");
        k.env.ready = false;
        k.run();
        check(k.target.commits == 0, "no valid editor blocks start");

        Case l = new Case(store, "锁屏");
        l.env.locked = true;
        l.run();
        check(l.target.commits == 0, "keyguard blocks start");

        Case m = new Case(store, "组词中");
        m.target.allowed = false;
        m.run();
        check(m.target.commits == 0, "composing/sensitive blocks start");
    }

    private static void noModelTests(File emptyRoot) {
        ModelStore empty = new ModelStore(emptyRoot);
        Case n = new Case(empty, "无模型");
        n.run();
        check(n.target.lastCode == VoiceCodes.NO_MODEL, "missing model reported");
        check(n.engine.openCount == 0, "engine never opened without model");
        check(n.target.commits == 0, "no model delivers nothing");
    }

    // ---------- regression: stop loses result / cancel starts mic (real threads) ----------
    private static void liveThreadTests(ModelStore store) throws Exception {
        // A. Codex reproduction: read() calls stop(), stop() unblocks read() -> -1.
        LiveCase a = new LiveCase(store, "停止结果", false);
        a.recorder.onRead = a.host::stop;
        a.start();
        a.settle();
        check(a.target.commits == 1, "graceful stop delivers exactly once (live thread)");
        check("停止结果".equals(a.target.delivered), "stop keeps the decoded text");
        check(!a.target.codes.contains(VoiceCodes.RECORDER_FAILED),
                "stop-unblocked -1 is not a recorder fault");
        check(a.engine.finishCount == 1, "graceful stop completes tail-frame decode");
        check(a.engine.releaseCount == 1 && a.recorder.releases == 1, "stop releases both owners");
        check(Boolean.TRUE.equals(a.engine.guardAtRelease), "model guard held until native release");
        check(a.controller.idle() && !a.store.occupied(), "stop re-enters and frees guard");

        // A2. repeated stop must not double-unblock or double-decode.
        LiveCase b = new LiveCase(store, "重复停止", false);
        b.recorder.onRead = () -> { b.host.stop(); b.host.stop(); b.host.stop(); };
        b.start();
        b.settle();
        check(b.target.commits == 1, "repeated stop still delivers once");
        check(b.engine.finishCount == 1, "repeated stop decodes tail once");
        check(b.recorder.stops == 1, "repeated stop unblocks the recorder once");
        check(!b.target.codes.contains(VoiceCodes.RECORDER_FAILED), "repeated stop reports no fault");

        // A3. cancel after stop, while the native tail decode is still running.
        LiveCase c = new LiveCase(store, "停止后取消", false);
        c.engine.finishRelease = new CountDownLatch(1);
        c.recorder.onRead = c.host::stop;
        c.start();
        await(c.engine.finishEntered, "tail decode started");
        long t0 = System.nanoTime();
        c.host.cancel();
        long cancelMs = (System.nanoTime() - t0) / 1_000_000;
        check(cancelMs < 1000, "cancel does not wait for native decode");
        c.engine.finishRelease.countDown();
        c.settle();
        check(c.target.commits == 0 && c.target.draftAppends == 0, "cancel during tail decode discards result");
        check(!c.target.codes.contains(VoiceCodes.RECORDER_FAILED), "cancel after stop reports no fault");
        check(Boolean.TRUE.equals(c.engine.guardAtRelease), "cancel keeps guard until native release");
        check(!c.store.occupied(), "cancel frees guard on release hook");

        // A4. input box restart during tail decode (generation bump + invalidate).
        LiveCase d = new LiveCase(store, "收尾切框", false);
        d.engine.finishRelease = new CountDownLatch(1);
        d.recorder.onRead = d.host::stop;
        d.start();
        await(d.engine.finishEntered, "tail decode started (generation case)");
        d.env.generation++;
        d.host.invalidate();
        d.engine.finishRelease.countDown();
        d.settle();
        check(d.target.commits == 0 && d.target.draftAppends == 0, "generation change during finalise drops result");
        check(!d.store.occupied(), "generation change frees guard after release");

        // A5. genuine capture fault still reports RECORDER_FAILED.
        LiveCase e = new LiveCase(store, "真实故障", true);
        e.start();
        e.settle();
        check(e.target.commits == 0, "real read fault delivers nothing");
        check(e.target.codes.contains(VoiceCodes.RECORDER_FAILED), "real read fault still reports code");
        check(e.engine.finishCount == 0, "real read fault skips tail decode");
        check(e.engine.releaseCount == 1 && e.recorder.releases == 1, "fault releases both owners");

        // B. cancel while the model is loading must never start the microphone.
        LiveCase f = new LiveCase(store, "加载取消", false);
        f.engine.openRelease = new CountDownLatch(1);
        f.start();
        await(f.engine.openEntered, "model open started");
        long s0 = System.nanoTime();
        f.host.cancel();
        long cancelLoadMs = (System.nanoTime() - s0) / 1_000_000;
        check(cancelLoadMs < 1000, "cancel does not wait for model loading");
        f.engine.openRelease.countDown();
        f.settle();
        check(f.recorder.starts == 0, "session cancelled during model load never starts mic");
        check(f.engine.openCount == 1, "model load was entered before cancel");
        check(f.target.commits == 0 && f.target.draftAppends == 0, "cancelled load delivers nothing");
        check(f.engine.finishCount == 0, "cancelled load skips decode");
        check(!f.target.codes.contains(VoiceCodes.RECORDER_FAILED), "cancelled load reports no recorder fault");
        check(f.engine.releaseCount == 1 && f.recorder.releases == 1, "cancelled load releases both owners");
        check(Boolean.TRUE.equals(f.engine.guardAtRelease), "guard held through cancelled load release");
        check(!f.store.occupied(), "cancelled load frees guard after release");

        // B2. cancel racing the start gate: invariants hold whoever wins.
        LiveCase g = new LiveCase(store, "竞态", false);
        g.engine.openRelease = new CountDownLatch(1);
        g.start();
        await(g.engine.openEntered, "model open started (race)");
        CountDownLatch go = new CountDownLatch(1);
        Thread canceller = new Thread(() -> { await(go, "race trigger"); g.host.cancel(); }, "voice-canceller");
        canceller.start();
        go.countDown();
        g.engine.openRelease.countDown();
        canceller.join(10_000);
        g.settle();
        check(!canceller.isAlive(), "racing canceller finished");
        check(g.target.commits == 0 && g.target.draftAppends == 0, "cancel/start race never delivers");
        check(!g.target.codes.contains(VoiceCodes.RECORDER_FAILED), "cancel/start race never reports a fault");
        check(g.engine.releaseCount == 1 && g.recorder.releases == 1, "cancel/start race releases both owners");
        check(Boolean.TRUE.equals(g.engine.guardAtRelease), "cancel/start race keeps guard until release");
        check(g.controller.idle() && !g.store.occupied(), "cancel/start race re-enters cleanly");
    }

    private static int countState(List<Integer> states, int value) {
        int n = 0;
        for (int s : states) if (s == value) n++;
        return n;
    }

    // ---------- regression: toolbar stuck on "recording" after cancel/stop during model load ----------
    private static void uiRecoveryTests(ModelStore store) throws Exception {
        // 1. Main thread already received PREPARING, then cancel or stop while the model
        //    loads. The start gate declines, but that must not skip the IDLE notification.
        for (boolean cancel : new boolean[]{true, false}) {
            String tag = cancel ? "cancel" : "stop";
            LiveCase t = new LiveCase(store, "加载恢复", false);
            t.engine.openRelease = new CountDownLatch(1);
            t.start();
            await(t.engine.openEntered, "model open started (ui " + tag + ")");
            t.dispatcher.drainMain();
            check(t.target.lastState == VoiceCodes.PREPARING, "main thread got PREPARING (" + tag + ")");
            check(t.target.toolbarRecording, "toolbar shows recording at PREPARING (" + tag + ")");
            check(t.target.autoReadBlocked, "auto read gated at PREPARING (" + tag + ")");
            if (cancel) t.host.cancel(); else t.host.stop();
            t.engine.openRelease.countDown();
            t.settle();
            check(t.controller.idle(), "controller idle after declined gate (" + tag + ")");
            check(!t.host.active(), "host idle after declined gate (" + tag + ")");
            check(t.target.lastState == VoiceCodes.IDLE, "toolbar idle after declined gate (" + tag + ")");
            check(!t.target.toolbarRecording, "recording toolbar cleared (" + tag + ")");
            check(!t.target.autoReadBlocked, "automatic letter reading resumed (" + tag + ")");
            check(!t.store.occupied(), "guard freed after declined gate (" + tag + ")");
            check(t.recorder.starts == 0, "declined gate never starts mic (" + tag + ")");
            check(t.target.commits == 0 && t.target.draftAppends == 0,
                    "declined gate delivers nothing (" + tag + ")");
            check(!t.target.codes.contains(VoiceCodes.RECORDER_FAILED),
                    "declined gate reports no recorder fault (" + tag + ")");
            check(t.engine.releaseCount == 1 && t.recorder.releases == 1,
                    "declined gate releases both owners (" + tag + ")");
            check(Boolean.TRUE.equals(t.engine.guardAtRelease),
                    "guard held until native release (" + tag + ")");
            // Restart on the same host with fresh fake owners: still a full session.
            t.rearm("再次启动");
            t.recorder.onRead = t.host::stop;
            t.start();
            t.settle();
            check(countState(t.target.states, VoiceCodes.PREPARING) >= 2,
                    "host accepts a new start (" + tag + ")");
            check(t.target.commits == 1 && "再次启动".equals(t.target.delivered),
                    "restart delivers exactly once (" + tag + ")");
            check(t.target.lastState == VoiceCodes.IDLE && !t.target.autoReadBlocked,
                    "restart returns toolbar and auto read to idle (" + tag + ")");
            check(!t.store.occupied(), "restart frees the guard (" + tag + ")");
        }

        // 2. Cancel during the recording phase (worker blocked in read()).
        LiveCase rec = new LiveCase(store, "录音取消", false);
        rec.start();
        await(rec.recorder.readEntered, "recording read started (ui)");
        rec.dispatcher.drainMain();
        check(rec.target.lastState == VoiceCodes.RECORDING, "main thread got RECORDING");
        check(rec.target.toolbarRecording && rec.target.autoReadBlocked,
                "toolbar and auto read gated while recording");
        rec.host.cancel();
        rec.settle();
        check(rec.controller.idle() && !rec.host.active(), "recording cancel idles controller and host");
        check(rec.target.lastState == VoiceCodes.IDLE && !rec.target.toolbarRecording && !rec.target.autoReadBlocked,
                "recording cancel restores toolbar and auto read");
        check(rec.target.commits == 0 && rec.target.draftAppends == 0, "recording cancel delivers nothing");
        check(rec.engine.finishCount == 0, "recording cancel skips tail decode");
        check(!rec.store.occupied(), "recording cancel frees guard");

        // 3. Cancel during finalising (tail decode still running on the worker).
        LiveCase fin = new LiveCase(store, "收尾取消", false);
        fin.engine.finishRelease = new CountDownLatch(1);
        fin.recorder.onRead = fin.host::stop;
        fin.start();
        await(fin.engine.finishEntered, "tail decode started (ui)");
        fin.dispatcher.drainMain();
        check(fin.target.lastState == VoiceCodes.FINALIZING, "main thread got FINALIZING");
        check(fin.target.toolbarRecording && fin.target.autoReadBlocked,
                "toolbar and auto read gated while finalising");
        fin.host.cancel();
        fin.dispatcher.drainMain();
        // cancel() invalidates the binding, so non-IDLE states are intentionally
        // dropped; only the IDLE sent after background release restores the UI.
        check(fin.host.active() && fin.store.occupied(),
                "cancel during finalise keeps host active and guard held until background release");
        fin.engine.finishRelease.countDown();
        fin.settle();
        check(fin.controller.idle() && !fin.host.active(), "finalise cancel returns controller/host idle");
        check(fin.target.lastState == VoiceCodes.IDLE && !fin.target.autoReadBlocked,
                "finalise cancel restores toolbar and auto read");
        check(fin.target.commits == 0 && fin.target.draftAppends == 0, "finalise cancel delivers nothing");
        check(!fin.store.occupied(), "finalise cancel frees guard");
        check(Boolean.TRUE.equals(fin.engine.guardAtRelease), "finalise cancel keeps guard until release");

        // 4. Late callbacks of a superseded session must not touch the new session.
        LiveCase late = new LiveCase(store, "迟到回调", false);
        late.engine.openRelease = new CountDownLatch(1);
        late.start();
        await(late.engine.openEntered, "model open started (late)");
        late.dispatcher.drainMain();
        long oldId = late.sessionId();
        late.host.cancel();
        late.engine.openRelease.countDown();
        late.settle();
        check(late.target.lastState == VoiceCodes.IDLE && !late.store.occupied(),
                "superseded session ended idle and freed its guard");
        late.rearm("新会话文本");
        late.engine.openRelease = new CountDownLatch(1);
        late.recorder.onRead = late.host::stop;
        late.start();
        await(late.engine.openEntered, "new session model open started");
        late.dispatcher.drainMain();
        long newId = late.sessionId();
        check(newId != oldId, "new session has a distinct id");
        check(late.target.lastState == VoiceCodes.PREPARING && late.host.active(),
                "new session shows PREPARING");
        check(late.store.occupied(), "new session owns the guard");
        int idleBefore = countState(late.target.states, VoiceCodes.IDLE);
        late.host.onState(oldId, VoiceCodes.IDLE);
        late.host.onWorkerReleased(oldId);
        check(late.host.active(), "late old IDLE does not idle the new session");
        check(late.target.lastState == VoiceCodes.PREPARING, "late old IDLE does not reset the toolbar");
        check(late.target.autoReadBlocked, "late old IDLE does not resume auto read early");
        check(late.store.occupied(), "late old release hook does not free the new guard");
        check(countState(late.target.states, VoiceCodes.IDLE) == idleBefore,
                "no extra IDLE notification reached the toolbar");
        late.engine.openRelease.countDown();
        late.settle();
        check(late.target.commits == 1 && "新会话文本".equals(late.target.delivered),
                "new session still delivers exactly once");
        check(late.target.lastState == VoiceCodes.IDLE && !late.target.autoReadBlocked,
                "new session ends idle");
        check(!late.store.occupied(), "new session frees guard");
    }

    // ---------- real delivery path: host / learning / stale callback boundary ----------
    private static void deliveryPathTests(ModelStore store) throws Exception {
        // Positive control: the instrumented host sink really observes ordinary delivery.
        Case p = new Case(store, "阳性对照");
        p.run();
        check(p.target.sinks.hostTexts.size() == 1
                && "阳性对照".equals(p.target.sinks.hostTexts.get(0)),
                "host sink observes ordinary delivery (positive control)");
        check(p.target.sinks.learned.isEmpty() && p.target.sinks.draft.length() == 0,
                "ordinary delivery does not write draft or learning");

        // Private delivery goes only to the in-memory draft.
        Case q = new Case(store, "密信正文");
        q.target.privateMode = true;
        q.run();
        check(q.target.sinks.hostTexts.isEmpty(), "private plaintext never reaches host sink");
        check(q.target.sinks.learned.isEmpty(), "private plaintext never reaches learning sink");
        check("密信正文".equals(q.target.sinks.draft.toString()), "private text only in memory draft");
        check(q.target.hostPlaintextCalls == 0, "no private-mode host plaintext call");
        q.target.sinks.learn("对照词条");
        check(q.target.sinks.learned.size() == 1, "learning sink is incrementable (positive control)");
        q.target.sinks.learned.clear();

        // A queued final cannot cross a mode change.
        Case r = new Case(store, "跨模式");
        r.runWorkOnly();
        r.target.privateMode = true;
        r.dispatcher.drainMain();
        check(r.target.commits == 0 && r.target.draftAppends == 0, "stale final dropped after mode switch");
        check(r.target.sinks.hostTexts.isEmpty() && r.target.sinks.draft.length() == 0,
                "mode switch keeps both sinks empty");

        // A queued final cannot cross an input-box restart.
        Case s = new Case(store, "跨输入框");
        s.runWorkOnly();
        s.env.generation++;
        s.dispatcher.drainMain();
        check(s.target.commits == 0, "stale final dropped after input restart");
        check(s.target.sinks.hostTexts.isEmpty(), "input restart keeps host sink empty");

        // Old callback of an already delivered session cannot cross modes either.
        Case t = new Case(store, "旧会话");
        t.run();
        t.target.privateMode = true;
        t.host.onFinal(t.session, "旧回调");
        check(t.target.commits == 1 && t.target.draftAppends == 0, "consumed session callback dropped");
        check(t.target.sinks.hostTexts.size() == 1 && t.target.sinks.draft.length() == 0,
                "consumed session never writes private draft");
    }

    private static byte[] classBytes(String name) throws Exception {
        java.net.URL url = Voice.class.getProtectionDomain().getCodeSource().getLocation();
        File root = new File(url.toURI());
        return Files.readAllBytes(new File(root, name.replace('.', '/') + ".class").toPath());
    }

    /** Static check on the compiled production classes, with a working-detector control. */
    private static void boundaryBytecodeTests() throws Exception {
        check(new String(classBytes("fun.mijian.ime.Panel"), "ISO-8859-1").contains("NameHints")
                && new String(classBytes("fun.mijian.ime.Panel"), "ISO-8859-1").contains("remember"),
                "bytecode scanner detects the real learning chain in Panel");
        java.net.URL url = Voice.class.getProtectionDomain().getCodeSource().getLocation();
        File root = new File(url.toURI());
        File dir = new File(root, "fun/mijian/ime/voice");
        File[] files = dir.listFiles();
        check(files != null && files.length >= 15, "scanner covers compiled voice classes");
        StringBuilder all = new StringBuilder();
        if (files != null) for (File f : files)
            if (f.getName().endsWith(".class")) all.append(new String(Files.readAllBytes(f.toPath()), "ISO-8859-1"));
        for (String name : new String[]{"VoiceHost", "VoiceDelivery", "VoiceTarget", "VoiceEnvironment"})
            all.append(new String(classBytes("fun.mijian.ime." + name), "ISO-8859-1"));
        String bytes = all.toString();
        for (String forbidden : new String[]{
                "NameHints", "Suggestions", "CustomWords", "remember", "learned",
                "setComposingText", "commitText", "ClipboardManager", "InputConnection",
                "android/content/SharedPreferences", "fun/mijian/ime/Identity",
                "fun/mijian/ime/Mail", "recipient"})
            check(!bytes.contains(forbidden), "voice/bridge bytecode has no " + forbidden);
    }

    // ---------- archive / store tests ----------
    private static File modelDirOf(ModelStore store) { return store.ready() == null ? null : store.ready().dir; }

    private static byte[] zipBytes(String... names) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(bos)) {
            for (String name : names) {
                out.putNextEntry(new ZipEntry(name));
                out.write(("x".repeat(10)).getBytes("UTF-8"));
                out.closeEntry();
            }
        }
        return bos.toByteArray();
    }

    private static int installBytes(ModelStore store, byte[] data) {
        return store.install(new ByteArrayInputStream(data), () -> false);
    }

    private static byte[] validZip(File modelDir) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(bos)) {
            for (String name : new String[]{"model.int8.onnx", "tokens.txt"}) {
                out.putNextEntry(new ZipEntry(name));
                out.write(Files.readAllBytes(new File(modelDir, name).toPath()));
                out.closeEntry();
            }
            out.putNextEntry(new ZipEntry("model.id"));
            out.write(ModelManifest.MODEL_ID.getBytes("UTF-8"));
            out.closeEntry();
        }
        return bos.toByteArray();
    }

    private static void archiveTests(Path temp, File modelDir, File validZip) throws Exception {
        File root = temp.resolve("store").toFile();
        ModelStore.deleteTree(root);
        ModelStore store = new ModelStore(root);
        check(store.ready() == null, "store starts empty");
        check(store.tryAcquire(), "acquire guard for install");
        int code;
        try (InputStream in = new FileInputStream(validZip)) {
            code = store.install(in, () -> false);
        }
        check(code == VoiceCodes.OK, "valid ZIP installs");
        check(store.ready() != null, "model ready after install");
        check(store.statusShort().contains("已安装"), "status shows installed");
        store.release();

        // tampered weight: checksum mismatch, old model retained
        byte[] tampered = validZipBytesWithByteFlip(modelDir, 0);
        check(store.tryAcquire(), "acquire guard for tampered");
        code = installBytes(store, tampered);
        check(code != VoiceCodes.OK, "tampered weight rejected");
        check(store.ready() != null, "old model retained after checksum failure");
        store.release();

        // malicious sets
        List<byte[]> malicious = new ArrayList<>();
        malicious.add(zipBytes("../evil", "tokens.txt", "model.id"));
        malicious.add(zipBytes("model.int8.onnx", "tokens.txt", "model.id", "extra.txt"));
        malicious.add(zipBytes("model.int8.onnx", "tokens.txt"));
        malicious.add(zipBytes("sub/model.int8.onnx", "tokens.txt", "model.id"));
        malicious.add(new byte[]{1, 2, 3});
        for (int i = 0; i < malicious.size(); i++) {
            check(store.tryAcquire(), "acquire guard for malicious " + i);
            int bad = installBytes(store, malicious.get(i));
            check(bad != VoiceCodes.OK, "malicious ZIP rejected #" + i);
            check(store.ready() != null, "old model retained after malicious #" + i);
            store.release();
        }

        // interrupted import: cancel before any byte is consumed
        check(store.tryAcquire(), "acquire guard for cancel");
        ModelArchive.Cancel cancel = () -> true;
        int cancelled;
        try (InputStream in = new FileInputStream(validZip)) {
            cancelled = store.install(in, cancel);
        }
        check(cancelled == VoiceCodes.CANCELLED, "cancelled import reported");
        check(store.ready() != null, "old model retained after cancel");
        store.release();

        // no staging residue
        check(!new File(root, "staging").exists() && !new File(root, "incoming.zip").exists(),
                "no staging residue");

        // delete, then reinstall from local file (offline only)
        check(store.tryAcquire(), "acquire guard for delete");
        check(store.deleteModel(), "delete succeeds");
        store.release();
        check(store.ready() == null, "model absent after delete");
        check(store.tryAcquire(), "acquire guard for reinstall");
        try (InputStream in = new FileInputStream(validZip)) {
            check(store.install(in, () -> false) == VoiceCodes.OK, "reinstall offline succeeds");
        }
        store.release();
        check(store.ready() != null, "reinstall ready");
        check(store.tryAcquire(), "guard free after reinstall");
        store.release();
    }

    private static byte[] validZipBytesWithByteFlip(File modelDir, int offset) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(bos)) {
            byte[] model = Files.readAllBytes(new File(modelDir, "model.int8.onnx").toPath());
            model[offset] ^= 1;
            out.putNextEntry(new ZipEntry("model.int8.onnx"));
            out.write(model);
            out.closeEntry();
            out.putNextEntry(new ZipEntry("tokens.txt"));
            out.write(Files.readAllBytes(new File(modelDir, "tokens.txt").toPath()));
            out.closeEntry();
            out.putNextEntry(new ZipEntry("model.id"));
            out.write(ModelManifest.MODEL_ID.getBytes("UTF-8"));
            out.closeEntry();
        }
        return bos.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) throw new IllegalArgumentException("need <model-dir> <temp-root>");
        File modelDir = new File(args[0]);
        Path temp = Paths.get(args[1]);
        Files.createDirectories(temp);
        File root = temp.resolve("voice-store").toFile();
        ModelStore.deleteTree(root);
        File active = new File(root, "model");
        active.mkdirs();
        Files.copy(new File(modelDir, "model.int8.onnx").toPath(),
                new File(active, "model.int8.onnx").toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(new File(modelDir, "tokens.txt").toPath(),
                new File(active, "tokens.txt").toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.write(new File(active, "model.id").toPath(), ModelManifest.MODEL_ID.getBytes("UTF-8"));
        ModelStore store = new ModelStore(root);
        check(store.ready() != null, "trusted manifest matches real model bytes");

        sessionTests(store);
        noModelTests(temp.resolve("empty-store").toFile());
        File zip = temp.resolve("valid-model.zip").toFile();
        try (OutputStream out = new FileOutputStream(zip)) { out.write(validZip(active)); }
        archiveTests(temp, active, zip);
        System.out.println("Baseline suite: " + checks + " assertions (original 75)");

        liveThreadTests(store);
        deliveryPathTests(store);
        boundaryBytecodeTests();
        int uiBefore = checks;
        uiRecoveryTests(store);
        System.out.println("UI recovery suite: " + (checks - uiBefore) + " assertions (original 147 retained)");

        System.out.println("Voice tests: " + checks + " assertions, " + failures + " failures");
        if (failures > 0) throw new AssertionError(failures + " failed");
    }
}
