package com.deliciousdiamond.jingweizhi.util;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Opt-in QA helper: renders the activity's own window into a PNG in the app-specific
 * external files folder. Only runs when the atlas-debug.flag file exists (see Diag).
 */
public final class DebugShot {
    private DebugShot() {}

    public static void capture(Activity activity, View root, String name) {
        if (!Diag.shotsEnabled() || activity == null || root == null) return;
        try {
            int w = root.getWidth(), h = root.getHeight();
            if (w <= 0 || h <= 0) {
                Diag.log("shot", "skip (zero size) " + name);
                return;
            }
            Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            root.draw(canvas);
            File dir = activity.getExternalFilesDir(null);
            if (dir == null) {
                bitmap.recycle();
                return;
            }
            if (!dir.exists()) dir.mkdirs();
            File file = new File(dir, name + ".png");
            try (FileOutputStream out = new FileOutputStream(file)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            bitmap.recycle();
            Diag.log("shot", "saved " + file.getAbsolutePath() + " " + w + "x" + h);
        } catch (Throwable t) {
            Diag.log("shot", "capture failed " + name + ": " + t);
        }
    }
}
