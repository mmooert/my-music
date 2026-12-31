package com.mymusic.app;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.LinearInterpolator;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import org.json.JSONArray;
import java.util.Comparator;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class MainActivity extends Activity implements PlaybackService.Controller {

    // ---------- themes ----------
    static class Theme {
        final String name; final int bg, card, ink, mute, acc, acc2; final boolean light;
        Theme(String name, String bg, String card, String ink, String mute, String acc, String acc2, boolean light) {
            this.name = name; this.bg = Color.parseColor(bg); this.card = Color.parseColor(card);
            this.ink = Color.parseColor(ink); this.mute = Color.parseColor(mute);
            this.acc = Color.parseColor(acc); this.acc2 = Color.parseColor(acc2); this.light = light;
        }
        Theme(Theme b, int acc, int acc2) {
            name = b.name; bg = b.bg; card = b.card; ink = b.ink; mute = b.mute; light = b.light;
            this.acc = acc; this.acc2 = acc2;
        }
    }

    static final Theme[] THEMES = {
            new Theme("Dark", "#000000", "#141414", "#FFFFFF", "#9A9A9A", "#3A3A3A", "#5C5C5C", false),
            new Theme("White", "#FFFFFF", "#F2F2F2", "#111111", "#6B6B6B", "#1F1F1F", "#4A4A4A", true),
            new Theme("Matrix", "#040A05", "#0C1A0E", "#D9FFE0", "#6FA77A", "#00FF66", "#7CFF00", false),
            new Theme("Wild cards", "#16193A", "#242958", "#FFFFFF", "#A9B3D9", "#FE5F55", "#2E9BFF", false),
            new Theme("Cassette", "#1E1813", "#2A2420", "#F6E7C8", "#BFA98A", "#FF6B35", "#F7C548", false),
            new Theme("Vinyl", "#101010", "#1C1C1C", "#FFFFFF", "#A0A0A0", "#E63946", "#F1C40F", false),
            new Theme("Game Boy", "#0F380F", "#306230", "#C4DE4A", "#8BAC0F", "#8BAC0F", "#9BBC0F", false),
            new Theme("Comic", "#FFF8E7", "#FFFFFF", "#111111", "#555555", "#E63946", "#1D7BFF", true),
            new Theme("Coffee", "#1A140F", "#2B221A", "#F7EFE6", "#B5A493", "#B9733F", "#E3B98C", false),
    };

    /** The themes before 4.0, in their old order (to move a saved theme over). */
    static final String[] OLD_THEMES = {"Sunset", "Midnight green", "Ocean", "Purple haze", "Gold", "Candy (light)", "Mint (light)", "Paper (light)", "Neon night", "Galaxy", "Forest", "Lava", "Cherry", "Coffee", "Steel", "Retro arcade", "Arctic (light)", "Lavender (light)", "Peach (light)", "Bubblegum (light)", "Synthwave", "Matrix", "Blood moon", "Deep sea", "Aurora", "Royal", "Graphite", "Pumpkin", "Sakura (light)", "Lemonade (light)", "Sky (light)", "White", "Dark", "Wild cards", "Chess"};

    /** Which moving background goes with each theme. */
    static String effectFor(String theme) {
        switch (theme) {
            case "Matrix": return "matrix";
            case "Wild cards": return "cards";
            case "Cassette": return "cassette";
            case "Vinyl": return "vinyl";
            case "Game Boy": return "gameboy";
            case "Comic": return "comic";
            case "Chess": return "chess";
            case "Retro arcade": return "retro";
            case "Synthwave": return "synth";
            case "Galaxy": return "stars";
            case "Ocean": case "Deep sea": case "Candy (light)": case "Bubblegum (light)": case "Lemonade (light)": return "bubbles";
            case "Lava": case "Pumpkin": return "embers";
            case "Cherry": case "Sakura (light)": return "petals";
            case "Mint (light)": return "leaves";
            case "Arctic (light)": case "Sky (light)": return "snow";
            case "Forest": case "Midnight green": return "fireflies";
            case "Aurora": case "Purple haze": return "aurora";
            case "Gold": case "Royal": case "Lavender (light)": return "sparkle";
            case "Coffee": return "steam";
            case "Blood moon": return "moon";
            case "Neon night": return "neon";
            case "Steel": return "rain";
            case "Paper (light)": case "Graphite": case "White": case "Dark": return "dust";
            default: return "orbs";
        }
    }

    /** Retro arcade writes everything in pixel letters. */
    Typeface pixelFont;
    boolean pixelText() { return t != null && (t.name.equals("Wild cards") || t.name.equals("Game Boy")) && prefs.getBoolean("pixel_font", true); }
    Typeface pixel() {
        if (pixelFont == null) { try { pixelFont = Typeface.createFromAsset(getAssets(), "fonts/PressStart2P-Regular.ttf"); } catch (Exception e) { pixelFont = Typeface.MONOSPACE; } }
        return pixelFont;
    }


    Theme t = THEMES[0];
    float textScale = 1f;
    Bitmap bgBitmap;
    boolean grid = false;

    // ---------- data ----------
    static class Song {
        long id; String title; String artist; String folder; long duration; Uri uri; String name; long size; long added; String path; String genre;
    }

    static class Album {
        String name; final List<Long> ids = new ArrayList<>(); boolean user; boolean creator; boolean smart;
        Album(String name, boolean user) { this.name = name; this.user = user; }
    }

    final List<Song> all = new ArrayList<>();
    final Map<Long, Song> byId = new HashMap<>();
    final List<Song> shown = new ArrayList<>();
    final List<Album> userAlbums = new ArrayList<>();
    final List<Album> folderAlbums = new ArrayList<>();
    final List<Album> creatorAlbums = new ArrayList<>();
    final List<Album> albumsShown = new ArrayList<>();
    final LinkedHashSet<Long> favs = new LinkedHashSet<>();
    final List<Long> recent = new ArrayList<>();

    static final int SONGS = 0, ALBUMS = 1, FAVS = 2, GAMES = 3, ALBUM = 4, GAME = 5, RECENT = 6, ADDED = 7, CONVERT = 8;
    int mode = SONGS;
    Album openAlbum;

    // ---------- playback ----------
    List<Song> queue = new ArrayList<>();
    /** The queue in its normal (not shuffled) order, so turning shuffle off puts it back. */
    List<Song> original = new ArrayList<>();
    int qi = -1;
    /** True while the ↑↓ buttons are showing to move songs around in Favorites or your own album. */
    boolean reorder = false;
    /** A genre colour change waiting until you leave a game. */
    boolean themePending = false;
    Song deleting;
    static final int DELETE_REQ = 4247;
    boolean shuffle = false, repeat = false, loaded = false, noPermission = false;
    String query = "";
    MediaPlayer player;
    Stats stats;
    /** Listening time of the current song (a play counts after 30 s). */
    long songListened = 0, lastTick = 0;
    boolean songCounted = false;
    /** Sleep timer: 0 off (the default), 1 after some minutes, 2 end of this song, 3 end of the album. */
    int sleepMode = 0;
    long sleepAt = 0;
    /** The song fading out while the next one fades in. */
    MediaPlayer fadeOld;
    long fadeStart = 0;
    int fadeLen = 0;
    boolean crossStarting = false;
    /** Where the current song's best part starts (ms), -1 = none found / not worked out yet. */
    int bestPart = -1;
    boolean bestShown = false;
    long bestFor = -1;
    android.media.audiofx.Equalizer eq;
    android.media.audiofx.BassBoost bass;
    final Handler handler = new Handler(Looper.getMainLooper());
    final Random random = new Random();
    SharedPreferences prefs;

    // ---------- cover art ----------
    final LruCache<String, Bitmap> artCache = new LruCache<String, Bitmap>(
            (int) Math.min(Runtime.getRuntime().maxMemory() / 1024 / 8, 40 * 1024)) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024; }
    };
    final Set<String> noArt = new HashSet<>();
    Set<String> hiddenSongs = new HashSet<>();
    Song fixing;
    final ExecutorService pool = Executors.newFixedThreadPool(2);

    // ---------- views ----------
    TextView nowTitle, nowArtist, timeCur, timeDur, countView, emptyView, nowHeart;
    Button playBtn, shufBtn, repBtn;
    SeekBar seek;
    GridView listView;
    SongAdapter songAdapter;
    AlbumAdapter albumAdapter;
    RecordView record;
    FrameLayout content;
    LinearLayout bar, nav;
    EditText search;
    boolean userSeeking = false;
    Runnable gameCleanup;

    // ---------- notification + lock screen controls ----------
    static final String CHANNEL = "playback";
    MediaSession session;
    Bitmap sessionArt;
    long sessionSongId = -1;
    boolean controlsShown = false;
    Bitmap widgetArt, widgetBig;
    long widgetSongId = -1;

    int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius) * corner());
        return g;
    }

    GradientDrawable grad(int a, int b, float radius) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{a, b});
        g.setCornerRadius(dp(radius) * corner());
        return g;
    }

    /** Each theme's whole look, not just its background: "matrix", "retro", "chess", "cards", ... */
    String look() { return t == null ? "orbs" : effectFor(t.name); }

    /** Blocky themes get square corners, bubbly ones extra round. */
    float corner() {
        switch (look()) {
            case "retro": case "matrix": return 0.12f;
            case "chess": return 0.3f;
            case "rain": return 0.45f;
            case "gameboy": return 0.15f;
            case "comic": return 0.35f;
            case "cassette": return 0.6f;
            case "bubbles": case "snow": return 1.35f;
            default: return 1f;
        }
    }

    /** Each theme's lettering. */
    Typeface themeFont(boolean bold) {
        int st = bold ? Typeface.BOLD : Typeface.NORMAL;
        switch (look()) {
            case "matrix": return Typeface.create(Typeface.MONOSPACE, st);
            case "cassette": return Typeface.create("sans-serif-condensed", Typeface.BOLD);
            case "vinyl": return Typeface.create(Typeface.SERIF, st);
            case "comic": return Typeface.create("casual", Typeface.BOLD);
            case "chess": case "steam": return Typeface.create(Typeface.SERIF, st);
            case "dust": return t.name.startsWith("Paper") ? Typeface.create(Typeface.SERIF, st) : Typeface.create("sans-serif", st);
            case "synth": case "neon": return Typeface.create("sans-serif-condensed", Typeface.BOLD);
            case "petals": case "leaves": return Typeface.create("casual", st);
            case "bubbles": case "snow": return Typeface.create(bold ? "sans-serif-medium" : "sans-serif-light", Typeface.NORMAL);
            default: return Typeface.create("sans-serif", st);
        }
    }

    int withAlpha(int c, int a) { return Color.argb(a, Color.red(c), Color.green(c), Color.blue(c)); }

    int shiftHue(int c, float deg) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        hsv[0] = (hsv[0] + deg + 360) % 360;
        return Color.HSVToColor(hsv);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CrashLog.install(this);
        prefs = getPreferences(MODE_PRIVATE);
        if (!prefs.getBoolean("themes_v4", false)) { // only 4 themes now: keep yours if it's one of them, otherwise Dark
            int old = prefs.getInt("theme", 0);
            String was = old >= 0 && old < OLD_THEMES.length ? OLD_THEMES[old] : "Dark";
            int now = 0;
            for (int i = 0; i < THEMES.length; i++) if (THEMES[i].name.equals(was)) now = i;
            String wt = prefs.getString("widget_theme", "");
            boolean wtOk = wt.isEmpty();
            for (Theme th : THEMES) if (th.name.equals(wt)) wtOk = true;
            SharedPreferences.Editor ed = prefs.edit().putInt("theme", now).putBoolean("genre_theme", false).putBoolean("themes_v4", true);
            if (!wtOk) ed.putString("widget_theme", "");
            ed.apply();
        }
        stats = new Stats(prefs);
        phoneName(); // first start: give this phone its name for its own backup
        try {
            ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).registerAudioDeviceCallback(new android.media.AudioDeviceCallback() {
                @Override public void onAudioDevicesAdded(android.media.AudioDeviceInfo[] d) { applyEq(); }
                @Override public void onAudioDevicesRemoved(android.media.AudioDeviceInfo[] d) { applyEq(); }
            }, handler);
        } catch (Exception ignored) { }
        t = makeTheme();
        textScale = prefs.getFloat("text_scale", 1f);
        grid = prefs.getBoolean("grid", false);
        shuffle = prefs.getBoolean("shuffle", false);
        repeat = prefs.getBoolean("repeat", false);
        loadStore();
        setupSession();
        listenForUnplug();
        buildUi();
        showWhatsNew();
        showLastCrash();
        live = this;
        if (!ConvertService.running && ConvertService.hasSaved(this)) { // songs were still waiting when the app closed
            ConvertService.loadLine(this);
            int waitingNow;
            synchronized (convLine) { waitingNow = convLine.size(); }
            if (waitingNow > 0) { ConvertService.start(this); toast("Carrying on with " + waitingNow + " songs to convert"); }
        }
        if (hasPermission()) loadSongs();
        else askPermission();
        startTicker();
        handleIntent(getIntent());
        handler.postDelayed(updateTicker, 4000);
        String updErr = prefs.getString("upd_error", null);
        if (updErr != null) { prefs.edit().remove("upd_error").apply(); handler.postDelayed(() -> showUpdateProblem(updErr), 1200); }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handleIntent(i);
    }

    String pendingAction;

    String pendingShare;

    void handleIntent(Intent i) {
        if (i != null && "mymusic.convert".equals(i.getAction())) { // tapped the converting notification
            setIntent(new Intent(this, MainActivity.class));
            handler.postDelayed(() -> showConvert(null, false), 300);
            return;
        }
        if (i != null && Intent.ACTION_SEND.equals(i.getAction())) {
            String text = i.getStringExtra(Intent.EXTRA_TEXT);
            setIntent(new Intent(this, MainActivity.class));
            if (Converter.findUrl(text) == null) { toast("No link found in what you shared"); return; }
            if (!loaded) { pendingShare = text; return; }
            showConvert(text, true);
            return;
        }
        if (i == null || i.getAction() == null || !i.getAction().startsWith("mymusic.")) return;
        String a = i.getAction().substring(8);
        setIntent(new Intent(this, MainActivity.class));
        if (!loaded) { pendingAction = a; return; }
        runAction(a);
    }

    void runAction(String a) {
        switch (a) {
            case "autoplay":
                if (!isPlaying()) toggle();
                break;
            case "shuffle":
                if (all.isEmpty()) break;
                shuffle = true;
                prefs.edit().putBoolean("shuffle", true).apply();
                playList(all, random.nextInt(all.size()));
                break;
            case "albums": setMode(ALBUMS); break;
            case "favs": setMode(FAVS); break;
            case "recent": setMode(RECENT); break;
            case "player": if (cur() != null && !npOpen) openNowPlaying(true); break;
            case "pet": showPetCare(); break;
            case "chess": beforeGame = SONGS; setMode(SONGS); openGame("chess"); break;
            default: break;
        }
    }

    // ---------- saved favorites + albums ----------
    void loadStore() {
        favs.clear();
        for (String s : prefs.getString("favs", "").split(",")) {
            try { if (!s.isEmpty()) favs.add(Long.parseLong(s)); } catch (Exception ignored) { }
        }
        recent.clear();
        for (String r : prefs.getString("recent", "").split(",")) {
            try { if (!r.isEmpty()) recent.add(Long.parseLong(r)); } catch (Exception ignored) { }
        }
        userAlbums.clear();
        try {
            JSONArray arr = new JSONArray(prefs.getString("albums", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Album a = new Album(o.getString("name"), true);
                JSONArray ids = o.getJSONArray("ids");
                for (int j = 0; j < ids.length(); j++) a.ids.add(ids.getLong(j));
                userAlbums.add(a);
            }
        } catch (Exception ignored) { }
    }

    void saveFavs() {
        StringBuilder b = new StringBuilder();
        for (Long id : favs) { if (b.length() > 0) b.append(','); b.append(id); }
        prefs.edit().putString("favs", b.toString()).apply();
    }

    void addRecent(long id) {
        recent.remove(id);
        recent.add(0, id);
        while (recent.size() > 60) recent.remove(recent.size() - 1);
        saveRecent();
    }

    void saveRecent() {
        StringBuilder b = new StringBuilder();
        for (Long r : recent) { if (b.length() > 0) b.append(','); b.append(r); }
        prefs.edit().putString("recent", b.toString()).apply();
    }

    /** Every song, the newest added first. */
    List<Song> addedSongs() {
        List<Song> l = new ArrayList<>(all);
        Collections.sort(l, (x, y) -> Long.compare(y.added, x.added));
        return l;
    }

    List<Song> recentSongs() {
        List<Song> out = new ArrayList<>();
        for (Long id : recent) { Song s = byId.get(id); if (s != null) out.add(s); }
        return out;
    }

    /** The list the bar's Play/Shuffle buttons use. */
    List<Song> barList() {
        return mode == FAVS ? favSongs() : mode == RECENT ? recentSongs() : mode == ADDED ? addedSongs() : openAlbum == null ? new ArrayList<>() : songsOf(openAlbum);
    }

    void saveAlbums() {
        try {
            JSONArray arr = new JSONArray();
            for (Album a : userAlbums) {
                JSONObject o = new JSONObject();
                o.put("name", a.name);
                JSONArray ids = new JSONArray();
                for (Long id : a.ids) ids.put(id);
                o.put("ids", ids);
                arr.put(o);
            }
            prefs.edit().putString("albums", arr.toString()).apply();
        } catch (Exception ignored) { }
    }

    // ---------- permissions ----------
    String permName() {
        return Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    boolean hasPermission() { return checkSelfPermission(permName()) == PackageManager.PERMISSION_GRANTED; }

    void askPermission() { requestPermissions(new String[]{permName()}, 1); }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            noPermission = false;
            loadSongs();
        } else {
            noPermission = true;
            updateEmpty();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (stats != null) stats.save(true);
        appVisible = false;
        applyLoops(); // nothing moves while you can't see it
        if (powerRx != null) { try { unregisterReceiver(powerRx); } catch (Exception ignored) { } powerRx = null; }
        chessLive = false; // closed: the phone checks for chess moves in the background instead
        if (chessStore().active() && chessStore().result().isEmpty()) ChessStore.schedule(this, true);
        try { if (videoPlayer != null && videoPlayer.isPlaying()) videoPlayer.pause(); } catch (Exception ignored) { }
    }

    @Override
    protected void onStart() {
        super.onStart();
        appVisible = true;
        savingNow = computeSaving();
        applyLoops();
        startTicker();
        if (powerRx == null) {
            powerRx = new android.content.BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) { updateSaving(true); }
            };
            android.content.IntentFilter f = new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            f.addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
            try { registerReceiver(powerRx, f); } catch (Exception ignored) { }
        }
        if (loaded && System.currentTimeMillis() - prefs.getLong("upd_checked", 0) > 10 * 60 * 1000L)
            handler.postDelayed(() -> checkForUpdate(false), 1500);
        if (chessStore().active()) { startChessNet(); chessLive = chessNet != null; }
        try { if (videoPlayer != null && videoReady && npOpen) videoPlayer.start(); } catch (Exception ignored) { }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!loaded && hasPermission()) { noPermission = false; loadSongs(); }
        else if (loaded) handler.postDelayed(() -> Wrapped.announce(this), 800); // the app stayed open into the new year
    }

    // ---------- find every song on the phone ----------
    static final String[] DEFAULT_HIDDEN = {"WhatsApp Voice Notes", "Voice Recorder", "Recordings", "Call",
            "Call recordings", "Sound recorder", "MyVoiceRecord", "MyVoiceChangerMia", "Notifications", "Ringtones",
            "Alarms", "ringtone", "Duplicates"};
    static final java.util.regex.Pattern AUDIO_EXT = java.util.regex.Pattern.compile("(?i).*\\.(mp3|m4a|aac|ogg|oga|opus|wav|flac|wma|amr|3ga)$");
    final TreeMap<String, Integer> allFolders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    int scanGen = 0;
    boolean scanningExtra = false;

    Set<String> hiddenFolders() {
        Set<String> d = new HashSet<>();
        for (String h : DEFAULT_HIDDEN) d.add(h.toLowerCase(Locale.ROOT));
        Set<String> saved = prefs.getStringSet("hidden_folders", null);
        if (saved == null) return d;
        Set<String> out = new HashSet<>();
        for (String h : saved) out.add(h.toLowerCase(Locale.ROOT));
        return out;
    }

    void saveHidden(Set<String> h) { prefs.edit().putStringSet("hidden_folders", new HashSet<>(h)).apply(); }

    List<String> extraTrees() {
        List<String> out = new ArrayList<>();
        for (String x : prefs.getString("extra_trees", "").split("\n")) if (!x.trim().isEmpty()) out.add(x.trim());
        return out;
    }

    void saveTrees(List<String> trees) { prefs.edit().putString("extra_trees", TextUtils.join("\n", trees)).apply(); }

    static String stripExt(String n) {
        if (n == null) return "Untitled";
        int d = n.lastIndexOf('.');
        return d > 0 ? n.substring(0, d) : n;
    }

    @SuppressWarnings("deprecation")
    int loadGen = 0;

    /** Reads the song list in the background (the screen stays smooth), then shows it. */
    void loadSongs() {
        final int gen = ++loadGen;
        final Set<String> hidden = hiddenFolders();
        final Set<String> hiddenS = new HashSet<>(prefs.getStringSet("hidden_songs", new HashSet<>()));
        final boolean incSystem = prefs.getBoolean("inc_system", false);
        final boolean incShort = prefs.getBoolean("inc_short", false);
        new Thread(() -> {
            final List<Song> na = new ArrayList<>();
            final Map<Long, Song> nb = new HashMap<>();
            final Map<String, Integer> nf = new HashMap<>();
            readSongs(hidden, hiddenS, incSystem, incShort, na, nb, nf);
            handler.post(() -> {
                if (gen != loadGen || isFinishing()) return; // a newer load is on its way
                hiddenSongs = hiddenS;
                all.clear(); all.addAll(na);
                byId.clear(); byId.putAll(nb);
                allFolders.clear(); allFolders.putAll(nf);
                styleCache.clear();
                known = null;
                songsLoaded();
            });
        }, "load-songs").start();
    }

    void readSongs(Set<String> hidden, Set<String> hiddenSongs, boolean incSystem, boolean incShort,
                   List<Song> all, Map<Long, Song> byId, Map<String, Integer> allFolders) {
        Uri collection = Build.VERSION.SDK_INT >= 29
                ? MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                : MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] cols = {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.IS_RINGTONE, MediaStore.Audio.Media.IS_NOTIFICATION, MediaStore.Audio.Media.IS_ALARM,
                MediaStore.Audio.Media.DATE_ADDED, Build.VERSION.SDK_INT >= 30 ? MediaStore.Audio.Media.GENRE : MediaStore.Audio.Media.TITLE};
        // every audio file Android knows about, not only the ones it marks as music
        try (Cursor c = getContentResolver().query(collection, cols, null, null,
                MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    boolean system = c.getInt(7) != 0 || c.getInt(8) != 0 || c.getInt(9) != 0;
                    if (system && !incSystem) continue;
                    long dur = c.isNull(3) ? 0 : c.getLong(3);
                    if (!incShort && dur > 0 && dur < 10000) continue;
                    Song s = new Song();
                    s.id = c.getLong(0);
                    s.name = c.getString(5);
                    s.size = c.isNull(6) ? 0 : c.getLong(6);
                    String title = c.getString(1);
                    s.title = title == null || title.trim().isEmpty() ? stripExt(s.name) : title;
                    s.artist = c.getString(2);
                    if (s.artist == null || s.artist.equals("<unknown>") || s.artist.trim().isEmpty()) s.artist = "Unknown artist";
                    s.duration = dur;
                    String path = c.getString(4);
                    s.path = path;
                    s.added = c.isNull(10) ? 0 : c.getLong(10);
                    s.genre = Build.VERSION.SDK_INT >= 30 ? c.getString(11) : null;
                    applyEdit(s);
                    s.folder = "Other";
                    if (path != null) {
                        File parent = new File(path).getParentFile();
                        if (parent != null) s.folder = parent.getName();
                    }
                    Integer n = allFolders.get(s.folder);
                    allFolders.put(s.folder, n == null ? 1 : n + 1);
                    if (hidden.contains(s.folder.toLowerCase(Locale.ROOT))) continue;
                    s.uri = ContentUris.withAppendedId(collection, s.id);
                    if (hiddenSongs.contains(editKey(s))) continue;
                    relink(s);
                    all.add(s);
                    byId.put(s.id, s);
                }
            }
        } catch (Exception ignored) { }
    }

    void songsLoaded() {
        loaded = true;
        remapRestored();
        decideSongRoot();
        rebuildFolderAlbums();

        if (player == null) {
            long last = prefs.getLong("last", -1);
            Song ls = byId.get(last);
            if (ls != null) { queue = new ArrayList<>(all); original = new ArrayList<>(all); qi = queue.indexOf(ls); prepare(false); }
        }
        refreshList();
        refresh();
        if (pendingAction != null) { String pa = pendingAction; pendingAction = null; runAction(pa); }
        if (pendingShare != null) { String ps = pendingShare; pendingShare = null; showConvert(ps, true); }
        autoBackup();
        // the pet's daily gift waits until you open My pet (nothing game-related loads at start)
        scanExtraFolders();
        handler.postDelayed(this::checkNewSongs, 1200);
        handler.postDelayed(this::resortNotSure, 2500);
        handler.postDelayed(() -> Wrapped.announce(this), 1500);
    }

    /** After restoring a backup (maybe from another phone): find the same songs by file name and size. */
    void remapRestored() {
        String rk = prefs.getString("restore_keys", null);
        if (rk == null) return;
        try {
            JSONObject keys = new JSONObject(rk);
            Map<String, Long> now = new HashMap<>();
            for (Song x : all) now.put(editKey(x), x.id);
            java.util.function.LongUnaryOperator map = old -> {
                String k = keys.optString(String.valueOf(old), null);
                Long n = k == null ? null : now.get(k);
                return n == null ? old : n;
            };
            List<Long> f = new ArrayList<>(favs);
            favs.clear();
            for (Long id : f) favs.add(map.applyAsLong(id));
            for (int i = 0; i < recent.size(); i++) recent.set(i, map.applyAsLong(recent.get(i)));
            for (Album a : userAlbums) for (int i = 0; i < a.ids.size(); i++) a.ids.set(i, map.applyAsLong(a.ids.get(i)));
            saveFavs();
            saveRecent();
            saveAlbums();
            prefs.edit().putLong("last", map.applyAsLong(prefs.getLong("last", -1))).apply();
        } catch (Exception ignored) { }
        prefs.edit().remove("restore_keys").apply();
    }

    void rebuildFolderAlbums() {
        styleCache.clear();
        known = null;
        Collections.sort(all, (a, b) -> a.title.compareToIgnoreCase(b.title));
        folderAlbums.clear();
        TreeMap<String, Album> map = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Song s : all) {
            Album a = map.get(s.folder);
            if (a == null) { a = new Album(s.folder, false); map.put(s.folder, a); }
            a.ids.add(s.id);
        }
        folderAlbums.addAll(map.values());
        creatorAlbums.clear();
        TreeMap<String, Album> cm = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Song s : all) {
            if (s.artist == null || s.artist.equals("Unknown artist")) continue;
            Album a = cm.get(s.artist.trim());
            if (a == null) { a = new Album(s.artist.trim(), false); a.creator = true; cm.put(s.artist.trim(), a); }
            a.ids.add(s.id);
        }
        for (Album a : cm.values()) if (a.ids.size() >= 2) creatorAlbums.add(a);
        Collections.sort(creatorAlbums, (x, y) -> y.ids.size() != x.ids.size() ? y.ids.size() - x.ids.size() : x.name.compareToIgnoreCase(y.name));
    }

    // ---------- your own names and creators ----------
    static String editKey(Song s) { return (s.name == null ? "" : s.name.toLowerCase(Locale.ROOT)) + "|" + s.size; }

    JSONObject edits() { return prefJson("edits"); }

    /** Saved JSON (edits, lyrics, relinks…) is read once and kept until it changes, instead of being re-read for every song. */
    final Map<String, Object[]> jsonCache = new HashMap<>();

    synchronized JSONObject prefJson(String key) {
        String raw = prefs.getString(key, "{}");
        Object[] c = jsonCache.get(key);
        if (c != null && (c[0] == raw || c[0].equals(raw))) return (JSONObject) c[1];
        JSONObject o;
        try { o = new JSONObject(raw); } catch (Exception e) { o = new JSONObject(); }
        jsonCache.put(key, new Object[]{raw, o});
        return o;
    }

    void applyEdit(Song s) {
        JSONObject o = edits().optJSONObject(editKey(s));
        if (o == null) return;
        String tt = o.optString("t", ""), ar = o.optString("a", ""), g = o.optString("g", "");
        if (!tt.isEmpty()) s.title = tt;
        if (!ar.isEmpty()) s.artist = ar;
        if (!g.isEmpty() && (s.genre == null || s.genre.trim().isEmpty())) s.genre = g;
    }

    void editSong(Song s) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(label("Song name", t.mute, 13, false));
        EditText tIn = new EditText(this);
        tIn.setSingleLine(true);
        tIn.setText(s.title);
        tIn.setTextColor(t.ink);
        box.addView(tIn);
        box.addView(label("Creator", t.mute, 13, false));
        EditText aIn = new EditText(this);
        aIn.setSingleLine(true);
        aIn.setHint("Who made it");
        aIn.setText(s.artist.equals("Unknown artist") ? "" : s.artist);
        aIn.setTextColor(t.ink);
        box.addView(aIn);
        dialog().setTitle("Edit song").setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String tt = tIn.getText().toString().trim(), ar = aIn.getText().toString().trim();
                    try {
                        JSONObject all = edits(), o = all.optJSONObject(editKey(s));
                        if (o == null) o = new JSONObject();
                        o.put("t", tt); o.put("a", ar);
                        all.put(editKey(s), o);
                        prefs.edit().putString("edits", all.toString()).apply();
                    } catch (Exception ignored) { }
                    if (!tt.isEmpty()) s.title = tt;
                    s.artist = ar.isEmpty() ? "Unknown artist" : ar;
                    rebuildFolderAlbums();
                    refreshList();
                    refresh();
                })
                .setNegativeButton("Cancel", null).show();
    }

    // ---------- sorting ----------
    static final String[] SORTS = {"Name (A to Z)", "Creator", "Style (folder)", "Newest first", "Longest first"};

    void sortSongs(List<Song> l) {
        int k = prefs.getInt("sort", 0);
        Comparator<Song> byTitle = (a, b) -> a.title.compareToIgnoreCase(b.title);
        Comparator<Song> c;
        if (k == 1) c = (a, b) -> {
            boolean ua = a.artist.equals("Unknown artist"), ub = b.artist.equals("Unknown artist");
            if (ua != ub) return ua ? 1 : -1;
            int r = a.artist.compareToIgnoreCase(b.artist);
            return r != 0 ? r : byTitle.compare(a, b);
        };
        else if (k == 2) c = (a, b) -> { int r = a.folder.compareToIgnoreCase(b.folder); return r != 0 ? r : byTitle.compare(a, b); };
        else if (k == 3) c = (a, b) -> Long.compare(b.added, a.added);
        else if (k == 4) c = (a, b) -> Long.compare(b.duration, a.duration);
        else c = byTitle;
        Collections.sort(l, c);
    }

    void chooseSort() {
        dialog().setTitle("Sort songs by")
                .setSingleChoiceItems(SORTS, prefs.getInt("sort", 0), (d, w) -> {
                    prefs.edit().putInt("sort", w).apply();
                    d.dismiss();
                    refreshList();
                })
                .show();
    }

    /** Makes Android read the names, creators and covers inside the files again. */
    void rereadInfo() {
        List<String> paths = new ArrayList<>();
        for (Song s : all) if (s.path != null) paths.add(s.path);
        artCache.evictAll();
        if (paths.isEmpty()) { loadSongs(); return; }
        android.widget.Toast.makeText(this, "Reading " + paths.size() + " songs again…", android.widget.Toast.LENGTH_SHORT).show();
        final int[] left = {paths.size()};
        android.media.MediaScannerConnection.scanFile(this, paths.toArray(new String[0]), null, (p, u) -> {
            synchronized (left) {
                if (--left[0] == 0) handler.post(() -> {
                    loadSongs();
                    android.widget.Toast.makeText(this, "Names, creators and covers updated", android.widget.Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    /** Reads folders the user added with "Add a folder", which can hold songs Android doesn't list. */
    void scanExtraFolders() {
        List<String> trees = extraTrees();
        if (trees.isEmpty()) return;
        final int gen = ++scanGen;
        final Set<String> hidden = hiddenFolders();
        final Set<String> known = new HashSet<>();
        for (Song s : all) if (s.name != null) known.add(s.name.toLowerCase(Locale.ROOT) + "|" + s.size);
        final boolean incShort = prefs.getBoolean("inc_short", false);
        scanningExtra = true;
        updateEmpty();
        pool.execute(() -> {
            List<Song> found = new ArrayList<>();
            Map<String, Integer> counts = new HashMap<>();
            for (String t : trees) {
                try {
                    Uri tree = Uri.parse(t);
                    String rootId = android.provider.DocumentsContract.getTreeDocumentId(tree);
                    String rootName = rootId.contains("/") ? rootId.substring(rootId.lastIndexOf('/') + 1)
                            : rootId.contains(":") ? rootId.substring(rootId.indexOf(':') + 1) : rootId;
                    if (rootName.isEmpty()) rootName = "Phone storage";
                    walkTree(tree, rootId, rootName, found, known, hidden, counts, incShort, 0);
                } catch (Exception ignored) { }
            }
            handler.post(() -> {
                scanningExtra = false;
                if (gen != scanGen) return;
                for (Map.Entry<String, Integer> e : counts.entrySet()) {
                    Integer n = allFolders.get(e.getKey());
                    allFolders.put(e.getKey(), (n == null ? 0 : n) + e.getValue());
                }
                for (Song s : found) if (!byId.containsKey(s.id)) { all.add(s); byId.put(s.id, s); }
                rebuildFolderAlbums();
                if (player == null && cur() == null) {
                    Song ls = byId.get(prefs.getLong("last", -1));
                    if (ls != null) { queue = new ArrayList<>(all); original = new ArrayList<>(all); qi = queue.indexOf(ls); prepare(false); }
                }
                refreshList();
                refresh();
            });
        });
    }

    void walkTree(Uri tree, String docId, String folder, List<Song> out, Set<String> known, Set<String> hidden,
                  Map<String, Integer> counts, boolean incShort, int depth) {
        if (depth > 10) return;
        Uri children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
        String[] cols = {android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
                android.provider.DocumentsContract.Document.COLUMN_SIZE};
        List<String[]> dirs = new ArrayList<>();
        try (Cursor c = getContentResolver().query(children, cols, null, null, null)) {
            if (c == null) return;
            while (c.moveToNext()) {
                String id = c.getString(0), name = c.getString(1), mime = c.getString(2);
                long size = c.isNull(3) ? 0 : c.getLong(3);
                if (name == null) continue;
                if (android.provider.DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    dirs.add(new String[]{id, name});
                } else if ((mime != null && mime.startsWith("audio/")) || AUDIO_EXT.matcher(name).matches()) {
                    Integer n = counts.get(folder);
                    counts.put(folder, n == null ? 1 : n + 1);
                    if (hidden.contains(folder.toLowerCase(Locale.ROOT))) continue;
                    if (known.contains(name.toLowerCase(Locale.ROOT) + "|" + size)) continue; // already listed
                    Song s = new Song();
                    s.uri = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id);
                    s.id = -(Math.abs((long) s.uri.toString().hashCode()) + 1);
                    s.name = name;
                    s.size = size;
                    s.folder = folder;
                    s.title = stripExt(name);
                    s.artist = "Unknown artist";
                    MediaMetadataRetriever r = new MediaMetadataRetriever();
                    try {
                        r.setDataSource(this, s.uri);
                        String tt = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
                        String ar = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
                        String du = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                        if (tt != null && !tt.trim().isEmpty()) s.title = tt;
                        if (ar != null && !ar.trim().isEmpty()) s.artist = ar;
                        if (du != null) s.duration = Long.parseLong(du);
                    } catch (Exception ignored) {
                    } finally {
                        try { r.release(); } catch (Exception ignored) { }
                    }
                    if (!incShort && s.duration > 0 && s.duration < 10000) continue;
                    applyEdit(s);
                    if (hiddenSongs.contains(editKey(s))) continue;
                    out.add(s);
                }
            }
        } catch (Exception ignored) { }
        for (String[] d : dirs) {
            if (d[1].startsWith(".")) continue;
            walkTree(tree, d[0], d[1], out, known, hidden, counts, incShort, depth + 1);
        }
    }

    // ---------- "Find music" screen ----------
    static final int PICK_FOLDER = 4242, PICK_COVER = 4243, PICK_FILE = 4244, PICK_BG = 4245, ORGANIZE = 4246, MOVE_ROOT = 4254,
            PICK_NP_PIC = 4248, PICK_NP_VIDEO = 4249, BACKUP_SAVE = 4251, BACKUP_OPEN = 4252;

    // ---------- auto organizer ----------
    /** Where sorted songs live: Music/Songs on a new install; people who already use Music/o keep it. */
    static final String NEW_ROOT = "Music/My Music/Songs/";
    static volatile String ORG_ROOT = NEW_ROOT;

    String songRootName() { return ORG_ROOT.substring(0, ORG_ROOT.length() - 1); }

    /** Decided once, after the first song scan, and never changed after that. */
    void decideSongRoot() {
        String saved = prefs.getString("song_root", null);
        if (saved != null) { ORG_ROOT = saved; return; }
        String root = NEW_ROOT;
        for (Song s : all) {
            if (s.path == null) continue;
            String p = s.path.replace('\\', '/');
            if (p.contains("/Music/o/")) { root = "Music/o/"; break; }
            if (p.contains("/Music/Songs/")) root = "Music/Songs/"; // set up by an earlier version
        }
        ORG_ROOT = root;
        prefs.edit().putString("song_root", root).apply();
        if (root.equals(NEW_ROOT)) {
            // first install: make Music/My Music/Songs right away (Backup is made with the backup set-up)
            try { new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC), "My Music/Songs").mkdirs(); }
            catch (Exception ignored) { }
        }
    }
    static final String[] STYLES = {"Anime, Games & Soundtracks", "Dreamy & Shoegaze", "Espanol", "Goth & Darkwave",
            "Indie & Alternative", "International & Classics", "Metal", "Pop & Dance", "Rap & Hip-Hop", "Rock",
            "Slowed, Hardstyle & Edits", "Soul, Funk & Chill", "Not sure"};
    final List<Song> orgSongs = new ArrayList<>();
    final List<String> orgStyles = new ArrayList<>();

    static String styleFolderOf(Song s) {
        if (s.path == null) return null;
        String p = s.path.replace('\\', '/');
        int i = p.indexOf("/" + ORG_ROOT);
        if (i < 0) return null;
        String rest = p.substring(i + ORG_ROOT.length() + 1);
        int j = rest.indexOf('/');
        return j < 0 ? "" : rest.substring(0, j);
    }

    static boolean has(String text, String... words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }

    /** Guesses a style folder from songs you already sorted, then from words in the name and the genre. */
    static String guessStyle(Song s, Map<String, Map<String, Integer>> known) {
        return Styles.guess(s.title, s.name, s.artist, s.genre, known);
    }

    final Map<Long, String> styleCache = new HashMap<>();
    Map<String, Map<String, Integer>> known;

    /** The song's style: its Music/o folder if it's sorted, otherwise a good guess. */
    String styleOf(Song s) {
        String c = styleCache.get(s.id);
        if (c != null) return c;
        String f = styleFolderOf(s);
        String st = f != null && !f.isEmpty() && !f.equals("Not sure") ? f : guessStyle(s, knownStyles());
        styleCache.put(s.id, st);
        return st;
    }

    /** Which style folders each artist's songs are already in. */
    Map<String, Map<String, Integer>> knownStyles() {
        if (known != null) return known;
        Map<String, Map<String, Integer>> known = new HashMap<>();
        for (Song s : all) {
            String f = styleFolderOf(s);
            if (f == null || f.isEmpty() || f.equals("Not sure") || s.artist == null) continue;
            String ar = s.artist.toLowerCase(Locale.ROOT).trim();
            if (ar.equals("unknown artist")) continue;
            Map<String, Integer> m = known.get(ar);
            if (m == null) { m = new HashMap<>(); known.put(ar, m); }
            Integer n = m.get(f); m.put(f, n == null ? 1 : n + 1);
        }
        this.known = known;
        return known;
    }

    /** Finds songs outside Music/o (and ones still in Not sure) and works out where each one goes. */
    void planOrganize(boolean includeNotSure) {
        orgSongs.clear(); orgStyles.clear();
        Map<String, Map<String, Integer>> known = knownStyles();
        for (Song s : all) {
            if (s.path == null || s.id < 0) continue;
            String f = styleFolderOf(s);
            String low = s.path.toLowerCase(Locale.ROOT);
            if (f != null && !(includeNotSure && f.equals("Not sure"))) continue;
            if (f == null && (low.contains("/android/") || low.contains("record") || low.contains("ringtone")
                    || low.contains("notification") || low.contains("whatsapp") || low.contains("viber"))) continue;
            String st = guessStyle(s, known);
            if (f != null && st.equals("Not sure")) continue; // nothing better to say about it
            orgSongs.add(s); orgStyles.add(st);
        }
    }

    boolean orgMakeAlbums = true;

    /** Shows the songs that would be sorted: tick the ones you want, tap a style to change it. */
    void showOrganize() {
        planOrganize(true);
        if (orgSongs.isEmpty()) {
            dialog().setTitle("Auto-organize").setMessage("Everything is already sorted into " + songRootName() + ".")
                    .setPositiveButton("OK", null).show();
            return;
        }
        final List<Song> songs = new ArrayList<>(orgSongs);
        final List<String> styles = new ArrayList<>(orgStyles);
        final boolean[] pick = new boolean[songs.size()];
        java.util.Arrays.fill(pick, true);
        final AlertDialog[] dlg = new AlertDialog[1];

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(10));
        box.setBackground(round(t.card, 24));
        TextView title = label("", t.ink, 20, true);
        box.addView(title);
        TextView sub = label("Tick the songs to sort. Tap a style to change where a song goes. They move into "
                + songRootName() + ", in the folder for their style.", t.mute, 13, false);
        sub.setPadding(0, dp(2), 0, dp(6));
        box.addView(sub);
        android.content.res.ColorStateList tint = android.content.res.ColorStateList.valueOf(t.acc);
        LinearLayout tools = new LinearLayout(this);
        Button allBtn = pill("Select all", false), noneBtn = pill("Select none", false);
        tools.addView(allBtn, new LinearLayout.LayoutParams(0, dp(38), 1f));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, dp(38), 1f);
        nl.setMargins(dp(8), 0, 0, 0);
        tools.addView(noneBtn, nl);
        box.addView(tools);
        android.widget.CheckBox albums = new android.widget.CheckBox(this);
        albums.setText("Also make an album for each style");
        albums.setTextColor(t.ink);
        albums.setButtonTintList(tint);
        albums.setChecked(prefs.getBoolean("org_albums", true));
        box.addView(albums);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        final List<android.widget.CheckBox> boxes = new ArrayList<>();
        final Button go = pill("", true);
        Runnable count = () -> {
            int n = 0; for (boolean b : pick) if (b) n++;
            title.setText("Sort songs (" + n + " of " + songs.size() + ")");
            go.setText(n == 0 ? "Pick some songs" : "Sort " + n);
            go.setEnabled(n > 0);
        };
        for (int i = 0; i < songs.size(); i++) {
            final int idx = i;
            Song so = songs.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setChecked(true);
            cb.setButtonTintList(tint);
            cb.setText(so.title);
            cb.setTextColor(t.ink);
            cb.setTextSize(14);
            cb.setMaxLines(2);
            cb.setEllipsize(TextUtils.TruncateAt.END);
            cb.setOnCheckedChangeListener((v, on) -> { pick[idx] = on; count.run(); });
            boxes.add(cb);
            row.addView(cb, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView st = label(styles.get(i), t.acc, 12, true);
            st.setPadding(dp(10), dp(6), dp(10), dp(6));
            st.setBackground(round(withAlpha(t.acc, 30), 12));
            st.setMaxWidth(dp(130));
            st.setSingleLine(true);
            st.setEllipsize(TextUtils.TruncateAt.END);
            st.setOnClickListener(v -> dialog().setTitle("Where does \"" + so.title + "\" go?")
                    .setItems(STYLES, (d, w) -> { styles.set(idx, STYLES[w]); st.setText(STYLES[w]); }).show());
            row.addView(st);
            list.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        allBtn.setOnClickListener(v -> { for (android.widget.CheckBox c : boxes) c.setChecked(true); });
        noneBtn.setOnClickListener(v -> { for (android.widget.CheckBox c : boxes) c.setChecked(false); });
        ScrollView sc = new ScrollView(this);
        sc.addView(list);
        box.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(10), 0, 0);
        Button cancel = pill("Not now", false);
        cancel.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); });
        btns.addView(cancel, new LinearLayout.LayoutParams(0, dp(44), 1f));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(0, dp(44), 1f);
        gl.setMargins(dp(8), 0, 0, 0);
        btns.addView(go, gl);
        box.addView(btns);
        count.run();
        go.setOnClickListener(v -> {
            orgSongs.clear(); orgStyles.clear();
            for (int i = 0; i < songs.size(); i++) if (pick[i]) { orgSongs.add(songs.get(i)); orgStyles.add(styles.get(i)); }
            if (orgSongs.isEmpty()) return;
            orgMakeAlbums = albums.isChecked();
            prefs.edit().putBoolean("org_albums", orgMakeAlbums).apply();
            if (dlg[0] != null) dlg[0].dismiss();
            startOrganize();
        });
        FrameLayout frame = new FrameLayout(this);
        frame.addView(box, new FrameLayout.LayoutParams(-1, (int) (getResources().getDisplayMetrics().heightPixels * 0.82f)));
        dlg[0] = new AlertDialog.Builder(this).setView(frame).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    // ---------- move the songs folder (e.g. Music/o) into Music/My Music/Songs ----------
    final List<Song> moveSongs = new ArrayList<>();
    final List<String> movePaths = new ArrayList<>();

    void askMoveToMyMusic() {
        if (Build.VERSION.SDK_INT < 30) { toast("Moving songs needs Android 11 or newer"); return; }
        moveSongs.clear(); movePaths.clear();
        for (Song so : all) {
            if (so.path == null || so.id < 0) continue;
            String p = so.path.replace('\\', '/');
            int i = p.indexOf("/" + ORG_ROOT);
            if (i < 0) continue;
            String rest = p.substring(i + 1 + ORG_ROOT.length()); // "Metal/song.mp3" or "song.mp3"
            int slash = rest.lastIndexOf('/');
            moveSongs.add(so);
            movePaths.add(NEW_ROOT + (slash < 0 ? "" : rest.substring(0, slash + 1)));
        }
        String from = songRootName();
        if (moveSongs.isEmpty()) {
            prefs.edit().putString("song_root", NEW_ROOT).apply();
            ORG_ROOT = NEW_ROOT;
            toast("Done: new songs go to Music/My Music/Songs");
            return;
        }
        dialog().setTitle("Move " + moveSongs.size() + " songs?")
                .setMessage("Everything in " + from + " moves to Music/My Music/Songs, keeping the style folders. "
                        + "After that, Auto-organize and Convert put songs there too. Your favorites and albums stay the same.\n\n"
                        + "Android will ask you to allow it.")
                .setPositiveButton("Move them", (d, w) -> {
                    List<Uri> uris = new ArrayList<>();
                    for (Song so : moveSongs) uris.add(so.uri);
                    try {
                        startIntentSenderForResult(MediaStore.createWriteRequest(getContentResolver(), uris).getIntentSender(), MOVE_ROOT, null, 0, 0, 0);
                    } catch (Exception e) { toast("Couldn't ask to move the songs"); }
                })
                .setNegativeButton("Cancel", (d, w) -> moveSongs.clear()).show();
    }

    void finishMoveToMyMusic() {
        TextView msg = label("Moving songs…", t.ink, 15, false);
        msg.setPadding(dp(24), dp(20), dp(24), dp(8));
        AlertDialog wait = dialog().setView(msg).setCancelable(false).show();
        final List<Song> ss = new ArrayList<>(moveSongs);
        final List<String> ps = new ArrayList<>(movePaths);
        moveSongs.clear(); movePaths.clear();
        pool.execute(() -> {
            int moved = 0;
            for (int i = 0; i < ss.size(); i++) {
                try {
                    android.content.ContentValues v = new android.content.ContentValues();
                    v.put(MediaStore.Audio.Media.RELATIVE_PATH, ps.get(i));
                    if (getContentResolver().update(ss.get(i).uri, v, null, null) > 0) moved++;
                } catch (Exception ignored) { }
                final int n = i + 1;
                if (n % 10 == 0) handler.post(() -> msg.setText("Moving songs… " + n + " of " + ss.size()));
            }
            final int fm = moved;
            handler.post(() -> {
                try { wait.dismiss(); } catch (Exception ignored) { }
                ORG_ROOT = NEW_ROOT;
                prefs.edit().putString("song_root", NEW_ROOT).apply();
                toast("Moved " + fm + " of " + ss.size() + " songs to Music/My Music/Songs ✓");
                loadSongs();
            });
        });
    }

    void startOrganize() {
        if (Build.VERSION.SDK_INT < 30) {
            android.widget.Toast.makeText(this, "Auto-organize needs Android 11 or newer", android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        List<Uri> uris = new ArrayList<>();
        for (Song s : orgSongs) uris.add(s.uri);
        try {
            android.app.PendingIntent pi = MediaStore.createWriteRequest(getContentResolver(), uris);
            startIntentSenderForResult(pi.getIntentSender(), ORGANIZE, null, 0, 0, 0);
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "Couldn't ask to move the songs", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    void finishOrganize() {
        int moved = 0, added = 0;
        for (int i = 0; i < orgSongs.size(); i++) {
            Song so = orgSongs.get(i);
            String style = orgStyles.get(i);
            boolean ok = false;
            try {
                android.content.ContentValues v = new android.content.ContentValues();
                v.put(MediaStore.Audio.Media.RELATIVE_PATH, ORG_ROOT + style + "/");
                ok = getContentResolver().update(so.uri, v, null, null) > 0;
            } catch (Exception ignored) { }
            if (ok) moved++;
            // one album of your own per style (the song keeps its id when it moves)
            if (ok && orgMakeAlbums && !style.equals("Not sure")) {
                Album a = null;
                for (Album x : userAlbums) if (x.name.equalsIgnoreCase(style)) { a = x; break; }
                if (a == null) { a = new Album(style, true); userAlbums.add(a); }
                if (!a.ids.contains(so.id)) { a.ids.add(so.id); added++; }
            }
        }
        if (added > 0) saveAlbums();
        if (moved > 0) confetti();
        android.widget.Toast.makeText(this, "Sorted " + moved + " song" + (moved == 1 ? "" : "s")
                + (added > 0 ? " and added them to your style albums" : ""), android.widget.Toast.LENGTH_LONG).show();
        orgSongs.clear(); orgStyles.clear();
        loadSongs();
    }

    /** Puts the song in your album for its style, if you have one (made by Auto-organize). */
    boolean addToStyleAlbum(long id, String style) {
        if (style == null || style.equals(Styles.NOT_SURE)) return false;
        for (Album a : userAlbums)
            if (a.name.equalsIgnoreCase(style)) { if (a.ids.contains(id)) return false; a.ids.add(id); return true; }
        return false;
    }

    boolean resorting = false;

    /** Converted songs that went into "Not sure": look again (your sorted songs, the artist's genre on Apple Music)
     *  and move them into their style folder. Only songs My Music made itself can be moved without asking. */
    void resortNotSure() {
        if (resorting || Build.VERSION.SDK_INT < 30 || !prefs.getBoolean("sort_converted", true)) return;
        final Set<String> tried = new HashSet<>(prefs.getStringSet("resort_tried", new HashSet<>()));
        final List<Song> todo = new ArrayList<>();
        for (Song s : all) if (Styles.NOT_SURE.equals(styleFolderOf(s)) && s.id >= 0 && !tried.contains(editKey(s))) todo.add(s);
        if (todo.isEmpty()) return;
        while (todo.size() > 25) todo.remove(todo.size() - 1); // a few at a time
        resorting = true;
        final Map<String, Map<String, Integer>> knownNow = new HashMap<>(knownStyles());
        pool.execute(() -> {
            final List<String> styles = new ArrayList<>();
            for (Song s : todo) {
                String st = guessStyle(s, knownNow);
                if (st.equals(Styles.NOT_SURE)) {
                    String g = Converter.artistGenre(s.artist);
                    String fg = Styles.fromGenre(g);
                    if (fg != null) st = fg;
                }
                styles.add(st);
            }
            handler.post(() -> {
                int moved = 0;
                boolean albums = false;
                for (int i = 0; i < todo.size(); i++) {
                    Song s = todo.get(i);
                    String st = styles.get(i);
                    tried.add(editKey(s)); // one go per song, so nothing loops
                    if (st.equals(Styles.NOT_SURE)) continue;
                    try {
                        android.content.ContentValues v = new android.content.ContentValues();
                        v.put(MediaStore.Audio.Media.RELATIVE_PATH, ORG_ROOT + st + "/");
                        if (getContentResolver().update(s.uri, v, null, null) > 0) {
                            moved++;
                            if (addToStyleAlbum(s.id, st)) albums = true;
                        }
                    } catch (Exception ignored) { } // not made by My Music: leave it
                }
                prefs.edit().putStringSet("resort_tried", tried).apply();
                if (albums) saveAlbums();
                resorting = false;
                if (moved > 0) {
                    toast("Sorted " + moved + " converted song" + (moved == 1 ? "" : "s") + " into their style folders");
                    loadSongs();
                }
            });
        });
    }

    /** After songs load: if new songs showed up outside Music/o, offer to sort them. */
    void checkNewSongs() {
        if (!prefs.getBoolean("auto_org", true) || Build.VERSION.SDK_INT < 30) return;
        planOrganize(false);
        Set<String> seen = new HashSet<>(prefs.getStringSet("org_seen", new HashSet<>()));
        List<Song> fresh = new ArrayList<>();
        for (Song s : orgSongs) if (!seen.contains(editKey(s))) fresh.add(s);
        if (fresh.isEmpty()) return;
        for (Song s : fresh) seen.add(editKey(s));
        prefs.edit().putStringSet("org_seen", seen).apply();
        dialog().setTitle("New songs found")
                .setMessage(fresh.size() + " new song" + (fresh.size() == 1 ? "" : "s") + " aren't sorted yet. Want me to put them in the right style folders?")
                .setPositiveButton("Show me", (d, w) -> showOrganize())
                .setNeutralButton("Never ask", (d, w) -> prefs.edit().putBoolean("auto_org", false).apply())
                .setNegativeButton("Not now", null).show();
    }

    // ---------- customize ----------
    static final int[] ACCENTS = {0, 0xFFFF4F6D, 0xFFFF8A00, 0xFFF5C400, 0xFF2ED47A, 0xFF00C2B8, 0xFF2F9BFF,
            0xFF7C4DFF, 0xFFE040FB, 0xFFFF2BD6, 0xFFFFFFFF, 0xFF8D6E63};

    Theme makeTheme() {
        int ti = prefs.getInt("theme", 0);
        Theme b = THEMES[Math.max(0, Math.min(ti, THEMES.length - 1))];
        int a = prefs.getInt("accent", 0);
        return a == 0 ? b : new Theme(b, a, shiftHue(a, 32f));
    }

    boolean genreThemes() { return false; } // genre looks were removed with their themes

    /** The look for right now: the playing song's genre look, or your chosen one. */
    Theme songTheme() {
        return makeTheme();
    }

    /** Switches the colours when a song of another genre starts. */
    void applySongTheme() {
        if (nowTitle == null) return;
        if (mode == GAME) { themePending = true; return; }
        Theme n = songTheme();
        if (n.name.equals(t.name) && n.acc == t.acc && n.bg == t.bg) return;
        t = n;
        buildUi();
    }

    int gridCols() { return grid ? prefs.getInt("cols", 2) : 2; }

    Bitmap backgroundPicture() {
        String u = prefs.getString("bg_uri", null);
        if (u == null) { bgBitmap = null; return null; }
        if (bgBitmap != null) return bgBitmap;
        try (java.io.InputStream in = getContentResolver().openInputStream(Uri.parse(u))) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            bgBitmap = BitmapFactory.decodeStream(in, null, o);
        } catch (Exception e) { bgBitmap = null; }
        return bgBitmap;
    }

    void showCustomize() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(12));
        box.setBackground(round(t.card, 24));
        box.addView(label("Customize", t.ink, 20, true));
        final AlertDialog[] dlg = new AlertDialog[1];

        box.addView(section("App name"));
        EditText nameIn = new EditText(this);
        nameIn.setSingleLine(true);
        nameIn.setTextColor(t.ink);
        nameIn.setText(prefs.getString("app_name", "My Music"));
        box.addView(nameIn);

        box.addView(section("Accent colour"));
        GridLayout sw = new GridLayout(this);
        sw.setColumnCount(6);
        final int[] accent = {prefs.getInt("accent", 0)};
        final List<View> dots = new ArrayList<>();
        for (int i = 0; i < ACCENTS.length; i++) {
            final int c = ACCENTS[i];
            TextView d = label(c == 0 ? "A" : "", t.ink, 13, true);
            d.setGravity(Gravity.CENTER);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(c == 0 ? THEMES[prefs.getInt("theme", 0)].acc : c);
            g.setStroke(dp(c == accent[0] ? 3 : 1), c == accent[0] ? t.ink : withAlpha(t.ink, 60));
            d.setBackground(g);
            d.setOnClickListener(v -> {
                accent[0] = c;
                for (int k = 0; k < dots.size(); k++) {
                    GradientDrawable gg = (GradientDrawable) dots.get(k).getBackground();
                    boolean on = ACCENTS[k] == c;
                    gg.setStroke(dp(on ? 3 : 1), on ? t.ink : withAlpha(t.ink, 60));
                }
            });
            dots.add(d);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = dp(36); lp.height = dp(36);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            sw.addView(d, lp);
        }
        box.addView(sw);
        box.addView(label("\"A\" keeps the theme's own colour.", t.mute, 12, false));

        box.addView(section("Text size"));
        final float[] scales = {0.9f, 1f, 1.15f, 1.3f};
        final String[] sn = {"Small", "Normal", "Big", "Huge"};
        final float[] scale = {prefs.getFloat("text_scale", 1f)};
        box.addView(choiceRow(sn, () -> { for (int i = 0; i < scales.length; i++) if (Math.abs(scales[i] - scale[0]) < 0.01f) return i; return 1; },
                i -> scale[0] = scales[i]));

        box.addView(section("Songs per row in grid view"));
        final int[] cols = {prefs.getInt("cols", 2)};
        box.addView(choiceRow(new String[]{"2", "3"}, () -> cols[0] == 3 ? 1 : 0, i -> cols[0] = i == 1 ? 3 : 2));

        box.addView(section("Background picture"));
        LinearLayout bgRow = new LinearLayout(this);
        Button pick = pill(prefs.getString("bg_uri", null) == null ? "Choose a picture" : "Change picture", false);
        pick.setOnClickListener(v -> {
            if (dlg[0] != null) dlg[0].dismiss();
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(i, PICK_BG); } catch (Exception ignored) { }
        });
        bgRow.addView(pick, new LinearLayout.LayoutParams(0, dp(42), 1f));
        if (prefs.getString("bg_uri", null) != null) {
            Button clear = pill("Remove", false);
            clear.setOnClickListener(v -> {
                prefs.edit().remove("bg_uri").apply();
                bgBitmap = null;
                if (dlg[0] != null) dlg[0].dismiss();
                buildUi();
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, dp(42));
            cl.setMargins(dp(8), 0, 0, 0);
            bgRow.addView(clear, cl);
        }
        box.addView(bgRow);
        box.addView(label("How dark the picture is behind the songs", t.mute, 12, false));
        SeekBar dim = new SeekBar(this);
        dim.setMax(230);
        dim.setProgress(prefs.getInt("bg_dim", 170));
        box.addView(dim);

        Button done = pill("Save", true);
        LinearLayout.LayoutParams dpm = new LinearLayout.LayoutParams(-1, dp(46));
        dpm.setMargins(0, dp(16), 0, 0);
        box.addView(done, dpm);
        done.setOnClickListener(v -> {
            String n = nameIn.getText().toString().trim();
            prefs.edit().putString("app_name", n.isEmpty() ? "My Music" : n)
                    .putInt("accent", accent[0]).putFloat("text_scale", scale[0])
                    .putInt("cols", cols[0]).putInt("bg_dim", dim.getProgress()).apply();
            textScale = scale[0];
            t = songTheme();
            if (dlg[0] != null) dlg[0].dismiss();
            buildUi();
        });
        Button reset = pill("Reset to normal", false);
        LinearLayout.LayoutParams rpm = new LinearLayout.LayoutParams(-1, dp(42));
        rpm.setMargins(0, dp(8), 0, 0);
        box.addView(reset, rpm);
        reset.setOnClickListener(v -> {
            prefs.edit().remove("app_name").remove("accent").remove("text_scale").remove("cols").remove("bg_uri").remove("bg_dim").apply();
            textScale = 1f; bgBitmap = null; t = songTheme();
            if (dlg[0] != null) dlg[0].dismiss();
            buildUi();
        });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        dlg[0] = new AlertDialog.Builder(this).setView(scroll).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    TextView section(String text) {
        TextView v = label(text, t.ink, 15, true);
        v.setPadding(0, dp(14), 0, dp(4));
        return v;
    }

    interface IntGet { int get(); }
    interface IntSet { void set(int i); }

    LinearLayout choiceRow(CharSequence[] names, IntGet cur, IntSet set) {
        LinearLayout row = new LinearLayout(this);
        final List<Button> bs = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            Button b = pill(names[i], i == cur.get());
            if (i != cur.get()) b.setBackground(round(withAlpha(t.ink, 18), 20));
            if (names.length >= 4) { b.setPadding(dp(2), 0, dp(2), 0); b.setTextSize(names.length >= 5 ? 12 : 13); b.setSingleLine(true); }
            b.setOnClickListener(v -> {
                set.set(k);
                for (int j = 0; j < bs.size(); j++) {
                    boolean on = j == k;
                    bs.get(j).setBackground(on ? grad(t.acc2, t.acc, 20) : round(withAlpha(t.ink, 18), 20));
                    bs.get(j).setTextColor(on ? Color.WHITE : t.ink);
                }
            });
            bs.add(b);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
            lp.setMargins(i == 0 ? 0 : dp(6), 0, 0, 0);
            row.addView(b, lp);
        }
        return row;
    }

    // ---------- fixing songs ----------
    File coverFile(Song s) {
        File dir = new File(getFilesDir(), "covers");
        return new File(dir, Integer.toHexString(editKey(s).hashCode()) + ".jpg");
    }

    Bitmap decodeFile(File f, int px) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int ss = 1;
            while (o.outWidth / (ss * 2) >= px) ss *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = ss;
            return BitmapFactory.decodeFile(f.getPath(), o2);
        } catch (Exception e) { return null; }
    }

    void forgetArt(Song s) {
        artCache.evictAll();
        noArt.remove(String.valueOf(s.id));
        widgetSongId = -1;
    }

    JSONObject relinks() { return prefJson("relinks"); }

    void relink(Song s) {
        String u = relinks().optString(editKey(s), "");
        if (!u.isEmpty()) s.uri = Uri.parse(u);
    }

    void fixSong(Song s) {
        List<CharSequence> items = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        items.add(icText(R.drawable.ic_image, "Choose a cover picture"));
        acts.add(() -> pick(s, PICK_COVER, "image/*"));
        if (coverFile(s).exists()) {
            items.add(icText(R.drawable.ic_undo, "Go back to the song's own cover"));
            acts.add(() -> { coverFile(s).delete(); forgetArt(s); refreshList(); refresh(); });
        }
        items.add(icText(R.drawable.ic_search, "Find cover & creator online"));
        acts.add(() -> identify(s));
        items.add(icText(R.drawable.ic_edit, "Change name & creator"));
        acts.add(() -> editSong(s));
        items.add(icText(R.drawable.ic_folder, "It won't play: find the file"));
        acts.add(() -> pick(s, PICK_FILE, "audio/*"));
        items.add(icText(R.drawable.ic_hide, "Hide this song"));
        acts.add(() -> hideSong(s));
        dialog().setTitle("Fix \"" + s.title + "\"")
                .setItems(items.toArray(new CharSequence[0]), (d, w) -> acts.get(w).run())
                .show();
    }

    void fixMissing(Song s) {
        dialog().setTitle("Can't find this song")
                .setMessage("\"" + s.title + "\" was moved, deleted or can't be opened.")
                .setItems(new CharSequence[]{icText(R.drawable.ic_search, "Look for it again"), icText(R.drawable.ic_folder, "Find the file myself"), icText(R.drawable.ic_hide, "Hide it"), icText(R.drawable.ic_next, "Skip to the next song")}, (d, w) -> {
                    if (w == 0) rereadInfo();
                    else if (w == 1) pick(s, PICK_FILE, "audio/*");
                    else if (w == 2) hideSong(s);
                    else next();
                }).show();
    }

    void pick(Song s, int req, String type) {
        fixing = s;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(type);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(i, req); } catch (Exception ignored) { }
    }

    void hideSong(Song s) {
        Set<String> h = new HashSet<>(prefs.getStringSet("hidden_songs", new HashSet<>()));
        h.add(editKey(s));
        prefs.edit().putStringSet("hidden_songs", h).apply();
        hiddenSongs = h;
        all.remove(s); byId.remove(s.id);
        dropFromQueue(s);
        rebuildFolderAlbums();
        refreshList();
        refresh();
        android.widget.Toast.makeText(this, "Hidden. Undo it in Settings → Show hidden songs.", android.widget.Toast.LENGTH_LONG).show();
    }

    void onPicked(int req, int res, Intent data) {
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        try { getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) { }
        if (req == PICK_BG) {
            prefs.edit().putString("bg_uri", u.toString()).apply();
            bgBitmap = null;
            buildUi();
            return;
        }
        Song s = fixing;
        if (s == null) return;
        if (req == PICK_COVER) {
            try (java.io.InputStream in = getContentResolver().openInputStream(u)) {
                Bitmap b = BitmapFactory.decodeStream(in);
                if (b == null) throw new Exception();
                int side = Math.min(b.getWidth(), b.getHeight());
                Bitmap sq = Bitmap.createBitmap(b, (b.getWidth() - side) / 2, (b.getHeight() - side) / 2, side, side);
                if (side > 800) sq = Bitmap.createScaledBitmap(sq, 800, 800, true);
                File f = coverFile(s);
                f.getParentFile().mkdirs();
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) { sq.compress(Bitmap.CompressFormat.JPEG, 90, out); }
                forgetArt(s);
                refreshList();
                refresh();
                android.widget.Toast.makeText(this, "Cover changed", android.widget.Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                android.widget.Toast.makeText(this, "Couldn't open that picture", android.widget.Toast.LENGTH_SHORT).show();
            }
        } else if (req == PICK_FILE) {
            try {
                JSONObject r = relinks();
                r.put(editKey(s), u.toString());
                prefs.edit().putString("relinks", r.toString()).apply();
            } catch (Exception ignored) { }
            s.uri = u;
            forgetArt(s);
            int i = queue.indexOf(s);
            if (i >= 0) { qi = i; prepare(true); }
            refreshList();
            android.widget.Toast.makeText(this, "Fixed! This song now plays from the file you picked.", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    void showFindMusic() {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(12));
        box.setBackground(round(t.card, 24));
        box.addView(label("Settings", t.ink, 20, true));
        android.content.res.ColorStateList stint = android.content.res.ColorStateList.valueOf(t.acc);
        String[][] toggles = {{"smart_shuffle", "Smart shuffle", "Shuffle picks songs that flow into each other (similar style, not the same artist again and again)"},
                {"smooth_fade", "Smooth transitions", "Songs fade into each other instead of stopping and starting"},
                {"sort_converted", "Auto-sort converted songs", "Songs you convert go into their style folder (Rock, Metal, Pop & Dance…) and your style album. Ones it wasn't sure about get sorted later when it finds out"},
                {"pause_unplug", "Pause when headphones disconnect", "Music pauses when you unplug your headphones or your Bluetooth earbuds disconnect, so it doesn't suddenly play out loud"}};
        for (String[] tg : toggles) {
            android.widget.Switch sw = new android.widget.Switch(this);
            sw.setText(tg[1]);
            sw.setTextColor(t.ink);
            sw.setTextSize(16);
            sw.setThumbTintList(stint);
            sw.setChecked(prefs.getBoolean(tg[0], true));
            sw.setOnCheckedChangeListener((b, on) -> {
                prefs.edit().putBoolean(tg[0], on).apply();
                if (tg[0].equals("smart_shuffle") && shuffle) shuffleRest();
                if (tg[0].equals("smooth_fade") && !on) releaseFade();
                if (tg[0].equals("best_part")) { if (on) findBestPart(cur()); else showBestPart(); }
            });
            sw.setPadding(0, dp(8), 0, 0);
            box.addView(sw);
            box.addView(label(tg[2], t.mute, 12, false));
        }
        TextView batH = label("Battery saver", t.ink, 18, true);
        batH.setPadding(0, dp(18), 0, 0);
        box.addView(batH);
        box.addView(choiceRow(new CharSequence[]{"Automatic", "Always on", "Off"}, () -> prefs.getInt("battery_mode", 0), i -> {
            prefs.edit().putInt("battery_mode", i).apply();
            updateSaving(true);
        }));
        box.addView(label("Automatic turns it on when your phone is saving battery, or is at 20% or less and not charging. "
                + "It pauses the moving background, the spinning record, the dancing pet and button animations. "
                + "Your music plays the same.", t.mute, 12, false));
        TextView findH = label("Find music", t.ink, 18, true);
        findH.setPadding(0, dp(18), 0, 0);
        box.addView(findH);
        TextView sub = label("My Music looks through your whole phone. Untick folders you don't want to see.", t.mute, 14, false);
        sub.setPadding(0, dp(2), 0, dp(12));
        box.addView(sub);

        final Set<String> hidden = hiddenFolders();
        android.content.res.ColorStateList tint = android.content.res.ColorStateList.valueOf(t.acc);
        if (allFolders.isEmpty()) box.addView(label(scanningExtra ? "Still looking…" : "No folders with songs found yet.", t.mute, 14, false));
        for (Map.Entry<String, Integer> e : allFolders.entrySet()) {
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(e.getKey() + "  (" + e.getValue() + ")");
            cb.setTextColor(t.ink);
            cb.setTextSize(15);
            cb.setButtonTintList(tint);
            cb.setChecked(!hidden.contains(e.getKey().toLowerCase(Locale.ROOT)));
            final String key = e.getKey().toLowerCase(Locale.ROOT);
            cb.setOnCheckedChangeListener((b, on) -> { if (on) hidden.remove(key); else hidden.add(key); });
            box.addView(cb);
        }

        TextView extraH = label("Extra folders", t.ink, 16, true);
        extraH.setPadding(0, dp(16), 0, dp(2));
        box.addView(extraH);
        TextView extraSub = label("Add a folder to find songs Android doesn't show, like ones saved by downloader apps.", t.mute, 13, false);
        extraSub.setPadding(0, 0, 0, dp(6));
        box.addView(extraSub);
        final List<String> trees = extraTrees();
        final LinearLayout treeList = new LinearLayout(this);
        treeList.setOrientation(LinearLayout.VERTICAL);
        box.addView(treeList);
        Runnable[] drawTrees = new Runnable[1];
        drawTrees[0] = () -> {
            treeList.removeAllViews();
            for (String tr : new ArrayList<>(trees)) {
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                String nm;
                try { nm = android.provider.DocumentsContract.getTreeDocumentId(Uri.parse(tr)).replace("primary:", "Phone › ").replace("/", " › "); }
                catch (Exception ex) { nm = tr; }
                TextView tv = label(icText(R.drawable.ic_folder, nm), t.ink, 14, false);
                row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView x = label(ic(R.drawable.ic_close), t.mute, 18, false);
                x.setPadding(dp(12), dp(8), dp(4), dp(8));
                x.setOnClickListener(v -> {
                    trees.remove(tr);
                    try { getContentResolver().releasePersistableUriPermission(Uri.parse(tr), Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) { }
                    drawTrees[0].run();
                });
                row.addView(x);
                treeList.addView(row);
            }
        };
        drawTrees[0].run();

        Button add = pill("＋ Add a folder", false);
        add.setOnClickListener(v -> {
            saveHidden(hidden);
            saveTrees(trees);
            if (dlg[0] != null) dlg[0].dismiss();
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(i, PICK_FOLDER); } catch (Exception ignored) { }
        });
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-2, dp(42));
        ap.setMargins(0, dp(6), 0, dp(8));
        box.addView(add, ap);
        Button auto = pill(icText(R.drawable.ic_search, "Find covers & creators for all songs"), true);
        auto.setOnClickListener(v -> { saveHidden(hidden); saveTrees(trees); if (dlg[0] != null) dlg[0].dismiss(); autoFindAll(); });
        LinearLayout.LayoutParams aul = new LinearLayout.LayoutParams(-1, dp(44));
        aul.setMargins(0, 0, 0, dp(8));
        box.addView(auto, aul);
        TextView keepH = label("Updates & backup", t.ink, 16, true);
        keepH.setPadding(0, dp(12), 0, dp(4));
        box.addView(keepH);
        box.addView(label("You have version " + versionName() + ".", t.mute, 13, false));
        Button upd = pill(icText(R.drawable.ic_update, "Check for updates"), false);
        upd.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); checkForUpdate(true); });
        LinearLayout.LayoutParams upl = new LinearLayout.LayoutParams(-1, dp(42));
        upl.setMargins(0, dp(6), 0, dp(6));
        box.addView(upd, upl);
        LinearLayout bRow = new LinearLayout(this);
        Button bk = pill(icText(R.drawable.ic_save, "Back up now"), false);
        bk.setOnClickListener(v -> {
            if (dlg[0] != null) dlg[0].dismiss();
            if (backupTree() == null) askBackupFolder(true); else backupNow(false);
        });
        Button rs = pill(icText(R.drawable.ic_folder, "Restore"), false);
        rs.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); askRestore(); });
        bRow.addView(bk, new LinearLayout.LayoutParams(0, dp(42), 1f));
        LinearLayout.LayoutParams rsl = new LinearLayout.LayoutParams(0, dp(42), 1f);
        rsl.setMargins(dp(8), 0, 0, 0);
        bRow.addView(rs, rsl);
        box.addView(bRow);
        long lastB = prefs.getLong("backup_last", 0);
        box.addView(label("Backup keeps favorites, albums, names, covers, lyrics and your looks. "
                + (backupTree() == null ? "Tap Back up now to set it up." : "It's saved in Music/My Music/Backup, the newest replaces the old one, and it backs up by itself every day."
                + (lastB > 0 ? " Last backup: " + android.text.format.DateFormat.getMediumDateFormat(this).format(new java.util.Date(lastB)) + "." : "")),
                t.mute, 12, false));

        TextView trH = label("Transfer to my laptop", t.ink, 16, true);
        trH.setPadding(0, dp(12), 0, dp(4));
        box.addView(trH);
        final TextView trKey = label("", t.ink, 22, true);
        trKey.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        final TextView trSub = label("", t.mute, 12, false);
        final Runnable trShow = () -> {
            boolean on = transfer != null;
            int ip = TransferServer.wifiAddress();
            trKey.setVisibility(on && ip != 0 ? View.VISIBLE : View.GONE);
            trKey.setText(TransferServer.key(ip, transferSecret()));
            trSub.setText(!on ? "Sends your favorites and the songs your laptop doesn't have yet, straight over your Wi-Fi. Turn it on to get your key."
                    : ip == 0 ? "Connect this phone to your Wi-Fi, then open Settings again to see your key."
                    : "This is your key. On your laptop, open My Music, press Check my files and type it in once. "
                    + "Keep My Music open on this phone while the songs are sent. "
                    + "It turns itself off after 10 minutes. Only use it on your own Wi-Fi, and don't share your key.");
        };
        android.widget.Switch trSw = new android.widget.Switch(this);
        trSw.setText("Let my laptop get my songs");
        trSw.setTextColor(t.ink);
        trSw.setTextSize(16);
        trSw.setThumbTintList(stint);
        trSw.setChecked(transfer != null);
        trSw.setOnCheckedChangeListener((b, on) -> {
            if (on) startTransfer(); else stopTransfer();
            if (on && transfer == null) b.setChecked(false); // it couldn't start
            trShow.run();
        });
        box.addView(trSw);
        box.addView(trKey);
        box.addView(trSub);
        trShow.run();

        Set<String> hs = prefs.getStringSet("hidden_songs", new HashSet<>());
        if (!hs.isEmpty()) {
            Button unhide = pill(icText(R.drawable.ic_hide, "Show " + hs.size() + " hidden song" + (hs.size() == 1 ? "" : "s") + " again"), false);
            unhide.setOnClickListener(v -> {
                prefs.edit().remove("hidden_songs").apply();
                if (dlg[0] != null) dlg[0].dismiss();
                loadSongs();
            });
            LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-1, dp(42));
            up.setMargins(0, 0, 0, dp(8));
            box.addView(unhide, up);
        }
        Button org = pill(icText(R.drawable.ic_auto, "Auto-organize my songs"), true);
        org.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); showOrganize(); });
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, dp(44));
        op.setMargins(0, 0, 0, dp(8));
        box.addView(org, op);
        if (!ORG_ROOT.equals(NEW_ROOT)) {
            Button mv = pill(icText(R.drawable.ic_folder, "Move my songs to the My Music folder"), false);
            mv.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); askMoveToMyMusic(); });
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, dp(44));
            mp.setMargins(0, 0, 0, dp(8));
            box.addView(mv, mp);
        }
        android.widget.CheckBox autoC = new android.widget.CheckBox(this);
        autoC.setText("Ask me to sort new songs when they show up");
        autoC.setTextColor(t.ink);
        autoC.setButtonTintList(android.content.res.ColorStateList.valueOf(t.acc));
        autoC.setChecked(prefs.getBoolean("auto_org", true));
        autoC.setOnCheckedChangeListener((cb, on) -> prefs.edit().putBoolean("auto_org", on).apply());
        box.addView(autoC);
        Button reread = pill(icText(R.drawable.ic_refresh, "Read names, creators & covers again"), false);
        reread.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); rereadInfo(); });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(42));
        rp.setMargins(0, 0, 0, dp(8));
        box.addView(reread, rp);

        android.widget.CheckBox sys = new android.widget.CheckBox(this);
        sys.setText("Include ringtones and notification sounds");
        sys.setTextColor(t.ink);
        sys.setButtonTintList(tint);
        sys.setChecked(prefs.getBoolean("inc_system", false));
        box.addView(sys);
        android.widget.CheckBox shortC = new android.widget.CheckBox(this);
        shortC.setText("Include short clips (under 10 seconds)");
        shortC.setTextColor(t.ink);
        shortC.setButtonTintList(tint);
        shortC.setChecked(prefs.getBoolean("inc_short", false));
        box.addView(shortC);

        TextView dot = label("·", withAlpha(t.mute, 90), 18, false); // the secret corner
        dot.setGravity(Gravity.END);
        dot.setPadding(dp(30), dp(4), dp(8), dp(4));
        dot.setContentDescription("Secret code");
        dot.setOnClickListener(v -> askSecret(() -> { if (dlg[0] != null) dlg[0].dismiss(); }));
        LinearLayout.LayoutParams dotP = new LinearLayout.LayoutParams(-2, -2);
        dotP.gravity = Gravity.END;
        box.addView(dot, dotP);

        Button done = pill("Done", true);
        LinearLayout.LayoutParams dpm = new LinearLayout.LayoutParams(-1, dp(46));
        dpm.setMargins(0, dp(14), 0, 0);
        box.addView(done, dpm);
        done.setOnClickListener(v -> {
            saveHidden(hidden);
            saveTrees(trees);
            prefs.edit().putBoolean("inc_system", sys.isChecked()).putBoolean("inc_short", shortC.isChecked()).apply();
            if (dlg[0] != null) dlg[0].dismiss();
            loadSongs();
        });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        dlg[0] = new AlertDialog.Builder(this).setView(scroll).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == ORGANIZE) { if (res == RESULT_OK) finishOrganize(); return; }
        if (req == MOVE_ROOT) { if (res == RESULT_OK) finishMoveToMyMusic(); else moveSongs.clear(); return; }
        if (req == DELETE_REQ) { onDeleteAllowed(res); return; }
        if (req == PICK_BACKUP_TREE) { onBackupTreePicked(res, data); return; }
        if (req == BACKUP_SAVE || req == BACKUP_OPEN) {
            if (res == RESULT_OK && data != null && data.getData() != null) {
                if (req == BACKUP_SAVE) writeBackup(data.getData()); else readBackup(data.getData());
            }
            return;
        }
        if (req == PICK_COVER || req == PICK_FILE || req == PICK_BG) { onPicked(req, res, data); return; }
        if (req == PICK_NP_PIC || req == PICK_NP_VIDEO) {
            if (res != RESULT_OK || data == null || data.getData() == null) return;
            Uri u = data.getData();
            try { getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) { }
            if (req == PICK_NP_PIC) { prefs.edit().putString("np_pic", u.toString()).putString("np_bg", "picture").apply(); npPic = null; }
            else prefs.edit().putString("np_video", u.toString()).putString("np_bg", "video").putInt("np_video_pos", 0).apply();
            videoPos = 0;
            if (npOpen) openNowPlaying(false);
            return;
        }
        if (req != PICK_FOLDER || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri tree = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception e) {
            try { getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) { }
        }
        List<String> trees = extraTrees();
        if (!trees.contains(tree.toString())) trees.add(tree.toString());
        saveTrees(trees);
        loadSongs();
        showFindMusic();
    }

    /** Playlists that fill themselves. */
    List<Album> smartAlbums() {
        List<Album> out = new ArrayList<>();
        if (stats == null || all.isEmpty()) return out;
        long now = System.currentTimeMillis(), day = 86400000L;
        Map<Long, Integer> plays = new HashMap<>();
        Map<Long, Long> last = new HashMap<>();
        for (Song x : all) { String k = editKey(x); plays.put(x.id, stats.plays(k)); last.put(x.id, stats.last(k)); }
        List<Song> most = new ArrayList<>();
        for (Song x : all) if (plays.get(x.id) > 0) most.add(x);
        Collections.sort(most, (x, y) -> plays.get(y.id) - plays.get(x.id));
        addSmart(out, "Most played", most);
        List<Song> old = new ArrayList<>(), never = new ArrayList<>();
        for (Song x : all) {
            long l = last.get(x.id);
            if (l > 0 && now - l > 30 * day) old.add(x);
            else if (l == 0 && x.added > 0 && now - x.added * 1000 > 30 * day) never.add(x);
        }
        Collections.sort(old, (x, y) -> Long.compare(last.get(x.id), last.get(y.id)));
        Collections.shuffle(never, new Random(now / day)); // a different mix each day
        old.addAll(never);
        addSmart(out, "Not heard in a while", old);
        List<Song> fresh = new ArrayList<>();
        for (Song x : all) if (x.added > 0 && now - x.added * 1000 < 7 * day) fresh.add(x);
        Collections.sort(fresh, (x, y) -> Long.compare(y.added, x.added));
        addSmart(out, "Added this week", fresh);
        return out;
    }

    void addSmart(List<Album> out, String name, List<Song> l) {
        if (l.isEmpty()) return;
        Album a = new Album(name, false);
        a.smart = true;
        for (int i = 0; i < Math.min(50, l.size()); i++) a.ids.add(l.get(i).id);
        out.add(a);
    }

    List<Song> songsOf(Album a) {
        List<Song> out = new ArrayList<>();
        for (Long id : a.ids) { Song s = byId.get(id); if (s != null) out.add(s); }
        return out;
    }

    List<Song> favSongs() {
        List<Song> out = new ArrayList<>();
        for (Long id : favs) { Song s = byId.get(id); if (s != null) out.add(s); }
        Collections.reverse(out); // newest favorite first
        return out;
    }

    boolean matches(Song s, String needle) {
        return needle.isEmpty() || s.title.toLowerCase(Locale.ROOT).contains(needle)
                || s.artist.toLowerCase(Locale.ROOT).contains(needle)
                || s.folder.toLowerCase(Locale.ROOT).contains(needle);
    }

    /** Rebuilds what the list shows for the current tab and search text. */
    void refreshList() {
        String needle = query.toLowerCase(Locale.ROOT).trim();
        shown.clear();
        albumsShown.clear();
        List<Song> src = mode == FAVS ? favSongs() : mode == RECENT ? recentSongs() : mode == ADDED ? addedSongs() : mode == ALBUM && openAlbum != null ? songsOf(openAlbum) : all;
        if (mode == SONGS || mode == FAVS || mode == ALBUM || mode == RECENT || mode == ADDED) {
            for (Song s : src) if (matches(s, needle)) shown.add(s);
            if (mode == SONGS || (mode == ALBUM && openAlbum != null && !openAlbum.user && !openAlbum.smart)) sortSongs(shown);
        } else if (mode == ALBUMS) {
            for (Album a : smartAlbums()) if (needle.isEmpty() || a.name.toLowerCase(Locale.ROOT).contains(needle)) albumsShown.add(a);
            for (Album a : userAlbums) if (needle.isEmpty() || a.name.toLowerCase(Locale.ROOT).contains(needle)) albumsShown.add(a);
            for (Album a : folderAlbums) if (needle.isEmpty() || a.name.toLowerCase(Locale.ROOT).contains(needle)) albumsShown.add(a);
            for (Album a : creatorAlbums) if (needle.isEmpty() || a.name.toLowerCase(Locale.ROOT).contains(needle)) albumsShown.add(a);
        }
        if (songAdapter != null) songAdapter.notifyDataSetChanged();
        if (albumAdapter != null) albumAdapter.notifyDataSetChanged();
        if (homeBox != null && listView != null) {
            boolean home = mode == SONGS && query.isEmpty() && prefs.getBoolean("home_view", true);
            homeBox.setVisibility(home ? View.VISIBLE : View.GONE);
            listView.setVisibility(home ? View.GONE : View.VISIBLE);
        }
        updateBar();
        updateEmpty();
    }

    // ---------- home: Wrapped, continue listening, recently added, big album tiles ----------
    View homeBox;

    View buildHome() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), 0, dp(12), dp(16));
        sv.addView(box);
        List<Song> rec = recentSongs();
        if (!rec.isEmpty()) songRow(box, "Continue listening", rec.subList(0, Math.min(12, rec.size())));
        List<Song> added = new ArrayList<>(all);
        Collections.sort(added, (x, y) -> Long.compare(y.added, x.added));
        if (!added.isEmpty()) songRow(box, "Recently added", added.subList(0, Math.min(12, added.size())));
        List<Album> smart = smartAlbums();
        for (Album a : smart) if (a.name.equals("Most played")) songRow(box, "Most played", songsOf(a).subList(0, Math.min(12, a.ids.size())));
        List<Album> tiles = new ArrayList<>(smart);
        tiles.addAll(userAlbums);
        tiles.addAll(folderAlbums);
        tiles.addAll(creatorAlbums);
        if (!tiles.isEmpty()) {
            box.addView(section("Albums"));
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(this);
            hs.addView(row);
            for (int i = 0; i < Math.min(14, tiles.size()); i++) {
                Album a = tiles.get(i);
                List<Song> ss = songsOf(a);
                if (ss.isEmpty()) continue;
                LinearLayout tile = tile(ss.get(0), a.name, ss.size() + (ss.size() == 1 ? " song" : " songs"), dp(150));
                tile.setOnClickListener(v -> { openAlbum = a; setMode(ALBUM); });
                row.addView(tile);
            }
            box.addView(hs);
        }
        Button allBtn = pill("See all songs", false);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, dp(44));
        al.setMargins(0, dp(16), 0, 0);
        box.addView(allBtn, al);
        allBtn.setOnClickListener(v -> { prefs.edit().putBoolean("home_view", false).apply(); setMode(SONGS); });
        return sv;
    }

    void songRow(LinearLayout box, String title, List<Song> list) {
        box.addView(section(title));
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        hs.addView(row);
        final List<Song> l = new ArrayList<>(list);
        for (int i = 0; i < l.size(); i++) {
            Song x = l.get(i);
            LinearLayout tile = tile(x, x.title, x.artist.equals("Unknown artist") ? "" : x.artist, dp(108));
            final int k = i;
            tile.setOnClickListener(v -> playList(l, k));
            tile.setOnLongClickListener(v -> { songMenu(x); return true; });
            row.addView(tile);
        }
        box.addView(hs);
    }

    LinearLayout tile(Song cover, String title, String sub, int size) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(0, 0, dp(10), 0);
        ImageView art = new ImageView(this);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setBackground(grad(t.acc2, t.acc, 16));
        art.setClipToOutline(true);
        art.setImageResource(R.drawable.ic_music);
        art.setPadding(size / 3, size / 3, size / 3, size / 3);
        tile.addView(art, new LinearLayout.LayoutParams(size, size));
        loadArt(cover, size, b -> { if (b != null) { art.setPadding(0, 0, 0, 0); art.setImageBitmap(b); } });
        TextView tt = label(title, t.ink, 13, true);
        tt.setSingleLine(true);
        tt.setEllipsize(TextUtils.TruncateAt.END);
        tt.setPadding(0, dp(6), 0, 0);
        tile.addView(tt, new LinearLayout.LayoutParams(size, -2));
        if (!sub.isEmpty()) {
            TextView st = label(sub, t.mute, 11, false);
            st.setSingleLine(true);
            st.setEllipsize(TextUtils.TruncateAt.END);
            tile.addView(st, new LinearLayout.LayoutParams(size, -2));
        }
        bounce(tile);
        return tile;
    }

    void updateEmpty() {
        if (countView != null) countView.setText(!loaded ? "Looking for songs…"
                : all.size() + (all.size() == 1 ? " song" : " songs") + "  ·  " + favs.size() + " favorites  ·  "
                + (userAlbums.size() + folderAlbums.size() + creatorAlbums.size()) + " albums" + (scanningExtra ? "  ·  looking for more…" : ""));
        if (emptyView == null) return;
        String msg = null;
        if (noPermission) msg = "My Music needs permission to find the songs on your phone.\n\nTap here to allow it.";
        else if (!loaded) msg = null;
        else if (mode == SONGS && all.isEmpty()) msg = "No songs found on this phone yet.\nMP3s you save will show up here automatically.";
        else if (mode == FAVS && favs.isEmpty()) msg = "No favorites yet.\nTap the heart next to any song to add it here.";
        else if (mode == RECENT && recent.isEmpty()) msg = "Nothing played yet.\nSongs you play will show up here.";
        else if (mode == ALBUM && openAlbum != null && openAlbum.ids.isEmpty()) msg = "This album is empty.\nGo to Songs, long-press a song and choose \"Add to album\".";
        else if ((mode == SONGS || mode == FAVS || mode == ALBUM || mode == RECENT || mode == ADDED) && shown.isEmpty()) msg = "No songs match your search.";
        else if (mode == ALBUMS && albumsShown.isEmpty() && !query.isEmpty()) msg = "No albums match your search.";
        if (msg == null) { emptyView.setVisibility(View.GONE); return; }
        emptyView.setText(msg);
        emptyView.setVisibility(View.VISIBLE);
        if (noPermission) {
            emptyView.setOnClickListener(v -> {
                if (shouldShowRequestPermissionRationale(permName())) askPermission();
                else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            });
        } else emptyView.setOnClickListener(null);
    }

    // ---------- playback ----------
    Song cur() { return qi >= 0 && qi < queue.size() ? queue.get(qi) : null; }

    void playList(List<Song> list, int index) {
        if (list.isEmpty()) return;
        wrapped = false;
        original = new ArrayList<>(list);
        queue = new ArrayList<>(list);
        qi = Math.max(0, Math.min(index, queue.size() - 1));
        if (shuffle) shuffleRest();
        prepare(true);
    }

    /** Shuffle = a real mixed-up order: the song playing goes first, the rest get mixed. "Up next" shows that order. */
    /** Smart shuffle: still random, but each next song is picked to flow from the last one (same style, not the same artist too often). */
    List<Song> smartOrder(Song first, List<Song> pool) {
        List<Song> left = new ArrayList<>(pool), out = new ArrayList<>();
        Song last = first, before = null;
        while (!left.isEmpty()) {
            int best = 0, bestScore = Integer.MIN_VALUE;
            String ls = last == null ? null : styleOf(last);
            for (int i = 0; i < Math.min(12, left.size()); i++) {
                Song x = left.get(i);
                int sc = 0;
                if (ls != null && ls.equals(styleOf(x))) sc += 3;
                if (last != null && x.artist.equals(last.artist) && !x.artist.equals("Unknown artist")) sc += before != null && before.artist.equals(x.artist) ? -5 : 1;
                if (sc > bestScore) { bestScore = sc; best = i; }
            }
            Song pick = left.remove(best);
            out.add(pick);
            before = last;
            last = pick;
        }
        return out;
    }

    void shuffleRest() {
        Song c = cur();
        if (c == null) return;
        List<Song> rest = new ArrayList<>(queue);
        rest.remove(qi);
        Collections.shuffle(rest, random);
        if (prefs.getBoolean("smart_shuffle", true)) rest = smartOrder(c, rest);
        queue = new ArrayList<>();
        queue.add(c);
        queue.addAll(rest);
        qi = 0;
    }

    void setShuffle(boolean on) {
        shuffle = on;
        prefs.edit().putBoolean("shuffle", on).apply();
        Song c = cur();
        if (c == null) return;
        if (on) {
            if (original.isEmpty()) original = new ArrayList<>(queue);
            shuffleRest();
        } else if (!original.isEmpty()) {
            // songs added with "Play next/last" stay in the queue too
            List<Song> back = new ArrayList<>(original);
            for (Song s : queue) if (!back.contains(s)) back.add(s);
            queue = back;
            qi = Math.max(0, queue.indexOf(c));
        }
    }

    void prepare(boolean start) {
        Song s = cur();
        if (s == null) return;
        if (start) stopPreview();
        if (!crossStarting) releaseFade();
        if (player != null) player.release();
        songListened = 0;
        songCounted = false;
        bestPart = -1;
        bestShown = false;
        findBestPart(s);
        player = new MediaPlayer();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
        player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        try {
            player.setDataSource(this, s.uri);
            player.prepare();
        } catch (Exception e) {
            player.release();
            player = null;
            nowTitle.setText("Couldn't play this song");
            fixMissing(s);
            return;
        }
        player.setOnCompletionListener(mp -> {
            if (sleepMode == 2 || (sleepMode == 3 && (qi >= queue.size() - 1))) { mp.seekTo(0); sleepNow(); return; }
            if (repeat) { mp.seekTo(0); mp.start(); refresh(); }
            else next();
        });
        applyEq();
        if (crossStarting) { try { player.setVolume(0f, 0f); } catch (Exception ignored) { } }
        if (start) { player.start(); addRecent(s.id); fetchLyrics(s, false); startTicker(); }
        prefs.edit().putLong("last", s.id).apply();
        refresh();
        applySongTheme();
    }

    /** True right after the list looped from the last song back to the first. */
    boolean wrapped = false;

    boolean isPlaying() {
        try { return player != null && player.isPlaying(); } catch (Exception e) { return false; }
    }

    public void toggle() {
        if (player == null) {
            if (cur() != null) prepare(true);
            else if (!all.isEmpty()) playList(all, 0);
            return;
        }
        releaseFade();
        if (player.isPlaying()) player.pause(); else { stopPreview(); player.start(); startTicker(); }
        refresh();
        if (stats != null) stats.save(true);
    }

    public void next() {
        if (queue.isEmpty()) return;
        wrapped = qi >= queue.size() - 1; // album finished and starts again
        qi = (qi + 1) % queue.size();
        prepare(true);
    }

    /** One tap always goes to the song before (from the first song: the last one). To restart a song, drag the bar to the start. */
    public void prev() {
        if (queue.isEmpty()) return;
        wrapped = false;
        qi = (qi - 1 + queue.size()) % queue.size();
        prepare(true);
    }

    void pauseMain() {
        releaseFade();
        if (isPlaying()) { player.pause(); refresh(); }
    }

    static String fmt(long ms) {
        long s = ms / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    void refresh() {
        if (nowTitle == null) return;
        Song s = cur();
        nowTitle.setText(s == null ? "Nothing playing" : s.title);
        String style = s != null && genreThemes() ? styleOf(s) : null;
        nowArtist.setText(s == null ? "Tap a song to start"
                : s.artist + (style != null && !style.equals("Not sure") ? "  ·  " + style : ""));
        boolean playing = isPlaying();
        playBtn.setText(ic(playing ? R.drawable.ic_pause : R.drawable.ic_play));
        record.setSpinning(playing);
        nowHeart.setVisibility(s == null ? View.INVISIBLE : View.VISIBLE);
        if (s != null) {
            boolean f = favs.contains(s.id);
            nowHeart.setText(ic(f ? R.drawable.n_heart_on : R.drawable.n_heart));
            nowHeart.setTextColor(f ? t.acc : t.mute);
            final long sid = s.id;
            loadArt(s, dp(120), b -> {
                Song c = cur();
                if (c != null && c.id == sid) {
                    record.setArt(b);
                    if (b != null && sessionArt != b) { sessionSongId = sid; sessionArt = b; updateSession(); }
                }
            });
        } else record.setArt(null);
        if (player != null) {
            int d = player.getDuration();
            seek.setMax(Math.max(d, 1));
            timeDur.setText(fmt(d));
            showBestPart();
        }
        shufBtn.setTextColor(shuffle ? t.acc : t.mute);
        repBtn.setTextColor(repeat ? t.acc : t.mute);
        repBtn.setText(ic(repeat ? R.drawable.n_repeat_one : R.drawable.n_repeat));
        if (songAdapter != null) songAdapter.notifyDataSetChanged();
        updateEmpty();
        updateSession();
        refreshNowPlaying();
        if (System.currentTimeMillis() - careChecked > 60_000) {
            careChecked = System.currentTimeMillis();
            PetCare pc = new PetCare(this);
            careSad = pc.adopted && pc.sad();
            PetWidget.push(this);
        }
    }

    long careChecked = 0;
    boolean petGreeted = false;

    final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (player != null && !userSeeking && seek != null) {
                try {
                    int pos = player.getCurrentPosition();
                    seek.setProgress(pos);
                    timeCur.setText(fmt(pos));
                    if (npSeek != null && !npSeeking) { npSeek.setProgress(pos); npCur.setText(fmt(pos)); }
                } catch (Exception ignored) { }
            }
            try { tickExtras(); } catch (Exception ignored) { }
            // keeps going only while something needs it: the app is open, music plays, a sleep timer or a fade is running
            boolean playing = false;
            try { playing = player != null && player.isPlaying(); } catch (Exception ignored) { }
            if (appVisible || playing || sleepMode != 0 || fadeOld != null) handler.postDelayed(this, appVisible ? 500 : 1000);
            else { tickerOn = false; lastTick = 0; } // stopped: no battery use while paused in the background
        }
    };

    boolean tickerOn = false;

    void startTicker() {
        if (tickerOn || handler == null) return;
        tickerOn = true;
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    android.content.BroadcastReceiver unplugRx;

    /** Headphones pulled out or Bluetooth earbuds disconnected: pause, so the music doesn't blast from the speaker. */
    void listenForUnplug() {
        unplugRx = new android.content.BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (!android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction())) return;
                if (!prefs.getBoolean("pause_unplug", true)) return;
                boolean paused = false;
                if (isPlaying()) { toggle(); paused = true; }
                if (previewPlayer != null && previewPlayer.isPlaying()) {
                    previewPlayer.pause();
                    if (previewBtn != null) previewBtn.setText(ic(R.drawable.ic_play));
                    paused = true;
                }
                if (paused) toast("Paused: headphones disconnected");
            }
        };
        try { registerReceiver(unplugRx, new android.content.IntentFilter(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY)); }
        catch (Exception ignored) { }
    }

    @Override
    protected void onDestroy() {
        if (live == this) live = null;
        convertUi = null;
        stopTransfer();
        handler.removeCallbacks(ticker);
        if (gameCleanup != null) gameCleanup.run();
        if (record != null) record.setSpinning(false);
        if (player != null) { player.release(); player = null; }
        stopVideo();
        stopPreview();
        stopChessNet();
        if (updateReceiver != null) { try { unregisterReceiver(updateReceiver); } catch (Exception ignored) { } updateReceiver = null; }
        if (unplugRx != null) { try { unregisterReceiver(unplugRx); } catch (Exception ignored) { } unplugRx = null; }
        PlaybackService.controller = null;
        PlaybackService.stop(this);
        MusicWidget.playing = false;
        MusicWidget.push(this);
        if (session != null) { session.setActive(false); session.release(); session = null; }
        pool.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (npOpen) { closeNowPlaying(); return; }
        if (mode == GAME) { setMode(beforeGame); return; }
        if (mode == ALBUM) { setMode(ALBUMS); return; }
        if (mode == RECENT || mode == ADDED) { setMode(SONGS); return; }
        if (mode == CONVERT) { setMode(beforeConvert); return; }
        moveTaskToBack(true);
    }

    void setupSession() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Music controls", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Play, pause and skip songs from the notification bar and lock screen");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
        session = new MediaSession(this, "MyMusic");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { if (!isPlaying()) toggle(); }
            @Override public void onPause() { if (isPlaying()) toggle(); }
            @Override public void onSkipToNext() { next(); }
            @Override public void onSkipToPrevious() { prev(); }
            @Override public void onSeekTo(long pos) { if (player != null) { player.seekTo((int) pos); updateSession(); } }
            @Override public void onStop() { if (isPlaying()) toggle(); }
            @Override public void onCustomAction(String action, Bundle extras) {
                if ("repeat".equals(action)) cycleMode();
                else if ("fav".equals(action)) toggleFavCurrent();
            }
        });
        session.setActive(true);
        PlaybackService.controller = this;
    }

    static Bitmap rounded(Bitmap src, float radiusFrac) {
        if (src == null) return null;
        int w = src.getWidth(), h = src.getHeight(), side = Math.min(w, h);
        Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float r = side * radiusFrac;
        c.drawRoundRect(new RectF(0, 0, side, side), r, r, p);
        p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN));
        c.drawBitmap(src, new android.graphics.Rect((w - side) / 2, (h - side) / 2, (w - side) / 2 + side, (h - side) / 2 + side),
                new RectF(0, 0, side, side), p);
        return out;
    }

    void updateWidgets(Song s, boolean playing) {
        if (s.id != widgetSongId) {
            widgetSongId = s.id;
            widgetArt = null;
            widgetBig = null;
            final long sid = s.id;
            loadArt(s, dp(64), b -> { if (b != null && widgetSongId == sid) { widgetArt = rounded(b, 0.16f); MusicWidget.set(this, s.title, s.artist, widgetArt, widgetBig, isPlaying(), t.acc); } });
            loadArt(s, 600, b -> { if (b != null && widgetSongId == sid) { widgetBig = rounded(b, 0.075f); MusicWidget.set(this, s.title, s.artist, widgetArt, widgetBig, isPlaying(), t.acc); } });
        }
        MusicWidget.set(this, s.title, s.artist, widgetArt, widgetBig, playing, t.acc);
    }

    PendingIntent svc(String action, int req) {
        Intent i = new Intent(this, PlaybackService.class).setAction(action);
        return PendingIntent.getService(this, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Updates the notification bar / lock screen controls to match the player. */
    void updateSession() {
        if (session == null) return;
        Song s = cur();
        if (s == null) return;
        boolean playing = isPlaying();
        updateWidgets(s, playing);
        if (!playing && !controlsShown) return; // nothing has played yet
        if (s.id != sessionSongId) { sessionSongId = s.id; sessionArt = null; }
        long dur = s.duration, pos = 0;
        try { if (player != null) { dur = player.getDuration(); pos = player.getCurrentPosition(); } } catch (Exception ignored) { }
        MediaMetadata.Builder m = new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, s.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, s.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, s.folder)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, dur);
        if (sessionArt != null) m.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, sessionArt);
        session.setMetadata(m.build());
        boolean fav = favs.contains(s.id);
        // repeat (left) and heart (right) buttons in the notification / lock screen player
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO)
                .addCustomAction(new PlaybackState.CustomAction.Builder("repeat", modeName(), modeIcon()).build())
                .addCustomAction(new PlaybackState.CustomAction.Builder("fav",
                        fav ? "Remove from favorites" : "Add to favorites",
                        fav ? R.drawable.n_heart_on : R.drawable.n_heart).build())
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, pos, playing ? 1f : 0f)
                .build());

        Intent open = new Intent(this, MainActivity.class).setAction("mymusic.player").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(s.title)
                .setContentText(s.artist)
                .setContentIntent(content)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(playing)
                .setShowWhen(false)
                .setColor(t.acc)
                .addAction(new Notification.Action.Builder(Icon.createWithResource(this, modeIcon()), "Repeat / shuffle", svc(PlaybackService.REPEAT, 4)).build())
                .addAction(new Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_previous), "Previous", svc(PlaybackService.PREV, 1)).build())
                .addAction(new Notification.Action.Builder(Icon.createWithResource(this, playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play), playing ? "Pause" : "Play", svc(PlaybackService.TOGGLE, 2)).build())
                .addAction(new Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_next), "Next", svc(PlaybackService.NEXT, 3)).build())
                .addAction(new Notification.Action.Builder(Icon.createWithResource(this, fav ? R.drawable.n_heart_on : R.drawable.n_heart), "Favorite", svc(PlaybackService.FAV, 5)).build())
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(1, 2, 3));
        if (sessionArt != null) b.setLargeIcon(sessionArt);
        controlsShown = true;
        PlaybackService.update(this, b.build(), playing);
    }

    /** Notification button: loop the list → repeat this song → shuffle → loop… */
    public void cycleMode() {
        if (!repeat && !shuffle) { repeat = true; }
        else if (repeat) { repeat = false; setShuffle(true); }
        else { setShuffle(false); }
        prefs.edit().putBoolean("repeat", repeat).apply();
        refresh();
        toast(repeat ? "Repeat this song" : shuffle ? "Shuffle" : "Play all in order");
    }

    int modeIcon() { return repeat ? R.drawable.n_repeat_one : shuffle ? R.drawable.ic_shuffle : R.drawable.n_repeat; }
    String modeName() { return repeat ? "Repeat this song (tap: shuffle)" : shuffle ? "Shuffle (tap: play in order)" : "Play in order (tap: repeat this song)"; }

    public void toggleRepeat() {
        repeat = !repeat;
        prefs.edit().putBoolean("repeat", repeat).apply();
        refresh();
    }

    public void toggleFavCurrent() { Song s = cur(); if (s != null) toggleFav(s); }

    // ---------- favorites + albums actions ----------
    void toggleFav(Song s) {
        if (favs.contains(s.id)) favs.remove(s.id); else favs.add(s.id);
        saveFavs();
        if (mode == FAVS) refreshList();
        refresh();
    }

    /** Every pop-up in the app: a rounded card in the theme's colours instead of the grey system box. */
    Pop dialog() { return new Pop(); }

    class Pop {
        CharSequence title, message;
        CharSequence[] items;
        int checked = -1;
        boolean single = false, cancelable = true;
        android.content.DialogInterface.OnClickListener itemClick, posClick, negClick, neuClick;
        CharSequence pos, neg, neu;
        View view;
        android.content.DialogInterface.OnDismissListener onDismiss;

        Pop setTitle(CharSequence s) { title = s; return this; }
        Pop setMessage(CharSequence s) { message = s; return this; }
        Pop setView(View v) { view = v; return this; }
        Pop setCancelable(boolean c) { cancelable = c; return this; }
        Pop setItems(CharSequence[] it, android.content.DialogInterface.OnClickListener l) { items = it; itemClick = l; single = false; return this; }
        Pop setSingleChoiceItems(CharSequence[] it, int sel, android.content.DialogInterface.OnClickListener l) { items = it; checked = sel; itemClick = l; single = true; return this; }
        Pop setPositiveButton(CharSequence s, android.content.DialogInterface.OnClickListener l) { pos = s; posClick = l; return this; }
        Pop setNegativeButton(CharSequence s, android.content.DialogInterface.OnClickListener l) { neg = s; negClick = l; return this; }
        Pop setNeutralButton(CharSequence s, android.content.DialogInterface.OnClickListener l) { neu = s; neuClick = l; return this; }
        Pop setOnDismissListener(android.content.DialogInterface.OnDismissListener l) { onDismiss = l; return this; }

        AlertDialog show() {
            AlertDialog d = create();
            d.show();
            if (d.getWindow() != null) {
                d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                d.getWindow().setDimAmount(0.55f);
            }
            return d;
        }

        AlertDialog create() {
            FrameLayout frame = new FrameLayout(MainActivity.this);
            AlertDialog d = new AlertDialog.Builder(MainActivity.this, t.light ? android.R.style.Theme_Material_Light_Dialog_Alert
                    : android.R.style.Theme_Material_Dialog_Alert).setView(frame).create();
            d.setCancelable(cancelable);
            d.setCanceledOnTouchOutside(cancelable);
            if (onDismiss != null) d.setOnDismissListener(onDismiss);

            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(20), dp(20), dp(20), dp(14));
            GradientDrawable bg = round(t.card, 26);
            bg.setStroke(dp(1), withAlpha(t.ink, t.light ? 25 : 30));
            card.setBackground(bg);
            card.setElevation(dp(12));

            if (title != null) {
                TextView tv = label(title, t.ink, 19, true);
                tv.setPadding(dp(2), 0, dp(2), dp(message != null || items != null ? 8 : 4));
                card.addView(tv);
            }
            if (message != null) {
                TextView m = label(message, withAlpha(t.ink, 200), 15, false);
                m.setLineSpacing(dp(3), 1f);
                m.setPadding(dp(2), 0, dp(2), dp(6));
                ScrollView ms = new ScrollView(MainActivity.this);
                ms.addView(m);
                card.addView(ms, new LinearLayout.LayoutParams(-1, -2, 1f));
            }
            if (items != null) {
                LinearLayout list = new LinearLayout(MainActivity.this);
                list.setOrientation(LinearLayout.VERTICAL);
                for (int i = 0; i < items.length; i++) {
                    final int idx = i;
                    boolean on = single && i == checked;
                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(14), dp(13), dp(12), dp(13));
                    android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
                    sl.addState(new int[]{android.R.attr.state_pressed}, round(withAlpha(t.acc, 70), 16));
                    sl.addState(new int[]{}, round(on ? withAlpha(t.acc, 40) : withAlpha(t.ink, 10), 16));
                    row.setBackground(sl);
                    TextView tv = label(items[i], on ? t.acc : t.ink, 16, on);
                    row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
                    if (single) row.addView(label(on ? ic(R.drawable.ic_check) : "", t.acc, 18, true));
                    row.setOnClickListener(v -> {
                        if (itemClick != null) itemClick.onClick(d, idx);
                        if (!single) d.dismiss();
                    });
                    bounce(row);
                    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                    rl.setMargins(0, dp(3), 0, dp(3));
                    list.addView(row, rl);
                }
                ScrollView sv = new ScrollView(MainActivity.this);
                sv.addView(list);
                card.addView(sv, new LinearLayout.LayoutParams(-1, -2, 1f));
            }
            if (view != null) {
                if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
                themeInputs(view);
                card.addView(view, new LinearLayout.LayoutParams(-1, -2));
            }
            if (pos != null || neg != null || neu != null) {
                LinearLayout btns = new LinearLayout(MainActivity.this);
                btns.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
                btns.setPadding(0, dp(14), 0, 0);
                if (neu != null) {
                    TextView n = label(neu, t.acc, 14, true);
                    n.setPadding(dp(6), dp(10), dp(10), dp(10));
                    n.setOnClickListener(v -> { if (neuClick != null) neuClick.onClick(d, android.content.DialogInterface.BUTTON_NEUTRAL); d.dismiss(); });
                    btns.addView(n);
                    View gap = new View(MainActivity.this);
                    btns.addView(gap, new LinearLayout.LayoutParams(0, 1, 1f));
                }
                if (neg != null) {
                    Button b = pill(neg, false);
                    b.setBackground(round(withAlpha(t.ink, 18), 20));
                    b.setOnClickListener(v -> { if (negClick != null) negClick.onClick(d, android.content.DialogInterface.BUTTON_NEGATIVE); d.dismiss(); });
                    btns.addView(b);
                }
                if (pos != null) {
                    Button b = pill(pos, true);
                    b.setOnClickListener(v -> { if (posClick != null) posClick.onClick(d, android.content.DialogInterface.BUTTON_POSITIVE); d.dismiss(); });
                    btns.addView(b);
                }
                card.addView(btns);
            }
            FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -2);
            frame.addView(card, cl);
            // keep long lists from filling the whole screen
            frame.post(() -> {
                int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.78f);
                if (card.getHeight() > max) { cl.height = max; card.setLayoutParams(cl); }
            });
            if (fx()) {
                card.setScaleX(0.88f); card.setScaleY(0.88f); card.setAlpha(0f);
                card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
            }
            return d;
        }
    }

    /** Text boxes and tick boxes inside pop-ups use the theme's colours. */
    void themeInputs(View v) {
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            e.setTextColor(t.ink);
            e.setHintTextColor(t.mute);
            e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(t.acc));
        } else if (v instanceof android.widget.CompoundButton) {
            ((android.widget.CompoundButton) v).setButtonTintList(android.content.res.ColorStateList.valueOf(t.acc));
        }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) themeInputs(((ViewGroup) v).getChildAt(i));
    }

    void songMenu(Song s) {
        List<CharSequence> items = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        items.add(favs.contains(s.id) ? icText(R.drawable.n_heart_on, "Remove from favorites") : icText(R.drawable.n_heart, "Add to favorites"));
        acts.add(() -> toggleFav(s));
        items.add("＋  Add to album…");
        acts.add(() -> pickAlbum(s));
        items.add(icText(R.drawable.ic_search, "Find cover & creator"));
        acts.add(() -> identify(s));
        items.add(icText(R.drawable.ic_edit, "Edit name & creator"));
        acts.add(() -> editSong(s));
        items.add(icText(R.drawable.ic_build, "Fix this song…"));
        acts.add(() -> fixSong(s));
        if (!s.artist.equals("Unknown artist")) {
            items.add(icText(R.drawable.ic_person, "More by " + s.artist));
            acts.add(() -> {
                for (Album a : creatorAlbums) if (a.name.equalsIgnoreCase(s.artist.trim())) { openAlbum = a; setMode(ALBUM); return; }
                setMode(SONGS); if (search != null) search.setText(s.artist);
            });
        }
        items.add(icText(R.drawable.ic_play_next, "Play next"));
        acts.add(() -> playNext(s));
        items.add(icText(R.drawable.ic_play_last, "Play last"));
        acts.add(() -> playLast(s));
        if (mode == ALBUM && openAlbum != null && openAlbum.user) {
            items.add(icText(R.drawable.ic_close, "Remove from this album"));
            acts.add(() -> { openAlbum.ids.remove(s.id); saveAlbums(); refreshList(); });
        }
        items.add(icText(R.drawable.ic_delete, "Delete from phone…"));
        acts.add(() -> confirmDelete(s));
        dialog().setTitle(s.title)
                .setItems(items.toArray(new CharSequence[0]), (d, w) -> acts.get(w).run())
                .show();
    }


    // ---------- Now playing (full screen) ----------
    FrameLayout screen;
    View npView;
    boolean npOpen = false, npSeeking = false, npLyrics = false;
    TextView npTitle, npArtist, npHeart, npCur, npDur, npLyricsChip, npLyricsText, npShuf;
    Button npPlay, npRep;
    SeekBar npSeek;
    CoverStage npStage;
    ScrollView npLyricsBox;
    ImageView npBgImage;
    LinearLayout npPanel;
    int npTint = 0;
    long npSongId = -1;
    Bitmap npPic;
    // muted background video
    MediaPlayer videoPlayer;
    android.view.TextureView npVideo;
    boolean videoReady = false;
    int videoPos = 0;

    String npBg() {
        if (!prefs.getBoolean("np_bg_v3", false)) prefs.edit().putBoolean("np_bg_v3", true).putString("np_bg", "theme").apply();
        return prefs.getString("np_bg", "theme");
    }
    boolean npDisk() { return prefs.getString("np_style", "disk").equals("disk"); }

    void openNowPlaying(boolean animate) {
        if (screen == null) return;
        if (npView != null) { stopVideo(); screen.removeView(npView); }
        npOpen = true;
        npSongId = -1;
        npView = buildNowPlaying();
        screen.addView(npView, new FrameLayout.LayoutParams(-1, -1));
        if (animate) {
            npView.setTranslationY(getResources().getDisplayMetrics().heightPixels);
            npView.animate().translationY(0).setDuration(260).start();
        }
        refreshNowPlaying();
    }

    void closeNowPlaying() {
        npOpen = false;
        npLyrics = false;
        stopVideo();
        final View v = npView;
        npView = null;
        npStage = null; npSeek = null;
        if (v == null) return;
        v.animate().translationY(getResources().getDisplayMetrics().heightPixels).setDuration(220)
                .withEndAction(() -> { if (screen != null) screen.removeView(v); }).start();
        applyWindowColors();
    }

    TextView npIcon(CharSequence text, float size, Runnable act) {
        TextView v = label(text, t.ink, size, false);
        v.setGravity(Gravity.CENTER);
        v.setOnClickListener(x -> act.run());
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        bounce(v);
        return v;
    }

    View buildNowPlaying() {
        FrameLayout f = new FrameLayout(this);
        f.setClickable(true); // nothing underneath gets the taps
        f.setBackgroundColor(t.bg);
        String bg = npBg();
        if (bg.equals("video") && prefs.getString("np_video", null) != null) {
            npVideo = new android.view.TextureView(this);
            f.addView(npVideo, new FrameLayout.LayoutParams(-1, -1));
            startVideo();
        } else if (bg.equals("colours")) {
            f.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{withAlpha(t.acc, t.light ? 90 : 120), t.bg, t.bg}));
        } else if (bg.equals("theme")) {
            // the theme's own moving background, like on the main screen
            f.addView(new ThemeFx(this, effectFor(t.name), t.bg, t.acc, t.acc2, t.ink, t.light, prefs.getBoolean("fx", true)), new FrameLayout.LayoutParams(-1, -1));
        } else {
            npBgImage = new ImageView(this);
            npBgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
            f.addView(npBgImage, new FrameLayout.LayoutParams(-1, -1));
            if (bg.equals("picture")) npBgImage.setImageBitmap(npPicture());
        }
        if (!bg.equals("colours") && !bg.equals("theme")) {
            View shade = new View(this);
            int dim = prefs.getInt("np_shade", 60);
            // the top stays clear so the picture/video is really seen; it only gets dark behind the buttons
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{withAlpha(Color.BLACK, Math.min(255, dim / 2 + 40)), withAlpha(Color.BLACK, dim / 2),
                            withAlpha(Color.BLACK, dim / 2), withAlpha(t.bg, Math.min(255, dim + 150))}));
            f.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        }

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(22), dp(10), dp(22), dp(18));
        f.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // top bar
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(npIcon(ic(R.drawable.ic_expand), 30, this::closeNowPlaying));
        TextView head = label("Now playing", t.mute, 13, true);
        head.setGravity(Gravity.CENTER);
        top.addView(head, new LinearLayout.LayoutParams(0, -2, 1f));
        npShuf = npIcon(ic(R.drawable.ic_shuffle), 22, () -> { setShuffle(!shuffle); refresh(); });
        top.addView(npShuf);
        top.addView(npIcon(ic(R.drawable.ic_tune), 22, this::showSound));
        top.addView(npIcon(ic(R.drawable.ic_palette), 22, this::showPlayerLook));
        top.addView(npIcon(ic(R.drawable.ic_more_vert), 22, () -> { Song s = cur(); if (s != null) songMenu(s); }));
        col.addView(top);

        // cover (disk or picture) / lyrics, same space
        FrameLayout stageBox = new FrameLayout(this);
        npStage = new CoverStage(this);
        boolean big = prefs.getBoolean("np_big", false);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -1);
        int side = big ? 0 : dp(30);
        sl.setMargins(side, dp(10), side, dp(10));
        stageBox.addView(npStage, sl);
        npLyricsBox = new ScrollView(this);
        npLyricsText = label("", t.ink, 18, true);
        npLyricsText.setLineSpacing(dp(6), 1f);
        npLyricsText.setGravity(Gravity.CENTER_HORIZONTAL);
        npLyricsText.setPadding(dp(8), dp(16), dp(8), dp(16));
        npLyricsBox.addView(npLyricsText);
        npLyricsBox.setVisibility(View.GONE);
        npLyricsBox.setOnClickListener(v -> { npLyrics = false; refreshNowPlaying(); });
        npLyricsText.setOnClickListener(v -> { npLyrics = false; refreshNowPlaying(); });
        stageBox.addView(npLyricsBox, new FrameLayout.LayoutParams(-1, -1));
        if (!pet().equals("off")) {
            PetView pv = new PetView(this, pet());
            FrameLayout.LayoutParams pl0 = new FrameLayout.LayoutParams(dp(84), dp(84), Gravity.BOTTOM | Gravity.START);
            pl0.setMargins(dp(2), 0, 0, dp(2));
            stageBox.addView(pv, pl0);
        }
        npStage.setOnClickListener(v -> { if (hasLyrics()) { npLyrics = true; refreshNowPlaying(); } });
        col.addView(stageBox, new LinearLayout.LayoutParams(-1, 0, 1f));

        // glass panel for the song info and buttons
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(16), dp(18), dp(8));
        GradientDrawable pg = round(withAlpha(t.card, t.light ? 215 : 165), 30);
        pg.setStroke(dp(1), withAlpha(Color.WHITE, t.light ? 60 : 22));
        panel.setBackground(pg);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, -2);
        pl.setMargins(0, dp(6), 0, 0);
        col.addView(panel, pl);
        npPanel = panel;

        // title + heart
        LinearLayout tRow = new LinearLayout(this);
        tRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        npTitle = label("", t.ink, 24, true);
        npTitle.setSingleLine(true);
        npTitle.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        npTitle.setMarqueeRepeatLimit(-1);
        npTitle.setSelected(true);
        npArtist = label("", withAlpha(t.ink, 190), 15, false);
        npArtist.setSingleLine(true);
        npArtist.setEllipsize(TextUtils.TruncateAt.END);
        npArtist.setPadding(0, dp(4), 0, 0);
        texts.addView(npTitle); texts.addView(npArtist);
        tRow.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        npHeart = label(ic(R.drawable.n_heart), t.ink, 26, false);
        npHeart.setGravity(Gravity.CENTER);
        npHeart.setOnClickListener(v -> { toggleFavCurrent(); Song c0 = cur(); if (c0 != null && favs.contains(c0.id)) heartBurst(v, npTint != 0 ? npTint : t.acc); else pop(v); });
        tRow.addView(npHeart, new LinearLayout.LayoutParams(dp(52), dp(52)));
        panel.addView(tRow);

        // lyrics chip
        LinearLayout lRow = new LinearLayout(this);
        lRow.setGravity(Gravity.CENTER_VERTICAL);
        lRow.setPadding(0, dp(10), 0, dp(0));
        npLyricsChip = label("", t.ink, 13, true);
        npLyricsChip.setPadding(dp(12), dp(6), dp(12), dp(6));
        npLyricsChip.setBackground(round(withAlpha(t.ink, 28), 14));
        npLyricsChip.setOnClickListener(v -> {
            if (!hasLyrics()) fetchLyrics(cur(), true);
            else { npLyrics = !npLyrics; refreshNowPlaying(); }
        });
        npLyricsChip.setOnLongClickListener(v -> { editLyrics(); return true; });
        lRow.addView(npLyricsChip);
        npSleepChip = label(sleepLabel(), t.ink, 13, true);
        npSleepChip.setPadding(dp(12), dp(6), dp(12), dp(6));
        npSleepChip.setBackground(round(withAlpha(t.ink, 28), 14));
        npSleepChip.setOnClickListener(v -> showSleepTimer());
        LinearLayout.LayoutParams scl = new LinearLayout.LayoutParams(-2, -2);
        scl.setMargins(dp(8), 0, 0, 0);
        lRow.addView(npSleepChip, scl);
        panel.addView(lRow);
        npBestChip = label("", t.ink, 13, true);
        npBestChip.setPadding(dp(12), dp(6), dp(12), dp(6));
        npBestChip.setBackground(round(withAlpha(0xFFFFD54F, 60), 14));
        npBestChip.setOnClickListener(v -> { // hear it build up: start 3 seconds before
            if (player != null && bestPart > 0) { player.seekTo(Math.max(0, bestPart - 3000)); bestShown = false; refresh(); updateSession(); }
        });
        LinearLayout.LayoutParams bcl = new LinearLayout.LayoutParams(-2, -2);
        bcl.setMargins(0, dp(8), 0, 0);
        panel.addView(npBestChip, bcl);
        showBestPart();

        // seek
        npSeek = new MarkSeekBar(this, 0xFFFFD54F);
        npSeek.getProgressDrawable().setTint(t.ink);
        npSeek.getThumb().setTint(t.ink);
        LinearLayout.LayoutParams skp = new LinearLayout.LayoutParams(-1, -2);
        skp.setMargins(-dp(14), dp(10), -dp(14), 0);
        panel.addView(npSeek, skp);
        npSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean fromUser) { if (fromUser) npCur.setText(fmt(p)); }
            public void onStartTrackingTouch(SeekBar b) { npSeeking = true; }
            public void onStopTrackingTouch(SeekBar b) {
                if (player != null) player.seekTo(b.getProgress());
                npSeeking = false;
                updateSession();
            }
        });
        LinearLayout times = new LinearLayout(this);
        npCur = label("0:00", t.mute, 12, false);
        npDur = label("0:00", t.mute, 12, false);
        npDur.setGravity(Gravity.END);
        times.addView(npCur, new LinearLayout.LayoutParams(0, -2, 1f));
        times.addView(npDur, new LinearLayout.LayoutParams(0, -2, 1f));
        panel.addView(times);

        // controls: repeat, previous, play, next, up next
        LinearLayout ctl = new LinearLayout(this);
        ctl.setGravity(Gravity.CENTER);
        ctl.setPadding(0, dp(8), 0, dp(4));
        npRep = ctlButton(ic(R.drawable.n_repeat), 22, false);
        Button p = ctlButton(ic(R.drawable.ic_prev), 26, false);
        npPlay = ctlButton(ic(R.drawable.ic_play), 30, true);
        LinearLayout.LayoutParams bigLp = new LinearLayout.LayoutParams(dp(76), dp(76));
        bigLp.setMargins(dp(14), 0, dp(14), 0);
        npPlay.setLayoutParams(bigLp);
        Button n = ctlButton(ic(R.drawable.ic_next), 26, false);
        Button q = ctlButton(ic(R.drawable.ic_queue), 22, false);
        for (Button b : new Button[]{npRep, p, npPlay, n, q}) {
            if (b != npPlay) {
                b.setTextColor(t.ink);
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) b.getLayoutParams();
                lp.width = 0; lp.weight = 1;
            }
            ctl.addView(b);
        }
        npRep.setOnClickListener(v -> toggleRepeat());
        p.setOnClickListener(v -> prev());
        npPlay.setOnClickListener(v -> toggle());
        n.setOnClickListener(v -> next());
        q.setOnClickListener(v -> showQueue());
        panel.addView(ctl);

        // swipe down on the top half to close
        final float[] downY = {0};
        f.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) downY[0] = e.getRawY();
            else if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP && e.getRawY() - downY[0] > dp(120)) closeNowPlaying();
            return true;
        });
        return f;
    }

    /** Puts the playing song into the Now playing screen. */
    void refreshNowPlaying() {
        if (!npOpen || npView == null || npTitle == null) return;
        Song s = cur();
        if (s == null) { closeNowPlaying(); return; }
        boolean playing = isPlaying();
        npTitle.setText(s.title);
        String style = genreThemes() ? styleOf(s) : null;
        npArtist.setText(s.artist + (style != null && !style.equals("Not sure") ? "  ·  " + style : ""));
        boolean f = favs.contains(s.id);
        npHeart.setText(ic(f ? R.drawable.n_heart_on : R.drawable.n_heart));
        npHeart.setTextColor(f ? t.acc : t.ink);
        npPlay.setText(ic(playing ? R.drawable.ic_pause : R.drawable.ic_play));
        pulse(npPlay, playing);
        npRep.setText(ic(repeat ? R.drawable.n_repeat_one : R.drawable.n_repeat));
        npRep.setTextColor(repeat ? t.acc : t.ink);
        npShuf.setTextColor(shuffle ? t.acc : t.mute);
        if (player != null) {
            try { int d = player.getDuration(); npSeek.setMax(Math.max(d, 1)); npDur.setText(fmt(d)); } catch (Exception ignored) { }
        }
        boolean lyr = hasLyrics();
        npLyricsChip.setText(icText(R.drawable.ic_mic, lyr ? (npLyrics ? "Hide lyrics" : "Lyrics") : "Find lyrics"));
        if (npSleepChip != null) npSleepChip.setText(sleepLabel());
        if (!lyr) npLyrics = false;
        showLyrics(s, lyr);
        npLyricsBox.setVisibility(npLyrics ? View.VISIBLE : View.GONE);
        npStage.setVisibility(npLyrics ? View.INVISIBLE : View.VISIBLE);
        npStage.setSpinning(playing && npDisk());
        if (s.id != npSongId) {
            if (npSongId != -1 && fx()) {
                npTitle.setTranslationX(dp(60)); npTitle.setAlpha(0f);
                npTitle.animate().translationX(0).alpha(1f).setDuration(350).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
                npStage.setScaleX(0.85f); npStage.setScaleY(0.85f);
                npStage.animate().scaleX(1f).scaleY(1f).setDuration(450).setInterpolator(new android.view.animation.OvershootInterpolator(2f)).start();
            }
            npSongId = s.id;
            final long sid = s.id;
            npStage.setArt(null);
            loadArt(s, 700, b -> {
                Song c = cur();
                if (c == null || c.id != sid || npStage == null) return;
                npStage.setArt(b);
                if (npBgImage != null && npBg().equals("cover")) npBgImage.setImageBitmap(b);
                if (npBgImage != null && npBg().equals("blur")) npBgImage.setImageBitmap(softBlur(b));
                npTint = b == null ? 0 : coverColour(b);
                tintNowPlaying();
            });
        }
        tintNowPlaying();
    }

    /** The cover's main colour, made bright enough to use for buttons. */
    static int coverColour(Bitmap b) {
        Bitmap sm = Bitmap.createScaledBitmap(b, 12, 12, true);
        float bestScore = -1; int best = 0;
        float[] hsv = new float[3];
        float r = 0, g = 0, bl = 0, wsum = 0;
        for (int y = 0; y < 12; y++) for (int x = 0; x < 12; x++) {
            int c = sm.getPixel(x, y);
            Color.colorToHSV(c, hsv);
            float w = hsv[1] * hsv[2] + 0.02f; // colourful, not dark pixels count most
            r += Color.red(c) * w; g += Color.green(c) * w; bl += Color.blue(c) * w; wsum += w;
            if (w > bestScore) { bestScore = w; best = c; }
        }
        int avg = Color.rgb((int) (r / wsum), (int) (g / wsum), (int) (bl / wsum));
        Color.colorToHSV(avg, hsv);
        if (hsv[1] < 0.15f) Color.colorToHSV(best, hsv); // nearly grey: use the most colourful bit
        if (hsv[1] < 0.12f) return 0; // black & white cover: keep the theme colours
        hsv[1] = Math.max(hsv[1], 0.5f);
        hsv[2] = Math.max(hsv[2], 0.8f);
        return Color.HSVToColor(hsv);
    }

    /** Colours the play button, bar and glow with the cover's colour. */
    void tintNowPlaying() {
        if (npPlay == null || npSeek == null) return;
        int a = npTint != 0 ? npTint : t.acc, a2 = npTint != 0 ? shiftHue(npTint, 28f) : t.acc2;
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{a2, a});
        g.setShape(GradientDrawable.OVAL);
        npPlay.setBackground(g);
        npPlay.setElevation(dp(10));
        npPlay.setOutlineSpotShadowColor(a);
        npSeek.getProgressDrawable().setTint(a);
        npSeek.getThumb().setTint(Color.WHITE);
        if (npStage != null) npStage.setGlow(a);
        Song s = cur();
        if (s != null && favs.contains(s.id)) npHeart.setTextColor(a);
        if (repeat) npRep.setTextColor(a);
        if (shuffle) npShuf.setTextColor(a);
    }

    static Bitmap softBlur(Bitmap b) {
        if (b == null) return null;
        Bitmap small = Bitmap.createScaledBitmap(b, 16, 16, true);
        Bitmap mid = Bitmap.createScaledBitmap(small, 64, 64, true);
        return Bitmap.createScaledBitmap(mid, 256, 256, true);
    }

    Bitmap npPicture() {
        if (npPic != null) return npPic;
        String u = prefs.getString("np_pic", null);
        if (u == null) return null;
        try (java.io.InputStream in = getContentResolver().openInputStream(Uri.parse(u))) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            npPic = BitmapFactory.decodeStream(in, null, o);
        } catch (Exception e) { npPic = null; }
        return npPic;
    }

    // ---------- background video: plays on repeat with no sound ----------
    void startVideo() {
        final String u = prefs.getString("np_video", null);
        if (u == null || npVideo == null) return;
        videoPos = Math.max(videoPos, prefs.getInt("np_video_pos", 0));
        final android.view.TextureView tv = npVideo;
        tv.setSurfaceTextureListener(new android.view.TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(android.graphics.SurfaceTexture st, int w, int h) {
                releaseVideoPlayer();
                MediaPlayer vp = new MediaPlayer();
                videoPlayer = vp;
                videoReady = false;
                try {
                    vp.setDataSource(MainActivity.this, Uri.parse(u));
                    vp.setSurface(new android.view.Surface(st));
                    vp.setLooping(true);
                    vp.setVolume(0f, 0f); // never any sound from the video
                    vp.setOnVideoSizeChangedListener((mp, vw, vh) -> cropVideo(tv, vw, vh));
                    vp.setOnPreparedListener(mp -> {
                        videoReady = true;
                        mp.setVolume(0f, 0f);
                        cropVideo(tv, mp.getVideoWidth(), mp.getVideoHeight());
                        if (videoPos > 0 && videoPos < mp.getDuration()) mp.seekTo(videoPos);
                        mp.start();
                    });
                    vp.setOnErrorListener((mp, what, extra) -> { toast("Couldn't play that video"); return true; });
                    vp.prepareAsync();
                } catch (Exception e) {
                    toast("Couldn't open that video. Choose it again in Player look.");
                    releaseVideoPlayer();
                }
            }
            @Override public void onSurfaceTextureSizeChanged(android.graphics.SurfaceTexture st, int w, int h) {
                if (videoPlayer != null && videoReady) cropVideo(tv, videoPlayer.getVideoWidth(), videoPlayer.getVideoHeight());
            }
            @Override public boolean onSurfaceTextureDestroyed(android.graphics.SurfaceTexture st) {
                releaseVideoPlayer();
                return true;
            }
            @Override public void onSurfaceTextureUpdated(android.graphics.SurfaceTexture st) { }
        });
    }

    /** Fills the screen with the video without stretching it. */
    void cropVideo(android.view.TextureView tv, int vw, int vh) {
        int w = tv.getWidth(), h = tv.getHeight();
        if (vw <= 0 || vh <= 0 || w <= 0 || h <= 0) return;
        float scale = Math.max((float) w / vw, (float) h / vh);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(vw * scale / w, vh * scale / h, w / 2f, h / 2f);
        tv.setTransform(m);
    }

    void releaseVideoPlayer() {
        MediaPlayer vp = videoPlayer;
        videoPlayer = null;
        if (vp == null) return;
        try { if (videoReady) { videoPos = vp.getCurrentPosition(); prefs.edit().putInt("np_video_pos", videoPos).apply(); } } catch (Exception ignored) { }
        videoReady = false;
        try { vp.release(); } catch (Exception ignored) { }
    }

    void stopVideo() {
        releaseVideoPlayer();
        npVideo = null;
        npBgImage = null;
    }

    // ---------- every half second: listening stats, sleep timer, fades, lyrics ----------
    void tickExtras() {
        long now = android.os.SystemClock.elapsedRealtime();
        long dt = lastTick == 0 ? 0 : Math.min(2000, now - lastTick);
        lastTick = now;
        Song cs = cur();
        if (cs != null && stats != null && isPlaying() && dt > 0) {
            String key = editKey(cs);
            stats.listen(key, cs.title, cs.artist, styleOf(cs), dt);
            songListened += dt;
            if (!songCounted && (songListened >= 30000 || (cs.duration > 0 && songListened >= cs.duration * 0.6))) {
                songCounted = true;
                stats.play(key);
            }
            stats.save(false);
        }
        // sleep timer: fades out over the last 20 seconds
        if (sleepMode == 1 && sleepAt > 0) {
            long left = sleepAt - now;
            if (left <= 0) sleepNow();
            else if (left < 20000 && player != null && fadeOld == null) { float v = left / 20000f; try { player.setVolume(v, v); } catch (Exception ignored) { } }
            if (npOpen && npSleepChip != null) npSleepChip.setText(sleepLabel());
        }
        // songs fade into each other
        int cf = prefs.getBoolean("smooth_fade", true) ? prefs.getInt("fade_secs", 4) * 1000 : 0;
        boolean lastBeforeSleep = sleepMode == 2 || (sleepMode == 3 && qi >= queue.size() - 1) || (sleepMode == 1 && sleepAt - now < 30000);
        if (cf > 0 && fadeOld == null && !repeat && !lastBeforeSleep && queue.size() > 1 && isPlaying()) {
            try {
                int d = player.getDuration(), pos = player.getCurrentPosition();
                if (d > cf * 3 && d - pos <= cf && d - pos > 400) startCrossfade(d - pos);
            } catch (Exception ignored) { }
        }
        if (npOpen && npLyrics && lrc != null) syncLyrics(false);
        // the best part of the song
        if (bestPart > 0 && player != null && false /* best part feature removed */) {
            try {
                int pos = player.getCurrentPosition();
                if (pos < bestPart - 3000) bestShown = false; // went back before it: celebrate again next time
                else if (!bestShown && isPlaying() && pos >= bestPart && pos < bestPart + 2500) { bestShown = true; bestPartFx(); }
            } catch (Exception ignored) { }
        }
    }

    /** Works out (once per song, then remembered) where the song is at its most powerful. */
    boolean bestBusy = false;
    final Map<String, List<Runnable>> bestQueued = new HashMap<>(); // songs being listened to → who's waiting for the answer

    /** Listens to the song (once, then remembered) to find its best part, and shows it while it plays.
     *  Then listens to the next song in line too, so it's ready before it starts. */
    void findBestPart(Song s) {
        bestBusy = false;
        if (!false /* best part feature removed */ || s == null) { showBestPart(); return; }
        final String key = editKey(s);
        final long id = s.id;
        bestFor = id;
        JSONObject cache = prefJson("best_parts2");
        if (cache.has(key)) { bestPart = cache.optInt(key, -1); showBestPart(); prefetchBest(); return; }
        bestBusy = true;
        showBestPart();
        analyse(s, () -> {
            if (bestFor == id) { bestPart = prefJson("best_parts2").optInt(key, -1); bestBusy = false; showBestPart(); }
            prefetchBest();
        });
    }

    /** One song at a time, so the phone never gets busy. */
    void analyse(Song s, Runnable done) {
        final String key = editKey(s);
        List<Runnable> waiting = bestQueued.get(key);
        if (waiting != null) { if (done != null) waiting.add(done); return; } // already listening to it: just wait for the answer
        waiting = new ArrayList<>();
        if (done != null) waiting.add(done);
        bestQueued.put(key, waiting);
        new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); // never slows the app or music down
            int ms = BestPart.find(getApplicationContext(), s.uri);
            handler.post(() -> {
                List<Runnable> w = bestQueued.remove(key);
                try {
                    JSONObject c = prefJson("best_parts2");
                    c.put(key, ms);
                    prefs.edit().putString("best_parts2", c.toString()).apply();
                } catch (Exception ignored) { }
                if (w != null) for (Runnable r : w) r.run();
            });
        }, "best-part").start();
    }

    void prefetchBest() {
        if (queue.size() < 2 || savingNow) return; // battery saver: only the song that's playing
        Song nx = queue.get((qi + 1) % queue.size());
        if (nx != null && !prefJson("best_parts2").has(editKey(nx))) analyse(nx, null);
    }

    /** "Finding the best part…" while it listens, then "Best part 1:23" (tap to go there) and a star on the progress bars. */
    void showBestPart() {
        boolean on = false /* best part feature removed */;
        int mark = on && bestPart > 0 ? bestPart : -1;
        if (seek instanceof MarkSeekBar) ((MarkSeekBar) seek).setMark(mark);
        if (npSeek instanceof MarkSeekBar) ((MarkSeekBar) npSeek).setMark(mark);
        if (npBestChip == null) return;
        if (!on || (!bestBusy && bestPart <= 0)) { npBestChip.setVisibility(View.GONE); return; }
        npBestChip.setVisibility(View.VISIBLE);
        npBestChip.setText(bestBusy ? TextUtils.concat(icon(R.drawable.ic_auto, 1f), " Finding the best part…")
                : TextUtils.concat(icon(R.drawable.ic_auto, 1f), " Best part " + fmt(bestPart)));
        npBestChip.setAlpha(bestBusy ? 0.7f : 1f);
    }

    TextView npBestChip;

    /** A progress bar with a little star where the song's best part starts. */
    class MarkSeekBar extends SeekBar {
        int mark = -1;
        final Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int color;
        MarkSeekBar(Context c, int color) { super(c); this.color = color; }

        void setMark(int ms) { if (ms != mark) { mark = ms; invalidate(); } }

        @Override protected synchronized void onDraw(Canvas c) {
            super.onDraw(c);
            if (mark <= 0 || getMax() <= 1 || mark >= getMax()) return;
            float x = getPaddingLeft() + (getWidth() - getPaddingLeft() - getPaddingRight()) * (mark / (float) getMax());
            float cy = getHeight() / 2f, r = dp(5);
            Path star = new Path();
            for (int k = 0; k < 10; k++) {
                double a = -Math.PI / 2 + k * Math.PI / 5;
                float rr = k % 2 == 0 ? r : r * 0.45f;
                float px = x + (float) Math.cos(a) * rr, py = cy - dp(9) + (float) Math.sin(a) * rr;
                if (k == 0) star.moveTo(px, py); else star.lineTo(px, py);
            }
            star.close();
            mp.setColor(0x66000000);
            c.save(); c.translate(0, dp(1)); c.drawPath(star, mp); c.restore();
            mp.setColor(color);
            c.drawPath(star, mp);
        }
    }

    ValueAnimator coverAnim;

    /** At the best part the album covers on screen move in the theme's own way, then settle back:
     *  cards shuffle, Matrix glitches, Sunset sinks like the sun, Chess hops like knights… (Dark and White stay still). */
    void coverFx() {
        if (t.name.equals("Dark") || t.name.equals("White")) return;
        final List<View> kids = new ArrayList<>();
        final boolean single;
        if (npOpen && npStage != null) { kids.add(npStage); single = true; }
        else if (listView != null && listView.getVisibility() == View.VISIBLE) {
            for (int i = 0; i < listView.getChildCount(); i++) kids.add(listView.getChildAt(i));
            single = false;
        } else return;
        if (kids.isEmpty()) return;
        if (coverAnim != null) coverAnim.cancel();
        final String lk = look();
        final int n = kids.size(), cols = single ? 1 : (grid ? gridCols() : 1);
        final float D = 4.0f;
        // card shuffle: two rounds of swapping places
        final int[] p1 = derange(n), p2 = derange(n);
        final float[] lx = new float[n], ly = new float[n];
        for (int i = 0; i < n; i++) { lx[i] = kids.get(i).getLeft(); ly[i] = kids.get(i).getTop(); }
        for (View v : kids) v.setCameraDistance(9000 * getResources().getDisplayMetrics().density);
        coverAnim = ValueAnimator.ofFloat(0f, D);
        coverAnim.setDuration((long) (D * 1000));
        coverAnim.setInterpolator(new android.view.animation.LinearInterpolator());
        coverAnim.addUpdateListener(x -> {
            float tt = (float) x.getAnimatedValue();
            float e = tt < 0.4f ? tt / 0.4f : tt > D - 0.9f ? (D - tt) / 0.9f : 1f;
            e = e * e * (3 - 2 * e);
            for (int i = 0; i < n; i++) {
                View v = kids.get(i);
                int col = i % cols, row = i / cols;
                float tx = 0, ty = 0, rot = 0, roty = 0, sc = 1, al = 1, tz = 0;
                switch (lk) {
                    case "cards": { // shuffle: swap places twice, spinning, then deal back
                        float mx, my;
                        if (single) { roty = 720 * smooth((tt - 0.3f) / 2.6f); break; }
                        float a1 = smooth((tt - 0.3f) / 0.9f), a2 = smooth((tt - 1.5f) / 0.9f), a3 = smooth((tt - 2.8f) / 0.8f);
                        float x1 = lx[p1[i]] - lx[i], y1 = ly[p1[i]] - ly[i], x2 = lx[p2[i]] - lx[i], y2 = ly[p2[i]] - ly[i];
                        mx = x1 * a1 + (x2 - x1) * a2 - x2 * a3;
                        my = y1 * a1 + (y2 - y1) * a2 - y2 * a3;
                        tx = mx; ty = my;
                        rot = (float) Math.sin(Math.PI * (a1 + a2 + a3)) * 22 * (i % 2 == 0 ? 1 : -1);
                        tz = dp(8) * e;
                        break;
                    }
                    case "matrix": { // glitch: jitter and flicker
                        java.util.Random r = new java.util.Random((long) (tt * 20) * 31 + i);
                        tx = e * (r.nextFloat() - 0.5f) * dp(16) * (r.nextInt(6) == 0 ? 3 : 1);
                        al = 1 - e * (r.nextInt(4) == 0 ? 0.5f : 0.1f);
                        break;
                    }
                    case "chess": { // knight hops: an L-shaped jump and back
                        float ph = smooth((tt - 0.3f - (i % 3) * 0.15f) / 1.0f) - smooth((tt - 2.2f - (i % 3) * 0.15f) / 1.0f);
                        float w = v.getWidth(), h = v.getHeight();
                        tx = ph * w * 0.5f * (i % 2 == 0 ? 1 : -1);
                        ty = ph * h * 0.35f * (row % 2 == 0 ? 1 : -1) - (float) Math.sin(Math.PI * Math.min(1, ph)) * dp(18);
                        tz = dp(6) * e;
                        break;
                    }
                    case "retro": { // march like space invaders, in pixel steps
                        float step = (float) Math.floor(tt * 3);
                        tx = e * ((step % 4 < 2) ? dp(12) : -dp(12));
                        ty = e * (step % 2) * dp(4);
                        break;
                    }
                    case "synth": case "neon": case "moon": { // pulse to the beat
                        sc = 1 + e * 0.08f * (float) Math.abs(Math.sin(tt * Math.PI * 2));
                        if (lk.equals("neon")) al = 1 - e * 0.3f * (float) Math.abs(Math.sin(tt * 23 + i) * Math.sin(tt * 7));
                        break;
                    }
                    case "stars": // zero gravity: floating and turning slowly
                        tx = e * (float) Math.sin(tt * 1.3 + i) * dp(10);
                        ty = e * (float) Math.cos(tt * 1.1 + i * 1.7) * dp(10);
                        rot = e * (float) Math.sin(tt + i) * 8;
                        break;
                    case "bubbles": // float up and wobble
                        ty = -e * dp(16) * (0.5f + 0.5f * (float) Math.sin(tt * 3 + i));
                        tx = e * (float) Math.sin(tt * 4 + i) * dp(5);
                        sc = 1 + e * 0.04f * (float) Math.sin(tt * 5 + i);
                        break;
                    case "embers": case "steam": // heat shimmer, rising
                        ty = -e * dp(7) * (float) Math.abs(Math.sin(tt * 6 + i));
                        sc = 1 + e * 0.03f * (float) Math.sin(tt * 10 + i);
                        break;
                    case "petals": case "leaves": // sway like leaves in the wind
                        v.setPivotX(v.getWidth() / 2f); v.setPivotY(0);
                        rot = e * (float) Math.sin(tt * 3 + i * 0.7) * 10;
                        break;
                    case "snow": // shiver with cold
                        tx = e * (float) Math.sin(tt * 60 + i) * dp(2.5f);
                        al = 1 - e * 0.15f;
                        break;
                    case "fireflies": // blink one after another
                        al = 1 - e * 0.6f * (0.5f + 0.5f * (float) Math.sin(tt * 5 - i * 0.8));
                        break;
                    case "aurora": // a wave rolling across
                        ty = e * (float) Math.sin(tt * 3 - col * 0.9 - row * 0.5) * dp(10);
                        break;
                    case "sparkle": // twinkle: pop one after another
                        sc = 1 + e * 0.12f * (float) Math.pow(Math.max(0, Math.sin(tt * 6 - i * 1.3)), 4);
                        break;
                    case "rain": // drip in waves
                        ty = e * dp(6) * (float) Math.abs(Math.sin(tt * 4 - row - col * 0.3));
                        break;
                    case "dust": // Paper and Graphite: flip like pages
                        roty = 360 * smooth((tt - 0.3f - i * 0.1f) / 0.9f);
                        break;
                    default: { // Sunset and the rest: sink like the setting sun, then rise again
                        float k = smooth((tt - 0.2f - col * 0.15f) / 1.3f) - smooth((tt - 2.4f - col * 0.15f) / 1.2f);
                        ty = k * dp(28);
                        al = 1 - k * 0.35f;
                    }
                }
                v.setTranslationX(tx); v.setTranslationY(ty); v.setRotation(rot); v.setRotationY(roty);
                v.setScaleX(sc); v.setScaleY(sc); v.setAlpha(al); v.setTranslationZ(tz);
            }
        });
        coverAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            void reset() {
                for (View v : kids) {
                    v.setTranslationX(0); v.setTranslationY(0); v.setRotation(0); v.setRotationY(0);
                    v.setScaleX(1); v.setScaleY(1); v.setAlpha(1); v.setTranslationZ(0);
                    v.setPivotX(v.getWidth() / 2f); v.setPivotY(v.getHeight() / 2f);
                }
            }
            @Override public void onAnimationEnd(android.animation.Animator a) { reset(); }
            @Override public void onAnimationCancel(android.animation.Animator a) { reset(); }
        });
        coverAnim.start();
    }

    static float smooth(float k) { k = Math.max(0, Math.min(1, k)); return k * k * (3 - 2 * k); }

    /** A shuffle where every cover moves to a different place. */
    int[] derange(int n) {
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = i;
        if (n < 2) return p;
        for (int tries = 0; tries < 20; tries++) {
            for (int i = n - 1; i > 0; i--) { int j = random.nextInt(i + 1); int tmp = p[i]; p[i] = p[j]; p[j] = tmp; }
            boolean ok = true;
            for (int i = 0; i < n; i++) if (p[i] == i) { ok = false; break; }
            if (ok) return p;
        }
        for (int i = 0; i < n; i++) p[i] = (i + 1) % n;
        return p;
    }

    /** Shakes the whole screen for a moment, then it settles back. */
    void shakeScreen() {
        ValueAnimator va = ValueAnimator.ofFloat(1f, 0f);
        va.setDuration(1300);
        va.addUpdateListener(x -> {
            float k = (float) x.getAnimatedValue();
            screen.setTranslationX((float) (Math.random() * 2 - 1) * dp(7) * k);
            screen.setTranslationY((float) (Math.random() * 2 - 1) * dp(5) * k);
        });
        va.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { screen.setTranslationX(0); screen.setTranslationY(0); }
        });
        va.start();
    }

    /** The celebration: the theme's own moment and a pulse (no sign). */
    void bestPartFx() {
        if (screen == null) return;
        if (fx()) coverFx(); // the album covers move, each theme in its own way (the background stays as it is)
        if (npStage != null && npOpen) {
            npStage.animate().scaleX(1.08f).scaleY(1.08f).setDuration(220).withEndAction(() -> npStage.animate().scaleX(1f).scaleY(1f).setDuration(400).start()).start();
        }
    }

    void startCrossfade(int len) {
        MediaPlayer old = player;
        if (old == null) return;
        old.setOnCompletionListener(mp -> releaseFade());
        fadeOld = old;
        player = null;
        wrapped = qi >= queue.size() - 1;
        qi = (qi + 1) % queue.size();
        crossStarting = true;
        prepare(true);
        crossStarting = false;
        if (player == null) { releaseFade(); return; }
        fadeStart = android.os.SystemClock.elapsedRealtime();
        fadeLen = Math.max(500, len);
        handler.post(fadeStep);
    }

    final Runnable fadeStep = new Runnable() {
        @Override public void run() {
            if (fadeOld == null) return;
            float k = Math.min(1f, (android.os.SystemClock.elapsedRealtime() - fadeStart) / (float) fadeLen);
            // equal-power curve: the sound stays just as loud in the middle of the change
            float in = (float) Math.sin(k * Math.PI / 2), out = (float) Math.cos(k * Math.PI / 2);
            try { if (player != null) player.setVolume(in, in); fadeOld.setVolume(out, out); } catch (Exception ignored) { }
            if (k >= 1f) releaseFade(); else handler.postDelayed(this, 50);
        }
    };

    void releaseFade() {
        handler.removeCallbacks(fadeStep);
        if (fadeOld != null) {
            try { fadeOld.release(); } catch (Exception ignored) { }
            fadeOld = null;
            try { if (player != null) player.setVolume(1f, 1f); } catch (Exception ignored) { }
        }
    }

    // ---------- sleep timer (off unless you turn it on) ----------
    TextView npSleepChip;

    String sleepLabel() {
        if (sleepMode == 0) return "Sleep timer: off";
        if (sleepMode == 2) return "Sleep: end of song";
        if (sleepMode == 3) return "Sleep: end of album";
        long left = Math.max(0, sleepAt - android.os.SystemClock.elapsedRealtime());
        return "Sleep in " + fmt(left);
    }

    void sleepNow() {
        releaseFade();
        try { if (player != null) { if (player.isPlaying()) player.pause(); player.setVolume(1f, 1f); } } catch (Exception ignored) { }
        sleepMode = 0;
        sleepAt = 0;
        refresh();
        refreshNowPlaying();
        toast("Sleep timer: music stopped. Good night!");
    }

    void showSleepTimer() {
        LinearLayout box = cardBox();
        box.addView(label("Sleep timer", t.ink, 20, true));
        box.addView(label("Stops the music by itself. It's off unless you turn it on here.", t.mute, 13, false));
        final AlertDialog[] dlg = new AlertDialog[1];
        String[] names = {"Off", "15 minutes", "30 minutes", "45 minutes", "1 hour", "End of this song", "End of this album"};
        int curPick = sleepMode == 0 ? 0 : sleepMode == 2 ? 5 : sleepMode == 3 ? 6 : -1;
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            Button b = pill(names[i], i == curPick);
            if (i != curPick) b.setBackground(round(withAlpha(t.ink, 18), 20));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
            lp.setMargins(0, dp(i == 0 ? 12 : 6), 0, 0);
            box.addView(b, lp);
            b.setOnClickListener(v -> {
                try { if (player != null) player.setVolume(1f, 1f); } catch (Exception ignored) { }
                if (k == 0) { sleepMode = 0; sleepAt = 0; toast("Sleep timer off"); }
                else if (k <= 4) {
                    int min = k == 4 ? 60 : k * 15;
                    sleepMode = 1;
                    sleepAt = android.os.SystemClock.elapsedRealtime() + min * 60000L;
                    toast("Music stops in " + (min == 60 ? "1 hour" : min + " minutes"));
                } else { sleepMode = k == 5 ? 2 : 3; toast(k == 5 ? "Music stops after this song" : "Music stops after this album"); }
                if (npSleepChip != null) npSleepChip.setText(sleepLabel());
                dlg[0].dismiss();
            });
        }
        dlg[0] = showCard(box);
    }

    LinearLayout cardBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(18), dp(20), dp(16));
        box.setBackground(round(t.card, 24));
        return box;
    }

    AlertDialog showCard(View box) {
        ScrollView sc = new ScrollView(this);
        sc.addView(box);
        AlertDialog d = new AlertDialog.Builder(this).setView(sc).create();
        d.show();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        return d;
    }

    // ---------- sound: equalizer per headset + fades ----------
    static final String[] EQ_NAMES = {"Flat", "Bass", "Rock", "Pop", "Vocal", "Jazz", "Classical", "Electronic", "Custom"};
    static final int[][] EQ_PRESETS = {{0, 0, 0, 0, 0}, {600, 400, 0, 0, 0}, {500, 300, -100, 300, 500}, {-100, 200, 500, 200, -100},
            {-200, -100, 400, 400, 100}, {400, 200, -200, 200, 500}, {500, 300, -200, 400, 400}, {500, 300, 0, 200, 500}};

    /** The headset that's plugged in or connected, so each one keeps its own sound. */
    String audioDevice() {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            for (android.media.AudioDeviceInfo d : am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)) {
                int ty = d.getType();
                boolean bt = ty == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || ty == 26 || ty == 27;
                boolean wired = ty == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET || ty == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES;
                boolean usb = ty == android.media.AudioDeviceInfo.TYPE_USB_HEADSET;
                if (!bt && !wired && !usb) continue;
                String n = d.getProductName() == null ? "" : d.getProductName().toString().trim();
                if (n.isEmpty() || n.equalsIgnoreCase(Build.MODEL) || !bt) n = bt ? "Bluetooth headset" : usb ? "USB headset" : "Wired headset";
                return n;
            }
        } catch (Exception ignored) { }
        return "Phone speaker";
    }

    JSONObject eqAll() { return prefJson("eq_cfg"); }

    JSONObject eqFor(String dev) { JSONObject o = eqAll().optJSONObject(dev); return o == null ? new JSONObject() : o; }

    void saveEq(String dev, JSONObject cfg) {
        try { JSONObject all = eqAll(); all.put(dev, cfg); prefs.edit().putString("eq_cfg", all.toString()).apply(); } catch (Exception ignored) { }
    }

    static int presetLevel(int preset, int band, int n) {
        int[] pr = EQ_PRESETS[Math.max(0, Math.min(7, preset))];
        if (n <= 1) return pr[0];
        float f = band * 4f / (n - 1);
        int i = (int) Math.floor(f);
        if (i >= 4) return pr[4];
        float k = f - i;
        return Math.round(pr[i] * (1 - k) + pr[i + 1] * k);
    }

    int bandLevel(JSONObject cfg, int b, int n) {
        int preset = cfg.optInt("preset", 0);
        JSONArray lv = cfg.optJSONArray("levels");
        return preset == 8 && lv != null && b < lv.length() ? lv.optInt(b) : presetLevel(preset, b, n);
    }

    void applyEq() {
        releaseEq();
        if (player == null) return;
        JSONObject cfg = eqFor(audioDevice());
        if (!cfg.optBoolean("on", false)) return;
        try {
            eq = new android.media.audiofx.Equalizer(0, player.getAudioSessionId());
            short n = eq.getNumberOfBands();
            short[] r = eq.getBandLevelRange();
            for (short b = 0; b < n; b++) eq.setBandLevel(b, (short) Math.max(r[0], Math.min(r[1], bandLevel(cfg, b, n))));
            eq.setEnabled(true);
        } catch (Exception e) { eq = null; }
        try {
            int bs = cfg.optInt("bass", 0);
            if (bs > 0) {
                bass = new android.media.audiofx.BassBoost(0, player.getAudioSessionId());
                bass.setStrength((short) Math.min(1000, bs));
                bass.setEnabled(true);
            }
        } catch (Exception e) { bass = null; }
    }

    void releaseEq() {
        try { if (eq != null) eq.release(); } catch (Exception ignored) { }
        try { if (bass != null) bass.release(); } catch (Exception ignored) { }
        eq = null;
        bass = null;
    }

    void showSound() {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = cardBox();
        final String dev = audioDevice();
        // how many bands this phone has
        int n = 5, lo = -1500, hi = 1500;
        int[] freqs = {60000, 230000, 910000, 3600000, 14000000};
        try {
            android.media.audiofx.Equalizer probe = eq != null ? eq : new android.media.audiofx.Equalizer(0, player != null ? player.getAudioSessionId() : 0);
            n = probe.getNumberOfBands();
            short[] r = probe.getBandLevelRange();
            lo = r[0]; hi = r[1];
            freqs = new int[n];
            for (short b = 0; b < n; b++) freqs[b] = probe.getCenterFreq(b);
            if (probe != eq) probe.release();
        } catch (Exception ignored) { }
        final int N = n, LO = lo, HI = hi;
        final int[] F = freqs;
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            box.removeAllViews();
            JSONObject cfg = eqFor(dev);
            box.addView(label("Sound", t.ink, 20, true));
            box.addView(label("For: " + dev + ". Each headset keeps its own settings.", t.mute, 13, false));
            box.addView(section("Equalizer"));
            box.addView(choiceRow(new CharSequence[]{"Off", "On"}, () -> cfg.optBoolean("on", false) ? 1 : 0, i -> {
                try { cfg.put("on", i == 1); } catch (Exception ignored) { }
                saveEq(dev, cfg); applyEq(); fill[0].run();
            }));
            if (cfg.optBoolean("on", false)) {
                for (int row = 0; row < 2; row++) {
                    final int base = row * 4;
                    CharSequence[] names = new CharSequence[4];
                    for (int j = 0; j < 4; j++) names[j] = EQ_NAMES[base + j];
                    LinearLayout r = choiceRow(names, () -> cfg.optInt("preset", 0) - base, i -> {
                        try {
                            cfg.put("preset", base + i);
                            if (base + i == 1 && cfg.optInt("bass", 0) == 0) cfg.put("bass", 600);
                        } catch (Exception ignored) { }
                        saveEq(dev, cfg); applyEq(); fill[0].run();
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                    lp.setMargins(0, dp(8), 0, 0);
                    box.addView(r, lp);
                }
                if (cfg.optInt("preset", 0) == 8) box.addView(label("Custom", t.acc, 13, true));
                final SeekBar[] bars = new SeekBar[N];
                for (int b = 0; b < N; b++) {
                    LinearLayout row = new LinearLayout(this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    int hz = F[b] / 1000;
                    row.addView(label(hz >= 1000 ? (hz / 1000) + (hz % 1000 >= 100 ? "." + (hz % 1000) / 100 : "") + " kHz" : hz + " Hz", t.mute, 12, false),
                            new LinearLayout.LayoutParams(dp(62), -2));
                    SeekBar sb = new SeekBar(this);
                    sb.setMax(HI - LO);
                    sb.setProgress(bandLevel(cfg, b, N) - LO);
                    sb.getProgressDrawable().setTint(t.acc);
                    sb.getThumb().setTint(t.acc);
                    bars[b] = sb;
                    row.addView(sb, new LinearLayout.LayoutParams(0, -2, 1f));
                    box.addView(row);
                    sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                        @Override public void onProgressChanged(SeekBar s2, int pr, boolean u) { }
                        @Override public void onStartTrackingTouch(SeekBar s2) { }
                        @Override public void onStopTrackingTouch(SeekBar s2) {
                            try {
                                JSONArray lv = new JSONArray();
                                for (SeekBar x : bars) lv.put(x.getProgress() + LO);
                                cfg.put("levels", lv);
                                cfg.put("preset", 8);
                            } catch (Exception ignored) { }
                            saveEq(dev, cfg); applyEq(); fill[0].run();
                        }
                    });
                }
                LinearLayout brow = new LinearLayout(this);
                brow.setGravity(Gravity.CENTER_VERTICAL);
                brow.addView(label("Bass", t.ink, 13, true), new LinearLayout.LayoutParams(dp(62), -2));
                SeekBar bs = new SeekBar(this);
                bs.setMax(1000);
                bs.setProgress(cfg.optInt("bass", 0));
                bs.getProgressDrawable().setTint(t.acc2);
                bs.getThumb().setTint(t.acc2);
                brow.addView(bs, new LinearLayout.LayoutParams(0, -2, 1f));
                box.addView(brow);
                bs.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    @Override public void onProgressChanged(SeekBar s2, int pr, boolean u) { }
                    @Override public void onStartTrackingTouch(SeekBar s2) { }
                    @Override public void onStopTrackingTouch(SeekBar s2) {
                        try { cfg.put("bass", s2.getProgress()); } catch (Exception ignored) { }
                        saveEq(dev, cfg); applyEq();
                    }
                });
            }
            box.addView(section("Songs fade into each other"));
            int[] secs = {0, 2, 4, 8};
            int curF = prefs.getInt("fade_secs", 4);
            int pick = 0;
            for (int i = 0; i < secs.length; i++) if (secs[i] == curF) pick = i;
            final int fp = pick;
            box.addView(choiceRow(new CharSequence[]{"Off", "2 s", "4 s", "8 s"}, () -> fp, i -> prefs.edit().putInt("fade_secs", secs[i]).apply()));
            Button sys = pill("Phone's own equalizer", false);
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, dp(44));
            sl.setMargins(0, dp(14), 0, 0);
            box.addView(sys, sl);
            sys.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); openEqualizer(); });
        };
        fill[0].run();
        dlg[0] = showCard(box);
    }

    // ---------- lyrics: found online once, then saved so they work offline ----------
    final Set<String> lyricsBusy = new HashSet<>();
    List<long[]> lrcTimes;   // start time of each line
    List<String> lrc;        // synced lines (null = plain lyrics)
    int lrcIdx = -1;

    static String pickLyrics(JSONObject o) {
        if (o == null) return null;
        String sy = o.isNull("syncedLyrics") ? "" : o.optString("syncedLyrics", "");
        if (!sy.trim().isEmpty()) return sy.trim();
        String pl = o.isNull("plainLyrics") ? "" : o.optString("plainLyrics", "");
        return pl.trim().isEmpty() ? null : pl.trim();
    }

    void fetchLyrics(Song s, boolean manual) {
        if (s == null) return;
        final String key = editKey(s);
        if (!manual) {
            if (!prefs.getBoolean("auto_lyrics", true) || !lyricsOf(s).trim().isEmpty()) return;
            if (prefs.getStringSet("lyr_miss", new HashSet<>()).contains(key)) return;
        }
        if (!lyricsBusy.add(key)) return;
        if (manual) toast("Looking for lyrics…");
        pool.execute(() -> {
            String found = null;
            boolean reached = false;
            try {
                String artist = s.artist == null || s.artist.equals("Unknown artist") ? "" : s.artist;
                if (!artist.isEmpty()) {
                    try {
                        found = pickLyrics(new JSONObject(httpGet("https://lrclib.net/api/get?track_name=" + java.net.URLEncoder.encode(s.title, "UTF-8")
                                + "&artist_name=" + java.net.URLEncoder.encode(artist, "UTF-8") + (s.duration > 0 ? "&duration=" + s.duration / 1000 : ""))));
                        reached = true;
                    } catch (java.io.FileNotFoundException nf) { reached = true; }
                }
                if (found == null) {
                    JSONArray r = new JSONArray(httpGet("https://lrclib.net/api/search?q=" + java.net.URLEncoder.encode(cleanQuery(s), "UTF-8")));
                    reached = true;
                    for (int i = 0; i < r.length() && found == null; i++) {
                        JSONObject o = r.getJSONObject(i);
                        double d = o.optDouble("duration", 0);
                        if (s.duration > 0 && d > 0 && Math.abs(d - s.duration / 1000.0) > 10) continue;
                        found = pickLyrics(o);
                    }
                }
            } catch (Exception ignored) { }
            final String f = found;
            final boolean net = reached;
            handler.post(() -> {
                lyricsBusy.remove(key);
                if (f != null) {
                    try { JSONObject o = lyricsStore(); o.put(key, f); prefs.edit().putString("lyrics", o.toString()).apply(); } catch (Exception ignored) { }
                    if (manual) { toast("Lyrics found ✓"); npLyrics = true; }
                    Song c = cur();
                    if (c != null && editKey(c).equals(key)) refreshNowPlaying();
                } else {
                    if (net) {
                        Set<String> miss = new HashSet<>(prefs.getStringSet("lyr_miss", new HashSet<>()));
                        miss.add(key);
                        prefs.edit().putStringSet("lyr_miss", miss).apply();
                    }
                    if (manual) { toast(net ? "No lyrics found online. You can type them in." : "No internet. Try again later."); if (net) editLyrics(); }
                }
            });
        });
    }

    /** Lyrics with times like [01:23.45] scroll along with the song. */
    void showLyrics(Song s, boolean lyr) {
        lrc = null; lrcTimes = null; lrcIdx = -1;
        String txt = lyr ? lyricsOf(s) : "";
        if (txt.contains("[") && txt.matches("(?s).*\\[\\d+:\\d+.*")) {
            List<String> lines = new ArrayList<>();
            List<long[]> times = new ArrayList<>();
            java.util.regex.Pattern tp = java.util.regex.Pattern.compile("\\[(\\d+):(\\d+(?:[.:]\\d+)?)\\]");
            for (String line : txt.split("\n")) {
                java.util.regex.Matcher m = tp.matcher(line);
                List<Long> ts = new ArrayList<>();
                int end = 0;
                while (m.find() && m.start() == end) {
                    ts.add((long) (Integer.parseInt(m.group(1)) * 60000 + Double.parseDouble(m.group(2).replace(':', '.')) * 1000));
                    end = m.end();
                }
                if (ts.isEmpty()) continue;
                String words = line.substring(end).trim();
                for (Long tm : ts) { times.add(new long[]{tm}); lines.add(words.isEmpty() ? "♪" : words); }
            }
            // in time order
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < lines.size(); i++) order.add(i);
            Collections.sort(order, (x, y) -> Long.compare(times.get(x)[0], times.get(y)[0]));
            if (!order.isEmpty()) {
                lrc = new ArrayList<>(); lrcTimes = new ArrayList<>();
                for (int i : order) { lrc.add(lines.get(i)); lrcTimes.add(times.get(i)); }
                syncLyrics(true);
                return;
            }
        }
        npLyricsText.setText(txt);
    }

    void syncLyrics(boolean force) {
        if (lrc == null || npLyricsText == null) return;
        int pos = 0;
        try { if (player != null) pos = player.getCurrentPosition(); } catch (Exception ignored) { }
        int idx = -1;
        for (int i = 0; i < lrcTimes.size(); i++) if (lrcTimes.get(i)[0] <= pos + 300) idx = i; else break;
        if (idx == lrcIdx && !force) return;
        lrcIdx = idx;
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        int curStart = 0;
        for (int i = 0; i < lrc.size(); i++) {
            int st = sb.length();
            sb.append(lrc.get(i));
            boolean on = i == idx;
            if (on) curStart = st;
            sb.setSpan(new android.text.style.ForegroundColorSpan(on ? t.ink : withAlpha(t.ink, i < idx ? 90 : 130)), st, sb.length(), 0);
            if (on) sb.setSpan(new android.text.style.RelativeSizeSpan(1.18f), st, sb.length(), 0);
            sb.append("\n");
        }
        npLyricsText.setText(sb);
        final int cs = curStart;
        npLyricsText.post(() -> {
            android.text.Layout l = npLyricsText.getLayout();
            if (l == null || npLyricsBox == null) return;
            int y = l.getLineTop(l.getLineForOffset(cs)) + npLyricsText.getPaddingTop() - npLyricsBox.getHeight() / 3;
            npLyricsBox.smoothScrollTo(0, Math.max(0, y));
        });
    }

    // ---------- lyrics ----------
    JSONObject lyricsStore() { return prefJson("lyrics"); }

    String lyricsOf(Song s) { return s == null ? "" : lyricsStore().optString(editKey(s), ""); }

    boolean hasLyrics() { return !lyricsOf(cur()).trim().isEmpty(); }

    void editLyrics() {
        Song s = cur();
        if (s == null) return;
        EditText in = new EditText(this);
        in.setText(lyricsOf(s));
        in.setHint("Paste or type the lyrics here");
        in.setMinLines(6);
        in.setGravity(Gravity.TOP);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(in);
        dialog().setTitle("Lyrics: " + s.title).setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        JSONObject o = lyricsStore();
                        String txt = in.getText().toString().trim();
                        if (txt.isEmpty()) o.remove(editKey(s)); else o.put(editKey(s), txt);
                        prefs.edit().putString("lyrics", o.toString()).apply();
                    } catch (Exception ignored) { }
                    npLyrics = hasLyrics();
                    refreshNowPlaying();
                })
                .setNegativeButton("Cancel", null).show();
    }

    void openEqualizer() {
        Intent i = new Intent(android.media.audiofx.AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL);
        if (player != null) i.putExtra(android.media.audiofx.AudioEffect.EXTRA_AUDIO_SESSION, player.getAudioSessionId());
        i.putExtra(android.media.audiofx.AudioEffect.EXTRA_PACKAGE_NAME, getPackageName());
        i.putExtra(android.media.audiofx.AudioEffect.EXTRA_CONTENT_TYPE, android.media.audiofx.AudioEffect.CONTENT_TYPE_MUSIC);
        try { startActivityForResult(i, 4250); } catch (Exception e) { toast("This phone has no equalizer"); }
    }

    // ---------- Now playing look ----------
    void showPlayerLook() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(12));
        box.setBackground(round(t.card, 24));
        box.addView(label("Player look", t.ink, 20, true));
        final AlertDialog[] dlg = new AlertDialog[1];

        box.addView(section("Cover"));
        final String[] style = {prefs.getString("np_style", "disk")};
        box.addView(choiceRow(new CharSequence[]{icText(R.drawable.ic_disc, "Disk"), icText(R.drawable.ic_image, "Picture")}, () -> style[0].equals("disk") ? 0 : 1,
                i -> style[0] = i == 0 ? "disk" : "picture"));
        box.addView(label("Disk spins while the song plays. Picture shows the song's cover.", t.mute, 12, false));

        box.addView(section("Dancing animal"));
        final String[] petPick = {pet()};
        box.addView(choiceRow(new CharSequence[]{"Off", "Cat", "Dog", "Frog", "Penguin"}, () -> {
            for (int i = 0; i < PETS.length; i++) if (PETS[i].equals(petPick[0])) return i;
            return 1;
        }, i -> petPick[0] = PETS[i]));
        box.addView(label("It dances while music plays and sleeps when you pause. Tap it to make it jump.", t.mute, 12, false));
        android.widget.CheckBox fxBox = new android.widget.CheckBox(this);
        fxBox.setText("Game-style animations (bounces, hearts, confetti)");
        fxBox.setTextColor(t.ink);
        fxBox.setButtonTintList(android.content.res.ColorStateList.valueOf(t.acc));
        fxBox.setChecked(fx());
        box.addView(fxBox);
        box.addView(section("Cover size"));
        final boolean[] big = {prefs.getBoolean("np_big", false)};
        box.addView(choiceRow(new String[]{"Normal", "Big"}, () -> big[0] ? 1 : 0, i -> big[0] = i == 1));

        box.addView(section("Background"));
        final String[] keys = {"theme", "cover", "blur", "colours", "picture", "video"};
        final String[] bg = {npBg()};
        box.addView(choiceRow(new String[]{"Theme", "Cover", "Blur", "Colours", "Picture", "Video"}, () -> {
            for (int i = 0; i < keys.length; i++) if (keys[i].equals(bg[0])) return i;
            return 0;
        }, i -> bg[0] = keys[i]));
        box.addView(label("Theme = your theme's moving background. Cover = the song's cover, clear. Blur = blurred cover. Video plays on repeat with no sound.", t.mute, 12, false));
        LinearLayout pickRow = new LinearLayout(this);
        pickRow.setPadding(0, dp(8), 0, 0);
        Button pic = pill(prefs.getString("np_pic", null) == null ? "Choose picture" : "Change picture", false);
        pic.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); pickMedia(PICK_NP_PIC, "image/*"); });
        Button vid = pill(prefs.getString("np_video", null) == null ? "Choose video" : "Change video", false);
        vid.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); pickMedia(PICK_NP_VIDEO, "video/*"); });
        pickRow.addView(pic, new LinearLayout.LayoutParams(0, dp(42), 1f));
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(0, dp(42), 1f);
        vl.setMargins(dp(8), 0, 0, 0);
        pickRow.addView(vid, vl);
        box.addView(pickRow);

        box.addView(section("How dark the background is"));
        SeekBar dim = new SeekBar(this);
        dim.setMax(230);
        dim.setProgress(prefs.getInt("np_shade", 60));
        box.addView(dim);

        Button done = pill("Save", true);
        LinearLayout.LayoutParams dpm = new LinearLayout.LayoutParams(-1, dp(46));
        dpm.setMargins(0, dp(16), 0, 0);
        box.addView(done, dpm);
        done.setOnClickListener(v -> {
            if (dlg[0] != null) dlg[0].dismiss();
            boolean petChanged = !petPick[0].equals(pet());
            prefs.edit().putString("pet", petPick[0]).putBoolean("fx", fxBox.isChecked()).apply();
            if (petChanged) { buildUi(); }
            prefs.edit().putString("np_style", style[0]).putBoolean("np_big", big[0])
                    .putInt("np_shade", dim.getProgress()).putString("np_bg", bg[0]).apply();
            if (bg[0].equals("picture") && prefs.getString("np_pic", null) == null) { pickMedia(PICK_NP_PIC, "image/*"); return; }
            if (bg[0].equals("video") && prefs.getString("np_video", null) == null) { pickMedia(PICK_NP_VIDEO, "video/*"); return; }
            if (npOpen) openNowPlaying(false);
        });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        dlg[0] = new AlertDialog.Builder(this).setView(scroll).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    void pickMedia(int req, String type) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(type);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(i, req); } catch (Exception e) { toast("Couldn't open your files"); }
    }

    /** The big cover: a spinning disk with the cover in the middle, or the cover as a picture. */
    class CoverStage extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final Path clip = new Path();
        Bitmap art;
        float angle = 0f, base = 0f;
        ValueAnimator spin;
        CoverStage(Context c) { super(c); }

        void setArt(Bitmap b) { art = b; invalidate(); }

        int glow = 0;
        void setGlow(int c) { if (glow != c) { glow = c; invalidate(); } }

        void setSpinning(boolean on) {
            if (on) {
                if (spin == null) {
                    spin = ValueAnimator.ofFloat(0f, 360f);
                    spin.setDuration(9000);
                    spin.setRepeatCount(ValueAnimator.INFINITE);
                    spin.setInterpolator(new LinearInterpolator());
                    spin.addUpdateListener(a -> { angle = ((float) a.getAnimatedValue() + base) % 360f; invalidate(); });
                }
                if (savingNow) return; // battery saver: the disc stays still
                if (!spin.isStarted()) { base = angle; spin.start(); loop(spin); }
            } else if (spin != null && spin.isStarted()) {
                float keep = angle;
                spin.cancel();
                angle = keep;
                invalidate();
            }
        }

        @Override protected void onDetachedFromWindow() {
            if (spin != null) spin.cancel();
            super.onDetachedFromWindow();
        }

        void drawCover(Canvas c, RectF r) {
            if (art != null) {
                int w = art.getWidth(), h = art.getHeight(), sd = Math.min(w, h);
                p.setShader(null);
                p.setAlpha(255);
                c.drawBitmap(art, new android.graphics.Rect((w - sd) / 2, (h - sd) / 2, (w - sd) / 2 + sd, (h - sd) / 2 + sd), r, p);
            } else {
                p.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom, t.acc2, t.acc, android.graphics.Shader.TileMode.CLAMP));
                c.drawRect(r, p);
                p.setShader(null);
                p.setColor(Color.WHITE);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(r.width() * 0.35f);
                c.drawText("♪", r.centerX(), r.centerY() + r.width() * 0.12f, p);
            }
        }

        @Override protected void onDraw(Canvas c) {
            float side = Math.min(getWidth(), getHeight());
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = side / 2f;
            if (side <= 0) return;
            p.setStyle(Paint.Style.FILL);
            if (glow != 0) {
                p.setShader(new android.graphics.RadialGradient(cx, cy, r * 1.08f,
                        new int[]{withAlpha(glow, 150), withAlpha(glow, 60), withAlpha(glow, 0)},
                        new float[]{0.55f, 0.8f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                c.drawCircle(cx, cy, r * 1.08f, p);
                p.setShader(null);
                r *= 0.92f;
            }
            if (npDisk()) {
                // shadow, record, grooves, cover label, hole
                p.setColor(withAlpha(Color.BLACK, 90));
                c.drawCircle(cx, cy + r * 0.04f, r * 0.98f, p);
                c.save();
                c.rotate(angle, cx, cy);
                p.setColor(Color.parseColor("#121116"));
                c.drawCircle(cx, cy, r * 0.97f, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, side / 260f));
                p.setColor(Color.parseColor("#26242C"));
                for (float k = 0.94f; k > 0.62f; k -= 0.04f) c.drawCircle(cx, cy, r * k, p);
                // light streak
                p.setStrokeWidth(side / 30f);
                p.setColor(withAlpha(Color.WHITE, 16));
                c.drawArc(cx - r * 0.8f, cy - r * 0.8f, cx + r * 0.8f, cy + r * 0.8f, 200, 30, false, p);
                c.drawArc(cx - r * 0.8f, cy - r * 0.8f, cx + r * 0.8f, cy + r * 0.8f, 20, 30, false, p);
                p.setStyle(Paint.Style.FILL);
                float lr = r * 0.6f;
                clip.reset();
                clip.addCircle(cx, cy, lr, Path.Direction.CW);
                c.save();
                c.clipPath(clip);
                drawCover(c, new RectF(cx - lr, cy - lr, cx + lr, cy + lr));
                c.restore();
                p.setColor(Color.parseColor("#121116"));
                c.drawCircle(cx, cy, r * 0.05f, p);
                c.restore();
            } else {
                float half = r * 0.96f, rad = side * 0.06f;
                RectF rr = new RectF(cx - half, cy - half, cx + half, cy + half);
                p.setColor(withAlpha(Color.BLACK, 80));
                c.drawRoundRect(new RectF(rr.left + side * 0.01f, rr.top + side * 0.03f, rr.right + side * 0.01f, rr.bottom + side * 0.03f), rad, rad, p);
                clip.reset();
                clip.addRoundRect(rr, rad, rad, Path.Direction.CW);
                c.save();
                c.clipPath(clip);
                drawCover(c, rr);
                c.restore();
            }
        }
    }




    // ---------- Convert: link → MP3 ----------
    // the line lives in ConvertService so it keeps going when the app is closed
    static MainActivity live;       // the open app, if any
    static volatile Converter converter;   // the one running now (one at a time)
    static volatile String[] convItem;     // {link, name, kbps, lookup} being converted
    Runnable convertUi;             // redraws the open Convert window
    static volatile String convStatus = "";
    static volatile int convPercent = 0;
    static volatile Converter.Result convResult;
    static volatile String convLink = "";
    /** Songs waiting their turn: {link, name to show, kbps, look up online "1"/"0"}. */
    static final List<String[]> convLine = new ArrayList<>();
    static int convDone = 0;

    String convPrefill = null;
    boolean convAuto = false;
    int beforeConvert = SONGS;

    /** Convert is a page that slides in, like the other tabs (not a window on top). */
    void showConvert(String prefill, boolean autoStart) {
        convPrefill = prefill;
        convAuto = autoStart;
        if (mode != CONVERT) beforeConvert = mode == ALBUM ? ALBUMS : (mode == GAME || mode == GAMES || mode == RECENT || mode == ADDED) ? SONGS : mode;
        setMode(CONVERT);
    }

    View buildConvert(String prefill, boolean autoStart) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(10), dp(16), dp(24));
        box.addView(label(icText(R.drawable.ic_download, "Convert a link"), t.ink, 20, true));
        TextView sub = label("Search YouTube or paste a link. The song is saved as an MP3 in your music, sorted into its style folder.", t.mute, 13, false);
        sub.setPadding(0, dp(2), 0, dp(10));
        box.addView(sub);

        // search YouTube
        LinearLayout sRow = new LinearLayout(this);
        sRow.setGravity(Gravity.CENTER_VERTICAL);
        sRow.setPadding(dp(12), 0, dp(4), 0);
        sRow.setBackground(round(withAlpha(t.ink, 16), 22));
        TextView sIcon = label(ic(R.drawable.ic_search), t.mute, 18, false);
        sRow.addView(sIcon);
        EditText q = new EditText(this);
        q.setSingleLine(true);
        q.setHint("Search YouTube…");
        q.setHintTextColor(t.mute);
        q.setTextColor(t.ink);
        q.setBackground(null);
        q.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        q.setText(convQuery);
        sRow.addView(q, new LinearLayout.LayoutParams(0, dp(46), 1f));
        Button sGo = pill(ic(R.drawable.ic_search), true);
        sRow.addView(sGo);
        box.addView(sRow, new LinearLayout.LayoutParams(-1, -2));
        final boolean[] music = {prefs.getBoolean("conv_music", false)};
        LinearLayout srcRow = choiceRow(new CharSequence[]{"YouTube", "YouTube Music"}, () -> music[0] ? 1 : 0, i -> music[0] = i == 1);
        srcRow.setPadding(0, dp(8), 0, 0);
        box.addView(srcRow);
        TextView sMsg = label("", t.mute, 13, false);
        sMsg.setPadding(dp(4), dp(8), 0, 0);
        sMsg.setVisibility(View.GONE);
        box.addView(sMsg);
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        box.addView(results);

        // ---- recommended for you: songs like the ones you play most and love, that you don't have yet
        LinearLayout recHead = new LinearLayout(this);
        recHead.setGravity(Gravity.CENTER_VERTICAL);
        recHead.setPadding(0, dp(16), 0, dp(2));
        recHead.addView(label(icText(R.drawable.ic_auto, "Recommended for you"), t.ink, 17, true), new LinearLayout.LayoutParams(0, -2, 1f));
        Button recMore = pill("New picks", false);
        recMore.setTextSize(12);
        recMore.setPadding(dp(12), 0, dp(12), 0);
        recHead.addView(recMore, new LinearLayout.LayoutParams(-2, dp(36)));
        box.addView(recHead);
        box.addView(label("Based on what you play most and your favorites, without songs you already have. Tap ▶ to hear one first.", t.mute, 12, false));
        if (prefs.getBoolean("gems", false)) {
            Button gemBtn = pill("💎 Hidden gems", false);
            gemBtn.setOnClickListener(v -> showGems());
            LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(42));
            gp.setMargins(0, dp(8), 0, dp(4));
            box.addView(gemBtn, gp);
        }
        final LinearLayout recBox = new LinearLayout(this);
        recBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(recBox);

        TextView orLink = label("Or paste a link", t.ink, 15, true);
        orLink.setPadding(0, dp(14), 0, dp(2));
        box.addView(orLink);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setHint("https://youtu.be/…");
        in.setHintTextColor(t.mute);
        in.setTextColor(t.ink);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        String start = prefill != null ? prefill : converter != null ? convLink : clipboardLink();
        if (start != null) in.setText(Converter.findUrl(start) != null ? Converter.findUrl(start) : start);
        row.addView(in, new LinearLayout.LayoutParams(0, -2, 1f));
        Button paste = pill(icText(R.drawable.ic_paste, "Paste"), false);
        paste.setOnClickListener(v -> { String c = clipboardLink(); if (c != null) in.setText(c); else toast("No link copied"); });
        row.addView(paste);
        box.addView(row);

        box.addView(section("Quality"));
        final int[] kb = {prefs.getInt("conv_kbps", 192)};
        final int[] kbs = {128, 192, 320};
        box.addView(choiceRow(new String[]{"128 kbps", "192 kbps", "320 kbps"}, () -> kb[0] == 128 ? 0 : kb[0] == 320 ? 2 : 1,
                i -> kb[0] = kbs[i]));
        android.widget.CheckBox look = new android.widget.CheckBox(this);
        look.setText("Find the proper name & cover online");
        look.setTextColor(t.ink);
        look.setButtonTintList(android.content.res.ColorStateList.valueOf(t.acc));
        look.setChecked(prefs.getBoolean("conv_lookup", true));
        box.addView(look);
        final Runnable[] loadRecs = new Runnable[1];
        final Runnable showRecs = () -> {
            recBox.removeAllViews();
            if (recs == null) { recBox.addView(label("Finding songs you might like…", t.mute, 13, false)); return; }
            if (recs.isEmpty()) { recBox.addView(label(recsMsg, t.mute, 13, false)); return; }
            LinearLayout line = null;
            for (int i = 0; i < recs.size(); i++) {
                final Converter.Hit h = recs.get(i);
                if (i % 2 == 0) {
                    line = new LinearLayout(this);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                    lp.setMargins(0, dp(10), 0, 0);
                    recBox.addView(line, lp);
                }
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1f);
                cp.setMargins(i % 2 == 0 ? 0 : dp(6), 0, i % 2 == 0 ? dp(6) : 0, 0);
                line.addView(recCard(h, i, () -> {
                    prefs.edit().putInt("conv_kbps", kb[0]).putBoolean("conv_lookup", look.isChecked()).apply();
                    startConvert(h.url, h.title, kb[0], look.isChecked());
                }, () -> in.setText(h.url)), cp);
            }
            if (recs.size() % 2 == 1 && line != null) line.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f)); // keeps the last card half width
        };
        loadRecs[0] = () -> {
            recs = null;
            showRecs.run();
            final List<Song> seeds = recSeeds();
            final Picks.Library mine = myLibrary();
            final Set<String> shown = recShown();
            pool.execute(() -> {
                List<Converter.Hit> out = new ArrayList<>();
                String err = null;
                Set<String> seen = new HashSet<>();
                List<List<Converter.Hit>> lists = new ArrayList<>();
                for (Song seed : seeds) {
                    try {
                        List<Converter.Hit> found = Converter.search(cleanQuery(seed), true);
                        if (found.isEmpty()) continue;
                        seen.add(found.get(0).url); // that's the song itself
                        lists.add(Converter.related(found.get(0).url));
                    } catch (Throwable e) { err = Converter.friendly(e); }
                }
                // take turns from each list, so the picks are a mix
                for (int round = 0; round < 25 && out.size() < 15; round++)
                    for (List<Converter.Hit> l : lists) {
                        if (round >= l.size() || out.size() >= 15) continue;
                        Converter.Hit h = l.get(round);
                        if (!seen.add(h.url) || h.seconds < 60 || h.seconds > 600) continue;
                        // not one you have, and not one it already showed you
                        if (!mine.has(h.title, h.uploader) && shown.add(Picks.key(h.title, h.uploader))) out.add(h);
                    }
                final String fe = err;
                handler.post(() -> {
                    recs = out;
                    saveRecShown(shown);
                    recsMsg = !out.isEmpty() ? "" : seeds.isEmpty() ? "Play some songs first, then picks will show up here."
                            : fe != null ? fe : "No new picks right now. Tap New picks to try again.";
                    if (convertUi != null) showRecs.run();
                });
            });
        };
        recMore.setOnClickListener(v -> loadRecs[0].run());
        if (recs == null) loadRecs[0].run(); else showRecs.run(); // kept while the app is open, so it doesn't reload every time

        // progress card
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        card.setBackground(round(withAlpha(t.ink, 14), 16));
        ImageView art = new ImageView(this);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setBackground(grad(t.acc2, t.acc, 10));
        roundClip(art, 10);
        card.addView(art, new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout ct = new LinearLayout(this);
        ct.setOrientation(LinearLayout.VERTICAL);
        ct.setPadding(dp(12), 0, 0, 0);
        TextView name = label("", t.ink, 15, true);
        name.setSingleLine(true); name.setEllipsize(TextUtils.TruncateAt.END);
        TextView status = label("", t.mute, 13, false);
        android.widget.ProgressBar bar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(t.acc));
        ct.addView(name); ct.addView(status); ct.addView(bar, new LinearLayout.LayoutParams(-1, dp(10)));
        card.addView(ct, new LinearLayout.LayoutParams(0, -2, 1f));
        Button stop = pill(ic(R.drawable.ic_close), false);
        stop.setContentDescription("Stop this one");
        stop.setOnClickListener(v -> { Converter cv = converter; if (cv != null) cv.cancelled = true; });
        card.addView(stop);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        cardLp.setMargins(0, dp(12), 0, 0);
        box.addView(card, cardLp);
        LinearLayout waitBox = new LinearLayout(this);
        waitBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(waitBox);

        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(14), 0, 0);
        Button close = pill("Close", false);
        Button go = pill("Convert", true);
        btns.addView(close, new LinearLayout.LayoutParams(0, dp(44), 1f));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(0, dp(44), 1f);
        gl.setMargins(dp(8), 0, 0, 0);
        btns.addView(go, gl);
        box.addView(btns);
        box.addView(label("Only for your own listening. Songs you convert stay on your phone.", t.mute, 11, false));

        final ScrollView sc = new ScrollView(this);
        final String[] lineSig = {null};
        convertUi = () -> {
            final int keepY = sc.getScrollY(); // updates never move you back to the top
            boolean busy = converter != null;
            Converter.Result r = convResult;
            card.setVisibility(busy || r != null ? View.VISIBLE : View.GONE);
            stop.setVisibility(busy ? View.VISIBLE : View.GONE);
            go.setText(busy ? "Add to line" : r != null && r.error == null ? "Convert another" : "Convert");
            final List<String[]> line;
            synchronized (convLine) { line = new ArrayList<>(convLine); } // a copy: the converter takes songs off the line at the same time
            StringBuilder sig = new StringBuilder();
            for (String[] it : line) sig.append(it[0]).append('|');
            boolean lineChanged = !sig.toString().equals(lineSig[0]);
            lineSig[0] = sig.toString();
            if (lineChanged) waitBox.removeAllViews();
            if (lineChanged && !line.isEmpty()) {
                TextView wh = label("Waiting in line (" + line.size() + ")", t.ink, 14, true);
                wh.setPadding(0, dp(10), 0, dp(2));
                waitBox.addView(wh);
                for (int i = 0; i < line.size(); i++) {
                    final String[] item = line.get(i);
                    LinearLayout wr = new LinearLayout(this);
                    wr.setGravity(Gravity.CENTER_VERTICAL);
                    TextView num = label((i + 1) + ".", t.mute, 13, false);
                    wr.addView(num, new LinearLayout.LayoutParams(dp(24), -2));
                    TextView wn = label(item[1], t.ink, 13, false);
                    wn.setSingleLine(true);
                    wn.setEllipsize(TextUtils.TruncateAt.END);
                    wr.addView(wn, new LinearLayout.LayoutParams(0, -2, 1f));
                    TextView x = label(ic(R.drawable.ic_close), t.mute, 16, false);
                    x.setGravity(Gravity.CENTER);
                    x.setContentDescription("Take out of the line");
                    x.setOnClickListener(v -> { synchronized (convLine) { convLine.remove(item); } ConvertService.saveLine(this); if (convertUi != null) convertUi.run(); });
                    wr.addView(x, new LinearLayout.LayoutParams(dp(40), dp(36)));
                    waitBox.addView(wr);
                }
            }
            bar.setProgress(convPercent);
            bar.setVisibility(busy ? View.VISIBLE : View.GONE);
            if (busy) { name.setText(convLink); status.setText(convStatus); }
            else if (r != null) {
                name.setText(r.error == null ? r.title : "Couldn't convert");
                status.setText(r.error == null ? "✓ Saved  ·  " + r.artist + (r.style == null ? "" : "  ·  " + r.style) : r.error);
                status.setTextColor(r.error == null ? t.acc : Color.parseColor("#FF6B6B"));
            }
            if (r != null && r.cover != null) art.setImageBitmap(r.cover); else if (!busy) art.setImageDrawable(null);
            sc.post(() -> { if (Math.abs(sc.getScrollY() - keepY) > 2) sc.scrollTo(0, keepY); });
        };
        convertUi.run();

        close.setOnClickListener(v -> setMode(beforeConvert));
        go.setOnClickListener(v -> {
            if (converter != null) {
                if (Converter.findUrl(in.getText().toString()) == null) { toast("Paste a link or tap the download button on a search result"); return; }
                startConvert(in.getText().toString(), null, kb[0], look.isChecked());
                return;
            }
            if (convResult != null && convResult.error == null && Converter.findUrl(in.getText().toString()) != null
                    && in.getText().toString().equals(convLink)) { in.setText(""); convResult = null; convertUi.run(); return; }
            prefs.edit().putInt("conv_kbps", kb[0]).putBoolean("conv_lookup", look.isChecked()).apply();
            startConvert(in.getText().toString(), null, kb[0], look.isChecked());
        });

        Runnable doSearch = () -> {
            String text = q.getText().toString().trim();
            if (text.isEmpty()) { toast("Type a song to search"); return; }
            if (Converter.findUrl(text) != null) { in.setText(Converter.findUrl(text)); return; } // they pasted a link here
            convQuery = text;
            prefs.edit().putBoolean("conv_music", music[0]).apply();
            ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(q.getWindowToken(), 0);
            q.clearFocus(); // otherwise the window jumps back up to the search box
            sMsg.setVisibility(View.VISIBLE);
            sMsg.setText("Searching…");
            results.removeAllViews();
            final boolean m = music[0];
            pool.execute(() -> {
                List<Converter.Hit> hits = null;
                String err = null;
                try { hits = Converter.search(text, m); } catch (Throwable e) { err = Converter.friendly(e); }
                final List<Converter.Hit> fh = hits; final String fe = err;
                handler.post(() -> {
                    if (fe != null) { sMsg.setText(fe); return; }
                    if (fh == null || fh.isEmpty()) { sMsg.setText("Nothing found. Try other words."); return; }
                    sMsg.setVisibility(View.GONE);
                    for (Converter.Hit h : fh) results.addView(searchRow(h, () -> {
                        prefs.edit().putInt("conv_kbps", kb[0]).putBoolean("conv_lookup", look.isChecked()).apply();
                        startConvert(h.url, h.title, kb[0], look.isChecked());
                    }, () -> in.setText(h.url)));
                });
            });
        };
        sGo.setOnClickListener(v -> doSearch.run());
        q.setOnEditorActionListener((v, actionId, e) -> { doSearch.run(); return true; });

        box.setFocusableInTouchMode(true); // taps outside the boxes take the focus away from them
        sc.addView(box);
        if (autoStart && prefill != null) handler.post(() -> startConvert(prefill, null, kb[0], look.isChecked()));
        return sc;
    }

    String convQuery = "";
    /** Recommended songs (null = still looking). */
    List<Converter.Hit> recs = null;
    String recsMsg = "";

    Picks.Library myLibrary() {
        Picks.Library l = new Picks.Library();
        for (Song x : all) l.add(x.title, x.path != null ? new File(x.path).getName() : x.name, x.artist);
        return l;
    }

    /** The last few hundred picks it showed, so they don't come back. */
    Set<String> recShown() {
        Set<String> s = new java.util.LinkedHashSet<>();
        for (String k : prefs.getString("rec_shown", "").split("\n")) if (!k.isEmpty()) s.add(k);
        return s;
    }

    void saveRecShown(Set<String> s) {
        List<String> l = new ArrayList<>(s);
        prefs.edit().putString("rec_shown", TextUtils.join("\n", l.subList(Math.max(0, l.size() - 600), l.size()))).apply();
    }

    // ---------- hidden gems (unlocked with the secret code in Settings) ----------
    void askSecret(Runnable unlocked) {
        EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        in.setHint("Secret code");
        FrameLayout f = new FrameLayout(this);
        f.setPadding(dp(20), dp(8), dp(20), 0);
        f.addView(in);
        dialog().setTitle("Psst…").setView(f).setPositiveButton("OK", (d, w) -> {
            if (!Picks.isSecret(in.getText().toString())) { toast("Nope"); return; }
            prefs.edit().putBoolean("gems", true).apply();
            toast("💎 Hidden gems unlocked");
            unlocked.run();
            showGems();
        }).setNegativeButton("Cancel", null).show();
    }

    List<Picks.Gem> gems = null; // kept while the app is open
    List<Picks.Free> freeGems = null;
    MediaPlayer gemPlayer;
    Button gemButton; // the ▶ that is playing

    void stopGem() {
        if (gemPlayer != null) { try { gemPlayer.release(); } catch (Exception ignored) { } gemPlayer = null; }
        if (gemButton != null) gemButton.setText(ic(R.drawable.ic_play));
        gemButton = null;
    }

    void playGem(Button play, String url) {
        boolean same = gemButton == play;
        stopGem();
        if (same) return;
        pauseMainForPreview();
        stopPreview();
        try {
            MediaPlayer mp = new MediaPlayer();
            gemPlayer = mp;
            gemButton = play;
            play.setText(ic(R.drawable.ic_pause));
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setDataSource(url);
            mp.setOnPreparedListener(x -> { if (gemPlayer == x) x.start(); });
            mp.setOnCompletionListener(x -> { if (gemPlayer == x) stopGem(); });
            mp.setOnErrorListener((x, what, extra) -> { if (gemPlayer == x) { stopGem(); toast("Couldn't play this one"); } return true; });
            mp.prepareAsync();
        } catch (Exception e) { stopGem(); toast("Couldn't play this one"); }
    }

    void openWeb(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { toast("Couldn't open your browser"); }
    }

    /** ▶, the name and the creator, and one button at the end. */
    LinearLayout gemRow(String title, String under, String clip, Runnable tap, Button end) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        Button play = pill(ic(R.drawable.ic_play), false);
        play.setContentDescription("Listen to " + title);
        play.setOnClickListener(v -> playGem(play, clip));
        row.addView(play, new LinearLayout.LayoutParams(dp(48), dp(44)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(8), 0);
        TextView ti = label(title, t.ink, 15, true);
        ti.setMaxLines(2);
        ti.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(ti);
        texts.addView(label(under, t.mute, 12, false));
        texts.setOnClickListener(v -> tap.run());
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        end.setTextSize(13);
        end.setPadding(dp(12), 0, dp(12), 0);
        end.setMinWidth(0); end.setMinimumWidth(0);
        row.addView(end, new LinearLayout.LayoutParams(-2, dp(44)));
        return row;
    }

    /** Saves a free song from its creator's own page into its style folder. The file is already an MP3, so nothing is converted. */
    void downloadFree(Picks.Free g, Button b) {
        if (!g.state.isEmpty()) return;
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 3);
            toast("Allow it, then tap Get again");
            return;
        }
        g.state = "…";
        b.setText(g.state);
        final android.content.Context app = getApplicationContext();
        pool.execute(() -> {
            File tmp = null;
            Converter.Result r = new Converter.Result();
            Song s = null;
            Match m = null;
            Bitmap cover = null;
            String error = null;
            try {
                tmp = File.createTempFile("free", ".mp3", getCacheDir());
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(g.clip).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "MyMusic/2.10 (Android music player)");
                try (java.io.InputStream in = c.getInputStream(); java.io.OutputStream o = new java.io.FileOutputStream(tmp)) {
                    long all = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : g.size, n = 0;
                    byte[] buf = new byte[65536];
                    int last = -1;
                    for (int k; (k = in.read(buf)) > 0; ) {
                        o.write(buf, 0, k);
                        n += k;
                        int pct = all > 0 ? (int) Math.min(99, n * 100 / all) : 0;
                        if (pct != last) { last = pct; g.state = pct + "%"; handler.post(() -> { if (g.state.endsWith("%")) b.setText(g.state); }); }
                    }
                    if (n < 100000 || (all > 0 && n != all)) throw new java.io.IOException("cut off"); // only whole songs are kept
                } finally { c.disconnect(); }
                r.title = g.title;
                r.artist = g.artist;
                r.style = g.style;
                r.fileName = Converter.safeFileName(g.artist + " - " + g.title) + ".mp3";
                boolean hasCover = false;
                android.media.MediaMetadataRetriever mr = new android.media.MediaMetadataRetriever();
                try { mr.setDataSource(tmp.getPath()); hasCover = mr.getEmbeddedPicture() != null; } catch (Exception ignored) { }
                finally { try { mr.release(); } catch (Exception ignored) { } }
                if (!hasCover) cover = downloadBitmap(g.cover, 800);
                r.uri = Converter.save(app, tmp, r);
                s = new Song(); // its name, creator and cover are remembered by file name and size
                s.name = r.fileName;
                s.size = tmp.length();
                m = new Match();
                m.title = g.title;
                m.artist = g.artist;
            } catch (Exception e) { error = "Couldn't download this one. Try again."; }
            if (tmp != null) tmp.delete();
            final String err = error;
            final Song fs = s;
            final Match fm = m;
            final Bitmap fc = cover;
            handler.post(() -> {
                g.state = err == null ? "✓" : "";
                b.setText(err == null ? "✓" : "Get");
                if (err != null) { toast(err); return; }
                try { storeMatch(fs, fm, true, fc); } catch (Exception ignored) { }
                converted(r);
            });
        });
    }

    void showGems() {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(10));
        box.setBackground(round(t.card, 24));
        box.addView(label("💎 Hidden gems", t.ink, 20, true));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sc = new ScrollView(this);
        sc.addView(list);
        box.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));
        final Runnable[] load = new Runnable[1];
        final String[] msg = {""};
        final LinearLayout freeBox = new LinearLayout(this), gemBox = new LinearLayout(this); // each part shows as soon as it's found
        freeBox.setOrientation(LinearLayout.VERTICAL);
        gemBox.setOrientation(LinearLayout.VERTICAL);
        TextView h1 = label("Free to download", t.ink, 17, true);
        h1.setPadding(0, dp(10), 0, 0);
        list.addView(h1);
        list.addView(label("Given away by their creators. Most are rated 4–5 stars by listeners. ▶ plays the whole song, Get saves it in its style folder. Tap a name to see its page.", t.mute, 12, false));
        list.addView(freeBox);
        TextView h2 = label("Small creators", t.ink, 17, true);
        h2.setPadding(0, dp(18), 0, 0);
        list.addView(h2);
        list.addView(label("With 20,000 fans or fewer. ▶ plays a 30-second clip. Bandcamp is where many of them sell their music, or give it away. Tap a name to look it up on YouTube.", t.mute, 12, false));
        list.addView(gemBox);
        final java.util.function.BiConsumer<LinearLayout, String> note = (where, x) -> {
            TextView e = label(x, t.mute, 14, false);
            e.setPadding(0, dp(14), 0, dp(14));
            where.addView(e);
        };
        final Runnable showFree = () -> {
            freeBox.removeAllViews();
            if (freeGems == null) note.accept(freeBox, "Finding free songs…");
            else if (freeGems.isEmpty()) note.accept(freeBox, "No free songs this time. Tap New picks to look again.");
            else for (Picks.Free g : freeGems) {
                Button get = pill(g.state.isEmpty() ? "Get" : g.state, true);
                get.setContentDescription("Download " + g.title);
                get.setOnClickListener(v -> downloadFree(g, get));
                freeBox.addView(gemRow(g.title, g.artist + "  ·  " + g.licence, g.clip, () -> openWeb(g.page), get));
            }
        };
        final Runnable showSmall = () -> {
            gemBox.removeAllViews();
            if (gems == null) note.accept(gemBox, "Digging for hidden gems…");
            else if (gems.isEmpty()) note.accept(gemBox, msg[0].isEmpty() ? "Nothing new this time. Tap New picks to look again." : msg[0]);
            else for (Picks.Gem g : gems) {
                Button get = pill("Bandcamp", false);
                get.setOnClickListener(v -> openWeb("https://bandcamp.com/search?q=" + Uri.encode(g.artist + " " + g.title)));
                gemBox.addView(gemRow(g.title, g.artist + "  ·  " + String.format(Locale.US, "%,d", g.fans) + " fans", g.clip,
                        () -> openWeb("https://www.youtube.com/results?search_query=" + Uri.encode(g.artist + " " + g.title)), get));
            }
        };
        load[0] = () -> {
            stopGem();
            gems = null;
            freeGems = null;
            showFree.run();
            showSmall.run();
            final Picks.Library lib = myLibrary();
            final Set<String> shown = Collections.synchronizedSet(recShown()), names = new java.util.LinkedHashSet<>();
            for (int i = 0; i < 6; i++) for (Song x : recSeeds()) if (x.artist != null && !x.artist.equals("Unknown artist") && names.size() < 6) names.add(x.artist);
            List<Song> any = new ArrayList<>(all);
            Collections.shuffle(any, random);
            for (Song x : any) if (names.size() < 6 && x.artist != null && !x.artist.equals("Unknown artist")) names.add(x.artist);
            final Map<String, Integer> likes = new HashMap<>(); // the styles you have and play most come up most
            for (Song x : all) {
                String f = styleFolderOf(x);
                if (f == null || f.isEmpty() || f.equals(Styles.NOT_SURE)) continue;
                likes.merge(f, 1 + stats.plays(editKey(x)) * 3 + (favs.contains(x.id) ? 2 : 0), Integer::sum);
            }
            for (String k : new ArrayList<>(likes.keySet())) if (!java.util.Arrays.asList(STYLES).contains(k)) likes.remove(k);
            new Thread(() -> {
                List<Picks.Free> free = new ArrayList<>();
                try { free = Picks.free(u -> httpGet(u), likes, lib, shown, new java.util.Random()); } catch (Exception ignored) { }
                final List<Picks.Free> ff = free;
                handler.post(() -> { freeGems = ff; saveRecShown(shown); if (dlg[0] != null && dlg[0].isShowing()) showFree.run(); });
            }, "free-songs").start();
            new Thread(() -> {
                List<Picks.Gem> out = new ArrayList<>();
                String m = "";
                try { out = Picks.gems(u -> httpGet(u), names, lib, shown, new java.util.Random()); }
                catch (Exception e) { m = "Couldn't reach the music site. Check your internet and try again."; }
                final List<Picks.Gem> fo = out;
                final String fm = m;
                handler.post(() -> { gems = fo; msg[0] = fm; saveRecShown(shown); if (dlg[0] != null && dlg[0].isShowing()) showSmall.run(); });
            }, "hidden-gems").start();
        };
        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(10), 0, 0);
        Button more = pill("New picks", false);
        more.setOnClickListener(v -> { if (gems != null && freeGems != null) load[0].run(); });
        btns.addView(more, new LinearLayout.LayoutParams(0, dp(44), 1f));
        Button close = pill("Done", true);
        close.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(44), 1f);
        cl.setMargins(dp(8), 0, 0, 0);
        btns.addView(close, cl);
        box.addView(btns);
        FrameLayout frame = new FrameLayout(this);
        frame.addView(box, new FrameLayout.LayoutParams(-1, (int) (getResources().getDisplayMetrics().heightPixels * 0.78f)));
        dlg[0] = new AlertDialog.Builder(this).setView(frame).create();
        dlg[0].setOnDismissListener(d -> stopGem());
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        if (gems == null || freeGems == null || (gems.isEmpty() && freeGems.isEmpty())) load[0].run(); else { showFree.run(); showSmall.run(); }
    }

    /** Up to 3 of your songs to base picks on: most played, favorites and recently played, mixed. */
    List<Song> recSeeds() {
        List<Song> pool2 = new ArrayList<>();
        if (stats != null) {
            List<Song> played = new ArrayList<>();
            for (Song x : all) if (stats.plays(editKey(x)) > 0) played.add(x);
            Collections.sort(played, (a, b) -> stats.plays(editKey(b)) - stats.plays(editKey(a)));
            pool2.addAll(played.subList(0, Math.min(10, played.size())));
        }
        for (Song x : favSongs()) if (!pool2.contains(x)) pool2.add(x);
        for (Song x : recentSongs()) if (!pool2.contains(x)) pool2.add(x);
        Collections.shuffle(pool2, random);
        return new ArrayList<>(pool2.subList(0, Math.min(3, pool2.size())));
    }

    /** Lower-case letters and digits only, to compare song names. */
    static String norm(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""); }

    /** Grey = the picture hasn't loaded yet. */
    int loadingGrey() { return t.light ? 0xFFD6D6D6 : 0xFF3A3A3A; }

    final android.util.LruCache<String, Bitmap> thumbCache = new android.util.LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    /** Loads a video picture into iv; the grey placeholder stays until it arrives, or becomes the coloured letter if it can't. */
    void loadThumb(String url, int max, ImageView iv, TextView ph, long seed, String title) {
        Runnable failed = () -> {
            ph.setBackground(grad(tileTop(seed), tileBottom(seed), 0));
            ph.setText(initial(title));
            ph.setTextColor(Color.WHITE);
        };
        if (url == null) { failed.run(); return; }
        Bitmap hit = thumbCache.get(url + max);
        if (hit != null) { iv.setImageBitmap(hit); iv.setVisibility(View.VISIBLE); return; }
        iv.setTag(url);
        iv.setVisibility(View.INVISIBLE);
        pool.execute(() -> {
            Bitmap b = downloadBitmap(url, max);
            if (b != null) { b = trimBars(b); thumbCache.put(url + max, b); }
            final Bitmap fb = b;
            handler.post(() -> {
                if (!url.equals(iv.getTag())) return;
                if (fb == null) { failed.run(); return; }
                iv.setImageBitmap(fb);
                iv.setVisibility(View.VISIBLE);
                iv.setAlpha(0f);
                iv.animate().alpha(1f).setDuration(180).start();
            });
        });
    }

    /** YouTube pictures often have black bars on top and bottom: cut them off so the square shows the picture. */
    static Bitmap trimBars(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight(), top = 0, bot = 0;
        while (top < h / 4 && darkRow(b, top, w)) top++;
        while (bot < h / 4 && darkRow(b, h - 1 - bot, w)) bot++;
        if (top < h / 20 || bot < h / 20) return b; // no real bars (or a dark cover): leave it
        return Bitmap.createBitmap(b, 0, top, w, h - top - bot);
    }

    static boolean darkRow(Bitmap b, int y, int w) {
        for (int k = 0; k < 16; k++) {
            int c = b.getPixel(w * (2 * k + 1) / 32, y);
            if (Math.max(Color.red(c), Math.max(Color.green(c), Color.blue(c))) > 24) return false;
        }
        return true;
    }

    /** A recommendation as a card, like the songs in the grid: square picture, name, channel, listen and download. */
    View recCard(Converter.Hit h, int i, Runnable convert, Runnable pick) {
        Song fake = new Song(); // only for the theme's card look
        fake.id = h.url.hashCode();
        fake.title = h.title;
        fake.artist = h.uploader;
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        FrameLayout pic = new FrameLayout(this) {
            @Override protected void onMeasure(int w, int hh) { super.onMeasure(w, w); } // square
        };
        TextView ph = label(ic(R.drawable.ic_music), t.light ? 0x40000000 : 0x40FFFFFF, 34, true);
        ph.setGravity(Gravity.CENTER);
        ph.setBackground(new ColorDrawable(loadingGrey()));
        pic.addView(ph, new FrameLayout.LayoutParams(-1, -1));
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        if (h.seconds > 0) {
            TextView len = label(fmt((int) (h.seconds * 1000)), Color.WHITE, 10, true);
            len.setPadding(dp(5), dp(1), dp(5), dp(1));
            len.setBackground(round(withAlpha(Color.BLACK, 170), 5));
            FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            ll.setMargins(0, 0, dp(5), dp(5));
            pic.addView(len, ll);
        }
        roundClip(pic, 14);
        card.addView(pic, new LinearLayout.LayoutParams(-1, -2));
        loadThumb(h.big != null ? h.big : h.thumb, 480, iv, ph, fake.id, h.title);
        TextView ti = label(h.title, t.ink, 15, true);
        ti.setSingleLine(true);
        ti.setEllipsize(TextUtils.TruncateAt.END);
        TextView up = label(h.uploader, t.mute, 13, false);
        up.setSingleLine(true);
        up.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.setMargins(0, dp(6), 0, 0);
        card.addView(ti, tp);
        card.addView(up);
        LinearLayout btns = new LinearLayout(this);
        btns.setGravity(Gravity.CENTER_VERTICAL);
        Button play = pill(ic(h.url.equals(previewUrl) ? R.drawable.ic_pause : R.drawable.ic_play), false);
        play.setContentDescription("Listen first");
        play.setOnClickListener(v -> { pick.run(); togglePreview(h, play); });
        Button dl = pill(ic(R.drawable.ic_download), true);
        dl.setContentDescription("Convert to MP3");
        dl.setOnClickListener(v -> { stopPreview(); convert.run(); });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        bp.setMargins(0, 0, dp(4), 0);
        btns.addView(play, bp);
        LinearLayout.LayoutParams bp2 = new LinearLayout.LayoutParams(0, dp(38), 1f);
        bp2.setMargins(dp(4), 0, 0, 0);
        btns.addView(dl, bp2);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.setMargins(0, dp(8), 0, 0);
        card.addView(btns, bl);
        card.setOnClickListener(v -> { pick.run(); togglePreview(h, play); });
        android.graphics.drawable.Drawable sk = songSkin(fake, i, false, false);
        if (sk != null) { // same look as the songs in this theme
            if (cardLook()) card.setPadding(dp(12), dp(30), dp(12), dp(30));
            else card.setPadding(dp(14), dp(14), dp(14), dp(12));
            card.setBackground(sk);
            skinText(fake, i, false, ti, up, new TextView(this));
        } else {
            card.setPadding(dp(10), dp(10), dp(10), dp(10));
            card.setBackground(round(t.card, 18));
        }
        return card;
    }

    /** One search result: picture, name, channel · length, and a download button. */
    View searchRow(Converter.Hit h, Runnable convert, Runnable pick) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        FrameLayout pic = new FrameLayout(this);
        TextView ph = label(ic(R.drawable.ic_music), t.light ? 0x40000000 : 0x40FFFFFF, 20, true);
        ph.setGravity(Gravity.CENTER);
        ph.setBackground(new ColorDrawable(loadingGrey()));
        pic.addView(ph, new FrameLayout.LayoutParams(-1, -1));
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        if (h.seconds > 0) {
            TextView len = label(fmt((int) (h.seconds * 1000)), Color.WHITE, 10, true);
            len.setPadding(dp(4), dp(1), dp(4), dp(1));
            len.setBackground(round(withAlpha(Color.BLACK, 170), 4));
            FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            ll.setMargins(0, 0, dp(3), dp(3));
            pic.addView(len, ll);
        }
        roundClip(pic, 10);
        row.addView(pic, new LinearLayout.LayoutParams(dp(104), dp(58)));
        loadThumb(h.thumb, 320, iv, ph, h.url.hashCode(), h.title);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(10), 0, dp(6), 0);
        TextView ti = label(h.title, t.ink, 14, true);
        ti.setMaxLines(2);
        ti.setEllipsize(TextUtils.TruncateAt.END);
        TextView up = label(h.uploader, t.mute, 12, false);
        up.setSingleLine(true);
        up.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(ti);
        texts.addView(up);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        Button play = pill(ic(h.url.equals(previewUrl) ? R.drawable.ic_pause : R.drawable.ic_play), false);
        play.setContentDescription("Listen first");
        play.setOnClickListener(v -> { pick.run(); togglePreview(h, play); });
        row.addView(play);
        Button dl = pill(ic(R.drawable.ic_download), true);
        dl.setContentDescription("Convert to MP3");
        dl.setOnClickListener(v -> { stopPreview(); convert.run(); });
        row.addView(dl);
        row.setOnClickListener(v -> { pick.run(); togglePreview(h, play); });
        return row;
    }

    // ---------- listen to a search result before converting ----------
    MediaPlayer previewPlayer;
    String previewUrl;      // video being previewed
    Button previewBtn;      // its play button
    boolean previewLoading = false;

    void togglePreview(Converter.Hit h, Button btn) {
        if (h.url.equals(previewUrl)) {
            if (previewLoading) return;
            if (previewPlayer != null && previewPlayer.isPlaying()) { previewPlayer.pause(); btn.setText(ic(R.drawable.ic_play)); }
            else if (previewPlayer != null) { pauseMainForPreview(); previewPlayer.start(); btn.setText(ic(R.drawable.ic_pause)); }
            return;
        }
        stopPreview();
        previewUrl = h.url;
        previewBtn = btn;
        previewLoading = true;
        btn.setText(ic(R.drawable.ic_more_horiz)); // loading
        pauseMainForPreview();
        final String vurl = h.url;
        pool.execute(() -> {
            String audio = null, err = null;
            try { audio = Converter.audioUrl(vurl); } catch (Throwable e) { err = Converter.friendly(e); }
            final String fa = audio, fe = err;
            handler.post(() -> {
                if (!vurl.equals(previewUrl)) return; // another one was picked meanwhile
                if (fe != null) { toast(fe); stopPreview(); return; }
                try {
                    MediaPlayer mp = new MediaPlayer();
                    previewPlayer = mp;
                    mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                    Map<String, String> headers = new HashMap<>();
                    headers.put("User-Agent", NpDownloader.USER_AGENT);
                    mp.setDataSource(this, Uri.parse(fa), headers);
                    mp.setOnPreparedListener(x -> {
                        if (previewPlayer != x) return;
                        previewLoading = false;
                        x.start();
                        if (previewBtn != null) previewBtn.setText(ic(R.drawable.ic_pause));
                    });
                    mp.setOnCompletionListener(x -> { if (previewBtn != null) previewBtn.setText(ic(R.drawable.ic_play)); });
                    mp.setOnErrorListener((x, what, extra) -> { toast("Couldn't play this one"); stopPreview(); return true; });
                    mp.prepareAsync();
                } catch (Exception e) { toast("Couldn't play this one"); stopPreview(); }
            });
        });
    }

    void pauseMainForPreview() {
        if (player != null && player.isPlaying()) { player.pause(); refresh(); }
    }

    void stopPreview() {
        if (previewPlayer != null) { try { previewPlayer.release(); } catch (Exception ignored) { } previewPlayer = null; }
        if (previewBtn != null) previewBtn.setText(ic(R.drawable.ic_play));
        previewBtn = null;
        previewUrl = null;
        previewLoading = false;
    }

    String clipboardLink() {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip().getItemCount() == 0) return null;
            CharSequence c = cm.getPrimaryClip().getItemAt(0).getText();
            return c == null ? null : Converter.findUrl(c.toString());
        } catch (Exception e) { return null; }
    }

    void startConvert(String text, String name, int kbps, boolean lookup) {
        stopPreview();
        String url = Converter.findUrl(text);
        if (url == null) { toast("Paste a link first"); return; }
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 3);
            toast("Allow it, then tap Convert again");
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 5); // so you can see the progress when the app is closed
        boolean busy;
        synchronized (convLine) {
            String[] now = convItem;
            if (now != null && now[0].equals(url)) { toast("That one is converting now"); return; }
            for (String[] w : convLine) if (w[0].equals(url)) { toast("Already in line"); return; }
            busy = converter != null || ConvertService.running;
            convLine.add(new String[]{url, name == null ? url : name, String.valueOf(kbps), lookup ? "1" : "0"});
        }
        int waitingNow;
        synchronized (convLine) { waitingNow = convLine.size(); }
        if (busy) toast("Added to the line (" + waitingNow + " waiting)");
        else { convLink = name == null ? url : name; convResult = null; convStatus = "Starting…"; convPercent = 0; }
        ConvertService.known = new HashMap<>(knownStyles());
        ConvertService.start(this);
        if (convertUi != null) convertUi.run();
    }

    /** Called by ConvertService each time a song is finished. */
    void converted(Converter.Result r) {
        try { convertedNow(r); } catch (Exception e) { toast("Saved, but couldn't refresh the list"); }
    }

    void convertedNow(Converter.Result r) {
        if (convertUi != null) convertUi.run();
        if (r.error == null) {
            boolean sorted = r.style != null && !r.style.equals(Styles.NOT_SURE);
            if (sorted && prefs.getBoolean("sort_converted", true) && r.uri != null && "content".equals(r.uri.getScheme())) {
                try { if (addToStyleAlbum(android.content.ContentUris.parseId(r.uri), r.style)) saveAlbums(); } catch (Exception ignored) { }
            }
            if (convLine.isEmpty() && converter == null) {
                toast(convDone > 1 ? "All done: " + convDone + " songs saved ✓"
                        : "Saved \"" + r.title + "\" ✓" + (sorted ? "  →  " + r.style : ""));
                confetti();
                convDone = 0;
            }
            loadSongs();
        } else {
            if (convertUi == null) toast(r.error);
            if (convLine.isEmpty()) convDone = 0;
        }
    }

    // ---------- updates: download the newest version and install it over this one ----------
    static final String RELEASE_API = "https://api.github.com/repos/mmooert/my-music/releases/tags/latest";
    long updateDownload = -1;
    android.content.BroadcastReceiver updateReceiver;

    long versionCode() {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) { return 0; }
    }

    /** After the app closed unexpectedly: say so, and let you copy the details to send. */
    void showLastCrash() {
        final String crash = CrashLog.take(this);
        if (crash == null) return;
        handler.postDelayed(() -> {
            try {
                dialog().setTitle("Sorry, My Music closed unexpectedly")
                        .setMessage("Something went wrong last time. Your songs and settings are safe.\n\nTap Copy details and paste it in the chat, so it can be fixed.")
                        .setPositiveButton("Copy details", (d, w) -> {
                            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("My Music crash", crash));
                            toast("Copied. Paste it in the chat");
                        })
                        .setNegativeButton("Close", null).show();
            } catch (Exception ignored) { }
        }, 1400);
    }

    /** "- thing" lines → "• thing" lines. */
    static String bullets(String text) {
        StringBuilder b = new StringBuilder();
        for (String line : text.split("\n")) {
            String l = line.trim();
            if (l.startsWith("- ")) b.append(b.length() > 0 ? "\n" : "").append("•  ").append(l.substring(2).trim());
            else if (!l.isEmpty() && b.length() > 0) b.append(" ").append(l); // a wrapped line
        }
        return b.toString();
    }

    /** After an update: show once what it added. */
    void showWhatsNew() {
        int seen = prefs.getInt("seen_vc", 0);
        int now = (int) versionCode();
        if (seen >= now) return;
        prefs.edit().putInt("seen_vc", now).apply();
        if (seen == 0 && !prefs.contains("last")) return; // brand-new install: nothing to compare with
        String news = "";
        // every version since the one you had, so skipped updates aren't missed
        try (java.io.InputStream in = getAssets().open("changelog.txt")) {
            news = changesBetween(new String(readAll(in), "UTF-8"), seen, now);
        } catch (Exception ignored) { }
        if (news.isEmpty()) {
            try (java.io.InputStream in = getAssets().open("whats_new.txt")) { news = bullets(new String(readAll(in), "UTF-8")); } catch (Exception ignored) { }
        }
        if (news.isEmpty()) return;
        final String nw = news;
        final int missed = countVersions(nw);
        handler.postDelayed(() -> {
            try {
                dialog().setTitle(missed > 1 ? "What's new (you skipped " + (missed - 1) + (missed == 2 ? " update)" : " updates)") : "What's new in " + versionName())
                        .setMessage(nw).setPositiveButton("Nice!", null).show();
            } catch (Exception ignored) { }
        }, 900);
    }

    /** Lines from the changelog for versions after `from`, up to `to`. One version: just its list; several: each under its name. */
    static String changesBetween(String changelog, long from, long to) {
        List<String[]> parts = new ArrayList<>(); // {name, bullets}
        String name = null;
        StringBuilder cur = null;
        boolean take = false;
        for (String line : (changelog + "\n@0 end").split("\n")) {
            line = line.trim();
            if (line.startsWith("@")) {
                if (take && cur != null && cur.length() > 0) parts.add(new String[]{name, cur.toString()});
                String[] h = line.substring(1).split(" ", 2);
                long code;
                try { code = Long.parseLong(h[0]); } catch (Exception e) { code = 0; }
                take = code > from && code <= to;
                name = h.length > 1 ? h[1] : "";
                cur = new StringBuilder();
            } else if (take && cur != null && line.startsWith("- ")) {
                cur.append(cur.length() > 0 ? "\n" : "").append("•  ").append(line.substring(2));
            }
        }
        if (parts.isEmpty()) return "";
        if (parts.size() == 1) return parts.get(0)[1];
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(12, parts.size()); i++) {
            if (b.length() > 0) b.append("\n\n");
            b.append("Version ").append(parts.get(i)[0]).append("\n").append(parts.get(i)[1]);
        }
        if (parts.size() > 12) b.append("\n\n…and ").append(parts.size() - 12).append(" older updates");
        return b.toString();
    }

    static int countVersions(String text) {
        int n = 0;
        for (String l : text.split("\n")) if (l.startsWith("Version ")) n++;
        return Math.max(1, n);
    }

    static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        return o.toByteArray();
    }

    String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }

    void checkForUpdate(boolean manual) {
        prefs.edit().putLong("upd_checked", System.currentTimeMillis()).apply();
        AlertDialog wait = manual ? dialog().setMessage("Checking for a new version…").show() : null;
        pool.execute(() -> {
            long newest = -1;
            String name = null, apk = null, news = null;
            try {
                JSONObject r = new JSONObject(httpGet(RELEASE_API));
                String body = r.optString("body", "");
                int a0 = body.indexOf("What's new:"), a1 = body.indexOf("Version:");
                if (a0 >= 0 && a1 > a0) news = bullets(body.substring(a0 + 11, a1));
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("Version code:\\s*(\\d+)").matcher(body);
                if (m.find()) newest = Long.parseLong(m.group(1));
                java.util.regex.Matcher n = java.util.regex.Pattern.compile("Version:\\s*([0-9.]+)").matcher(body);
                if (n.find()) name = n.group(1);
                JSONArray as = r.optJSONArray("assets");
                for (int i = 0; as != null && i < as.length(); i++) {
                    JSONObject a = as.getJSONObject(i);
                    if (a.optString("name").equals("changelog.txt") && newest > versionCode()) { // everything since your version
                        try {
                            String all = changesBetween(httpGet(a.optString("browser_download_url")), versionCode(), newest);
                            if (!all.isEmpty()) news = all;
                        } catch (Exception ignored) { }
                    }
                    // each phone downloads the file signed with its own key (MyMusic.apk / MyMusic-Motorola.apk)
                    if (a.optString("name").equals(getString(R.string.update_asset))) apk = a.optString("browser_download_url");
                }
            } catch (Exception ignored) { }
            final long nv = newest; final String nn = name, url = apk, nw = news;
            handler.post(() -> {
                if (wait != null) try { wait.dismiss(); } catch (Exception ignored) { }
                if (url == null || nv < 0) { if (manual) toast("Couldn't check right now. Is the internet on?"); return; }
                if (nv <= versionCode()) { if (manual) toast("You have the newest version (" + versionName() + ") ✓"); return; }
                updateUrl = url;
                updateName = nn;
                if (!manual && laterFor == nv) { showUpdateChip(); return; } // already said "Not now": just the corner button
                if (updateAsked == nv && !manual) return;
                updateAsked = nv;
                dialog().setTitle("New version" + (nn == null ? "" : " " + nn))
                        .setMessage((nw == null || nw.isEmpty() ? "A newer My Music is ready." : "What's new:\n\n" + nw)
                                + "\n\nYour songs, favorites and albums are saved first, then it installs over this one.")
                        .setPositiveButton("Save & update", (d, w) -> { hideUpdateChip(); downloadUpdate(url); })
                        .setNegativeButton("Not now", (d, w) -> { laterFor = nv; showUpdateChip(); })
                        .setCancelable(false)
                        .show();
            });
        });
    }

    // ---------- updates while you use the app ----------
    String updateUrl, updateName;
    long laterFor = -1, updateAsked = -1;
    Button updateChip;

    /** Checks for a new version every 10 minutes while the app is open, so it pops up right away. */
    final Runnable updateTicker = new Runnable() {
        @Override public void run() {
            if (appVisible) checkForUpdate(false);
            handler.postDelayed(this, 10 * 60 * 1000L);
        }
    };

    /** "Save & update" in the bottom corner, after you said Not now. */
    void showUpdateChip() {
        if (screen == null || updateUrl == null) return;
        if (updateChip != null && updateChip.getParent() == screen) return;
        updateChip = pill(icText(R.drawable.ic_update, "Save & update"), true);
        updateChip.setElevation(dp(10));
        updateChip.setOnClickListener(v -> { String u = updateUrl; hideUpdateChip(); if (u != null) downloadUpdate(u); });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, dp(44), Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, dp(14), dp(178)); // above the player and the tabs
        screen.addView(updateChip, lp);
        pop(updateChip);
    }

    void hideUpdateChip() {
        if (updateChip != null && updateChip.getParent() instanceof ViewGroup) ((ViewGroup) updateChip.getParent()).removeView(updateChip);
        updateChip = null;
    }

    void downloadUpdate(String url) {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            dialog().setTitle("One-time permission")
                    .setMessage("Android needs you to allow My Music to install its own updates. Turn on \"Allow from this source\", come back, and tap Update again.")
                    .setPositiveButton("Open settings", (d, w) -> {
                        try {
                            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                        } catch (Exception e) { openInBrowser(url); }
                    })
                    .setNegativeButton("Cancel", null).show();
            return;
        }
        // save everything first (albums, favorites, names, covers…), just in case
        if (backupTree() != null) { backupNow(true); toast("Backed up first ✓"); }
        else writeLocalBackup();
        try {
            File old = new File(getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), "MyMusic-update.apk");
            if (old.exists()) old.delete();
            android.app.DownloadManager dm = (android.app.DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            android.app.DownloadManager.Request r = new android.app.DownloadManager.Request(Uri.parse(url))
                    .setTitle("My Music update")
                    .setMimeType("application/vnd.android.package-archive")
                    .setDestinationInExternalFilesDir(this, android.os.Environment.DIRECTORY_DOWNLOADS, "MyMusic-update.apk")
                    .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE);
            if (updateReceiver == null) {
                updateReceiver = new android.content.BroadcastReceiver() {
                    @Override public void onReceive(Context c, Intent i) {
                        long id = i.getLongExtra(android.app.DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                        if (id == updateDownload) installUpdate(id);
                    }
                };
                android.content.IntentFilter f = new android.content.IntentFilter(android.app.DownloadManager.ACTION_DOWNLOAD_COMPLETE);
                if (Build.VERSION.SDK_INT >= 33) registerReceiver(updateReceiver, f, Context.RECEIVER_EXPORTED);
                else registerReceiver(updateReceiver, f);
            }
            updateDownload = dm.enqueue(r);
            toast("Downloading the update…");
        } catch (Exception e) { openInBrowser(url); }
    }

    void installUpdate(long id) {
        // did the download work?
        try {
            android.app.DownloadManager dm = (android.app.DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            try (Cursor q = dm.query(new android.app.DownloadManager.Query().setFilterById(id))) {
                if (q != null && q.moveToFirst()) {
                    int st = q.getInt(q.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS));
                    if (st != android.app.DownloadManager.STATUS_SUCCESSFUL) {
                        int reason = q.getInt(q.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_REASON));
                        showUpdateProblem("The download didn't finish (code " + reason + "). Check the internet and try again.");
                        return;
                    }
                }
            }
        } catch (Exception ignored) { }
        File apk = new File(getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), "MyMusic-update.apk");
        if (apk.exists() && apk.length() > 0) { installWithSession(apk); return; }
        try {
            android.app.DownloadManager dm = (android.app.DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            Uri u = dm.getUriForDownloadedFile(id);
            if (u == null) { showUpdateProblem("The download didn't finish. Try again."); return; }
            Intent i = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(u, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) { toast("Couldn't open the update. Find MyMusic-update.apk in your downloads."); }
    }

    /** Hands the update to Android's own installer (works on new phones too); it asks you to confirm. */
    void installWithSession(File apk) {
        pool.execute(() -> {
            try {
                android.content.pm.PackageInstaller pi = getPackageManager().getPackageInstaller();
                android.content.pm.PackageInstaller.SessionParams params =
                        new android.content.pm.PackageInstaller.SessionParams(android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(getPackageName());
                int sid = pi.createSession(params);
                try (android.content.pm.PackageInstaller.Session session = pi.openSession(sid)) {
                    try (java.io.OutputStream out = session.openWrite("update.apk", 0, apk.length());
                         java.io.InputStream in = new java.io.FileInputStream(apk)) {
                        byte[] buf = new byte[65536];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        session.fsync(out);
                    }
                    Intent cb = new Intent(this, UpdateReceiver.class);
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    PendingIntent p = PendingIntent.getBroadcast(this, 4260, cb, flags);
                    session.commit(p.getIntentSender());
                }
                handler.post(() -> toast("Installing the update…"));
            } catch (Exception e) {
                handler.post(() -> showUpdateProblem("Couldn't start the update (" + e.getClass().getSimpleName()
                        + "). You can also install it from the download link."));
            }
        });
    }

    void showUpdateProblem(String why) {
        dialog().setTitle("The update didn't work").setMessage(why + "\n\nYou can always download the newest version yourself.")
                .setPositiveButton("Open download", (d, w) -> openInBrowser("https://github.com/mmooert/my-music/releases/download/latest/"
                        + getString(R.string.update_asset)))
                .setNegativeButton("OK", null).show();
    }

    void openInBrowser(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) { }
    }

    // ---------- transfer: your laptop fetches new songs over Wi-Fi with your key ----------
    TransferServer transfer;

    /** Kept apart from the other settings, so the key never ends up in a backup file. */
    SharedPreferences transferPrefs() { return getSharedPreferences("transfer_key", MODE_PRIVATE); }

    int transferSecret() {
        int s = transferPrefs().getInt("secret", 0);
        if (s == 0) { s = 1 + new java.security.SecureRandom().nextInt(0xFFFFFFF - 1); transferPrefs().edit().putInt("secret", s).apply(); }
        return s;
    }

    /** Turns itself off after 10 minutes, but never in the middle of sending songs. */
    final Runnable transferOff = new Runnable() {
        @Override public void run() {
            if (transfer == null) return;
            if (System.currentTimeMillis() - transfer.lastUsed < 60000) { handler.postDelayed(this, 60000); return; }
            stopTransfer();
        }
    };

    void stopTransfer() {
        handler.removeCallbacks(transferOff);
        if (transfer != null) { transfer.stop(); transfer = null; }
    }

    void startTransfer() {
        if (transfer != null) return;
        String id = transferPrefs().getString("id", null);
        if (id == null) { id = java.util.UUID.randomUUID().toString(); transferPrefs().edit().putString("id", id).apply(); }
        TransferServer s = new TransferServer(phoneName(), id, transferSecret(), new TransferServer.Source() {
            /** The song list belongs to the screen's thread, so it's read there. */
            <T> T onScreen(java.util.concurrent.Callable<T> c) throws Exception {
                java.util.concurrent.FutureTask<T> f = new java.util.concurrent.FutureTask<>(c);
                handler.post(f);
                return f.get(20, java.util.concurrent.TimeUnit.SECONDS);
            }

            @Override public List<TransferServer.Item> items() throws Exception {
                return onScreen(() -> {
                    List<TransferServer.Item> out = new ArrayList<>();
                    List<Long> hearts = new ArrayList<>(favs); // oldest first
                    for (Song x : all) {
                        TransferServer.Item i = new TransferServer.Item();
                        i.id = x.id; i.size = x.size; i.added = x.added; i.fav = hearts.indexOf(x.id) + 1;
                        i.name = x.path != null ? new File(x.path).getName() : x.name;
                        if (i.name == null || i.name.isEmpty()) continue;
                        String f = styleFolderOf(x);
                        i.style = f != null && !f.isEmpty() && !f.equals("Not sure") ? f : styleOf(x);
                        if (i.style == null || i.style.isEmpty()) i.style = "Not sure";
                        out.add(i);
                    }
                    return out;
                });
            }

            @Override public java.io.InputStream open(long id) throws Exception {
                Uri u = onScreen(() -> { Song x = byId.get(id); return x == null ? null : x.uri; });
                return u == null ? null : getContentResolver().openInputStream(u);
            }
        });
        try { s.start(); transfer = s; handler.postDelayed(transferOff, 10 * 60000L); }
        catch (Exception e) { toast("Couldn't start. Close My Music completely and open it again."); }
    }

    // ---------- backup & restore ----------
    void writeBackup(Uri dest) { writeBackup(dest, false); }

    /** No backup folder set up: keep a copy inside the app (updates keep it). */
    void writeLocalBackup() {
        try {
            File f = new File(getFilesDir(), "backup-before-update.json");
            if (!f.exists()) f.createNewFile();
            writeBackup(Uri.fromFile(f), true);
        } catch (Exception ignored) { }
    }

    void writeBackup(Uri dest, boolean quiet) {
        pool.execute(() -> {
            boolean ok = false;
            try {
                JSONObject root = new JSONObject();
                root.put("app", "MyMusic");
                root.put("version", versionCode());
                JSONObject p = new JSONObject();
                for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
                    Object v = e.getValue();
                    JSONObject o = new JSONObject();
                    if (v instanceof String) { o.put("s", v); }
                    else if (v instanceof Boolean) { o.put("b", v); }
                    else if (v instanceof Integer) { o.put("i", v); }
                    else if (v instanceof Long) { o.put("l", v); }
                    else if (v instanceof Float) { o.put("f", (double) (Float) v); }
                    else if (v instanceof Set) { JSONArray a = new JSONArray(); for (Object x : (Set<?>) v) a.put(String.valueOf(x)); o.put("set", a); }
                    else continue;
                    p.put(e.getKey(), o);
                }
                root.put("prefs", p);
                JSONObject covers = new JSONObject();
                File[] fs = new File(getFilesDir(), "covers").listFiles();
                if (fs != null) for (File f : fs) {
                    byte[] d = java.nio.file.Files.readAllBytes(f.toPath());
                    covers.put(f.getName(), android.util.Base64.encodeToString(d, android.util.Base64.NO_WRAP));
                }
                root.put("covers", covers);
                JSONObject keys = new JSONObject();
                try { for (Song x : new ArrayList<>(all)) keys.put(String.valueOf(x.id), editKey(x)); } catch (Exception ignored) { }
                root.put("keys", keys);
                try (java.io.OutputStream out = getContentResolver().openOutputStream(dest, "wt")) {
                    out.write(root.toString().getBytes("UTF-8"));
                }
                ok = true;
            } catch (Exception ignored) { }
            final boolean fok = ok;
            handler.post(() -> {
                if (fok) prefs.edit().putLong("backup_last", System.currentTimeMillis()).apply();
                if (!quiet) toast(fok ? "Backed up to My Music/Backup ✓" : "Couldn't save the backup");
            });
        });
    }

    static final int PICK_BACKUP_TREE = 4253;
    static final String BACKUP_DIR = "Backup", BACKUP_FILE = "MyMusic-backup.json", APP_DIR = "My Music";

    Uri backupTree() { String u = prefs.getString("backup_tree", null); return u == null ? null : Uri.parse(u); }

    /** One time: Android needs you to pick the Music folder so the app can keep its backup in Music/Backup. */
    void askBackupFolder(boolean thenBackup) {
        prefs.edit().putBoolean("backup_asked", true).apply();
        dialog().setTitle("Set up backups")
                .setMessage("The app makes a My Music folder in your Music folder, with Songs and Backup inside. "
                        + "Your backup is kept there: the newest one replaces the old one, and it backs up by itself every day.\n\n"
                        + "Android will open your files: choose the Music folder and tap \"Use this folder\", then Allow.")
                .setPositiveButton("Choose Music folder", (d, w) -> {
                    backupAfterPick = thenBackup;
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                    if (Build.VERSION.SDK_INT >= 26) i.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                            Uri.parse("content://com.android.externalstorage.documents/document/primary%3AMusic"));
                    try { startActivityForResult(i, PICK_BACKUP_TREE); } catch (Exception e) { toast("Couldn't open your files"); }
                })
                .setNegativeButton("Not now", null).show();
    }

    boolean backupAfterPick = true;

    void onBackupTreePicked(int res, Intent data) {
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri tree = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception e) { toast("Android didn't allow that folder. Try again and choose Music."); return; }
        prefs.edit().putString("backup_tree", tree.toString()).apply();
        // make My Music/Songs too (when songs go there)
        if (ORG_ROOT.equals(NEW_ROOT)) pool.execute(() -> { try { ensureDirs(tree, true, APP_DIR, "Songs"); } catch (Exception ignored) { } });
        if (backupAfterPick) backupNow(false);
    }

    /** Finds a file or folder by name inside a folder of the picked tree; null if it isn't there. */
    Uri findChild(Uri tree, String parentDocId, String name) {
        Uri kids = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocId);
        try (Cursor c = getContentResolver().query(kids, new String[]{
                android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            while (c != null && c.moveToNext())
                if (name.equalsIgnoreCase(c.getString(1))) return android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0));
        } catch (Exception ignored) { }
        return null;
    }

    /** Goes down (and makes, if asked) folders inside the picked folder. If the whole phone was picked, starts in Music. */
    Uri ensureDirs(Uri tree, boolean create, String... names) throws Exception {
        String rootId = android.provider.DocumentsContract.getTreeDocumentId(tree);
        Uri cur = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, rootId);
        List<String> path = new ArrayList<>();
        if (rootId.endsWith(":")) path.add("Music"); // picked the whole phone
        path.addAll(java.util.Arrays.asList(names));
        for (String n : path) {
            String id = android.provider.DocumentsContract.getDocumentId(cur);
            Uri next = findChild(tree, id, n);
            if (next == null) {
                if (!create) return null;
                next = android.provider.DocumentsContract.createDocument(getContentResolver(), cur,
                        android.provider.DocumentsContract.Document.MIME_TYPE_DIR, n);
                if (next == null) throw new Exception("couldn't make " + n);
            }
            cur = next;
        }
        return cur;
    }

    /** This phone's own name, made once on the first start (e.g. "POCO X5 5G"), so each phone keeps its own backup. */
    String phoneName() {
        String n = prefs.getString("phone_name", null);
        if (n != null) return n;
        try { n = android.provider.Settings.Global.getString(getContentResolver(), android.provider.Settings.Global.DEVICE_NAME); } catch (Exception ignored) { }
        if (n == null || n.trim().isEmpty()) {
            String man = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER, model = Build.MODEL == null ? "phone" : Build.MODEL;
            n = model.toLowerCase(Locale.ROOT).startsWith(man.toLowerCase(Locale.ROOT)) ? model : (man.isEmpty() ? "" : Character.toUpperCase(man.charAt(0)) + man.substring(1) + " ") + model;
        }
        n = n.replaceAll("[^\\p{L}\\p{N} ._-]", "").trim();
        if (n.isEmpty()) n = "Phone";
        if (n.length() > 30) n = n.substring(0, 30).trim();
        prefs.edit().putString("phone_name", n).apply();
        return n;
    }

    String backupName() { return "MyMusic-backup - " + phoneName() + ".json"; }

    /** This phone's backup in Music/My Music/Backup (made if it isn't there yet).
     *  If this phone has none yet, the older shared backup (MyMusic-backup.json) is found for restoring; it is never deleted. */
    Uri backupFile(boolean create) throws Exception {
        Uri tree = backupTree();
        if (tree == null) return null;
        Uri dir = ensureDirs(tree, false, APP_DIR, BACKUP_DIR);
        if (dir == null && !create) {
            Uri old = ensureDirs(tree, false, BACKUP_DIR);
            if (old != null) { Uri f = findChild(tree, android.provider.DocumentsContract.getDocumentId(old), BACKUP_FILE); if (f != null) return f; }
            return null;
        }
        if (dir == null) dir = ensureDirs(tree, true, APP_DIR, BACKUP_DIR);
        String dirId = android.provider.DocumentsContract.getDocumentId(dir);
        Uri f = findChild(tree, dirId, backupName());
        if (f == null && create) f = android.provider.DocumentsContract.createDocument(getContentResolver(), dir, "application/json", backupName());
        if (f == null && !create) f = findChild(tree, dirId, BACKUP_FILE); // the older backup, from before phones had names
        return f;
    }

    /** Every backup in the Backup folders: {uri, who, date}. */
    List<Object[]> allBackups() {
        List<Object[]> out = new ArrayList<>();
        Uri tree = backupTree();
        if (tree == null) return out;
        for (String[] path : new String[][]{{APP_DIR, BACKUP_DIR}, {BACKUP_DIR}}) {
            try {
                Uri dir = ensureDirs(tree, false, path);
                if (dir == null) continue;
                Uri kids = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, android.provider.DocumentsContract.getDocumentId(dir));
                try (Cursor c = getContentResolver().query(kids, new String[]{android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME, android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED}, null, null, null)) {
                    while (c != null && c.moveToNext()) {
                        String name = c.getString(1);
                        if (name == null || !name.startsWith("MyMusic-backup") || !name.endsWith(".json")) continue;
                        String who = name.equals(BACKUP_FILE) ? "Older backup (before phones had names)"
                                : name.substring("MyMusic-backup - ".length(), name.length() - 5);
                        if (who.equals(phoneName())) who = "This phone (" + who + ")";
                        out.add(new Object[]{android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)), who, c.getLong(2)});
                    }
                }
            } catch (Exception ignored) { }
        }
        return out;
    }

    void backupNow(boolean quiet) {
        pool.execute(() -> {
            Uri f = null;
            try { f = backupFile(true); } catch (Exception ignored) { }
            final Uri ff = f;
            handler.post(() -> {
                if (ff == null) {
                    if (!quiet) {
                        prefs.edit().remove("backup_tree").apply(); // permission gone (e.g. after a restore on a new phone)
                        toast("Couldn't reach the My Music folder. Choose the Music folder again.");
                        askBackupFolder(true);
                    }
                    return;
                }
                writeBackup(ff, quiet);
            });
        });
    }

    /** Daily automatic backup, replacing the last one. */
    void autoBackup() {
        if (backupTree() == null) {
            // first time: offer to set it up once, after there's something worth keeping
            if (!prefs.getBoolean("backup_asked", false))
                handler.postDelayed(() -> { if (!prefs.getBoolean("backup_asked", false)) askBackupFolder(true); }, 2500);
            return;
        }
        if (System.currentTimeMillis() - prefs.getLong("backup_last", 0) > 24L * 3600 * 1000) backupNow(true);
    }

    void askRestore() {
        pool.execute(() -> {
            Uri f = null;
            try { f = backupFile(false); } catch (Exception ignored) { }
            final Uri ff = f;
            final List<Object[]> list = allBackups();
            handler.post(() -> {
                if (list.size() > 1) { chooseBackup(list); return; } // backups from more than one phone: pick which
                if (ff == null) { openBackupPicker(); return; }
                long last = prefs.getLong("backup_last", 0);
                dialog().setTitle("Restore your backup?")
                        .setMessage("This puts back your favorites, albums, names, covers, lyrics and looks from your backup"
                                + (last > 0 ? " (saved " + android.text.format.DateFormat.getMediumDateFormat(this).format(new java.util.Date(last)) + ")" : "")
                                + ". What you have now gets replaced.")
                        .setPositiveButton("Restore", (d, w) -> readBackup(ff))
                        .setNeutralButton("Other file…", (d, w) -> openBackupPicker())
                        .setNegativeButton("Cancel", null).show();
            });
        });
    }

    void chooseBackup(List<Object[]> list) {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = cardBox();
        box.addView(label("Which backup?", t.ink, 20, true));
        box.addView(label("Each phone keeps its own backup. Pick the one to put back. What you have now gets replaced.", t.mute, 13, false));
        Collections.sort(list, (x, y) -> Long.compare((long) y[2], (long) x[2]));
        for (Object[] b : list) {
            long when = (long) b[2];
            Button btn = pill(b[1] + (when > 0 ? "\n" + android.text.format.DateFormat.getMediumDateFormat(this).format(new java.util.Date(when)) : ""), false);
            btn.setTextSize(13);
            btn.setBackground(round(withAlpha(t.ink, 18), 16));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
            lp.setMargins(0, dp(8), 0, 0);
            box.addView(btn, lp);
            btn.setOnClickListener(v -> { dlg[0].dismiss(); readBackup((Uri) b[0]); });
        }
        Button other = pill("Other file…", false);
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, dp(44));
        ol.setMargins(0, dp(12), 0, 0);
        box.addView(other, ol);
        other.setOnClickListener(v -> { dlg[0].dismiss(); openBackupPicker(); });
        dlg[0] = showCard(box);
    }

    void openBackupPicker() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try { startActivityForResult(i, BACKUP_OPEN); } catch (Exception ignored) { }
    }

    void readBackup(Uri src) {
        pool.execute(() -> {
            String err = null;
            try {
                String txt;
                try (java.io.InputStream in = getContentResolver().openInputStream(src)) {
                    java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[65536]; int n;
                    while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                    txt = b.toString("UTF-8");
                }
                JSONObject root = new JSONObject(txt);
                if (!"MyMusic".equals(root.optString("app"))) throw new Exception("not a My Music backup");
                JSONObject p = root.getJSONObject("prefs");
                String keepTree = prefs.getString("backup_tree", null), keepRoot = prefs.getString("song_root", null);
                long keepLast = prefs.getLong("backup_last", 0);
                SharedPreferences.Editor ed = prefs.edit().clear();
                java.util.Iterator<String> keys = p.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    JSONObject o = p.getJSONObject(k);
                    if (o.has("s")) ed.putString(k, o.getString("s"));
                    else if (o.has("b")) ed.putBoolean(k, o.getBoolean("b"));
                    else if (o.has("i")) ed.putInt(k, o.getInt("i"));
                    else if (o.has("l")) ed.putLong(k, o.getLong("l"));
                    else if (o.has("f")) ed.putFloat(k, (float) o.getDouble("f"));
                    else if (o.has("set")) { Set<String> set = new HashSet<>(); JSONArray a = o.getJSONArray("set"); for (int i = 0; i < a.length(); i++) set.add(a.getString(i)); ed.putStringSet(k, set); }
                }
                if (keepTree != null) ed.putString("backup_tree", keepTree); else ed.remove("backup_tree");
                ed.putString("phone_name", phoneName()); // this phone keeps its own name (and its own backup file)
                ed.putInt("seen_vc", prefs.getInt("seen_vc", 0));
                if (keepRoot != null) ed.putString("song_root", keepRoot);
                ed.putLong("backup_last", keepLast);
                ed.putBoolean("backup_asked", true);
                JSONObject idKeys = root.optJSONObject("keys");
                if (idKeys != null) ed.putString("restore_keys", idKeys.toString());
                ed.commit();
                JSONObject covers = root.optJSONObject("covers");
                if (covers != null) {
                    File dir = new File(getFilesDir(), "covers");
                    dir.mkdirs();
                    java.util.Iterator<String> ck = covers.keys();
                    while (ck.hasNext()) {
                        String name = ck.next();
                        if (name.contains("/") || name.contains("..")) continue;
                        java.nio.file.Files.write(new File(dir, name).toPath(), android.util.Base64.decode(covers.getString(name), android.util.Base64.DEFAULT));
                    }
                }
            } catch (Exception e) { err = "Couldn't restore: that file isn't a My Music backup"; }
            final String ferr = err;
            handler.post(() -> {
                if (ferr != null) { toast(ferr); return; }
                toast("Restored ✓");
                if (player != null) { player.release(); player = null; }
                recreate();
            });
        });
    }

    // ---------- find a song's cover & creator online ----------
    static class Match {
        String title, artist, album, genre, art, artSmall;
        double score;
        boolean sure;
    }

    static final String[] JUNK = {"official music video", "official lyric video", "official video", "official audio",
            "official visualizer", "official visualiser", "music video", "lyric video", "lyrics video", "with lyrics", "lyrics",
            "lyric", "official", "audio", "video", "visualizer", "visualiser", "full version", "full song", "hd", "hq", "4k",
            "8d audio", "12d audio", "remastered", "remaster", "mv", "topic", "free download", "explicit", "clean"};

    /** Turns a messy file name into search words: "Tyler The Creator  SEE YOU AGAIN ft Kali Uchis (Official Video)" → "Tyler The Creator SEE YOU AGAIN". */
    static String cleanQuery(Song s) {
        String q = s.title == null || s.title.trim().isEmpty() ? stripExt(s.name) : s.title;
        q = q.replaceAll("\\[[^\\]]*\\]", " ").replaceAll("\\([^)]*\\)", " ").replaceAll("【[^】]*】", " ").replaceAll("「|」|『|』", " ");
        q = q.replaceAll("(?i)\\b(ft\\.?|feat\\.?|featuring|prod\\.?)\\s.*$", " ");
        q = q.replaceAll("[_|~•·#@*\"“”]", " ");
        String low = " " + q.toLowerCase(Locale.ROOT) + " ";
        for (String j : JUNK) low = low.replace(" " + j + " ", " ");
        q = low.replaceAll("\\s+", " ").trim();
        if (s.artist != null && !s.artist.equals("Unknown artist") && !q.contains(s.artist.toLowerCase(Locale.ROOT)))
            q = s.artist + " " + q;
        if (q.length() > 90) q = q.substring(0, 90);
        return q.trim();
    }

    static Set<String> words(String x) {
        Set<String> out = new HashSet<>();
        if (x == null) return out;
        for (String w : java.text.Normalizer.normalize(x.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").split("[^\\p{L}\\p{N}]+"))
            if (w.length() > 1 || w.matches("\\d")) out.add(w);
        return out;
    }

    /** How well a match fits the song's file: title words found + creator words found. */
    static void scoreMatch(Match m, Song s) {
        Set<String> have = words(s.title + " " + s.name + " " + (s.artist == null || s.artist.equals("Unknown artist") ? "" : s.artist));
        Set<String> tw = words(m.title.replaceAll("\\(.*?\\)|\\[.*?\\]", " ")), aw = words(m.artist);
        int tHit = 0; for (String w : tw) if (have.contains(w)) tHit++;
        int aHit = 0; for (String w : aw) if (have.contains(w)) aHit++;
        double tf = tw.isEmpty() ? 0 : (double) tHit / tw.size();
        double af = aw.isEmpty() ? 0 : (double) aHit / aw.size();
        m.score = tf * 2 + af;
        boolean knownArtist = s.artist != null && !s.artist.equals("Unknown artist");
        m.sure = tf >= 0.75 && (af >= 0.5 || (knownArtist && words(s.artist).containsAll(aw)));
    }

    static String httpGet(String url) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "MyMusic/2.10 (Android music player)");
        try (java.io.InputStream in = c.getInputStream()) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    static Bitmap downloadBitmap(String url, int maxSide) {
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "MyMusic/2.10 (Android music player)");
            Bitmap b;
            try (java.io.InputStream in = c.getInputStream()) { b = BitmapFactory.decodeStream(in); }
            finally { c.disconnect(); }
            if (b == null) return null;
            int side = Math.max(b.getWidth(), b.getHeight());
            if (side > maxSide) b = Bitmap.createScaledBitmap(b, b.getWidth() * maxSide / side, b.getHeight() * maxSide / side, true);
            return b;
        } catch (Exception e) { return null; }
    }

    /** Looks the words up on Deezer (and Apple Music for single songs). No account needed. */
    static List<Match> searchOnline(String q, boolean alsoApple) {
        List<Match> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try {
            JSONArray d = new JSONObject(httpGet("https://api.deezer.com/search?limit=10&q=" + java.net.URLEncoder.encode(q, "UTF-8")))
                    .optJSONArray("data");
            for (int i = 0; d != null && i < d.length(); i++) {
                JSONObject o = d.getJSONObject(i);
                Match m = new Match();
                m.title = o.optString("title");
                JSONObject ar = o.optJSONObject("artist"), al = o.optJSONObject("album");
                m.artist = ar == null ? "" : ar.optString("name");
                m.album = al == null ? "" : al.optString("title");
                m.art = al == null ? null : al.optString("cover_xl", null);
                m.artSmall = al == null ? null : al.optString("cover_medium", null);
                if (m.title.isEmpty() || m.artist.isEmpty()) continue;
                if (seen.add((m.title + "|" + m.artist).toLowerCase(Locale.ROOT))) out.add(m);
            }
        } catch (Exception ignored) { }
        if (alsoApple) {
            try {
                JSONArray r = new JSONObject(httpGet("https://itunes.apple.com/search?media=music&entity=song&limit=10&term="
                        + java.net.URLEncoder.encode(q, "UTF-8"))).optJSONArray("results");
                for (int i = 0; r != null && i < r.length(); i++) {
                    JSONObject o = r.getJSONObject(i);
                    Match m = new Match();
                    m.title = o.optString("trackName");
                    m.artist = o.optString("artistName");
                    m.album = o.optString("collectionName");
                    m.genre = o.optString("primaryGenreName", null);
                    String a = o.optString("artworkUrl100", null);
                    m.artSmall = a;
                    m.art = a == null ? null : a.replace("100x100bb", "800x800bb");
                    if (m.title.isEmpty() || m.artist.isEmpty()) continue;
                    String key = (m.title + "|" + m.artist).toLowerCase(Locale.ROOT);
                    if (seen.add(key)) out.add(m);
                    else for (Match x : out) if ((x.title + "|" + x.artist).toLowerCase(Locale.ROOT).equals(key) && x.genre == null) x.genre = m.genre;
                }
            } catch (Exception ignored) { }
        }
        return out;
    }

    void identify(Song s) { identify(s, cleanQuery(s)); }

    void identify(Song s, String q) {
        if (q.isEmpty()) { askSearchWords(s, ""); return; }
        AlertDialog wait = dialog().setMessage("Looking up \"" + q + "\"…").setCancelable(true).show();
        pool.execute(() -> {
            List<Match> found = searchOnline(q, true);
            for (Match m : found) scoreMatch(m, s);
            Collections.sort(found, (a, b) -> Double.compare(b.score, a.score));
            handler.post(() -> {
                if (!wait.isShowing()) return; // cancelled
                wait.dismiss();
                showMatches(s, q, found);
            });
        });
    }

    void askSearchWords(Song s, String q) {
        EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setText(q);
        in.setHint("Song name and creator");
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(in);
        dialog().setTitle("Search with other words").setView(box)
                .setPositiveButton("Search", (d, w) -> identify(s, in.getText().toString().trim()))
                .setNegativeButton("Cancel", null).show();
    }

    void showMatches(Song s, String q, List<Match> found) {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(10));
        box.setBackground(round(t.card, 24));
        box.addView(label("Which one is it?", t.ink, 20, true));
        TextView sub = label("Searched: " + q, t.mute, 13, false);
        sub.setPadding(0, dp(2), 0, dp(8));
        box.addView(sub);
        android.widget.CheckBox fixName = new android.widget.CheckBox(this);
        fixName.setText("Also use its proper song name");
        fixName.setTextColor(t.ink);
        fixName.setButtonTintList(android.content.res.ColorStateList.valueOf(t.acc));
        fixName.setChecked(true);
        if (!found.isEmpty()) box.addView(fixName);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        if (found.isEmpty()) {
            TextView e = label("Nothing found online. Check your internet, or try other words.", t.mute, 15, false);
            e.setPadding(0, dp(12), 0, dp(12));
            list.addView(e);
        }
        for (int i = 0; i < Math.min(found.size(), 12); i++) {
            Match m = found.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6), dp(6), dp(6), dp(6));
            row.setBackground(round(i == 0 && m.sure ? withAlpha(t.acc, 36) : Color.TRANSPARENT, 14));
            FrameLayout art = new FrameLayout(this);
            TextView ph = label(ic(R.drawable.ic_music), Color.WHITE, 20, true);
            ph.setGravity(Gravity.CENTER);
            ph.setBackground(grad(t.acc2, t.acc, 0));
            art.addView(ph, new FrameLayout.LayoutParams(-1, -1));
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            art.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            roundClip(art, 10);
            row.addView(art, new LinearLayout.LayoutParams(dp(54), dp(54)));
            if (m.artSmall != null) pool.execute(() -> { Bitmap b = downloadBitmap(m.artSmall, 200); handler.post(() -> { if (b != null) iv.setImageBitmap(b); }); });
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(12), 0, 0, 0);
            TextView ti = label(m.title, t.ink, 15, true);
            ti.setMaxLines(2); ti.setEllipsize(TextUtils.TruncateAt.END);
            TextView ar = label(m.artist + (m.album == null || m.album.isEmpty() ? "" : "  ·  " + m.album), t.mute, 13, false);
            ar.setSingleLine(true); ar.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(ti); texts.addView(ar);
            if (i == 0 && m.sure) texts.addView(label(icText(R.drawable.ic_check, "Best match"), t.acc, 12, true));
            row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setOnClickListener(v -> {
                if (dlg[0] != null) dlg[0].dismiss();
                applyMatch(s, m, fixName.isChecked(), true);
            });
            list.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        ScrollView sc = new ScrollView(this);
        sc.addView(list);
        box.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(10), 0, 0);
        Button other = pill(icText(R.drawable.ic_edit, "Other words"), false);
        other.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); askSearchWords(s, q); });
        Button cancel = pill("Cancel", false);
        cancel.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); });
        btns.addView(other, new LinearLayout.LayoutParams(0, dp(42), 1f));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(42), 1f);
        cl.setMargins(dp(8), 0, 0, 0);
        btns.addView(cancel, cl);
        box.addView(btns);
        FrameLayout frame = new FrameLayout(this);
        frame.addView(box, new FrameLayout.LayoutParams(-1, (int) (getResources().getDisplayMetrics().heightPixels * (found.isEmpty() ? 0.4f : 0.75f))));
        dlg[0] = new AlertDialog.Builder(this).setView(frame).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    void saveCover(Song s, Bitmap b) throws Exception {
        int side = Math.min(b.getWidth(), b.getHeight());
        Bitmap sq = Bitmap.createBitmap(b, (b.getWidth() - side) / 2, (b.getHeight() - side) / 2, side, side);
        if (side > 800) sq = Bitmap.createScaledBitmap(sq, 800, 800, true);
        File f = coverFile(s);
        f.getParentFile().mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) { sq.compress(Bitmap.CompressFormat.JPEG, 90, out); }
    }

    /** Saves the match's creator (and name, genre) and downloads its cover. */
    void applyMatch(Song s, Match m, boolean fixName, boolean tell) {
        pool.execute(() -> {
            Bitmap b = m.art == null ? null : downloadBitmap(m.art, 1000);
            handler.post(() -> {
                storeMatch(s, m, fixName, b);
                rebuildFolderAlbums();
                refreshList();
                refresh();
                if (npOpen) { npSongId = -1; refreshNowPlaying(); }
                if (tell) toast(b != null ? "Added the cover and creator ✓" : "Added the creator ✓ (couldn't get the cover)");
            });
        });
    }

    void storeMatch(Song s, Match m, boolean fixName, Bitmap b) {
        try {
            JSONObject all = edits(), o = all.optJSONObject(editKey(s));
            if (o == null) o = new JSONObject();
            if (fixName) o.put("t", m.title);
            o.put("a", m.artist);
            if (m.genre != null && !m.genre.isEmpty()) o.put("g", m.genre);
            all.put(editKey(s), o);
            prefs.edit().putString("edits", all.toString()).apply();
        } catch (Exception ignored) { }
        if (fixName) s.title = m.title;
        s.artist = m.artist;
        if (m.genre != null && !m.genre.isEmpty() && (s.genre == null || s.genre.trim().isEmpty())) s.genre = m.genre;
        styleCache.remove(s.id);
        if (b != null) { try { saveCover(s, b); } catch (Exception ignored) { } }
        forgetArt(s);
    }

    // ---------- do every song at once ----------
    volatile boolean autoStop = false;

    void autoFindAll() {
        final List<Song> songs = new ArrayList<>(all);
        if (songs.isEmpty()) { toast("No songs yet"); return; }
        autoStop = false;
        TextView msg = label("Checking which songs need a cover or creator…", t.ink, 15, false);
        msg.setPadding(dp(24), dp(20), dp(24), dp(8));
        AlertDialog wait = dialog().setTitle("Finding covers & creators").setView(msg)
                .setNegativeButton("Stop", (d, w) -> autoStop = true).setCancelable(false).show();
        pool.execute(() -> {
            List<Song> need = new ArrayList<>();
            for (Song s : songs) {
                if (autoStop) break;
                boolean noArtist = s.artist == null || s.artist.equals("Unknown artist");
                boolean noCover = !coverFile(s).exists() && !hasEmbeddedArt(s.uri);
                if (noArtist || noCover) need.add(s);
            }
            final List<Song> todo = new ArrayList<>();
            final List<Match> picks = new ArrayList<>();
            for (int i = 0; i < need.size() && !autoStop; i++) {
                Song s = need.get(i);
                final int n = i + 1;
                handler.post(() -> msg.setText("Looking up " + n + " of " + need.size() + "…\n" + s.title));
                List<Match> found = searchOnline(cleanQuery(s), false);
                Match best = null;
                for (Match m : found) { scoreMatch(m, s); if (best == null || m.score > best.score) best = m; }
                if (best != null && best.score >= 1.2) { todo.add(s); picks.add(best); }
                try { Thread.sleep(150); } catch (InterruptedException ignored) { }
            }
            final int checked = need.size();
            handler.post(() -> {
                try { wait.dismiss(); } catch (Exception ignored) { }
                if (checked == 0 && !autoStop) { dialog().setMessage("Every song already has a cover and a creator.").setPositiveButton("OK", null).show(); return; }
                showAutoResults(todo, picks, checked);
            });
        });
    }

    boolean hasEmbeddedArt(Uri u) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try { r.setDataSource(this, u); return r.getEmbeddedPicture() != null; }
        catch (Exception e) { return false; }
        finally { try { r.release(); } catch (Exception ignored) { } }
    }

    void showAutoResults(List<Song> todo, List<Match> picks, int checked) {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(10));
        box.setBackground(round(t.card, 24));
        box.addView(label("Found " + todo.size() + " of " + checked, t.ink, 20, true));
        TextView sub = label("Ticked ones look right. Untick any that are wrong, then tap Add.", t.mute, 13, false);
        sub.setPadding(0, dp(2), 0, dp(6));
        box.addView(sub);
        android.content.res.ColorStateList tint = android.content.res.ColorStateList.valueOf(t.acc);
        android.widget.CheckBox fixNames = new android.widget.CheckBox(this);
        fixNames.setText("Also use their proper song names");
        fixNames.setTextColor(t.ink);
        fixNames.setButtonTintList(tint);
        fixNames.setChecked(true);
        box.addView(fixNames);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        final List<android.widget.CheckBox> boxes = new ArrayList<>();
        for (int i = 0; i < todo.size(); i++) {
            Match m = picks.get(i);
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(todo.get(i).title + "\n→ " + m.title + "  ·  " + m.artist);
            cb.setTextColor(t.ink);
            cb.setTextSize(14);
            cb.setButtonTintList(tint);
            cb.setChecked(m.sure);
            cb.setPadding(dp(4), dp(6), 0, dp(6));
            boxes.add(cb);
            list.addView(cb);
        }
        if (todo.isEmpty()) list.addView(label("Couldn't find any of them online. You can still look songs up one by one: long-press a song → Find cover & creator.", t.mute, 14, false));
        ScrollView sc = new ScrollView(this);
        sc.addView(list);
        box.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(10), 0, 0);
        Button cancel = pill("Cancel", false);
        cancel.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); });
        Button go = pill("Add", true);
        go.setOnClickListener(v -> {
            if (dlg[0] != null) dlg[0].dismiss();
            List<Song> ss = new ArrayList<>(); List<Match> ms = new ArrayList<>();
            for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isChecked()) { ss.add(todo.get(i)); ms.add(picks.get(i)); }
            applyAll(ss, ms, fixNames.isChecked());
        });
        btns.addView(cancel, new LinearLayout.LayoutParams(0, dp(42), 1f));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(0, dp(42), 1f);
        gl.setMargins(dp(8), 0, 0, 0);
        if (!todo.isEmpty()) btns.addView(go, gl);
        box.addView(btns);
        FrameLayout frame = new FrameLayout(this);
        frame.addView(box, new FrameLayout.LayoutParams(-1, (int) (getResources().getDisplayMetrics().heightPixels * 0.8f)));
        dlg[0] = new AlertDialog.Builder(this).setView(frame).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    void applyAll(List<Song> ss, List<Match> ms, boolean fixNames) {
        if (ss.isEmpty()) return;
        TextView msg = label("Adding covers…", t.ink, 15, false);
        msg.setPadding(dp(24), dp(20), dp(24), dp(8));
        AlertDialog wait = dialog().setView(msg).setCancelable(false).show();
        pool.execute(() -> {
            for (int i = 0; i < ss.size(); i++) {
                final int n = i + 1;
                Match m = ms.get(i);
                Bitmap b = m.art == null ? null : downloadBitmap(m.art, 1000);
                final Song s = ss.get(i);
                handler.post(() -> { msg.setText("Adding " + n + " of " + ss.size() + "…"); storeMatch(s, m, fixNames, b); });
            }
            handler.post(() -> {
                try { wait.dismiss(); } catch (Exception ignored) { }
                rebuildFolderAlbums();
                refreshList();
                refresh();
                toast("Added covers & creators to " + ss.size() + " song" + (ss.size() == 1 ? "" : "s") + " ✓");
                confetti();
            });
        });
    }


    // ---------- game-style animations ----------
    boolean fx() { return prefs.getBoolean("fx", true) && !savingNow; }

    // ---------- battery saver ----------
    boolean savingNow = false;
    android.content.BroadcastReceiver powerRx;
    /** Endless animations (spinning record, dancing pet, pulsing button…): paused when the app is hidden or saving battery. */
    final Set<ValueAnimator> loops = Collections.newSetFromMap(new java.util.WeakHashMap<>());

    void loop(ValueAnimator a) { loops.add(a); if (!appVisible || savingNow) handler.post(() -> { if (a.isRunning()) a.pause(); }); }

    void applyLoops() {
        boolean run = appVisible && !savingNow;
        for (ValueAnimator a : new ArrayList<>(loops)) {
            if (run) { if (a.isPaused()) a.resume(); }
            else if (a.isRunning()) a.pause();
        }
        ThemeFx.setFrozen(!run);
    }

    /** 0 = automatic (when the phone saves battery or is at 20% or less and not charging), 1 = always, 2 = never. */
    boolean computeSaving() {
        int mode = prefs.getInt("battery_mode", 0);
        if (mode == 1) return true;
        if (mode == 2) return false;
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && pm.isPowerSaveMode()) return true;
            Intent b = registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b != null) {
                int lvl = b.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1), sc = b.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
                int st = b.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1);
                boolean charging = st == android.os.BatteryManager.BATTERY_STATUS_CHARGING || st == android.os.BatteryManager.BATTERY_STATUS_FULL;
                if (!charging && lvl >= 0 && sc > 0 && lvl * 100 / sc <= 20) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    void updateSaving(boolean tell) {
        boolean s = computeSaving();
        if (s == savingNow) return;
        savingNow = s;
        applyLoops();
        refresh();
        refreshNowPlaying();
        if (tell) toast(s ? "Battery saver on: moving extras paused" : "Battery saver off");
    }

    /** Buttons squish when pressed and spring back. */
    void bounce(View v) {
        v.setOnTouchListener((x, e) -> {
            if (!fx()) return false;
            int a = e.getActionMasked();
            if (a == android.view.MotionEvent.ACTION_DOWN)
                x.animate().scaleX(0.86f).scaleY(0.86f).setDuration(70).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL)
                x.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(new android.view.animation.OvershootInterpolator(4f)).start();
            return false;
        });
    }

    /** The big play button "breathes" while music plays. */
    void pulse(View v, boolean on) {
        Object tag = v.getTag();
        ValueAnimator a = tag instanceof ValueAnimator ? (ValueAnimator) tag : null;
        if (on && fx()) {
            if (a == null) {
                a = ValueAnimator.ofFloat(1f, 1.07f);
                a.setDuration(480);
                a.setRepeatMode(ValueAnimator.REVERSE);
                a.setRepeatCount(ValueAnimator.INFINITE);
                a.addUpdateListener(x -> { float f = (float) x.getAnimatedValue(); v.setScaleX(f); v.setScaleY(f); });
                v.setTag(a);
            }
            if (!a.isStarted()) { a.start(); loop(a); }
        } else if (a != null && a.isStarted()) { a.cancel(); v.setScaleX(1f); v.setScaleY(1f); }
    }

    /** A quick "pop" (icons that change, new song names…). */
    void pop(View v) {
        if (!fx() || v == null) return;
        v.setScaleX(0.6f); v.setScaleY(0.6f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(new android.view.animation.OvershootInterpolator(3.5f)).start();
    }

    /** Hearts fly out of a button, like collecting a bonus in a game. */
    void heartBurst(View from, int color) { heartBurst(from, color, true); }

    void heartBurst(View from, int color, boolean popIt) {
        if (!fx() || screen == null || from == null) return;
        int[] a = new int[2], b = new int[2];
        from.getLocationInWindow(a);
        screen.getLocationInWindow(b);
        float cx = a[0] - b[0] + from.getWidth() / 2f, cy = a[1] - b[1] + from.getHeight() / 2f;
        for (int i = 0; i < 10; i++) {
            TextView h = label(ic(R.drawable.n_heart_on), i % 3 == 0 ? Color.WHITE : color, 12 + random.nextInt(10), false);
            screen.addView(h, new FrameLayout.LayoutParams(-2, -2));
            h.setX(cx - dp(10)); h.setY(cy - dp(10));
            double ang = random.nextDouble() * Math.PI * 2;
            float dist = dp(50 + random.nextInt(60));
            h.setScaleX(0.3f); h.setScaleY(0.3f);
            h.animate().translationXBy((float) Math.cos(ang) * dist).translationYBy((float) Math.sin(ang) * dist - dp(30))
                    .scaleX(1.2f).scaleY(1.2f).rotation(random.nextInt(90) - 45).alpha(0f)
                    .setDuration(650 + random.nextInt(250)).setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .withEndAction(() -> screen.removeView(h)).start();
        }
        if (popIt) pop(from);
    }

    /** Confetti rain across the screen (a song saved, songs sorted…). */
    void confetti() {
        if (!fx() || screen == null) return;
        int w = screen.getWidth(), h = screen.getHeight();
        if (w == 0) return;
        int[] cols = {t.acc, t.acc2, 0xFFFFD166, 0xFF06D6A0, 0xFFEF476F, 0xFF118AB2, Color.WHITE};
        for (int i = 0; i < 45; i++) {
            View c = new View(this);
            c.setBackground(round(cols[i % cols.length], random.nextBoolean() ? 2 : 6));
            int cw = dp(6 + random.nextInt(6)), ch = dp(8 + random.nextInt(8));
            screen.addView(c, new FrameLayout.LayoutParams(cw, ch));
            c.setX(random.nextInt(Math.max(1, w)));
            c.setY(-dp(20) - random.nextInt(dp(120)));
            c.setRotation(random.nextInt(360));
            c.animate().translationYBy(h + dp(160)).translationXBy(random.nextInt(dp(120)) - dp(60))
                    .rotationBy(360 + random.nextInt(540)).setStartDelay(random.nextInt(300))
                    .setDuration(1500 + random.nextInt(900)).setInterpolator(new android.view.animation.AccelerateInterpolator(0.7f))
                    .withEndAction(() -> screen.removeView(c)).start();
        }
    }

    /** New lists slide in row by row. */
    void animateList(android.widget.AbsListView lv) {
        if (!fx()) return;
        android.view.animation.AnimationSet set = new android.view.animation.AnimationSet(true);
        set.addAnimation(new android.view.animation.AlphaAnimation(0f, 1f));
        android.view.animation.TranslateAnimation tr = new android.view.animation.TranslateAnimation(0, 0, dp(36), 0);
        set.addAnimation(tr);
        set.setDuration(280);
        set.setInterpolator(new android.view.animation.DecelerateInterpolator());
        android.view.animation.LayoutAnimationController lac = new android.view.animation.LayoutAnimationController(set, 0.07f);
        lv.setLayoutAnimation(lac);
    }

    // ---------- the dancing animal ----------
    static final String[] PETS = {"off", "cat", "dog", "frog", "penguin"};
    /** The pet you look after is hungry or bored: the dancing animal looks worried too. */
    boolean careSad = false;
    String pet() { return prefs.getString("pet", "cat"); }

    /** A little animal that dances while music plays and sleeps when it's paused. Tap it to make it jump. */
    class PetView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        String kind;
        boolean forceSleep = false, dirty = false;
        float t0 = 0f, jump = 0f;
        long blinkAt = 0, startNs = System.nanoTime(), lastNs = 0, jumpNs = 0;
        ValueAnimator anim;

        String hat = "none", outfit = "none";
        float grow = 1f;
        /** In My pet it stays awake (breathing, blinking, looking around) instead of napping when no music plays. */
        boolean awake = false;
        String react = "";
        long reactNs = 0;

        /** Shows what you just did: eating, playing with a ball, bubbles, hearts, a happy spin, falling asleep. */
        void react(String what) { react = what; reactNs = System.nanoTime(); if (what.equals("play")) jumpNs = reactNs; }

        PetView(Context c, String kind) {
            super(c);
            this.kind = kind;
            dress();
            setOnClickListener(v -> {
                jumpNs = System.nanoTime();
                if (fx()) heartBurst(this, t.acc, false);
            });
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(1000);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            // time-based, so it dances at the same speed on 60 Hz and 120 Hz screens
            anim.addUpdateListener(a -> {
                long now = System.nanoTime();
                t0 = (now - startNs) / 1e9f;
                jump = jumpNs == 0 ? 0f : Math.max(0f, 1f - (now - jumpNs) / 0.45e9f);
                invalidate();
            });
            if (getWindowVisibility() == VISIBLE && !savingNow) { anim.start(); loop(anim); }
        }

        @Override protected void onWindowVisibilityChanged(int v) {
            super.onWindowVisibilityChanged(v);
            if (anim == null) return;
            if (v == VISIBLE && !savingNow) { if (!anim.isStarted()) { anim.start(); loop(anim); } } else anim.cancel(); // no battery use when hidden
        }

        @Override protected void onDetachedFromWindow() {
            if (anim != null) anim.cancel();
            super.onDetachedFromWindow();
        }

        /** Your own pet (same animal) wears what you picked in its wardrobe. */
        void dress() {
            PetCare pc = new PetCare(getContext());
            if (pc.adopted && pc.alive && pc.kind.equals(kind)) { hat = pc.hat(); outfit = pc.outfit(); grow = pc.stageScale(); }
            else { hat = "none"; outfit = "none"; grow = 1f; }
            invalidate();
        }

        final PetArt art = new PetArt();
        float u;
        float X(float v) { return v * u; }

        @Override protected void onDraw(Canvas c) {
            float size = Math.min(getWidth(), getHeight());
            u = size / 100f;
            if (u <= 0) return;
            boolean playing = isPlaying() && !forceSleep;
            float beat = (float) Math.abs(Math.sin(t0 * Math.PI * 2.1)); // about 126 bpm
            float hop = playing ? beat * 6f : 0f;
            hop += (float) Math.sin(jump * Math.PI) * 14f;
            float tilt = playing ? (float) Math.sin(t0 * Math.PI * 1.05) * 7f : 0f;
            long now = System.currentTimeMillis();
            if (blinkAt == 0 || now > blinkAt + 160) { if (random.nextInt(awake ? 120 : 220) == 0) blinkAt = now; }
            boolean blink = now - blinkAt < 160;
            boolean idle = awake && !playing && !forceSleep;
            boolean asleep = forceSleep || (!playing && !idle && jump == 0);
            float wag = playing ? (float) Math.sin(t0 * 9) * 10 : idle ? (float) Math.sin(t0 * 3) * 6 : 2;
            if (idle) { // breathing, looking around now and then
                hop += (float) (Math.sin(t0 * 2.2) * 1.6 + 1.6);
                tilt += (float) Math.sin(t0 * 0.55) * 5f;
            }
            float rs = reactNs == 0 ? 99 : (System.nanoTime() - reactNs) / 1e9f;
            if (rs < 1.8f) switch (react) {
                case "feed": hop += (float) Math.abs(Math.sin(rs * 14)) * 4f * (1.8f - rs); break; // chewing
                case "play": hop += (float) Math.abs(Math.sin(rs * Math.PI * 1.7)) * 16f; break;    // bouncing about
                case "cuddle": tilt += (float) Math.sin(rs * 8) * 8f * (1.8f - rs); break;          // wiggling happily
                case "treat": tilt += 360f * Math.min(1f, rs / 0.8f); break;                        // a happy spin
                default: break;
            }

            // drawn a bit smaller and sitting at the bottom, so jumps and dancing stay inside the box
            float s0 = 0.72f, ox = size * (1 - s0) / 2f, oy = size * (1 - s0);
            art.u = u;
            art.dirty = dirty;
            art.hat = hat; art.outfit = outfit; art.scale = grow;
            art.oval(c, 30, 92, 70, 98, withAlpha(Color.BLACK, 55));
            c.save();
            c.translate(ox, oy - X(hop));
            c.rotate(tilt, size * s0 / 2f, size * s0 * 0.85f);
            art.draw(c, size * s0, kind, playing, asleep || blink, careSad, beat, wag);
            c.restore();

            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            if (rs < 1.8f) { // what it's doing, drawn around it
                float f = 1 - rs / 1.8f;
                switch (react) {
                    case "feed": // a bowl and crumbs
                        p.setColor(withAlpha(0xFF8D6E63, (int) (255 * f)));
                        c.drawRoundRect(X(62), X(86), X(86), X(96), X(4), X(4), p);
                        p.setColor(withAlpha(0xFFFFC857, (int) (255 * f)));
                        for (int k = 0; k < 4; k++) c.drawCircle(X(66 + k * 5), X(84 - (float) Math.abs(Math.sin(rs * 9 + k)) * 6), X(1.8f), p);
                        p.setTextSize(X(10)); p.setColor(withAlpha(t.ink, (int) (230 * f)));
                        c.drawText("nom nom", X(50), X(16), p);
                        break;
                    case "play": { // a ball bouncing next to it
                        float by = 90 - (float) Math.abs(Math.sin(rs * Math.PI * 2.2)) * 40;
                        p.setColor(withAlpha(t.acc, (int) (255 * f))); c.drawCircle(X(84), X(by), X(6), p);
                        p.setColor(withAlpha(Color.WHITE, (int) (200 * f))); c.drawCircle(X(82), X(by - 2), X(1.8f), p);
                        break;
                    }
                    case "wash": // bubbles rising
                        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(X(1.2f));
                        for (int k = 0; k < 7; k++) {
                            float q = (rs * 0.7f + k * 0.15f) % 1f;
                            p.setColor(withAlpha(0xFF64B5F6, (int) (230 * f * (1 - q))));
                            c.drawCircle(X(20 + k * 10), X(90 - q * 70), X(3 + (k % 3) * 1.5f), p);
                        }
                        p.setStyle(Paint.Style.FILL);
                        break;
                    case "cuddle": // little hearts floating up
                        p.setTextSize(X(12));
                        for (int k = 0; k < 3; k++) {
                            float q = (rs * 0.8f + k * 0.3f) % 1f;
                            p.setColor(withAlpha(0xFFFF4F6D, (int) (255 * f * (1 - q))));
                            c.drawText("\u2665", X(30 + k * 20), X(40 - q * 30), p);
                        }
                        break;
                    case "treat": // sparkles
                        p.setColor(withAlpha(0xFFFFD54F, (int) (255 * f)));
                        for (int k = 0; k < 6; k++) {
                            double an = k * Math.PI / 3 + rs * 2;
                            c.drawCircle(X(50 + (float) Math.cos(an) * (30 + rs * 10)), X(55 + (float) Math.sin(an) * (30 + rs * 10)), X(2.2f), p);
                        }
                        break;
                    default: break;
                }
            }
            if (playing) {
                float k = (t0 * 0.7f) % 1f;
                p.setColor(withAlpha(t.acc, (int) (255 * (1 - k))));
                p.setTextSize(X(16));
                c.drawText("♪", X(86 - k * 4), X(34 - k * 20), p);
                float k2 = (t0 * 0.7f + 0.5f) % 1f;
                p.setColor(withAlpha(t.acc2, (int) (255 * (1 - k2))));
                c.drawText("♫", X(14 + k2 * 4), X(40 - k2 * 20), p);
            } else if (asleep) {
                float k = (t0 * 0.35f) % 1f;
                p.setColor(withAlpha(t.ink, (int) (200 * (1 - k))));
                p.setTextSize(X(13 + k * 6));
                c.drawText("z", X(80 + k * 8), X(36 - k * 18), p);
            }
        }
    }


    // ---------- look after your pet (same animals as the dancing one) ----------
    void showPetCare() {
        PetCare pet = new PetCare(this);
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(18), dp(20), dp(12));
        box.setBackground(round(t.card, 24));

        if (!pet.adopted || !pet.alive) {
            if (pet.adopted) {
                ImageView g = new ImageView(this);
                g.setImageBitmap(PetArt.bitmap(dp(120), pet.kind, true, false, false, false));
                box.addView(g, new LinearLayout.LayoutParams(-1, dp(120)));
                TextView dead = label(pet.name + " died because nobody fed it for too long.", t.ink, 16, true);
                dead.setGravity(Gravity.CENTER);
                dead.setPadding(0, dp(8), 0, dp(4));
                box.addView(dead);
                box.addView(label("Your streak went back to 0. Adopt a new pet and feed it every day.", t.mute, 13, false));
            } else {
                box.addView(label("Adopt a pet", t.ink, 20, true));
                box.addView(label("Feed it and play with it every day. Each day you feed it adds to your streak. "
                        + "If it's left hungry too long, it dies and you start over.", t.mute, 13, false));
            }
            box.addView(section("Which animal?"));
            final String[] kinds = {"cat", "dog", "frog", "penguin"};
            final int[] pick = {Math.max(0, java.util.Arrays.asList(kinds).indexOf(pet.kind))};
            FrameLayout preview = new FrameLayout(this);
            preview.addView(new PetView(this, kinds[pick[0]]), new FrameLayout.LayoutParams(dp(110), dp(110), Gravity.CENTER));
            EditText nameIn = new EditText(this);
            nameIn.setSingleLine(true);
            nameIn.setHint("Name (optional)");
            nameIn.setTextColor(t.ink);
            nameIn.setHintTextColor(t.mute);
            box.addView(choiceRow(new CharSequence[]{"Cat", "Dog", "Frog", "Penguin"}, () -> pick[0], i -> {
                pick[0] = i;
                preview.removeAllViews();
                preview.addView(new PetView(this, kinds[i]), new FrameLayout.LayoutParams(dp(110), dp(110), Gravity.CENTER));
            }));
            box.addView(preview, new LinearLayout.LayoutParams(-1, dp(120)));
            box.addView(nameIn);
            Button adopt = pill(pet.adopted ? "Start over" : "Adopt", true);
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, dp(46));
            al.setMargins(0, dp(12), 0, 0);
            box.addView(adopt, al);
            adopt.setOnClickListener(v -> {
                PetCare np = new PetCare(this);
                np.adopt(kinds[pick[0]], nameIn.getText().toString());
                prefs.edit().putString("pet", kinds[pick[0]]).apply(); // the dancing animal is your pet too
                PetWidget.push(this);
                if (dlg[0] != null) dlg[0].dismiss();
                confetti();
                buildUi();
                handler.postDelayed(this::showPetCare, 400);
            });
        } else {
            LinearLayout head = new LinearLayout(this);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(label(pet.name, t.ink, 22, true), new LinearLayout.LayoutParams(0, -2, 1f));
            TextView streak = label(icText(R.drawable.ic_auto, "Streak " + pet.streak), t.acc, 15, true);
            head.addView(streak);
            box.addView(head);
            TextView meta = label("", t.mute, 12, false);
            box.addView(meta);
            LinearLayout lvRow = new LinearLayout(this);
            lvRow.setGravity(Gravity.CENTER_VERTICAL);
            lvRow.setPadding(0, dp(6), 0, dp(6));
            TextView lvText = label("", t.acc, 13, true);
            lvRow.addView(lvText, new LinearLayout.LayoutParams(0, -2, 1f));
            Button wardrobe = pill(icText(R.drawable.g_crown, "Wardrobe"), false);
            wardrobe.setTextSize(13);
            wardrobe.setPadding(dp(12), 0, dp(12), 0);
            lvRow.addView(wardrobe, new LinearLayout.LayoutParams(-2, dp(38)));
            box.addView(lvRow);
            android.widget.ProgressBar xpBar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            xpBar.setMax(100);
            xpBar.setProgressTintList(android.content.res.ColorStateList.valueOf(t.acc));
            box.addView(xpBar, new LinearLayout.LayoutParams(-1, dp(6)));
            // its room, decorated with the gifts it gave you
            FrameLayout roomBox = new FrameLayout(this);
            roomBox.setBackground(round(t.card, 20));
            roomBox.setClipToOutline(true);
            RoomView room = new RoomView(this);
            roomBox.addView(room, new FrameLayout.LayoutParams(-1, -1));
            PetView big = new PetView(this, pet.kind);
            FrameLayout.LayoutParams bpl = new FrameLayout.LayoutParams(dp(170), dp(170), Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            roomBox.addView(big, bpl);
            LinearLayout.LayoutParams rbl = new LinearLayout.LayoutParams(-1, dp(190));
            rbl.setMargins(0, dp(8), 0, dp(4));
            box.addView(roomBox, rbl);
            big.awake = true;
            // today's quote from your pet (a new one every day)
            TextView quote = label("", t.ink, 14, false);
            quote.setPadding(dp(14), dp(10), dp(14), dp(10));
            quote.setBackground(round(withAlpha(t.acc, 36), 16));
            quote.setText(TextUtils.concat(icon(R.drawable.ic_auto, 1f), "  \u201C" + PetCare.quoteToday() + "\u201D  \u2014 " + pet.name));
            LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(-1, -2);
            ql.setMargins(0, dp(6), 0, dp(4));
            box.addView(quote, ql);
            TextView status = label("", t.ink, 15, true);
            status.setGravity(Gravity.CENTER);
            box.addView(status);
            android.widget.ProgressBar food = careBar(box, "Food", pet.hunger, 0xFFFFC857);
            android.widget.ProgressBar fun = careBar(box, "Fun", pet.happy, 0xFF7CF29C);
            android.widget.ProgressBar clean = careBar(box, "Clean", pet.clean, 0xFF64B5F6);
            android.widget.ProgressBar energy = careBar(box, "Energy", pet.energy, 0xFFB39DDB);

            // six care buttons
            String[] names = {"Feed", "Play", "Wash", "Cuddle", "Treat", pet.asleep ? "Wake up" : "Sleep"};
            int[] icons = {R.drawable.g_cake, R.drawable.ic_games, R.drawable.g_bath, R.drawable.n_heart_on, R.drawable.g_star, R.drawable.g_moon};
            Button[] btn = new Button[6];
            LinearLayout grid = new LinearLayout(this);
            grid.setOrientation(LinearLayout.VERTICAL);
            grid.setPadding(0, dp(12), 0, 0);
            for (int r = 0; r < 2; r++) {
                LinearLayout row = new LinearLayout(this);
                for (int c = 0; c < 3; c++) {
                    int i = r * 3 + c;
                    btn[i] = pill(icText(icons[i], names[i]), i == 0);
                    btn[i].setTextSize(13);
                    btn[i].setPadding(dp(4), 0, dp(4), 0);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
                    lp.setMargins(c == 0 ? 0 : dp(6), 0, 0, dp(6));
                    row.addView(btn[i], lp);
                }
                grid.addView(row);
            }
            box.addView(grid);
            LinearLayout gifts = new LinearLayout(this);
            gifts.setGravity(Gravity.CENTER_VERTICAL);
            gifts.setPadding(0, dp(8), 0, dp(4));
            box.addView(section("Gifts from " + pet.name));
            android.widget.HorizontalScrollView gs = new android.widget.HorizontalScrollView(this);
            gs.addView(gifts);
            box.addView(gs);
            box.addView(label("Tip: add the \"My pet\" widget to your home screen to feed it from there.", t.mute, 12, false));

            Runnable show = () -> {
                PetCare c = new PetCare(this);
                food.setProgress(Math.round(c.hunger));
                fun.setProgress(Math.round(c.happy));
                clean.setProgress(Math.round(c.clean));
                energy.setProgress(Math.round(c.energy));
                status.setText(c.status());
                streak.setText(icText(R.drawable.ic_auto, "Streak " + c.streak));
                meta.setText("Age " + c.ageDays() + " day" + (c.ageDays() == 1 ? "" : "s") + "  ·  " + c.loveLevel() + "  ·  best streak " + c.best);
                btn[5].setText(icText(R.drawable.g_moon, c.asleep ? "Wake up" : "Sleep"));
                int lvl = c.level();
                lvText.setText("Level " + lvl + "  ·  " + c.stageName() + (lvl < 12 ? "  ·  " + Math.max(0, PetCare.xpFor(lvl + 1) - c.xp()) + " to level " + (lvl + 1) : "  ·  max level!"));
                xpBar.setProgress(lvl >= 12 ? 100 : (int) (100f * (c.xp() - PetCare.xpFor(lvl)) / Math.max(1, PetCare.xpFor(lvl + 1) - PetCare.xpFor(lvl))));
                big.dress();
                room.night = c.asleep || java.time.LocalTime.now().getHour() >= 21 || java.time.LocalTime.now().getHour() < 7;
                room.invalidate();
                big.forceSleep = c.asleep;
                big.dirty = c.dirty();
                careSad = c.sad();
                gifts.removeAllViews();
                for (int g = 0; g < PetCare.GIFTS.length; g++) {
                    int n = c.giftCount(g);
                    if (n == 0) continue;
                    TextView gi = label(TextUtils.concat(icon(giftIcon(g), 1.3f), " ×" + n), PetCare.GIFT_COLORS[g], 15, true);
                    gi.setPadding(dp(8), dp(6), dp(8), dp(6));
                    gi.setBackground(round(withAlpha(PetCare.GIFT_COLORS[g], 30), 14));
                    LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-2, -2);
                    gl.setMargins(0, 0, dp(6), 0);
                    gifts.addView(gi, gl);
                }
                if (gifts.getChildCount() == 0) gifts.addView(label("Come back every day for a surprise.", t.mute, 13, false));
                PetWidget.push(this);
            };
            show.run();
            wardrobe.setOnClickListener(v -> showWardrobe(show));
            java.util.function.Function<PetCare, String>[] acts = new java.util.function.Function[]{
                    (java.util.function.Function<PetCare, String>) PetCare::feed,
                    (java.util.function.Function<PetCare, String>) PetCare::play,
                    (java.util.function.Function<PetCare, String>) PetCare::wash,
                    (java.util.function.Function<PetCare, String>) PetCare::cuddle,
                    (java.util.function.Function<PetCare, String>) PetCare::treat,
                    (java.util.function.Function<PetCare, String>) PetCare::sleepToggle};
            for (int i = 0; i < 6; i++) {
                final int k = i;
                btn[i].setOnClickListener(v -> {
                    PetCare c = new PetCare(this);
                    int before = c.streak, lvBefore = c.level();
                    toast(acts[k].apply(c));
                    big.react(new String[]{"feed", "play", "wash", "cuddle", "treat", "sleep"}[k]);
                    if (c.level() > lvBefore) {
                        String un = c.unlocksAt(c.level());
                        handler.postDelayed(() -> {
                            confetti();
                            toast(c.name + " grew to level " + c.level() + "!" + (un.isEmpty() ? "" : " New in the wardrobe: " + un));
                        }, 700);
                    }
                    if (k != 5) big.jumpNs = System.nanoTime();
                    if (k == 0 && c.streak > before) confetti();
                    else if (k == 3) heartBurst(v, 0xFFFF4F6D, false);
                    else if (k != 5) heartBurst(v, k == 2 ? 0xFF64B5F6 : t.acc, false);
                    show.run();
                });
            }
            if (pet.giftWaiting()) handler.postDelayed(() -> showPetGift(show), 500);
        }
        ScrollView sc = new ScrollView(this);
        sc.addView(box);
        dlg[0] = new AlertDialog.Builder(this).setView(sc).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    /** Pick a hat and an outfit; more unlock as your pet levels up. */
    void showWardrobe(Runnable after) {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = cardBox();
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            box.removeAllViews();
            PetCare pc = new PetCare(this);
            box.addView(label(pc.name + "'s wardrobe", t.ink, 20, true));
            box.addView(label("Level " + pc.level() + ". Look after " + pc.name + " every day to level up and unlock more.", t.mute, 13, false));
            FrameLayout pv = new FrameLayout(this);
            pv.addView(new PetView(this, pc.kind), new FrameLayout.LayoutParams(dp(130), dp(130), Gravity.CENTER));
            box.addView(pv, new LinearLayout.LayoutParams(-1, dp(136)));
            for (int part = 0; part < 2; part++) {
                boolean hats = part == 0;
                String[] ids = hats ? PetCare.HATS : PetCare.OUTFITS, names = hats ? PetCare.HAT_NAMES : PetCare.OUTFIT_NAMES;
                int[] lv = hats ? PetCare.HAT_LVL : PetCare.OUTFIT_LVL;
                String cur = hats ? pc.hat() : pc.outfit();
                box.addView(section(hats ? "Hats" : "Outfits"));
                LinearLayout row = null;
                for (int i = 0; i < ids.length; i++) {
                    if (i % 3 == 0) { row = new LinearLayout(this); row.setPadding(0, 0, 0, dp(6)); box.addView(row); }
                    boolean open = lv[i] <= pc.level(), on = ids[i].equals(cur);
                    Button b = pill(open ? names[i] : names[i] + "\nLevel " + lv[i], on);
                    b.setTextSize(12);
                    b.setPadding(dp(2), 0, dp(2), 0);
                    if (!on) b.setBackground(round(withAlpha(t.ink, open ? 18 : 8), 18));
                    if (!open) b.setTextColor(t.mute);
                    final int k = i;
                    b.setOnClickListener(v -> {
                        if (!open) { toast("Unlocks at level " + lv[k]); return; }
                        if (hats) pc.setHat(ids[k]); else pc.setOutfit(ids[k]);
                        PetWidget.push(this);
                        fill[0].run();
                        if (after != null) after.run();
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
                    lp.setMargins(i % 3 == 0 ? 0 : dp(6), 0, 0, 0);
                    row.addView(b, lp);
                }
                for (int i = ids.length % 3; i != 0 && i < 3; i++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            }
        };
        fill[0].run();
        dlg[0] = showCard(box);
    }

    /** The pet's little room: a window, a shelf and every kind of gift it has given you. */
    class RoomView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean night = false;
        RoomView(Context c) { super(c); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0) return;
            float floor = h * 0.72f;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new android.graphics.LinearGradient(0, 0, 0, floor, night ? 0xFF2E2950 : 0xFFFFE9D6, night ? 0xFF1E1A38 : 0xFFFFD8BE, android.graphics.Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, floor, p);
            p.setShader(null);
            p.setColor(night ? 0xFF5A3E2B : 0xFFC08A5A);
            c.drawRect(0, floor, w, h, p);
            p.setColor(night ? 0xFF4A3323 : 0xFFA9744A);
            for (int i = 1; i < 6; i++) c.drawRect(i * w / 6f, floor, i * w / 6f + dp(1), h, p);
            // window
            float wx = w * 0.06f, wy = h * 0.1f, ww = w * 0.24f, wh = h * 0.36f;
            p.setColor(0xFFFFFFFF);
            c.drawRoundRect(wx - dp(3), wy - dp(3), wx + ww + dp(3), wy + wh + dp(3), dp(6), dp(6), p);
            p.setColor(night ? 0xFF101433 : 0xFF8FD3FF);
            c.drawRoundRect(wx, wy, wx + ww, wy + wh, dp(4), dp(4), p);
            p.setColor(night ? 0xFFFFF3B0 : 0xFFFFE066);
            c.drawCircle(wx + ww * 0.7f, wy + wh * 0.32f, wh * 0.16f, p);
            if (night) { p.setColor(0xFF101433); c.drawCircle(wx + ww * 0.62f, wy + wh * 0.27f, wh * 0.14f, p); }
            p.setColor(0xFFFFFFFF);
            c.drawRect(wx + ww / 2f - dp(1), wy, wx + ww / 2f + dp(1), wy + wh, p);
            c.drawRect(wx, wy + wh / 2f - dp(1), wx + ww, wy + wh / 2f + dp(1), p);
            // shelf
            p.setColor(night ? 0xFF6B4A32 : 0xFF8D5B35);
            c.drawRoundRect(w * 0.7f, h * 0.36f, w * 0.97f, h * 0.36f + dp(5), dp(2), dp(2), p);
            // rug
            p.setColor(withAlpha(t.acc, 120));
            c.drawOval(w * 0.3f, floor + (h - floor) * 0.25f, w * 0.7f, h * 0.98f, p);
            // the gifts
            PetCare pc = new PetCare(getContext());
            float[][] spots = {{0.47f, 0.22f}, {0.18f, 0.28f}, {0.09f, 0.82f}, {0.77f, 0.3f}, {0.9f, 0.3f}, {0.9f, 0.84f}, {0.6f, 0.14f}, {0.36f, 0.12f}};
            float sz = Math.min(w, h) * 0.15f;
            for (int g = 0; g < PetCare.GIFTS.length && g < spots.length; g++) {
                if (pc.giftCount(g) == 0) continue;
                android.graphics.drawable.Drawable d = getContext().getDrawable(giftIcon(g));
                if (d == null) continue;
                d = d.mutate();
                d.setTint(PetCare.GIFT_COLORS[g]);
                float cx = w * spots[g][0], cy = h * spots[g][1];
                d.setBounds((int) (cx - sz / 2), (int) (cy - sz / 2), (int) (cx + sz / 2), (int) (cy + sz / 2));
                d.draw(c);
            }
            if (night) { p.setColor(0x33000022); c.drawRect(0, 0, w, h, p); }
        }
    }

    boolean cardLook() { return t != null && t.name.equals("Wild cards"); }

    /** The song's look in this theme, or null for the plain card. i = place in the list (for chess squares). */
    android.graphics.drawable.Drawable songSkin(Song s, int i, boolean cur, boolean small) {
        String lk = look();
        if (lk.equals("cards")) return new PlayCard(s.id, cur, small);
        if (lk.equals("dust") || lk.equals("orbs")) return null;
        return new Skin(lk, s.id, i, cur, small);
    }

    /** Chess squares alternate light and dark like a real board. */
    boolean lightSquare(int i) { int c = grid ? gridCols() : 1; return grid ? ((i % c) + (i / c)) % 2 == 0 : i % 2 == 0; }

    /** Writing that stays readable on the skin. */
    void skinText(Song s, int i, boolean cur, TextView title, TextView artist, TextView heart) {
        String lk = look();
        if (lk.equals("cards")) { cardText(s, cur, title, artist, heart); return; }
        if (!lk.equals("chess")) return;
        boolean light = lightSquare(i), f = favs.contains(s.id);
        title.setTextColor(cur ? (light ? 0xFF7A4E1D : 0xFFFFE08A) : light ? 0xFF2B1D10 : 0xFFFFF6E6);
        artist.setTextColor(light ? 0xFF6E5A44 : 0xFFEADBC4);
        heart.setTextColor(f ? 0xFFD32F2F : light ? 0xFF8B735A : 0xFFE8D7BF);
    }

    /** Song backgrounds for every theme: neon glow, terminal box, pixel frame, frosted glass, chess square… */
    class Skin extends android.graphics.drawable.Drawable {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final String lk;
        final long id;
        final int i;
        final boolean cur, small;
        Skin(String lk, long id, int i, boolean cur, boolean small) { this.lk = lk; this.id = id; this.i = i; this.cur = cur; this.small = small; }

        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            float in = dp(small ? 3 : 4), r = dp(small ? 12 : 18) * corner();
            RectF box = new RectF(b.left + in, b.top + in, b.right - in, b.bottom - in);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setStrokeWidth(dp(1));
            switch (lk) {
                case "matrix": { // terminal box
                    p.setColor(0xE6000000); c.drawRoundRect(box, r, r, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(cur ? 2 : 1)); p.setColor(withAlpha(t.acc, cur ? 255 : 140));
                    c.drawRoundRect(box, r, r, p);
                    p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(t.acc, 160)); p.setTextSize(dp(10)); p.setTypeface(Typeface.MONOSPACE);
                    c.drawText(Long.toBinaryString(Math.abs(id) % 256), box.right - dp(small ? 54 : 58), box.top + dp(13), p);
                    break;
                }
                case "retro": { // double pixel frame with notched corners
                    p.setColor(t.card); c.drawRect(box, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setColor(cur ? t.acc2 : t.acc);
                    c.drawRect(box, p);
                    p.setStrokeWidth(dp(1)); p.setColor(withAlpha(cur ? t.acc : t.acc2, 180));
                    c.drawRect(box.left + dp(6), box.top + dp(6), box.right - dp(6), box.bottom - dp(6), p);
                    p.setStyle(Paint.Style.FILL); p.setColor(t.bg);
                    float k = dp(4);
                    c.drawRect(box.left - dp(2), box.top - dp(2), box.left + k, box.top + k, p);
                    c.drawRect(box.right - k, box.top - dp(2), box.right + dp(2), box.top + k, p);
                    c.drawRect(box.left - dp(2), box.bottom - k, box.left + k, box.bottom + dp(2), p);
                    c.drawRect(box.right - k, box.bottom - k, box.right + dp(2), box.bottom + dp(2), p);
                    break;
                }
                case "synth": case "neon": { // neon tube glow
                    p.setColor(withAlpha(t.card, 220)); c.drawRoundRect(box, r, r, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setShader(new android.graphics.LinearGradient(box.left, box.top, box.right, box.bottom, t.acc, t.acc2, android.graphics.Shader.TileMode.CLAMP));
                    float[] wd = {cur ? 10 : 7, cur ? 5 : 3.5f, 1.6f};
                    int[] al = {cur ? 60 : 30, cur ? 120 : 70, 255};
                    for (int k = 0; k < 3; k++) { p.setStrokeWidth(dp(wd[k])); p.setAlpha(al[k]); c.drawRoundRect(box, r, r, p); }
                    p.setShader(null); p.setAlpha(255);
                    break;
                }
                case "chess": { // a square of the board, with a faint piece
                    boolean light = lightSquare(i);
                    p.setColor(light ? 0xFFEEDDBB : 0xFFB58863); c.drawRoundRect(box, r, r, p);
                    if (cur) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setColor(0xFFF6C344); c.drawRoundRect(box, r, r, p); p.setStyle(Paint.Style.FILL); }
                    p.setColor(light ? 0x33000000 : 0x40FFFFFF);
                    p.setTextSize(dp(small ? 26 : 38)); p.setTextAlign(Paint.Align.RIGHT);
                    c.drawText(ThemeFx.PIECES[(int) (Math.abs(id) % ThemeFx.PIECES.length)], box.right - dp(6), box.top + dp(small ? 28 : 40), p);
                    p.setTextAlign(Paint.Align.LEFT);
                    break;
                }
                case "bubbles": case "snow": { // frosted glass with a shine
                    p.setColor(t.light ? withAlpha(t.acc, 26) : 0x24FFFFFF); c.drawRoundRect(box, r, r, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(cur ? 2 : 1)); p.setColor(cur ? t.acc : (t.light ? withAlpha(t.acc, 70) : 0x55FFFFFF));
                    c.drawRoundRect(box, r, r, p);
                    p.setStyle(Paint.Style.FILL); p.setColor(0x33FFFFFF);
                    c.drawOval(box.left + dp(10), box.top + dp(5), box.left + box.width() * 0.45f, box.top + dp(small ? 11 : 15), p);
                    break;
                }
                case "embers": case "moon": { // warm glow from below
                    p.setColor(t.card); c.drawRoundRect(box, r, r, p);
                    p.setShader(new android.graphics.LinearGradient(0, box.bottom - box.height() * 0.6f, 0, box.bottom, 0x00000000, withAlpha(t.acc, cur ? 150 : 80), android.graphics.Shader.TileMode.CLAMP));
                    c.drawRoundRect(box, r, r, p); p.setShader(null);
                    p.setStyle(Paint.Style.STROKE); p.setColor(withAlpha(t.acc, cur ? 255 : 70)); p.setStrokeWidth(dp(cur ? 2 : 1));
                    c.drawRoundRect(box, r, r, p);
                    break;
                }
                case "petals": case "leaves": { // soft card with a little flower or leaf
                    p.setColor(t.card); c.drawRoundRect(box, r, r, p);
                    if (cur) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(t.acc); c.drawRoundRect(box, r, r, p); p.setStyle(Paint.Style.FILL); }
                    float fx = box.right - dp(small ? 14 : 18), fy = box.top + dp(small ? 14 : 18), pr = dp(small ? 4 : 5.5f);
                    if (lk.equals("petals")) {
                        p.setColor(withAlpha(t.acc, 170));
                        for (int k = 0; k < 5; k++) { double a = k * Math.PI * 2 / 5 + id % 7; c.drawCircle(fx + (float) Math.cos(a) * pr, fy + (float) Math.sin(a) * pr, pr * 0.8f, p); }
                        p.setColor(0xFFFFF176); c.drawCircle(fx, fy, pr * 0.5f, p);
                    } else {
                        p.setColor(withAlpha(t.acc, 190));
                        c.save(); c.rotate(-35, fx, fy); c.drawOval(fx - pr * 1.6f, fy - pr * 0.7f, fx + pr * 1.6f, fy + pr * 0.7f, p); c.restore();
                    }
                    break;
                }
                case "stars": case "aurora": case "sparkle": case "fireflies": { // dark glass with twinkles
                    p.setColor(withAlpha(t.card, 230)); c.drawRoundRect(box, r, r, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(cur ? 2 : 1)); p.setColor(withAlpha(t.acc2, cur ? 255 : 60));
                    c.drawRoundRect(box, r, r, p);
                    p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(t.acc2, 200));
                    twinkle(c, box.right - dp(14), box.top + dp(14), dp(small ? 4 : 5));
                    twinkle(c, box.right - dp(26), box.top + dp(24), dp(small ? 2 : 3));
                    break;
                }
                case "steam": { // café card with a cup ring
                    p.setColor(t.card); c.drawRoundRect(box, r, r, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(withAlpha(t.acc, cur ? 200 : 45));
                    c.drawCircle(box.right - dp(small ? 16 : 22), box.top + dp(small ? 16 : 22), dp(small ? 9 : 13), p);
                    if (cur) { p.setStrokeWidth(dp(2)); c.drawRoundRect(box, r, r, p); }
                    break;
                }
                case "cassette": { // a cassette tape: dark shell, screws, a striped label edge and the two reel holes
                    p.setColor(0xFF2A2420); c.drawRoundRect(box, r, r, p);
                    int[] band = {0xFFFF6B35, 0xFFF7C548, 0xFF2EC4B6};
                    float bh = dp(small ? 3 : 4);
                    for (int k = 0; k < 3; k++) { p.setColor(band[k]); c.drawRect(box.left + r * 0.6f, box.top + dp(6) + k * bh, box.right - r * 0.6f, box.top + dp(6) + (k + 1) * bh, p); }
                    p.setColor(0xFF6B5D52);
                    float sc = dp(2);
                    for (float[] q : new float[][]{{box.left + dp(7), box.top + dp(7)}, {box.right - dp(7), box.top + dp(7)}, {box.left + dp(7), box.bottom - dp(7)}, {box.right - dp(7), box.bottom - dp(7)}})
                        c.drawCircle(q[0], q[1], sc, p);
                    if (!small) {
                        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(0x66F6E7C8);
                        c.drawCircle(box.centerX() - dp(22), box.bottom - dp(12), dp(5), p);
                        c.drawCircle(box.centerX() + dp(22), box.bottom - dp(12), dp(5), p);
                    }
                    if (cur) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(t.acc); c.drawRoundRect(box, r, r, p); }
                    break;
                }
                case "vinyl": { // a record sleeve with the record sliding out of it
                    float rr = box.height() * (small ? 0.42f : 0.36f);
                    float cx = box.right - rr * 0.35f, cy = box.top + (small ? box.height() / 2f : rr + dp(10));
                    p.setColor(0xFF0B0B0B); c.drawCircle(cx, cy, rr, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(0.7f)); p.setColor(0x22FFFFFF);
                    for (float g = rr * 0.45f; g < rr; g += dp(3)) c.drawCircle(cx, cy, g, p);
                    p.setStyle(Paint.Style.FILL); p.setColor(cur ? t.acc2 : t.acc); c.drawCircle(cx, cy, rr * 0.3f, p);
                    p.setColor(0xFF0B0B0B); c.drawCircle(cx, cy, dp(1.5f), p);
                    p.setColor(t.card); c.drawRoundRect(box.left, box.top, box.right - rr * 0.9f, box.bottom, r, r, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1)); p.setColor(0x33FFFFFF);
                    c.drawRoundRect(box.left, box.top, box.right - rr * 0.9f, box.bottom, r, r, p);
                    break;
                }
                case "gameboy": { // a game cartridge: grey, ridges at the top, a cut corner
                    Path cart = new Path();
                    float cut = dp(small ? 8 : 12);
                    cart.moveTo(box.left, box.top); cart.lineTo(box.right - cut, box.top); cart.lineTo(box.right, box.top + cut);
                    cart.lineTo(box.right, box.bottom); cart.lineTo(box.left, box.bottom); cart.close();
                    p.setColor(cur ? 0xFF8BAC0F : 0xFF4A5A3A); c.drawPath(cart, p);
                    p.setColor(0x33000000);
                    for (int k = 0; k < 4; k++) c.drawRect(box.left + dp(10), box.top + dp(4) + k * dp(3), box.right - cut - dp(6), box.top + dp(5) + k * dp(3), p);
                    p.setColor(0xFF0F380F);
                    c.drawRect(box.left + dp(6), box.top + dp(18), box.right - dp(6), box.bottom - dp(6), p);
                    break;
                }
                case "comic": { // a comic panel: thick black frame and a solid shadow
                    p.setColor(0xFF111111);
                    c.drawRoundRect(box.left + dp(4), box.top + dp(4), box.right + dp(2), box.bottom + dp(2), r, r, p);
                    p.setColor(cur ? 0xFFFFF176 : 0xFFFFFFFF); c.drawRoundRect(box.left, box.top, box.right - dp(2), box.bottom - dp(2), r, r, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setColor(0xFF111111);
                    c.drawRoundRect(box.left, box.top, box.right - dp(2), box.bottom - dp(2), r, r, p);
                    break;
                }
                case "rain": { // brushed metal with rivets
                    p.setShader(new android.graphics.LinearGradient(0, box.top, 0, box.bottom, Wrapped.mix(t.card, 0xFFFFFFFF, 0.08f), Wrapped.mix(t.card, 0xFF000000, 0.15f), android.graphics.Shader.TileMode.CLAMP));
                    c.drawRoundRect(box, r, r, p); p.setShader(null);
                    p.setColor(withAlpha(t.ink, 60));
                    float k = dp(7);
                    for (float[] q : new float[][]{{box.left + k, box.top + k}, {box.right - k, box.top + k}, {box.left + k, box.bottom - k}, {box.right - k, box.bottom - k}})
                        c.drawCircle(q[0], q[1], dp(1.8f), p);
                    if (cur) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(t.acc); c.drawRoundRect(box, r, r, p); }
                    break;
                }
                default:
                    p.setColor(t.card); c.drawRoundRect(box, r, r, p);
            }
        }

        void twinkle(Canvas c, float x, float y, float s) {
            Path q = new Path();
            q.moveTo(x, y - s); q.quadTo(x, y, x + s, y); q.quadTo(x, y, x, y + s); q.quadTo(x, y, x - s, y); q.quadTo(x, y, x, y - s);
            c.drawPath(q, p);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Dark writing on the white card face. */
    void cardText(Song s, boolean cur, TextView title, TextView artist, TextView heart) {
        boolean f = favs.contains(s.id);
        title.setTextColor(cur ? 0xFFD32F2F : 0xFF1A1A2E);
        artist.setTextColor(0xFF6B6B80);
        heart.setTextColor(f ? 0xFFE53935 : 0xFF9A9AAE);
    }

    /** A playing card: white face, rank and suit in two corners. The current song gets a gold edge. */
    class PlayCard extends android.graphics.drawable.Drawable {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final String rank, suit;
        final boolean red, cur, small;
        PlayCard(long id, boolean cur, boolean small) {
            int k = (int) Math.abs(id % 52);
            rank = new String[]{"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"}[k % 13];
            suit = ThemeFx.SUITS[k / 13];
            red = k / 13 == 1 || k / 13 == 3;
            this.cur = cur; this.small = small;
        }

        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            float r = dp(small ? 10 : 14), in = dp(small ? 3 : 4);
            RectF box = new RectF(b.left + in, b.top + in, b.right - in, b.bottom - in);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x55000000); // shadow
            c.drawRoundRect(box.left + dp(2), box.top + dp(3), box.right + dp(2), box.bottom + dp(3), r, r, p);
            p.setColor(0xFFFDFBF5);
            c.drawRoundRect(box, r, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(cur ? 3 : 1));
            p.setColor(cur ? 0xFFFFC107 : 0xFFD6D3CC);
            c.drawRoundRect(box, r, r, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(red ? 0xFFE53935 : 0xFF1A1A2E);
            p.setFakeBoldText(true);
            p.setTextAlign(Paint.Align.CENTER);
            if (small) { // list rows: one corner on the right
                p.setTextSize(dp(12));
                c.drawText(rank, box.right - dp(14), box.top + dp(18), p);
                p.setTextSize(dp(11));
                c.drawText(suit, box.right - dp(14), box.top + dp(31), p);
                return;
            }
            float cx = box.left + dp(14);
            p.setTextSize(dp(13));
            c.drawText(rank, cx, box.top + dp(17), p);
            p.setTextSize(dp(11));
            c.drawText(suit, cx + dp(rank.length() > 1 ? 15 : 12), box.top + dp(16), p);
            c.save();
            c.rotate(180, box.centerX(), box.centerY());
            p.setTextSize(dp(13));
            c.drawText(rank, cx, box.top + dp(17), p);
            p.setTextSize(dp(11));
            c.drawText(suit, cx + dp(rank.length() > 1 ? 15 : 12), box.top + dp(16), p);
            c.restore();
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    static int giftIcon(int g) {
        switch (PetCare.GIFTS[g]) {
            case "heart": return R.drawable.n_heart_on;
            case "star": return R.drawable.g_star;
            case "flower": return R.drawable.g_flower;
            case "crown": return R.drawable.g_crown;
            case "gem": return R.drawable.g_gem;
            case "cake": return R.drawable.g_cake;
            case "moon": return R.drawable.g_moon;
            default: return R.drawable.ic_music;
        }
    }

    /** Once a day: your pet did something today and gives you a gift with a little love note. */
    void showPetGift(Runnable after) {
        PetCare pet = new PetCare(this);
        String[] gift = pet.takeGift();
        if (gift == null) return;
        int g = Integer.parseInt(gift[0]);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(22), dp(22), dp(22), dp(16));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(PetCare.GIFT_COLORS[g], 90), t.card});
        bg.setCornerRadius(dp(28));
        box.setBackground(bg);
        TextView today = label("Today " + pet.name + " " + gift[2] + "!", t.ink, 15, false);
        today.setGravity(Gravity.CENTER);
        box.addView(today);
        PetView pv = new PetView(this, pet.kind);
        box.addView(pv, new LinearLayout.LayoutParams(dp(130), dp(130)));
        TextView ic = label(icon(giftIcon(g), 1f), PetCare.GIFT_COLORS[g], 64, false);
        ic.setGravity(Gravity.CENTER);
        box.addView(ic);
        TextView love = label("\"" + gift[1] + "\"", t.ink, 22, true);
        love.setGravity(Gravity.CENTER);
        love.setPadding(0, dp(6), 0, dp(2));
        box.addView(love);
        TextView gave = label(pet.name + " gives you " + PetCare.GIFT_NAMES[g] + ".", t.mute, 14, false);
        gave.setGravity(Gravity.CENTER);
        box.addView(gave);
        Button ok = pill("Thank you!", true);
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, dp(46));
        ol.setMargins(0, dp(16), 0, 0);
        box.addView(ok, ol);
        FrameLayout frame = new FrameLayout(this);
        frame.addView(box, new FrameLayout.LayoutParams(-1, -2));
        AlertDialog d = new AlertDialog.Builder(this).setView(frame).create();
        ok.setOnClickListener(v -> d.dismiss());
        d.setOnDismissListener(x -> { if (after != null) after.run(); PetWidget.push(this); });
        d.show();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        pv.jumpNs = System.nanoTime();
        // the gift bounces
        ValueAnimator bob = ValueAnimator.ofFloat(0f, 1f);
        bob.setDuration(900);
        bob.setRepeatCount(ValueAnimator.INFINITE);
        bob.setRepeatMode(ValueAnimator.REVERSE);
        bob.addUpdateListener(x -> { float f = (float) x.getAnimatedValue(); ic.setTranslationY(-dp(8) * f); ic.setScaleX(1f + 0.08f * f); ic.setScaleY(1f + 0.08f * f); });
        bob.start();
        d.setOnDismissListener(x -> { bob.cancel(); if (after != null) after.run(); PetWidget.push(this); });
        handler.postDelayed(this::confetti, 250);
    }

    android.widget.ProgressBar careBar(LinearLayout box, String name, float value, int color) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, 0);
        row.addView(label(name, t.mute, 13, false), new LinearLayout.LayoutParams(dp(58), -2));
        android.widget.ProgressBar bar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(Math.round(value));
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(color));
        row.addView(bar, new LinearLayout.LayoutParams(0, dp(12), 1f));
        box.addView(row);
        return bar;
    }


    // ---------- Chess: online with a friend, against the computer, or two people on this phone ----------
    static volatile boolean chessLive = false;   // the app is open and listening to the online game
    boolean appVisible = false, chessScreenOn = false;
    ChessNet chessNet;
    ChessStore chessStore;
    LinearLayout chessArea;
    TextView chessScore;
    Runnable chessRedraw;
    Chess localBoard;
    boolean vsComputer = false, computerThinking = false;
    /** Tournament opponent playing now (-1 = normal game against the computer). */
    int tourOpp = -1;
    boolean tourDone = false;
    /** Who gave up in a game on this phone ("" = nobody). */
    String localResign = "";
    TextView tourSay;

    // name, short intro, search depth, randomness, colour, then lines: start | their move | they take | you take | they check | you check | they win | you win
    static final String[][] TOUR = {
            {"Pawn Pete", "Just happy to be here", "0", "220", "#8BC34A",
                    "Hi! I only learned the rules yesterday.", "Is this how the horsey moves?|I'll just put this here.|Ooh, shiny square!",
                    "Oops, did I take that? Sorry!", "Aww, I liked that one.", "Check! Wait, is that good?", "Eek! My king!",
                    "I won?! I need to sit down.", "Good game! You're really good."},
            {"Rookie Rita", "Plays fast, thinks later", "0", "70", "#FF9800",
                    "Let's go! I play fast, so keep up.", "Speed chess, baby!|No time to think!|Boom, moved.",
                    "Yoink!", "Hey, that was mine!", "Check! Too fast for you?", "Okay okay, slowing down…",
                    "Speed wins again!", "Fine, you were faster in the brain."},
            {"Bishop Bo", "Loves the long diagonals", "1", "40", "#2196F3",
                    "Diagonals are the true path. Let us begin.", "A fine diagonal.|Patience is a bishop's best friend.|Hmm, yes.",
                    "A clean capture, as the diagonals intended.", "You have wounded my diagonals.", "Check, my friend.", "A most rude check.",
                    "The diagonals never lie.", "Well played. Very well played."},
            {"Knight Nadia", "Tricky jumps and forks", "1", "14", "#9C27B0",
                    "I hope you like surprises.", "Jump!|Did you see that coming?|Fork incoming… maybe.",
                    "Forked and taken!", "Grr, you spotted it.", "Check! Surprise!", "Ooh, sneaky.",
                    "Surprise! That's checkmate.", "You saw every trick. Respect."},
            {"Grandmaster Greta", "A tournament champion", "1", "3", "#E53935",
                    "I have won forty tournaments. Let us see your best.", "As expected.|Textbook.|You will find this move annoying.",
                    "Material is material.", "Interesting. You may be dangerous.", "Check.", "Hm. Well calculated.",
                    "Checkmate. Study endgames, young one.", "Remarkable. You are ready for the final boss."},
            {"Zorg the witty alien", "Final boss from planet Plinth", "2", "0", "#00E676",
                    "Greetings, Earthling. On my planet we play this in eleven dimensions. This will be cute.",
                    "I have calculated 14 million futures. In most of them you trip over your own pawn.|Your king looks nervous. Is that normal for your species?|Bold move. Wrong, but bold.|My spaceship's autopilot plays better. It's a toaster.|I'd explain my plan, but your brain only has the one moon.|Beep boop. That's alien for 'oh no'. For you.",
                    "Delicious. Tastes like pawn.|Into the tractor beam it goes!", "Hey! I was using that!|Fine. I have more at home. On Neptune.",
                    "Check! Your king should phone home.", "Rude. I'm telling the mothership.",
                    "Checkmate! Take me to your leader. I'll beat them too.", "Impossible! I must report this to the galaxy. You are the champion of Earth!"},
    };

    String tourLine(int opp, int k) {
        String[] opts = TOUR[opp][5 + k].split("\\|");
        return opts[random.nextInt(opts.length)];
    }

    void tourSay(String text) {
        if (tourSay == null || tourOpp < 0) return;
        tourSay.setText(text);
        if (fx()) { tourSay.setAlpha(0f); tourSay.animate().alpha(1f).setDuration(250).start(); }
    }

    /** The tournament ladder: beat each player in turn; Zorg is the final boss. */
    void showTournament() {
        chessArea.removeAllViews();
        chessRedraw = null;
        int round = prefs.getInt("tour_round", 0), cups = prefs.getInt("tour_cups", 0);
        chessArea.addView(label("Chess tournament", t.ink, 22, true));
        TextView sub = label("Beat each player to go up a round. The last one is from another planet." + (cups > 0 ? "  Trophies: " + cups : ""), t.mute, 13, false);
        sub.setPadding(0, dp(2), 0, dp(10));
        chessArea.addView(sub);
        for (int i = 0; i < TOUR.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            boolean beaten = i < round, next = i == round, locked = i > round;
            row.setBackground(round(next ? withAlpha(t.acc, 60) : withAlpha(t.ink, 14), 16));
            OpponentView av = new OpponentView(this, i);
            row.addView(av, new LinearLayout.LayoutParams(dp(44), dp(44)));
            LinearLayout tx = new LinearLayout(this);
            tx.setOrientation(LinearLayout.VERTICAL);
            tx.setPadding(dp(12), 0, 0, 0);
            tx.addView(label("Round " + (i + 1) + ":  " + (locked ? "???" : TOUR[i][0]), locked ? t.mute : t.ink, 15, true));
            tx.addView(label(beaten ? "Beaten" : locked ? "Win the round before to find out" : TOUR[i][1], beaten ? t.acc : t.mute, 12, false));
            row.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
            if (beaten) row.addView(label(ic(R.drawable.ic_check), t.acc, 20, true));
            if (locked) av.setAlpha(0.3f);
            final int k = i;
            if (next) { row.setOnClickListener(v -> startTourGame(k)); bounce(row); }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, 0, 0, dp(8));
            chessArea.addView(row, lp);
        }
        Button play = pill(round < TOUR.length ? "Play round " + (round + 1) : "Start a new tournament", true);
        Button back = pill("Back", false);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, dp(48));
        pl.setMargins(0, dp(6), 0, dp(8));
        chessArea.addView(play, pl);
        chessArea.addView(back, new LinearLayout.LayoutParams(-1, dp(44)));
        play.setOnClickListener(v -> {
            if (round >= TOUR.length) { prefs.edit().putInt("tour_round", 0).apply(); showTournament(); }
            else startTourGame(round);
        });
        back.setOnClickListener(v -> showChessMenu());
    }

    void startTourGame(int opp) {
        tourOpp = opp;
        tourDone = false;
        localResign = "";
        localBoard = new Chess();
        vsComputer = true;
        showChessBoard(false);
        tourSay(TOUR[opp][5]);
    }

    /** Win, lose or draw in the tournament. */
    void tourResult(String r2, boolean whiteWon) {
        if (tourOpp < 0 || tourDone) return;
        tourDone = true;
        final int opp = tourOpp;
        if (r2.equals("checkmate") && whiteWon) {
            tourSay(TOUR[opp][12]);
            int round = prefs.getInt("tour_round", 0);
            if (opp == round) {
                if (opp == TOUR.length - 1) {
                    prefs.edit().putInt("tour_round", TOUR.length).putInt("tour_cups", prefs.getInt("tour_cups", 0) + 1).apply();
                    handler.postDelayed(() -> { confetti(); toast("You won the tournament! Trophy earned"); }, 600);
                } else {
                    prefs.edit().putInt("tour_round", round + 1).apply();
                    toast("Round " + (opp + 1) + " won! Next: round " + (opp + 2));
                }
            }
        } else if (r2.equals("checkmate")) tourSay(TOUR[opp][11]);
        else tourSay("A draw! Play the round again to go through.");
    }

    /** A little picture of each opponent; Zorg is a green alien with big eyes. */
    class OpponentView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int who;
        float tt = 0;
        ValueAnimator va;
        OpponentView(Context c, int who) { super(c); this.who = who; }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (!fx()) return;
            va = ValueAnimator.ofFloat(0, 1);
            va.setDuration(2000);
            va.setRepeatCount(ValueAnimator.INFINITE);
            va.addUpdateListener(x -> { tt = (float) x.getAnimatedValue(); invalidate(); });
            va.start();
        }

        @Override protected void onDetachedFromWindow() { if (va != null) va.cancel(); super.onDetachedFromWindow(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), u = Math.min(w, h) / 100f;
            float bob = (float) Math.sin(tt * Math.PI * 2) * 3 * u;
            int col = Color.parseColor(TOUR[who][4]);
            c.save();
            c.translate((w - 100 * u) / 2, (h - 100 * u) / 2 + bob);
            if (who == TOUR.length - 1) {
                p.setColor(col);
                p.setStrokeWidth(3 * u);
                c.drawLine(38 * u, 22 * u, 28 * u, 6 * u, p);
                c.drawLine(62 * u, 22 * u, 72 * u, 6 * u, p);
                c.drawCircle(28 * u, 6 * u, 5 * u, p);
                c.drawCircle(72 * u, 6 * u, 5 * u, p);
                c.drawOval(18 * u, 16 * u, 82 * u, 96 * u, p);
                p.setColor(0xFF111111);
                c.save(); c.rotate(20, 36 * u, 50 * u); c.drawOval(24 * u, 40 * u, 46 * u, 62 * u, p); c.restore();
                c.save(); c.rotate(-20, 64 * u, 50 * u); c.drawOval(54 * u, 40 * u, 76 * u, 62 * u, p); c.restore();
                p.setColor(0xCCFFFFFF);
                c.drawCircle(33 * u, 47 * u, 3 * u, p);
                c.drawCircle(61 * u, 47 * u, 3 * u, p);
                p.setColor(0xFF111111);
                p.setStyle(Paint.Style.STROKE);
                c.drawArc(40 * u, 66 * u, 60 * u, 80 * u, 20, 140, false, p); // smirk
                p.setStyle(Paint.Style.FILL);
            } else {
                p.setColor(col);
                c.drawCircle(50 * u, 50 * u, 46 * u, p);
                p.setColor(0xFFFFFFFF);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(48 * u);
                p.setFakeBoldText(true);
                String[] parts = TOUR[who][0].split(" ");
                String ini = parts[0].substring(0, 1) + (parts.length > 1 ? parts[1].substring(0, 1) : "");
                c.drawText(ini, 50 * u, 66 * u, p);
            }
            c.restore();
        }
    }

    ChessStore chessStore() { if (chessStore == null) chessStore = new ChessStore(this); return chessStore; }

    void startChessNet() {
        ChessStore st = chessStore();
        if (!st.active() || chessNet != null) return;
        chessNet = new ChessNet(st.code(), new ChessNet.Listener() {
            @Override public void onMessage(JSONObject msg) {
                if (msg.optString("t").equals("move") || msg.optString("t").equals("resign") || msg.optString("t").startsWith("h")) {
                    String t0 = msg.optString("t");
                    boolean mine = msg.optString("from").equals(st.me());
                    if (t0.equals("hello") && !mine && st.white()) sendChess("hi", null);
                }
                String say = st.handle(msg);
                if (say != null) {
                    int ply = st.moves().size();
                    if (appVisible && chessScreenOn) toast(say);
                    else if (ply > st.notified() || !msg.optString("t").equals("move")) { st.setNotified(ply); ChessStore.notify(MainActivity.this, say); }
                    if (!st.result().isEmpty()) ChessStore.schedule(MainActivity.this, false);
                }
                if (chessRedraw != null) chessRedraw.run();
            }
            @Override public void onLink(boolean up) {
                chessLinkUp = up;
                if (chessRedraw != null) chessRedraw.run();
            }
        });
        chessNet.start();
        chessLive = appVisible;
    }

    boolean chessLinkUp = false;

    void stopChessNet() {
        if (chessNet != null) { chessNet.stop(); chessNet = null; }
        chessLive = false;
    }

    void sendChess(String type, String move) {
        if (chessNet == null) return;
        try {
            JSONObject o = new JSONObject();
            o.put("t", type);
            o.put("from", chessStore().me());
            if (move != null) { o.put("m", move); o.put("n", chessStore().moves().size() - 1); }
            chessNet.send(o);
        } catch (Exception ignored) { }
    }

    void askNotifyPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 5);
    }

    void chessGame(LinearLayout box, TextView scoreView) {
        chessArea = new LinearLayout(this);
        chessArea.setOrientation(LinearLayout.VERTICAL);
        // scrolls when the tournament list or the menu is taller than the screen
        chessScroll = new ScrollView(this);
        chessScroll.setFillViewport(true);
        chessScroll.addView(chessArea);
        box.addView(chessScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        chessScore = scoreView;
        chessScreenOn = true;
        gameCleanup = () -> { chessScreenOn = false; chessRedraw = null; };
        if (localBoard != null) showChessBoard(false); else if (chessStore().active()) showChessBoard(true); else showChessMenu();
    }

    ScrollView chessScroll;

    // ---------- swipe left / right to move between the tabs ----------
    float swX, swY;
    long swT;
    boolean swOk;

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        try {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                swX = e.getRawX(); swY = e.getRawY(); swT = e.getEventTime();
                swOk = content != null && !npOpen && mode != GAME && !reorder && inside(content, swX, swY) && !onScroller(content, swX, swY);
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP && swOk) {
                swOk = false;
                float dx = e.getRawX() - swX, dy = e.getRawY() - swY;
                long dt = e.getEventTime() - swT;
                if (Math.abs(dx) > dp(90) && Math.abs(dx) > Math.abs(dy) * 2 && dt < 600) swipeTab(dx < 0 ? 1 : -1);
            }
        } catch (Exception ignored) { }
        return super.dispatchTouchEvent(e);
    }

    static boolean inside(View v, float x, float y) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return x >= at[0] && x < at[0] + v.getWidth() && y >= at[1] && y < at[1] + v.getHeight();
    }

    /** Rows that scroll sideways (and sliders) keep their own swipes. */
    static boolean onScroller(View v, float x, float y) {
        if (v.getVisibility() != View.VISIBLE || !inside(v, x, y)) return false;
        if (v instanceof android.widget.HorizontalScrollView || v instanceof SeekBar) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (onScroller(g.getChildAt(i), x, y)) return true;
        }
        return false;
    }

    void swipeTab(int dir) {
        int cur = mode == ALBUM ? ALBUMS : (mode == RECENT || mode == ADDED) ? SONGS : mode == CONVERT ? 3 : mode;
        if (cur < 0 || cur > 3) return;
        int next = cur + dir;
        if (next < 0) return;
        if (next == GAMES) { if (dir > 0) showConvert(null, false); return; } // after Favorites comes Convert
        if (next > GAMES) return;
        setMode(next);
    }

    /** Shrinks the board so the whole thing, buttons included, fits on the screen without scrolling. */
    void fitBoard(ChessView board) {
        chessArea.post(() -> {
            if (chessScroll == null || board.getParent() == null) return;
            int used = chessArea.getPaddingTop() + chessArea.getPaddingBottom();
            for (int k = 0; k < chessArea.getChildCount(); k++) {
                View ch = chessArea.getChildAt(k);
                if (ch == board || ch.getVisibility() == View.GONE) continue;
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) ch.getLayoutParams();
                used += ch.getHeight() + lp.topMargin + lp.bottomMargin;
            }
            int avail = chessScroll.getHeight() - used - dp(4);
            int side = Math.max(dp(220), Math.min(chessArea.getWidth(), avail));
            if (side != board.maxSide) { board.maxSide = side; board.requestLayout(); }
            chessScroll.scrollTo(0, 0);
        });
    }

    void showChessMenu() {
        chessArea.removeAllViews();
        chessRedraw = null;
        chessScore.setText("");
        chessArea.addView(label("Chess", t.ink, 22, true));
        TextView sub = label("Play a friend on another phone: one makes a game and shares the code, the other joins with it. "
                + "It works on any WiFi or mobile data.", t.mute, 13, false);
        sub.setPadding(0, dp(2), 0, dp(12));
        chessArea.addView(sub);
        Button create = pill(icText(R.drawable.ic_chess, "Create an online game"), true);
        Button join = pill(icText(R.drawable.ic_link, "Join with a code"), false);
        Button tour = pill(icText(R.drawable.ic_auto, "Tournament"), false);
        Button cpu = pill(icText(R.drawable.ic_games, "Play the computer"), false);
        Button here = pill(icText(R.drawable.ic_person, "Two players on this phone"), false);
        tour.setOnClickListener(v -> showTournament());
        for (Button b0 : new Button[]{create, join, tour, cpu, here}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
            lp.setMargins(0, 0, 0, dp(10));
            chessArea.addView(b0, lp);
        }
        create.setOnClickListener(v -> {
            askNotifyPermission();
            stopChessNet();
            chessStore().start(ChessNet.newCode(), true);
            startChessNet();
            ChessStore.schedule(this, true);
            showChessBoard(true);
        });
        join.setOnClickListener(v -> {
            EditText in = new EditText(this);
            in.setSingleLine(true);
            in.setHint("Code, like K7TQ2M");
            in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            FrameLayout fb = new FrameLayout(this);
            fb.setPadding(dp(20), dp(8), dp(20), 0);
            fb.addView(in);
            dialog().setTitle("Join a game").setView(fb)
                    .setPositiveButton("Join", (d, w) -> {
                        String code = in.getText().toString().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
                        if (code.length() != 6) { toast("The code has 6 letters and numbers"); return; }
                        askNotifyPermission();
                        stopChessNet();
                        chessStore().start(code, false);
                        startChessNet();
                        sendChess("hello", null);
                        ChessStore.schedule(this, true);
                        showChessBoard(true);
                    })
                    .setNegativeButton("Cancel", null).show();
        });
        cpu.setOnClickListener(v -> { tourOpp = -1; localResign = ""; localBoard = new Chess(); vsComputer = true; showChessBoard(false); });
        here.setOnClickListener(v -> { tourOpp = -1; localResign = ""; localBoard = new Chess(); vsComputer = false; showChessBoard(false); });
    }

    void showChessBoard(boolean online) {
        chessArea.removeAllViews();
        ChessStore st = chessStore();
        if (online) startChessNet();
        final boolean flip = online && !st.white();

        LinearLayout info = new LinearLayout(this);
        info.setGravity(Gravity.CENTER_VERTICAL);
        final boolean tour = !online && vsComputer && tourOpp >= 0;
        if (tour) {
            OpponentView ov = new OpponentView(this, tourOpp);
            info.addView(ov, new LinearLayout.LayoutParams(dp(40), dp(40)));
        }
        TextView codeL = label(online ? "Game code: " + st.code() : tour ? "  Round " + (tourOpp + 1) + ": you vs " + TOUR[tourOpp][0]
                : vsComputer ? "You (White) vs computer" : "Two players", t.ink, 16, true);
        info.addView(codeL, new LinearLayout.LayoutParams(0, -2, 1f));
        if (online) {
            Button share = pill(icText(R.drawable.ic_link, "Share code"), false);
            share.setOnClickListener(v -> {
                Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                        "Play chess with me in My Music! Open Games → Chess → Join with a code, and type: " + st.code());
                try { startActivity(Intent.createChooser(i, "Send the code")); } catch (Exception ignored) { }
            });
            info.addView(share);
        }
        chessArea.addView(info);
        tourSay = null;
        if (tour) {
            tourSay = label("", t.ink, 13, false);
            tourSay.setLines(3); // same height whatever they say, so the board doesn't jump
            tourSay.setEllipsize(TextUtils.TruncateAt.END);
            tourSay.setGravity(Gravity.CENTER_VERTICAL);
            tourSay.setPadding(dp(14), dp(8), dp(14), dp(8));
            tourSay.setBackground(round(withAlpha(Color.parseColor(TOUR[tourOpp][4]), 50), 14));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
            tl.setMargins(0, dp(8), 0, 0);
            chessArea.addView(tourSay, tl);
        }
        TextView status = label("", t.acc, 15, true);
        status.setPadding(0, dp(8), 0, dp(8));
        chessArea.addView(status);

        ChessView board = new ChessView(this);
        board.flip = flip;
        LinearLayout.LayoutParams boardLp = new LinearLayout.LayoutParams(-2, -2);
        boardLp.gravity = Gravity.CENTER_HORIZONTAL;
        chessArea.addView(board, boardLp);

        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(12), 0, 0);
        Button a = pill(online ? "Resign" : "New game", false), b0 = pill(online ? "Leave game" : "Menu", false);
        btns.addView(a, new LinearLayout.LayoutParams(0, dp(44), 1f));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, dp(44), 1f);
        bl.setMargins(dp(8), 0, 0, 0);
        btns.addView(b0, bl);
        chessArea.addView(btns);

        chessRedraw = () -> {
            Chess g = online ? st.board() : localBoard;
            if (g == null) return;
            board.set(g);
            String res = online ? st.result() : "";
            String r2 = g.result();
            boolean myTurn = online ? (g.white == st.white()) : !(vsComputer && !g.white);
            board.canMove = res.isEmpty() && r2.isEmpty() && localResign.isEmpty() && myTurn && !computerThinking && (!online || st.joined() || g.ply > 0);
            String s;
            if (online && !st.joined() && g.ply == 0) s = st.white() ? "Waiting for your friend to join with code " + st.code() : "Joining…";
            else if (res.equals("won")) s = "You win!";
            else if (res.equals("lost")) s = r2.equals("checkmate") ? "Checkmate. You lost this one." : "You resigned.";
            else if (res.equals("draw") || r2.equals("stalemate") || r2.equals("draw50") || r2.equals("material")) s = "It's a draw.";
            else if (r2.equals("checkmate")) {
                boolean whiteWon = !g.white;
                s = online ? (whiteWon == st.white() ? "Checkmate! You win!" : "Checkmate. You lost this one.")
                        : tour ? (whiteWon ? "Checkmate! You beat " + TOUR[tourOpp][0] + "!" : "Checkmate. " + TOUR[tourOpp][0] + " wins.")
                        : vsComputer ? (whiteWon ? "Checkmate! You beat the computer!" : "Checkmate. The computer wins.")
                        : (whiteWon ? "Checkmate! White wins." : "Checkmate! Black wins.");
                if (online && whiteWon == st.white() && st.result().isEmpty()) { st.setResult("won"); ChessStore.schedule(this, false); }
            }
            else if (online) s = (myTurn ? "Your move" : "Waiting for your friend's move…") + (g.inCheck() && myTurn ? "  ·  Check!" : "");
            else if (vsComputer) s = computerThinking ? (tour ? TOUR[tourOpp][0] + " is thinking…" : "The computer is thinking…") : "Your move" + (g.inCheck() ? "  ·  Check!" : "");
            else s = (g.white ? "White" : "Black") + " to move" + (g.inCheck() ? "  ·  Check!" : "");
            if (!online && !localResign.isEmpty())
                s = vsComputer ? "You resigned. " + (tour ? TOUR[tourOpp][0] : "The computer") + " wins." : localResign + " resigned. " + (localResign.equals("White") ? "Black" : "White") + " wins.";
            if (online && !chessLinkUp) s += "  (connecting…)";
            if (tour && !r2.isEmpty()) tourResult(r2, !g.white);
            status.setText(s);
            chessScore.setText(online ? (st.white() ? "You: White" : "You: Black") : "");
            a.setText(res.isEmpty() && r2.isEmpty() && localResign.isEmpty() && (online || g.ply > 0) ? "Resign" : "New game");
        };
        board.onMove = m -> {
            if (online) {
                List<String> mv = st.moves();
                Chess before = st.board();
                before.apply(m);
                mv.add(m.uci());
                st.saveMoves(mv);
                sendChess("move", m.uci());
                if (!before.result().isEmpty()) { if (before.result().equals("checkmate")) st.setResult("won"); else st.setResult("draw"); ChessStore.schedule(this, false); confetti(); }
            } else {
                if (tour && localBoard.result().isEmpty()) {
                    boolean took = localBoard.b[m.to] != 0;
                    Chess after = localBoard.copy(); after.apply(m);
                    if (after.result().isEmpty()) {
                        if (after.inCheck()) tourSay(tourLine(tourOpp, 5));
                        else if (took) tourSay(tourLine(tourOpp, 3));
                    }
                }
                localBoard.apply(m);
                if (localBoard.result().equals("checkmate") && (!vsComputer || !localBoard.white)) confetti();
                if (vsComputer && localBoard.result().isEmpty() && !localBoard.white) computerMove();
            }
            chessRedraw.run();
        };
        a.setOnClickListener(v -> {
            if (!online) {
                Chess g = localBoard;
                boolean over = g == null || !g.result().isEmpty() || !localResign.isEmpty() || g.ply == 0;
                if (over) { // reset the board
                    if (tour) { startTourGame(tourOpp); return; }
                    localResign = ""; localBoard = new Chess(); computerThinking = false; chessRedraw.run(); return;
                }
                String who = vsComputer ? "You" : (g.white ? "White" : "Black");
                dialog().setTitle("Resign?").setMessage(vsComputer ? (tour ? TOUR[tourOpp][0] : "The computer") + " wins this game." : who + " gives up this game.")
                        .setPositiveButton("Resign", (d, w) -> {
                            localResign = vsComputer ? "You" : who;
                            computerThinking = false;
                            if (tour) { tourDone = true; tourSay(TOUR[tourOpp][11]); }
                            chessRedraw.run();
                        })
                        .setNegativeButton("Keep playing", null).show();
                return;
            }
            if (!st.result().isEmpty() || !st.board().result().isEmpty()) { st.clear(); stopChessNet(); ChessStore.schedule(this, false); showChessMenu(); return; }
            dialog().setTitle("Resign?").setMessage("Your friend wins this game.")
                    .setPositiveButton("Resign", (d, w) -> { sendChess("resign", null); st.setResult("lost"); ChessStore.schedule(this, false); chessRedraw.run(); })
                    .setNegativeButton("Keep playing", null).show();
        });
        b0.setOnClickListener(v -> {
            if (!online && tour) { localBoard = null; tourOpp = -1; showTournament(); return; }
            if (!online) { localBoard = null; showChessMenu(); return; }
            dialog().setTitle("Leave this game?").setMessage("You won't be able to come back to it.")
                    .setPositiveButton("Leave", (d, w) -> { st.clear(); stopChessNet(); ChessStore.schedule(this, false); showChessMenu(); })
                    .setNegativeButton("Stay", null).show();
        });
        chessRedraw.run();
        fitBoard(board);
    }

    /** The computer looks a couple of moves ahead and plays one of its best moves. */
    void computerMove() {
        computerThinking = true;
        final Chess g = localBoard.copy();
        final int opp = tourOpp;
        final int depth = opp >= 0 ? Integer.parseInt(TOUR[opp][2]) : 1, noise = opp >= 0 ? Integer.parseInt(TOUR[opp][3]) + 1 : 12;
        pool.execute(() -> {
            List<Chess.Move> moves = g.legal();
            List<Chess.Move> best = new ArrayList<>();
            int bestV = Integer.MIN_VALUE;
            for (Chess.Move m : moves) {
                Chess n = g.copy(); n.apply(m);
                int v = -ChessCoach.search(n, depth, -1000000, 1000000) + random.nextInt(noise);
                if (v > bestV + 0) { bestV = v; best.clear(); best.add(m); } else if (v == bestV) best.add(m);
            }
            final Chess.Move pick = best.isEmpty() ? null : best.get(random.nextInt(best.size()));
            handler.postDelayed(() -> {
                computerThinking = false;
                if (pick != null && localBoard != null && localBoard.ply == g.ply && localResign.isEmpty()) {
                    boolean took = localBoard.b[pick.to] != 0;
                    localBoard.apply(pick);
                    if (opp >= 0 && opp == tourOpp && localBoard.result().isEmpty()) {
                        if (localBoard.inCheck()) tourSay(tourLine(opp, 4));
                        else if (took) tourSay(tourLine(opp, 2));
                        else if (random.nextInt(100) < (opp == TOUR.length - 1 ? 55 : 30)) tourSay(tourLine(opp, 1));
                    }
                }
                if (chessRedraw != null) chessRedraw.run();
            }, 450);
        });
    }

    /** The chess board: tap a piece, then where it goes. Pieces slide when they move. */
    class ChessView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Chess g;
        boolean flip = false, canMove = false;
        int sel = -1, animFrom = -1, animTo = -1, shownPly = -1;
        float anim = 1f;
        List<Chess.Move> targets = new ArrayList<>();
        java.util.function.Consumer<Chess.Move> onMove;

        ChessView(Context c) { super(c); }

        void set(Chess game) {
            boolean newMove = g != null && game.ply != shownPly && game.lastFrom >= 0;
            g = game;
            if (newMove && fx()) {
                animFrom = game.lastFrom; animTo = game.lastTo;
                ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
                va.setDuration(220);
                va.setInterpolator(new android.view.animation.DecelerateInterpolator());
                va.addUpdateListener(x -> { anim = (float) x.getAnimatedValue(); invalidate(); });
                va.start();
            }
            shownPly = game.ply;
            sel = -1; targets.clear();
            invalidate();
        }

        int maxSide = Integer.MAX_VALUE;

        @Override protected void onMeasure(int w, int h) {
            int size = Math.min(MeasureSpec.getSize(w), maxSide);
            setMeasuredDimension(size, size);
        }

        float cx(int sq, float cell) { int f = sq % 8; return (flip ? 7 - f : f) * cell; }
        float cy(int sq, float cell) { int r = sq / 8; return (flip ? r : 7 - r) * cell; }

        @Override protected void onDraw(Canvas c) {
            if (g == null) return;
            float cell = getWidth() / 8f;
            int light = blend(0xFFF3E7D3, t.acc, 0.10f), dark = blend(0xFFB58863, t.acc, 0.30f);
            for (int s = 0; s < 64; s++) {
                boolean isLight = (s / 8 + s % 8) % 2 == 1;
                p.setStyle(Paint.Style.FILL);
                p.setColor(isLight ? light : dark);
                float x = cx(s, cell), y = cy(s, cell);
                c.drawRect(x, y, x + cell, y + cell, p);
                if (s == g.lastFrom || s == g.lastTo) { p.setColor(0x66FFE066); c.drawRect(x, y, x + cell, y + cell, p); }
                if (s == sel) { p.setColor(withAlpha(t.acc, 140)); c.drawRect(x, y, x + cell, y + cell, p); }
            }
            // king in check glows red
            if (g.inCheck()) {
                int k = g.king(g.white);
                float x = cx(k, cell) + cell / 2, y = cy(k, cell) + cell / 2;
                p.setShader(new android.graphics.RadialGradient(x, y, cell * 0.6f, 0xCCFF1744, 0x00FF1744, android.graphics.Shader.TileMode.CLAMP));
                c.drawCircle(x, y, cell * 0.6f, p);
                p.setShader(null);
            }
            // coordinates
            p.setTextSize(cell * 0.18f);
            p.setTextAlign(Paint.Align.LEFT);
            for (int i = 0; i < 8; i++) {
                int f = flip ? 7 - i : i, r = flip ? i : 7 - i;
                p.setColor(withAlpha(Color.BLACK, 110));
                c.drawText(String.valueOf((char) ('a' + f)), i * cell + cell * 0.06f, 8 * cell - cell * 0.06f, p);
                c.drawText(String.valueOf((char) ('1' + r)), cell * 0.04f, i * cell + cell * 0.2f, p);
            }
            // pieces
            for (int s = 0; s < 64; s++) {
                if (g.b[s] == 0) continue;
                float x = cx(s, cell), y = cy(s, cell);
                if (s == animTo && anim < 1f) {
                    x = cx(animFrom, cell) + (x - cx(animFrom, cell)) * anim;
                    y = cy(animFrom, cell) + (y - cy(animFrom, cell)) * anim;
                }
                drawPiece(c, g.b[s], x, y, cell);
            }
            // where the selected piece can go
            for (Chess.Move m : targets) {
                float x = cx(m.to, cell) + cell / 2, y = cy(m.to, cell) + cell / 2;
                p.setStyle(g.b[m.to] != 0 ? Paint.Style.STROKE : Paint.Style.FILL);
                p.setStrokeWidth(cell * 0.08f);
                p.setColor(withAlpha(Color.BLACK, 80));
                c.drawCircle(x, y, g.b[m.to] != 0 ? cell * 0.42f : cell * 0.15f, p);
            }
        }

        void drawPiece(Canvas c, int pc, float x, float y, float cell) {
            String glyph = String.valueOf("♟♞♝♜♛♚".charAt(Math.abs(pc) - 1)) + "︎";
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(cell * 0.82f);
            p.setTypeface(Typeface.DEFAULT);
            Paint.FontMetrics fm = p.getFontMetrics();
            float ty = y + cell / 2 - (fm.ascent + fm.descent) / 2;
            boolean w = pc > 0;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(cell * 0.07f);
            p.setColor(w ? 0xFF1E1E24 : 0xFFE8E8EE);
            c.drawText(glyph, x + cell / 2, ty, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(w ? Color.WHITE : 0xFF1E1E24);
            c.drawText(glyph, x + cell / 2, ty, p);
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) return true;
            if (e.getActionMasked() != android.view.MotionEvent.ACTION_UP || g == null) return true;
            if (!canMove) { invalidate(); return true; }
            float cell = getWidth() / 8f;
            int col = (int) (e.getX() / cell), row = (int) (e.getY() / cell);
            if (col < 0 || col > 7 || row < 0 || row > 7) return true;
            int f = flip ? 7 - col : col, r = flip ? row : 7 - row, s = r * 8 + f;
            if (sel >= 0) {
                List<Chess.Move> options = new ArrayList<>();
                for (Chess.Move m : targets) if (m.to == s) options.add(m);
                if (!options.isEmpty()) {
                    if (options.size() == 1) { onMove.accept(options.get(0)); }
                    else { // promotion: choose the new piece
                        String[] names = {"Queen", "Rook", "Bishop", "Knight"};
                        int[] kinds = {Chess.Q, Chess.R, Chess.B, Chess.N};
                        dialog().setTitle("Your pawn becomes a…").setItems(names, (d, w) -> {
                            for (Chess.Move m : options) if (m.promo == kinds[w]) onMove.accept(m);
                        }).show();
                    }
                    sel = -1; targets.clear(); invalidate();
                    return true;
                }
            }
            int pc = g.b[s];
            if (pc != 0 && (pc > 0) == g.white) {
                sel = s;
                targets.clear();
                for (Chess.Move m : g.legal()) if (m.from == s) targets.add(m);
            } else { sel = -1; targets.clear(); }
            invalidate();
            return true;
        }
    }

    static int blend(int a, int b, float t) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    // ---------- up next (the queue) ----------
    void playNext(Song s) {
        if (cur() == null) { playList(Collections.singletonList(s), 0); return; }
        int at = queue.indexOf(s);
        if (at == qi) { toast("That song is playing now"); return; }
        if (at >= 0) { queue.remove(at); if (at < qi) qi--; }
        queue.add(qi + 1, s);
        toast("Plays next: " + s.title);
    }

    void playLast(Song s) {
        if (cur() == null) { playList(Collections.singletonList(s), 0); return; }
        int at = queue.indexOf(s);
        if (at == qi) { toast("That song is playing now"); return; }
        if (at >= 0) { queue.remove(at); if (at < qi) qi--; }
        queue.add(s);
        toast("Plays last: " + s.title);
    }

    /** Takes a song out of the queue without messing up which song is playing. */
    void dropFromQueue(Song s) {
        original.remove(s);
        int i = queue.indexOf(s);
        if (i < 0) return;
        boolean wasCur = i == qi;
        queue.remove(i);
        if (i < qi) qi--;
        if (wasCur) {
            if (player != null) { player.release(); player = null; }
            if (queue.isEmpty()) qi = -1;
            else { qi = Math.min(qi, queue.size() - 1); prepare(false); }
        }
    }

    void toast(String msg) { android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show(); }

    /** "Up next": the songs coming after this one. Tap to jump, ↑↓ to change the order, ✕ to take out. */
    void showQueue() {
        if (cur() == null) { toast("Nothing playing yet"); return; }
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(18), dp(16), dp(10));
        box.setBackground(round(t.card, 24));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            box.removeAllViews();
            list.removeAllViews();
            box.addView(label("Up next", t.ink, 20, true));
            Song c = cur();
            if (c == null) { if (dlg[0] != null) dlg[0].dismiss(); return; }
            TextView nowL = label("Now: " + c.title, t.acc, 14, true);
            nowL.setSingleLine(true);
            nowL.setEllipsize(TextUtils.TruncateAt.END);
            nowL.setPadding(0, dp(4), 0, dp(8));
            box.addView(nowL);
            int left = queue.size() - qi - 1;
            if (left <= 0) {
                TextView e = label("Nothing after this song.\nLong-press any song → \"Play next\" or \"Play last\".", t.mute, 14, false);
                e.setPadding(0, dp(8), 0, dp(12));
                box.addView(e);
            }
            int shownMax = Math.min(queue.size(), qi + 1 + 150);
            for (int i = qi + 1; i < shownMax; i++) {
                final int idx = i;
                Song s = queue.get(i);
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(6), dp(4), 0, dp(4));
                TextView num = label(String.valueOf(i - qi), t.mute, 13, false);
                num.setGravity(Gravity.CENTER);
                row.addView(num, new LinearLayout.LayoutParams(dp(26), -2));
                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                TextView ti = label(s.title, t.ink, 15, false);
                ti.setSingleLine(true); ti.setEllipsize(TextUtils.TruncateAt.END);
                TextView ar = label(s.artist, t.mute, 12, false);
                ar.setSingleLine(true); ar.setEllipsize(TextUtils.TruncateAt.END);
                texts.addView(ti); texts.addView(ar);
                texts.setOnClickListener(v -> { qi = idx; prepare(true); fill[0].run(); });
                row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView up = arrow(ic(R.drawable.ic_up), idx > qi + 1, () -> { Collections.swap(queue, idx, idx - 1); fill[0].run(); });
                TextView down = arrow(ic(R.drawable.ic_down), idx < queue.size() - 1, () -> { Collections.swap(queue, idx, idx + 1); fill[0].run(); });
                TextView x = arrow(ic(R.drawable.ic_close), true, () -> { queue.remove(idx); fill[0].run(); });
                row.addView(up); row.addView(down); row.addView(x);
                list.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            if (queue.size() > shownMax) list.addView(label("…and " + (queue.size() - shownMax) + " more", t.mute, 13, false));
            ScrollView sc = new ScrollView(this);
            sc.addView(list);
            box.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));
            LinearLayout btns = new LinearLayout(this);
            btns.setPadding(0, dp(10), 0, 0);
            if (left > 0) {
                Button clear = pill("Clear up next", false);
                clear.setOnClickListener(v -> {
                    while (queue.size() > qi + 1) queue.remove(queue.size() - 1);
                    fill[0].run();
                });
                btns.addView(clear, new LinearLayout.LayoutParams(0, dp(42), 1f));
            }
            Button done = pill("Done", true);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(0, dp(42), 1f);
            dl.setMargins(left > 0 ? dp(8) : 0, 0, 0, 0);
            done.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); });
            btns.addView(done, dl);
            box.addView(btns);
        };
        fill[0].run();
        FrameLayout frame = new FrameLayout(this);
        frame.addView(box, new FrameLayout.LayoutParams(-1, (int) (getResources().getDisplayMetrics().heightPixels * 0.7f)));
        dlg[0] = new AlertDialog.Builder(this).setView(frame).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    TextView arrow(CharSequence text, boolean enabled, Runnable act) {
        TextView v = label(text, enabled ? t.ink : withAlpha(t.mute, 70), 18, true);
        v.setGravity(Gravity.CENTER);
        v.setFocusable(false);
        if (enabled) v.setOnClickListener(x -> act.run());
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(42)));
        return v;
    }

    // ---------- delete for good ----------
    void confirmDelete(Song s) {
        dialog().setTitle("Delete \"" + s.title + "\"?")
                .setMessage("The file gets deleted from your phone for good. It can't be undone.")
                .setPositiveButton("Delete", (d, w) -> startDelete(s))
                .setNegativeButton("Cancel", null).show();
    }

    Uri mediaUri(Song s) {
        Uri col = Build.VERSION.SDK_INT >= 29 ? MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                : MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        return ContentUris.withAppendedId(col, s.id);
    }

    void startDelete(Song s) {
        deleting = s;
        if (s.id < 0) {
            // a song from a folder you added: delete it straight through that folder
            boolean ok = false;
            try { ok = android.provider.DocumentsContract.deleteDocument(getContentResolver(), s.uri); } catch (Exception ignored) { }
            if (ok) finishDelete(true);
            else toast("Couldn't delete it. Remove and add its folder again in Settings, then try again.");
            return;
        }
        Uri u = mediaUri(s);
        if (cur() == s && player != null) { player.release(); player = null; } // let go of the file first
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                PendingIntent pi = MediaStore.createDeleteRequest(getContentResolver(), Collections.singletonList(u));
                startIntentSenderForResult(pi.getIntentSender(), DELETE_REQ, null, 0, 0, 0);
            } catch (Exception e) { toast("Couldn't ask to delete the song"); }
            return;
        }
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 2);
            toast("Allow it, then delete again");
            return;
        }
        try {
            finishDelete(getContentResolver().delete(u, null, null) > 0);
        } catch (SecurityException e) {
            if (Build.VERSION.SDK_INT >= 29 && e instanceof android.app.RecoverableSecurityException) {
                try {
                    startIntentSenderForResult(((android.app.RecoverableSecurityException) e).getUserAction().getActionIntent().getIntentSender(),
                            DELETE_REQ, null, 0, 0, 0);
                    return;
                } catch (Exception ignored) { }
            }
            finishDelete(false);
        } catch (Exception e) { finishDelete(false); }
    }

    void onDeleteAllowed(int res) {
        Song s = deleting;
        if (s == null) return;
        if (res != RESULT_OK) { deleting = null; if (cur() == s && player == null) prepare(false); return; }
        if (Build.VERSION.SDK_INT >= 30) { finishDelete(true); return; }
        // Android 10: allowed now, so delete it for real
        try { finishDelete(getContentResolver().delete(mediaUri(s), null, null) > 0); } catch (Exception e) { finishDelete(false); }
    }

    void finishDelete(boolean ok) {
        Song s = deleting;
        deleting = null;
        if (s == null) return;
        if (!ok) { toast("Couldn't delete \"" + s.title + "\""); if (cur() == s && player == null) prepare(false); return; }
        all.remove(s); byId.remove(s.id);
        if (favs.remove(s.id)) saveFavs();
        if (recent.remove(s.id)) saveRecent();
        boolean albumsChanged = false;
        for (Album a : userAlbums) albumsChanged |= a.ids.remove(s.id);
        if (albumsChanged) saveAlbums();
        dropFromQueue(s);
        rebuildFolderAlbums();
        refreshList();
        refresh();
        toast("Deleted \"" + s.title + "\"");
    }

    void pickAlbum(Song s) {
        String[] names = new String[userAlbums.size() + 1];
        names[0] = "＋  New album…";
        for (int i = 0; i < userAlbums.size(); i++) names[i + 1] = userAlbums.get(i).name;
        dialog().setTitle("Add to album")
                .setItems(names, (d, w) -> {
                    if (w == 0) newAlbum(s);
                    else {
                        Album a = userAlbums.get(w - 1);
                        if (!a.ids.contains(s.id)) a.ids.add(s.id);
                        saveAlbums();
                        refreshList();
                    }
                }).show();
    }

    void newAlbum(Song first) {
        EditText in = new EditText(this);
        in.setHint("Album name");
        in.setSingleLine(true);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(in);
        dialog().setTitle("New album").setView(box)
                .setPositiveButton("Create", (d, w) -> {
                    String name = in.getText().toString().trim();
                    if (name.isEmpty()) name = "My album " + (userAlbums.size() + 1);
                    Album a = new Album(name, true);
                    if (first != null) a.ids.add(first.id);
                    userAlbums.add(0, a);
                    saveAlbums();
                    refreshList();
                })
                .setNegativeButton("Cancel", null).show();
    }

    void renameOrDelete(Album a) {
        dialog().setTitle(a.name)
                .setItems(new String[]{"Rename", "Delete album"}, (d, w) -> {
                    if (w == 0) {
                        EditText in = new EditText(this);
                        in.setText(a.name);
                        in.setSingleLine(true);
                        FrameLayout box = new FrameLayout(this);
                        box.setPadding(dp(20), dp(8), dp(20), 0);
                        box.addView(in);
                        dialog().setTitle("Rename album").setView(box)
                                .setPositiveButton("Save", (d2, w2) -> {
                                    String n = in.getText().toString().trim();
                                    if (!n.isEmpty()) { a.name = n; saveAlbums(); refreshList(); }
                                }).setNegativeButton("Cancel", null).show();
                    } else {
                        dialog().setTitle("Delete \"" + a.name + "\"?")
                                .setMessage("The album goes away. Your songs stay on your phone.")
                                .setPositiveButton("Delete", (d2, w2) -> {
                                    userAlbums.remove(a);
                                    saveAlbums();
                                    if (mode == ALBUM && openAlbum == a) setMode(ALBUMS); else refreshList();
                                }).setNegativeButton("Cancel", null).show();
                    }
                }).show();
    }

    // ---------- cover art ----------
    void loadArt(Song s, int px, Consumer<Bitmap> cb) {
        String key = s.id + ":" + px;
        Bitmap b = artCache.get(key);
        if (b != null) { cb.accept(b); return; }
        if (noArt.contains(String.valueOf(s.id))) { cb.accept(null); return; }
        final Uri uri = s.uri;
        final File custom = coverFile(s);
        pool.execute(() -> {
            Bitmap bm = custom.exists() ? decodeFile(custom, px) : null;
            if (bm == null) bm = decodeArt(uri, px);
            final Bitmap fbm = bm;
            handler.post(() -> {
                if (fbm == null) noArt.add(String.valueOf(s.id));
                else artCache.put(key, fbm);
                cb.accept(fbm);
            });
        });
    }

    Bitmap decodeArt(Uri u, int px) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(this, u);
            byte[] d = r.getEmbeddedPicture();
            if (d == null) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(d, 0, d.length, o);
            int ss = 1;
            while (o.outWidth / (ss * 2) >= px) ss *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = ss;
            return BitmapFactory.decodeByteArray(d, 0, d.length, o2);
        } catch (Exception e) {
            return null;
        } finally {
            try { r.release(); } catch (Exception ignored) { }
        }
    }

    void showArt(Song s, ImageView iv, int px) {
        final String tag = s.id + ":" + px;
        iv.setTag(tag);
        iv.setImageDrawable(null);
        iv.setVisibility(View.INVISIBLE);
        loadArt(s, px, b -> {
            if (b != null && tag.equals(iv.getTag())) { iv.setImageBitmap(b); iv.setVisibility(View.VISIBLE); }
        });
    }

    // ---------- spinning record ----------
    class RecordView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path clip = new Path();
        ValueAnimator spin;
        Bitmap art;
        float base = 0f;
        RecordView(Context c) { super(c); }

        void setArt(Bitmap b) { art = b; invalidate(); }

        void setSpinning(boolean on) {
            if (on) {
                if (spin == null) {
                    spin = ValueAnimator.ofFloat(0f, 360f);
                    spin.setDuration(6000);
                    spin.setRepeatCount(ValueAnimator.INFINITE);
                    spin.setInterpolator(new LinearInterpolator());
                    spin.addUpdateListener(a -> setRotation(((float) a.getAnimatedValue() + base) % 360f));
                }
                if (savingNow) return; // battery saver: the record stays still
                if (!spin.isStarted()) { base = getRotation(); spin.start(); loop(spin); }
            } else if (spin != null && spin.isStarted()) {
                base = getRotation();
                spin.cancel();
                setRotation(base);
            }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), cx = w / 2f, r = w / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.parseColor("#111014"));
            c.drawCircle(cx, cx, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, w / 120f));
            p.setColor(Color.parseColor("#2A272E"));
            for (float k = 0.92f; k > 0.6f; k -= 0.08f) c.drawCircle(cx, cx, r * k, p);
            p.setStyle(Paint.Style.FILL);
            float lr = r * 0.56f;
            if (art != null) {
                clip.reset();
                clip.addCircle(cx, cx, lr, Path.Direction.CW);
                c.save();
                c.clipPath(clip);
                c.drawBitmap(art, null, new RectF(cx - lr, cx - lr, cx + lr, cx + lr), p);
                c.restore();
            } else {
                p.setColor(t.acc);
                c.drawCircle(cx, cx, lr, p);
                p.setColor(t.acc2);
                c.drawArc(cx - lr, cx - lr, cx + lr, cx + lr, 0, 180, true, p);
            }
            p.setColor(t.bg);
            c.drawCircle(cx, cx, r * 0.07f, p);
        }
    }

    // ---------- small view helpers ----------
    // ---------- icons: drawn shapes that take the text colour (so they follow the theme) ----------
    static final class IconSpan extends android.text.style.ReplacementSpan {
        final android.graphics.drawable.Drawable d;
        final float scale;
        IconSpan(android.graphics.drawable.Drawable d, float scale) { this.d = d; this.scale = scale; }
        @Override public int getSize(Paint p, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            int size = Math.round(p.getTextSize() * scale);
            if (fm != null) {
                Paint.FontMetricsInt pf = p.getFontMetricsInt();
                int textH = pf.descent - pf.ascent, extra = Math.max(0, (size - textH) / 2 + 1);
                fm.ascent = pf.ascent - extra; fm.descent = pf.descent + extra;
                fm.top = fm.ascent; fm.bottom = fm.descent;
            }
            return size;
        }
        @Override public void draw(Canvas c, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint p) {
            int size = Math.round(p.getTextSize() * scale);
            Paint.FontMetricsInt pf = p.getFontMetricsInt();
            float cy = y + (pf.descent + pf.ascent) / 2f;
            d.setBounds(0, 0, size, size);
            d.setTint(p.getColor());
            c.save();
            c.translate(x, cy - size / 2f);
            d.draw(c);
            c.restore();
        }
    }

    /** Just an icon (for buttons). */
    CharSequence ic(int res) { return icon(res, 1.15f); }

    CharSequence icon(int res, float scale) {
        android.text.SpannableString sp = new android.text.SpannableString(" ");
        sp.setSpan(new IconSpan(getDrawable(res).mutate(), scale), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sp;
    }

    /** An icon followed by words (menus, buttons). */
    CharSequence icText(int res, String text) { return TextUtils.concat(icon(res, 1.25f), "   ", text); }

    TextView label(CharSequence text, int color, float size, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(color);
        v.setTextSize(size * textScale);
        if (pixelText()) { v.setTypeface(pixel()); v.setTextSize(size * textScale * 0.7f); v.setLineSpacing(0, 1.25f); }
        else v.setTypeface(themeFont(bold));
        return v;
    }

    Button pill(CharSequence text, boolean filled) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        if (pixelText()) { b.setTypeface(pixel()); } else b.setTypeface(themeFont(true));
        b.setTextSize(14);
        b.setTextColor(filled ? Color.WHITE : t.ink);
        b.setStateListAnimator(null);
        b.setBackground(filled ? grad(t.acc2, t.acc, 20) : round(t.card, 20));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        boolean icon = text.length() <= 2;
        b.setPadding(icon ? 0 : dp(14), 0, icon ? 0 : dp(14), 0);
        if (icon) b.setTextSize(17);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(icon ? dp(40) : -2, dp(40));
        lp.setMargins(dp(icon ? 6 : 8), 0, 0, 0);
        b.setLayoutParams(lp);
        bounce(b);
        return b;
    }

    void roundClip(View v, float radius) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, android.graphics.Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(radius));
            }
        });
        v.setClipToOutline(true);
    }

    String greeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h < 5 ? "Late night vibes" : h < 12 ? "Good morning" : h < 18 ? "Good afternoon" : "Good evening";
    }

    void applyWindowColors() {
        getWindow().setStatusBarColor(t.bg);
        getWindow().setNavigationBarColor(t.card);
        View d = getWindow().getDecorView();
        int flags = 0;
        if (t.light) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 27) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        d.setSystemUiVisibility(flags);
    }

    // ---------- the screen ----------
    void buildUi() {
        int keepPos = listView != null && (mode == SONGS || mode == FAVS || mode == ALBUM || mode == RECENT || mode == ADDED || mode == ALBUMS)
                ? listView.getFirstVisiblePosition() : 0;
        if (record != null) record.setSpinning(false);
        stopVideo();
        npView = null;
        screen = new FrameLayout(this);
        applyWindowColors();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.TRANSPARENT); // the moving theme background shows through

        // header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(t.acc, t.light ? 60 : 90), Color.TRANSPARENT}));
        header.setPadding(dp(18), dp(18), dp(18), dp(4));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        // Wrapped button at the top left
        Button albumsBtn = pill(TextUtils.concat(icon(R.drawable.ic_games, 1f), " Games"), true);
        albumsBtn.setContentDescription("Games");
        albumsBtn.setTextSize(13);
        albumsBtn.setPadding(dp(12), 0, dp(14), 0);
        albumsBtn.setMinWidth(0); albumsBtn.setMinimumWidth(0);
        albumsBtn.setOnClickListener(v -> showGamesSheet());
        top.addView(albumsBtn, new LinearLayout.LayoutParams(-2, dp(40)));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        Button layoutBtn = pill(ic(grid ? R.drawable.ic_list : R.drawable.ic_grid), false);
        layoutBtn.setContentDescription(grid ? "List view" : "Grid view");
        Button themeBtn = pill(ic(R.drawable.ic_palette), false);
        themeBtn.setContentDescription("Theme");
        themeBtn.setTextColor(t.acc);
        Button recentBtn = pill(ic(R.drawable.ic_history), false);
        recentBtn.setContentDescription("Recently played");
        recentBtn.setOnClickListener(v -> setMode(RECENT));
        Button sortBtn = pill(ic(R.drawable.ic_sort), false);
        sortBtn.setContentDescription("Sort songs");
        sortBtn.setOnClickListener(v -> chooseSort());
        Button findBtn = pill(ic(R.drawable.ic_settings), false);
        findBtn.setContentDescription("Find music");
        findBtn.setOnClickListener(v -> showFindMusic());
        top.addView(sortBtn);
        top.addView(recentBtn);
        top.addView(layoutBtn);
        top.addView(themeBtn);
        top.addView(findBtn);
        header.addView(top);

        countView = label("", t.mute, 12, false);
        countView.setPadding(0, dp(2), 0, 0);
        header.addView(countView);

        search = new EditText(this);
        search.setHint("Search songs, artists, albums");
        search.setHintTextColor(t.mute);
        search.setTextColor(t.ink);
        search.setText(query);
        search.setSingleLine(true);
        search.setBackground(round(t.card, 24));
        search.setPadding(dp(18), dp(10), dp(18), dp(10));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(0, dp(10), 0, dp(2));
        header.addView(search, sp);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) { }
            public void onTextChanged(CharSequence a, int b, int c, int d) { query = a.toString(); refreshList(); }
            public void afterTextChanged(Editable e) { }
        });
        root.addView(header);
        headerView = header;

        layoutBtn.setOnClickListener(v -> {
            grid = !grid;
            prefs.edit().putBoolean("grid", grid).apply();
            buildUi();
        });
        themeBtn.setOnClickListener(v -> showThemes());

        // album / favorites bar
        bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(14), dp(6), dp(14), dp(6));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        emptyView = label("", t.mute, 16, false);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(dp(24), dp(36), dp(24), dp(36));
        emptyView.setVisibility(View.GONE);
        root.addView(emptyView, new LinearLayout.LayoutParams(-1, -2));

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        root.addView(buildPlayer(), new LinearLayout.LayoutParams(-1, -2));
        navView = buildNav();
        root.addView(navView, new LinearLayout.LayoutParams(-1, dp(58)));

        Bitmap bgPic = backgroundPicture();
        if (bgPic != null) {
            root.setBackgroundColor(Color.TRANSPARENT);
            FrameLayout frame = new FrameLayout(this);
            frame.setBackgroundColor(t.bg);
            ImageView bgv = new ImageView(this);
            bgv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bgv.setImageBitmap(bgPic);
            frame.addView(bgv, new FrameLayout.LayoutParams(-1, -1));
            View shade = new View(this);
            shade.setBackgroundColor(withAlpha(t.bg, prefs.getInt("bg_dim", 170)));
            frame.addView(shade, new FrameLayout.LayoutParams(-1, -1));
            frame.addView(root, new FrameLayout.LayoutParams(-1, -1));
            screen.addView(frame, new FrameLayout.LayoutParams(-1, -1));
        } else {
            if (prefs.getBoolean("theme_fx", true) || ThemeFx.still(effectFor(t.name))) // still pictures always show
                screen.addView(new ThemeFx(this, effectFor(t.name), t.bg, t.acc, t.acc2, t.ink, t.light, prefs.getBoolean("fx", true)), new FrameLayout.LayoutParams(-1, -1));
            else screen.setBackgroundColor(t.bg);
            screen.addView(root, new FrameLayout.LayoutParams(-1, -1));
        }
        setContentView(screen);
        setMode(mode == GAME ? GAMES : mode);
        if (keepPos > 0 && listView != null) listView.setSelection(keepPos);
        if (npOpen) openNowPlaying(false);
        if (laterFor > versionCode() && updateUrl != null) { updateChip = null; showUpdateChip(); }
        Theme wt = widgetTheme();
        MusicWidget.setTheme(this, wt.name, wt.bg, wt.acc, wt.acc2, wt.ink, wt.light, prefs.getBoolean("theme_fx", true));
        refresh();
    }

    View headerView, navView, seekRowView, ctlView;

    /** Playing a game (chess especially): the header, bottom tabs and big player controls step aside,
     *  leaving one slim "now playing" line, so the board gets the whole screen. */
    void gameRoom(boolean on) {
        int v = on ? View.GONE : View.VISIBLE;
        for (View x : new View[]{headerView, navView, seekRowView, ctlView}) if (x != null) x.setVisibility(v);
    }

    View buildPlayer() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable pg = new GradientDrawable();
        pg.setColor(t.card);
        pg.setCornerRadii(new float[]{dp(26), dp(26), dp(26), dp(26), 0, 0, 0, 0});
        panel.setBackground(pg);
        panel.setElevation(dp(12));
        panel.setPadding(dp(16), dp(12), dp(16), dp(4));

        LinearLayout nowRow = new LinearLayout(this);
        nowRow.setGravity(Gravity.CENTER_VERTICAL);
        record = new RecordView(this);
        nowRow.addView(record, new LinearLayout.LayoutParams(dp(58), dp(58)));
        LinearLayout nowTexts = new LinearLayout(this);
        nowTexts.setOrientation(LinearLayout.VERTICAL);
        nowTexts.setPadding(dp(12), 0, dp(6), 0);
        nowTitle = label("Nothing playing", t.ink, 16, true);
        nowTitle.setSingleLine(true);
        nowTitle.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        nowTitle.setMarqueeRepeatLimit(-1);
        nowTitle.setSelected(true);
        nowArtist = label("", t.mute, 13, false);
        nowArtist.setSingleLine(true);
        nowArtist.setEllipsize(TextUtils.TruncateAt.END);
        nowTexts.addView(nowTitle);
        nowTexts.addView(nowArtist);
        nowRow.addView(nowTexts, new LinearLayout.LayoutParams(0, -2, 1f));
        View.OnClickListener openNp = v -> { if (cur() != null) openNowPlaying(true); };
        nowTexts.setOnClickListener(openNp);
        record.setOnClickListener(openNp);
        TextView queueBtn = label(ic(R.drawable.ic_queue), t.mute, 22, false);
        queueBtn.setGravity(Gravity.CENTER);
        queueBtn.setContentDescription("Up next");
        queueBtn.setOnClickListener(v -> showQueue());
        if (!pet().equals("off")) nowRow.addView(new PetView(this, pet()), new LinearLayout.LayoutParams(dp(44), dp(44)));
        nowRow.addView(queueBtn, new LinearLayout.LayoutParams(dp(40), dp(44)));
        nowHeart = label(ic(R.drawable.n_heart), t.mute, 22, false);
        nowHeart.setGravity(Gravity.CENTER);
        nowHeart.setOnClickListener(v -> { Song s = cur(); if (s != null) { toggleFav(s); if (favs.contains(s.id)) heartBurst(v, t.acc); else pop(v); } });
        nowRow.addView(nowHeart, new LinearLayout.LayoutParams(dp(44), dp(44)));
        panel.addView(nowRow);

        seek = new MarkSeekBar(this, 0xFFFFD54F);
        seek.getProgressDrawable().setTint(t.acc);
        seek.getThumb().setTint(t.acc);
        LinearLayout.LayoutParams skp = new LinearLayout.LayoutParams(-1, -2);
        skp.setMargins(-dp(8), dp(6), -dp(8), 0);
        panel.addView(seek, skp);
        seekRowView = seek;
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean fromUser) { if (fromUser) timeCur.setText(fmt(p)); }
            public void onStartTrackingTouch(SeekBar b) { userSeeking = true; }
            public void onStopTrackingTouch(SeekBar b) {
                if (player != null) player.seekTo(b.getProgress());
                userSeeking = false;
                updateSession();
            }
        });

        LinearLayout ctl = new LinearLayout(this);
        ctl.setGravity(Gravity.CENTER_VERTICAL);
        timeCur = label("0:00", t.mute, 11, false);
        timeDur = label("0:00", t.mute, 11, false);
        timeDur.setGravity(Gravity.END);
        shufBtn = ctlButton(ic(R.drawable.ic_shuffle), 19, false);
        Button prevBtn = ctlButton(ic(R.drawable.ic_prev), 22, false);
        playBtn = ctlButton(ic(R.drawable.ic_play), 24, true);
        Button nextBtn = ctlButton(ic(R.drawable.ic_next), 22, false);
        repBtn = ctlButton(ic(R.drawable.n_repeat), 19, false);
        ctl.addView(timeCur, new LinearLayout.LayoutParams(0, -2, 1f));
        ctl.addView(shufBtn); ctl.addView(prevBtn); ctl.addView(playBtn); ctl.addView(nextBtn); ctl.addView(repBtn);
        ctl.addView(timeDur, new LinearLayout.LayoutParams(0, -2, 1f));
        panel.addView(ctl);
        ctlView = ctl;

        shufBtn.setOnClickListener(v -> { setShuffle(!shuffle); refresh(); });
        repBtn.setOnClickListener(v -> toggleRepeat());
        prevBtn.setOnClickListener(v -> prev());
        nextBtn.setOnClickListener(v -> next());
        playBtn.setOnClickListener(v -> toggle());
        return panel;
    }

    View buildNav() {
        nav = new LinearLayout(this);
        nav.setBackgroundColor(t.card);
        String[] tabs = {"Songs", "Albums", "Favorites", "Games", "Convert"};
        int[] tabIcons = {R.drawable.ic_music, R.drawable.ic_library, R.drawable.n_heart_on, R.drawable.ic_games, R.drawable.ic_download};
        for (int i = 0; i < tabs.length; i++) {
            final int m = i;
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            tab.addView(label(ic(tabIcons[i]), t.mute, 20, false));
            tab.addView(label(tabs[i], t.mute, 11, false));
            for (int k = 0; k < 2; k++) ((TextView) tab.getChildAt(k)).setGravity(Gravity.CENTER);
            if (m == GAMES) continue; // games are behind the Games button at the top now
            if (m == 4) tab.setOnClickListener(v -> { pop(tab.getChildAt(0)); if (mode != CONVERT) showConvert(null, false); });
            else tab.setOnClickListener(v -> { if (m != mode) pop(tab.getChildAt(0)); setMode(m); });
            bounce(tab);
            nav.addView(tab, new LinearLayout.LayoutParams(0, -1, 1f));
        }
        return nav;
    }

    void updateNav() {
        if (nav == null) return;
        int active = mode == ALBUM ? ALBUMS : (mode == GAME || mode == GAMES) ? -1 : (mode == RECENT || mode == ADDED) ? SONGS : mode == CONVERT ? 3 : mode; // no Games tab any more
        for (int i = 0; i < nav.getChildCount(); i++) {
            LinearLayout tab = (LinearLayout) nav.getChildAt(i);
            int col = i == active ? t.acc : t.mute;
            ((TextView) tab.getChildAt(0)).setTextColor(col);
            ((TextView) tab.getChildAt(1)).setTextColor(col);
            ((TextView) tab.getChildAt(1)).setTypeface(Typeface.create("sans-serif", i == active ? Typeface.BOLD : Typeface.NORMAL));
        }
    }

    void setMode(int m) {
        if (gameCleanup != null && m != GAME) { gameCleanup.run(); gameCleanup = null; }
        if (themePending && m != GAME) { themePending = false; handler.post(this::applySongTheme); }
        if (m != mode) reorder = false;
        if (m != mode && m != ALBUM && m != GAME && !query.isEmpty()) {
            query = "";
            if (search != null) search.setText("");
        }
        if (mode == CONVERT && m != CONVERT) { convertUi = null; stopPreview(); }
        gameRoom(m == GAME);
        final boolean slideIn = m == CONVERT && mode != CONVERT;
        mode = m;
        content.removeAllViews();
        songAdapter = null;
        albumAdapter = null;
        search.setVisibility(m == GAMES || m == GAME || m == CONVERT ? View.GONE : View.VISIBLE);
        search.setHint(m == ALBUMS ? "Search albums" : m == RECENT ? "Search recently played" : m == ADDED ? "Search recently added" : m == FAVS ? "Search favorites"
                : m == ALBUM ? "Search this album" : "Search songs, artists, albums");
        if (m == SONGS || m == FAVS || m == ALBUM || m == RECENT || m == ADDED) {
            listView = newGrid(grid && !reorder ? prefs.getInt("cols", 2) : 1);
            animateList(listView);
            songAdapter = new SongAdapter();
            listView.setAdapter(songAdapter);
            listView.setOnItemClickListener((parent, view, pos, id) -> {
                Song s = shown.get(pos);
                if (cur() != null && s.id == cur().id && player != null) toggle(); else playList(shown, pos);
            });
            listView.setOnItemLongClickListener((parent, view, pos, id) -> { songMenu(shown.get(pos)); return true; });
            homeBox = null;
            if (m == SONGS) {
                LinearLayout wrap = new LinearLayout(this);
                wrap.setOrientation(LinearLayout.VERTICAL);
                boolean home = prefs.getBoolean("home_view", true);
                LinearLayout tabs = choiceRow(new CharSequence[]{"Home", "All songs", TextUtils.concat(icon(R.drawable.ic_auto, 1f), " New")},
                        () -> prefs.getBoolean("home_view", true) ? 0 : 1, i -> {
                    if (i == 2) { setMode(ADDED); return; } // the songs you added last, newest first
                    prefs.edit().putBoolean("home_view", i == 0).apply();
                    refreshList();
                });
                tabs.setPadding(dp(12), dp(2), dp(12), dp(6));
                wrap.addView(tabs);
                homeBox = buildHome();
                wrap.addView(homeBox, new LinearLayout.LayoutParams(-1, 0, 1f));
                wrap.addView(listView, new LinearLayout.LayoutParams(-1, 0, 1f));
                content.addView(wrap);
            } else content.addView(listView);
        } else if (m == ALBUMS) {
            listView = newGrid(2);
            animateList(listView);
            albumAdapter = new AlbumAdapter();
            listView.setAdapter(albumAdapter);
            listView.setOnItemClickListener((parent, view, pos, id) -> {
                if (pos == 0) { newAlbum(null); return; }
                openAlbum = albumsShown.get(pos - 1);
                setMode(ALBUM);
            });
            listView.setOnItemLongClickListener((parent, view, pos, id) -> {
                if (pos > 0 && albumsShown.get(pos - 1).user) renameOrDelete(albumsShown.get(pos - 1));
                return true;
            });
            content.addView(listView);
        } else if (m == GAMES) {
            content.addView(buildGamesMenu());
        } else if (m == CONVERT) {
            View page = buildConvert(convPrefill, convAuto);
            convPrefill = null;
            convAuto = false;
            content.addView(page, new FrameLayout.LayoutParams(-1, -1));
            if (slideIn && fx()) { // slides in from the right, like turning a page
                page.setTranslationX(getResources().getDisplayMetrics().widthPixels);
                page.animate().translationX(0).setDuration(280).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }
        }
        updateNav();
        refreshList();
    }

    GridView newGrid(int cols) {
        GridView g = new GridView(this);
        g.setNumColumns(cols);
        g.setHorizontalSpacing(dp(12));
        g.setVerticalSpacing(dp(cols > 1 ? 14 : 2));
        g.setPadding(dp(12), dp(4), dp(12), dp(12));
        g.setClipToPadding(false);
        g.setSelector(android.R.color.transparent);
        return g;
    }

    void updateBar() {
        if (bar == null) return;
        bar.removeAllViews();
        if (mode != ALBUM && mode != FAVS && mode != RECENT && mode != ADDED) { bar.setVisibility(View.GONE); return; }
        bar.setVisibility(View.VISIBLE);
        if (mode == ALBUM || mode == RECENT || mode == ADDED) {
            TextView back = label("‹", t.ink, 30, false);
            back.setPadding(dp(4), 0, dp(12), dp(4));
            back.setOnClickListener(v -> setMode(mode == RECENT || mode == ADDED ? SONGS : ALBUMS));
            bar.addView(back);
        }
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        String name = mode == FAVS ? "Favorites" : mode == RECENT ? "Recently played" : mode == ADDED ? "Recently added" : openAlbum == null ? "" : openAlbum.name;
        int count = barList().size();
        TextView n = label(name, t.ink, 18, true);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(n);
        texts.addView(label(count + (count == 1 ? " song" : " songs")
                + (mode == ALBUM && openAlbum != null && !openAlbum.user ? (openAlbum.creator ? "  ·  creator" : "  ·  folder") : ""), t.mute, 12, false));
        bar.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        Button shuf = pill(ic(R.drawable.ic_shuffle), false);
        shuf.setOnClickListener(v -> {
            List<Song> l = barList();
            if (l.isEmpty()) return;
            shuffle = true;
            prefs.edit().putBoolean("shuffle", true).apply();
            playList(l, random.nextInt(l.size()));
        });
        Button play = pill(icText(R.drawable.ic_play, "Play"), true);
        play.setOnClickListener(v -> {
            List<Song> l = barList();
            if (!l.isEmpty()) playList(l, 0);
        });
        if (canReorder()) {
            Button move = pill(ic(reorder ? R.drawable.ic_check : R.drawable.ic_swap), reorder);
            move.setContentDescription(reorder ? "Done moving" : "Move songs around");
            move.setOnClickListener(v -> {
                reorder = !reorder;
                if (reorder && !query.isEmpty()) { query = ""; if (search != null) search.setText(""); }
                if (reorder) toast("Use ↑ ↓ to move songs. Tap ✓ when done.");
                setMode(mode);
            });
            bar.addView(move);
        }
        bar.addView(shuf);
        bar.addView(play);
        if (mode == ALBUM && openAlbum != null && openAlbum.user) {
            Button more = pill(ic(R.drawable.ic_more_horiz), false);
            more.setOnClickListener(v -> renameOrDelete(openAlbum));
            bar.addView(more);
        }
    }

    boolean canReorder() { return mode == FAVS || (mode == ALBUM && openAlbum != null && openAlbum.user); }

    /** Moves a song one place up (-1) or down (+1) in Favorites or your own album. */
    void moveShown(int i, int dir) {
        int j = i + dir;
        if (i < 0 || j < 0 || i >= shown.size() || j >= shown.size()) return;
        long a = shown.get(i).id, b = shown.get(j).id;
        if (mode == FAVS) {
            List<Long> ids = new ArrayList<>(favs);
            int ia = ids.indexOf(a), ib = ids.indexOf(b);
            if (ia < 0 || ib < 0) return;
            Collections.swap(ids, ia, ib);
            favs.clear(); favs.addAll(ids);
            saveFavs();
        } else if (mode == ALBUM && openAlbum != null && openAlbum.user) {
            int ia = openAlbum.ids.indexOf(a), ib = openAlbum.ids.indexOf(b);
            if (ia < 0 || ib < 0) return;
            Collections.swap(openAlbum.ids, ia, ib);
            saveAlbums();
        }
        refreshList();
    }

    Button ctlButton(CharSequence text, int size, boolean big) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(size);
        b.setAllCaps(false);
        b.setTextColor(big ? Color.WHITE : t.mute);
        b.setStateListAnimator(null);
        int s = dp(big ? 56 : 46);
        if (big) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{t.acc2, t.acc});
            g.setShape(GradientDrawable.OVAL);
            b.setBackground(g);
            b.setElevation(dp(4));
        } else {
            b.setBackgroundColor(Color.TRANSPARENT);
        }
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        bounce(b);
        return b;
    }

    // ---------- theme picker ----------
    /** The widgets can have their own theme; "" = the same as the app. */
    Theme widgetTheme() {
        String n = prefs.getString("widget_theme", "");
        for (Theme th : THEMES) if (th.name.equals(n)) return th;
        return t;
    }

    void pickWidgetTheme(Runnable after) {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = cardBox();
        box.addView(label("Theme for the widgets", t.ink, 20, true));
        box.addView(label("Your home-screen widgets can look different from the app.", t.mute, 13, false));
        String cur = prefs.getString("widget_theme", "");
        for (int i = -1; i < THEMES.length; i++) {
            final String name = i < 0 ? "" : THEMES[i].name;
            Button b = pill(i < 0 ? "Same as the app" : name, name.equals(cur));
            if (!name.equals(cur)) b.setBackground(round(i < 0 ? withAlpha(t.ink, 18) : THEMES[i].card, 16));
            if (i >= 0 && !name.equals(cur)) b.setTextColor(THEMES[i].ink);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(42));
            lp.setMargins(0, dp(i < 0 ? 12 : 6), 0, 0);
            box.addView(b, lp);
            b.setOnClickListener(v -> {
                prefs.edit().putString("widget_theme", name).apply();
                Theme wt = widgetTheme();
                MusicWidget.setTheme(this, wt.name, wt.bg, wt.acc, wt.acc2, wt.ink, wt.light, prefs.getBoolean("theme_fx", true));
                toast(name.isEmpty() ? "Widgets follow the app's theme" : "Widgets: " + name);
                dlg[0].dismiss();
                if (after != null) after.run();
            });
        }
        dlg[0] = showCard(box);
    }

    void showThemes() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(12));
        box.setBackground(round(t.card, 24));
        box.addView(label("Choose a look", t.ink, 20, true));
        TextView sub = label("Pick the colours you like best.", t.mute, 14, false);
        sub.setPadding(0, dp(2), 0, dp(12));
        box.addView(sub);

        final AlertDialog[] dlg = new AlertDialog[1];
        Button custom = pill(icText(R.drawable.ic_edit, "Customize more…"), true);
        custom.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); showCustomize(); });
        LinearLayout.LayoutParams cpl = new LinearLayout.LayoutParams(-1, dp(44));
        cpl.setMargins(0, 0, 0, dp(10));
        box.addView(custom, cpl);
        final boolean genreOn = false;
        android.widget.CheckBox moving = new android.widget.CheckBox(this);
        moving.setText("Moving backgrounds (Matrix rain, floating cards; the newer themes stay still)");
        moving.setTextColor(t.ink);
        moving.setButtonTintList(android.content.res.ColorStateList.valueOf(t.acc));
        moving.setChecked(prefs.getBoolean("theme_fx", true));
        moving.setOnCheckedChangeListener((cb, on) -> { prefs.edit().putBoolean("theme_fx", on).apply(); buildUi(); });
        box.addView(moving);
        android.widget.CheckBox pixelBox = new android.widget.CheckBox(this);
        pixelBox.setText("Pixel letters in Wild cards");
        pixelBox.setTextColor(t.ink);
        pixelBox.setButtonTintList(android.content.res.ColorStateList.valueOf(t.acc));
        pixelBox.setChecked(prefs.getBoolean("pixel_font", true));
        pixelBox.setOnCheckedChangeListener((cb, on) -> { prefs.edit().putBoolean("pixel_font", on).apply(); buildUi(); });
        box.addView(pixelBox);
        String wn = prefs.getString("widget_theme", "");
        Button wBtn = pill("Widgets: " + (wn.isEmpty() ? "same as the app" : wn), false);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-1, dp(44));
        wl.setMargins(0, dp(6), 0, dp(10));
        box.addView(wBtn, wl);
        wBtn.setOnClickListener(v -> pickWidgetTheme(() -> {
            String n2 = prefs.getString("widget_theme", "");
            wBtn.setText("Widgets: " + (n2.isEmpty() ? "same as the app" : n2));
        }));
        final int curIdx = genreOn ? -1 : prefs.getInt("theme", 0);
        for (int i = 0; i < THEMES.length; i++) {
            final int idx = i;
            Theme th = THEMES[i];
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(10), dp(10), dp(10));
            row.setBackground(round(i == curIdx ? withAlpha(t.acc, 40) : Color.TRANSPARENT, 16));
            LinearLayout swatch = new LinearLayout(this);
            swatch.setGravity(Gravity.CENTER);
            swatch.setBackground(round(th.bg, 12));
            View dot = new View(this);
            GradientDrawable dg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{th.acc2, th.acc});
            dg.setShape(GradientDrawable.OVAL);
            dot.setBackground(dg);
            swatch.addView(dot, new LinearLayout.LayoutParams(dp(22), dp(22)));
            if (th.light) swatch.setElevation(dp(2));
            row.addView(swatch, new LinearLayout.LayoutParams(dp(44), dp(44)));
            TextView name = label(th.name, t.ink, 16, i == curIdx);
            name.setPadding(dp(14), 0, 0, 0);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            if (i == curIdx) row.addView(label(ic(R.drawable.ic_check), t.acc, 18, true));
            row.setOnClickListener(v -> {
                prefs.edit().putInt("theme", idx).putBoolean("genre_theme", false).apply();
                t = makeTheme();
                if (dlg[0] != null) dlg[0].dismiss();
                buildUi();
            });
            box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        dlg[0] = new AlertDialog.Builder(this).setView(scroll).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) dlg[0].getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    // ---------- song list / grid ----------
    int tileTop(long id) { return shiftHue(t.acc2, (id % 6) * 14f - 35f); }
    int tileBottom(long id) { return shiftHue(t.acc, (id % 5) * 12f - 24f); }

    static String initial(String s) {
        return s == null || s.isEmpty() ? "?" : s.substring(0, 1).toUpperCase(Locale.ROOT);
    }

    class SongAdapter extends BaseAdapter {
        public int getCount() { return shown.size(); }
        public Object getItem(int i) { return shown.get(i); }
        public long getItemId(int i) { return shown.get(i).id; }

        public View getView(int i, View convert, ViewGroup parent) {
            return grid && !reorder ? gridItem(i, convert) : listItem(i, convert);
        }

        FrameLayout artBox(int size, float radius, float textSize) {
            FrameLayout f = new FrameLayout(MainActivity.this);
            TextView badge = label("", Color.WHITE, textSize, true);
            badge.setGravity(Gravity.CENTER);
            f.addView(badge, new FrameLayout.LayoutParams(-1, -1));
            ImageView iv = new ImageView(MainActivity.this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            f.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            roundClip(f, radius);
            return f;
        }

        TextView heart() {
            TextView h = label(ic(R.drawable.n_heart), t.mute, 20, false);
            h.setGravity(Gravity.CENTER);
            h.setFocusable(false);
            return h;
        }

        View listItem(int i, View convert) {
            LinearLayout row;
            if (convert == null || convert.getTag() == null || !"row".equals(((Object[]) convert.getTag())[0])) {
                row = new LinearLayout(MainActivity.this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(7), dp(4), dp(7));
                FrameLayout art = artBox(dp(48), 12, 17);
                row.addView(art, new LinearLayout.LayoutParams(dp(48), dp(48)));
                LinearLayout texts = new LinearLayout(MainActivity.this);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.setPadding(dp(14), 0, dp(4), 0);
                TextView title = label("", t.ink, 16, false);
                title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.END);
                TextView artist = label("", t.mute, 13, false);
                artist.setSingleLine(true);
                artist.setEllipsize(TextUtils.TruncateAt.END);
                texts.addView(title); texts.addView(artist);
                row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView h = heart();
                row.addView(h, new LinearLayout.LayoutParams(dp(44), dp(44)));
                TextView up = label(ic(R.drawable.ic_up), t.ink, 20, true);
                TextView down = label(ic(R.drawable.ic_down), t.ink, 20, true);
                for (TextView a : new TextView[]{up, down}) {
                    a.setGravity(Gravity.CENTER);
                    a.setFocusable(false);
                    row.addView(a, new LinearLayout.LayoutParams(dp(42), dp(44)));
                }
                row.setTag(new Object[]{"row", art, title, artist, h, up, down});
            } else row = (LinearLayout) convert;
            Object[] v = (Object[]) row.getTag();
            bind(shown.get(i), (FrameLayout) v[1], (TextView) v[2], (TextView) v[3], (TextView) v[4], dp(96));
            TextView up = (TextView) v[5], down = (TextView) v[6];
            up.setVisibility(reorder ? View.VISIBLE : View.GONE);
            down.setVisibility(reorder ? View.VISIBLE : View.GONE);
            ((TextView) v[4]).setVisibility(reorder ? View.GONE : View.VISIBLE);
            up.setTextColor(i > 0 ? t.ink : withAlpha(t.mute, 70));
            down.setTextColor(i < shown.size() - 1 ? t.ink : withAlpha(t.mute, 70));
            final int pos = i;
            up.setOnClickListener(x -> moveShown(pos, -1));
            down.setOnClickListener(x -> moveShown(pos, 1));
            ((TextView) v[3]).setText(shown.get(i).artist + "  ·  " + fmt(shown.get(i).duration));
            android.graphics.drawable.Drawable sk = reorder ? null : songSkin(shown.get(i), i, isCurrent(shown.get(i)), true);
            if (sk != null) {
                row.setPadding(dp(14), dp(10), dp(cardLook() ? 30 : 12), dp(10)); // room for the corner
                row.setBackground(sk);
                skinText(shown.get(i), i, isCurrent(shown.get(i)), (TextView) v[2], (TextView) v[3], (TextView) v[4]);
                return row;
            }
            row.setPadding(dp(10), dp(7), dp(4), dp(7));
            row.setBackground(isCurrent(shown.get(i)) ? round(withAlpha(t.acc, 36), 16) : null);
            return row;
        }

        View gridItem(int i, View convert) {
            LinearLayout card;
            if (convert == null || convert.getTag() == null || !"card".equals(((Object[]) convert.getTag())[0])) {
                card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(10), dp(10), dp(10), dp(10));
                int w = (getResources().getDisplayMetrics().widthPixels - dp(36)) / gridCols() - dp(20);
                FrameLayout art = artBox(w, 14, 40);
                card.addView(art, new LinearLayout.LayoutParams(-1, Math.max(w, dp(100))));
                LinearLayout line = new LinearLayout(MainActivity.this);
                line.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout texts = new LinearLayout(MainActivity.this);
                texts.setOrientation(LinearLayout.VERTICAL);
                TextView title = label("", t.ink, 15, true);
                title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.END);
                TextView artist = label("", t.mute, 13, false);
                artist.setSingleLine(true);
                artist.setEllipsize(TextUtils.TruncateAt.END);
                texts.addView(title); texts.addView(artist);
                line.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView h = heart();
                line.addView(h, new LinearLayout.LayoutParams(dp(40), dp(44)));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, dp(6), 0, 0);
                card.addView(line, lp);
                card.setTag(new Object[]{"card", art, title, artist, h});
            } else card = (LinearLayout) convert;
            Object[] v = (Object[]) card.getTag();
            Song s = shown.get(i);
            bind(s, (FrameLayout) v[1], (TextView) v[2], (TextView) v[3], (TextView) v[4], dp(240));
            android.graphics.drawable.Drawable sk = songSkin(s, i, isCurrent(s), false);
            if (sk != null) { // each theme has its own look: a playing card, a chess square, a neon sign…
                if (cardLook()) card.setPadding(dp(12), dp(30), dp(12), dp(30));
                else card.setPadding(dp(14), dp(14), dp(14), dp(12));
                card.setBackground(sk);
                skinText(s, i, isCurrent(s), (TextView) v[2], (TextView) v[3], (TextView) v[4]);
                return card;
            }
            card.setPadding(dp(10), dp(10), dp(10), dp(10));
            GradientDrawable bg = round(t.card, 18);
            if (isCurrent(s)) bg.setStroke(dp(2), t.acc);
            card.setBackground(bg);
            return card;
        }

        void bind(Song s, FrameLayout art, TextView title, TextView artist, TextView h, int px) {
            boolean isCur = isCurrent(s);
            TextView badge = (TextView) art.getChildAt(0);
            ImageView iv = (ImageView) art.getChildAt(1);
            badge.setBackground(grad(tileTop(s.id), tileBottom(s.id), 0));
            badge.setText(initial(s.title));
            showArt(s, iv, px);
            title.setText(isCur && isPlaying() ? TextUtils.concat(icon(R.drawable.ic_music, 1.0f), " ", s.title) : s.title);
            title.setTextColor(isCur ? t.acc : t.ink);
            if (mode == ADDED && s.added > 0)
                artist.setText(s.artist + "  ·  added " + android.text.format.DateUtils.getRelativeTimeSpanString(s.added * 1000, System.currentTimeMillis(), android.text.format.DateUtils.DAY_IN_MILLIS));
            else artist.setText(s.artist);
            boolean f = favs.contains(s.id);
            h.setText(ic(f ? R.drawable.n_heart_on : R.drawable.n_heart));
            h.setTextColor(f ? t.acc : t.mute);
            h.setOnClickListener(v -> { toggleFav(s); if (favs.contains(s.id)) heartBurst(v, t.acc); else pop(v); });
        }

        boolean isCurrent(Song s) { Song c = cur(); return c != null && c.id == s.id; }
    }

    class AlbumAdapter extends BaseAdapter {
        public int getCount() { return albumsShown.size() + 1; }
        public Object getItem(int i) { return i == 0 ? null : albumsShown.get(i - 1); }
        public long getItemId(int i) { return i; }

        public View getView(int i, View convert, ViewGroup parent) {
            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(10), dp(10), dp(10), dp(12));
            card.setBackground(round(t.card, 18));
            int w = (getResources().getDisplayMetrics().widthPixels - dp(36)) / gridCols() - dp(20);
            if (i == 0) {
                TextView plus = label("＋", t.acc, 44, false);
                plus.setGravity(Gravity.CENTER);
                GradientDrawable g = round(Color.TRANSPARENT, 14);
                g.setStroke(dp(2), withAlpha(t.acc, 160), dp(8), dp(6));
                plus.setBackground(g);
                card.addView(plus, new LinearLayout.LayoutParams(-1, Math.max(w, dp(100))));
                TextView n = label("New album", t.ink, 15, true);
                n.setPadding(0, dp(8), 0, 0);
                card.addView(n);
                card.addView(label("Make your own", t.mute, 13, false));
                return card;
            }
            Album a = albumsShown.get(i - 1);
            List<Song> songs = songsOf(a);
            // 2x2 mosaic of the first covers
            GridLayout mosaic = new GridLayout(MainActivity.this);
            mosaic.setColumnCount(2);
            mosaic.setRowCount(2);
            int half = Math.max(w, dp(100)) / 2;
            for (int k = 0; k < 4; k++) {
                FrameLayout cell = new FrameLayout(MainActivity.this);
                TextView badge = label("", Color.WHITE, 22, true);
                badge.setGravity(Gravity.CENTER);
                long seed = k < songs.size() ? songs.get(k).id : a.name.hashCode() + k;
                badge.setBackground(grad(tileTop(Math.abs(seed)), tileBottom(Math.abs(seed)), 0));
                if (k == 0) badge.setText(initial(a.name));
                cell.addView(badge, new FrameLayout.LayoutParams(-1, -1));
                if (k < songs.size()) {
                    ImageView iv = new ImageView(MainActivity.this);
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    cell.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                    showArt(songs.get(k), iv, dp(120));
                }
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = half; lp.height = half;
                mosaic.addView(cell, lp);
            }
            roundClip(mosaic, 14);
            card.addView(mosaic, new LinearLayout.LayoutParams(half * 2, half * 2));
            TextView n = label(a.name, t.ink, 15, true);
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            n.setPadding(0, dp(8), 0, 0);
            card.addView(n);
            card.addView(label(songs.size() + (songs.size() == 1 ? " song" : " songs") + (a.smart ? "  ·  smart" : a.user ? "  ·  yours" : a.creator ? "  ·  creator" : "  ·  style"), t.mute, 13, false));
            return card;
        }
    }

    // ---------- games ----------
    /** Where you were before opening a game, to go back there. */
    int beforeGame = SONGS;

    /** The games, in a small menu. Nothing loads until you tap one. */
    void showGamesSheet() {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = cardBox();
        box.addView(label("Games", t.ink, 20, true));
        String[][] games = {
                {"wrapped", "Your Wrapped", Wrapped.line(this)},
                {"guess", "Guess the Song", "Hear a clip of one of your songs and pick the title"},
                {"chess", "Chess", "Play a friend, the computer, or the tournament"},
                {"pet", "My pet", "Feed it and play with it every day"},
        };
        int[] icons = {R.drawable.ic_auto, R.drawable.ic_music, R.drawable.ic_chess, R.drawable.n_heart_on};
        for (int i = 0; i < games.length; i++) {
            final String key = games[i][0];
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(10), dp(10), dp(10));
            row.setBackground(round(withAlpha(t.ink, 14), 16));
            TextView ic = label(ic(icons[i]), Color.WHITE, 22, true);
            ic.setGravity(Gravity.CENTER);
            ic.setBackground(grad(t.acc2, t.acc, 14));
            row.addView(ic, new LinearLayout.LayoutParams(dp(46), dp(46)));
            LinearLayout tx = new LinearLayout(this);
            tx.setOrientation(LinearLayout.VERTICAL);
            tx.setPadding(dp(12), 0, 0, 0);
            tx.addView(label(games[i][1], t.ink, 16, true));
            tx.addView(label(games[i][2], t.mute, 12, false));
            row.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, dp(10), 0, 0);
            box.addView(row, lp);
            bounce(row);
            row.setOnClickListener(v -> {
                dlg[0].dismiss();
                if (key.equals("wrapped")) Wrapped.open(this);
                else if (key.equals("pet")) showPetCare();
                else { if (mode != GAME) beforeGame = mode == ALBUM ? ALBUMS : mode; openGame(key); }
            });
        }
        dlg[0] = showCard(box);
    }

    View buildGamesMenu() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(16));
        sv.addView(box);
        box.addView(label("Mini games", t.ink, 22, true));
        TextView sub = label("Take a break and play.", t.mute, 14, false);
        sub.setPadding(0, 0, 0, dp(10));
        box.addView(sub);
        String[][] games = {
                {"wrapped", "Your Wrapped", Wrapped.line(this), "wrapped"},
                {"music", "Guess the Song", "Hear a short clip of one of your songs and pick the right title.", "guess"},
                {"chess", "Chess", "Play a friend on another phone, over the internet, or on this phone.", "chess"},
                {"pet", "My pet", "Feed your pet and play with it every day to keep your streak.", "pet"},
        };
        for (String[] g : games) {
            LinearLayout card = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(14), dp(14), dp(14));
            card.setBackground(round(t.card, 20));
            TextView icon = label(ic(g[0].equals("wrapped") ? R.drawable.ic_auto : g[0].equals("music") ? R.drawable.ic_music : g[0].equals("grid") ? R.drawable.ic_grid
                    : g[0].equals("chess") ? R.drawable.ic_chess : g[0].equals("pet") ? R.drawable.n_heart_on : R.drawable.ic_games), Color.WHITE, 26, true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(grad(t.acc2, t.acc, 16));
            card.addView(icon, new LinearLayout.LayoutParams(dp(56), dp(56)));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(14), 0, 0, 0);
            texts.addView(label(g[1], t.ink, 17, true));
            texts.addView(label(g[2], t.mute, 13, false));
            int best = prefs.getInt("best_" + g[3], -1);
            if (best >= 0) {
                TextView b = label((g[3].equals("memory") ? "Best: " + best + " moves" : "Best: " + best), t.acc, 12, true);
                b.setPadding(0, dp(4), 0, 0);
                texts.addView(b);
            }
            card.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, 0, 0, dp(12));
            box.addView(card, lp);
            if (g[3].equals("pet")) {
                PetCare pc = new PetCare(this);
                if (pc.adopted) {
                    TextView st = label(pc.status() + (pc.alive ? "  ·  streak " + pc.streak : ""), pc.sad() || !pc.alive ? 0xFFFF6B6B : t.acc, 12, true);
                    st.setPadding(0, dp(4), 0, 0);
                    texts.addView(st);
                }
                card.setOnClickListener(v -> showPetCare());
            } else if (g[3].equals("wrapped")) card.setOnClickListener(v -> Wrapped.open(this));
            else card.setOnClickListener(v -> openGame(g[3]));
            bounce(card);
        }
        return sv;
    }

    void openGame(String which) {
        mode = GAME;
        content.removeAllViews();
        search.setVisibility(View.GONE);
        updateBar();
        emptyView.setVisibility(View.GONE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(4), dp(16), dp(12));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = label("‹ Back", t.ink, 16, true);
        back.setPadding(0, dp(8), dp(12), dp(8));
        back.setOnClickListener(v -> setMode(beforeGame));
        top.addView(back, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView score = label("", t.acc, 16, true);
        top.addView(score);
        box.addView(top);
        content.addView(box);
        if (which.equals("guess")) guessGame(box, score);
        else if (which.equals("chess")) chessGame(box, score);
        else memoryGame(box, score);
        updateNav();
    }

    void saveBest(String game, int value, boolean lowerIsBetter) {
        int best = prefs.getInt("best_" + game, -1);
        if (best < 0 || (lowerIsBetter ? value < best : value > best)) prefs.edit().putInt("best_" + game, value).apply();
    }

    // Guess the Song
    void guessGame(LinearLayout box, TextView scoreView) {
        if (all.size() < 4) {
            TextView msg = label("You need at least 4 songs on your phone to play this one.", t.mute, 16, false);
            msg.setPadding(0, dp(30), 0, 0);
            box.addView(msg);
            return;
        }
        pauseMain();
        final int ROUNDS = 10;
        final int[] round = {0}, score = {0};
        final MediaPlayer[] gp = {null};
        final Runnable[] stopClip = {null};

        TextView title = label("Guess the Song", t.ink, 22, true);
        TextView info = label("", t.mute, 14, false);
        RecordView disc = new RecordView(this);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(96), dp(96));
        dl.gravity = Gravity.CENTER_HORIZONTAL;
        dl.setMargins(0, dp(8), 0, dp(10));
        // the four answers in a 2 x 2 grid that shares the space left on screen, so nothing needs scrolling
        LinearLayout options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        LinearLayout[] rows = new LinearLayout[2];
        for (int r = 0; r < 2; r++) {
            rows[r] = new LinearLayout(this);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, 0, 1f);
            rl.setMargins(0, 0, 0, dp(8));
            options.addView(rows[r], rl);
        }
        Button nextBtn = pill("Next ›", true);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, dp(48));
        nl.setMargins(0, dp(2), 0, 0);
        box.addView(title);
        box.addView(info);
        box.addView(disc, dl);
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, 0, 1f);
        box.addView(options, ol);
        box.addView(nextBtn, nl);
        final List<Button> optButtons = new ArrayList<>();

        Runnable release = () -> {
            if (stopClip[0] != null) handler.removeCallbacks(stopClip[0]);
            if (gp[0] != null) { try { gp[0].release(); } catch (Exception ignored) { } gp[0] = null; }
            disc.setSpinning(false);
        };
        gameCleanup = release;

        final Runnable[] startRound = new Runnable[1];
        startRound[0] = () -> {
            release.run();
            rows[0].removeAllViews(); rows[1].removeAllViews(); optButtons.clear();
            options.setVisibility(View.VISIBLE);
            nextBtn.setVisibility(View.INVISIBLE);
            if (round[0] >= ROUNDS) {
                saveBest("guess", score[0], false);
                title.setText("You got " + score[0] + " / " + ROUNDS + "!");
                info.setText(score[0] >= 8 ? "You really know your music." : score[0] >= 5 ? "Nice ears!" : "Keep listening and try again.");
                disc.setArt(null);
                options.setVisibility(View.INVISIBLE);
                nextBtn.setText("Play again");
                nextBtn.setVisibility(View.VISIBLE);
                nextBtn.setOnClickListener(v -> { round[0] = 0; score[0] = 0; title.setText("Guess the Song"); startRound[0].run(); });
                return;
            }
            round[0]++;
            scoreView.setText("Score " + score[0]);
            info.setText("Round " + round[0] + " of " + ROUNDS + "  ·  listen…");
            List<Song> pick = new ArrayList<>(all);
            Collections.shuffle(pick, random);
            Song answer = pick.get(0);
            List<Song> choices = new ArrayList<>(pick.subList(0, 4));
            Collections.shuffle(choices, random);
            disc.setArt(null);
            // play a 10 second clip from the middle of the song
            try {
                MediaPlayer mp = new MediaPlayer();
                mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                mp.setDataSource(this, answer.uri);
                mp.prepare();
                int d = mp.getDuration();
                mp.seekTo((int) (d * (0.25 + random.nextDouble() * 0.35)));
                mp.start();
                gp[0] = mp;
                disc.setSpinning(true);
                stopClip[0] = () -> { if (gp[0] != null) { try { gp[0].pause(); } catch (Exception ignored) { } } disc.setSpinning(false); };
                handler.postDelayed(stopClip[0], 10000);
            } catch (Exception e) {
                info.setText("Round " + round[0] + " of " + ROUNDS + "  ·  couldn't play this clip");
            }
            for (Song c : choices) {
                Button b = new Button(this);
                b.setAllCaps(false);
                b.setText(c.title + (c.artist.equals("Unknown artist") ? "" : "\n" + c.artist));
                b.setTextColor(t.ink);
                b.setTextSize(14);
                b.setMaxLines(4);
                b.setEllipsize(android.text.TextUtils.TruncateAt.END);
                b.setGravity(Gravity.CENTER);
                b.setPadding(dp(10), dp(6), dp(10), dp(6));
                b.setMinHeight(0); b.setMinimumHeight(0);
                b.setStateListAnimator(null);
                b.setBackground(round(t.card, 16));
                int idx = optButtons.size();
                LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -1, 1f);
                if (idx % 2 == 0) bl.setMargins(0, 0, dp(4), 0); else bl.setMargins(dp(4), 0, 0, 0);
                rows[idx / 2].addView(b, bl);
                optButtons.add(b);
                b.setOnClickListener(v -> {
                    if (nextBtn.getVisibility() == View.VISIBLE) return;
                    boolean right = c == answer;
                    if (right) score[0]++;
                    scoreView.setText("Score " + score[0]);
                    info.setText(right ? "Correct! ✓" : "Not quite. It was \"" + answer.title + "\"");
                    for (int k = 0; k < optButtons.size(); k++) {
                        Button ob = optButtons.get(k);
                        Song os = choices.get(k);
                        if (os == answer) { ob.setBackground(round(withAlpha(Color.parseColor("#2ED47A"), 90), 16)); }
                        else if (ob == b) { ob.setBackground(round(withAlpha(Color.parseColor("#FF4F4F"), 90), 16)); }
                    }
                    loadArt(answer, dp(200), disc::setArt);
                    nextBtn.setText(round[0] >= ROUNDS ? "See score" : "Next ›");
                    nextBtn.setVisibility(View.VISIBLE);
                    nextBtn.setOnClickListener(v2 -> startRound[0].run());
                });
            }
        };
        startRound[0].run();
    }

    // Memory Match
    void memoryGame(LinearLayout box, TextView scoreView) {
        box.addView(label("Memory Match", t.ink, 22, true));
        TextView info = label("Find all 8 pairs.", t.mute, 14, false);
        info.setPadding(0, 0, 0, dp(10));
        box.addView(info);
        final String[] symbols = {"♪", "♫", "★", "♥", "☀", "☂", "⚡", "✿"};
        final int[] colors = {t.acc, t.acc2, shiftHue(t.acc, 60), shiftHue(t.acc, 120), shiftHue(t.acc, 180),
                shiftHue(t.acc, 240), shiftHue(t.acc2, 90), shiftHue(t.acc2, 200)};
        GridLayout g = new GridLayout(this);
        g.setColumnCount(4);
        g.setRowCount(4);
        box.addView(g, new LinearLayout.LayoutParams(-1, -2));
        Button again = pill("Play again", true);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, dp(48));
        al.setMargins(0, dp(12), 0, 0);
        box.addView(again, al);

        final int[] deck = new int[16];
        final boolean[] done = new boolean[16];
        final int[] state = {-1, -1, 0, 0}; // first, second, moves, pairs
        final boolean[] busy = {false};
        final TextView[] cards = new TextView[16];
        int size = (getResources().getDisplayMetrics().widthPixels - dp(32)) / 4 - dp(8);

        Runnable deal = () -> {
            List<Integer> l = new ArrayList<>();
            for (int i = 0; i < 8; i++) { l.add(i); l.add(i); }
            Collections.shuffle(l, random);
            for (int i = 0; i < 16; i++) {
                deck[i] = l.get(i);
                done[i] = false;
                cards[i].setText("");
                cards[i].setBackground(grad(withAlpha(t.acc2, 120), withAlpha(t.acc, 160), 14));
                cards[i].setAlpha(1f);
            }
            state[0] = -1; state[1] = -1; state[2] = 0; state[3] = 0;
            scoreView.setText("Moves 0");
            info.setText("Find all 8 pairs.");
            again.setVisibility(View.GONE);
        };

        for (int i = 0; i < 16; i++) {
            final int idx = i;
            TextView c = label("", Color.WHITE, 30, true);
            c.setGravity(Gravity.CENTER);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = size; lp.height = size;
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            g.addView(c, lp);
            cards[i] = c;
            c.setOnClickListener(v -> {
                if (busy[0] || done[idx] || idx == state[0]) return;
                c.setText(symbols[deck[idx]]);
                c.setBackground(round(colors[deck[idx]], 14));
                if (state[0] < 0) { state[0] = idx; return; }
                state[1] = idx;
                state[2]++;
                scoreView.setText("Moves " + state[2]);
                int a = state[0], b = state[1];
                if (deck[a] == deck[b]) {
                    done[a] = true; done[b] = true;
                    state[3]++;
                    state[0] = -1; state[1] = -1;
                    if (state[3] == 8) {
                        saveBest("memory", state[2], true);
                        info.setText("You found them all in " + state[2] + " moves! Best: " + prefs.getInt("best_memory", state[2]));
                        again.setVisibility(View.VISIBLE);
                    }
                } else {
                    busy[0] = true;
                    handler.postDelayed(() -> {
                        for (int k : new int[]{a, b}) {
                            cards[k].setText("");
                            cards[k].setBackground(grad(withAlpha(t.acc2, 120), withAlpha(t.acc, 160), 14));
                        }
                        state[0] = -1; state[1] = -1;
                        busy[0] = false;
                    }, 700);
                }
            });
        }
        again.setOnClickListener(v -> deal.run());
        deal.run();
        gameCleanup = () -> busy[0] = true;
    }
}
