package com.mymusic.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.widget.RemoteViews;

/** Home-screen widget: now playing, play/skip buttons and shortcut tiles. */
public class MusicWidget extends AppWidgetProvider {

    static String title, artist;
    static Bitmap art, bigArt;
    static boolean playing;

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        try { m.updateAppWidget(ids, build(c)); } catch (Exception ignored) { }
    }

    /** Called by the app whenever the song, play state or theme changes. */
    static void set(Context c, String t, String a, Bitmap b, Bitmap big, boolean p, int accent) {
        title = t; artist = a; art = b; bigArt = big; playing = p;
        prefs(c).edit().putString("t", t).putString("a", a).putInt("acc", accent).apply();
        push(c);
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("widget", Context.MODE_PRIVATE); }

    /** The app's theme, so widgets can show a still picture of its moving background. */
    static void setTheme(Context c, String name, int bg, int acc, int acc2, int ink, boolean light, boolean on) {
        SharedPreferences sp = prefs(c);
        String key = name + "|" + on;
        if (key.equals(sp.getString("theme_key", ""))) return;
        sp.edit().putString("theme_key", key).putString("theme", name).putInt("t_bg", bg).putInt("t_acc", acc)
                .putInt("t_acc2", acc2).putInt("t_ink", ink).putBoolean("t_light", light).putBoolean("t_on", on).apply();
        bgCache.clear();
        push(c);
        PetWidget.push(c);
    }

    static final java.util.Map<String, Bitmap> bgCache = new java.util.HashMap<>();

    /** Puts the theme picture behind a widget (dark themes); otherwise keeps the accent colour. */
    static void themeBg(Context c, RemoteViews v, int viewId, int wDp, int hDp) {
        SharedPreferences sp = prefs(c);
        if (sp.getBoolean("t_on", false) && !sp.getBoolean("t_light", false)) {
            try {
                String key = sp.getString("theme", "") + wDp + "x" + hDp;
                Bitmap b = bgCache.get(key);
                if (b == null) {
                    float dens = Math.min(2f, c.getResources().getDisplayMetrics().density); // keep the picture small
                    b = ThemeFx.snapshot(c, MainActivity.effectFor(sp.getString("theme", "")), sp.getInt("t_bg", 0xFF111111),
                            sp.getInt("t_acc", 0xFFFF4F6D), sp.getInt("t_acc2", 0xFFFF8A5C), sp.getInt("t_ink", 0xFFFFFFFF), false,
                            (int) (wDp * dens), (int) (hDp * dens), 22 * dens);
                    bgCache.put(key, b);
                }
                v.setImageViewBitmap(viewId, b);
                v.setInt(viewId, "setColorFilter", 0);
                return;
            } catch (Exception ignored) { }
        }
        v.setImageViewResource(viewId, R.drawable.w_bg);
        v.setInt(viewId, "setColorFilter", sp.getInt(sp.contains("t_acc") ? "t_acc" : "acc", 0xFFFF4F6D));
    }

    static void push(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, MusicWidget.class));
            if (ids != null && ids.length > 0) m.updateAppWidget(ids, build(c));
            int[] big = m.getAppWidgetIds(new ComponentName(c, CoverWidget.class));
            if (big != null && big.length > 0) m.updateAppWidget(big, buildCover(c));
            int[] mini = m.getAppWidgetIds(new ComponentName(c, MiniWidget.class));
            if (mini != null && mini.length > 0) m.updateAppWidget(mini, buildMini(c));
            int[] bar = m.getAppWidgetIds(new ComponentName(c, BarWidget.class));
            if (bar != null && bar.length > 0) m.updateAppWidget(bar, buildBar(c));
        } catch (Exception ignored) { }
    }

    static RemoteViews buildCover(Context c) {
        SharedPreferences sp = prefs(c);
        boolean alive = PlaybackService.controller != null;
        String t = title != null ? title : sp.getString("t", "My Music");
        String a = title != null ? artist : sp.getString("a", "Tap to play");
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_cover);
        themeBg(c, v, R.id.c_bg, 260, 260);
        v.setTextViewText(R.id.c_title, t);
        v.setTextViewText(R.id.c_artist, a);
        Bitmap b = bigArt != null ? bigArt : art;
        if (alive && b != null) {
            v.setImageViewBitmap(R.id.c_cover, b);
            v.setViewVisibility(R.id.c_cover, android.view.View.VISIBLE);
            v.setViewVisibility(R.id.c_record, android.view.View.GONE);
        } else {
            v.setViewVisibility(R.id.c_cover, android.view.View.GONE);
            v.setViewVisibility(R.id.c_record, android.view.View.VISIBLE);
        }
        v.setImageViewResource(R.id.c_play, alive && playing ? R.drawable.w_pause : R.drawable.w_play);
        v.setOnClickPendingIntent(R.id.c_root, alive ? svc(c, PlaybackService.TOGGLE, 41) : open(c, "autoplay", 42));
        return v;
    }

    static RemoteViews buildMini(Context c) {
        SharedPreferences sp = prefs(c);
        boolean alive = PlaybackService.controller != null;
        String t = title != null ? title : sp.getString("t", "My Music");
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_mini);
        themeBg(c, v, R.id.m_bg, 160, 160);
        v.setTextViewText(R.id.m_title, t);
        Bitmap b = bigArt != null ? bigArt : art;
        boolean show = alive && b != null;
        if (show) v.setImageViewBitmap(R.id.m_cover, b);
        v.setViewVisibility(R.id.m_cover, show ? android.view.View.VISIBLE : android.view.View.GONE);
        v.setViewVisibility(R.id.m_record, show ? android.view.View.GONE : android.view.View.VISIBLE);
        v.setImageViewResource(R.id.m_play, alive && playing ? R.drawable.w_pause : R.drawable.w_play);
        v.setOnClickPendingIntent(R.id.m_play, alive ? svc(c, PlaybackService.TOGGLE, 61) : open(c, "autoplay", 62));
        v.setOnClickPendingIntent(R.id.m_root, open(c, "player", 63));
        return v;
    }

    static RemoteViews buildBar(Context c) {
        SharedPreferences sp = prefs(c);
        boolean alive = PlaybackService.controller != null;
        String t = title != null ? title : sp.getString("t", "My Music");
        String a = title != null ? artist : sp.getString("a", "Tap play to start");
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_bar);
        themeBg(c, v, R.id.b_bg, 300, 70);
        v.setTextViewText(R.id.b_title, t);
        v.setTextViewText(R.id.b_artist, a);
        if (alive && art != null) v.setImageViewBitmap(R.id.b_cover, art);
        else v.setImageViewResource(R.id.b_cover, R.drawable.w_note);
        v.setImageViewResource(R.id.b_play, alive && playing ? R.drawable.w_pause : R.drawable.w_play);
        v.setOnClickPendingIntent(R.id.b_prev, alive ? svc(c, PlaybackService.PREV, 71) : open(c, "autoplay", 74));
        v.setOnClickPendingIntent(R.id.b_play, alive ? svc(c, PlaybackService.TOGGLE, 72) : open(c, "autoplay", 75));
        v.setOnClickPendingIntent(R.id.b_next, alive ? svc(c, PlaybackService.NEXT, 73) : open(c, "autoplay", 76));
        v.setOnClickPendingIntent(R.id.b_now, open(c, "player", 77));
        return v;
    }

    static RemoteViews build(Context c) {
        SharedPreferences sp = prefs(c);
        boolean alive = PlaybackService.controller != null;
        String t = title != null ? title : sp.getString("t", "My Music");
        String a = title != null ? artist : sp.getString("a", "Tap play to start");
        if (!alive && title == null && sp.getString("t", null) != null) a = "Tap play to continue";

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        themeBg(c, v, R.id.w_bg, 300, 150);
        v.setTextViewText(R.id.w_title, t);
        v.setTextViewText(R.id.w_artist, a);
        if (alive && art != null) {
            v.setImageViewBitmap(R.id.w_cover, art);
            v.setViewPadding(R.id.w_cover, 0, 0, 0, 0);
        } else {
            v.setImageViewResource(R.id.w_cover, R.drawable.w_note);
            int p = (int) (18 * c.getResources().getDisplayMetrics().density);
            v.setViewPadding(R.id.w_cover, p, p, p, p);
        }
        v.setImageViewResource(R.id.w_play, alive && playing ? R.drawable.w_pause : R.drawable.w_play);

        if (alive) {
            v.setOnClickPendingIntent(R.id.w_prev, svc(c, PlaybackService.PREV, 11));
            v.setOnClickPendingIntent(R.id.w_play, svc(c, PlaybackService.TOGGLE, 12));
            v.setOnClickPendingIntent(R.id.w_next, svc(c, PlaybackService.NEXT, 13));
        } else {
            // app is closed: these open it and start the music
            v.setOnClickPendingIntent(R.id.w_prev, open(c, "autoplay", 21));
            v.setOnClickPendingIntent(R.id.w_play, open(c, "autoplay", 22));
            v.setOnClickPendingIntent(R.id.w_next, open(c, "autoplay", 23));
        }
        v.setOnClickPendingIntent(R.id.w_now, open(c, "open", 30));
        v.setOnClickPendingIntent(R.id.w_albums, open(c, "albums", 31));
        v.setOnClickPendingIntent(R.id.w_shuffle, open(c, "shuffle", 32));
        v.setOnClickPendingIntent(R.id.w_recent, open(c, "recent", 33));
        v.setOnClickPendingIntent(R.id.w_favs, open(c, "favs", 34));
        return v;
    }

    static PendingIntent svc(Context c, String action, int req) {
        Intent i = new Intent(c, PlaybackService.class).setAction(action);
        return PendingIntent.getService(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static PendingIntent open(Context c, String what, int req) {
        Intent i = new Intent(c, MainActivity.class).setAction("mymusic." + what)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
