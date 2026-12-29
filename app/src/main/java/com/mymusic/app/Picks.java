package com.mymusic.app;

import java.net.URLEncoder;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Recommendations: knows which songs you already have, and digs up little-known creators close to your taste.
 * Plain Java with no Android parts, so it can be tested on a computer.
 */
final class Picks {
    private Picks() { }

    interface Fetch { String get(String url) throws Exception; }

    static final class Gem { String title, artist, clip; long fans; }

    // ---------- the songs you have ----------
    static String norm(String s) {
        return s == null ? "" : Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^\\p{L}\\p{N}]", "");
    }

    static Set<String> words(String x) {
        Set<String> out = new HashSet<>();
        if (x == null) return out;
        for (String w : Normalizer.normalize(x.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").split("[^\\p{L}\\p{N}]+"))
            if (w.length() > 1 || w.matches("\\d")) out.add(w);
        return out;
    }

    static final String[] JUNK = {"official music video", "official lyric video", "official video", "official audio", "official visualizer",
            "official visualiser", "music video", "lyric video", "lyrics video", "with lyrics", "lyrics", "lyric", "official", "audio", "video",
            "visualizer", "visualiser", "full version", "full song", "hd", "hq", "4k", "remastered", "remaster", "mv", "topic", "explicit", "clean"};

    /** "Muse - Uprising (Official Video) [HD]" → "uprising" */
    static String bareTitle(String title, String artist) {
        String t = (title == null ? "" : title).replaceAll("(?i)\\.(mp3|m4a|aac|wav|ogg|opus|flac)$", "")
                .replaceAll("\\([^)]*\\)|\\[[^\\]]*\\]|【[^】]*】", " ")
                .replaceAll("(?i)(^|\\s)(ft\\.?|feat\\.?|featuring|prod\\.?)\\s.*$", " ")
                .replaceAll("(?i)\\s[-–]\\s[^-–]*\\b(remaster(ed)?|version|edit|mix|live|lyrics?|video|audio)\\b[^-–]*$", " ");
        String[] p = t.trim().split("\\s+[-–—|]\\s+", 2);
        String a = norm(artist);
        if (p.length > 1 && (a.isEmpty() || norm(p[0]).equals(a))) t = p[1];
        String q = " " + t.toLowerCase(Locale.ROOT).replaceAll("[_|~•·#@*\"“”.,!?]", " ").replaceAll("\\s+", " ") + " ";
        for (String j : JUNK) q = q.replace(" " + j + " ", " ");
        String out = norm(q);
        return out.isEmpty() ? norm(t) : out;
    }

    /** Every song you have, by name, file name and creator: the same song under a messy name still counts. */
    static final class Library {
        private final Map<String, List<String>> titles = new HashMap<>();
        private final List<Set<String>> rows = new ArrayList<>();
        final Set<String> artists = new HashSet<>();

        void add(String title, String file, String artist) {
            String a = artist == null || artist.equals("Unknown artist") ? "" : artist;
            Set<String> keys = new HashSet<>();
            keys.add(bareTitle(title, a)); keys.add(bareTitle(file, a)); keys.add(bareTitle(file, ""));
            for (String k : keys) if (!k.isEmpty()) { if (!titles.containsKey(k)) titles.put(k, new ArrayList<>()); titles.get(k).add(a); }
            rows.add(words(title + " " + file + " " + a));
            if (!a.isEmpty()) artists.add(norm(a));
        }

        boolean has(String title, String artist) {
            Set<String> aw = words(artist), tw = words((title == null ? "" : title).replaceAll("\\([^)]*\\)|\\[[^\\]]*\\]", " "));
            for (String k : new String[]{bareTitle(title, artist), bareTitle(title, "")}) {
                List<String> l = titles.get(k);
                if (l == null) continue;
                if (k.length() >= 12) return true;
                Set<String> said = new HashSet<>(aw); said.addAll(tw); // a video's title often names the creator
                for (String a : l) {
                    if (a.isEmpty() || norm(a).equals(norm(artist))) return true;
                    for (String w : words(a)) if (w.length() > 2 && said.contains(w)) return true;
                }
            }
            if (!tw.isEmpty() && !aw.isEmpty()) for (Set<String> r : rows) if (r.containsAll(tw) && r.containsAll(aw)) return true;
            return false;
        }
    }

    // ---------- the secret corner ----------
    static boolean isSecret(String txt) {
        try {
            StringBuilder b = new StringBuilder();
            for (byte x : MessageDigest.getInstance("SHA-256").digest(txt.trim().toLowerCase(Locale.ROOT).getBytes("UTF-8"))) b.append(String.format("%02x", x));
            return b.toString().equals("137e4431ba99641bfff0cf00d945fef0a657fdc1ef11c3b3fa4fbcfbc8e9fa58"); // only a fingerprint of the code
        } catch (Exception e) { return false; }
    }

    // ---------- hidden gems: small creators close to the ones you love (from Deezer) ----------
    static List<Map<?, ?>> list(Fetch f, String path) throws Exception {
        List<Map<?, ?>> out = new ArrayList<>();
        Object root = new Styles.Json(f.get("https://api.deezer.com/" + path)).value();
        Object data = root instanceof Map ? ((Map<?, ?>) root).get("data") : null;
        if (data instanceof List) for (Object o : (List<?>) data) if (o instanceof Map) out.add((Map<?, ?>) o);
        return out;
    }

    static String str(Map<?, ?> m, String k) { Object v = m.get(k); return v instanceof String ? (String) v : ""; }
    static long num(Map<?, ?> m, String k) { Object v = m.get(k); return v instanceof Double ? ((Double) v).longValue() : 0; }
    static boolean small(Map<?, ?> a) { long n = num(a, "nb_fan"); return n >= 150 && n <= 20000; }

    static List<Gem> gems(Fetch f, Collection<String> yours, Library lib, Set<String> shown, Random rnd) throws Exception {
        Map<Long, Map<?, ?>> found = new LinkedHashMap<>();
        List<Map<?, ?>> next = new ArrayList<>();
        Exception err = null;
        int ok = 0;
        for (String n : yours) {
            try {
                Map<?, ?> me = null;
                for (Map<?, ?> a : list(f, "search/artist?limit=5&q=" + URLEncoder.encode(n, "UTF-8"))) if (me == null && norm(str(a, "name")).equals(norm(n))) me = a;
                ok++;
                if (me == null) continue;
                List<Map<?, ?>> big = new ArrayList<>();
                for (Map<?, ?> r : list(f, "artist/" + num(me, "id") + "/related?limit=40")) if (small(r)) found.put(num(r, "id"), r); else big.add(r);
                Collections.sort(big, (x, y) -> Long.compare(num(x, "nb_fan"), num(y, "nb_fan")));
                next.addAll(big.subList(0, Math.min(2, big.size())));
            } catch (Exception e) { err = e; }
        }
        if (ok == 0 && err != null) throw err;
        Collections.shuffle(next, rnd);
        for (int i = 0; i < next.size() && i < 8 && found.size() < 14; i++) // one step further away
            try { for (Map<?, ?> r : list(f, "artist/" + num(next.get(i), "id") + "/related?limit=40")) if (small(r)) found.put(num(r, "id"), r); } catch (Exception ignored) { }
        List<Map<?, ?>> artists = new ArrayList<>();
        for (Map<?, ?> a : found.values()) if (!lib.artists.contains(norm(str(a, "name")))) artists.add(a);
        Collections.shuffle(artists, rnd);
        List<Gem> out = new ArrayList<>();
        for (int i = 0; i < artists.size() && i < 16 && out.size() < 18; i++) {
            try {
                int n = 0;
                for (Map<?, ?> t : list(f, "artist/" + num(artists.get(i), "id") + "/top?limit=3")) { // what their own fans play most
                    Gem g = new Gem();
                    g.title = str(t, "title"); g.clip = str(t, "preview"); g.fans = num(artists.get(i), "nb_fan");
                    Object ar = t.get("artist");
                    g.artist = ar instanceof Map ? str((Map<?, ?>) ar, "name") : str(artists.get(i), "name");
                    if (g.title.isEmpty() || !g.clip.startsWith("https://") || n >= 2 || lib.has(g.title, g.artist)) continue;
                    if (!shown.add(key(g.title, g.artist))) continue;
                    out.add(g); n++;
                }
            } catch (Exception ignored) { }
        }
        Collections.shuffle(out, rnd);
        return out;
    }

    static String key(String title, String artist) { return bareTitle(title, artist) + "|" + norm(artist); }
}
