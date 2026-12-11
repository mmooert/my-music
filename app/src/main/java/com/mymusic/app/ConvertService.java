package com.mymusic.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import org.json.JSONArray;

import java.util.HashMap;
import java.util.Map;

/**
 * Converts the songs waiting in line one after another, even when the app is closed.
 * Shows its progress in a notification. The line is saved, so it carries on after a restart.
 */
public class ConvertService extends Service {
    static final String CH = "convert";
    static final int NOTE = 7, DONE_NOTE = 8;
    static volatile boolean running = false;
    /** Artists → style folders, from the app, so new songs land in the right folder. */
    static volatile Map<String, Map<String, Integer>> known = new HashMap<>();
    final Handler main = new Handler(Looper.getMainLooper());

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("convert", MODE_PRIVATE); }

    /** Saves what's converting now plus everything waiting. */
    static void saveLine(Context c) {
        JSONArray a = new JSONArray();
        synchronized (MainActivity.convLine) {
            if (MainActivity.convItem != null) a.put(new JSONArray(java.util.Arrays.asList(MainActivity.convItem)));
            for (String[] it : MainActivity.convLine) a.put(new JSONArray(java.util.Arrays.asList(it)));
        }
        sp(c).edit().putString("line", a.toString()).apply();
    }

    /** After the app was closed: put the saved songs back in line. */
    static void loadLine(Context c) {
        synchronized (MainActivity.convLine) {
            if (MainActivity.converter != null || !MainActivity.convLine.isEmpty()) return;
            try {
                JSONArray a = new JSONArray(sp(c).getString("line", "[]"));
                for (int i = 0; i < a.length(); i++) {
                    JSONArray it = a.getJSONArray(i);
                    String[] s = new String[it.length()];
                    for (int k = 0; k < s.length; k++) s[k] = it.getString(k);
                    if (s.length >= 4) MainActivity.convLine.add(s);
                }
            } catch (Exception ignored) { }
        }
    }

    static boolean hasSaved(Context c) { return sp(c).getString("line", "[]").length() > 2; }

    static void start(Context c) {
        saveLine(c);
        Intent i = new Intent(c, ConvertService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Exception ignored) { } // not allowed right now: the line is saved and starts next time the app opens
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "Converting songs", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Shows the songs being converted to MP3");
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
    }

    Notification note(String title, String text, int percent, boolean ongoing) {
        Intent open = new Intent(this, MainActivity.class).setAction("mymusic.convert").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 70, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_download).setContentTitle(title).setContentText(text).setContentIntent(pi)
                .setOngoing(ongoing).setOnlyAlertOnce(true).setAutoCancel(!ongoing);
        if (ongoing) b.setProgress(100, Math.max(0, percent), percent < 0);
        return b.build();
    }

    void foreground(Notification n) {
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            else startForeground(NOTE, n);
        } catch (Exception e) { stopSelf(); }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        CrashLog.install(this);
        foreground(note("Converting songs", "Getting ready…", -1, true));
        loadLine(this);
        synchronized (MainActivity.convLine) {
            if (!running) {
                running = true;
                new Thread(this::work, "convert").start();
            }
        }
        return START_STICKY;
    }

    String waiting() {
        int n;
        synchronized (MainActivity.convLine) { n = MainActivity.convLine.size(); }
        return n == 0 ? "" : "  ·  " + n + " waiting";
    }

    void work() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        int saved = 0, failed = 0;
        while (true) {
            String[] item;
            synchronized (MainActivity.convLine) {
                if (MainActivity.convLine.isEmpty()) { running = false; break; } // decided together with adding, so no song gets stuck
                item = MainActivity.convLine.remove(0);
                MainActivity.convItem = item;
            }
            try { convertOne(item, nm); } catch (Throwable e) { // never let one song bring the app down
                MainActivity.converter = null;
                MainActivity.convItem = null;
                Converter.Result bad = new Converter.Result();
                bad.error = "Couldn't convert that one";
                MainActivity.convResult = bad;
                failed++;
                saveLine(this);
                ui();
                continue;
            }
            if (lastOk) saved++; else failed++;
        }
        finish(saved, failed, nm);
    }

    boolean lastOk = false;

    void convertOne(String[] item, NotificationManager nm) {
        {
            final Converter cv = new Converter();
            MainActivity.converter = cv;
            MainActivity.convLink = item[1];
            MainActivity.convResult = null;
            MainActivity.convStatus = "Starting…";
            MainActivity.convPercent = 0;
            saveLine(this);
            ui();
            final String name = item[1];
            Converter.Result r = cv.run(getApplicationContext(), item[0], Integer.parseInt(item[2]), item[3].equals("1"), new Converter.Listener() {
                long last = 0;
                @Override public void step(String text, int percent) {
                    long now = System.currentTimeMillis();
                    if (now - last < 300 && percent < 100) return;
                    last = now;
                    MainActivity.convStatus = text;
                    MainActivity.convPercent = percent;
                    nm.notify(NOTE, note("Converting: " + name, text + waiting(), percent, true));
                    ui();
                }
                @Override public String styleFor(String title, String artist, String genre, String fileName) {
                    MainActivity.Song s = new MainActivity.Song();
                    s.title = title; s.artist = artist; s.genre = genre; s.name = fileName;
                    String st = MainActivity.guessStyle(s, known);
                    return st == null ? "Not sure" : st;
                }
            });
            MainActivity.converter = null;
            MainActivity.convItem = null;
            MainActivity.convResult = r;
            lastOk = r.error == null;
            if (lastOk) MainActivity.convDone++;
            saveLine(this);
            main.post(() -> { MainActivity a = MainActivity.live; if (a != null) a.converted(r); });
        }
    }

    void finish(int saved, int failed, NotificationManager nm) {
        final int s = saved, f = failed;
        main.post(() -> {
            if (running) return; // a new song was added meanwhile: keep going
            stopForeground(true);
            if (MainActivity.live == null && (s > 0 || f > 0)) // app closed: tell them in a notification
                nm.notify(DONE_NOTE, note(s > 0 ? "Done: " + s + (s == 1 ? " song saved" : " songs saved") : "Couldn't convert",
                        f > 0 ? f + " couldn't be converted" : "Open My Music to listen", 100, false));
            stopSelf();
        });
    }

    void ui() {
        main.post(() -> { MainActivity a = MainActivity.live; if (a != null && a.convertUi != null) a.convertUi.run(); });
    }
}
