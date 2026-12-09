package com.mymusic.app;

import android.app.job.JobParameters;
import android.app.job.JobService;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** Runs every ~15 minutes while an online chess game is on: fetches new moves and tells you about them. */
public class ChessJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try { check(); } catch (Exception ignored) { }
            jobFinished(params, false);
        }, "chess-job").start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }

    void check() throws Exception {
        if (MainActivity.chessLive) return; // the app is open and already listening
        ChessStore st = new ChessStore(this);
        if (!st.active() || !st.result().isEmpty()) { ChessStore.schedule(this, false); return; }
        String since = st.lastId() == null ? "all" : st.lastId();
        HttpURLConnection c = (HttpURLConnection) new URL(ChessNet.BASE + "mymusic-chess-" + st.code().toLowerCase(java.util.Locale.ROOT)
                + "/json?poll=1&since=" + since).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "MyMusic chess");
        String say = null;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                JSONObject ev = new JSONObject(line);
                if (!"message".equals(ev.optString("event"))) continue;
                st.setLast(ev.optString("id", null));
                try {
                    String s = st.handle(new JSONObject(ev.optString("message", "{}")));
                    if (s != null) say = s;
                } catch (Exception ignored) { }
            }
        } finally { c.disconnect(); }
        int ply = st.moves().size();
        if (say != null && ply > st.notified()) {
            st.setNotified(ply);
            ChessStore.notify(this, say);
        }
    }
}
