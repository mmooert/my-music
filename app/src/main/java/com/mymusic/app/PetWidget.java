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
    static final String FEED = "com.mymusic.app.pet.FEED", PLAY = "com.mymusic.app.pet.PLAY";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        try { m.updateAppWidget(ids, build(c)); } catch (Exception ignored) { }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String a = i.getAction();
        if (FEED.equals(a) || PLAY.equals(a)) {
            PetCare pet = new PetCare(c);
            if (!pet.adopted || !pet.alive) { // open the app to adopt / start over
                c.startActivity(new Intent(c, MainActivity.class).setAction("mymusic.pet").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
            String msg = FEED.equals(a) ? pet.feed() : pet.play();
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
        v.setInt(R.id.p_bg, "setColorFilter", MusicWidget.prefs(c).getInt("acc", 0xFFFF4F6D));
        int px = (int) (120 * c.getResources().getDisplayMetrics().density);
        boolean night = java.time.LocalTime.now().getHour() >= 23 || java.time.LocalTime.now().getHour() < 7;
        v.setImageViewBitmap(R.id.p_pet, PetArt.bitmap(px, pet.kind, pet.adopted && !pet.alive,
                pet.alive && (pet.asleep || (night && !pet.sad())), pet.sad(), pet.happyNow(), pet.dirty()));
        v.setTextViewText(R.id.p_name, pet.adopted ? pet.name : "My pet");
        v.setTextViewText(R.id.p_streak, pet.adopted && pet.alive ? "Streak " + pet.streak + (pet.best > pet.streak ? "  ·  best " + pet.best : "") : "");
        v.setTextViewText(R.id.p_status, pet.status());
        boolean show = pet.adopted && pet.alive;
        v.setViewVisibility(R.id.p_bars, show ? View.VISIBLE : View.GONE);
        v.setProgressBar(R.id.p_food, 100, Math.round(pet.hunger), false);
        v.setProgressBar(R.id.p_fun, 100, Math.round(pet.happy), false);
        v.setTextViewText(R.id.p_feed, show ? "Feed" : pet.adopted ? "Start over" : "Adopt");
        v.setViewVisibility(R.id.p_play, show ? View.VISIBLE : View.GONE);
        v.setOnClickPendingIntent(R.id.p_feed, bc(c, FEED, 51));
        v.setOnClickPendingIntent(R.id.p_play, bc(c, PLAY, 52));
        v.setOnClickPendingIntent(R.id.p_pet, MusicWidget.open(c, "pet", 53));
        return v;
    }

    static PendingIntent bc(Context c, String action, int req) {
        Intent i = new Intent(c, PetWidget.class).setAction(action);
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
