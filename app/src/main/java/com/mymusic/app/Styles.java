package com.mymusic.app;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Works out which style folder a song belongs in (Rock, Metal, Pop & Dance…).
 * Plain Java with no Android parts, so it can be tested on a computer.
 */
final class Styles {
    private Styles() { }

    static final String NOT_SURE = "Not sure";

    static boolean has(String text, String... words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }

    /** Lower-case letters and digits only, to compare names. */
    static String norm(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""); }

    /** Guesses a style folder from songs you already sorted, then from words in the name and the genre. */
    static String guess(String title, String fileName, String artist, String genre, Map<String, Map<String, Integer>> known) {
        String ar = artist == null ? "" : artist.toLowerCase(Locale.ROOT).trim();
        String text = ((title == null ? "" : title) + " " + (fileName == null ? "" : fileName)).toLowerCase(Locale.ROOT);
        if (has(text, "slowed", "sped up", "speed up", "nightcore", "hardstyle", "bass boost", "reverb", "phonk", "mashup", "8d audio", "looped", "tiktok"))
            return "Slowed, Hardstyle & Edits";
        if (known != null && !ar.isEmpty() && !ar.equals("unknown artist") && known.containsKey(ar)) {
            String best = null; int n = 0;
            for (Map.Entry<String, Integer> e : known.get(ar).entrySet()) if (e.getValue() > n) { n = e.getValue(); best = e.getKey(); }
            if (best != null) return best;
        }
        if (has(text, " ost", "soundtrack", "anime", "opening", "op ", "ending", "undertale", "deltarune", "persona", "hololive",
                "minecraft", "sonic", "pokemon", "zelda", "fnaf", "fnf", "friday night funkin", "ultrakill", "jojo", "evangelion"))
            return "Anime, Games & Soundtracks";
        String g = genre == null ? "" : genre.toLowerCase(Locale.ROOT);
        String st = fromGenre(g);
        if (st != null) return st;
        if (has(g + " " + text, "remix", "edit", " x ")) return "Slowed, Hardstyle & Edits";
        return NOT_SURE;
    }

    /** A genre name (from the song's tag, Apple Music or Deezer) → style folder, or null if it doesn't say. */
    static String fromGenre(String genre) {
        String g = genre == null ? "" : genre.toLowerCase(Locale.ROOT);
        if (g.trim().isEmpty()) return null;
        if (has(g, "soundtrack", "anime", "video game", "game music", "vocaloid")) return "Anime, Games & Soundtracks";
        if (has(g, "phonk", "hardstyle", "nightcore", "slowed")) return "Slowed, Hardstyle & Edits";
        if (has(g, "metal", "core", "grind", "thrash", "doom", "djent")) return "Metal";
        if (has(g, "shoegaze", "dream", "ambient", "slowcore", "lo-fi", "lofi")) return "Dreamy & Shoegaze";
        if (has(g, "goth", "darkwave", "industrial", "post-punk", "ebm", "coldwave", "witch house")) return "Goth & Darkwave";
        if (has(g, "hip hop", "hip-hop", "hiphop", "rap", "trap", "drill", "grime")) return "Rap & Hip-Hop";
        if (has(g, "soul", "funk", "r&b", "rnb", "jazz", "disco", "city pop", "chill", "blues", "gospel")) return "Soul, Funk & Chill";
        if (has(g, "latin", "reggaeton", "espa", "flamenco", "salsa", "bachata", "urbano", "cumbia")) return "Espanol";
        if (has(g, "indie", "alternative", "emo", "bedroom", "singer/songwriter", "singer-songwriter")) return "Indie & Alternative";
        if (has(g, "pop", "dance", "edm", "house", "electro", "techno", "dubstep", "trance", "drum & bass", "drum and bass")) return "Pop & Dance";
        if (has(g, "rock", "punk", "grunge")) return "Rock";
        if (has(g, "classical", "world", "folk", "oldies", "greek", "laiko", "rebetiko", "country", "reggae", "opera", "instrumental"))
            return "International & Classics";
        return null;
    }

    /** The video's own tags ("metal", "phonk", "lofi"…), matched as whole words so "popular" isn't "pop". */
    static String fromTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) return null;
        StringBuilder b = new StringBuilder(" ");
        for (String t : tags) if (t != null) b.append(t.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}&/+ -]", " ").trim()).append(" | ");
        String all = b.toString();
        String[][] table = {
                {"Anime, Games & Soundtracks", "ost", "soundtrack", "anime", "video game music", "game music", "vocaloid"},
                {"Slowed, Hardstyle & Edits", "phonk", "hardstyle", "nightcore", "slowed", "sped up", "slowed and reverb", "slowed + reverb"},
                {"Metal", "metal", "metalcore", "deathcore", "heavy metal", "death metal", "black metal", "nu metal", "djent"},
                {"Dreamy & Shoegaze", "shoegaze", "dream pop", "ambient", "lofi", "lo-fi", "slowcore"},
                {"Goth & Darkwave", "goth", "gothic", "darkwave", "post-punk", "post punk", "coldwave", "industrial"},
                {"Rap & Hip-Hop", "rap", "hip hop", "hip-hop", "hiphop", "trap", "drill", "grime"},
                {"Soul, Funk & Chill", "soul", "funk", "r&b", "rnb", "jazz", "disco", "city pop", "chill"},
                {"Espanol", "reggaeton", "latin", "bachata", "salsa", "flamenco", "musica latina"},
                {"Indie & Alternative", "indie", "alternative", "alt rock", "emo", "bedroom pop", "indie rock", "indie pop"},
                {"Pop & Dance", "pop", "dance", "edm", "house", "electronic", "techno", "dubstep", "k-pop", "kpop"},
                {"Rock", "rock", "punk", "grunge", "classic rock", "hard rock"},
                {"International & Classics", "classical", "folk", "greek", "laiko", "country", "reggae", "oldies"},
        };
        for (String[] row : table)
            for (int i = 1; i < row.length; i++)
                if (all.matches("(?s).*(^|[^\\p{L}\\p{N}])" + java.util.regex.Pattern.quote(row[i]) + "($|[^\\p{L}\\p{N}]).*")) return row[0];
        return null;
    }

    /** From Apple Music's artist search (JSON): the main genre of the artist with this exact name, or null. */
    static String artistGenre(String json, String artist) {
        String want = norm(artist);
        if (want.isEmpty() || json == null) return null;
        try {
            Object root = new Json(json).value();
            if (!(root instanceof Map)) return null;
            Object results = ((Map<?, ?>) root).get("results");
            if (!(results instanceof List)) return null;
            for (Object o : (List<?>) results) {
                if (!(o instanceof Map)) continue;
                Map<?, ?> m = (Map<?, ?>) o;
                Object name = m.get("artistName"), g = m.get("primaryGenreName");
                if (name instanceof String && g instanceof String && norm((String) name).equals(want) && !((String) g).trim().isEmpty())
                    return (String) g;
            }
        } catch (RuntimeException ignored) { }
        return null;
    }

    /** A small JSON reader: objects become Maps, arrays Lists, strings Strings, numbers Doubles. */
    static final class Json {
        final String s;
        int i;
        Json(String s) { this.s = s; }

        Object value() {
            skip();
            if (i >= s.length()) throw new IllegalArgumentException("end");
            char c = s.charAt(i);
            if (c == '{') {
                i++;
                Map<String, Object> m = new LinkedHashMap<>();
                skip();
                if (peek() == '}') { i++; return m; }
                while (true) {
                    skip();
                    String k = string();
                    skip(); expect(':');
                    m.put(k, value());
                    skip();
                    if (peek() == ',') { i++; continue; }
                    expect('}');
                    return m;
                }
            }
            if (c == '[') {
                i++;
                List<Object> l = new ArrayList<>();
                skip();
                if (peek() == ']') { i++; return l; }
                while (true) {
                    l.add(value());
                    skip();
                    if (peek() == ',') { i++; continue; }
                    expect(']');
                    return l;
                }
            }
            if (c == '"') return string();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            int st = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            if (st == i) throw new IllegalArgumentException("bad json at " + i);
            return Double.parseDouble(s.substring(st, i));
        }

        String string() {
            expect('"');
            StringBuilder b = new StringBuilder();
            while (true) {
                if (i >= s.length()) throw new IllegalArgumentException("unclosed string");
                char c = s.charAt(i++);
                if (c == '"') return b.toString();
                if (c != '\\') { b.append(c); continue; }
                char e = s.charAt(i++);
                switch (e) {
                    case 'n': b.append('\n'); break;
                    case 't': b.append('\t'); break;
                    case 'r': b.append('\r'); break;
                    case 'b': b.append('\b'); break;
                    case 'f': b.append('\f'); break;
                    case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
                    default: b.append(e); // \" \\ \/
                }
            }
        }

        char peek() { return i < s.length() ? s.charAt(i) : 0; }
        void skip() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
        void expect(char c) { if (peek() != c) throw new IllegalArgumentException("expected " + c + " at " + i); i++; }
    }
}
