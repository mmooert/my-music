package com.mymusic.app;

import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Iterator;
import java.util.List;

/**
 * Remembers what you listen to: plays and listening time per song, all time and per year.
 * Songs are keyed by file name + size, so the numbers survive a backup restore on another phone.
 * Kept in the main settings (so backups include it) and saved every half minute.
 */
final class Stats {
    final SharedPreferences sp;
    JSONObject root;
    boolean dirty = false;
    long lastSave = 0;

    Stats(SharedPreferences sp) {
        this.sp = sp;
        try { root = new JSONObject(sp.getString("stats_json", "{}")); } catch (Exception e) { root = new JSONObject(); }
    }

    static int year() { return Calendar.getInstance().get(Calendar.YEAR); }

    JSONObject map(String k) {
        JSONObject o = root.optJSONObject(k);
        if (o == null) { o = new JSONObject(); try { root.put(k, o); } catch (Exception ignored) { } }
        return o;
    }

    static JSONObject entry(JSONObject m, String key) {
        JSONObject o = m.optJSONObject(key);
        if (o == null) { o = new JSONObject(); try { m.put(key, o); } catch (Exception ignored) { } }
        return o;
    }

    /** ms of listening to a song. */
    void listen(String key, String title, String artist, String style, long ms) {
        try {
            JSONObject a = entry(map("all"), key);
            a.put("ms", a.optLong("ms") + ms);
            a.put("t", title);
            a.put("a", artist);
            if (style != null) a.put("g", style);
            a.put("last", System.currentTimeMillis());
            JSONObject y = entry(map("y" + year()), key);
            y.put("ms", y.optLong("ms") + ms);
            dirty = true;
        } catch (Exception ignored) { }
    }

    /** A song counts as played after 30 seconds (or most of a short song). */
    void play(String key) {
        try {
            JSONObject a = entry(map("all"), key);
            a.put("p", a.optInt("p") + 1);
            a.put("last", System.currentTimeMillis());
            JSONObject y = entry(map("y" + year()), key);
            y.put("p", y.optInt("p") + 1);
            dirty = true;
        } catch (Exception ignored) { }
        save(false);
    }

    void save(boolean force) {
        long now = System.currentTimeMillis();
        if (dirty && (force || now - lastSave > 30000)) {
            sp.edit().putString("stats_json", root.toString()).apply();
            dirty = false;
            lastSave = now;
        }
    }

    int plays(String key) { JSONObject a = map("all").optJSONObject(key); return a == null ? 0 : a.optInt("p"); }

    long last(String key) { JSONObject a = map("all").optJSONObject(key); return a == null ? 0 : a.optLong("last"); }

    static class Row { String key, title, artist, genre; int plays; long ms; }

    /** Every song you listened to in a year. */
    List<Row> yearRows(int y) {
        List<Row> out = new ArrayList<>();
        JSONObject m = root.optJSONObject("y" + y), all = map("all");
        if (m == null) return out;
        Iterator<String> it = m.keys();
        while (it.hasNext()) {
            String k = it.next();
            JSONObject e = m.optJSONObject(k), a = all.optJSONObject(k);
            if (e == null) continue;
            Row r = new Row();
            r.key = k;
            r.plays = e.optInt("p");
            r.ms = e.optLong("ms");
            r.title = a == null ? k : a.optString("t", k);
            r.artist = a == null ? "" : a.optString("a", "");
            r.genre = a == null ? null : a.optString("g", null);
            out.add(r);
        }
        return out;
    }
}
