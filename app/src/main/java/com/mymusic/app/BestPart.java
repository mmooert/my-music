package com.mymusic.app;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Finds a song's best part by listening to it on the phone (quickly, without playing it), like a music analyst would:
 *  - how loud and full each moment is,
 *  - which part keeps coming back (the chorus repeats: it compares the notes of every 4 seconds with every other),
 *  - where the song suddenly builds up or drops,
 * then picks the strongest repeated section and snaps to the exact moment it hits.
 * Returns where that starts in ms, or -1 if it couldn't listen to the song.
 */
final class BestPart {
    static final int HOP_MS = 500, TARGET_SR = 11025, FFT = 2048;

    // ---- listening state
    float[] ring = new float[FFT];
    int ringPos = 0, hopN = 0, hopLen;
    double hopSq = 0;
    float acc = 0;
    int accN = 0, down = 1, sr2;
    final List<Float> rms = new ArrayList<>(), flux = new ArrayList<>();
    final List<float[]> chroma = new ArrayList<>();
    float[] prevMag = null;
    int[] pcOfBin;
    final float[] re = new float[FFT], im = new float[FFT], hann = new float[FFT], cosT = new float[FFT / 2], sinT = new float[FFT / 2];

    static int find(Context c, Uri uri) {
        try { return new BestPart().listen(c, uri); } catch (Throwable t) { return -1; }
    }

    int listen(Context c, Uri uri) throws Exception {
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
            if (durUs > 0 && (durUs < 40_000_000L || durUs > 15 * 60_000_000L)) return -1; // too short or too long for a "best part"
            ex.selectTrack(track);
            codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            codec.configure(f, null, null, 0);
            codec.start();
            int sr = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            boolean isFloat = false;
            setup(sr);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inDone = false, outDone = false;
            long started = System.currentTimeMillis();
            while (!outDone) {
                if (System.currentTimeMillis() - started > 30000) return -1; // a very slow phone: give up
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
                if (ob == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = codec.getOutputFormat();
                    if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE) && of.getInteger(MediaFormat.KEY_SAMPLE_RATE) != sr) { sr = of.getInteger(MediaFormat.KEY_SAMPLE_RATE); setup(sr); }
                    if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if (of.containsKey("pcm-encoding")) isFloat = of.getInteger("pcm-encoding") == 4;
                } else if (ob >= 0) {
                    if (info.size > 0) {
                        ByteBuffer out = codec.getOutputBuffer(ob);
                        out.position(info.offset);
                        out.limit(info.offset + info.size);
                        ch = Math.max(1, ch);
                        if (isFloat) {
                            FloatBuffer fb = out.order(ByteOrder.nativeOrder()).asFloatBuffer();
                            for (int i = 0; i + ch <= fb.limit(); i += ch) { float m = 0; for (int k = 0; k < ch; k++) m += fb.get(i + k); feed(m / ch); }
                        } else {
                            ShortBuffer sb = out.order(ByteOrder.nativeOrder()).asShortBuffer();
                            for (int i = 0; i + ch <= sb.limit(); i += ch) { float m = 0; for (int k = 0; k < ch; k++) m += sb.get(i + k); feed(m / ch / 32768f); }
                        }
                    }
                    codec.releaseOutputBuffer(ob, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                }
            }
        } finally {
            try { if (codec != null) { codec.stop(); codec.release(); } } catch (Exception ignored) { }
            ex.release();
        }
        return decide();
    }

    void setup(int sr) {
        down = Math.max(1, Math.round(sr / (float) TARGET_SR));
        sr2 = sr / down;
        hopLen = sr2 * HOP_MS / 1000;
        pcOfBin = new int[FFT / 2];
        for (int b = 0; b < FFT / 2; b++) {
            float fr = b * sr2 / (float) FFT;
            pcOfBin[b] = fr < 80 || fr > 5000 ? -1 : ((Math.round(12 * (float) (Math.log(fr / 440.0) / Math.log(2))) + 69) % 12 + 12) % 12;
        }
        for (int i = 0; i < FFT; i++) hann[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (FFT - 1)));
        for (int i = 0; i < FFT / 2; i++) { cosT[i] = (float) Math.cos(-2 * Math.PI * i / FFT); sinT[i] = (float) Math.sin(-2 * Math.PI * i / FFT); }
    }

    /** One mono sample at the phone's rate: averaged down to ~11 kHz, then every half second it takes a "snapshot". */
    void feed(float s) {
        acc += s;
        if (++accN < down) return;
        float v = acc / accN;
        acc = 0; accN = 0;
        ring[ringPos] = v;
        ringPos = (ringPos + 1) % FFT;
        hopSq += v * v;
        if (++hopN >= hopLen) { snapshot(); hopN = 0; hopSq = 0; }
    }

    void snapshot() {
        rms.add((float) Math.sqrt(hopSq / Math.max(1, hopN)));
        for (int i = 0; i < FFT; i++) { re[i] = ring[(ringPos + i) % FFT] * hann[i]; im[i] = 0; }
        fft(re, im);
        float[] mag = new float[FFT / 2], chr = new float[12];
        float fl = 0;
        for (int b = 1; b < FFT / 2; b++) {
            float m = (float) Math.sqrt(re[b] * re[b] + im[b] * im[b]);
            mag[b] = m;
            if (pcOfBin[b] >= 0) chr[pcOfBin[b]] += m * m;
            if (prevMag != null) fl += Math.max(0, m - prevMag[b]);
        }
        prevMag = mag;
        float norm = 0;
        for (float x : chr) norm += x * x;
        norm = (float) Math.sqrt(norm);
        if (norm > 0) for (int k = 0; k < 12; k++) chr[k] /= norm;
        chroma.add(chr);
        flux.add(fl);
    }

    /** Fast Fourier transform: splits the sound into its notes. */
    void fft(float[] x, float[] y) {
        int n = x.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) { float t = x[i]; x[i] = x[j]; x[j] = t; t = y[i]; y[i] = y[j]; y[j] = t; }
        }
        for (int len = 2; len <= n; len <<= 1) {
            int step = n / len;
            for (int i = 0; i < n; i += len)
                for (int k = 0; k < len / 2; k++) {
                    float wr = cosT[k * step], wi = sinT[k * step];
                    int a = i + k, b = i + k + len / 2;
                    float tr = x[b] * wr - y[b] * wi, ti = x[b] * wi + y[b] * wr;
                    x[b] = x[a] - tr; y[b] = y[a] - ti;
                    x[a] += tr; y[a] += ti;
                }
        }
    }

    /** Puts it all together and picks the moment. */
    int decide() {
        int n = rms.size();
        if (n < 60) return -1;
        float[] L = new float[n], F = new float[n];
        for (int i = 0; i < n; i++) { // smooth over 1.5 s
            float a = 0, b = 0; int k = 0;
            for (int j = Math.max(0, i - 1); j <= Math.min(n - 1, i + 1); j++) { a += rms.get(j); b += flux.get(j); k++; }
            L[i] = a / k; F[i] = b / k;
        }
        float mL = median(L), mF = median(F);
        if (mL <= 0) return -1;
        for (int i = 0; i < n; i++) { L[i] /= mL; F[i] = mF > 0 ? F[i] / mF : 1; }
        // the chorus comes back: how well each 4-second stretch matches the best other places in the song
        int W = 8, gap = 20;
        float[] rep = new float[n];
        float[][] best2 = new float[n][2];
        for (int i = 0; i + W <= n; i++)
            for (int j = i + gap; j + W <= n; j++) {
                float s = 0;
                for (int k = 0; k < W; k++) s += dot(chroma.get(i + k), chroma.get(j + k));
                s /= W;
                keepTop(best2[i], s);
                keepTop(best2[j], s);
            }
        float rMin = Float.MAX_VALUE, rMax = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) { rep[i] = (best2[i][0] + best2[i][1]) / 2; if (i + W <= n) { rMin = Math.min(rMin, rep[i]); rMax = Math.max(rMax, rep[i]); } }
        for (int i = 0; i < n; i++) rep[i] = rMax > rMin ? Math.max(0, (rep[i] - rMin) / (rMax - rMin)) : 0;
        // score every possible 8-second section
        int S = 16, from = Math.max(12, (int) (n * 0.12)), to = (int) (n * 0.88) - S;
        int best = -1;
        float bestScore = -1, bestLoud = 0, bestRep = 0;
        for (int i = from; i < to; i++) {
            float loud = mean(L, i, i + S), rp = mean(rep, i, i + W), fx = Math.min(3f, mean(F, i, i + S));
            float rise = Math.max(0, mean(L, i, i + 4) - mean(L, i - 12, i));
            float score = loud * (1 + 0.8f * rp) + 0.8f * rise + 0.15f * fx;
            if (score > bestScore) { bestScore = score; best = i; bestLoud = loud; bestRep = rp; }
        }
        if (best < 0 || (bestLoud < 1.02f && bestRep < 0.5f)) return -1; // nothing stands out at all (speech, ambient…)
        // snap to the exact hit: the biggest jump up in loudness right around there
        int hit = best;
        float jump = -Float.MAX_VALUE;
        for (int k = Math.max(2, best - 2); k <= Math.min(n - 1, best + 4); k++) {
            float j = rms.get(k) - rms.get(k - 2);
            if (j > jump) { jump = j; hit = k; }
        }
        return Math.max(0, hit * HOP_MS - 150);
    }

    static void keepTop(float[] t, float s) { if (s > t[0]) { t[1] = t[0]; t[0] = s; } else if (s > t[1]) t[1] = s; }

    static float dot(float[] a, float[] b) { float s = 0; for (int k = 0; k < 12; k++) s += a[k] * b[k]; return s; }

    static float median(float[] a) { float[] c = a.clone(); Arrays.sort(c); return c[c.length / 2]; }

    static float mean(float[] a, int from, int to) {
        from = Math.max(0, from); to = Math.min(a.length, to);
        float s = 0;
        for (int i = from; i < to; i++) s += a[i];
        return s / Math.max(1, to - from);
    }
}
