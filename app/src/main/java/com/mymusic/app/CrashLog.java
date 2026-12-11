package com.mymusic.app;

import android.content.Context;
import android.os.Build;

import java.io.PrintWriter;
import java.io.StringWriter;

/** If the app ever closes unexpectedly, this writes down what went wrong, so the next start can show it (and you can send it). */
final class CrashLog {
    static volatile boolean installed = false;

    static void install(Context c) {
        if (installed) return;
        installed = true;
        final Context app = c.getApplicationContext();
        final Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((th, e) -> {
            try {
                StringWriter sw = new StringWriter();
                e.printStackTrace(new PrintWriter(sw));
                String v = "?";
                try { v = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName; } catch (Exception ignored) { }
                String text = "My Music " + v + " on " + Build.MANUFACTURER + " " + Build.MODEL + " (Android " + Build.VERSION.RELEASE + ")\n"
                        + "Where: " + th.getName() + "\n" + sw;
                if (text.length() > 6000) text = text.substring(0, 6000);
                app.getSharedPreferences("crash", Context.MODE_PRIVATE).edit().putString("last", text).commit(); // saved right now, before closing
            } catch (Throwable ignored) { }
            if (before != null) before.uncaughtException(th, e);
        });
    }

    static String take(Context c) {
        android.content.SharedPreferences sp = c.getSharedPreferences("crash", Context.MODE_PRIVATE);
        String s = sp.getString("last", null);
        if (s != null) sp.edit().remove("last").apply();
        return s;
    }
}
