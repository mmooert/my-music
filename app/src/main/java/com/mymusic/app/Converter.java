package com.mymusic.app;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import org.schabi.newpipe.extractor.Image;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Paste a link (YouTube, SoundCloud, Bandcamp…) → an MP3 in your music, with name, creator and cover. */
final class Converter {

    interface Listener {
        void step(String text, int percent);           // called on the worker thread
        String styleFor(String title, String artist, String genre, String fileName); // style folder for Music/o
    }

    static final class Result {
        String title, artist, style, fileName, error;
        Uri uri;
        Bitmap cover;
    }

    private static boolean ready = false;
    volatile boolean cancelled = false;

    static synchronized void init() {
        if (!ready) { NewPipe.init(new NpDownloader()); ready = true; }
    }

    /** One YouTube search result. */
    static final class Hit {
        String title, uploader, url, thumb, big; // big = a sharper picture for cards
        long seconds;
    }

    /** Searches YouTube (videos) or YouTube Music (songs). No account needed. */
    static List<Hit> search(String query, boolean musicSongs) throws Exception {
        init();
        String filter = musicSongs ? YoutubeSearchQueryHandlerFactory.MUSIC_SONGS : YoutubeSearchQueryHandlerFactory.VIDEOS;
        SearchInfo info = SearchInfo.getInfo(ServiceList.YouTube, ServiceList.YouTube.getSearchQHFactory()
                .fromQuery(query, java.util.Collections.singletonList(filter), ""));
        List<Hit> out = new java.util.ArrayList<>();
        for (InfoItem it : info.getRelatedItems()) {
            Hit h = toHit(it);
            if (h == null) continue;
            out.add(h);
            if (out.size() >= 20) break;
        }
        return out;
    }

    /** Songs YouTube suggests next to this one (like its "up next" list). */
    static List<Hit> related(String videoUrl) throws Exception {
        init();
        StreamInfo info = StreamInfo.getInfo(videoUrl);
        List<Hit> out = new java.util.ArrayList<>();
        List<InfoItem> items = info.getRelatedItems();
        if (items == null) return out;
        for (InfoItem it : items) {
            Hit h = toHit(it);
            if (h != null) out.add(h);
            if (out.size() >= 25) break;
        }
        return out;
    }

    static Hit toHit(InfoItem it) {
        {
            if (!(it instanceof StreamInfoItem)) return null;
            StreamInfoItem si = (StreamInfoItem) it;
            StreamType st = si.getStreamType();
            if (st == StreamType.LIVE_STREAM || st == StreamType.AUDIO_LIVE_STREAM) return null;
            Hit h = new Hit();
            h.title = si.getName();
            h.uploader = tidyUploader(si.getUploaderName());
            h.url = si.getUrl();
            h.seconds = si.getDuration();
            // a small picture is enough for the list
            Image pick = null;
            for (Image im : si.getThumbnails()) {
                if (pick == null) pick = im;
                else if (im.getHeight() >= 90 && (pick.getHeight() < 90 || im.getHeight() < pick.getHeight())) pick = im;
            }
            h.thumb = pick == null ? null : pick.getUrl();
            Image best = null; // the sharpest one that isn't huge
            for (Image im : si.getThumbnails())
                if (im.getHeight() <= 480 && (best == null || im.getHeight() > best.getHeight())) best = im;
            h.big = best == null ? h.thumb : best.getUrl();
            return h;
        }
    }

    static final java.util.Map<String, String> artistGenres = new java.util.concurrent.ConcurrentHashMap<>();

    /** The artist's main genre on Apple Music ("Alternative", "Hip-Hop/Rap"…), or null. Remembered while the app runs. */
    static String artistGenre(String artist) {
        if (artist == null || artist.trim().isEmpty() || artist.equals("Unknown artist")) return null;
        String key = Styles.norm(artist);
        if (key.isEmpty()) return null;
        String hit = artistGenres.get(key);
        if (hit != null) return hit.isEmpty() ? null : hit;
        String g = null;
        try {
            g = Styles.artistGenre(MainActivity.httpGet("https://itunes.apple.com/search?media=music&entity=musicArtist&limit=10&term="
                    + java.net.URLEncoder.encode(artist, "UTF-8")), artist);
        } catch (Exception ignored) { }
        artistGenres.put(key, g == null ? "" : g);
        return g;
    }

    /** The address of a video's sound, to listen before converting. */
    static String audioUrl(String videoUrl) throws Exception {
        init();
        StreamInfo info = StreamInfo.getInfo(videoUrl);
        AudioStream best = null;
        for (AudioStream a : info.getAudioStreams()) {
            if (!a.isUrl() || a.getDeliveryMethod() != DeliveryMethod.PROGRESSIVE_HTTP) continue;
            if (best == null || score(a) > score(best)) best = a;
        }
        if (best == null) throw new IOException("Couldn't find the sound for this video");
        return best.getContent();
    }

    static final Pattern URL_IN_TEXT = Pattern.compile("https?://\\S+");

    /** Finds the link inside shared text like "Check this out https://youtu.be/xyz". */
    static String findUrl(String text) {
        if (text == null) return null;
        Matcher m = URL_IN_TEXT.matcher(text);
        return m.find() ? m.group().replaceAll("[)\\]>.,!]+$", "") : null;
    }

    static final Pattern JUNK_BRACKET = Pattern.compile(
            "(?i)\\s*[\\(\\[【]([^\\)\\]】]*(official|video|lyric|audio|visuali[sz]er|\\bhd\\b|\\bhq\\b|\\b4k\\b|\\bmv\\b|remaster|clip|explicit|full song)[^\\)\\]】]*)[\\)\\]】]");

    static String tidy(String s) {
        if (s == null) return "";
        s = JUNK_BRACKET.matcher(s).replaceAll("");
        s = s.replaceAll("(?i)\\s+(official (music )?video|official audio|lyrics?|visuali[sz]er|hd|hq)\\s*$", "");
        return s.replaceAll("\\s+", " ").trim();
    }

    static String tidyUploader(String u) {
        if (u == null) return "";
        return u.replaceAll("(?i)\\s*-\\s*topic$", "").replaceAll("(?i)vevo$", "").replaceAll("(?i)\\s*official$", "").trim();
    }

    static String safeFileName(String s) {
        String n = s.replaceAll("[\\\\/:*?\"<>|#%&{}$!'@+`=]", " ").replaceAll("\\s+", " ").trim();
        if (n.length() > 100) n = n.substring(0, 100).trim();
        return n.isEmpty() ? "Song" : n;
    }

    Result run(Context ctx, String link, int kbps, boolean lookup, Listener l) {
        Result r = new Result();
        File audio = new File(ctx.getCacheDir(), "convert-in.tmp");
        File mp3 = new File(ctx.getCacheDir(), "convert-out.mp3");
        try {
            String url = findUrl(link);
            if (url == null) throw new IOException("That doesn't look like a link");
            l.step("Reading the link…", 2);
            init();
            StreamInfo info = StreamInfo.getInfo(url);
            check();

            // the best audio we can download in one go
            AudioStream best = null;
            for (AudioStream a : info.getAudioStreams()) {
                if (!a.isUrl() || a.getDeliveryMethod() != DeliveryMethod.PROGRESSIVE_HTTP) continue;
                if (best == null || score(a) > score(best)) best = a;
            }
            if (best == null) throw new IOException("Couldn't find the sound for this link");

            // name + creator: "Creator - Song (Official Video)" → Creator / Song
            String raw = info.getName(), artist = tidyUploader(info.getUploaderName()), title = tidy(raw), genre = null;
            int dash = title.indexOf(" - ");
            if (dash < 0) dash = title.indexOf(" – ");
            if (dash > 0) { artist = title.substring(0, dash).trim(); title = title.substring(dash + 3).trim(); }
            if (artist.isEmpty()) artist = "Unknown artist";
            String coverUrl = null;
            int bestHeight = -1;
            for (Image im : info.getThumbnails()) {
                if (im.getHeight() > bestHeight || coverUrl == null) { coverUrl = im.getUrl(); bestHeight = im.getHeight(); }
            }
            if (lookup) {
                l.step("Finding the proper name & cover…", 5);
                MainActivity.Song tmp = new MainActivity.Song();
                tmp.title = raw; tmp.name = raw; tmp.artist = artist;
                List<MainActivity.Match> found = MainActivity.searchOnline(artist + " " + title, true);
                MainActivity.Match m = null;
                for (MainActivity.Match x : found) { MainActivity.scoreMatch(x, tmp); if (m == null || x.score > m.score) m = x; }
                if (m != null && m.sure) {
                    title = m.title; artist = m.artist; genre = m.genre;
                    if (m.art != null) coverUrl = m.art;
                }
            }
            // no genre yet: ask Apple Music what the artist plays, so the song lands in the right style folder
            if (genre == null || genre.trim().isEmpty()) {
                l.step("Working out the style…", 8);
                genre = artistGenre(artist);
            }
            List<String> tags = null;
            try { tags = info.getTags(); } catch (Throwable ignored) { }
            r.title = title; r.artist = artist;
            check();

            byte[] coverJpg = null;
            if (coverUrl != null) {
                Bitmap b = MainActivity.downloadBitmap(coverUrl, 1280);
                if (b != null) {
                    int side = Math.min(b.getWidth(), b.getHeight());
                    Bitmap sq = Bitmap.createBitmap(b, (b.getWidth() - side) / 2, (b.getHeight() - side) / 2, side, side);
                    if (side > 600) sq = Bitmap.createScaledBitmap(sq, 600, 600, true);
                    r.cover = sq;
                    coverJpg = smallJpeg(sq, 90 * 1024); // the MP3 encoder has room for 128 KB at most
                }
            }

            download(best.getContent(), audio, l);
            check();
            l.step("Making the MP3…", 55);
            long durUs = info.getDuration() * 1_000_000L;
            try (OutputStream out = new FileOutputStream(mp3)) {
                decodeToMp3(audio, out, kbps, title, artist, genre, coverJpg, durUs, l);
            }
            check();

            r.fileName = safeFileName(artist.equals("Unknown artist") ? title : artist + " - " + title) + ".mp3";
            r.style = l.styleFor(title, artist, genre, r.fileName);
            if (r.style == null || r.style.equals(Styles.NOT_SURE)) { // last try: the video's own tags
                String ts = Styles.fromTags(tags);
                if (ts != null) r.style = ts;
            }
            l.step("Saving…", 97);
            r.uri = save(ctx, mp3, r);
            l.step("Done", 100);
        } catch (Throwable e) {
            r.error = cancelled ? "Stopped" : friendly(e);
        } finally {
            audio.delete();
            mp3.delete();
        }
        return r;
    }

    private void check() throws IOException { if (cancelled) throw new IOException("Stopped"); }

    static int score(AudioStream a) {
        int s = Math.max(a.getAverageBitrate(), a.getBitrate() / 1000);
        org.schabi.newpipe.extractor.MediaFormat f = a.getFormat();
        if (f == org.schabi.newpipe.extractor.MediaFormat.M4A) s += 1000; // decodes everywhere
        else if (f == org.schabi.newpipe.extractor.MediaFormat.MP3) s += 1200;
        return s;
    }

    static String friendly(Throwable e) {
        String n = e.getClass().getSimpleName(), m = e.getMessage() == null ? "" : e.getMessage();
        if (n.contains("ContentNotAvailable") || n.contains("Private") || n.contains("AgeRestricted") || n.contains("Geographic"))
            return "This video can't be downloaded (private, age-restricted or blocked here).";
        if (n.contains("ReCaptcha")) return "YouTube wants to check you're human. Try again in a while.";
        if (n.contains("UnknownHost") || n.contains("Timeout") || n.contains("ConnectException")) return "No internet connection.";
        if (n.contains("ParsingException") || n.contains("Extraction")) return "Couldn't read this link. YouTube may have changed something; an app update will fix it.";
        if (m.equals("That doesn't look like a link") || m.startsWith("Couldn't")) return m;
        return "Something went wrong: " + (m.isEmpty() ? n : m);
    }

    /** Downloads in 1 MB pieces (YouTube slows down one big request). */
    void download(String url, File dest, Listener l) throws IOException {
        long done = 0, total = -1;
        final long chunk = 1024 * 1024;
        try (OutputStream out = new FileOutputStream(dest)) {
            while (total < 0 || done < total) {
                check();
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", NpDownloader.USER_AGENT);
                c.setRequestProperty("Range", "bytes=" + done + "-" + (done + chunk - 1));
                int code = c.getResponseCode();
                if (code != 200 && code != 206) { c.disconnect(); throw new IOException("Download failed (" + code + ")"); }
                if (code == 206) {
                    String cr = c.getHeaderField("Content-Range"); // bytes 0-1048575/3456789
                    if (cr != null && cr.contains("/")) { try { total = Long.parseLong(cr.substring(cr.indexOf('/') + 1).trim()); } catch (Exception ignored) { } }
                } else total = c.getContentLengthLong(); // server ignored the range: whole file in one go
                long got = 0;
                try (InputStream in = c.getInputStream()) {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        got += n; done += n;
                        if (total > 0) l.step("Downloading… " + (done * 100 / total) + "%", 8 + (int) (done * 45 / total));
                        if (cancelled) break;
                    }
                } finally { c.disconnect(); }
                if (code == 200 || got == 0) break;
                if (total < 0) total = done; // no size given: stop after the first piece
            }
        }
        if (done == 0) throw new IOException("Couldn't download the sound");
    }

    /** Opens the downloaded sound (m4a/webm/opus/mp3), decodes it and encodes it as MP3. */
    /** The cover as a JPEG no bigger than max bytes: lower quality first, then smaller. Null if it can't get that small. */
    static byte[] smallJpeg(Bitmap b, int max) {
        Bitmap cur = b;
        for (int size : new int[]{600, 500, 400, 300}) {
            if (cur.getWidth() > size) cur = Bitmap.createScaledBitmap(b, size, size, true);
            for (int q = 88; q >= 50; q -= 12) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                cur.compress(Bitmap.CompressFormat.JPEG, q, bo);
                if (bo.size() <= max) return bo.toByteArray();
            }
        }
        return null;
    }

    void decodeToMp3(File in, OutputStream out, int kbps, String title, String artist, String genre, byte[] cover,
                     long durUs, Listener l) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec dec = null;
        Mp3Encoder enc = null;
        try {
            ex.setDataSource(in.getPath());
            int track = -1;
            MediaFormat f = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat tf = ex.getTrackFormat(i);
                String mime = tf.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { track = i; f = tf; break; }
            }
            if (track < 0) throw new IOException("Couldn't open the downloaded sound");
            ex.selectTrack(track);
            if (durUs <= 0 && f.containsKey(MediaFormat.KEY_DURATION)) durUs = f.getLong(MediaFormat.KEY_DURATION);
            dec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            dec.configure(f, null, null, 0);
            dec.start();
            int rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            int pcmEnc = 2; // 16-bit
            MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo();
            boolean inDone = false, outDone = false;
            short[] pcm = new short[0];
            int lastPct = -1;
            while (!outDone) {
                check();
                if (!inDone) {
                    int ii = dec.dequeueInputBuffer(10000);
                    if (ii >= 0) {
                        ByteBuffer ib = dec.getInputBuffer(ii);
                        int n = ex.readSampleData(ib, 0);
                        if (n < 0) { dec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true; }
                        else { dec.queueInputBuffer(ii, 0, n, ex.getSampleTime(), 0); ex.advance(); }
                    }
                }
                int oi = dec.dequeueOutputBuffer(bi, 10000);
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = dec.getOutputFormat();
                    if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if (Build.VERSION.SDK_INT >= 24 && of.containsKey(MediaFormat.KEY_PCM_ENCODING)) pcmEnc = of.getInteger(MediaFormat.KEY_PCM_ENCODING);
                } else if (oi >= 0) {
                    if (bi.size > 0) {
                        ByteBuffer ob = dec.getOutputBuffer(oi);
                        ob.position(bi.offset);
                        ob.limit(bi.offset + bi.size);
                        ob.order(ByteOrder.nativeOrder());
                        int outCh = Math.min(ch, 2);
                        int frames = pcmEnc == 4 ? bi.size / 4 / ch : bi.size / 2 / ch;
                        if (pcm.length < frames * outCh) pcm = new short[frames * outCh];
                        for (int fr = 0, k = 0; fr < frames; fr++) {
                            for (int c = 0; c < ch; c++) {
                                short v;
                                if (pcmEnc == 4) { float x = ob.getFloat(); v = (short) Math.max(-32768, Math.min(32767, Math.round(x * 32767f))); }
                                else v = ob.getShort();
                                if (c < outCh) pcm[k++] = v; // more than 2 channels: keep front left/right
                            }
                        }
                        if (enc == null) enc = new Mp3Encoder(rate, outCh, kbps, title, artist, "", genre, cover, out);
                        enc.encode(pcm, frames * outCh);
                        if (durUs > 0) {
                            int pct = (int) Math.min(99, bi.presentationTimeUs * 100 / durUs);
                            if (pct != lastPct) { lastPct = pct; l.step("Making the MP3… " + pct + "%", 55 + pct * 40 / 100); }
                        }
                    }
                    dec.releaseOutputBuffer(oi, false);
                    if ((bi.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                }
            }
            if (enc == null) throw new IOException("The downloaded sound was empty");
            enc.finish();
        } finally {
            if (enc != null) enc.close();
            if (dec != null) { try { dec.stop(); } catch (Exception ignored) { } dec.release(); }
            ex.release();
        }
    }

    /** Puts the MP3 into the songs folder (Music/Songs or Music/o), in its style folder, so it shows up in My Music. */
    static Uri save(Context ctx, File mp3, Result r) throws IOException {
        String folder = MainActivity.ORG_ROOT + (r.style == null || r.style.isEmpty() ? "Not sure" : r.style) + "/";
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Audio.Media.DISPLAY_NAME, r.fileName);
            v.put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg");
            v.put(MediaStore.Audio.Media.RELATIVE_PATH, folder);
            v.put(MediaStore.Audio.Media.TITLE, r.title);
            v.put(MediaStore.Audio.Media.ARTIST, r.artist);
            v.put(MediaStore.Audio.Media.IS_MUSIC, 1);
            v.put(MediaStore.Audio.Media.IS_PENDING, 1);
            Uri col = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Uri u = ctx.getContentResolver().insert(col, v);
            if (u == null) throw new IOException("Couldn't save the MP3");
            try (OutputStream o = ctx.getContentResolver().openOutputStream(u); InputStream i = new FileInputStream(mp3)) {
                copy(i, o);
            } catch (IOException e) {
                ctx.getContentResolver().delete(u, null, null);
                throw e;
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Audio.Media.IS_PENDING, 0);
            ctx.getContentResolver().update(u, done, null, null);
            return u;
        }
        File dir = new File(Environment.getExternalStorageDirectory(), folder);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Couldn't make the folder " + folder);
        File f = new File(dir, r.fileName);
        for (int n = 1; f.exists(); n++) f = new File(dir, r.fileName.replace(".mp3", " (" + n + ").mp3"));
        try (OutputStream o = new FileOutputStream(f); InputStream i = new FileInputStream(mp3)) { copy(i, o); }
        android.media.MediaScannerConnection.scanFile(ctx, new String[]{f.getPath()}, new String[]{"audio/mpeg"}, null);
        return Uri.fromFile(f);
    }

    static void copy(InputStream i, OutputStream o) throws IOException {
        byte[] buf = new byte[65536];
        int n;
        while ((n = i.read(buf)) > 0) o.write(buf, 0, n);
    }
}
