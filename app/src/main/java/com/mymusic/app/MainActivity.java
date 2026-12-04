package com.mymusic.app;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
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
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity {

    static final int BG = Color.parseColor("#1B1024");
    static final int CARD = Color.parseColor("#2A1A36");
    static final int INK = Color.parseColor("#FBEEF3");
    static final int MUTE = Color.parseColor("#BFA3C4");
    static final int ACC = Color.parseColor("#FF4F6D");
    static final int ACC2 = Color.parseColor("#FF8A5C");

    static class Song {
        long id; String title; String artist; long duration; Uri uri;
    }

    final List<Song> all = new ArrayList<>();
    final List<Song> shown = new ArrayList<>();
    int current = -1; // index into `all`
    boolean shuffle = false, repeat = false;
    MediaPlayer player;
    final Handler handler = new Handler(Looper.getMainLooper());
    final Random random = new Random();

    TextView nowTitle, nowArtist, timeCur, timeDur, countView, emptyView;
    Button playBtn, shufBtn, repBtn;
    SeekBar seek;
    ListView list;
    SongAdapter adapter;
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

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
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

    void askPermission() {
        requestPermissions(new String[]{permName()}, 1);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            loadSongs();
        } else {
            emptyView.setText("My Music needs permission to find the songs on your phone.\n\nTap here to allow it.");
            emptyView.setVisibility(View.VISIBLE);
            emptyView.setOnClickListener(v -> {
                if (shouldShowRequestPermissionRationale(permName())) askPermission();
                else {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", getPackageName(), null));
                    startActivity(i);
                }
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (all.isEmpty() && hasPermission()) loadSongs();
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
                    s.title = c.getString(1);
                    s.artist = c.getString(2);
                    if (s.artist == null || s.artist.equals("<unknown>")) s.artist = "Unknown artist";
                    s.duration = c.getLong(3);
                    s.uri = ContentUris.withAppendedId(collection, s.id);
                    all.add(s);
                }
            }
        } catch (Exception ignored) { }
        countView.setText(all.size() + (all.size() == 1 ? " song" : " songs"));
        filter("");
        emptyView.setOnClickListener(null);
        emptyView.setText("No songs found on this phone yet.\nMP3s you download will show up here automatically.");
        emptyView.setVisibility(all.isEmpty() ? View.VISIBLE : View.GONE);

        // restore the last song
        SharedPreferences p = getPreferences(MODE_PRIVATE);
        long last = p.getLong("last", -1);
        for (int i = 0; i < all.size(); i++) if (all.get(i).id == last) { prepare(i, false); break; }
    }

    void filter(String q) {
        shown.clear();
        String needle = q.toLowerCase(Locale.ROOT).trim();
        for (Song s : all) {
            if (needle.isEmpty() || s.title.toLowerCase(Locale.ROOT).contains(needle)
                    || s.artist.toLowerCase(Locale.ROOT).contains(needle)) shown.add(s);
        }
        adapter.notifyDataSetChanged();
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
            nowTitle.setText("Couldn't play this song");
            return;
        }
        player.setOnCompletionListener(mp -> {
            if (repeat) { mp.seekTo(0); mp.start(); }
            else next();
        });
        if (start) player.start();
        getPreferences(MODE_PRIVATE).edit().putLong("last", s.id).apply();
        refresh();
    }

    void toggle() {
        if (player == null) { if (!all.isEmpty()) prepare(0, true); return; }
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
        boolean playing = player != null && player.isPlaying();
        playBtn.setText(playing ? "❚❚" : "▶");
        if (player != null) {
            int d = player.getDuration();
            seek.setMax(Math.max(d, 1));
            timeDur.setText(fmt(d));
        }
        adapter.notifyDataSetChanged();
    }

    final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (player != null && !userSeeking) {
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
        if (player != null) { player.release(); player = null; }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // keep the music playing: go to the home screen instead of closing
        moveTaskToBack(true);
    }

    // ---------- screen ----------
    void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(18), dp(18), dp(18), 0);

        TextView h1 = new TextView(this);
        h1.setText("My Music");
        h1.setTextColor(INK);
        h1.setTextSize(30);
        h1.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(h1);

        countView = new TextView(this);
        countView.setTextColor(MUTE);
        countView.setTextSize(14);
        countView.setText("Looking for songs…");
        root.addView(countView);

        EditText search = new EditText(this);
        search.setHint("Search songs or artists");
        search.setHintTextColor(MUTE);
        search.setTextColor(INK);
        search.setSingleLine(true);
        search.setBackground(round(CARD, 24));
        search.setPadding(dp(18), dp(12), dp(18), dp(12));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(0, dp(14), 0, dp(10));
        root.addView(search, sp);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) { }
            public void onTextChanged(CharSequence a, int b, int c, int d) { filter(a.toString()); }
            public void afterTextChanged(Editable e) { }
        });

        emptyView = new TextView(this);
        emptyView.setTextColor(MUTE);
        emptyView.setTextSize(16);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(dp(20), dp(40), dp(20), dp(40));
        emptyView.setVisibility(View.GONE);
        root.addView(emptyView, new LinearLayout.LayoutParams(-1, -2));

        list = new ListView(this);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        adapter = new SongAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, pos, id) -> {
            Song s = shown.get(pos);
            int idx = all.indexOf(s);
            if (idx == current && player != null) toggle(); else prepare(idx, true);
        });
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));

        // player panel
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable pg = new GradientDrawable();
        pg.setColor(CARD);
        pg.setCornerRadii(new float[]{dp(26), dp(26), dp(26), dp(26), 0, 0, 0, 0});
        panel.setBackground(pg);
        panel.setPadding(dp(20), dp(16), dp(20), dp(18));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.setMargins(-dp(18), dp(8), -dp(18), 0);

        nowTitle = new TextView(this);
        nowTitle.setTextColor(INK);
        nowTitle.setTextSize(18);
        nowTitle.setTypeface(Typeface.DEFAULT_BOLD);
        nowTitle.setSingleLine(true);
        nowTitle.setEllipsize(TextUtils.TruncateAt.END);
        panel.addView(nowTitle);
        nowArtist = new TextView(this);
        nowArtist.setTextColor(MUTE);
        nowArtist.setTextSize(14);
        nowArtist.setSingleLine(true);
        panel.addView(nowArtist);

        seek = new SeekBar(this);
        seek.getProgressDrawable().setTint(ACC);
        seek.getThumb().setTint(ACC);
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
        timeCur = new TextView(this); timeCur.setTextColor(MUTE); timeCur.setTextSize(12); timeCur.setText("0:00");
        timeDur = new TextView(this); timeDur.setTextColor(MUTE); timeDur.setTextSize(12); timeDur.setText("0:00");
        timeDur.setGravity(Gravity.END);
        times.addView(timeCur, new LinearLayout.LayoutParams(0, -2, 1f));
        times.addView(timeDur, new LinearLayout.LayoutParams(0, -2, 1f));
        panel.addView(times);

        LinearLayout ctl = new LinearLayout(this);
        ctl.setGravity(Gravity.CENTER);
        ctl.setPadding(0, dp(8), 0, 0);
        shufBtn = ctlButton("⤮", 22, false);
        Button prevBtn = ctlButton("⏮", 24, false);
        playBtn = ctlButton("▶", 26, true);
        Button nextBtn = ctlButton("⏭", 24, false);
        repBtn = ctlButton("↻", 24, false);
        ctl.addView(shufBtn); ctl.addView(prevBtn); ctl.addView(playBtn); ctl.addView(nextBtn); ctl.addView(repBtn);
        panel.addView(ctl);

        shufBtn.setOnClickListener(v -> { shuffle = !shuffle; shufBtn.setTextColor(shuffle ? ACC : MUTE); });
        repBtn.setOnClickListener(v -> { repeat = !repeat; repBtn.setTextColor(repeat ? ACC : MUTE); });
        prevBtn.setOnClickListener(v -> prev());
        nextBtn.setOnClickListener(v -> next());
        playBtn.setOnClickListener(v -> toggle());

        root.addView(panel, pp);
        setContentView(root);
        refresh();
    }

    Button ctlButton(String label, int size, boolean big) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(size);
        b.setAllCaps(false);
        b.setTextColor(big ? Color.WHITE : MUTE);
        b.setStateListAnimator(null);
        int s = dp(big ? 72 : 54);
        if (big) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{ACC2, ACC});
            g.setShape(GradientDrawable.OVAL);
            b.setBackground(g);
        } else {
            b.setBackgroundColor(Color.TRANSPARENT);
        }
        b.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        lp.setMargins(dp(6), 0, dp(6), 0);
        b.setLayoutParams(lp);
        return b;
    }

    class SongAdapter extends BaseAdapter {
        public int getCount() { return shown.size(); }
        public Object getItem(int i) { return shown.get(i); }
        public long getItemId(int i) { return shown.get(i).id; }

        public View getView(int i, View convert, ViewGroup parent) {
            LinearLayout row;
            TextView badge, title, artist;
            if (convert == null) {
                row = new LinearLayout(MainActivity.this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(8), dp(10), dp(8));
                badge = new TextView(MainActivity.this);
                badge.setGravity(Gravity.CENTER);
                badge.setTextColor(Color.WHITE);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{ACC2, ACC});
                g.setCornerRadius(dp(12));
                badge.setBackground(g);
                row.addView(badge, new LinearLayout.LayoutParams(dp(44), dp(44)));
                LinearLayout texts = new LinearLayout(MainActivity.this);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.setPadding(dp(14), 0, 0, 0);
                title = new TextView(MainActivity.this);
                title.setTextColor(INK); title.setTextSize(16); title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.END);
                artist = new TextView(MainActivity.this);
                artist.setTextColor(MUTE); artist.setTextSize(13); artist.setSingleLine(true);
                artist.setEllipsize(TextUtils.TruncateAt.END);
                texts.addView(title); texts.addView(artist);
                row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
                row.setTag(new TextView[]{badge, title, artist});
            } else {
                row = (LinearLayout) convert;
            }
            TextView[] v = (TextView[]) row.getTag();
            Song s = shown.get(i);
            boolean isCur = current >= 0 && current < all.size() && all.get(current) == s;
            v[0].setText(isCur && player != null && player.isPlaying() ? "♪"
                    : s.title.isEmpty() ? "?" : s.title.substring(0, 1).toUpperCase(Locale.ROOT));
            v[1].setText(s.title);
            v[1].setTextColor(isCur ? ACC : INK);
            v[2].setText(s.artist + "  ·  " + fmt(s.duration));
            row.setBackground(isCur ? round(Color.argb(40, 255, 79, 109), 14) : null);
            return row;
        }
    }
}
