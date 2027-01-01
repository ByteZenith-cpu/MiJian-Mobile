package fun.mijian.ime.voice;

import android.os.Build;

import com.k2fsa.sherpa.onnx.FeatureConfig;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineRecognizer;
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineZipformer2CtcModelConfig;

import java.util.Arrays;

/**
 * Adapter for the official sherpa-onnx 1.12.13 static-link ARM64 AAR.
 * Loaded only when a session starts. No logging of recognised text, debug output off.
 */
public final class SherpaEngine implements VoiceEngine {
    private static final int SAMPLE_RATE = 16000;
    private static final int TAIL_PAD = 8000; // 0.5 s of silence after inputFinished(), measured on upstream wavs
    private static boolean nativesLoaded;

    private OnlineRecognizer recognizer;
    private OnlineStream stream;
    private final StringBuilder segments = new StringBuilder();

    public static boolean supportedAbi() {
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis != null) for (String abi : abis) if ("arm64-v8a".equals(abi)) return true;
        return false;
    }

    private static synchronized void loadNatives() {
        if (nativesLoaded) return;
        System.loadLibrary("sherpa-onnx-jni");
        nativesLoaded = true;
    }

    @Override public void open(String modelDir) {
        if (!supportedAbi()) throw new VoiceFailure(VoiceCodes.UNSUPPORTED_ABI);
        try { loadNatives(); }
        catch (Throwable t) { throw new VoiceFailure(VoiceCodes.ENGINE_FAILED); }
        java.io.File model = new java.io.File(modelDir, ModelManifest.FILE_MODEL);
        java.io.File tokens = new java.io.File(modelDir, ModelManifest.FILE_TOKENS);
        if (!model.isFile() || !tokens.isFile()) throw new VoiceFailure(VoiceCodes.NO_MODEL);
        try {
            OnlineZipformer2CtcModelConfig ctc = new OnlineZipformer2CtcModelConfig(model.getAbsolutePath());
            OnlineModelConfig modelConfig = new OnlineModelConfig();
            modelConfig.setZipformer2Ctc(ctc);
            modelConfig.setTokens(tokens.getAbsolutePath());
            modelConfig.setNumThreads(1);
            modelConfig.setDebug(false);
            modelConfig.setProvider("cpu");
            modelConfig.setModelingUnit("cjkchar");
            modelConfig.setBpeVocab("");
            FeatureConfig feat = new FeatureConfig();
            feat.setSampleRate(SAMPLE_RATE);
            feat.setFeatureDim(80);
            OnlineRecognizerConfig config = new OnlineRecognizerConfig();
            config.setFeatConfig(feat);
            config.setModelConfig(modelConfig);
            config.setDecodingMethod("greedy_search");
            config.setEnableEndpoint(true);
            recognizer = new OnlineRecognizer(null, config);
            stream = recognizer.createStream("");
        } catch (Throwable t) {
            release();
            throw new VoiceFailure(VoiceCodes.ENGINE_FAILED);
        }
    }

    @Override public void feed(float[] pcm, int length) {
        if (stream == null || recognizer == null) return;
        float[] part = pcm;
        if (length != pcm.length) part = Arrays.copyOf(pcm, length);
        stream.acceptWaveform(part, SAMPLE_RATE);
        decodeReady();
        if (recognizer.isEndpoint(stream)) {
            segments.append(recognizer.getResult(stream).getText());
            recognizer.reset(stream);
        }
        if (part != pcm) Arrays.fill(part, 0f);
    }

    private void decodeReady() {
        while (recognizer.isReady(stream)) recognizer.decode(stream);
    }

    @Override public String finish() {
        if (stream == null || recognizer == null) return "";
        stream.inputFinished();
        decodeReady();
        // Measured with upstream test wavs: without this padding the last 1-2 characters are lost.
        float[] pad = new float[TAIL_PAD];
        stream.acceptWaveform(pad, SAMPLE_RATE);
        decodeReady();
        String tail = recognizer.getResult(stream).getText();
        String text = segments.append(tail).toString().trim();
        segments.setLength(0);
        return text;
    }

    @Override public void release() {
        try { if (stream != null) stream.release(); } catch (Throwable ignored) {}
        try { if (recognizer != null) recognizer.release(); } catch (Throwable ignored) {}
        stream = null;
        recognizer = null;
        segments.setLength(0);
    }
}
