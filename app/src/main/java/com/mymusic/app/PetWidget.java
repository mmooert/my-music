package com.mymusic.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;

/** Home-screen pet: feed it and play with it every day, or it gets hungry, sad, and finally dies. */
public class PetWidget extends AppWidgetProvider {
    static final String FEED = "com.mymusic.app.pet.FEED", PLAY = "com.mymusic.app.pet.PLAY", WASH = "com.mymusic.app.pet.WASH",
            CUDDLE = "com.mymusic.app.pet.CUDDLE", TREAT = "com.mymusic.app.pet.TREAT", SLEEP = "com.mymusic.app.pet.SLEEP";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        try { m.updateAppWidget(ids, build(c)); } catch (Exception ignored) { }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String a = i.getAction();
        if (a != null && a.startsWith("com.mymusic.app.pet.")) {
            PetCare pet = new PetCare(c);
            if (!pet.adopted || !pet.alive) { // open the app to adopt / start over
                c.startActivity(new Intent(c, MainActivity.class).setAction("mymusic.pet").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
            String msg;
            switch (a) {
                case FEED: msg = pet.feed(); break;
                case PLAY: msg = pet.play(); break;
                case WASH: msg = pet.wash(); break;
                case CUDDLE: msg = pet.cuddle(); break;
                case TREAT: msg = pet.treat(); break;
                case SLEEP: msg = pet.sleepToggle(); break;
                default: return;
            }
            try { Toast.makeText(c, msg, Toast.LENGTH_SHORT).show(); } catch (Exception ignored) { }
            push(c);
        }
    }

    static void push(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, PetWidget.class));
            if (ids != null && ids.length > 0) m.updateAppWidget(ids, build(c));
        } catch (Exception ignored) { }
    }

    static RemoteViews build(Context c) {
        PetCare pet = new PetCare(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_pet);
        MusicWidget.themeBg(c, v, R.id.p_bg, 220, 300);
        int px = (int) (120 * c.getResources().getDisplayMetrics().density);
        boolean night = java.time.LocalTime.now().getHour() >= 23 || java.time.LocalTime.now().getHour() < 7;
        v.setImageViewBitmap(R.id.p_pet, PetArt.bitmap(px, pet.kind, pet.adopted && !pet.alive,
                pet.alive && (pet.asleep || (night && !pet.sad())), pet.sad(), pet.happyNow(), pet.dirty(),
                pet.alive ? pet.hat() : "none", pet.alive ? pet.outfit() : "none", pet.adopted ? pet.stageScale() : 1f));
        v.setTextViewText(R.id.p_name, pet.adopted ? pet.name : "My pet");
        v.setTextViewText(R.id.p_streak, pet.adopted && pet.alive ? "Streak " + pet.streak + (pet.best > pet.streak ? "  ·  best " + pet.best : "") : "");
        v.setTextViewText(R.id.p_status, pet.status());
        boolean show = pet.adopted && pet.alive;
        v.setViewVisibility(R.id.p_bars, show ? View.VISIBLE : View.GONE);
        v.setProgressBar(R.id.p_food, 100, Math.round(pet.hunger), false);
        v.setProgressBar(R.id.p_fun, 100, Math.round(pet.happy), false);
        v.setProgressBar(R.id.p_clean, 100, Math.round(pet.clean), false);
        v.setProgressBar(R.id.p_energy, 100, Math.round(pet.energy), false);
        v.setTextViewText(R.id.p_feed, show ? "Feed" : pet.adopted ? "Start over" : "Adopt");
        v.setTextViewText(R.id.p_sleep, pet.asleep ? "Wake" : "Sleep");
        v.setViewVisibility(R.id.p_row2, show ? View.VISIBLE : View.GONE);
        for (int id : new int[]{R.id.p_play, R.id.p_wash}) v.setViewVisibility(id, show ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.p_gift, pet.giftWaiting() ? View.VISIBLE : View.GONE);
        v.setOnClickPendingIntent(R.id.p_gift, MusicWidget.open(c, "pet", 54));
        v.setOnClickPendingIntent(R.id.p_feed, bc(c, FEED, 51));
        v.setOnClickPendingIntent(R.id.p_play, bc(c, PLAY, 52));
        v.setOnClickPendingIntent(R.id.p_wash, bc(c, WASH, 55));
        v.setOnClickPendingIntent(R.id.p_cuddle, bc(c, CUDDLE, 56));
        v.setOnClickPendingIntent(R.id.p_treat, bc(c, TREAT, 57));
        v.setOnClickPendingIntent(R.id.p_sleep, bc(c, SLEEP, 58));
        v.setOnClickPendingIntent(R.id.p_pet, MusicWidget.open(c, "pet", 53));
        return v;
    }

    static PendingIntent bc(Context c, String action, int req) {
        Intent i = new Intent(c, PetWidget.class).setAction(action);
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
