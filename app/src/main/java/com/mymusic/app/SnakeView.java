package com.mymusic.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayDeque;
import java.util.Random;

/** A small Snake game. Swipe to turn, tap to start or restart. */
public class SnakeView extends View {

    public interface Listener { void onScore(int score, boolean gameOver); }

    static final int N = 18; // grid size
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Handler h = new Handler(Looper.getMainLooper());
    final Random rnd = new Random();
    final ArrayDeque<int[]> body = new ArrayDeque<>();
    int dx = 1, dy = 0, nextDx = 1, nextDy = 0;
    int foodX, foodY, score = 0;
    boolean running = false, over = false;
    int bg, cell, snake, head, food, ink;
    Listener listener;
    float downX, downY;

    public SnakeView(Context c, int bg, int cell, int snake, int head, int food, int ink, Listener l) {
        super(c);
        this.bg = bg; this.cell = cell; this.snake = snake; this.head = head; this.food = food; this.ink = ink;
        this.listener = l;
        reset();
    }

    void reset() {
        body.clear();
        body.addFirst(new int[]{5, 9});
        body.addFirst(new int[]{6, 9});
        body.addFirst(new int[]{7, 9});
        dx = nextDx = 1; dy = nextDy = 0;
        score = 0; over = false;
        placeFood();
        if (listener != null) listener.onScore(0, false);
        invalidate();
    }

    void placeFood() {
        while (true) {
            int x = rnd.nextInt(N), y = rnd.nextInt(N);
            boolean hit = false;
            for (int[] b : body) if (b[0] == x && b[1] == y) { hit = true; break; }
            if (!hit) { foodX = x; foodY = y; return; }
        }
    }

    final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            step();
            invalidate();
            if (running) h.postDelayed(this, Math.max(70, 150 - score * 3));
        }
    };

    void step() {
        dx = nextDx; dy = nextDy;
        int[] hd = body.peekFirst();
        int nx = hd[0] + dx, ny = hd[1] + dy;
        boolean dead = nx < 0 || ny < 0 || nx >= N || ny >= N;
        if (!dead) for (int[] b : body) if (b[0] == nx && b[1] == ny) { dead = true; break; }
        if (dead) {
            running = false; over = true;
            if (listener != null) listener.onScore(score, true);
            return;
        }
        body.addFirst(new int[]{nx, ny});
        if (nx == foodX && ny == foodY) {
            score++;
            placeFood();
            if (listener != null) listener.onScore(score, false);
        } else {
            body.removeLast();
        }
    }

    public void stop() { running = false; h.removeCallbacks(tick); }

    void start() {
        if (over) reset();
        if (!running) { running = true; h.postDelayed(tick, 150); }
        invalidate();
    }

    void turn(int x, int y) {
        if (x == -dx && y == -dy) return; // can't reverse
        nextDx = x; nextDy = y;
    }

    @Override
    protected void onMeasure(int w, int hgt) {
        int size = Math.min(MeasureSpec.getSize(w), MeasureSpec.getSize(hgt));
        if (MeasureSpec.getMode(hgt) == MeasureSpec.UNSPECIFIED) size = MeasureSpec.getSize(w);
        setMeasuredDimension(size, size);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); return true; }
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float ddx = e.getX() - downX, ddy = e.getY() - downY;
            float min = getWidth() / 20f;
            if (Math.abs(ddx) < min && Math.abs(ddy) < min) { if (!running) start(); return true; }
            if (!running) start();
            if (Math.abs(ddx) > Math.abs(ddy)) turn(ddx > 0 ? 1 : -1, 0);
            else turn(0, ddy > 0 ? 1 : -1);
            return true;
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), s = w / N, r = s * 0.28f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(bg);
        c.drawRoundRect(new RectF(0, 0, w, w), s, s, p);
        p.setColor(cell);
        for (int x = 0; x < N; x++)
            for (int y = 0; y < N; y++)
                if ((x + y) % 2 == 0) c.drawRect(x * s, y * s, x * s + s, y * s + s, p);
        p.setColor(food);
        c.drawCircle(foodX * s + s / 2, foodY * s + s / 2, s * 0.38f, p);
        boolean first = true;
        for (int[] b : body) {
            p.setColor(first ? head : snake);
            c.drawRoundRect(new RectF(b[0] * s + 1, b[1] * s + 1, b[0] * s + s - 1, b[1] * s + s - 1), r, r, p);
            first = false;
        }
        if (!running) {
            p.setColor(Color.argb(150, 0, 0, 0));
            c.drawRoundRect(new RectF(0, 0, w, w), s, s, p);
            p.setColor(Color.WHITE);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(w / 13f);
            c.drawText(over ? "Game over: " + score : "Tap to start", w / 2, w / 2 - w / 30, p);
            p.setTextSize(w / 24f);
            c.drawText(over ? "Tap to play again" : "Swipe to turn", w / 2, w / 2 + w / 14, p);
        }
    }
}
