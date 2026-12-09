package com.mymusic.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

/** Draws the app's animals (cat, dog, frog, penguin). Used by the dancing pet and the pet widget. */
final class PetArt {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    float u; // one unit = 1/100 of the drawing
    boolean dirty = false; // needs a bath: muddy spots
    String hat = "none", outfit = "none"; // unlocked by levelling up
    float scale = 1f;                     // grows with its level

    static final int INK = 0xFF2B2B33;

    float X(float v) { return v * u; }

    void oval(Canvas c, float l, float t, float r, float b, int col) { p.setStyle(Paint.Style.FILL); p.setColor(col); c.drawOval(X(l), X(t), X(r), X(b), p); }
    void circle(Canvas c, float x, float y, float r, int col) { p.setStyle(Paint.Style.FILL); p.setColor(col); c.drawCircle(X(x), X(y), X(r), p); }
    void line(Canvas c, float x1, float y1, float x2, float y2, float w, int col) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(X(w)); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(col);
        c.drawLine(X(x1), X(y1), X(x2), X(y2), p);
    }
    void tri(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3, int col) {
        path.reset(); path.moveTo(X(x1), X(y1)); path.lineTo(X(x2), X(y2)); path.lineTo(X(x3), X(y3)); path.close();
        p.setStyle(Paint.Style.FILL); p.setColor(col); c.drawPath(path, p);
    }
    void arc(Canvas c, float l, float t, float r, float b, float start, float sweep, float w, int col) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(X(w)); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(col);
        c.drawArc(X(l), X(t), X(r), X(b), start, sweep, false, p);
    }
    void eyes(Canvas c, float lx, float rx, float y, float r, boolean closed, boolean sad) {
        if (closed) {
            arc(c, lx - r, y - r, lx + r, y + r, 20, 140, 2.2f, INK);
            arc(c, rx - r, y - r, rx + r, y + r, 20, 140, 2.2f, INK);
        } else {
            circle(c, lx, y, r, INK); circle(c, rx, y, r, INK);
            circle(c, lx - r * 0.3f, y - r * 0.35f, r * 0.35f, Color.WHITE); circle(c, rx - r * 0.3f, y - r * 0.35f, r * 0.35f, Color.WHITE);
            if (sad) { // worried eyebrows
                line(c, lx - r * 1.3f, y - r * 1.9f, lx + r * 0.9f, y - r * 2.6f, 1.6f, INK);
                line(c, rx + r * 1.3f, y - r * 1.9f, rx - r * 0.9f, y - r * 2.6f, 1.6f, INK);
            }
        }
    }

    /**
     * Draws one animal in a 100×100 box (its feet near the bottom).
     * dancing: music on; closed: eyes shut (asleep/blink); sad: hungry or unhappy; beat 0..1; wag: tail angle.
     */
    void draw(Canvas c, float size, String kind, boolean dancing, boolean closed, boolean sad, float beat, float wag) {
        u = size / 100f;
        c.save();
        if (scale != 1f) c.scale(scale, scale, X(50), X(97));
        // where things go on each animal: head top, neck, eye height, eye x's, head half-width
        float top, neck, ey, ex1, ex2, hw;
        switch (kind) {
            case "dog": top = 15; neck = 62; ey = 36; ex1 = 40; ex2 = 60; hw = 26; break;
            case "frog": top = 17; neck = 69; ey = 30; ex1 = 34; ex2 = 66; hw = 31; break;
            case "penguin": top = 19; neck = 50; ey = 33; ex1 = 42; ex2 = 58; hw = 27; break;
            default: top = 14; neck = 63; ey = 38; ex1 = 40; ex2 = 60; hw = 27;
        }
        if (outfit.equals("cape")) {
            path.reset(); path.moveTo(X(34), X(neck)); path.lineTo(X(66), X(neck)); path.lineTo(X(80), X(95)); path.lineTo(X(20), X(95)); path.close();
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFD32F2F); c.drawPath(path, p);
        }
        switch (kind) {
            case "dog": dog(c, dancing, closed, sad, beat, wag); break;
            case "frog": frog(c, dancing, closed, sad, beat); break;
            case "penguin": penguin(c, dancing, closed, sad, beat); break;
            default: cat(c, dancing, closed, sad, beat, wag);
        }
        if (dirty) { // mud spots and a little fly
            oval(c, 34, 66, 42, 72, 0x99694A2B); oval(c, 56, 76, 66, 82, 0x99694A2B); oval(c, 44, 30, 50, 35, 0x88694A2B);
            circle(c, 80, 30, 1.8f, INK);
            line(c, 78, 28, 76, 25, 0.8f, 0x99FFFFFF); line(c, 82, 28, 84, 25, 0.8f, 0x99FFFFFF);
        }
        dress(c, kind, top, neck, ey, ex1, ex2, hw, closed);
        c.restore();
    }

    void dress(Canvas c, String kind, float T, float N, float ey, float ex1, float ex2, float hw, boolean closed) {
        float er = kind.equals("frog") ? 10 : 7;
        switch (outfit) {
            case "scarf":
                p.setStyle(Paint.Style.FILL); p.setColor(0xFFE53935);
                c.drawRoundRect(X(32), X(N - 3), X(68), X(N + 4), X(3), X(3), p);
                c.drawRoundRect(X(56), X(N + 1), X(63), X(N + 15), X(2), X(2), p);
                line(c, 57, N + 13, 62, N + 13, 1, 0xFFFFCDD2);
                break;
            case "bowtie":
                tri(c, 50, N, 41, N - 5, 41, N + 5, 0xFF7E57C2); tri(c, 50, N, 59, N - 5, 59, N + 5, 0xFF7E57C2);
                circle(c, 50, N, 2.2f, 0xFF5E35B1);
                break;
            case "glasses":
                arc(c, ex1 - er, ey - er, ex1 + er, ey + er, 0, 360, 1.6f, INK);
                arc(c, ex2 - er, ey - er, ex2 + er, ey + er, 0, 360, 1.6f, INK);
                line(c, ex1 + er, ey, ex2 - er, ey, 1.6f, INK);
                break;
            case "sunglasses":
                oval(c, ex1 - er, ey - er * 0.7f, ex1 + er, ey + er * 0.7f, 0xEE111111);
                oval(c, ex2 - er, ey - er * 0.7f, ex2 + er, ey + er * 0.7f, 0xEE111111);
                line(c, ex1 + er, ey - 1, ex2 - er, ey - 1, 1.8f, 0xFF111111);
                line(c, ex1 - er * 0.5f, ey - er * 0.3f, ex1 - er * 0.1f, ey - er * 0.45f, 1, 0x88FFFFFF);
                break;
            default: break;
        }
        switch (hat) {
            case "bow":
                tri(c, 62, T + 3, 54, T - 4, 54, T + 10, 0xFFFF6FA5); tri(c, 62, T + 3, 70, T - 4, 70, T + 10, 0xFFFF6FA5);
                circle(c, 62, T + 3, 2.5f, 0xFFE91E63);
                break;
            case "cap":
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF1E88E5);
                c.drawArc(X(34), X(T - 9), X(66), X(T + 11), 180, 180, true, p);
                oval(c, 52, T - 1, 78, T + 4, 0xFF1565C0);
                circle(c, 50, T - 9, 1.8f, 0xFF1565C0);
                break;
            case "headphones":
                arc(c, 50 - hw, T - 3, 50 + hw, T + 2 * (ey - T) + 10, 195, 150, 3.5f, 0xFF424242);
                oval(c, 50 - hw - 5, ey - 6, 50 - hw + 5, ey + 9, 0xFFFF5252);
                oval(c, 50 + hw - 5, ey - 6, 50 + hw + 5, ey + 9, 0xFFFF5252);
                break;
            case "party":
                tri(c, 41, T + 3, 59, T + 3, 50, T - 20, 0xFF26C6DA);
                line(c, 44, T - 3, 55, T - 6, 2, 0xFFFFEB3B); line(c, 46, T - 10, 53, T - 12, 2, 0xFFFF4081);
                circle(c, 50, T - 20, 3, 0xFFFFEB3B);
                break;
            case "flowers": {
                int[] cols = {0xFFFF8A80, 0xFFFFF176, 0xFFCE93D8, 0xFF80DEEA, 0xFFFFAB91};
                for (int i = 0; i < 5; i++) {
                    float fx = 32 + i * 9, fy = T + 3 - (float) Math.sin(Math.PI * i / 4) * 5;
                    circle(c, fx, fy, 4, cols[i]); circle(c, fx, fy, 1.6f, 0xFFFFFFFF);
                }
                break;
            }
            case "crown":
                path.reset();
                path.moveTo(X(37), X(T + 3)); path.lineTo(X(37), X(T - 10)); path.lineTo(X(43.5f), X(T - 3)); path.lineTo(X(50), X(T - 14));
                path.lineTo(X(56.5f), X(T - 3)); path.lineTo(X(63), X(T - 10)); path.lineTo(X(63), X(T + 3)); path.close();
                p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFC107); c.drawPath(path, p);
                circle(c, 50, T - 2, 2, 0xFFE53935); circle(c, 42, T - 1, 1.5f, 0xFF29B6F6); circle(c, 58, T - 1, 1.5f, 0xFF29B6F6);
                break;
            case "wizard":
                tri(c, 37, T + 3, 63, T + 3, 56, T - 28, 0xFF5E35B1);
                oval(c, 30, T, 70, T + 7, 0xFF4527A0);
                circle(c, 50, T - 8, 2.2f, 0xFFFFEB3B); circle(c, 55, T - 16, 1.4f, 0xFFFFEB3B);
                break;
            default: break;
        }
    }

    void mouth(Canvas c, float cx, float y, float w, boolean happy, boolean sad, int col) {
        if (sad) arc(c, cx - w, y, cx + w, y + w * 1.4f, 200, 140, 1.8f, col);
        else if (happy) arc(c, cx - w, y - w * 0.6f, cx + w, y + w * 0.9f, 20, 140, 1.8f, col);
    }

    void cat(Canvas c, boolean dancing, boolean closed, boolean sad, float beat, float wag) {
        int fur = 0xFFF4A261, dark = 0xFFD9822B, pink = 0xFFFFB4C2;
        line(c, 70, 82, 88, 62 + wag, 7, dark);
        oval(c, 26, 58, 74, 94, fur);
        oval(c, 36, 70, 64, 92, 0xFFFFE0C2);
        tri(c, 26, 34, 32, 8, 46, 26, fur); tri(c, 74, 34, 68, 8, 54, 26, fur);
        tri(c, 30, 30, 33, 15, 42, 26, pink); tri(c, 70, 30, 67, 15, 58, 26, pink);
        circle(c, 50, 40, 26, fur);
        eyes(c, 40, 60, 38, 4.2f, closed, sad);
        tri(c, 47, 46, 53, 46, 50, 50, pink);
        for (int k = -1; k <= 1; k += 2) {
            line(c, 50 + k * 8, 48, 50 + k * 26, 45, 1.2f, 0xFF8C5A2B);
            line(c, 50 + k * 8, 51, 50 + k * 25, 53, 1.2f, 0xFF8C5A2B);
        }
        mouth(c, 50, 50, 6, dancing, sad, INK);
        float paw = dancing ? beat * 8 : 0;
        oval(c, 30, 84 - paw, 42, 94 - paw, dark); oval(c, 58, 84, 70, 94, dark);
    }

    void dog(Canvas c, boolean dancing, boolean closed, boolean sad, float beat, float wag) {
        int fur = 0xFFC68B59, dark = 0xFF8D5B35, light = 0xFFF1D3B3;
        line(c, 72, 80, 86, 66 + wag, 6, fur);
        oval(c, 26, 58, 74, 94, fur);
        oval(c, 38, 70, 62, 92, light);
        circle(c, 50, 40, 25, fur);
        float flap = dancing ? beat * 10 : 0;
        c.save(); c.rotate(18 + flap, X(28), X(26)); oval(c, 18, 22, 34, 58, dark); c.restore();
        c.save(); c.rotate(-18 - flap, X(72), X(26)); oval(c, 66, 22, 82, 58, dark); c.restore();
        oval(c, 38, 44, 62, 60, light);
        eyes(c, 40, 60, 36, 4f, closed, sad);
        oval(c, 45, 45, 55, 52, INK);
        if (dancing && !sad) oval(c, 46, 54, 54, 66, 0xFFFF7A90);
        if (sad) mouth(c, 50, 54, 5, false, true, INK);
        float paw = dancing ? beat * 8 : 0;
        oval(c, 30, 84, 42, 94, dark); oval(c, 58, 84 - paw, 70, 94 - paw, dark);
    }

    void frog(Canvas c, boolean dancing, boolean closed, boolean sad, float beat) {
        int g = 0xFF6BCB77, dg = 0xFF3E9E4D;
        float sq = dancing ? beat * 4 : 0;
        oval(c, 18 - sq, 50 + sq, 82 + sq, 94, g);
        oval(c, 32, 68, 68, 92, 0xFFC9F2C7);
        oval(c, 20, 30, 80, 70, g);
        circle(c, 34, 30, 13, g); circle(c, 66, 30, 13, g);
        circle(c, 34, 30, 9, Color.WHITE); circle(c, 66, 30, 9, Color.WHITE);
        if (closed) { line(c, 27, 30, 41, 30, 2.2f, INK); line(c, 59, 30, 73, 30, 2.2f, INK); }
        else { circle(c, 35, 31, 5, INK); circle(c, 67, 31, 5, INK); }
        if (sad) arc(c, 38, 50, 62, 66, 200, 140, 2.4f, dg);
        else arc(c, 34, 40, 66, dancing ? 62 : 56, 15, 150, 2.4f, dg);
        circle(c, 28, 54, 4, 0x55FF6B8A); circle(c, 72, 54, 4, 0x55FF6B8A);
        float paw = dancing ? beat * 8 : 0;
        oval(c, 16, 86 - paw, 36, 96 - paw, dg); oval(c, 64, 86, 84, 96, dg);
    }

    void penguin(Canvas c, boolean dancing, boolean closed, boolean sad, float beat) {
        int body = 0xFF2B2D42, orange = 0xFFFFA62B;
        float flap = dancing ? beat * 30 : 0;
        c.save(); c.rotate(20 + flap, X(26), X(52)); oval(c, 14, 50, 30, 80, body); c.restore();
        c.save(); c.rotate(-20 - flap, X(74), X(52)); oval(c, 70, 50, 86, 80, body); c.restore();
        oval(c, 24, 18, 76, 94, body);
        oval(c, 32, 36, 68, 92, Color.WHITE);
        oval(c, 34, 22, 66, 48, Color.WHITE);
        eyes(c, 42, 58, 33, 3.6f, closed, sad);
        tri(c, 44, 40, 56, 40, 50, dancing ? 50 : 47, orange);
        circle(c, 35, 44, 3, 0x55FF6B8A); circle(c, 65, 44, 3, 0x55FF6B8A);
        float step = dancing ? beat * 6 : 0;
        oval(c, 30, 90 - step, 46, 98 - step, orange); oval(c, 54, 90, 70, 98, orange);
    }

    /** A gravestone (the pet died). */
    void grave(Canvas c, float size) {
        u = size / 100f;
        oval(c, 18, 86, 82, 98, 0xFF5B8C3A);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF9AA3AD);
        c.drawRoundRect(X(28), X(26), X(72), X(92), X(22), X(22), p);
        p.setColor(0xFF7D8590);
        c.drawRect(X(28), X(70), X(72), X(92), p);
        line(c, 50, 38, 50, 62, 4, 0xFF5E6670);
        line(c, 41, 46, 59, 46, 4, 0xFF5E6670);
    }

    /** The pet as a picture, for the home-screen widget. */
    static Bitmap bitmap(int px, String kind, boolean dead, boolean sleeping, boolean sad, boolean happy) {
        return bitmap(px, kind, dead, sleeping, sad, happy, false);
    }

    static Bitmap bitmap(int px, String kind, boolean dead, boolean sleeping, boolean sad, boolean happy, boolean dirty) {
        return bitmap(px, kind, dead, sleeping, sad, happy, dirty, "none", "none", 1f);
    }

    static Bitmap bitmap(int px, String kind, boolean dead, boolean sleeping, boolean sad, boolean happy, boolean dirty, String hat, String outfit, float scale) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        PetArt a = new PetArt();
        a.hat = hat; a.outfit = outfit; a.scale = scale * (hat.equals("none") ? 1f : 0.82f); // room for the hat
        a.dirty = dirty && !dead;
        if (dead) a.grave(c, px);
        else {
            a.u = px / 100f;
            a.oval(c, 24, 90, 76, 97, 0x3C000000);
            a.draw(c, px, kind, happy, sleeping, sad, 0.6f, happy ? 8 : 2);
        }
        return b;
    }
}
