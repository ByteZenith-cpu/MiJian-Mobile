package fun.mijian.ime.voice;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Pinned, in-app trusted manifest. The ZIP's own metadata is never trusted for integrity:
 * every extracted byte is hashed and compared with these constants compiled into the APK.
 */
public final class ModelManifest {
    public static final String MODEL_ID = "sherpa-onnx-streaming-zipformer-small-ctc-zh-int8-2025-04-01";
    public static final String REVISION = "763e4e5169ede1a08c65ee03b20ee6adb797ad0a";
    public static final String ENGINE_VERSION = "1.12.13";

    public static final String FILE_MODEL = "model.int8.onnx";
    public static final String FILE_TOKENS = "tokens.txt";
    public static final String FILE_ID = "model.id";
    public static final String[] ENTRIES = { FILE_MODEL, FILE_TOKENS, FILE_ID };

    public static final String SHA_MODEL = "68c9c943840f7d9cf3e8a4970ba50f404feb5277f611fa82b7e72267786fa84a";
    public static final String SHA_TOKENS = "6fed8c6c248516f38e7faa19404b57413e8ce259f1cbc1fa4aebc86eac32fdfd";

    public static final long MODEL_SIZE = 26342340L;
    public static final long TOKENS_SIZE = 13366L;
    public static final long MAX_ID = 256L;
    public static final long MAX_MODEL = 32L * 1024 * 1024;
    public static final long MAX_TOKENS = 64L * 1024;
    public static final long MAX_ARCHIVE = 40L * 1024 * 1024;
    public static final long MAX_TOTAL = 40L * 1024 * 1024;
    public static final int MAX_RATIO = 1000;

    private ModelManifest() {}

    public static long limit(String name) {
        if (FILE_MODEL.equals(name)) return MAX_MODEL;
        if (FILE_TOKENS.equals(name)) return MAX_TOKENS;
        if (FILE_ID.equals(name)) return MAX_ID;
        throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
    }

    public static String expectedSha(String name) {
        if (FILE_MODEL.equals(name)) return SHA_MODEL;
        if (FILE_TOKENS.equals(name)) return SHA_TOKENS;
        return null;
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] out = digest.digest(data);
            StringBuilder text = new StringBuilder(out.length * 2);
            for (byte b : out) {
                text.append(Character.forDigit((b >> 4) & 15, 16));
                text.append(Character.forDigit(b & 15, 16));
            }
            return text.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
        }
    }
}
