package com.deliciousdiamond.jingweizhi.util;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Opt-in diagnostics written to the app-specific external files folder.
 * Logging stays off unless a file named "atlas-debug.flag" exists next to the log.
 * Nothing is ever uploaded; the user or a developer can inspect/delete the log locally.
 */
public final class Diag {
    private Diag() {}

    private static boolean enabled = false;
    private static boolean shotsEnabled = false;
    private static File logFile;
    private static final SimpleDateFormat FMT = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);

    public static synchronized void init(Context context) {
        try {
            File dir = context.getApplicationContext().getExternalFilesDir(null);
            if (dir == null) return;
            if (!dir.exists()) dir.mkdirs();
            File flag = new File(dir, "atlas-debug.flag");
            File shotFlag = new File(dir, "atlas-shot.flag");
            logFile = new File(dir, "atlas-debug.log");
            enabled = flag.exists();
            shotsEnabled = shotFlag.exists();
        } catch (Exception e) {
            enabled = false;
            shotsEnabled = false;
        }
    }

    public static boolean enabled() {
        return enabled;
    }

    /** Separate, explicit opt-in for automated QA screenshots (never on for normal users). */
    public static boolean shotsEnabled() {
        return shotsEnabled;
    }

    public static synchronized void log(String tag, String message) {
        if (!enabled || logFile == null) return;
        try {
            if (logFile.length() > 300_000L) {
                //noinspection ResultOfMethodCallIgnored
                logFile.delete();
            }
            String line = FMT.format(new Date()) + " [" + tag + "] " + message + "\n";
            try (FileOutputStream out = new FileOutputStream(logFile, true);
                 OutputStreamWriter w = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
                w.write(line);
            }
        } catch (Exception ignored) {
        }
    }
}
