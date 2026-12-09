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
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        PetArt a = new PetArt();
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
