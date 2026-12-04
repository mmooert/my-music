package com.mymusic.app;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** Big 4x4 widget: the cover fills it, with the song name at the bottom left. */
public class CoverWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        try { m.updateAppWidget(ids, MusicWidget.buildCover(c)); } catch (Exception ignored) { }
    }
}
