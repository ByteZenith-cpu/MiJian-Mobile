package fun.mijian.ime.voice;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.util.Arrays;

/** 16 kHz mono PCM16 capture. No file writing, no buffering of speech content. */
public final class AndroidRecorder implements VoiceRecorder {
    private static final int RATE = 16000;

    private final AudioManager audioManager;
    private volatile boolean stopped = true;
    private volatile AudioRecord record;
    private short[] raw;

    public AndroidRecorder(android.content.Context context) {
        audioManager = (AudioManager) context.getSystemService(android.content.Context.AUDIO_SERVICE);
    }

    @Override public synchronized boolean start() {
        stopped = false;
        int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) { release(); return false; }
        int bytes = Math.max(min * 2, 6400);
        try {
            record = new AudioRecord(MediaRecorder.AudioSource.MIC, RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bytes);
        } catch (Throwable t) { release(); return false; }
        if (record.getState() != AudioRecord.STATE_INITIALIZED) { release(); return false; }
        if (audioManager != null && audioManager.isMicrophoneMute()) {
            release();
            throw new VoiceFailure(VoiceCodes.MIC_MUTED);
        }
        try { record.startRecording(); }
        catch (Throwable t) { release(); return false; }
        if (record.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) { release(); return false; }
        raw = new short[3200];
        return true;
    }

    @Override public int read(float[] buffer) {
        AudioRecord current = record;
        short[] samples = raw;
        if (stopped || current == null || samples == null) return -1;
        int wanted = Math.min(buffer.length, samples.length);
        int n = current.read(samples, 0, wanted);
        if (n == AudioRecord.ERROR_INVALID_OPERATION || n == AudioRecord.ERROR_BAD_VALUE
                || n == AudioRecord.ERROR_DEAD_OBJECT || n < 0) return -1;
        if (n == 0) return 0;
        if (current.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) return -1;
        for (int i = 0; i < n; i++) buffer[i] = samples[i] / 32768f;
        Arrays.fill(samples, 0, n, (short) 0);
        if (stopped) { Arrays.fill(buffer, 0, n, 0f); return -1; }
        return n;
    }

    /** Called from the main thread; must never queue behind start()/release(). */
    @Override public void stop() {
        stopped = true;
        AudioRecord current = record;
        if (current == null) return;
        try { if (current.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) current.stop(); }
        catch (Throwable ignored) {}
    }

    @Override public synchronized void release() {
        stopped = true;
        AudioRecord current = record;
        record = null;
        if (current != null) {
            try { current.stop(); } catch (Throwable ignored) {}
            try { current.release(); } catch (Throwable ignored) {}
        }
        if (raw != null) { Arrays.fill(raw, (short) 0); raw = null; }
    }
}
