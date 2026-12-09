package com.mymusic.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The online chess game, saved so it survives the app closing; and the "your opponent played…" messages. */
final class ChessStore {
    static final String CHANNEL = "chess";
    static final int JOB_ID = 7301, NOTE_ID = 7302;
    final SharedPreferences sp;

    ChessStore(Context c) { sp = c.getSharedPreferences("chess", Context.MODE_PRIVATE); }

    boolean active() { return sp.getString("code", null) != null; }
    String code() { return sp.getString("code", null); }
    boolean white() { return sp.getBoolean("white", true); }
    boolean joined() { return sp.getBoolean("joined", false); }
    String result() { return sp.getString("result", ""); }
    String lastId() { return sp.getString("last", null); }
    int notified() { return sp.getInt("notified", -1); }

    String me() {
        String id = sp.getString("me", null);
        if (id == null) { id = Long.toString(new java.security.SecureRandom().nextLong() & Long.MAX_VALUE, 36); sp.edit().putString("me", id).apply(); }
        return id;
    }

    List<String> moves() {
        String m = sp.getString("moves", "").trim();
        return m.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(m.split(" ")));
    }

    void start(String code, boolean white) {
        sp.edit().putString("code", code).putBoolean("white", white).putBoolean("joined", false)
                .putString("moves", "").remove("last").putString("result", "").putInt("notified", -1).apply();
    }

    void saveMoves(List<String> mv) { sp.edit().putString("moves", String.join(" ", mv)).apply(); }
    void setJoined() { sp.edit().putBoolean("joined", true).apply(); }
    void setLast(String id) { if (id != null) sp.edit().putString("last", id).apply(); }
    void setResult(String r) { sp.edit().putString("result", r).apply(); }
    void setNotified(int ply) { sp.edit().putInt("notified", ply).apply(); }
    void clear() { sp.edit().remove("code").remove("moves").remove("last").remove("result").remove("joined").apply(); }

    Chess board() {
        Chess c = new Chess();
        for (String m : moves()) if (!c.play(m)) break;
        return c;
    }

    /**
     * Handles one message from the room. Returns a sentence to tell the player about the opponent's move
     * (or that they joined/resigned), or null.
     */
    String handle(JSONObject msg) {
        String t = msg.optString("t"), from = msg.optString("from");
        boolean mine = from.equals(me());
        if (t.equals("hello") || t.equals("hi")) {
            if (!mine && !joined()) { setJoined(); return "Your friend joined the chess game. " + (white() ? "Your move!" : "White moves first."); }
            return null;
        }
        if (t.equals("resign")) {
            if (result().isEmpty()) { setResult(mine ? "lost" : "won"); return mine ? null : "Your opponent resigned. You win!"; }
            return null;
        }
        if (t.equals("move")) {
            List<String> mv = moves();
            int n = msg.optInt("n", -1);
            if (n != mv.size()) return null; // already have it (or out of order)
            Chess before = board();
            String uci = msg.optString("m");
            Chess.Move found = null;
            for (Chess.Move m : before.legal()) if (m.uci().equals(uci)) found = m;
            if (found == null) return null;
            mv.add(uci);
            saveMoves(mv);
            if (!mine) setJoined();
            if (mine) return null;
            Chess after = before.copy(); after.apply(found);
            String res = after.result();
            String line = "Your opponent plays " + ChessCoach.describe(before, found);
            String judge = res.isEmpty() ? ChessCoach.judge(before, found) : "";
            if (!res.isEmpty()) {
                setResult(res.equals("checkmate") ? "lost" : "draw");
                line += res.equals("checkmate") ? " You lost this one." : " It's a draw.";
            }
            return line + (judge.isEmpty() ? "" : " " + judge);
        }
        return null;
    }

    static void notify(Context c, String text) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null)
                nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Chess moves", NotificationManager.IMPORTANCE_DEFAULT));
            Intent open = new Intent(c, MainActivity.class).setAction("mymusic.chess")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 7303, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(R.drawable.ic_chess)
                    .setContentTitle("Chess")
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(NOTE_ID, n);
        } catch (Exception ignored) { } // no notification permission: nothing to do
    }

    /** While a game is on, the phone checks for new moves about every 15 minutes even if the app is closed. */
    static void schedule(Context c, boolean on) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (!on) { js.cancel(JOB_ID); return; }
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(c, ChessJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(15 * 60 * 1000L)
                    .build();
            js.schedule(job);
        } catch (Exception ignored) { }
    }
}
