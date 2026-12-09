package com.mymusic.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/**
 * Keeps My Music alive while it plays and shows the music controls
 * in the notification bar and on the lock screen.
 */
public class PlaybackService extends Service {

    public interface Controller {
        void toggle();
        void next();
        void prev();
        void toggleRepeat();
        void cycleMode();
        void toggleFavCurrent();
    }

    static final int ID = 7;
    static final String SHOW = "show", HIDE = "hide", TOGGLE = "toggle", NEXT = "next", PREV = "prev",
            REPEAT = "repeat", FAV = "fav";

    static Controller controller;
    static Notification pending;
    static boolean wantForeground;
    static boolean running;

    /** Shows or updates the controls. Playing = sticky foreground notification; paused = can be swiped away. */
    static void update(Context c, Notification n, boolean playing) {
        pending = n;
        wantForeground = playing;
        if (playing || running) {
            Intent i = new Intent(c, PlaybackService.class).setAction(SHOW);
            try {
                if (playing && Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
                else c.startService(i);
                return;
            } catch (Exception ignored) { }
        }
        // service not allowed to start right now: just post the notification
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        try { nm.notify(ID, n); } catch (Exception ignored) { }
    }

    static void stop(Context c) {
        pending = null;
        try { c.stopService(new Intent(c, PlaybackService.class)); } catch (Exception ignored) { }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        try { nm.cancel(ID); } catch (Exception ignored) { }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent == null ? SHOW : intent.getAction();
        if (a == null) a = SHOW;
        Controller ctl = controller;
        switch (a) {
            case TOGGLE: if (ctl != null) ctl.toggle(); break;
            case NEXT: if (ctl != null) ctl.next(); break;
            case PREV: if (ctl != null) ctl.prev(); break;
            case REPEAT: if (ctl != null) ctl.cycleMode(); break;
            case FAV: if (ctl != null) ctl.toggleFavCurrent(); break;
            case HIDE: stopSelf(); return START_NOT_STICKY;
            default: show(); break;
        }
        if (ctl == null && pending == null) stopSelf();
        return START_NOT_STICKY;
    }

    void show() {
        Notification n = pending;
        if (n == null) { stopSelf(); return; }
        try {
            // a service started as foreground must always call startForeground first
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(ID, n);
        } catch (Exception e) {
            try { ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(ID, n); } catch (Exception ignored) { }
        }
        if (!wantForeground) {
            // paused: keep the controls but let the user swipe them away
            try {
                if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_DETACH);
                else stopForeground(false);
                ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(ID, n);
            } catch (Exception ignored) { }
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
