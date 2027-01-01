package fun.mijian.ime.voice;

import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Strict, bounded ZIP reader for the optional model package.
 * Only pinned flat filenames are accepted. All limits are applied to bytes actually read.
 */
public final class ModelArchive {
    public interface Cancel { boolean cancelled(); }

    private ModelArchive() {}

    private static void checkCancel(Cancel cancel) {
        if ((cancel != null && cancel.cancelled()) || Thread.currentThread().isInterrupted())
            throw new VoiceFailure(VoiceCodes.CANCELLED);
    }

    private static void checkName(String name) {
        if (name == null || name.isEmpty() || name.endsWith("/")) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || name.indexOf('\0') >= 0
                || name.startsWith("/") || name.contains("..") || new File(name).isAbsolute())
            throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
        boolean pinned = false;
        for (String ok : ModelManifest.ENTRIES) if (ok.equals(name)) pinned = true;
        if (!pinned) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
    }

    private static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            text.append(Character.forDigit((b >> 4) & 15, 16));
            text.append(Character.forDigit(b & 15, 16));
        }
        return text.toString();
    }

    /** Copies the supplied URI stream with a hard byte cap. */
    private static void copyBounded(InputStream in, File target, Cancel cancel) throws IOException {
        long total = 0;
        byte[] buffer = new byte[64 * 1024];
        try (OutputStream out = new FileOutputStream(target)) {
            int n;
            while ((n = in.read(buffer)) != -1) {
                checkCancel(cancel);
                total += n;
                if (total > ModelManifest.MAX_ARCHIVE) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                out.write(buffer, 0, n);
            }
        }
        if (total == 0) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
    }

    /**
     * Validates the archive and writes only the three pinned files into outDir.
     * zipTemp is always removed. Caller owns outDir and deletes it on failure.
     */
    public static void verify(InputStream source, File zipTemp, File outDir, Cancel cancel) throws IOException {
        try {
            copyBounded(source, zipTemp, cancel);
            if (!outDir.isDirectory() && !outDir.mkdirs()) throw new VoiceFailure(VoiceCodes.STORAGE_FAILED);

            long declaredTotal = 0;
            long readTotal = 0;
            Set<String> seen = new HashSet<>();
            Map<String, String> digests = new HashMap<>();
            try (ZipFile zip = new ZipFile(zipTemp)) {
                List<? extends ZipEntry> entries = Collections.list(zip.entries());
                if (entries.size() != ModelManifest.ENTRIES.length)
                    throw new VoiceFailure(VoiceCodes.MODEL_INVALID);

                for (ZipEntry entry : entries) {
                    checkCancel(cancel);
                    String name = entry.getName();
                    checkName(name);
                    if (!seen.add(name)) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                    if (entry.isDirectory()) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                    int method = entry.getMethod();
                    if (method != ZipEntry.STORED && method != ZipEntry.DEFLATED)
                        throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                    long size = entry.getSize();
                    long compressed = entry.getCompressedSize();
                    long limit = ModelManifest.limit(name);
                    if (size < 0 || size > limit || compressed < 0 || compressed > ModelManifest.MAX_ARCHIVE)
                        throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                    if (size > 0 && compressed < size / ModelManifest.MAX_RATIO)
                        throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                    declaredTotal += size;
                    if (declaredTotal > ModelManifest.MAX_TOTAL)
                        throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                }
                for (String name : ModelManifest.ENTRIES)
                    if (!seen.contains(name)) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);

                byte[] buffer = new byte[64 * 1024];
                for (ZipEntry entry : entries) {
                    checkCancel(cancel);
                    String name = entry.getName();
                    long written = 0;
                    long limit = ModelManifest.limit(name);
                    File target = new File(outDir, name);
                    MessageDigest digest = MessageDigest.getInstance("SHA-256");
                    try (InputStream in = zip.getInputStream(entry);
                         OutputStream out = new FileOutputStream(target)) {
                        int n;
                        while ((n = in.read(buffer)) != -1) {
                            checkCancel(cancel);
                            written += n;
                            readTotal += n;
                            if (written > limit || written > entry.getSize()
                                    || readTotal > ModelManifest.MAX_TOTAL)
                                throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                            digest.update(buffer, 0, n);
                            out.write(buffer, 0, n);
                        }
                    }
                    if (written != entry.getSize()) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                    String sha = hex(digest.digest());
                    String expected = ModelManifest.expectedSha(name);
                    if (expected != null && !expected.equals(sha))
                        throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
                    digests.put(name, sha);
                }
            }
            if (!ModelManifest.SHA_MODEL.equals(digests.get(ModelManifest.FILE_MODEL))
                    || !ModelManifest.SHA_TOKENS.equals(digests.get(ModelManifest.FILE_TOKENS)))
                throw new VoiceFailure(VoiceCodes.MODEL_INVALID);

            byte[] id = new byte[(int) Math.min(new File(outDir, ModelManifest.FILE_ID).length(), ModelManifest.MAX_ID)];
            try (InputStream in = new FileInputStream(new File(outDir, ModelManifest.FILE_ID))) {
                int read = 0, n;
                while (read < id.length && (n = in.read(id, read, id.length - read)) != -1) read += n;
                if (read != id.length) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
            }
            String label = new String(id, "UTF-8").trim();
            if (!ModelManifest.MODEL_ID.equals(label)) throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
            checkCancel(cancel);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
        } finally {
            if (zipTemp.exists() && !zipTemp.delete()) zipTemp.deleteOnExit();
        }
    }
}
