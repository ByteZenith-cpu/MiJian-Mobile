package fun.mijian.ime.voice;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Pinned manifests for the supported small and large Chinese streaming CTC models. */
public final class ModelManifest {
    public static final String ENGINE_VERSION = "1.12.13";
    public static final String FILE_MODEL = "model.int8.onnx";
    public static final String FILE_TOKENS = "tokens.txt";
    public static final String FILE_ID = "model.id";
    public static final String[] ENTRIES = { FILE_MODEL, FILE_TOKENS, FILE_ID };

    public static final String SMALL_ID = "sherpa-onnx-streaming-zipformer-small-ctc-zh-int8-2025-04-01";
    public static final String SMALL_REVISION = "763e4e5169ede1a08c65ee03b20ee6adb797ad0a";
    public static final String SMALL_SHA_MODEL = "68c9c943840f7d9cf3e8a4970ba50f404feb5277f611fa82b7e72267786fa84a";
    public static final String SMALL_SHA_TOKENS = "6fed8c6c248516f38e7faa19404b57413e8ce259f1cbc1fa4aebc86eac32fdfd";

    public static final String LARGE_ID = "sherpa-onnx-streaming-zipformer-ctc-zh-int8-2025-06-30";
    public static final String LARGE_REVISION = "f29132af655b91f258800df19c5b5d9b9281a5cd";
    public static final String LARGE_SHA_MODEL = "24ffdc19ba9aaed5a6a9beaede1e087745217d82425cf4041bca0c696661801e";
    public static final String LARGE_SHA_TOKENS = "6193c7ea1c96d0d9a1e9652789b40d13a8a913b434a5451e93158f5a09fd6652";

    public static final long MAX_ID = 256L;
    public static final long MAX_MODEL = 170L * 1024 * 1024;
    public static final long MAX_TOKENS = 64L * 1024;
    public static final long MAX_ARCHIVE = 190L * 1024 * 1024;
    public static final long MAX_TOTAL = 180L * 1024 * 1024;
    public static final int MAX_RATIO = 1000;

    public static final class Spec {
        public final String id, revision, shaModel, shaTokens;
        private Spec(String id, String revision, String shaModel, String shaTokens) {
            this.id = id; this.revision = revision; this.shaModel = shaModel; this.shaTokens = shaTokens;
        }
    }
    private static final Spec SMALL = new Spec(SMALL_ID, SMALL_REVISION, SMALL_SHA_MODEL, SMALL_SHA_TOKENS);
    private static final Spec LARGE = new Spec(LARGE_ID, LARGE_REVISION, LARGE_SHA_MODEL, LARGE_SHA_TOKENS);

    public static final String MODEL_ID = SMALL_ID;
    private ModelManifest() {}

    public static Spec forId(String id) {
        if (SMALL_ID.equals(id)) return SMALL;
        if (LARGE_ID.equals(id)) return LARGE;
        return null;
    }
    public static long limit(String name) {
        if (FILE_MODEL.equals(name)) return MAX_MODEL;
        if (FILE_TOKENS.equals(name)) return MAX_TOKENS;
        if (FILE_ID.equals(name)) return MAX_ID;
        throw new VoiceFailure(VoiceCodes.MODEL_INVALID);
    }
    public static String expectedSha(String name, Spec spec) {
        if (spec == null) return null;
        if (FILE_MODEL.equals(name)) return spec.shaModel;
        if (FILE_TOKENS.equals(name)) return spec.shaTokens;
        return null;
    }
    public static String sha256Hex(byte[] data) {
        try {
            byte[] out = MessageDigest.getInstance("SHA-256").digest(data);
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
