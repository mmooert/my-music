package com.mymusic.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Your pet: food, fun, clean and energy go down over time. Feed it every day to keep a streak;
 * once a day it does something and gives you a gift. If it stays starving for 12 hours it dies,
 * the streak is lost and you start over with a new pet.
 */
final class PetCare {
    static final float HUNGER_PER_HOUR = 4f;   // full → empty in about 25 hours
    static final float HAPPY_PER_HOUR = 3f;
    static final float DIRT_PER_HOUR = 2.5f;
    static final float TIRED_PER_HOUR = 3f, REST_PER_HOUR = 15f;
    static final long STARVE_MS = 12L * 3600 * 1000;

    // daily gifts
    static final String[] GIFTS = {"heart", "star", "flower", "crown", "gem", "cake", "moon", "song"};
    static final String[] GIFT_NAMES = {"a heart", "a star", "a flower", "a crown", "a gem", "a cake", "the moon", "a song"};
    static final int[] GIFT_COLORS = {0xFFFF4F6D, 0xFFFFD54F, 0xFFF06292, 0xFFFFC107, 0xFF4FC3F7, 0xFFFF8A65, 0xFFB39DDB, 0xFF81C784};
    static final String[] LOVE = {"I love you!", "You're the best!", "Thank you for looking after me!", "Best friends forever!",
            "You make me so happy!", "I missed you!", "You're my favourite human!"};
    static final String[] EVENTS = {"learned a new trick", "danced all morning", "found something shiny", "drew you a picture",
            "practised singing", "chased its tail for an hour", "built a pillow fort", "watched the clouds", "made a new friend",
            "had the best dream", "tidied up its bed", "listened to your songs all day"};

    final SharedPreferences sp;
    String kind, name;
    float hunger, happy, clean, energy;
    long last, born;
    boolean alive, adopted, asleep;
    int streak, best, love;
    long lastFedDay;

    PetCare(Context c) {
        sp = c.getSharedPreferences("pet_care", Context.MODE_PRIVATE);
        adopted = sp.getBoolean("adopted", false);
        kind = sp.getString("kind", c.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).getString("pet", "cat"));
        if (kind.equals("off")) kind = "cat";
        name = sp.getString("name", defaultName(kind));
        hunger = sp.getFloat("hunger", 80);
        happy = sp.getFloat("happy", 80);
        clean = sp.getFloat("clean", 90);
        energy = sp.getFloat("energy", 90);
        last = sp.getLong("last", System.currentTimeMillis());
        born = sp.getLong("born", System.currentTimeMillis());
        alive = sp.getBoolean("alive", true);
        asleep = sp.getBoolean("asleep", false);
        streak = sp.getInt("streak", 0);
        best = sp.getInt("best", 0);
        love = sp.getInt("love", 0);
        lastFedDay = sp.getLong("fed_day", -1);
        update();
    }

    static String defaultName(String kind) {
        switch (kind) {
            case "dog": return "Buddy";
            case "frog": return "Ribbit";
            case "penguin": return "Pingu";
            default: return "Whiskers";
        }
    }

    static long today() { return java.time.LocalDate.now().toEpochDay(); }

    /** Works out how it changed since last time, and whether it died. */
    void update() {
        if (!adopted || !alive) return;
        long now = System.currentTimeMillis();
        if (now <= last) return;
        float hours = (now - last) / 3_600_000f;
        if (hunger > 0 && hunger - hours * HUNGER_PER_HOUR <= 0) {
            long zeroAt = last + (long) (hunger / HUNGER_PER_HOUR * 3_600_000f);
            sp.edit().putLong("starving_since", zeroAt).apply();
        }
        hunger = Math.max(0, hunger - hours * HUNGER_PER_HOUR);
        float sadder = (clean < 25 ? 1.5f : 0) + (energy < 20 ? 1.5f : 0);
        happy = Math.max(0, happy - hours * (HAPPY_PER_HOUR + sadder));
        clean = Math.max(0, clean - hours * DIRT_PER_HOUR);
        if (asleep) {
            energy = Math.min(100, energy + hours * REST_PER_HOUR);
            if (energy >= 100) asleep = false; // wakes up by itself when rested
        } else energy = Math.max(0, energy - hours * TIRED_PER_HOUR);
        last = now;
        long starving = sp.getLong("starving_since", 0);
        if (hunger <= 0 && starving > 0 && now - starving > STARVE_MS) { alive = false; streak = 0; }
        if (lastFedDay >= 0 && today() - lastFedDay > 1) streak = 0; // missed a whole day
        save();
    }

    void save() {
        sp.edit().putBoolean("adopted", adopted).putString("kind", kind).putString("name", name)
                .putFloat("hunger", hunger).putFloat("happy", happy).putFloat("clean", clean).putFloat("energy", energy)
                .putLong("last", last).putLong("born", born).putBoolean("alive", alive).putBoolean("asleep", asleep)
                .putInt("streak", streak).putInt("best", best).putInt("love", love).putLong("fed_day", lastFedDay).apply();
    }

    String gone() { return name + " is gone. Start over to get a new pet."; }

    /** Doing something wakes it up. */
    String wake() { if (asleep) { asleep = false; return name + " wakes up. "; } return ""; }

    String feed() {
        if (!adopted) return "Adopt a pet first";
        if (!alive) return gone();
        update();
        String w = wake();
        hunger = Math.min(100, hunger + 35);
        love++;
        sp.edit().remove("starving_since").apply();
        long d = today();
        String msg;
        if (lastFedDay == d) msg = "Yum!";
        else {
            streak = lastFedDay == d - 1 ? streak + 1 : 1;
            best = Math.max(best, streak);
            msg = streak > 1 ? "Yum! Streak: " + streak + " days" : "Yum! Your streak started";
        }
        lastFedDay = d;
        save();
        return w + msg;
    }

    String play() {
        if (!adopted) return "Adopt a pet first";
        if (!alive) return gone();
        update();
        String w = wake();
        if (energy < 10) return w + name + " is too tired to play. Let it sleep.";
        happy = Math.min(100, happy + 30);
        energy = Math.max(0, energy - 10);
        clean = Math.max(0, clean - 6);
        hunger = Math.max(0, hunger - 4);
        love++;
        save();
        return w + name + " loved that!";
    }

    String wash() {
        if (!adopted) return "Adopt a pet first";
        if (!alive) return gone();
        update();
        String w = wake();
        clean = 100;
        happy = Math.max(0, happy - 3);
        save();
        return w + "Splash! " + name + " is all clean.";
    }

    String cuddle() {
        if (!adopted) return "Adopt a pet first";
        if (!alive) return gone();
        update();
        if (asleep) return name + " snuggles closer in its sleep.";
        long now = System.currentTimeMillis();
        if (now - sp.getLong("cuddle_at", 0) > 60_000) { happy = Math.min(100, happy + 8); love++; }
        sp.edit().putLong("cuddle_at", now).apply();
        save();
        return name + " purrs happily.".replace("purrs", kind.equals("dog") ? "wags its tail" : kind.equals("frog") ? "croaks" : kind.equals("penguin") ? "flaps" : "purrs");
    }

    String treat() {
        if (!adopted) return "Adopt a pet first";
        if (!alive) return gone();
        update();
        long d = today();
        int used = sp.getLong("treat_day", -1) == d ? sp.getInt("treats", 0) : 0;
        if (used >= 3) return "That's enough treats for today!";
        String w = wake();
        hunger = Math.min(100, hunger + 10);
        happy = Math.min(100, happy + 15);
        love++;
        sp.edit().putLong("treat_day", d).putInt("treats", used + 1).apply();
        save();
        return w + "A treat! (" + (2 - used) + " left today)";
    }

    String sleepToggle() {
        if (!adopted) return "Adopt a pet first";
        if (!alive) return gone();
        update();
        asleep = !asleep;
        save();
        return asleep ? "Good night, " + name + "." : "Good morning, " + name + "!";
    }

    void adopt(String newKind, String newName) {
        adopted = true;
        kind = newKind;
        name = newName == null || newName.trim().isEmpty() ? defaultName(newKind) : newName.trim();
        hunger = 70; happy = 70; clean = 90; energy = 90;
        last = born = System.currentTimeMillis();
        alive = true; asleep = false;
        streak = 0; love = 0;
        lastFedDay = -1;
        sp.edit().remove("starving_since").remove("gift_day").apply();
        save();
    }

    // ---------- the daily gift ----------
    boolean giftWaiting() { return adopted && alive && sp.getLong("gift_day", -1) != today(); }

    /** Today's surprise: { gift index, love message, what it did }. Null if already given today. */
    String[] takeGift() {
        if (!giftWaiting()) return null;
        java.util.Random r = new java.util.Random();
        int g = r.nextInt(GIFTS.length);
        int count = sp.getInt("gift_" + GIFTS[g], 0) + 1;
        sp.edit().putLong("gift_day", today()).putInt("gift_" + GIFTS[g], count).apply();
        love += 2;
        save();
        return new String[]{String.valueOf(g), LOVE[r.nextInt(LOVE.length)], EVENTS[r.nextInt(EVENTS.length)]};
    }

    int giftCount(int g) { return sp.getInt("gift_" + GIFTS[g], 0); }

    // ---------- levels, hats and outfits ----------
    static final String[] HATS = {"none", "bow", "cap", "headphones", "party", "flowers", "crown", "wizard"};
    static final String[] HAT_NAMES = {"None", "Bow", "Cap", "Headphones", "Party hat", "Flower crown", "Crown", "Wizard hat"};
    static final int[] HAT_LVL = {1, 2, 3, 4, 5, 6, 8, 10};
    static final String[] OUTFITS = {"none", "scarf", "bowtie", "glasses", "cape", "sunglasses"};
    static final String[] OUTFIT_NAMES = {"None", "Scarf", "Bow tie", "Glasses", "Cape", "Sunglasses"};
    static final int[] OUTFIT_LVL = {1, 3, 5, 6, 7, 9};

    /** Care you've given plus your streak. */
    int xp() { return love + streak * 2; }
    int level() { return Math.min(12, 1 + (int) Math.sqrt(xp() / 4.0)); }
    static int xpFor(int lvl) { return (lvl - 1) * (lvl - 1) * 4; }
    String stageName() { int l = level(); return l <= 2 ? "Baby" : l <= 4 ? "Young" : "Grown-up"; }
    /** It grows bigger as it levels up. */
    float stageScale() { int l = level(); return l <= 2 ? 0.8f : l <= 4 ? 0.9f : 1f; }

    static int indexOf(String[] a, String v) { for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return i; return -1; }

    String hat() { int i = indexOf(HATS, sp.getString("hat", "none")); return i > 0 && HAT_LVL[i] <= level() ? HATS[i] : "none"; }
    String outfit() { int i = indexOf(OUTFITS, sp.getString("outfit", "none")); return i > 0 && OUTFIT_LVL[i] <= level() ? OUTFITS[i] : "none"; }
    void setHat(String h) { sp.edit().putString("hat", h).apply(); }
    void setOutfit(String o) { sp.edit().putString("outfit", o).apply(); }

    /** Things that unlock at exactly this level. */
    String unlocksAt(int lvl) {
        StringBuilder b = new StringBuilder();
        for (int i = 1; i < HATS.length; i++) if (HAT_LVL[i] == lvl) b.append(b.length() > 0 ? ", " : "").append(HAT_NAMES[i]);
        for (int i = 1; i < OUTFITS.length; i++) if (OUTFIT_LVL[i] == lvl) b.append(b.length() > 0 ? ", " : "").append(OUTFIT_NAMES[i]);
        return b.toString();
    }

    /** A short pick-me-up for every day of the year (the same one all day, a new one tomorrow). */
    static final String[] QUOTES = {
            "Small steps still move you forward.", "You don't have to be perfect to be amazing.", "Today is a good day to try again.",
            "Be proud of how far you've come.", "Your best is enough.", "Hard days make strong people.",
            "Believe you can, and you're halfway there.", "Every expert was once a beginner.", "Rest if you must, but don't quit.",
            "You are braver than you think.", "Mistakes mean you're learning.", "Make today a little better than yesterday.",
            "Kindness is always cool.", "Your future self will thank you.", "Do it for the version of you that dreamed of this.",
            "Progress, not perfection.", "Stars can't shine without darkness.", "One song, one smile, one step at a time.",
            "You've survived every bad day so far.", "Big things start small.", "Be the reason someone smiles today.",
            "Focus on what you can control.", "It's okay to start slow. Just start.", "Practice makes progress.",
            "You are stronger than you feel right now.", "Good things take time.", "Chase the feeling, not the fear.",
            "Turn the music up and keep going.", "Dream big, work hard, stay humble.", "Nobody is you, and that's your superpower.",
            "Today's effort is tomorrow's result.", "Stay curious.", "Be patient with yourself.", "Courage is doing it scared.",
            "A little every day adds up to a lot.", "Fall down seven times, stand up eight.", "You can do hard things.",
            "Choose progress over excuses.", "Your vibe is your power.", "The comeback is always stronger.",
            "Don't count the days, make the days count.", "Keep going: you're closer than you think.", "Be loud about the things you love.",
            "Rainy days grow flowers.", "Learn something new today.", "Your dreams are worth the effort.",
            "Smile, you're doing better than you think.", "Be someone's good song today.", "Water yourself like a plant: sleep, food, sunlight.",
            "Every day is a fresh page.", "Believe in your own rhythm.", "The best view comes after the hardest climb.",
            "Trust the process.", "You matter more than you know.", "Tiny wins are still wins.", "Be gentle with your heart today.",
            "Shine in your own way.", "If it makes you happy, it matters.", "You've got this. I believe in you."
    };

    static String quoteToday() {
        long day = System.currentTimeMillis() / 86_400_000L;
        return QUOTES[(int) (day % QUOTES.length)];
    }

    String loveLevel() {
        if (love < 10) return "New friends";
        if (love < 30) return "Good friends";
        if (love < 60) return "Best friends";
        return "Soulmates";
    }

    boolean dirty() { return alive && clean < 30; }
    boolean sad() { return alive && (hunger < 30 || happy < 25); }
    boolean happyNow() { return alive && hunger >= 60 && happy >= 60 && clean >= 40; }

    String status() {
        if (!adopted) return "Tap to adopt a pet";
        if (!alive) return name + " died of hunger. Start over?";
        if (hunger <= 0) return name + " is starving! Feed now!";
        if (giftWaiting()) return name + " has a gift for you!";
        if (asleep) return name + " is sleeping";
        if (hunger < 30) return name + " is hungry";
        if (clean < 25) return name + " needs a bath";
        if (energy < 20) return name + " is sleepy";
        if (happy < 25) return name + " is bored. Play with it!";
        if (happyNow()) return name + " is happy";
        return name + " is okay";
    }

    int ageDays() { return (int) ((System.currentTimeMillis() - born) / 86_400_000L); }
}
