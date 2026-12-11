package com.mymusic.app;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Finds a song's "best part": it listens to the whole song (on the phone, quickly, without playing it)
 * and looks for the stretch where it is loudest and fullest, especially right after it builds up,
 * like a chorus or a drop. Returns where that starts in ms, or -1 if there's no clear best part.
 */
final class BestPart {
    static final int BUCKET_MS = 500;

    static int find(Context c, Uri uri) {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(c, uri, null);
            int track = -1;
            MediaFormat f = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat tf = ex.getTrackFormat(i);
                String mime = tf.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { track = i; f = tf; break; }
            }
            if (track < 0) return -1;
            long durUs = f.containsKey(MediaFormat.KEY_DURATION) ? f.getLong(MediaFormat.KEY_DURATION) : 0;
            if (durUs < 45_000_000L || durUs > 15 * 60_000_000L) return -1; // too short or too long to have a "best part"
            ex.selectTrack(track);
            codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            codec.configure(f, null, null, 0);
            codec.start();
            int buckets = (int) (durUs / 1000 / BUCKET_MS) + 2;
            double[] sum = new double[buckets];
            int[] cnt = new int[buckets];
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inDone = false, outDone = false;
            long started = System.currentTimeMillis();
            while (!outDone) {
                if (System.currentTimeMillis() - started > 20000) return -1; // give up on a very slow phone
                if (!inDone) {
                    int ib = codec.dequeueInputBuffer(10000);
                    if (ib >= 0) {
                        ByteBuffer in = codec.getInputBuffer(ib);
                        int n = ex.readSampleData(in, 0);
                        if (n < 0) { codec.queueInputBuffer(ib, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true; }
                        else { codec.queueInputBuffer(ib, 0, n, ex.getSampleTime(), 0); ex.advance(); }
                    }
                }
                int ob = codec.dequeueOutputBuffer(info, 10000);
                if (ob >= 0) {
                    if (info.size > 0) {
                        ByteBuffer out = codec.getOutputBuffer(ob);
                        out.position(info.offset);
                        out.limit(info.offset + info.size);
                        ShortBuffer sb = out.order(ByteOrder.nativeOrder()).asShortBuffer();
                        int b = (int) (info.presentationTimeUs / 1000 / BUCKET_MS);
                        if (b >= 0 && b < buckets) {
                            double s2 = 0;
                            int k = 0;
                            for (int i = 0; i < sb.limit(); i += 8) { double v = sb.get(i); s2 += v * v; k++; } // every 8th sample is plenty
                            sum[b] += s2;
                            cnt[b] += k;
                        }
                    }
                    codec.releaseOutputBuffer(ob, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                }
            }
            // loudness of each half second
            List<Double> e = new ArrayList<>();
            for (int i = 0; i < buckets; i++) if (cnt[i] > 0) e.add(Math.sqrt(sum[i] / cnt[i]));
            int n = e.size();
            if (n < 60) return -1;
            double[] l = new double[n];
            for (int i = 0; i < n; i++) { // smooth over 2 seconds
                double a = 0; int k = 0;
                for (int j = Math.max(0, i - 2); j <= Math.min(n - 1, i + 1); j++) { a += e.get(j); k++; }
                l[i] = a / k;
            }
            double[] sorted = l.clone();
            Arrays.sort(sorted);
            double median = sorted[n / 2];
            if (median <= 0) return -1;
            int win = 16; // 8 seconds
            int best = -1;
            double bestScore = -1;
            for (int i = Math.max(16, (int) (n * 0.15)); i < (int) (n * 0.85) - win; i++) {
                double now = mean(l, i, i + win), before = mean(l, i - 16, i), start = mean(l, i, i + 6);
                double score = now + 0.7 * Math.max(0, start - before); // loud, and even better if it jumps up
                if (score > bestScore) { bestScore = score; best = i; }
            }
            if (best < 0 || mean(l, best, best + win) < median * 1.08) return -1; // no part clearly stands out
            return Math.max(0, best * BUCKET_MS - 250);
        } catch (Exception e) {
            return -1;
        } finally {
            try { if (codec != null) { codec.stop(); codec.release(); } } catch (Exception ignored) { }
            ex.release();
        }
    }

    static double mean(double[] a, int from, int to) {
        double s = 0;
        for (int i = from; i < to; i++) s += a[i];
        return s / Math.max(1, to - from);
    }
}
