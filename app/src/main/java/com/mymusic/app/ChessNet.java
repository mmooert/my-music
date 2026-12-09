package com.mymusic.app;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Online chess between two phones on any internet connection.
 * Both phones join the same "room" (a game code) on ntfy.sh, a free public message relay that needs no account.
 * Each move is a tiny message; the whole game can be replayed from the room if the app is reopened.
 */
final class ChessNet {
    interface Listener { void onMessage(JSONObject msg); void onLink(boolean up); }

    static final String BASE = "https://ntfy.sh/";
    final String topic;
    final Listener listener;
    final Handler main = new Handler(Looper.getMainLooper());
    volatile boolean running = false;
    volatile String lastId = null;
    volatile HttpURLConnection conn;

    ChessNet(String code, Listener l) {
        topic = "mymusic-chess-" + code.toLowerCase(java.util.Locale.ROOT);
        listener = l;
    }

    static String newCode() {
        String abc = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O or 1/I
        java.security.SecureRandom r = new java.security.SecureRandom();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 6; i++) b.append(abc.charAt(r.nextInt(abc.length())));
        return b.toString();
    }

    /** Listens to the room; the first time it gets the whole history, so the game can be rebuilt. */
    void start() {
        if (running) return;
        running = true;
        new Thread(() -> {
            while (running) {
                boolean up = false;
                try {
                    String since = lastId == null ? "all" : lastId;
                    HttpURLConnection c = (HttpURLConnection) new URL(BASE + topic + "/json?since=" + since).openConnection();
                    conn = c;
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(90000); // the relay sends a keep-alive about every 45 s
                    c.setRequestProperty("User-Agent", "MyMusic chess");
                    try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                        up = true;
                        main.post(() -> listener.onLink(true));
                        String line;
                        while (running && (line = in.readLine()) != null) {
                            if (line.trim().isEmpty()) continue;
                            JSONObject ev = new JSONObject(line);
                            if (!"message".equals(ev.optString("event"))) continue;
                            lastId = ev.optString("id", lastId);
                            try {
                                JSONObject msg = new JSONObject(ev.optString("message", "{}"));
                                main.post(() -> { if (running) listener.onMessage(msg); });
                            } catch (Exception ignored) { } // not one of ours
                        }
                    } finally { c.disconnect(); }
                } catch (Exception ignored) { }
                if (running) {
                    if (up) main.post(() -> listener.onLink(false));
                    try { Thread.sleep(2500); } catch (InterruptedException ignored) { }
                }
            }
        }, "chess-net").start();
    }

    void send(JSONObject msg) {
        final String body = msg.toString();
        new Thread(() -> {
            for (int attempt = 0; attempt < 4; attempt++) {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(BASE + topic).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(15000);
                    c.setRequestMethod("POST");
                    c.setDoOutput(true);
                    c.setRequestProperty("User-Agent", "MyMusic chess");
                    try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes("UTF-8")); }
                    int code = c.getResponseCode();
                    c.disconnect();
                    if (code >= 200 && code < 300) return;
                } catch (Exception ignored) { }
                try { Thread.sleep(1500L * (attempt + 1)); } catch (InterruptedException ignored) { }
            }
            main.post(() -> listener.onLink(false));
        }, "chess-send").start();
    }

    void stop() {
        running = false;
        HttpURLConnection c = conn;
        if (c != null) new Thread(c::disconnect).start();
    }
}
