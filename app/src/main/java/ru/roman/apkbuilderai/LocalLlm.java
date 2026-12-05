package ru.roman.apkbuilderai;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;

public final class LocalLlm {
    private static final String MODEL_ASSET = "qwen2.5-coder-0.5b-instruct-q4_0.gguf";
    private static final long MIN_MODEL_BYTES = 400L * 1024L * 1024L;
    private long handle;

    public interface ProgressListener {
        void onProgress(long copied, long total);
    }

    static {
        System.loadLibrary("local_llm");
    }

    public synchronized void loadFromAssets(Context context, ProgressListener listener) throws Exception {
        if (handle != 0) return;
        File dir = new File(context.getFilesDir(), "models");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Не удалось создать папку модели");
        File model = new File(dir, MODEL_ASSET);
        if (!model.exists() || model.length() < MIN_MODEL_BYTES) {
            if (model.exists() && !model.delete()) throw new IOException("Не удалось удалить неполную модель");
            File temp = new File(dir, MODEL_ASSET + ".part");
            if (temp.exists()) temp.delete();
            try (InputStream in = context.getAssets().open(MODEL_ASSET);
                 FileOutputStream out = new FileOutputStream(temp)) {
                long total = in.available();
                long copied = 0;
                long lastReport = 0;
                byte[] buffer = new byte[1024 * 1024];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    out.write(buffer, 0, count);
                    copied += count;
                    if (listener != null && (copied - lastReport >= 8L * 1024L * 1024L || copied == total)) {
                        listener.onProgress(copied, total);
                        lastReport = copied;
                    }
                }
                out.flush();
                if (copied < MIN_MODEL_BYTES) throw new IOException("Файл модели неполный: " + copied + " байт");
            } catch (Exception e) {
                temp.delete();
                throw e;
            }
            if (!temp.renameTo(model)) {
                temp.delete();
                throw new IOException("Не удалось сохранить файл модели");
            }
        }
        handle = nativeLoad(model.getAbsolutePath(), 2048, 2);
        if (handle == 0) throw new IOException("llama.cpp не смог загрузить GGUF-модель");
    }

    public synchronized String generate(String prompt, int maxTokens) throws Exception {
        if (handle == 0) throw new IOException("Модель ещё не загружена");
        String result = nativeGenerate(handle, prompt, maxTokens);
        if (result == null || result.trim().isEmpty()) throw new IOException("Модель вернула пустой ответ");
        return result;
    }

    public synchronized void close() {
        if (handle != 0) {
            nativeFree(handle);
            handle = 0;
        }
    }

    private static native long nativeLoad(String modelPath, int contextSize, int threads);
    private static native String nativeGenerate(long handle, String prompt, int maxTokens);
    private static native void nativeFree(long handle);
}
