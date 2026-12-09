package com.mymusic.app;

import java.util.ArrayList;
import java.util.List;

/** Chess rules: legal moves (castling, en passant, promotion), check, checkmate and stalemate. */
final class Chess {
    // pieces: + white, - black. 1 pawn, 2 knight, 3 bishop, 4 rook, 5 queen, 6 king. square = rank * 8 + file (a1 = 0)
    static final int P = 1, N = 2, B = 3, R = 4, Q = 5, K = 6;
    int[] b = new int[64];
    boolean white = true;           // white to move
    boolean wk, wq, bk, bq;         // castling rights
    int ep = -1;                    // en passant target square
    int halfmove = 0, ply = 0;
    int lastFrom = -1, lastTo = -1;

    Chess() { reset(); }

    void reset() {
        int[] back = {R, N, B, Q, K, B, N, R};
        b = new int[64];
        for (int f = 0; f < 8; f++) { b[f] = back[f]; b[8 + f] = P; b[48 + f] = -P; b[56 + f] = -back[f]; }
        white = true; wk = wq = bk = bq = true; ep = -1; halfmove = 0; ply = 0; lastFrom = lastTo = -1;
    }

    Chess copy() {
        Chess c = new Chess();
        c.b = b.clone(); c.white = white; c.wk = wk; c.wq = wq; c.bk = bk; c.bq = bq; c.ep = ep;
        c.halfmove = halfmove; c.ply = ply; c.lastFrom = lastFrom; c.lastTo = lastTo;
        return c;
    }

    /** A move: from, to, and the piece to promote to (0 = none). */
    static final class Move {
        final int from, to, promo;
        Move(int f, int t, int p) { from = f; to = t; promo = p; }
        String uci() { return name(from) + name(to) + (promo == 0 ? "" : String.valueOf("  nbrq".charAt(promo))); }
    }

    static String name(int sq) { return "" + (char) ('a' + sq % 8) + (char) ('1' + sq / 8); }
    static int sq(String s) { return (s.charAt(1) - '1') * 8 + (s.charAt(0) - 'a'); }

    static int file(int s) { return s % 8; }
    static int rank(int s) { return s / 8; }

    boolean attacked(int s, boolean byWhite) {
        int sign = byWhite ? 1 : -1;
        int r = rank(s), f = file(s);
        // pawns
        int pr = byWhite ? r - 1 : r + 1;
        if (pr >= 0 && pr < 8) {
            if (f > 0 && b[pr * 8 + f - 1] == sign * P) return true;
            if (f < 7 && b[pr * 8 + f + 1] == sign * P) return true;
        }
        // knights
        int[][] kn = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
        for (int[] d : kn) { int rr = r + d[0], ff = f + d[1]; if (rr >= 0 && rr < 8 && ff >= 0 && ff < 8 && b[rr * 8 + ff] == sign * N) return true; }
        // king
        for (int dr = -1; dr <= 1; dr++) for (int df = -1; df <= 1; df++) {
            if (dr == 0 && df == 0) continue;
            int rr = r + dr, ff = f + df;
            if (rr >= 0 && rr < 8 && ff >= 0 && ff < 8 && b[rr * 8 + ff] == sign * K) return true;
        }
        // sliders
        int[][] diag = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}, orth = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : diag) for (int rr = r + d[0], ff = f + d[1]; rr >= 0 && rr < 8 && ff >= 0 && ff < 8; rr += d[0], ff += d[1]) {
            int pc = b[rr * 8 + ff];
            if (pc != 0) { if (pc == sign * B || pc == sign * Q) return true; break; }
        }
        for (int[] d : orth) for (int rr = r + d[0], ff = f + d[1]; rr >= 0 && rr < 8 && ff >= 0 && ff < 8; rr += d[0], ff += d[1]) {
            int pc = b[rr * 8 + ff];
            if (pc != 0) { if (pc == sign * R || pc == sign * Q) return true; break; }
        }
        return false;
    }

    int king(boolean w) { int k = w ? K : -K; for (int i = 0; i < 64; i++) if (b[i] == k) return i; return -1; }

    boolean inCheck() { int k = king(white); return k >= 0 && attacked(k, !white); }

    List<Move> pseudo() {
        List<Move> out = new ArrayList<>();
        int sign = white ? 1 : -1;
        for (int s = 0; s < 64; s++) {
            int pc = b[s] * sign;
            if (pc <= 0) continue;
            int r = rank(s), f = file(s);
            switch (pc) {
                case P: {
                    int dir = white ? 1 : -1, start = white ? 1 : 6, last = white ? 7 : 0;
                    int r1 = r + dir;
                    if (r1 >= 0 && r1 < 8 && b[r1 * 8 + f] == 0) {
                        addPawn(out, s, r1 * 8 + f, r1 == last);
                        int r2 = r + 2 * dir;
                        if (r == start && b[r2 * 8 + f] == 0) out.add(new Move(s, r2 * 8 + f, 0));
                    }
                    for (int df = -1; df <= 1; df += 2) {
                        int ff = f + df;
                        if (ff < 0 || ff > 7 || r1 < 0 || r1 > 7) continue;
                        int t = r1 * 8 + ff;
                        if (b[t] * sign < 0) addPawn(out, s, t, r1 == last);
                        else if (t == ep) out.add(new Move(s, t, 0));
                    }
                    break;
                }
                case N: {
                    int[][] kn = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
                    for (int[] d : kn) { int rr = r + d[0], ff = f + d[1]; if (rr >= 0 && rr < 8 && ff >= 0 && ff < 8 && b[rr * 8 + ff] * sign <= 0) out.add(new Move(s, rr * 8 + ff, 0)); }
                    break;
                }
                case B: slide(out, s, new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}, sign); break;
                case R: slide(out, s, new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}, sign); break;
                case Q: slide(out, s, new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}, sign); break;
                case K: {
                    for (int dr = -1; dr <= 1; dr++) for (int df = -1; df <= 1; df++) {
                        if (dr == 0 && df == 0) continue;
                        int rr = r + dr, ff = f + df;
                        if (rr >= 0 && rr < 8 && ff >= 0 && ff < 8 && b[rr * 8 + ff] * sign <= 0) out.add(new Move(s, rr * 8 + ff, 0));
                    }
                    // castling: squares between empty, king not in check, doesn't pass through check
                    int home = white ? 4 : 60;
                    if (s == home && !attacked(home, !white)) {
                        boolean kside = white ? wk : bk, qside = white ? wq : bq;
                        if (kside && b[home + 1] == 0 && b[home + 2] == 0 && b[home + 3] == sign * R
                                && !attacked(home + 1, !white) && !attacked(home + 2, !white)) out.add(new Move(home, home + 2, 0));
                        if (qside && b[home - 1] == 0 && b[home - 2] == 0 && b[home - 3] == 0 && b[home - 4] == sign * R
                                && !attacked(home - 1, !white) && !attacked(home - 2, !white)) out.add(new Move(home, home - 2, 0));
                    }
                    break;
                }
            }
        }
        return out;
    }

    void addPawn(List<Move> out, int from, int to, boolean promo) {
        if (promo) for (int p : new int[]{Q, R, B, N}) out.add(new Move(from, to, p));
        else out.add(new Move(from, to, 0));
    }

    void slide(List<Move> out, int s, int[][] dirs, int sign) {
        int r = rank(s), f = file(s);
        for (int[] d : dirs) for (int rr = r + d[0], ff = f + d[1]; rr >= 0 && rr < 8 && ff >= 0 && ff < 8; rr += d[0], ff += d[1]) {
            int t = rr * 8 + ff;
            if (b[t] * sign > 0) break;
            out.add(new Move(s, t, 0));
            if (b[t] != 0) break;
        }
    }

    /** Moves that don't leave your own king in check. */
    List<Move> legal() {
        List<Move> out = new ArrayList<>();
        for (Move m : pseudo()) {
            Chess c = copy();
            c.apply(m);
            int k = c.king(white);
            if (k >= 0 && !c.attacked(k, !white)) out.add(m);
        }
        return out;
    }

    /** Plays a move without checking it. */
    void apply(Move m) {
        int pc = b[m.from], sign = pc > 0 ? 1 : -1, kind = Math.abs(pc);
        boolean capture = b[m.to] != 0;
        // en passant capture
        if (kind == P && m.to == ep && file(m.from) != file(m.to)) { b[m.to - 8 * sign] = 0; capture = true; }
        // castling: move the rook too
        if (kind == K && Math.abs(m.to - m.from) == 2) {
            if (m.to > m.from) { b[m.from + 1] = b[m.from + 3]; b[m.from + 3] = 0; }
            else { b[m.from - 1] = b[m.from - 4]; b[m.from - 4] = 0; }
        }
        b[m.to] = m.promo != 0 ? sign * m.promo : pc;
        b[m.from] = 0;
        // castling rights
        if (kind == K) { if (sign > 0) { wk = wq = false; } else { bk = bq = false; } }
        if (m.from == 0 || m.to == 0) wq = false;
        if (m.from == 7 || m.to == 7) wk = false;
        if (m.from == 56 || m.to == 56) bq = false;
        if (m.from == 63 || m.to == 63) bk = false;
        ep = kind == P && Math.abs(m.to - m.from) == 16 ? (m.from + m.to) / 2 : -1;
        halfmove = kind == P || capture ? 0 : halfmove + 1;
        white = !white;
        ply++;
        lastFrom = m.from; lastTo = m.to;
    }

    /** Plays a move given as "e2e4" / "e7e8q" if it's legal. */
    boolean play(String uci) {
        if (uci == null || uci.length() < 4) return false;
        int from = sq(uci.substring(0, 2)), to = sq(uci.substring(2, 4));
        int promo = uci.length() > 4 ? "  nbrq".indexOf(uci.charAt(4)) : 0;
        for (Move m : legal()) {
            if (m.from == from && m.to == to && (m.promo == promo || (promo <= 0 && m.promo == Q))) { apply(m); return true; }
        }
        return false;
    }

    /** "" while playing, else "checkmate", "stalemate", "draw50" or "material". */
    String result() {
        if (legal().isEmpty()) return inCheck() ? "checkmate" : "stalemate";
        if (halfmove >= 100) return "draw50";
        int minors = 0, others = 0;
        for (int pc : b) { int k = Math.abs(pc); if (k == N || k == B) minors++; else if (k != 0 && k != K) others++; }
        if (others == 0 && minors <= 1) return "material";
        return "";
    }

    // for testing: load a position
    void fen(String f) {
        String[] parts = f.split(" ");
        b = new int[64];
        int r = 7, c = 0;
        for (char ch : parts[0].toCharArray()) {
            if (ch == '/') { r--; c = 0; }
            else if (Character.isDigit(ch)) c += ch - '0';
            else { int k = "pnbrqk".indexOf(Character.toLowerCase(ch)) + 1; b[r * 8 + c] = Character.isUpperCase(ch) ? k : -k; c++; }
        }
        white = parts[1].equals("w");
        wk = parts[2].contains("K"); wq = parts[2].contains("Q"); bk = parts[2].contains("k"); bq = parts[2].contains("q");
        ep = parts[3].equals("-") ? -1 : sq(parts[3]);
    }

    long perft(int depth) {
        if (depth == 0) return 1;
        long n = 0;
        for (Move m : legal()) { Chess c = copy(); c.apply(m); n += c.perft(depth - 1); }
        return n;
    }
}
