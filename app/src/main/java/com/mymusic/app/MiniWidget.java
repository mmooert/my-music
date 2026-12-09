package com.mymusic.app;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** Small 2x2 widget: the cover with a play button. */
public class MiniWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        try { m.updateAppWidget(ids, MusicWidget.buildMini(c)); } catch (Exception ignored) { }
    }
}
