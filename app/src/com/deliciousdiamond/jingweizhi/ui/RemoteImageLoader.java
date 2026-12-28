package com.deliciousdiamond.jingweizhi.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import com.deliciousdiamond.jingweizhi.data.Http;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small async image loader with memory + disk cache for Baike cover photos. */
public final class RemoteImageLoader {
    public interface Callback {
        void onResult(boolean success);
    }

    private static volatile RemoteImageLoader instance;

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> memory;
    private final ExecutorService pool = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "atlas-image");
        t.setDaemon(true);
        return t;
    });
    private final File dir;

    private RemoteImageLoader(Context context) {
        app = context.getApplicationContext();
        dir = new File(app.getFilesDir(), "covers");
        if (!dir.exists()) dir.mkdirs();
        int maxKb = (int) Math.min(40L * 1024L, Runtime.getRuntime().maxMemory() / 1024L / 8L);
        memory = new LruCache<String, Bitmap>(maxKb) {
            @Override protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
    }

    public static RemoteImageLoader get(Context context) {
        if (instance == null) {
            synchronized (RemoteImageLoader.class) {
                if (instance == null) instance = new RemoteImageLoader(context);
            }
        }
        return instance;
    }

    public void load(String url, int targetWidthPx, ImageView view, Callback callback) {
        if (url == null || !url.startsWith("https://")) {
            if (callback != null) callback.onResult(false);
            return;
        }
        final int width = Math.max(360, Math.min(1600, targetWidthPx));
        final String key = url + "#" + width;
        Bitmap hit = memory.get(key);
        if (hit != null) {
            apply(view, url, hit, callback, 180L);
            return;
        }
        view.setTag(url);
        pool.execute(() -> {
            Bitmap bmp = null;
            try {
                File file = new File(dir, sha1(url) + ".img");
                if (file.exists()) {
                    bmp = decode(file, width);
                    if (bmp == null) file.delete();
                }
                if (bmp == null) {
                    Map<String, String> headers = new HashMap<>();
                    headers.put("Accept", "image/jpeg,image/png,image/webp,*/*");
                    if (url.contains("baidu.com") || url.contains("bcebos.com")) {
                        headers.put("Referer", "https://baike.baidu.com/");
                    }
                    byte[] data = Http.getBytes(url, headers, 5500, 11000);
                    if (data.length < 256) throw new IOException("empty image");
                    if (data.length > 12 * 1024 * 1024) throw new IOException("image too large");
                    bmp = decode(data, width);
                    if (bmp == null) throw new IOException("decode failed");
                    try (FileOutputStream out = new FileOutputStream(file)) {
                        out.write(data);
                    }
                    prune();
                }
                memory.put(key, bmp);
            } catch (Exception e) {
                // keep the placeholder cover
            }
            final Bitmap result = bmp;
            final boolean ok = result != null;
            main.post(() -> {
                if (!url.equals(view.getTag())) return;
                if (ok) {
                    view.setImageBitmap(result);
                    view.setVisibility(ImageView.VISIBLE);
                    view.setAlpha(0f);
                    view.animate().alpha(1f).setDuration(220L).start();
                }
                if (callback != null) callback.onResult(ok);
            });
        });
    }

    private void apply(ImageView view, String url, Bitmap bitmap, Callback callback, long fadeMs) {
        if (!url.equals(view.getTag())) {
            view.setTag(url);
        }
        view.setImageBitmap(bitmap);
        view.setVisibility(ImageView.VISIBLE);
        view.setAlpha(0f);
        view.animate().alpha(1f).setDuration(fadeMs).start();
        if (callback != null) callback.onResult(true);
    }

    private Bitmap decode(File file, int width) {
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] data = Http.readBytes(in);
            return decode(data, width);
        } catch (Exception e) {
            return null;
        }
    }

    private Bitmap decode(byte[] data, int targetWidth) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= targetWidth) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try {
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    private void prune() {
        File[] files = dir.listFiles();
        if (files == null || files.length <= 60) return;
        List<File> list = new ArrayList<>(Arrays.asList(files));
        list.sort(Comparator.comparingLong(File::lastModified));
        for (int i = 0; i < list.size() - 40; i++) {
            //noinspection ResultOfMethodCallIgnored
            list.get(i).delete();
        }
    }

    private static String sha1(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
