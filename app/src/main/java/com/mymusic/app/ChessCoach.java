package com.mymusic.app;

import java.util.List;

/** Describes a move in words ("Rook d8") and judges how good it was with a small search. */
final class ChessCoach {
    static final int[] VALUE = {0, 100, 320, 330, 500, 900, 0};
    static final String[] NAMES = {"", "Pawn", "Knight", "Bishop", "Rook", "Queen", "King"};

    /** Score for the side to move (positive = good for them). */
    static int eval(Chess c) {
        int s = 0;
        for (int i = 0; i < 64; i++) {
            int pc = c.b[i];
            if (pc == 0) continue;
            int k = Math.abs(pc);
            int v = VALUE[k];
            int f = i % 8, r = i / 8;
            // small bonuses: knights/bishops/pawns toward the middle, pawns that moved forward
            int centre = 3 - Math.max(Math.abs(2 * f - 7), Math.abs(2 * r - 7)) / 2;
            if (k == Chess.N || k == Chess.B) v += centre * 6;
            if (k == Chess.P) v += (pc > 0 ? r - 1 : 6 - r) * 4 + (f >= 2 && f <= 5 ? centre * 3 : 0);
            s += pc > 0 ? v : -v;
        }
        return c.white ? s : -s;
    }

    static int search(Chess c, int depth, int alpha, int beta) {
        List<Chess.Move> moves = c.legal();
        if (moves.isEmpty()) return c.inCheck() ? -100000 - depth : 0;
        if (depth == 0) return quiet(c, alpha, beta, 2);
        for (Chess.Move m : moves) {
            Chess n = c.copy(); n.apply(m);
            int v = -search(n, depth - 1, -beta, -alpha);
            if (v > alpha) alpha = v;
            if (alpha >= beta) break;
        }
        return alpha;
    }

    /** Looks at captures a little further, so it doesn't miss a piece hanging. */
    static int quiet(Chess c, int alpha, int beta, int left) {
        int stand = eval(c);
        if (stand >= beta || left == 0) return stand;
        if (stand > alpha) alpha = stand;
        for (Chess.Move m : c.pseudo()) {
            if (c.b[m.to] == 0) continue;
            Chess n = c.copy(); n.apply(m);
            int k = n.king(c.white);
            if (k < 0 || n.attacked(k, !c.white)) continue;
            int v = -quiet(n, -beta, -alpha, left - 1);
            if (v > alpha) alpha = v;
            if (alpha >= beta) break;
        }
        return alpha;
    }

    /** "Rook d8", "Knight takes e5", "castles kingside", "Pawn to e8, becomes a Queen", plus "– check!" */
    static String describe(Chess before, Chess.Move m) {
        int pc = Math.abs(before.b[m.from]);
        Chess after = before.copy(); after.apply(m);
        String s;
        if (pc == Chess.K && Math.abs(m.to - m.from) == 2) s = m.to > m.from ? "castles kingside" : "castles queenside";
        else {
            boolean cap = before.b[m.to] != 0 || (pc == Chess.P && m.to == before.ep);
            int took = before.b[m.to] != 0 ? Math.abs(before.b[m.to]) : (cap ? Chess.P : 0);
            s = NAMES[pc] + (cap ? " takes your " + NAMES[took].toLowerCase() + " on " : " ") + Chess.name(m.to);
            if (m.promo != 0) s += ", becomes a " + NAMES[m.promo];
        }
        String res = after.result();
        if (res.equals("checkmate")) s += ". Checkmate!";
        else if (after.inCheck()) s += ". Check!";
        return s;
    }

    /** How good the move was, in a few friendly words. */
    static String judge(Chess before, Chess.Move played) {
        try {
            List<Chess.Move> moves = before.legal();
            if (moves.size() <= 1) return "It was the only move.";
            int depth = moves.size() > 30 ? 1 : 2;
            int best = Integer.MIN_VALUE, mine = 0;
            for (Chess.Move m : moves) {
                Chess n = before.copy(); n.apply(m);
                int v = -search(n, depth, -1000000, 1000000);
                if (v > best) best = v;
                if (m.from == played.from && m.to == played.to && m.promo == played.promo) mine = v;
            }
            int loss = best - mine;
            Chess after = before.copy(); after.apply(played);
            if (after.result().equals("checkmate")) return "And that's checkmate. Wow.";
            if (loss <= 5) return pick("Best move! Strong play.", "Excellent move, that was the best one.", "Perfect move.");
            if (loss <= 40) return pick("Good move.", "Solid move.", "Nice move.");
            if (loss <= 100) return pick("A bit loose: there was something better.", "Not the best: an inaccuracy.");
            if (loss <= 250) return pick("That's a mistake! You can punish it.", "A mistake: look for a chance.");
            return pick("A blunder! Look closely, there's something big for you.", "Big blunder! Your chance.");
        } catch (Exception e) { return ""; }
    }

    static String pick(String... options) { return options[(int) (Math.random() * options.length)]; }
}
