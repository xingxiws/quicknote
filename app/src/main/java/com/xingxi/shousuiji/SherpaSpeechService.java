package com.xingxi.shousuiji;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;

import com.k2fsa.sherpa.onnx.OnlineRecognizer;
import com.k2fsa.sherpa.onnx.OnlineStream;

import org.json.JSONObject;

/** Microphone capture and streaming recognition through the bundled sherpa-onnx model. */
final class SherpaSpeechService {
    interface RecognitionListener {
        void onPartialResult(String hypothesis);
        void onResult(String hypothesis);
        void onFinalResult(String hypothesis);
        void onError(Exception e);
        void onTimeout();
    }

    private static final int SAMPLE_RATE = 16000;
    private static final int CHUNK_SAMPLES = 1600;

    private final OnlineRecognizer recognizer;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile RecognitionListener listener;
    private volatile boolean stopRequested;
    private volatile boolean cancelled;
    private volatile Thread worker;

    SherpaSpeechService(OnlineRecognizer recognizer, float sampleRate) {
        this.recognizer = recognizer;
    }

    boolean startListening(RecognitionListener listener) {
        if (recognizer == null) return false;
        Thread old = worker;
        if (old != null && old.isAlive()) return false;
        this.listener = listener;
        stopRequested = false;
        cancelled = false;
        Thread t = new Thread(this::runWorker, "sherpa-voice");
        worker = t;
        t.start();
        return true;
    }

    void stop() {
        stopRequested = true;
    }

    void cancel() {
        cancelled = true;
        stopRequested = true;
    }

    void shutdown() {
        cancel();
        Thread t = worker;
        if (t != null && t != Thread.currentThread()) {
            try {
                t.join(1200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void runWorker() {
        OnlineStream stream = null;
        AudioRecord record = null;
        boolean recordingStarted = false;
        try {
            stream = recognizer.createStream("");
            record = createRecorder();
            record.startRecording();
            recordingStarted = true;
            String lastText = "";
            short[] pcm = new short[CHUNK_SAMPLES];
            while (!stopRequested && !cancelled) {
                int n = record.read(pcm, 0, pcm.length);
                if (n < 0) {
                    throw new IllegalStateException(L10n.tr("录音读取失败"));
                }
                if (n == 0) continue;
                float[] samples = new float[n];
                for (int i = 0; i < n; i++) samples[i] = pcm[i] / 32768.0f;
                stream.acceptWaveform(samples, SAMPLE_RATE);
                while (recognizer.isReady(stream)) recognizer.decode(stream);
                String text = recognizer.getResult(stream).getText();
                if (text == null) text = "";
                if (!text.isEmpty() && !text.equals(lastText)) {
                    lastText = text;
                    postPartial(text);
                }
            }
            if (!cancelled) {
                stream.inputFinished();
                while (recognizer.isReady(stream)) recognizer.decode(stream);
                String finalText = recognizer.getResult(stream).getText();
                if (finalText == null) finalText = "";
                postFinal(finalText);
            }
        } catch (Throwable t) {
            if (!cancelled) postError(t);
        } finally {
            if (record != null) {
                try {
                    if (recordingStarted) record.stop();
                } catch (Throwable ignored) {
                }
                try {
                    record.release();
                } catch (Throwable ignored) {
                }
            }
            if (stream != null) {
                try {
                    stream.release();
                } catch (Throwable ignored) {
                }
            }
            stopRequested = true;
        }
    }

    private AudioRecord createRecorder() {
        int min = AudioRecord.getMinBufferSize(
                SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) min = SAMPLE_RATE * 2;
        int bufferBytes = Math.max(min * 2, CHUNK_SAMPLES * 2 * 2);
        AudioRecord r = null;
        try {
            r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, bufferBytes);
        } catch (Throwable ignored) {
        }
        if (r == null || r.getState() != AudioRecord.STATE_INITIALIZED) {
            if (r != null) r.release();
            r = new AudioRecord(MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, bufferBytes);
        }
        if (r.getState() != AudioRecord.STATE_INITIALIZED) {
            r.release();
            throw new IllegalStateException(L10n.tr("麦克风没有准备好"));
        }
        return r;
    }

    private void postPartial(final String text) {
        if (cancelled) return;
        final String message = message("partial", text);
        mainHandler.post(() -> {
            RecognitionListener l = listener;
            if (!cancelled && l != null) l.onPartialResult(message);
        });
    }

    private void postFinal(final String text) {
        if (cancelled) return;
        final String message = message("text", text);
        mainHandler.post(() -> {
            RecognitionListener l = listener;
            if (!cancelled && l != null) l.onFinalResult(message);
        });
    }

    private void postError(final Throwable t) {
        if (cancelled) return;
        final Exception error = (t instanceof Exception) ? (Exception) t : new RuntimeException(t);
        mainHandler.post(() -> {
            RecognitionListener l = listener;
            if (!cancelled && l != null) l.onError(error);
        });
    }

    private static String message(String key, String value) {
        try {
            JSONObject obj = new JSONObject();
            obj.put(key, value == null ? "" : value);
            return obj.toString();
        } catch (Exception e) {
            return "{}";
        }
    }
}
