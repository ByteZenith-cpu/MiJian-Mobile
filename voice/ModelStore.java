package fun.mijian.ime.voice;

import android.content.Context;

import java.io.*;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Private-directory model management: staging, verified atomic switch, delete and readiness.
 * Import, delete and recognition share one mutual-exclusion guard held by the caller.
 * No storage permission, no URI permission retention, no downloader.
 */
public final class ModelStore {
    public static final class ModelFiles {
        public final File dir;
        public final String id;
        public final String revision;
        public final long bytes;
        ModelFiles(File dir, ModelManifest.Spec spec, long bytes) {
            this.dir = dir;
            this.id = spec.id;
            this.revision = spec.revision;
            this.bytes = bytes;
        }
    }

    private final File root;
    private final Object lock = new Object();
    private boolean occupied;
    private String verifiedKey;
    private ModelFiles verified;

    private static ModelStore shared;

    /** Process-wide instance: recognition, import and delete must share one guard. */
    public static synchronized ModelStore shared(Context context) {
        if (shared == null) shared = new ModelStore(context);
        return shared;
    }

    public ModelStore(Context context) { this(new File(context.getFilesDir(), "voice")); }

    /** Also usable from JVM tests without an Android runtime. */
    public ModelStore(File root) {
        this.root = root;
        sweep();
    }

    private File active() { return new File(root, "model"); }
    private File staging() { return new File(root, "staging"); }
    private File backup() { return new File(root, "backup"); }
    private File incoming() { return new File(root, "incoming.zip"); }

    public boolean tryAcquire() {
        synchronized (lock) {
            if (occupied) return false;
            occupied = true;
            return true;
        }
    }
    public void release() { synchronized (lock) { occupied = false; } }
    public boolean occupied() { synchronized (lock) { return occupied; } }

    public String statusShort() {
        ModelFiles files = ready();
        if (files == null) return "未安装";
        return "已安装 · " + ModelManifest.ENGINE_VERSION + " · " + (files.bytes / 1024 / 1024) + " MiB";
    }
    public boolean installed() { return ready() != null; }

    /** Removes residues of interrupted imports; restores the previous model if the switch broke. */
    public void sweep() {
        if (!root.isDirectory() && !root.mkdirs()) return;
        deleteTree(staging());
        if (incoming().exists()) incoming().delete();
        File[] leftovers = root.listFiles();
        if (leftovers != null) for (File f : leftovers)
            if (f.getName().startsWith("trash-")) deleteTree(f);
        if (!active().isDirectory() && backup().isDirectory()) backup().renameTo(active());
        else if (active().isDirectory() && backup().isDirectory()) deleteTree(backup());
        synchronized (lock) { verifiedKey = null; verified = null; }
    }

    /** Re-checks the pinned hashes lazily; returns null when the model is absent or corrupt. */
    public ModelFiles ready() {
        File model = new File(active(), ModelManifest.FILE_MODEL);
        File tokens = new File(active(), ModelManifest.FILE_TOKENS);
        File id = new File(active(), ModelManifest.FILE_ID);
        if (!model.isFile() || !tokens.isFile() || !id.isFile()) return null;
        String key = model.length() + ":" + model.lastModified() + ":"
                + tokens.length() + ":" + tokens.lastModified() + ":"
                + id.length() + ":" + id.lastModified();
        synchronized (lock) {
            if (key.equals(verifiedKey)) return verified;
        }
        ModelFiles result = null;
        try {
            ModelManifest.Spec spec = ModelManifest.forId(readId(id));
            if (spec != null && sha(model).equals(spec.shaModel)
                    && sha(tokens).equals(spec.shaTokens))
                result = new ModelFiles(active(), spec, model.length() + tokens.length() + id.length());
        } catch (Exception ignored) { result = null; }
        synchronized (lock) { verifiedKey = key; verified = result; }
        return result;
    }

    private static String sha(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[64 * 1024];
        try (InputStream in = new FileInputStream(file)) {
            int n;
            while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
        }
        StringBuilder text = new StringBuilder();
        for (byte b : digest.digest()) {
            text.append(Character.forDigit((b >> 4) & 15, 16));
            text.append(Character.forDigit(b & 15, 16));
        }
        return text.toString();
    }

    private static String readId(File file) throws IOException {
        byte[] data = new byte[(int) Math.min(file.length(), ModelManifest.MAX_ID)];
        try (InputStream in = new FileInputStream(file)) {
            int read = 0, n;
            while (read < data.length && (n = in.read(data, read, data.length - read)) != -1) read += n;
            if (read != data.length) return "";
        }
        return new String(data, "UTF-8").trim();
    }

    /** Caller must hold tryAcquire(). Never leaves the previous usable model unusable. */
    public int install(InputStream source, ModelArchive.Cancel cancel) {
        if (!occupied()) return VoiceCodes.BUSY;
        sweep();
        File stage = staging();
        int code = VoiceCodes.OK;
        try {
            ModelArchive.verify(source, incoming(), stage, cancel);
            File active = active();
            File previous = backup();
            if (active.isDirectory() && !active.renameTo(previous))
                throw new VoiceFailure(VoiceCodes.STORAGE_FAILED);
            if (!stage.renameTo(active)) {
                if (previous.isDirectory() && !active.isDirectory()) previous.renameTo(active);
                throw new VoiceFailure(VoiceCodes.STORAGE_FAILED);
            }
            synchronized (lock) { verifiedKey = null; verified = null; }
            if (ready() == null) {
                // Should be unreachable: the archive was already verified byte for byte.
                deleteTree(active);
                if (previous.isDirectory()) previous.renameTo(active);
                throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
            }
            deleteTree(previous);
        } catch (VoiceFailure failed) {
            code = failed.code;
        } catch (Exception failed) {
            code = VoiceCodes.STORAGE_FAILED;
        } finally {
            deleteTree(staging());
            if (incoming().exists()) incoming().delete();
            if (code != VoiceCodes.OK) sweep();
        }
        return code;
    }

    /** Caller must hold tryAcquire(). */
    public boolean deleteModel() {
        if (!occupied()) return false;
        File active = active();
        if (!active.isDirectory()) return true;
        File trash = new File(root, "trash-" + System.nanoTime());
        if (!active.renameTo(trash)) return false;
        deleteTree(trash);
        synchronized (lock) { verifiedKey = null; verified = null; }
        return true;
    }

    public static void deleteTree(File dir) {
        if (!dir.exists()) return;
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) {
            if (f.isDirectory()) deleteTree(f);
            else f.delete();
        }
        dir.delete();
    }
}
