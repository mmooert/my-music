package com.mymusic.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.Random;

/**
 * The moving background behind the app, matching the theme:
 * Matrix rains 0s and 1s, Retro arcade plays little old-game scenes, Galaxy twinkles, Ocean bubbles, and so on.
 */
final class ThemeFx extends View {
    final String fx;
    final int bg, acc, acc2, ink;
    final boolean light, animate;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    final long start = System.nanoTime();
    float t = 0f;
    long lastFrame = 0;
    // ---- the best part of a song: the background goes wild for a few seconds, then settles back
    static final java.util.Set<ThemeFx> live = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** Battery saver or the app is hidden: every background stands still (drawn once). */
    static volatile boolean frozen = false;

    static void setFrozen(boolean f) {
        if (frozen == f) return;
        frozen = f;
        for (ThemeFx v : new java.util.ArrayList<>(live)) {
            if (v.anim == null) continue;
            if (f) v.anim.cancel();
            else if (v.getWindowVisibility() == VISIBLE && !v.anim.isStarted()) { v.lastFrame = 0; v.anim.start(); }
        }
    }
    static final float BOOST_LEN = 6f;
    long boostAt = 0;
    float bl = 0f, bs = 0f; // how strong the moment is now (0..1), seconds since it started

    /** Starts the theme's own best-part moment on every moving background. True if one is on screen. */
    static boolean boostAll() {
        boolean shown = false;
        for (ThemeFx v : new java.util.ArrayList<>(live)) {
            if (v.anim == null || !v.isShown()) continue;
            v.boostAt = System.nanoTime();
            shown = true;
        }
        return shown;
    }

    void boostLevel() {
        if (boostAt == 0) { bl = 0; return; }
        bs = (System.nanoTime() - boostAt) / 1e9f;
        if (bs > BOOST_LEN) { bl = 0; boostAt = 0; return; }
        bl = bs < 0.5f ? bs / 0.5f : bs > BOOST_LEN - 1.6f ? (BOOST_LEN - bs) / 1.6f : 1f;
        bl = bl * bl * (3 - 2 * bl); // smooth in and out
    }

    /** How much faster the background runs at the peak. */
    float boostSpeed() {
        switch (fx) {
            case "matrix": return 5f;
            case "cards": return 2f;
            case "chess": case "stars": case "orbs": case "dust": return 0f;
            default: return 3f;
        }
    }
    ValueAnimator anim;
    float[] px, py, ps, pz, pp; // particle x, y, speed, size, phase (0..1 of the view)
    int n = 0;
    final float d; // 1dp

    ThemeFx(Context c, String fx, int bg, int acc, int acc2, int ink, boolean light, boolean animate) {
        super(c);
        this.fx = fx; this.bg = bg; this.acc = acc; this.acc2 = acc2; this.ink = ink; this.light = light; this.animate = animate;
        d = c.getResources().getDisplayMetrics().density;
        int count;
        switch (fx) {
            case "stars": count = 110; break;
            case "snow": count = 70; break;
            case "embers": count = 45; break;
            case "dust": count = 40; break;
            case "rain": count = 60; break;
            case "sparkle": count = 30; break;
            case "bubbles": count = 26; break;
            case "petals": case "leaves": count = 22; break;
            case "fireflies": count = 22; break;
            case "retro": count = 60; break;
            case "cards": count = 9; break;
            case "chess": count = 14; break;
            default: count = 8;
        }
        Random r = new Random(fx.hashCode());
        n = count;
        px = new float[n]; py = new float[n]; ps = new float[n]; pz = new float[n]; pp = new float[n];
        for (int i = 0; i < n; i++) { px[i] = r.nextFloat(); py[i] = r.nextFloat(); ps[i] = 0.4f + r.nextFloat(); pz[i] = r.nextFloat(); pp[i] = r.nextFloat(); }
    }

    /** A still frame of the theme's background with rounded corners (home-screen widgets can't move). */
    static android.graphics.Bitmap snapshot(Context ctx, String fx, int bg, int acc, int acc2, int ink, boolean light, int w, int h, float radius) {
        ThemeFx v = new ThemeFx(ctx, fx, bg, acc, acc2, ink, light, false);
        v.t = fx.equals("retro") ? 4.5f : 3.3f; // retro: mid-scene, so the invaders show
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Path clip = new Path();
        clip.addRoundRect(0, 0, w, h, radius, radius, Path.Direction.CW);
        c.clipPath(clip);
        v.draw(c);
        return b;
    }

    static int a(int c, float alpha) { return (Math.max(0, Math.min(255, (int) (alpha * 255))) << 24) | (c & 0xFFFFFF); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!animate || still(fx)) return; // these themes have a still picture, it never moves
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1000);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(x -> {
            long now = System.nanoTime();
            if (now - lastFrame < 32_000_000L) return; // about 30 frames a second: smooth, and half the work
            float dt = lastFrame == 0 ? 0.033f : Math.min(0.1f, (now - lastFrame) / 1e9f);
            lastFrame = now;
            t += dt * (1f + boostSpeed() * bl); // runs faster during a song's best part
            invalidate();
        });
        if (getWindowVisibility() == VISIBLE && !frozen) anim.start();
        live.add(this);
    }

    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        if (anim == null) return;
        if (v == VISIBLE && !frozen) { if (!anim.isStarted()) { lastFrame = 0; anim.start(); } } else anim.cancel(); // no battery use when hidden
    }

    @Override protected void onDetachedFromWindow() {
        live.remove(this);
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    static float frac(float v) { return v - (float) Math.floor(v); }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawColor(bg);
        if (w == 0 || h == 0) return;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        boostLevel();
        switch (fx) {
            case "matrix": matrix(c, w, h); break;
            case "retro": retro(c, w, h); break;
            case "synth": synth(c, w, h); break;
            case "stars": stars(c, w, h); break;
            case "bubbles": bubbles(c, w, h); break;
            case "embers": embers(c, w, h); break;
            case "petals": petals(c, w, h, acc2); break;
            case "leaves": petals(c, w, h, acc); break;
            case "snow": snow(c, w, h); break;
            case "fireflies": fireflies(c, w, h); break;
            case "aurora": aurora(c, w, h); break;
            case "sparkle": sparkle(c, w, h); break;
            case "steam": steam(c, w, h); break;
            case "moon": moon(c, w, h); break;
            case "neon": neon(c, w, h); break;
            case "rain": rain(c, w, h); break;
            case "dust": dust(c, w, h); break;
            case "cards": cards(c, w, h); break;
            case "chess": chess(c, w, h); break;
            case "cassette": cassette(c, w, h); break;
            case "vinyl": vinyl(c, w, h); break;
            case "gameboy": gameboy(c, w, h); break;
            case "comic": comic(c, w, h); break;
            default: orbs(c, w, h);
        }
        if (bl > 0) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.LEFT); boost(c, w, h); p.setShader(null); }
    }

    /** Each theme's own best-part moment, drawn over its background. */
    void boost(Canvas c, int w, int h) {
        float b = bl;
        switch (fx) {
            case "matrix": { // glitch bands tearing across the code
                java.util.Random r = new java.util.Random((long) (bs * 12));
                for (int i = 0; i < 6; i++) {
                    float y = r.nextFloat() * h, hh = (4 + r.nextFloat() * 26) * d;
                    p.setColor(a(i % 2 == 0 ? acc : 0xCCFFCC, 0.18f * b));
                    c.drawRect(0, y, w, y + hh, p);
                }
                break;
            }
            case "stars": { // warp speed: stars stretch into streaks rushing past
                float cx = w / 2f, cy = h / 2f, maxR = (float) Math.hypot(w, h) / 2f;
                p.setStrokeWidth(1.6f * d);
                for (int i = 0; i < n; i++) {
                    double ang = pp[i] * Math.PI * 2;
                    float r0 = frac(pz[i] + bs * (0.5f + ps[i] * 0.6f)) * maxR, len = (20 + 90 * pz[i]) * d * b;
                    float x0 = cx + (float) Math.cos(ang) * r0, y0 = cy + (float) Math.sin(ang) * r0;
                    float x1 = cx + (float) Math.cos(ang) * (r0 + len), y1 = cy + (float) Math.sin(ang) * (r0 + len);
                    p.setColor(a(i % 5 == 0 ? acc2 : ink, 0.7f * b));
                    c.drawLine(x0, y0, x1, y1, p);
                }
                break;
            }
            case "orbs": sunsetBeach(c, w, h, b); break; // the sun sets over a beach
            case "rain": { // thunder: lightning flashes
                float f = flash(bs, 0.15f) + flash(bs, 0.45f) * 0.6f + flash(bs, 2.4f) + flash(bs, 4.1f) * 0.7f;
                if (f > 0) { p.setColor(a(0xFFFFFF, Math.min(0.55f, f * 0.55f) * b)); c.drawRect(0, 0, w, h, p); }
                break;
            }
            case "neon": { // the neon flickers like a sign going haywire
                float f = (float) Math.abs(Math.sin(bs * 23) * Math.sin(bs * 7.3));
                p.setColor(a(((int) (bs * 4)) % 2 == 0 ? acc : acc2, 0.22f * f * b));
                c.drawRect(0, 0, w, h, p);
                break;
            }
            case "moon": { // the blood moon swells and glows
                float cx = w * 0.78f, cy = h * 0.16f, r = (60 + 120 * b) * d;
                p.setShader(new RadialGradient(cx, cy, r, a(acc, 0.55f * b), a(acc, 0), Shader.TileMode.CLAMP));
                c.drawCircle(cx, cy, r, p);
                break;
            }
            case "embers": case "synth": case "steam": { // heat rising from the bottom
                p.setShader(new LinearGradient(0, h, 0, h * 0.35f, a(acc, 0.45f * b), a(acc, 0), Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                break;
            }
            case "dust": case "bubbles": { // rings rippling out, like a drop in water
                p.setStyle(Paint.Style.STROKE);
                for (int k = 0; k < 4; k++) {
                    float q = frac(bs * 0.45f + k * 0.25f), r = q * (float) Math.hypot(w, h) * 0.6f;
                    p.setStrokeWidth((3 - 2 * q) * d);
                    p.setColor(a(k % 2 == 0 ? acc : acc2, 0.5f * (1 - q) * b));
                    c.drawCircle(w / 2f, h * 0.45f, r, p);
                }
                p.setStyle(Paint.Style.FILL);
                break;
            }
            case "sparkle": case "retro": { // a burst of light rays spinning from the middle
                float cx = w / 2f, cy = h * 0.42f, R = (float) Math.hypot(w, h);
                c.save();
                c.rotate(bs * 25, cx, cy);
                for (int k = 0; k < 12; k++) {
                    Path ray = new Path();
                    double a0 = k * Math.PI / 6, a1 = a0 + 0.12;
                    ray.moveTo(cx, cy);
                    ray.lineTo(cx + (float) Math.cos(a0) * R, cy + (float) Math.sin(a0) * R);
                    ray.lineTo(cx + (float) Math.cos(a1) * R, cy + (float) Math.sin(a1) * R);
                    ray.close();
                    p.setColor(a(k % 2 == 0 ? acc : acc2, 0.12f * b));
                    c.drawPath(ray, p);
                }
                c.restore();
                break;
            }
            case "cards": case "chess": break; // drawn in their own scenes (shuffling cards, pieces in a ring)
            default: { // a soft glow pulsing from the middle
                float pulse = 0.7f + 0.3f * (float) Math.sin(bs * 6);
                float r = (float) Math.hypot(w, h) * 0.55f;
                p.setShader(new RadialGradient(w / 2f, h * 0.45f, r, a(acc2, 0.35f * b * pulse), a(acc2, 0), Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
            }
        }
    }

    static float flash(float s, float at) { float k = s - at; return k < 0 || k > 0.25f ? 0 : 1 - k / 0.25f; }

    /** Sunset: a sky turning orange and purple, the sun sinking into the sea, its shimmer on the water, a strip of beach. */
    void sunsetBeach(Canvas c, int w, int h, float b) {
        float horizon = h * 0.62f, prog = Math.min(1f, bs / (BOOST_LEN - 0.8f));
        p.setShader(new LinearGradient(0, 0, 0, horizon, new int[]{a(0x2B1055, b), a(0xC0396B, b), a(0xFF8C5A, b), a(0xFFC37A, b)},
                new float[]{0f, 0.45f, 0.8f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, horizon, p);
        float sr = w * 0.17f, sx = w / 2f, sy = horizon - sr * 1.6f + prog * sr * 2.2f;
        p.setShader(new RadialGradient(sx, sy, sr * 2.4f, a(0xFFD27F, 0.55f * b), a(0xFFD27F, 0), Shader.TileMode.CLAMP));
        c.drawCircle(sx, sy, sr * 2.4f, p);
        p.setShader(null);
        c.save();
        c.clipRect(0, 0, w, horizon);
        p.setColor(a(0xFFE29A, b));
        c.drawCircle(sx, sy, sr, p);
        c.restore();
        float beach = h * 0.86f;
        p.setShader(new LinearGradient(0, horizon, 0, beach, a(0x2E3F6E, b), a(0x101B33, b), Shader.TileMode.CLAMP));
        c.drawRect(0, horizon, w, beach, p);
        p.setShader(null);
        for (int k = 0; k < 9; k++) { // the sun's shimmer on the water
            float y = horizon + (k + 1) * (beach - horizon) / 11f;
            float half = sr * (1.1f - k * 0.09f) * (0.75f + 0.25f * (float) Math.sin(bs * 5 + k));
            p.setColor(a(0xFFC37A, (0.55f - k * 0.05f) * b * (1 - prog * 0.4f)));
            c.drawRoundRect(sx - half, y, sx + half, y + 2.5f * d, 2 * d, 2 * d, p);
        }
        p.setColor(a(0xE2B97F, b));
        Path sand = new Path();
        sand.moveTo(0, beach);
        sand.quadTo(w * 0.5f, beach - 14 * d, w, beach + 6 * d);
        sand.lineTo(w, h);
        sand.lineTo(0, h);
        sand.close();
        c.drawPath(sand, p);
        p.setColor(a(0xFFFFFF, 0.5f * b)); // a wave rolling onto the sand
        float wv = (float) Math.sin(bs * 1.6f) * 8 * d;
        c.drawRect(0, beach - 2 * d + wv * 0.3f, w, beach + 1 * d + wv * 0.3f, p);
    }

    // ---- Matrix: falling 0s and 1s
    void matrix(Canvas c, int w, int h) {
        float cs = 15 * d;
        p.setTypeface(Typeface.MONOSPACE);
        p.setTextSize(cs);
        p.setTextAlign(Paint.Align.CENTER);
        int cols = (int) (w / cs) + 1, rows = (int) (h / cs) + 2;
        for (int col = 0; col < cols; col++) {
            float speed = 4 + (col * 37 % 7);              // rows per second
            float offset = (col * 53 % 97) / 97f * rows * 2;
            float head = (offset + t * speed) % (rows + 18);
            for (int k = 0; k < 16; k++) {
                int row = (int) head - k;
                if (row < 0 || row > rows) continue;
                float alpha = k == 0 ? 0.55f : 0.42f * (1f - k / 16f);
                p.setColor(k == 0 ? a(0xCCFFCC, alpha) : a(acc, alpha));
                int bit = ((col * 31 + row * 17 + (int) (t * 6) * (k == 0 ? 1 : 0)) & 1);
                c.drawText(bit == 0 ? "0" : "1", col * cs + cs / 2, row * cs, p);
            }
        }
    }

    // ---- Retro arcade: pixel stars, and every 20 s a little old-game scene runs across the screen
    static final String[] INVADER_A = {
            "00100000100", "00010001000", "00111111100", "01101110110", "11111111111", "10111111101", "10100000101", "00011011000"};
    static final String[] INVADER_B = {
            "00100000100", "10010001001", "10111111101", "11101110111", "11111111111", "01111111110", "00100000100", "01000000010"};
    static final String[] GHOST = {
            "0011111100", "0111111110", "1100111001", "1100111001", "1111111111", "1111111111", "1111111111", "1101101101"};

    void sprite(Canvas c, String[] rows, float x, float y, float px, int color) {
        p.setColor(color);
        for (int r = 0; r < rows.length; r++)
            for (int col = 0; col < rows[r].length(); col++)
                if (rows[r].charAt(col) == '1') c.drawRect(x + col * px, y + r * px, x + (col + 1) * px, y + (r + 1) * px, p);
    }

    void retro(Canvas c, int w, int h) {
        float pix = 3 * d;
        for (int i = 0; i < n; i++) { // pixel stars
            float tw = (float) (0.5 + 0.5 * Math.sin(t * (1 + ps[i]) + pp[i] * 6.28));
            p.setColor(a(i % 3 == 0 ? acc2 : ink, 0.12f + 0.3f * tw));
            float x = (int) (px[i] * w / pix) * pix, y = (int) (py[i] * h / pix) * pix;
            c.drawRect(x, y, x + pix * (pz[i] > 0.8f ? 2 : 1), y + pix * (pz[i] > 0.8f ? 2 : 1), p);
        }
        float period = 20f, cyc = t % period;
        int scene = (int) (t / period) % 2;
        if (cyc > 9f) return; // scene over: back to normal
        float k = cyc / 9f;
        if (scene == 0) { // space invaders marching across, a ship shooting from below
            float s = 4 * d, step = (float) Math.floor(cyc * 2) % 2;
            float x0 = -6 * 13 * s + k * (w + 6 * 13 * s);
            for (int i = 0; i < 5; i++) sprite(c, step == 0 ? INVADER_A : INVADER_B, x0 + i * 15 * s, h * 0.2f + (i % 2) * 2 * s, s, a(acc, 0.55f));
            float sx = w * (0.15f + 0.7f * (0.5f + 0.5f * (float) Math.sin(cyc * 1.3)));
            p.setColor(a(acc2, 0.6f));
            c.drawRect(sx - 5 * s, h * 0.86f, sx + 5 * s, h * 0.86f + 3 * s, p);
            c.drawRect(sx - s, h * 0.86f - 2 * s, sx + s, h * 0.86f, p);
            float shot = frac(cyc * 0.9f);
            p.setColor(a(ink, 0.55f));
            c.drawRect(sx - s * 0.4f, h * 0.86f - shot * h * 0.6f, sx + s * 0.4f, h * 0.86f - shot * h * 0.6f + 3 * s, p);
        } else { // a chomper eating a row of dots, chased by a ghost
            float s = 4 * d, y = h * 0.78f, x = -60 * d + k * (w + 140 * d);
            p.setColor(a(ink, 0.45f));
            for (float dx = 20 * d; dx < w; dx += 22 * d) if (dx > x + 10 * d) c.drawRect(dx, y - s / 2, dx + s, y + s / 2, p);
            float mouth = (float) Math.abs(Math.sin(cyc * 10)) * 40;
            p.setColor(a(0xFFD600, 0.75f));
            c.drawArc(x - 9 * s / 2, y - 9 * s / 2, x + 9 * s / 2, y + 9 * s / 2, mouth, 360 - 2 * mouth, true, p);
            sprite(c, GHOST, x - 75 * d, y - 4 * s, s, a(acc, 0.7f));
            p.setColor(a(Color.WHITE, 0.8f));
            c.drawRect(x - 75 * d + 2 * s, y - 2 * s, x - 75 * d + 3 * s, y - s, p);
            c.drawRect(x - 75 * d + 6 * s, y - 2 * s, x - 75 * d + 7 * s, y - s, p);
        }
    }

    // ---- Synthwave: a sun on the horizon and a moving neon grid
    void synth(Canvas c, int w, int h) {
        float hor = h * 0.66f, sr = w * 0.28f, cx = w / 2f;
        p.setShader(new LinearGradient(0, hor - sr * 2, 0, hor, a(acc2, 0.55f), a(acc, 0.55f), Shader.TileMode.CLAMP));
        c.save();
        c.clipRect(0, 0, w, hor);
        c.drawCircle(cx, hor, sr, p);
        p.setShader(null);
        p.setColor(bg);
        for (int i = 0; i < 6; i++) { float yy = hor - sr * 0.12f * (i + 1) - i * i * 1.2f * d; c.drawRect(0, yy, w, yy + (2 + i) * d, p); }
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * d);
        for (int i = 0; i < 14; i++) { // lines coming toward you
            float z = frac(i / 14f + t * 0.12f);
            float yy = hor + (h - hor) * z * z;
            p.setColor(a(acc, 0.15f + 0.35f * z));
            c.drawLine(0, yy, w, yy, p);
        }
        p.setColor(a(acc, 0.3f));
        for (int i = -10; i <= 10; i++) c.drawLine(cx + i * w * 0.02f, hor, cx + i * w * 0.18f, h, p);
        p.setStyle(Paint.Style.FILL);
    }

    // ---- Galaxy: twinkling stars and a shooting star now and then
    void stars(Canvas c, int w, int h) {
        for (int i = 0; i < n; i++) {
            float tw = (float) (0.5 + 0.5 * Math.sin(t * (0.8 + ps[i] * 2) + pp[i] * 6.28));
            p.setColor(a(i % 7 == 0 ? acc2 : ink, 0.1f + 0.45f * tw * (0.4f + pz[i] * 0.6f)));
            c.drawCircle(px[i] * w, py[i] * h, (0.6f + pz[i] * 1.4f) * d, p);
        }
        float sc = t % 7f;
        if (sc < 0.9f) {
            float k = sc / 0.9f, sx = w * (0.2f + 0.6f * frac((float) Math.floor(t / 7f) * 0.37f)), sy = h * 0.15f;
            float x = sx + k * w * 0.4f, y = sy + k * h * 0.25f;
            p.setStrokeWidth(2 * d);
            p.setShader(new LinearGradient(x, y, x - 60 * d, y - 38 * d, a(ink, 0.8f * (1 - k)), a(ink, 0), Shader.TileMode.CLAMP));
            c.drawLine(x, y, x - 60 * d, y - 38 * d, p);
            p.setShader(null);
        }
    }

    // ---- Ocean / candy: bubbles floating up
    void bubbles(Canvas c, int w, int h) {
        p.setStrokeWidth(1.3f * d);
        for (int i = 0; i < n; i++) {
            float y = h * (1.1f - frac(py[i] + t * 0.03f * ps[i]) * 1.25f);
            float x = px[i] * w + (float) Math.sin(t * ps[i] + pp[i] * 6) * 12 * d;
            float r = (4 + pz[i] * 14) * d;
            p.setStyle(Paint.Style.FILL);
            p.setColor(a(light ? acc : acc2, 0.08f));
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(a(light ? acc : acc2, 0.3f));
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(a(Color.WHITE, 0.35f));
            c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.18f, p);
        }
    }

    // ---- Lava / pumpkin: glowing embers rising
    void embers(Canvas c, int w, int h) {
        for (int i = 0; i < n; i++) {
            float k = frac(py[i] + t * 0.05f * ps[i]);
            float y = h * (1.05f - k * 1.1f), x = px[i] * w + (float) Math.sin(t * 1.5f * ps[i] + pp[i] * 6) * 18 * d;
            float fl = (float) (0.6 + 0.4 * Math.sin(t * 9 * ps[i] + i));
            float r = (1.5f + pz[i] * 2.5f) * d;
            p.setShader(new RadialGradient(x, y, r * 4, a(i % 2 == 0 ? acc : acc2, 0.5f * fl * (1 - k)), a(acc, 0), Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r * 4, p);
            p.setShader(null);
            p.setColor(a(0xFFE0A0, 0.7f * fl * (1 - k)));
            c.drawCircle(x, y, r * 0.8f, p);
        }
    }

    // ---- Cherry / sakura: petals drifting down (mint: leaves)
    void petals(Canvas c, int w, int h, int col) {
        for (int i = 0; i < n; i++) {
            float y = h * (frac(py[i] + t * 0.035f * ps[i]) * 1.2f - 0.1f);
            float x = frac(px[i] + (float) Math.sin(t * 0.5f + pp[i] * 6) * 0.04f + t * 0.01f) * w;
            float s = (5 + pz[i] * 6) * d;
            c.save();
            c.translate(x, y);
            c.rotate((t * 60 * ps[i] + pp[i] * 360) % 360);
            c.scale(1f, 0.55f + 0.45f * (float) Math.abs(Math.sin(t * 2 * ps[i] + i)));
            p.setColor(a(col, 0.45f));
            c.drawOval(-s, -s * 0.6f, s, s * 0.6f, p);
            c.restore();
        }
    }

    // ---- Arctic / sky: snow
    void snow(Canvas c, int w, int h) {
        for (int i = 0; i < n; i++) {
            float y = h * (frac(py[i] + t * 0.04f * ps[i]) * 1.1f - 0.05f);
            float x = px[i] * w + (float) Math.sin(t * ps[i] + pp[i] * 6) * 14 * d;
            p.setColor(a(light ? acc : Color.WHITE, light ? 0.25f : 0.5f * (0.4f + pz[i] * 0.6f)));
            c.drawCircle(x, y, (1.2f + pz[i] * 2.6f) * d, p);
        }
    }

    // ---- Forest: fireflies wandering and glowing
    void fireflies(Canvas c, int w, int h) {
        for (int i = 0; i < n; i++) {
            float x = w * (px[i] + 0.08f * (float) Math.sin(t * 0.4f * ps[i] + pp[i] * 6));
            float y = h * (py[i] + 0.06f * (float) Math.cos(t * 0.33f * ps[i] + pp[i] * 9));
            float glow = (float) Math.max(0, Math.sin(t * (0.8 + ps[i]) + pp[i] * 6.28));
            int col = 0xD4FF6A;
            p.setShader(new RadialGradient(x, y, 14 * d, a(col, 0.45f * glow), a(col, 0), Shader.TileMode.CLAMP));
            c.drawCircle(x, y, 14 * d, p);
            p.setShader(null);
            p.setColor(a(0xF4FFB0, 0.85f * glow));
            c.drawCircle(x, y, 1.8f * d, p);
        }
    }

    // ---- Aurora / purple haze: waving light curtains
    void aurora(Canvas c, int w, int h) {
        for (int b = 0; b < 3; b++) {
            path.reset();
            float base = h * (0.18f + b * 0.12f);
            path.moveTo(0, base);
            for (int x = 0; x <= w; x += (int) (12 * d)) {
                float y = base + (float) (Math.sin(x / (w * 0.22) + t * (0.4 + b * 0.15) + b) * h * 0.05
                        + Math.sin(x / (w * 0.09) - t * 0.7) * h * 0.012);
                path.lineTo(x, y);
            }
            path.lineTo(w, base + h * 0.3f);
            path.lineTo(0, base + h * 0.3f);
            path.close();
            int col = b == 1 ? acc2 : acc;
            p.setShader(new LinearGradient(0, base - h * 0.06f, 0, base + h * 0.3f, a(col, 0.28f), a(col, 0), Shader.TileMode.CLAMP));
            c.drawPath(path, p);
        }
        p.setShader(null);
    }

    // ---- Gold / royal / lavender: little stars sparkling on and off
    void sparkle(Canvas c, int w, int h) {
        for (int i = 0; i < n; i++) {
            float k = frac(t * 0.25f * ps[i] + pp[i]);
            float s = (float) Math.sin(k * Math.PI);
            if (s < 0.05f) continue;
            float x = frac(px[i] + (float) Math.floor(t * 0.25f * ps[i] + pp[i]) * 0.31f) * w;
            float y = frac(py[i] + (float) Math.floor(t * 0.25f * ps[i] + pp[i]) * 0.57f) * h;
            float r = (4 + pz[i] * 7) * d * s;
            p.setColor(a(i % 2 == 0 ? acc : acc2, 0.6f * s));
            path.reset();
            path.moveTo(x, y - r); path.lineTo(x + r * 0.22f, y - r * 0.22f); path.lineTo(x + r, y); path.lineTo(x + r * 0.22f, y + r * 0.22f);
            path.lineTo(x, y + r); path.lineTo(x - r * 0.22f, y + r * 0.22f); path.lineTo(x - r, y); path.lineTo(x - r * 0.22f, y - r * 0.22f);
            path.close();
            c.drawPath(path, p);
        }
    }

    // ---- Coffee: steam curling up
    void steam(Canvas c, int w, int h) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 5; i++) {
            float bx = w * (0.15f + i * 0.18f);
            path.reset();
            boolean first = true;
            for (float k = 0; k <= 1.001f; k += 0.04f) {
                float y = h * (1.0f - k);
                float x = bx + (float) Math.sin(k * 7 + t * 0.9f + i * 1.7f) * 26 * d * k;
                if (first) { path.moveTo(x, y); first = false; } else path.lineTo(x, y);
            }
            p.setStrokeWidth((10 + i % 3 * 5) * d);
            p.setShader(new LinearGradient(0, h, 0, 0, a(ink, 0.0f), a(ink, 0.07f), Shader.TileMode.MIRROR));
            c.drawPath(path, p);
        }
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
    }

    // ---- Blood moon: a big red moon and drifting mist
    void moon(Canvas c, int w, int h) {
        float mx = w * 0.78f, my = h * 0.16f, r = w * 0.16f;
        float pulse = (float) (0.85 + 0.15 * Math.sin(t * 0.8));
        p.setShader(new RadialGradient(mx, my, r * 3, a(acc, 0.35f * pulse), a(acc, 0), Shader.TileMode.CLAMP));
        c.drawCircle(mx, my, r * 3, p);
        p.setShader(new RadialGradient(mx - r * 0.3f, my - r * 0.3f, r * 1.3f, a(acc2, 0.75f), a(acc, 0.6f), Shader.TileMode.CLAMP));
        c.drawCircle(mx, my, r, p);
        p.setShader(null);
        for (int i = 0; i < 4; i++) {
            float y = h * (0.35f + i * 0.17f), x = (frac(t * 0.015f * (1 + i * 0.3f) + i * 0.27f) * 1.6f - 0.3f) * w;
            p.setShader(new RadialGradient(x, y, w * 0.5f, a(ink, 0.05f), a(ink, 0), Shader.TileMode.CLAMP));
            c.drawOval(x - w * 0.5f, y - h * 0.06f, x + w * 0.5f, y + h * 0.06f, p);
        }
        p.setShader(null);
    }

    // ---- Neon night: glowing lines sweeping across
    void neon(Canvas c, int w, int h) {
        p.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 6; i++) {
            float k = frac(t * 0.08f * (1 + i * 0.25f) + i * 0.17f);
            float y = -h * 0.2f + k * h * 1.4f;
            int col = i % 2 == 0 ? acc : acc2;
            p.setStrokeWidth(8 * d);
            p.setColor(a(col, 0.08f));
            c.drawLine(-w * 0.2f, y + w * 0.3f, w * 1.2f, y - w * 0.3f, p);
            p.setStrokeWidth(1.6f * d);
            p.setColor(a(col, 0.45f));
            c.drawLine(-w * 0.2f, y + w * 0.3f, w * 1.2f, y - w * 0.3f, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    // ---- Steel: light rain
    void rain(Canvas c, int w, int h) {
        p.setStrokeWidth(1.2f * d);
        for (int i = 0; i < n; i++) {
            float y = h * (frac(py[i] + t * 0.5f * ps[i]) * 1.2f - 0.1f), x = frac(px[i] - t * 0.05f) * w;
            p.setColor(a(ink, 0.12f + pz[i] * 0.12f));
            c.drawLine(x, y, x - 6 * d, y + 18 * d, p);
        }
    }

    // ---- Paper / graphite / plain: slow drifting specks
    void dust(Canvas c, int w, int h) {
        for (int i = 0; i < n; i++) {
            float x = frac(px[i] + t * 0.006f * ps[i]) * w, y = frac(py[i] + (float) Math.sin(t * 0.2f + pp[i] * 6) * 0.02f) * h;
            p.setColor(a(ink, 0.06f + pz[i] * 0.08f));
            c.drawCircle(x, y, (1 + pz[i] * 1.8f) * d, p);
        }
    }

    // ---- Wild cards: a slowly swirling paint background, an old-TV glow, and playing cards floating by
    static final String[] SUITS = {"\u2660", "\u2665", "\u2663", "\u2666"};
    void cards(Canvas c, int w, int h) {
        float cx = w / 2f, cy = h / 2f, R = (float) Math.hypot(w, h) * 0.75f;
        for (int k = 0; k < 7; k++) { // twisting bands
            float rr = R * (1f - k * 0.13f);
            float ang = t * (k % 2 == 0 ? 8f : -6f) + k * 23f;
            c.save();
            c.rotate(ang, cx, cy);
            p.setColor(a(k % 2 == 0 ? acc : acc2, light ? 0.10f : 0.22f));
            c.drawOval(cx - rr, cy - rr * 0.55f, cx + rr, cy + rr * 0.55f, p);
            c.restore();
        }
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            float cw = (34 + pz[i] * 22) * d, ch = cw * 1.4f;
            float x = px[i] * w + (float) Math.sin(t * 0.4f + pp[i] * 6) * 18 * d;
            float y = (1.2f - frac(py[i] + t * 0.025f * ps[i])) * (h + ch * 2) - ch;
            float rot = (float) Math.sin(t * 0.5f + pp[i] * 9) * 18f;
            c.save();
            c.translate(x, y);
            c.rotate(rot);
            p.setColor(a(0xFFFFFF, 0.9f));
            c.drawRoundRect(-cw / 2, -ch / 2, cw / 2, ch / 2, 4 * d, 4 * d, p);
            boolean red = i % 4 == 1 || i % 4 == 3;
            p.setColor(red ? 0xFFE53935 : 0xFF1A1A2E);
            p.setTextSize(cw * 0.6f);
            c.drawText(SUITS[i % 4], 0, cw * 0.22f, p);
            p.setTextSize(cw * 0.26f);
            c.drawText(String.valueOf("A23456789JQK".charAt(i % 12)), -cw * 0.3f, -ch * 0.3f, p);
            c.restore();
        }
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(a(0x000000, 0.10f)); // old-TV lines
        for (float y = 0; y < h; y += 3 * d) c.drawRect(0, y, w, y + d, p);
    }

    // ---- Chess: a board slowly sliding by, with pieces drifting over it
    /** Themes whose background is a still picture. */
    static boolean still(String fx) { return fx.equals("cassette") || fx.equals("vinyl") || fx.equals("gameboy") || fx.equals("comic"); }

    // ---- Cassette: 80s stripes across a corner and two big tape reels
    void cassette(Canvas c, int w, int h) {
        int[] band = {0xFFFF6B35, 0xFFF7C548, 0xFF2EC4B6, 0xFFE71D36};
        c.save();
        c.rotate(-24, 0, h);
        for (int k = 0; k < 4; k++) { p.setColor(a(band[k], 0.22f)); c.drawRect(-w, h - h * 0.28f + k * 16 * d, w * 2, h - h * 0.28f + (k + 1) * 16 * d, p); }
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        for (int k = 0; k < 2; k++) {
            float cx = w * (k == 0 ? 0.62f : 0.9f), cy = h * 0.17f, r = 34 * d;
            p.setStrokeWidth(3 * d); p.setColor(a(ink, 0.08f)); c.drawCircle(cx, cy, r, p);
            p.setStrokeWidth(10 * d); c.drawCircle(cx, cy, r * 0.55f, p);
            p.setStrokeWidth(3 * d);
            for (int s = 0; s < 6; s++) { double an = s * Math.PI / 3; c.drawLine(cx, cy, cx + (float) Math.cos(an) * r * 0.3f, cy + (float) Math.sin(an) * r * 0.3f, p); }
        }
        p.setStyle(Paint.Style.FILL);
    }

    // ---- Vinyl: a big record in the corner, grooves and a red label
    void vinyl(Canvas c, int w, int h) {
        float cx = w * 0.95f, cy = h * 0.88f, r = Math.max(w, h) * 0.5f;
        p.setColor(0xFF070707); c.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d);
        for (float g = r * 0.38f; g < r; g += 5 * d) { p.setColor(a(0xFFFFFF, g % (15 * d) < 5 * d ? 0.06f : 0.03f)); c.drawCircle(cx, cy, g, p); }
        p.setStyle(Paint.Style.FILL);
        p.setColor(a(acc, 0.7f)); c.drawCircle(cx, cy, r * 0.3f, p);
        p.setColor(0xFF070707); c.drawCircle(cx, cy, 6 * d, p);
        p.setColor(a(0xFFFFFF, 0.05f)); // the shine
        c.drawArc(cx - r, cy - r, cx + r, cy + r, 200, 25, true, p);
    }

    // ---- Game Boy: the green screen's little pixels and a dark frame
    void gameboy(Canvas c, int w, int h) {
        float g = 5 * d;
        p.setColor(a(0x000000, 0.10f));
        for (float y = 0; y < h; y += g) c.drawRect(0, y, w, y + d * 0.6f, p);
        for (float x = 0; x < w; x += g) c.drawRect(x, 0, x + d * 0.6f, h, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(14 * d); p.setColor(a(0x000000, 0.25f));
        c.drawRect(0, 0, w, h, p);
        p.setStyle(Paint.Style.FILL);
    }

    // ---- Comic: halftone dots fading from two corners and a "POW" burst
    void comic(Canvas c, int w, int h) {
        float g = 14 * d, maxD = (float) Math.hypot(w, h) * 0.55f;
        for (float y = g / 2; y < h; y += g)
            for (float x = g / 2; x < w; x += g) {
                float d1 = (float) Math.hypot(x, y) / maxD, d2 = (float) Math.hypot(w - x, h - y) / maxD;
                float k1 = Math.max(0, 1 - d1), k2 = Math.max(0, 1 - d2);
                if (k1 > 0) { p.setColor(a(acc, 0.18f)); c.drawCircle(x, y, k1 * g * 0.42f, p); }
                if (k2 > 0) { p.setColor(a(acc2, 0.18f)); c.drawCircle(x, y, k2 * g * 0.42f, p); }
            }
        float bx = w * 0.82f, by = h * 0.12f, R = 46 * d;
        Path burst = new Path();
        for (int k = 0; k < 24; k++) {
            double an = k * Math.PI / 12;
            float rr = k % 2 == 0 ? R : R * 0.62f;
            float x = bx + (float) Math.cos(an) * rr, y = by + (float) Math.sin(an) * rr;
            if (k == 0) burst.moveTo(x, y); else burst.lineTo(x, y);
        }
        burst.close();
        p.setColor(a(0xFFE14D, 0.55f)); c.drawPath(burst, p);
        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true); p.setTextSize(20 * d); p.setColor(a(0x111111, 0.5f));
        c.drawText("POW!", bx, by + 7 * d, p);
        p.setFakeBoldText(false); p.setTextAlign(Paint.Align.LEFT);
    }

    static final String[] PIECES = {"\u265A", "\u265B", "\u265C", "\u265D", "\u265E", "\u265F"};
    void chess(Canvas c, int w, int h) {
        float sq = 46 * d, off = (t * 6 * d) % (sq * 2);
        p.setColor(a(acc, light ? 0.07f : 0.08f));
        for (float y = -sq * 2 + off; y < h + sq; y += sq)
            for (float x = -sq * 2 + off; x < w + sq; x += sq) {
                int ix = Math.round((x - off) / sq), iy = Math.round((y - off) / sq);
                if (((ix + iy) & 1) == 0) c.drawRect(x, y, x + sq, y + sq, p);
            }
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            float size = (26 + pz[i] * 30) * d;
            float x = frac(px[i] + t * 0.008f * ps[i]) * (w + size * 2) - size;
            float y = py[i] * h + (float) Math.sin(t * 0.5f + pp[i] * 6) * 10 * d;
            float al = (light ? 0.05f : 0.06f) + pz[i] * 0.05f; // faint, so they never look like they're on top
            if (bl > 0) { // best part: the pieces march into a spinning ring and light up
                double ang = i * Math.PI * 2 / n + bs * 1.8;
                float rr = Math.min(w, h) * 0.33f;
                x += (w / 2f + (float) Math.cos(ang) * rr - x) * bl;
                y += (h * 0.45f + (float) Math.sin(ang) * rr - y) * bl;
                size *= 1 + 0.5f * bl;
                al += 0.3f * bl;
            }
            p.setTextSize(size);
            p.setColor(a(i % 2 == 0 ? 0xFFFFFF : acc, al));
            c.drawText(PIECES[i % PIECES.length], x, y, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    // ---- Sunset and others: big soft glowing orbs drifting
    void orbs(Canvas c, int w, int h) {
        for (int i = 0; i < n; i++) {
            float x = w * (px[i] + 0.12f * (float) Math.sin(t * 0.1f * ps[i] + pp[i] * 6));
            float y = h * (py[i] + 0.1f * (float) Math.cos(t * 0.08f * ps[i] + pp[i] * 6));
            float r = w * (0.25f + pz[i] * 0.3f);
            p.setShader(new RadialGradient(x, y, r, a(i % 2 == 0 ? acc : acc2, light ? 0.10f : 0.16f), a(acc, 0), Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, p);
        }
        p.setShader(null);
    }
}
