package com.mymusic.app;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** Slim 4x1 widget: song name with previous / play / next. */
public class BarWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        try { m.updateAppWidget(ids, MusicWidget.buildBar(c)); } catch (Exception ignored) { }
    }
}
