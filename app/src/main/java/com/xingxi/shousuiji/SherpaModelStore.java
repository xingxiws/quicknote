package com.xingxi.shousuiji;

import android.content.Context;
import android.content.res.AssetManager;

import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineRecognizer;
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OnlineZipformer2CtcModelConfig;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Shared offline sherpa-onnx streaming recognizer. */
final class SherpaModelStore {
    private static final String MODEL_ASSET = "sherpa/model.int8.onnx";
    private static final String TOKENS_ASSET = "sherpa/tokens.txt";
    private static final long MODEL_BYTES = 26342340L;
    private static final long TOKENS_BYTES = 13366L;
    private static OnlineRecognizer cached;

    private SherpaModelStore() {
    }

    static synchronized OnlineRecognizer get(Context context) throws IOException {
        if (cached != null) return cached;
        File dir = prepareFiles(context.getApplicationContext());
        OnlineRecognizerConfig config = new OnlineRecognizerConfig();
        config.getFeatConfig().setSampleRate(16000);
        config.getFeatConfig().setFeatureDim(80);
        config.getFeatConfig().setDither(0.0f);
        OnlineModelConfig model = config.getModelConfig();
        model.setZipformer2Ctc(new OnlineZipformer2CtcModelConfig(
                new File(dir, "model.int8.onnx").getAbsolutePath()));
        model.setTokens(new File(dir, "tokens.txt").getAbsolutePath());
        model.setNumThreads(2);
        model.setProvider("cpu");
        config.setDecodingMethod("greedy_search");
        config.setEnableEndpoint(false);
        cached = new OnlineRecognizer((AssetManager) null, config);
        return cached;
    }

    private static File prepareFiles(Context context) throws IOException {
        File dir = new File(context.getFilesDir(), "sherpa");
        File model = new File(dir, "model.int8.onnx");
        File tokens = new File(dir, "tokens.txt");
        boolean ok = model.isFile() && model.length() == MODEL_BYTES
                && tokens.isFile() && tokens.length() == TOKENS_BYTES;
        if (!ok) {
            if (!dir.isDirectory() && !dir.mkdirs()) {
                throw new IOException(L10n.tr("无法创建语音模型目录"));
            }
            copyAsset(context, MODEL_ASSET, model);
            copyAsset(context, TOKENS_ASSET, tokens);
        }
        deleteRecursive(new File(context.getFilesDir(), "vosk-model-small-cn-0.22"));
        return dir;
    }

    private static void deleteRecursive(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursive(child);
            }
        }
        file.delete();
    }

    private static void copyAsset(Context context, String asset, File out) throws IOException {
        InputStream in = context.getAssets().open(asset);
        try {
            FileOutputStream os = new FileOutputStream(out);
            try {
                byte[] buffer = new byte[64 * 1024];
                int n;
                while ((n = in.read(buffer)) > 0) os.write(buffer, 0, n);
            } finally {
                os.close();
            }
        } finally {
            in.close();
        }
    }
}
