package com.mymusic.app;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Your year in music, hosted by DJ Byte: a little built-in character (no internet AI) that counts down
 * your top songs, compliments your favourite genre and guesses your age from the eras of music you play.
 * It opens when the year is over: on 1 January, with a message, and then stays open until the next one.
 */
final class Wrapped {
    final MainActivity a;
    final Handler h = new Handler(Looper.getMainLooper());
    Dialog dlg;
    FrameLayout stage;
    LinearLayout bars;
    TextView bubble;
    DjView dj;
    final List<Slide> slides = new ArrayList<>();
    int idx = -1;
    MediaPlayer clip;
    boolean resume;
    Runnable typing;
    Button backBtn, nextBtn;

    int year;
    long totalMs;
    final List<Stats.Row> top = new ArrayList<>();
    String topGenre;
    int genrePct;
    final List<String> topArtists = new ArrayList<>();
    final Map<String, MainActivity.Song> songs = new HashMap<>();
    volatile int ageGuess = -1;

    static class Slide { String say; Supplier<View> view; MainActivity.Song clip; }

    Wrapped(MainActivity a) { this.a = a; }

    // ---------- when it opens ----------
    /** The year your Wrapped is about, or 0 if there's none yet (the year isn't over, or you hardly listened last year). */
    static int ready(MainActivity a) {
        if (a.stats == null) return 0;
        long ms = 0;
        boolean played = false;
        for (Stats.Row r : a.stats.yearRows(Stats.year() - 1)) { ms += r.ms; played |= r.plays > 0; }
        return played && ms >= 60000 ? Stats.year() - 1 : 0;
    }

    /** "Opens on 1 January 2027 · 3 days to go" */
    static String opens() {
        Calendar now = Calendar.getInstance(), jan = Calendar.getInstance();
        for (Calendar c : new Calendar[]{now, jan}) { c.set(Calendar.HOUR_OF_DAY, 12); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); }
        jan.set(now.get(Calendar.YEAR) + 1, Calendar.JANUARY, 1);
        long days = Math.round((jan.getTimeInMillis() - now.getTimeInMillis()) / 86400000.0);
        return "Opens on 1 January " + jan.get(Calendar.YEAR) + "  ·  " + (days == 1 ? "1 day" : days + " days") + " to go";
    }

    /** The line under "Your Wrapped" in the games list. */
    static String line(MainActivity a) {
        int y = ready(a);
        return y > 0 ? "Your " + y + " is ready! DJ Byte counts down your top songs and guesses your age." : opens();
    }

    static void open(MainActivity a) {
        if (ready(a) > 0) { new Wrapped(a).show(); return; }
        a.dialog().setTitle("DJ Byte is still listening").setMessage("Your " + Stats.year() + " Wrapped comes out when the year is over, and I'll send you a message here when it's ready. Keep playing your songs!\n\n" + opens())
                .setPositiveButton("OK", null).show();
    }

    /** The message when a year is over. Shown once for each year. */
    static void announce(MainActivity a) {
        int y = ready(a);
        if (y == 0 || a.isFinishing() || a.prefs.getInt("wrapped_told", 0) >= y) return;
        a.prefs.edit().putInt("wrapped_told", y).apply();
        a.dialog().setTitle("🎉 Your " + y + " Wrapped is ready!").setMessage("Happy new year! It's DJ Byte. I listened along with you all year, and now I know your top songs, your top artists and maybe even your age. Want to see?\n\nYou can always find it in Games.")
                .setPositiveButton("Show me", (d, w) -> new Wrapped(a).show()).setNegativeButton("Later", null).show();
    }

    // ---------- the numbers ----------
    void compute() {
        a.stats.save(true);
        year = Stats.year() - 1; // the year that just ended
        for (MainActivity.Song s : a.all) songs.put(MainActivity.editKey(s), s);
        List<Stats.Row> rows = a.stats.yearRows(year);
        Map<String, Long> g = new HashMap<>(), ar = new HashMap<>();
        for (Stats.Row r : rows) {
            totalMs += r.ms;
            MainActivity.Song s = songs.get(r.key);
            String gen = r.genre;
            if (gen == null && s != null) gen = a.styleOf(s);
            long w = r.ms + r.plays * 1000L;
            if (gen != null && !gen.equals("Not sure")) g.merge(gen, w, Long::sum);
            if (r.artist != null && !r.artist.isEmpty() && !r.artist.equals("Unknown artist")) ar.merge(r.artist, w, Long::sum);
        }
        Collections.sort(rows, (x, y) -> y.plays != x.plays ? y.plays - x.plays : Long.compare(y.ms, x.ms));
        for (int i = 0; i < Math.min(5, rows.size()); i++) if (rows.get(i).plays > 0 || rows.get(i).ms > 20000) top.add(rows.get(i));
        long gsum = 0, gbest = 0;
        for (Map.Entry<String, Long> e : g.entrySet()) { gsum += e.getValue(); if (e.getValue() > gbest) { gbest = e.getValue(); topGenre = e.getKey(); } }
        genrePct = gsum == 0 ? 0 : (int) Math.round(100.0 * gbest / gsum);
        List<Map.Entry<String, Long>> al = new ArrayList<>(ar.entrySet());
        Collections.sort(al, (x, y) -> Long.compare(y.getValue(), x.getValue()));
        for (int i = 0; i < Math.min(3, al.size()); i++) topArtists.add(al.get(i).getKey());
        // release years for the age guess (looked up once, then remembered)
        List<Stats.Row> forYears = new ArrayList<>(rows.subList(0, Math.min(15, rows.size())));
        a.pool.execute(() -> {
            JSONObject cache;
            try { cache = new JSONObject(a.prefs.getString("song_years", "{}")); } catch (Exception e) { cache = new JSONObject(); }
            for (Stats.Row r : forYears) {
                if (cache.has(r.key)) continue;
                try {
                    MainActivity.Song s = songs.get(r.key);
                    String q = s != null ? MainActivity.cleanQuery(s) : (r.artist + " " + r.title).trim();
                    JSONArray res = new JSONObject(MainActivity.httpGet("https://itunes.apple.com/search?media=music&entity=song&limit=1&term="
                            + java.net.URLEncoder.encode(q, "UTF-8"))).optJSONArray("results");
                    int y = -1;
                    if (res != null && res.length() > 0) {
                        String d = res.getJSONObject(0).optString("releaseDate", "");
                        if (d.length() >= 4) y = Integer.parseInt(d.substring(0, 4));
                    }
                    cache.put(r.key, y);
                } catch (Exception ignored) { break; } // offline: guess from the genre instead
            }
            a.prefs.edit().putString("song_years", cache.toString()).apply();
            ageGuess = guessAge(forYears, cache);
        });
    }

    static int genreAge(String g) {
        if (g == null) return 17;
        switch (g) {
            case "Rap & Hip-Hop": case "Pop & Dance": return 16;
            case "Slowed, Hardstyle & Edits": case "Anime, Games & Soundtracks": return 15;
            case "Metal": case "Indie & Alternative": return 19;
            case "Dreamy & Shoegaze": case "Goth & Darkwave": case "Espanol": return 18;
            case "Rock": return 23;
            case "Soul, Funk & Chill": return 25;
            case "International & Classics": return 32;
            default: return 17;
        }
    }

    /** People love the music from their teens most, so the eras you play say a lot. Just for fun. */
    int guessAge(List<Stats.Row> rows, JSONObject years) {
        List<int[]> ys = new ArrayList<>(); // year, weight
        int total = 0;
        for (Stats.Row r : rows) {
            int y = years.optInt(r.key, -1);
            if (y < 1900) continue;
            int w = r.plays + 1;
            ys.add(new int[]{y, w});
            total += w;
        }
        int base = genreAge(topGenre);
        if (ys.size() < 3) return base;
        Collections.sort(ys, (x, y) -> x[0] - y[0]);
        int acc = 0, median = ys.get(ys.size() - 1)[0];
        for (int[] e : ys) { acc += e[1]; if (acc * 2 >= total) { median = e[0]; break; } }
        int fromYears = (year - median) + 15;
        int age = Math.round(0.7f * fromYears + 0.3f * base);
        return Math.max(11, Math.min(70, age));
    }

    static String compliment(String g) {
        if (g == null) return "Your taste is one of a kind. I couldn't put it in a box if I tried.";
        switch (g) {
            case "Rap & Hip-Hop": return "Rap & Hip-Hop! You've got bars in your blood. Your playlist hits harder than a bass drop in a parked car.";
            case "Pop & Dance": return "Pop & Dance! Pure main-character energy. Every song you play sounds like the trailer of your life.";
            case "Rock": return "Rock! Real guitars, real feelings. You'd have been front row at every legendary concert.";
            case "Metal": return "Metal! Heavy taste for a heavy hitter. My speakers are shaking with respect.";
            case "Indie & Alternative": return "Indie & Alternative! You find the good songs before everyone else. Certified tastemaker.";
            case "Dreamy & Shoegaze": return "Dreamy & Shoegaze! You float on clouds of reverb. Your taste is literally a dream.";
            case "Goth & Darkwave": return "Goth & Darkwave! Dark, moody and stylish. You make midnight sound cool.";
            case "Soul, Funk & Chill": return "Soul, Funk & Chill! Smooth like butter. Your music makes everyone around you relax.";
            case "Slowed, Hardstyle & Edits": return "Slowed, Hardstyle & Edits! Slowed down, sped up, remixed. You know exactly how a song should feel.";
            case "Anime, Games & Soundtracks": return "Anime, Games & Soundtracks! Epic music only. Your day has boss-battle music and I respect it.";
            case "Espanol": return "Música en español! ¡Qué ritmo! Your playlist brings the heat and the dance floor with it.";
            case "International & Classics": return "International & Classics! Timeless taste. You listen like someone who knows what lasts.";
            default: return g + "! Great choice. You clearly know what sounds good.";
        }
    }

    // ---------- the screen ----------
    void show() {
        compute();
        buildSlides();
        resume = a.isPlaying();
        a.pauseMain();

        FrameLayout root = new FrameLayout(a);
        root.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{mix(a.t.acc, 0xFF0B0B14, 0.55f), 0xFF0B0B14, mix(a.t.acc2, 0xFF0B0B14, 0.6f)}));
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(a.dp(16), a.dp(14), a.dp(16), a.dp(16));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout topRow = new LinearLayout(a);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        bars = new LinearLayout(a);
        for (int i = 0; i < slides.size(); i++) {
            View b = new View(a);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(4), 1f);
            lp.setMargins(i == 0 ? 0 : a.dp(3), 0, 0, 0);
            bars.addView(b, lp);
        }
        topRow.addView(bars, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = text("✕", 20, true, Color.WHITE);
        close.setPadding(a.dp(14), a.dp(4), a.dp(4), a.dp(4));
        close.setOnClickListener(v -> dlg.dismiss());
        topRow.addView(close);
        col.addView(topRow);

        stage = new FrameLayout(a);
        col.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout djRow = new LinearLayout(a);
        djRow.setGravity(Gravity.CENTER_VERTICAL);
        dj = new DjView(a, a.t.acc, a.t.acc2);
        djRow.addView(dj, new LinearLayout.LayoutParams(a.dp(86), a.dp(96)));
        bubble = text("", 15, false, 0xFF1A1A22);
        bubble.setPadding(a.dp(14), a.dp(10), a.dp(14), a.dp(10));
        bubble.setBackground(a.round(0xF2FFFFFF, 18));
        bubble.setMinHeight(a.dp(64));
        bubble.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1f);
        bl.setMargins(a.dp(6), 0, 0, 0);
        djRow.addView(bubble, bl);
        col.addView(djRow);
        // big Back / Next buttons (you can also swipe or tap the sides)
        LinearLayout navRow = new LinearLayout(a);
        navRow.setPadding(0, a.dp(10), 0, 0);
        backBtn = a.pill("‹  Back", false);
        nextBtn = a.pill("Next  ›", true);
        backBtn.setOnClickListener(v -> go(idx - 1));
        nextBtn.setOnClickListener(v -> { if (idx >= slides.size() - 1) dlg.dismiss(); else go(idx + 1); });
        LinearLayout.LayoutParams nb = new LinearLayout.LayoutParams(0, a.dp(50), 1f);
        navRow.addView(backBtn, nb);
        LinearLayout.LayoutParams nn = new LinearLayout.LayoutParams(0, a.dp(50), 1f);
        nn.setMargins(a.dp(10), 0, 0, 0);
        navRow.addView(nextBtn, nn);
        col.addView(navRow);

        final float[] downX = {0};
        stage.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) downX[0] = e.getX();
            else if (e.getAction() == MotionEvent.ACTION_UP) {
                float dx = e.getX() - downX[0];
                if (Math.abs(dx) > a.dp(50)) go(dx < 0 ? idx + 1 : idx - 1);         // swipe
                else if (e.getX() < v.getWidth() / 3f) go(idx - 1); else go(idx + 1); // tap a side
            }
            return true;
        });

        dlg = new Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dlg.setContentView(root);
        dlg.setOnDismissListener(d -> {
            stopClip();
            if (typing != null) h.removeCallbacks(typing);
            h.removeCallbacksAndMessages(null);
            if (resume && a.player != null && !a.isPlaying()) { try { a.player.start(); a.refresh(); } catch (Exception ignored) { } }
        });
        dlg.show();
        go(0);
    }

    /** How long all your songs last back to back, in words. */
    String libraryTime() {
        long ms = 0;
        for (MainActivity.Song s : a.all) ms += Math.max(0, s.duration);
        long min = ms / 60000, d = min / 1440, h = (min % 1440) / 60, m = min % 60;
        StringBuilder b = new StringBuilder();
        if (d > 0) b.append(d).append(d == 1 ? " day" : " days");
        if (h > 0) b.append(b.length() > 0 ? ", " : "").append(h).append(h == 1 ? " hour" : " hours");
        if (d == 0 && m > 0) b.append(b.length() > 0 ? " and " : "").append(m).append(m == 1 ? " minute" : " minutes");
        return b.length() == 0 ? "less than a minute" : b.toString();
    }

    void funFact() {
        long ms = 0;
        for (MainActivity.Song s : a.all) ms += Math.max(0, s.duration);
        long hours = ms / 3600000;
        String extra = hours >= 24 ? " No sleep, no breaks. Good luck!" : hours >= 3 ? " That's a long road trip sorted." : " Easy, you could do that today!";
        int n = a.all.size();
        add("Fun fact! Playing all " + String.format(Locale.US, "%,d", n) + " of your songs once, back to back, would take " + libraryTime() + "." + extra,
                () -> bigText(libraryTime(), "to hear all " + String.format(Locale.US, "%,d", n) + " songs once in a row"), null);
    }

    void buildSlides() {
        String yr = String.valueOf(year);
        if (top.isEmpty() || totalMs < 60000) {
            add("Hi! I'm DJ Byte. I haven't heard enough of your music yet this year. Play a few songs and come back. I'll be listening!",
                    () -> bigText("Nothing yet", "Play some songs first"), null);
            if (!a.all.isEmpty()) funFact();
            return;
        }
        add("Hey, I'm DJ Byte! Your " + yr + " Wrapped is here. Let's look back at your year in music!",
                () -> bigText("Your " + yr, "Wrapped"), null);

        long min = totalMs / 60000, hours = min / 60;
        String extra = hours >= 48 ? " That's more than " + (hours / 24) + " whole days of music!"
                : hours >= 2 ? " That's " + hours + " hours of good vibes." : " Every minute counts!";
        add("You listened for " + String.format(Locale.US, "%,d", min) + " minutes." + extra, () -> countUp(min), null);
        funFact();

        if (topGenre != null) add(compliment(topGenre), () -> bigText(topGenre, genrePct + "% of your listening  ·  your top genre"), null);

        if (!topArtists.isEmpty()) add("Your top artist is " + topArtists.get(0) + ". You two are basically best friends.", () -> {
            LinearLayout box = vbox();
            box.addView(text("Top artists", 16, true, 0xCCFFFFFF));
            for (int i = 0; i < topArtists.size(); i++) {
                TextView tv = text((i + 1) + "   " + topArtists.get(i), i == 0 ? 30 : 22, true, Color.WHITE);
                tv.setPadding(0, a.dp(14), 0, 0);
                box.addView(tv);
                popIn(tv, 250 + i * 250);
            }
            return box;
        }, null);

        String[] intros = {"Drumroll please… your number one song is…", "So close! Number 2…", "Halfway there. Number 3…",
                "Number 4, a song you kept coming back to…", "Starting the countdown! At number 5…"};
        for (int i = top.size() - 1; i >= 0; i--) {
            Stats.Row r = top.get(i);
            MainActivity.Song s = songs.get(r.key);
            final int rank = i + 1;
            String say = i == top.size() - 1 && i < 4 ? "Let's count down your top " + top.size() + "! At number " + rank + "…" : intros[i];
            add(say, () -> songCard(rank, r, s), s);
        }

        add("Now my guess. Just from the music you play, I think you're about…", this::ageView, null);
        add("That's your " + yr + ". What a year! See you next year.",
                this::summaryView, null);
    }

    void add(String say, Supplier<View> view, MainActivity.Song clip) {
        Slide s = new Slide();
        s.say = say; s.view = view; s.clip = clip;
        slides.add(s);
    }

    void go(int i) {
        if (i < 0 || i >= slides.size() || i == idx) return;
        idx = i;
        stopClip();
        backBtn.setAlpha(idx == 0 ? 0.35f : 1f);
        backBtn.setEnabled(idx > 0);
        nextBtn.setText(idx >= slides.size() - 1 ? "Done" : "Next  ›");
        for (int k = 0; k < bars.getChildCount(); k++) bars.getChildAt(k).setBackground(a.round(k <= idx ? Color.WHITE : 0x44FFFFFF, 4));
        Slide s = slides.get(i);
        View v = s.view.get();
        stage.removeAllViews();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        stage.addView(v, lp);
        v.setAlpha(0f);
        v.setTranslationX(a.dp(40));
        v.animate().alpha(1f).translationX(0).setDuration(350).start();
        say(s.say);
        if (s.clip != null) playClip(s.clip);
    }

    void say(String text) {
        if (typing != null) h.removeCallbacks(typing);
        final int[] n = {0};
        dj.talking = true;
        typing = new Runnable() {
            @Override public void run() {
                n[0] = Math.min(text.length(), n[0] + 2);
                bubble.setText(text.substring(0, n[0]));
                if (n[0] < text.length()) h.postDelayed(this, 30);
                else dj.talking = false;
            }
        };
        h.post(typing);
    }

    void playClip(MainActivity.Song s) {
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setDataSource(a, s.uri);
            mp.prepare();
            mp.seekTo((int) (mp.getDuration() * 0.35));
            mp.setVolume(0f, 0f);
            mp.start();
            mp.setLooping(true);
            clip = mp;
            ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(1500);
            va.addUpdateListener(x -> { if (clip == mp) { float f = (float) x.getAnimatedValue(); try { mp.setVolume(f, f); } catch (Exception ignored) { } } });
            va.start();
        } catch (Exception ignored) { }
    }

    void stopClip() {
        if (clip != null) { try { clip.release(); } catch (Exception ignored) { } clip = null; }
    }

    // ---------- slide views ----------
    TextView text(CharSequence s, float size, boolean bold, int color) {
        TextView v = new TextView(a);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return v;
    }

    LinearLayout vbox() {
        LinearLayout b = new LinearLayout(a);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(a.dp(8), a.dp(8), a.dp(8), a.dp(8));
        return b;
    }

    void popIn(View v, long delay) {
        v.setAlpha(0f); v.setScaleX(0.6f); v.setScaleY(0.6f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(delay).setDuration(450).setInterpolator(new OvershootInterpolator()).start();
    }

    View bigText(String big, String small) {
        LinearLayout box = vbox();
        TextView b = text(big, big.length() > 14 ? 34 : 48, true, Color.WHITE);
        b.setGravity(Gravity.CENTER);
        box.addView(b);
        TextView s = text(small, 18, false, 0xCCFFFFFF);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, a.dp(8), 0, 0);
        box.addView(s);
        popIn(b, 150);
        return box;
    }

    View countUp(long min) {
        LinearLayout box = vbox();
        TextView n = text("0", 64, true, Color.WHITE);
        box.addView(n);
        box.addView(text("minutes of music", 20, false, 0xCCFFFFFF));
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(1800);
        va.addUpdateListener(x -> n.setText(String.format(Locale.US, "%,d", (long) (min * (float) x.getAnimatedValue()))));
        va.start();
        return box;
    }

    View songCard(int rank, Stats.Row r, MainActivity.Song s) {
        LinearLayout box = vbox();
        TextView num = text("#" + rank, rank == 1 ? 56 : 44, true, rank == 1 ? 0xFFFFD54F : Color.WHITE);
        box.addView(num);
        ImageView art = new ImageView(a);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setBackground(a.grad(a.t.acc2, a.t.acc, 24));
        art.setClipToOutline(true);
        art.setImageResource(R.drawable.ic_music);
        art.setPadding(a.dp(50), a.dp(50), a.dp(50), a.dp(50));
        int px = a.dp(190);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(px, px);
        al.setMargins(0, a.dp(10), 0, a.dp(14));
        box.addView(art, al);
        if (s != null) a.loadArt(s, px, b -> { if (b != null) { art.setPadding(0, 0, 0, 0); art.setImageBitmap(b); } });
        TextView title = text(s != null ? s.title : r.title, 22, true, Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        box.addView(title);
        String who = s != null ? s.artist : r.artist;
        TextView sub = text((who == null || who.equals("Unknown artist") ? "" : who + "  ·  ") + r.plays + (r.plays == 1 ? " play" : " plays"), 15, false, 0xCCFFFFFF);
        sub.setGravity(Gravity.CENTER);
        box.addView(sub);
        popIn(num, 500);
        popIn(art, 700);
        if (rank == 1) h.postDelayed(() -> { if (dlg != null && dlg.isShowing()) a.confetti(); }, 900);
        return box;
    }

    View ageView() {
        LinearLayout box = vbox();
        TextView big = text("…", 56, true, Color.WHITE);
        big.setGravity(Gravity.CENTER);
        box.addView(big);
        TextView small = text("thinking", 16, false, 0xCCFFFFFF);
        small.setGravity(Gravity.CENTER);
        box.addView(small);
        LinearLayout btns = new LinearLayout(a);
        btns.setPadding(0, a.dp(22), 0, 0);
        btns.setVisibility(View.INVISIBLE);
        String[] labels = {"Spot on!", "Too high", "Too low"};
        String[] replies = {"Ha! I knew it. Music never lies.", "Oops! Then you've got an old soul, and that's a compliment!",
                "Really? Then you're young at heart. Stay that way!"};
        for (int i = 0; i < 3; i++) {
            Button b = a.pill(labels[i], i == 0);
            b.setTextSize(13);
            final int k = i;
            b.setOnClickListener(v -> say(replies[k]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(44), 1f);
            lp.setMargins(i == 0 ? 0 : a.dp(6), 0, 0, 0);
            btns.addView(b, lp);
        }
        box.addView(btns, new LinearLayout.LayoutParams(-1, -2));
        TextView note = text("Just a guess for fun, from the eras and styles of your songs.", 12, false, 0x99FFFFFF);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, a.dp(12), 0, 0);
        box.addView(note);
        final long start = System.currentTimeMillis();
        h.post(new Runnable() {
            int dots = 0;
            @Override public void run() {
                if (dlg == null || !dlg.isShowing()) return;
                int age = ageGuess;
                if (age < 0 && System.currentTimeMillis() - start < 6000) {
                    dots = (dots + 1) % 4;
                    small.setText("thinking" + "...".substring(0, dots));
                    h.postDelayed(this, 350);
                    return;
                }
                if (age < 0) age = genreAge(topGenre);
                big.setText((age - 1) + "–" + (age + 1));
                small.setText("years old");
                popIn(big, 0);
                btns.setVisibility(View.VISIBLE);
            }
        });
        return box;
    }

    View summaryView() {
        LinearLayout box = vbox();
        Bitmap card = makeCard();
        ImageView iv = new ImageView(a);
        iv.setImageBitmap(card);
        iv.setAdjustViewBounds(true);
        box.addView(iv, new LinearLayout.LayoutParams(-1, a.dp(300)));
        LinearLayout row = new LinearLayout(a);
        row.setPadding(0, a.dp(14), 0, 0);
        Button share = a.pill("Share", true);
        share.setOnClickListener(v -> share(card));
        Button done = a.pill("Done", false);
        done.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(46), 1f);
        row.addView(share, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, a.dp(46), 1f);
        lp2.setMargins(a.dp(8), 0, 0, 0);
        row.addView(done, lp2);
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        popIn(iv, 100);
        return box;
    }

    /** A picture to share: top songs, minutes and top genre. */
    Bitmap makeCard() {
        int w = 1080, hgt = 1350;
        Bitmap b = Bitmap.createBitmap(w, hgt, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, hgt, new int[]{mix(a.t.acc, 0xFF0B0B14, 0.35f), 0xFF0B0B14, mix(a.t.acc2, 0xFF0B0B14, 0.4f)}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, hgt, p);
        p.setShader(null);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        p.setTextSize(78);
        c.drawText("My " + year + " in music", 80, 170, p);
        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        p.setTextSize(40);
        p.setColor(0xCCFFFFFF);
        c.drawText("Wrapped", 84, 230, p);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        p.setTextSize(44);
        c.drawText("Top songs", 80, 340, p);
        p.setTextSize(42);
        for (int i = 0; i < top.size(); i++) {
            Stats.Row r = top.get(i);
            MainActivity.Song s = songs.get(r.key);
            String name = s != null ? s.title : r.title;
            p.setColor(i == 0 ? 0xFFFFD54F : Color.WHITE);
            p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            c.drawText((i + 1) + "", 80, 420 + i * 78, p);
            p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            c.drawText(fit(p, name, w - 240), 150, 420 + i * 78, p);
        }
        int y0 = 860;
        p.setColor(0x33FFFFFF);
        c.drawRoundRect(new RectF(60, y0, w - 60, y0 + 330), 40, 40, p);
        p.setColor(0xCCFFFFFF);
        p.setTextSize(36);
        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        c.drawText("Minutes listened", 110, y0 + 80, p);
        c.drawText("Top genre", 110, y0 + 200, p);
        p.setColor(Color.WHITE);
        p.setTextSize(52);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        c.drawText(String.format(Locale.US, "%,d", totalMs / 60000), 110, y0 + 140, p);
        c.drawText(fit(p, topGenre == null ? "A bit of everything" : topGenre, w - 220), 110, y0 + 262, p);
        p.setTextSize(34);
        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        p.setColor(0x99FFFFFF);
        c.drawText("Hosted by DJ Byte  ·  My Music", 80, hgt - 70, p);
        return b;
    }

    static String fit(Paint p, String s, float max) {
        if (s == null) return "";
        if (p.measureText(s) <= max) return s;
        while (s.length() > 1 && p.measureText(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    void share(Bitmap card) {
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "My Music " + year + " " + System.currentTimeMillis() + ".png");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (Build.VERSION.SDK_INT >= 29) cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/My Music");
            Uri u = a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (u == null) throw new Exception();
            try (java.io.OutputStream out = a.getContentResolver().openOutputStream(u)) { card.compress(Bitmap.CompressFormat.PNG, 100, out); }
            Intent i = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(Intent.createChooser(i, "Share your Wrapped"));
        } catch (Exception e) { a.toast("Couldn't make the picture"); }
    }

    static int mix(int x, int y, float k) {
        return Color.rgb((int) (Color.red(x) * (1 - k) + Color.red(y) * k), (int) (Color.green(x) * (1 - k) + Color.green(y) * k),
                (int) (Color.blue(x) * (1 - k) + Color.blue(y) * k));
    }

    /** DJ Byte: a little robot with headphones. Bobs to the beat and moves its mouth while it talks. */
    static class DjView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int body, phones;
        boolean talking = false;
        float tt = 0;
        long start = System.nanoTime(), blinkAt = 0;
        ValueAnimator anim;

        DjView(Context c, int body, int phones) { super(c); this.body = body; this.phones = phones; }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            anim = ValueAnimator.ofFloat(0, 1);
            anim.setDuration(1000);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(x -> { tt = (System.nanoTime() - start) / 1e9f; invalidate(); });
            anim.start();
        }

        @Override protected void onDetachedFromWindow() { if (anim != null) anim.cancel(); super.onDetachedFromWindow(); }

        @Override protected void onDraw(Canvas c) {
            float u = Math.min(getWidth(), getHeight()) / 100f;
            if (u <= 0) return;
            float bob = (float) Math.abs(Math.sin(tt * Math.PI * 2)) * 4 * u;
            c.save();
            c.translate((getWidth() - 100 * u) / 2f, -bob + (getHeight() - 100 * u));
            // antenna
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * u); p.setColor(0xFFDDDDEE);
            c.drawLine(50 * u, 18 * u, 50 * u, 8 * u, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(((int) (tt * 2)) % 2 == 0 ? 0xFFFF5252 : 0xFFFFD54F);
            c.drawCircle(50 * u, 7 * u, 4 * u, p);
            // body
            p.setColor(darker(body));
            c.drawRoundRect(new RectF(30 * u, 66 * u, 70 * u, 98 * u), 10 * u, 10 * u, p);
            for (int i = 0; i < 4; i++) { // chest equalizer
                float hh = (float) (4 + 10 * Math.abs(Math.sin(tt * 6 + i * 1.3))) * u;
                p.setColor(i % 2 == 0 ? phones : 0xFFFFFFFF);
                c.drawRect((37 + i * 7) * u, 92 * u - hh, (41 + i * 7) * u, 92 * u, p);
            }
            // head
            p.setColor(body);
            c.drawRoundRect(new RectF(20 * u, 18 * u, 80 * u, 66 * u), 16 * u, 16 * u, p);
            p.setColor(0xFF15151F);
            c.drawRoundRect(new RectF(27 * u, 26 * u, 73 * u, 58 * u), 11 * u, 11 * u, p);
            long now = System.currentTimeMillis();
            if (now - blinkAt > 3200 && Math.random() < 0.01) blinkAt = now;
            boolean blink = now - blinkAt < 140;
            p.setColor(0xFF7CF2FF);
            if (blink) { c.drawRect(36 * u, 37 * u, 46 * u, 39 * u, p); c.drawRect(54 * u, 37 * u, 64 * u, 39 * u, p); }
            else { c.drawRoundRect(new RectF(37 * u, 32 * u, 45 * u, 42 * u), 3 * u, 3 * u, p); c.drawRoundRect(new RectF(55 * u, 32 * u, 63 * u, 42 * u), 3 * u, 3 * u, p); }
            float m = talking ? (float) (2 + 5 * Math.abs(Math.sin(tt * 18))) : 2f;
            c.drawRoundRect(new RectF(42 * u, (49 - m / 2) * u, 58 * u, (49 + m / 2) * u), 2 * u, 2 * u, p);
            // headphones
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5 * u); p.setColor(phones);
            c.drawArc(new RectF(14 * u, 8 * u, 86 * u, 70 * u), 195, 150, false, p);
            p.setStyle(Paint.Style.FILL);
            c.drawRoundRect(new RectF(11 * u, 32 * u, 23 * u, 54 * u), 5 * u, 5 * u, p);
            c.drawRoundRect(new RectF(77 * u, 32 * u, 89 * u, 54 * u), 5 * u, 5 * u, p);
            c.restore();
        }

        static int darker(int c) { return Color.rgb(Color.red(c) * 3 / 4, Color.green(c) * 3 / 4, Color.blue(c) * 3 / 4); }
    }
}
