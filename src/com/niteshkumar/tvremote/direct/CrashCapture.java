package com.niteshkumar.tvremote.direct;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * v2.0.6 crash-capture (diagnostic, not a feature).
 *
 * <p>The v2.0.5 crash closed the app on a TV tap with no stack trace
 * on hand — the on-screen log is in-memory and dies with the process,
 * so the next home test could only report "it closed". This class
 * installs a global uncaught-exception handler that writes the
 * exception + full stack trace to the app-private {@code crash-log.txt}
 * (which survives the process death) and, on the next launch, the app
 * shows that file's tail in its own log so the user can paste it back.
 * The handler never swallows a crash: it always chains to the previous
 * default handler, so Android still shows the crash dialog and kills
 * the process normally. Its own file write is wrapped so a failure
 * there can never mask the original crash.</p>
 *
 * <p>Install is idempotent and process-wide: call it from every entry
 * point that can start the process (MainActivity, HidDeviceService,
 * RemoteCommandService). The formatting is pure Java so the desktop
 * tests can verify it without Android.</p>
 */
public final class CrashCapture {

    private static final String TAG = "TvRemoteCrash";
    static final String CRASH_FILE = "crash-log.txt";
    private static final int MAX_FILE_BYTES = 64 * 1024;
    private static volatile boolean installed;

    private CrashCapture() {
    }

    /** Renders one crash as text: time, thread, exception, full stack
     * trace including the cause chain. Pure Java; no Android calls. */
    public static String formatCrash(Thread thread, Throwable throwable) {
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(new Date());
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        pw.println("CRASH " + when + " thread=" + (thread == null ? "?" : thread.getName()));
        if (throwable != null) {
            throwable.printStackTrace(pw);
        } else {
            pw.println("(no exception object)");
        }
        pw.flush();
        return sw.toString();
    }

    /** Installs the global handler once per process. Safe to call
     * from any entry point, any number of times. */
    public static synchronized void install(Context context) {
        if (installed) {
            return;
        }
        installed = true;
        Context appContext = context.getApplicationContext();
        if (appContext == null) {
            appContext = context;
        }
        final Context filesContext = appContext;
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    String text = formatCrash(t, e);
                    try {
                        Log.e(TAG, text);
                    } catch (Exception ignored) {
                        // Logging must never mask the crash.
                    }
                    appendCrash(filesContext, text);
                } catch (Exception ignored) {
                    // The capture must never mask the original crash.
                }
                if (previous != null) {
                    previous.uncaughtException(t, e);
                }
            }
        });
    }

    /** Appends one formatted crash to crash-log.txt, keeping the
     * file capped (tail kept, head dropped). Never throws. */
    static void appendCrash(Context context, String text) {
        if (context == null || text == null) {
            return;
        }
        try {
            File file = new File(context.getFilesDir(), CRASH_FILE);
            String existing = readFile(file);
            String combined = existing + text + "\n";
            if (combined.length() > MAX_FILE_BYTES) {
                combined = combined.substring(combined.length() - MAX_FILE_BYTES);
            }
            FileOutputStream out = new FileOutputStream(file, false);
            try {
                out.write(combined.getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Exception ignored) {
            // Best effort only; the crash itself is unaffected.
        }
    }

    /** Returns the tail (at most maxChars) of the saved crash log,
     * or "" when there is none. Never throws. */
    public static String readLastCrash(Context context, int maxChars) {
        if (context == null || maxChars <= 0) {
            return "";
        }
        try {
            String all = readFile(new File(context.getFilesDir(), CRASH_FILE));
            if (all.length() > maxChars) {
                return all.substring(all.length() - maxChars);
            }
            return all;
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String readFile(File file) {
        if (file == null || !file.exists()) {
            return "";
        }
        try {
            FileInputStream in = new FileInputStream(file);
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                }
                return new String(out.toByteArray(), "UTF-8");
            } finally {
                in.close();
            }
        } catch (IOException ignored) {
            return "";
        }
    }
}
