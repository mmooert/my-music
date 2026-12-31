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

    // ---------- free to download: music its creators give away (Internet Archive netlabels, Creative Commons) ----------
    static final class Free { String title, artist, style, clip, cover, page, licence; long size; volatile String state = ""; }

    static final String[][] FREE_TAGS = {
            {"Dreamy & Shoegaze", "shoegaze", "dreampop", "dream pop", "slowcore"}, {"Goth & Darkwave", "darkwave", "gothic", "post-punk", "coldwave", "industrial"},
            {"Indie & Alternative", "indie", "indie rock", "indie pop", "alternative"}, {"Metal", "metal", "sludge", "doom"}, {"Rock", "rock", "punk", "garage", "post-rock"},
            {"Pop & Dance", "pop", "synthpop", "house", "electropop", "dance"}, {"Rap & Hip-Hop", "hip-hop", "hiphop", "hip hop", "rap"},
            {"Slowed, Hardstyle & Edits", "hardstyle", "hardcore", "breakcore", "witch house", "gabber"}, {"Anime, Games & Soundtracks", "chiptune", "chiptunes", "8bit", "8-bit", "soundtrack", "gameboy"},
            {"Soul, Funk & Chill", "chillout", "downtempo", "trip-hop", "triphop", "jazz", "funk"}, {"Espanol", "latin", "cumbia", "spanish", "español"}, {"International & Classics", "folk", "acoustic", "world"}};

    /** The site sends some fields as one text or as a list of texts. */
    static String one(Map<?, ?> m, String k) {
        Object v = m.get(k);
        if (v instanceof List && !((List<?>) v).isEmpty()) v = ((List<?>) v).get(0);
        return v instanceof String ? ((String) v).trim() : "";
    }

    static String licence(String url) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/licenses/([a-zA-Z-]+)/").matcher(url);
        return m.find() ? "CC " + m.group(1).toUpperCase(Locale.ROOT) : url.toLowerCase(Locale.ROOT).contains("publicdomain") ? "Public domain" : "";
    }

    /** "200.5" or "3:20" */
    static double seconds(String l) {
        double s = 0;
        try { for (String p : l.split(":")) s = s * 60 + Double.parseDouble(p); } catch (Exception e) { return 0; }
        return s;
    }

    private static List<Map<?, ?>> maps(Object l) {
        List<Map<?, ?>> out = new ArrayList<>();
        if (l instanceof List) for (Object o : (List<?>) l) if (o instanceof Map) out.add((Map<?, ?>) o);
        return out;
    }

    /** Well rated, not huge, by one creator, and with a licence that allows downloading. */
    static List<Map<?, ?>> releases(Fetch f, String[] tags, boolean rated) throws Exception {
        StringBuilder t = new StringBuilder();
        for (int i = 1; i < tags.length; i++) t.append(i > 1 ? " OR " : "").append('"').append(tags[i]).append('"');
        String q = "collection:netlabels AND mediatype:audio AND licenseurl:*creativecommons* AND downloads:[500 TO 60000] AND NOT creator:\"Various Artists\""
                + " AND NOT subject:(noise OR \"harsh noise\" OR noisecore OR drone OR goregrind OR grindcore) AND subject:(" + t + ")" + (rated ? " AND avg_rating:[4 TO 5]" : "");
        Object root = new Styles.Json(f.get("https://archive.org/advancedsearch.php?output=json&rows=300&fl%5B%5D=identifier&fl%5B%5D=creator&fl%5B%5D=licenseurl&sort%5B%5D=downloads+desc&q="
                + URLEncoder.encode(q, "UTF-8"))).value();
        Object res = root instanceof Map ? ((Map<?, ?>) root).get("response") : null;
        List<Map<?, ?>> out = new ArrayList<>();
        for (Map<?, ?> d : maps(res instanceof Map ? ((Map<?, ?>) res).get("docs") : null))
            if (one(d, "identifier").matches("[\\w.-]+") && !licence(one(d, "licenseurl")).isEmpty()) out.add(d);
        return out;
    }

    /** One song of a release that you don't have and haven't been shown, or null. */
    static Free songOf(Fetch f, Map<?, ?> doc, String style, Library lib, Set<String> shown, Random rnd) throws Exception {
        String id = one(doc, "identifier"), who = one(doc, "creator");
        Object root = new Styles.Json(f.get("https://archive.org/metadata/" + id + "/files")).value();
        List<Free> l = new ArrayList<>();
        int n = 0;
        for (Map<?, ?> x : maps(root instanceof Map ? ((Map<?, ?>) root).get("result") : null)) {
            String name = one(x, "name");
            double s = seconds(one(x, "length"));
            if (!name.toLowerCase(Locale.ROOT).endsWith(".mp3") || (name + one(x, "format")).toLowerCase(Locale.ROOT).contains("64kb") || one(x, "private").equals("true") || s < 90 || s > 480) continue;
            if (++n > 5) break;
            Free g = new Free();
            g.artist = one(x, "creator");
            if (g.artist.isEmpty()) g.artist = one(x, "artist");
            if (g.artist.isEmpty()) g.artist = who;
            g.title = one(x, "title");
            if (g.title.isEmpty()) g.title = name.substring(name.lastIndexOf('/') + 1, name.length() - 4).replace('_', ' ');
            g.title = g.title.replaceFirst("^\\s*\\d{1,2}\\s*[-._)]\\s*", "").trim();
            if (!g.artist.isEmpty() && g.title.toLowerCase(Locale.ROOT).startsWith(g.artist.toLowerCase(Locale.ROOT) + " - ")) g.title = g.title.substring(g.artist.length() + 3).trim();
            if (g.title.isEmpty() || g.artist.isEmpty() || g.artist.matches("(?i)(various|unknown|v/?a\\b).*") || lib.has(g.title, g.artist) || shown.contains(key(g.title, g.artist))) continue;
            StringBuilder p = new StringBuilder();
            for (String part : name.split("/")) p.append('/').append(URLEncoder.encode(part, "UTF-8").replace("+", "%20"));
            g.clip = "https://archive.org/download/" + id + p;
            g.cover = "https://archive.org/services/img/" + id;
            g.page = "https://archive.org/details/" + id;
            g.licence = licence(one(doc, "licenseurl"));
            g.style = style;
            try { g.size = Long.parseLong(one(x, "size")); } catch (Exception ignored) { }
            l.add(g);
        }
        return l.isEmpty() ? null : l.get(rnd.nextInt(Math.min(3, l.size())));
    }

    /** Free songs from three of your styles. weights = how much you like each style. */
    static List<Free> free(Fetch f, Map<String, Integer> weights, Library lib, Set<String> shown, Random rnd) throws Exception {
        List<String[]> pool = new ArrayList<>(), pick = new ArrayList<>();
        for (String[] t : FREE_TAGS) if (weights.isEmpty() || weights.containsKey(t[0])) pool.add(t);
        while (pick.size() < 3 && !pool.isEmpty()) {
            int all = 0;
            for (String[] t : pool) all += weights.isEmpty() ? 1 : Math.max(1, weights.get(t[0]));
            int r = rnd.nextInt(all);
            for (String[] t : pool) { r -= weights.isEmpty() ? 1 : Math.max(1, weights.get(t[0])); if (r < 0) { pick.add(t); pool.remove(t); break; } }
        }
        final List<Free> out = Collections.synchronizedList(new ArrayList<>());
        final Set<String> makers = Collections.synchronizedSet(new HashSet<>());
        java.util.concurrent.ExecutorService ex = java.util.concurrent.Executors.newFixedThreadPool(3); // the three styles at the same time
        List<java.util.concurrent.Future<?>> jobs = new ArrayList<>();
        for (String[] t : pick) jobs.add(ex.submit(() -> {
            List<Map<?, ?>> docs = releases(f, t, true);
            if (docs.size() < 15) docs.addAll(releases(f, t, false));
            Collections.shuffle(docs, rnd);
            int got = 0;
            for (int i = 0; i < docs.size() && i < 8 && got < 4; i++) {
                try {
                    Free g = songOf(f, docs.get(i), t[0], lib, shown, rnd);
                    if (g != null && makers.add(norm(g.artist)) && shown.add(key(g.title, g.artist))) { out.add(g); got++; }
                } catch (Exception ignored) { }
            }
            return null;
        }));
        ex.shutdown();
        Exception err = null;
        int ok = 0;
        for (java.util.concurrent.Future<?> j : jobs) try { j.get(); ok++; } catch (Exception e) { err = e; }
        if (ok == 0 && err != null) throw err;
        Collections.shuffle(out, rnd);
        return out;
    }

    static String key(String title, String artist) { return bareTitle(title, artist) + "|" + norm(artist); }
}
