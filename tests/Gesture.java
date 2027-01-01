package fun.mijian.ime;

import fun.mijian.ime.voice.ModelStore;
import fun.mijian.ime.voice.VoiceCodes;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * JVM tests for the 1.0.11 long-press-space gesture contract and explicit rejection feedback.
 * Usage: java -ea -cp <build/test> fun.mijian.ime.Gesture <upstream-model-dir> <temp-root>
 */
public final class Gesture {
    private static int checks;
    private static int failures;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) { failures++; System.out.println("FAIL: " + what); }
    }

    private static String read(Path path) throws Exception {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static boolean bytesContain(Path path, String text) throws Exception {
        if (!Files.isRegularFile(path)) return false;
        String hay = new String(Files.readAllBytes(path), StandardCharsets.ISO_8859_1);
        byte[] needle = text.getBytes(StandardCharsets.UTF_8);
        StringBuilder latin = new StringBuilder(needle.length * 3);
        for (byte b : needle) latin.append((char) (b & 0xff));
        return hay.contains(latin.toString());
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) throw new IllegalArgumentException("need <model-dir> <temp-root>");
        Path rootDir = Paths.get("").toAbsolutePath();
        File modelDir = new File(args[0]);
        Path temp = Paths.get(args[1]);
        Files.createDirectories(temp);
        File root = temp.resolve("gesture-store").toFile();
        ModelStore.deleteTree(root);
        File active = new File(root, "model");
        active.mkdirs();
        Files.copy(new File(modelDir, "model.int8.onnx").toPath(),
                new File(active, "model.int8.onnx").toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(new File(modelDir, "tokens.txt").toPath(),
                new File(active, "tokens.txt").toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.write(new File(active, "model.id").toPath(),
                fun.mijian.ime.voice.ModelManifest.MODEL_ID.getBytes(StandardCharsets.UTF_8));
        ModelStore store = new ModelStore(root);
        check(store.ready() != null, "trusted model ready for gesture tests");

        // 1. Missing permission: explicit code + status, no silent return.
        Voice.Case perm = new Voice.Case(store, "你好");
        perm.env.granted = false;
        int code = perm.host.requestStart();
        perm.dispatcher.drain();
        check(code == VoiceCodes.PERMISSION_NEEDED, "missing permission returns PERMISSION_NEEDED");
        check(perm.env.requests == 1, "permission activity launched once");
        check(perm.target.lastCode == VoiceCodes.PERMISSION_NEEDED, "missing permission emits feedback");
        check(!perm.host.active() && perm.engine.openCount == 0, "no engine before permission");

        // 2. Sensitive field / unfinished spelling: explicit reason, spelling untouched.
        Voice.Case blocked = new Voice.Case(store, "你好");
        blocked.target.allowed = false;
        code = blocked.host.requestStart();
        check(code == VoiceCodes.NOT_ALLOWED && blocked.target.lastCode == VoiceCodes.NOT_ALLOWED,
                "sensitive field emits NOT_ALLOWED");
        blocked.target.blockCode = VoiceCodes.COMPOSING;
        code = blocked.host.requestStart();
        check(code == VoiceCodes.COMPOSING && blocked.target.lastCode == VoiceCodes.COMPOSING,
                "unfinished spelling emits COMPOSING");
        check(blocked.engine.openCount == 0 && blocked.target.commits == 0,
                "blocked gates never open engine or commit");

        // 3. Missing or corrupted model: explicit NO_MODEL.
        Voice.Case empty = new Voice.Case(new ModelStore(temp.resolve("gesture-empty").toFile()), "你好");
        code = empty.host.requestStart();
        check(code == VoiceCodes.NO_MODEL && empty.target.lastCode == VoiceCodes.NO_MODEL,
                "missing model emits NO_MODEL");
        check(!empty.host.active() && empty.engine.openCount == 0, "no engine without model");

        // 4. Hidden window / keyguard / missing editor: explicit NOT_ALLOWED.
        Voice.Case hidden = new Voice.Case(store, "你好");
        hidden.env.visible = false;
        check(hidden.host.requestStart() == VoiceCodes.NOT_ALLOWED
                && hidden.target.lastCode == VoiceCodes.NOT_ALLOWED, "hidden window emits NOT_ALLOWED");
        Voice.Case locked = new Voice.Case(store, "你好");
        locked.env.locked = true;
        check(locked.host.requestStart() == VoiceCodes.NOT_ALLOWED
                && locked.target.lastCode == VoiceCodes.NOT_ALLOWED, "keyguard emits NOT_ALLOWED");
        Voice.Case noEditor = new Voice.Case(store, "你好");
        noEditor.env.ready = false;
        check(noEditor.host.requestStart() == VoiceCodes.NOT_ALLOWED
                && noEditor.target.lastCode == VoiceCodes.NOT_ALLOWED, "missing editor emits NOT_ALLOWED");

        // 5. Busy guard: explicit BUSY.
        check(store.tryAcquire(), "guard acquired for busy case");
        Voice.Case busy = new Voice.Case(store, "你好");
        check(busy.host.requestStart() == VoiceCodes.BUSY && busy.target.lastCode == VoiceCodes.BUSY,
                "busy model operation emits BUSY");
        store.release();

        // 6. Normal long-press start + release delivers once.
        Voice.Case normal = new Voice.Case(store, "你好");
        code = normal.host.requestStart();
        normal.dispatcher.drainMain();
        check(code == VoiceCodes.OK && normal.host.active(), "normal long-press starts session");
        normal.dispatcher.drain();
        check(normal.target.commits == 1 && "你好".equals(normal.target.delivered),
                "release delivers final text exactly once");

        // 7. Source and compiled-class contract: no independent button, long-press gesture, status texts.
        String panel = read(rootDir.resolve("Panel.java"));
        String bar = read(rootDir.resolve("SecureBar.java"));
        String recorder = read(rootDir.resolve("voice/AndroidRecorder.java"));
        String manifest = read(rootDir.resolve("AndroidManifest.xml"));
        check(panel.contains("长按说话"), "space key labelled 长按说话");
        check(panel.contains("ViewConfiguration.getLongPressTimeout()"), "long-press uses system threshold");
        check(panel.contains("spaceDownY-event.getY()>dp(28)"), "upward swipe cancels voice");
        check(panel.contains("voiceControl.voiceBegin()") && panel.contains("voiceControl.voiceFinish()")
                && panel.contains("voiceControl.voiceCancel()"), "gesture delegates to SecureBar");
        check(!bar.contains("\"🎙 语音\""), "independent voice button removed");
        check(bar.contains("正在听，松开转文字，上滑取消"), "listening status text present");
        check(bar.contains("识别中"), "finalising status text present");
        check(recorder.contains("VoiceCodes.MIC_MUTED"), "muted microphone distinguished");
        check(manifest.contains("versionCode=\"10011\"") && manifest.contains("versionName=\"1.0.11\""),
                "manifest is 1.0.11 (10011)");
        Path classes = rootDir.resolve("build/test/fun/mijian/ime");
        check(bytesContain(classes.resolve("Panel.class"), "长按说话"), "compiled Panel carries space hint");
        check(bytesContain(classes.resolve("SecureBar.class"), "正在听，松开转文字，上滑取消"),
                "compiled SecureBar carries listening status");
        check(!bytesContain(classes.resolve("SecureBar.class"), "🎙 语音"),
                "compiled SecureBar has removed independent voice button");

        System.out.println("Gesture tests: " + checks + " checks, " + failures + " failures");
        if (failures > 0) throw new AssertionError(failures + " failed");
    }
}
