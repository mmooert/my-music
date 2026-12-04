package com.mymusic.app;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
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
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity {

    // ---------- themes ----------
    static class Theme {
        final String name; final int bg, card, ink, mute, acc, acc2; final boolean light;
        Theme(String name, String bg, String card, String ink, String mute, String acc, String acc2, boolean light) {
            this.name = name; this.bg = Color.parseColor(bg); this.card = Color.parseColor(card);
            this.ink = Color.parseColor(ink); this.mute = Color.parseColor(mute);
            this.acc = Color.parseColor(acc); this.acc2 = Color.parseColor(acc2); this.light = light;
        }
    }

    static final Theme[] THEMES = {
            new Theme("Sunset", "#1B1024", "#2A1A36", "#FBEEF3", "#BFA3C4", "#FF4F6D", "#FF8A5C", false),
            new Theme("Midnight green", "#0F1412", "#1C2420", "#EEF6F1", "#93A89C", "#2ED47A", "#9BE15D", false),
            new Theme("Ocean", "#0B1A2C", "#142A44", "#EAF4FF", "#8EA9C6", "#2F9BFF", "#3FE0D0", false),
            new Theme("Purple haze", "#140F26", "#221A3D", "#F1ECFF", "#A89CC9", "#9B6BFF", "#E46BFF", false),
            new Theme("Gold", "#151311", "#25211C", "#FFF6E6", "#B8A88E", "#F5B700", "#FF7A00", false),
            new Theme("Candy (light)", "#FFF4F7", "#FFFFFF", "#2A1230", "#8A6C8C", "#FF4F8B", "#FF9A5C", true),
            new Theme("Mint (light)", "#F1FBF6", "#FFFFFF", "#10261C", "#5F7D6E", "#0FA968", "#33C4C4", true),
            new Theme("Paper (light)", "#F6F4EF", "#FFFFFF", "#1C1B19", "#77736B", "#1C1B19", "#5A5650", true),
    };

    Theme t = THEMES[0];
    boolean grid = false;

    static class Song {
        long id; String title; String artist; long duration; Uri uri;
    }

    final List<Song> all = new ArrayList<>();
    final List<Song> shown = new ArrayList<>();
    int current = -1;
    boolean shuffle = false, repeat = false, loaded = false, noPermission = false;
    String query = "";
    MediaPlayer player;
    final Handler handler = new Handler(Looper.getMainLooper());
    final Random random = new Random();
    SharedPreferences prefs;

    TextView nowTitle, nowArtist, timeCur, timeDur, countView, emptyView;
    Button playBtn, shufBtn, repBtn;
    SeekBar seek;
    GridView songsView;
    SongAdapter adapter;
    RecordView record;
    boolean userSeeking = false;

    int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    GradientDrawable grad(int a, int b, float radius) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{a, b});
        g.setCornerRadius(dp(radius));
        return g;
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
        prefs = getPreferences(MODE_PRIVATE);
        int ti = prefs.getInt("theme", 0);
        t = THEMES[Math.max(0, Math.min(ti, THEMES.length - 1))];
        grid = prefs.getBoolean("grid", false);
        buildUi();
        if (hasPermission()) loadSongs();
        else askPermission();
        handler.post(ticker);
    }

    // ---------- permissions ----------
    String permName() {
        return Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    boolean hasPermission() {
        return checkSelfPermission(permName()) == PackageManager.PERMISSION_GRANTED;
    }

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
    protected void onResume() {
        super.onResume();
        if (!loaded && hasPermission()) { noPermission = false; loadSongs(); }
    }

    // ---------- find every song on the phone ----------
    void loadSongs() {
        all.clear();
        Uri collection = Build.VERSION.SDK_INT >= 29
                ? MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                : MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] cols = {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DURATION};
        String where = MediaStore.Audio.Media.IS_MUSIC + " != 0 AND " + MediaStore.Audio.Media.DURATION + " > 15000";
        try (Cursor c = getContentResolver().query(collection, cols, where, null,
                MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    Song s = new Song();
                    s.id = c.getLong(0);
                    s.title = c.getString(1) == null ? "Untitled" : c.getString(1);
                    s.artist = c.getString(2);
                    if (s.artist == null || s.artist.equals("<unknown>")) s.artist = "Unknown artist";
                    s.duration = c.getLong(3);
                    s.uri = ContentUris.withAppendedId(collection, s.id);
                    all.add(s);
                }
            }
        } catch (Exception ignored) { }
        loaded = true;
        filter(query);
        long last = prefs.getLong("last", -1);
        if (player == null) {
            for (int i = 0; i < all.size(); i++) if (all.get(i).id == last) { prepare(i, false); break; }
        }
        refresh();
    }

    void updateEmpty() {
        if (countView != null) countView.setText(!loaded ? "Looking for songs…"
                : all.size() + (all.size() == 1 ? " song" : " songs"));
        if (emptyView == null) return;
        if (noPermission) {
            emptyView.setText("My Music needs permission to find the songs on your phone.\n\nTap here to allow it.");
            emptyView.setOnClickListener(v -> {
                if (shouldShowRequestPermissionRationale(permName())) askPermission();
                else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            });
            emptyView.setVisibility(View.VISIBLE);
        } else if (loaded && all.isEmpty()) {
            emptyView.setOnClickListener(null);
            emptyView.setText("No songs found on this phone yet.\nMP3s you save will show up here automatically.");
            emptyView.setVisibility(View.VISIBLE);
        } else if (loaded && shown.isEmpty()) {
            emptyView.setOnClickListener(null);
            emptyView.setText("No songs match your search.");
            emptyView.setVisibility(View.VISIBLE);
        } else {
            emptyView.setVisibility(View.GONE);
        }
    }

    void filter(String q) {
        query = q;
        shown.clear();
        String needle = q.toLowerCase(Locale.ROOT).trim();
        for (Song s : all) {
            if (needle.isEmpty() || s.title.toLowerCase(Locale.ROOT).contains(needle)
                    || s.artist.toLowerCase(Locale.ROOT).contains(needle)) shown.add(s);
        }
        if (adapter != null) adapter.notifyDataSetChanged();
        updateEmpty();
    }

    // ---------- playback ----------
    void prepare(int index, boolean start) {
        if (all.isEmpty()) return;
        current = (index + all.size()) % all.size();
        Song s = all.get(current);
        if (player != null) player.release();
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
            return;
        }
        player.setOnCompletionListener(mp -> {
            if (repeat) { mp.seekTo(0); mp.start(); refresh(); }
            else next();
        });
        if (start) player.start();
        prefs.edit().putLong("last", s.id).apply();
        refresh();
    }

    boolean isPlaying() {
        try { return player != null && player.isPlaying(); } catch (Exception e) { return false; }
    }

    void toggle() {
        if (player == null) { if (!all.isEmpty()) prepare(Math.max(current, 0), true); return; }
        if (player.isPlaying()) player.pause(); else player.start();
        refresh();
    }

    void next() {
        if (all.isEmpty()) return;
        if (shuffle && all.size() > 1) {
            int n; do n = random.nextInt(all.size()); while (n == current);
            prepare(n, true);
        } else prepare(current + 1, true);
    }

    void prev() {
        if (player != null && player.getCurrentPosition() > 3000) { player.seekTo(0); return; }
        prepare(current - 1, true);
    }

    static String fmt(long ms) {
        long s = ms / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    void refresh() {
        Song s = current >= 0 && current < all.size() ? all.get(current) : null;
        nowTitle.setText(s == null ? "Nothing playing" : s.title);
        nowArtist.setText(s == null ? "Tap a song to start" : s.artist);
        boolean playing = isPlaying();
        playBtn.setText(playing ? "❚❚" : "▶");
        record.setSpinning(playing);
        if (player != null) {
            int d = player.getDuration();
            seek.setMax(Math.max(d, 1));
            timeDur.setText(fmt(d));
        }
        shufBtn.setTextColor(shuffle ? t.acc : t.mute);
        repBtn.setTextColor(repeat ? t.acc : t.mute);
        if (adapter != null) adapter.notifyDataSetChanged();
        updateEmpty();
    }

    final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (player != null && !userSeeking && seek != null) {
                try {
                    int pos = player.getCurrentPosition();
                    seek.setProgress(pos);
                    timeCur.setText(fmt(pos));
                } catch (Exception ignored) { }
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(ticker);
        if (record != null) record.setSpinning(false);
        if (player != null) { player.release(); player = null; }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() { moveTaskToBack(true); }

    // ---------- spinning record ----------
    class RecordView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ValueAnimator spin;
        RecordView(Context c) { super(c); }

        void setSpinning(boolean on) {
            if (on) {
                if (spin == null) {
                    spin = ValueAnimator.ofFloat(0f, 360f);
                    spin.setDuration(5000);
                    spin.setRepeatCount(ValueAnimator.INFINITE);
                    spin.setInterpolator(new LinearInterpolator());
                    spin.addUpdateListener(a -> setRotation(((float) a.getAnimatedValue() + base) % 360f));
                }
                if (!spin.isStarted()) { base = getRotation(); spin.start(); }
            } else if (spin != null && spin.isStarted()) {
                base = getRotation();
                spin.cancel();
                setRotation(base);
            }
        }
        float base = 0f;

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), cx = w / 2f, r = w / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.parseColor("#111014"));
            c.drawCircle(cx, cx, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, w / 120f));
            p.setColor(Color.parseColor("#2A272E"));
            for (float k = 0.88f; k > 0.45f; k -= 0.09f) c.drawCircle(cx, cx, r * k, p);
            p.setColor(withAlpha(Color.WHITE, 40));
            p.setStrokeWidth(w / 30f);
            c.drawArc(cx - r * 0.72f, cx - r * 0.72f, cx + r * 0.72f, cx + r * 0.72f, 200, 40, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(t.acc);
            c.drawCircle(cx, cx, r * 0.36f, p);
            p.setColor(t.acc2);
            c.drawArc(cx - r * 0.36f, cx - r * 0.36f, cx + r * 0.36f, cx + r * 0.36f, 0, 180, true, p);
            p.setColor(t.bg);
            c.drawCircle(cx, cx, r * 0.07f, p);
        }
    }

    // ---------- screen ----------
    TextView label(String text, int color, float size, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(color);
        v.setTextSize(size);
        if (bold) v.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return v;
    }

    Button pill(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(t.ink);
        b.setStateListAnimator(null);
        b.setBackground(round(t.card, 20));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(44));
        lp.setMargins(dp(8), 0, 0, 0);
        b.setLayoutParams(lp);
        return b;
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

    void buildUi() {
        if (record != null) record.setSpinning(false);
        applyWindowColors();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(t.bg);

        // header with a soft colour glow
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable glow = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(t.acc, t.light ? 60 : 90), t.bg});
        header.setBackground(glow);
        header.setPadding(dp(18), dp(22), dp(18), dp(6));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(label(greeting(), t.mute, 14, false));
        titles.addView(label("My Music", t.ink, 30, true));
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));
        Button layoutBtn = pill(grid ? "☰ List" : "▦ Grid");
        Button themeBtn = pill("● Theme");
        themeBtn.setTextColor(t.acc);
        top.addView(layoutBtn);
        top.addView(themeBtn);
        header.addView(top);

        countView = label("", t.mute, 13, false);
        countView.setPadding(0, dp(2), 0, 0);
        header.addView(countView);

        EditText search = new EditText(this);
        search.setHint("Search songs or artists");
        search.setHintTextColor(t.mute);
        search.setTextColor(t.ink);
        search.setText(query);
        search.setSingleLine(true);
        search.setBackground(round(t.card, 24));
        search.setPadding(dp(18), dp(12), dp(18), dp(12));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(0, dp(14), 0, dp(4));
        header.addView(search, sp);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) { }
            public void onTextChanged(CharSequence a, int b, int c, int d) { filter(a.toString()); }
            public void afterTextChanged(Editable e) { }
        });
        root.addView(header);

        layoutBtn.setOnClickListener(v -> {
            grid = !grid;
            prefs.edit().putBoolean("grid", grid).apply();
            buildUi();
        });
        themeBtn.setOnClickListener(v -> showThemes());

        emptyView = label("", t.mute, 16, false);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(dp(24), dp(40), dp(24), dp(40));
        emptyView.setVisibility(View.GONE);
        root.addView(emptyView, new LinearLayout.LayoutParams(-1, -2));

        songsView = new GridView(this);
        songsView.setNumColumns(grid ? 2 : 1);
        songsView.setHorizontalSpacing(dp(12));
        songsView.setVerticalSpacing(dp(grid ? 14 : 2));
        songsView.setPadding(dp(12), dp(6), dp(12), dp(12));
        songsView.setClipToPadding(false);
        songsView.setSelector(android.R.color.transparent);
        adapter = new SongAdapter();
        songsView.setAdapter(adapter);
        songsView.setOnItemClickListener((parent, view, pos, id) -> {
            Song s = shown.get(pos);
            int idx = all.indexOf(s);
            if (idx == current && player != null) toggle(); else prepare(idx, true);
        });
        root.addView(songsView, new LinearLayout.LayoutParams(-1, 0, 1f));

        // player panel
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable pg = new GradientDrawable();
        pg.setColor(t.card);
        pg.setCornerRadii(new float[]{dp(28), dp(28), dp(28), dp(28), 0, 0, 0, 0});
        panel.setBackground(pg);
        panel.setElevation(dp(12));
        panel.setPadding(dp(18), dp(16), dp(18), dp(16));

        LinearLayout nowRow = new LinearLayout(this);
        nowRow.setGravity(Gravity.CENTER_VERTICAL);
        record = new RecordView(this);
        nowRow.addView(record, new LinearLayout.LayoutParams(dp(62), dp(62)));
        LinearLayout nowTexts = new LinearLayout(this);
        nowTexts.setOrientation(LinearLayout.VERTICAL);
        nowTexts.setPadding(dp(14), 0, 0, 0);
        nowTitle = label("Nothing playing", t.ink, 17, true);
        nowTitle.setSingleLine(true);
        nowTitle.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        nowTitle.setMarqueeRepeatLimit(-1);
        nowTitle.setSelected(true);
        nowArtist = label("", t.mute, 14, false);
        nowArtist.setSingleLine(true);
        nowArtist.setEllipsize(TextUtils.TruncateAt.END);
        nowTexts.addView(nowTitle);
        nowTexts.addView(nowArtist);
        nowRow.addView(nowTexts, new LinearLayout.LayoutParams(0, -2, 1f));
        panel.addView(nowRow);

        seek = new SeekBar(this);
        seek.getProgressDrawable().setTint(t.acc);
        seek.getThumb().setTint(t.acc);
        LinearLayout.LayoutParams skp = new LinearLayout.LayoutParams(-1, -2);
        skp.setMargins(-dp(8), dp(10), -dp(8), 0);
        panel.addView(seek, skp);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean fromUser) { if (fromUser) timeCur.setText(fmt(p)); }
            public void onStartTrackingTouch(SeekBar b) { userSeeking = true; }
            public void onStopTrackingTouch(SeekBar b) {
                if (player != null) player.seekTo(b.getProgress());
                userSeeking = false;
            }
        });

        LinearLayout times = new LinearLayout(this);
        timeCur = label("0:00", t.mute, 12, false);
        timeDur = label("0:00", t.mute, 12, false);
        timeDur.setGravity(Gravity.END);
        times.addView(timeCur, new LinearLayout.LayoutParams(0, -2, 1f));
        times.addView(timeDur, new LinearLayout.LayoutParams(0, -2, 1f));
        panel.addView(times);

        LinearLayout ctl = new LinearLayout(this);
        ctl.setGravity(Gravity.CENTER);
        ctl.setPadding(0, dp(4), 0, 0);
        shufBtn = ctlButton("⤮", 22, false);
        Button prevBtn = ctlButton("⏮", 24, false);
        playBtn = ctlButton("▶", 24, true);
        Button nextBtn = ctlButton("⏭", 24, false);
        repBtn = ctlButton("↻", 24, false);
        ctl.addView(shufBtn); ctl.addView(prevBtn); ctl.addView(playBtn); ctl.addView(nextBtn); ctl.addView(repBtn);
        panel.addView(ctl);

        shufBtn.setOnClickListener(v -> { shuffle = !shuffle; refresh(); });
        repBtn.setOnClickListener(v -> { repeat = !repeat; refresh(); });
        prevBtn.setOnClickListener(v -> prev());
        nextBtn.setOnClickListener(v -> next());
        playBtn.setOnClickListener(v -> toggle());

        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        refresh();
    }

    Button ctlButton(String text, int size, boolean big) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(size);
        b.setAllCaps(false);
        b.setTextColor(big ? (t.light && t.acc == Color.parseColor("#1C1B19") ? Color.WHITE : Color.WHITE) : t.mute);
        b.setStateListAnimator(null);
        int s = dp(big ? 68 : 52);
        if (big) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{t.acc2, t.acc});
            g.setShape(GradientDrawable.OVAL);
            b.setBackground(g);
            b.setElevation(dp(6));
        } else {
            b.setBackgroundColor(Color.TRANSPARENT);
        }
        b.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        lp.setMargins(dp(6), 0, dp(6), 0);
        b.setLayoutParams(lp);
        return b;
    }

    // ---------- theme picker ----------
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
        for (int i = 0; i < THEMES.length; i++) {
            final int idx = i;
            Theme th = THEMES[i];
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(10), dp(10), dp(10));
            row.setBackground(round(th == t ? withAlpha(t.acc, 40) : Color.TRANSPARENT, 16));

            // little preview: background tile with the accent record on it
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

            TextView name = label(th.name, t.ink, 16, th == t);
            name.setPadding(dp(14), 0, 0, 0);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            if (th == t) row.addView(label("✓", t.acc, 18, true));

            row.setOnClickListener(v -> {
                t = THEMES[idx];
                prefs.edit().putInt("theme", idx).apply();
                if (dlg[0] != null) dlg[0].dismiss();
                buildUi();
            });
            box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        dlg[0] = new AlertDialog.Builder(this).setView(scroll).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null)
            dlg[0].getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    }

    // ---------- song list / grid ----------
    class SongAdapter extends BaseAdapter {
        public int getCount() { return shown.size(); }
        public Object getItem(int i) { return shown.get(i); }
        public long getItemId(int i) { return shown.get(i).id; }

        int tileTop(Song s) { return shiftHue(t.acc2, (s.id % 6) * 14f - 35f); }
        int tileBottom(Song s) { return shiftHue(t.acc, (s.id % 5) * 12f - 24f); }

        String initial(Song s) {
            return s.title.isEmpty() ? "?" : s.title.substring(0, 1).toUpperCase(Locale.ROOT);
        }

        public View getView(int i, View convert, ViewGroup parent) {
            return grid ? gridItem(i, convert) : listItem(i, convert);
        }

        View listItem(int i, View convert) {
            LinearLayout row;
            if (convert == null) {
                row = new LinearLayout(MainActivity.this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(8), dp(10), dp(8));
                TextView badge = label("", Color.WHITE, 17, true);
                badge.setGravity(Gravity.CENTER);
                row.addView(badge, new LinearLayout.LayoutParams(dp(48), dp(48)));
                LinearLayout texts = new LinearLayout(MainActivity.this);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.setPadding(dp(14), 0, 0, 0);
                TextView title = label("", t.ink, 16, false);
                title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.END);
                TextView artist = label("", t.mute, 13, false);
                artist.setSingleLine(true);
                artist.setEllipsize(TextUtils.TruncateAt.END);
                texts.addView(title); texts.addView(artist);
                row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
                row.setTag(new TextView[]{badge, title, artist});
            } else row = (LinearLayout) convert;

            TextView[] v = (TextView[]) row.getTag();
            Song s = shown.get(i);
            boolean isCur = isCurrent(s);
            v[0].setBackground(grad(tileTop(s), tileBottom(s), 12));
            v[0].setText(isCur && isPlaying() ? "♪" : initial(s));
            v[1].setText(s.title);
            v[1].setTextColor(isCur ? t.acc : t.ink);
            v[1].setTypeface(Typeface.create("sans-serif", isCur ? Typeface.BOLD : Typeface.NORMAL));
            v[2].setText(s.artist + "  ·  " + fmt(s.duration));
            row.setBackground(isCur ? round(withAlpha(t.acc, 36), 16) : null);
            return row;
        }

        View gridItem(int i, View convert) {
            LinearLayout card;
            if (convert == null) {
                card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(10), dp(10), dp(10), dp(12));
                TextView art = label("", Color.WHITE, 40, true);
                art.setGravity(Gravity.CENTER);
                int w = (getResources().getDisplayMetrics().widthPixels - dp(12 * 2 + 12)) / 2 - dp(20);
                card.addView(art, new LinearLayout.LayoutParams(-1, Math.max(w, dp(100))));
                TextView title = label("", t.ink, 15, true);
                title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.END);
                title.setPadding(0, dp(10), 0, 0);
                TextView artist = label("", t.mute, 13, false);
                artist.setSingleLine(true);
                artist.setEllipsize(TextUtils.TruncateAt.END);
                card.addView(title);
                card.addView(artist);
                card.setTag(new TextView[]{art, title, artist});
            } else card = (LinearLayout) convert;

            TextView[] v = (TextView[]) card.getTag();
            Song s = shown.get(i);
            boolean isCur = isCurrent(s);
            v[0].setBackground(grad(tileTop(s), tileBottom(s), 14));
            v[0].setText(isCur && isPlaying() ? "♪" : initial(s));
            v[1].setText(s.title);
            v[1].setTextColor(isCur ? t.acc : t.ink);
            v[2].setText(s.artist);
            GradientDrawable bg = round(t.card, 18);
            if (isCur) bg.setStroke(dp(2), t.acc);
            card.setBackground(bg);
            return card;
        }

        boolean isCurrent(Song s) {
            return current >= 0 && current < all.size() && all.get(current) == s;
        }
    }
}
