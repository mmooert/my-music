package com.mymusic.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Your pet: feed it and play with it. Hunger and happiness go down over time.
 * Feed it every day to keep a streak. If it stays starving for 12 hours it dies,
 * the streak is lost and you start over with a new pet.
 */
final class PetCare {
    static final float HUNGER_PER_HOUR = 4f;   // full → empty in about 25 hours
    static final float HAPPY_PER_HOUR = 3f;
    static final long STARVE_MS = 12L * 3600 * 1000;

    final SharedPreferences sp;
    String kind, name;
    float hunger, happy;
    long last, born;
    boolean alive, adopted;
    int streak, best;
    long lastFedDay;

    PetCare(Context c) {
        sp = c.getSharedPreferences("pet_care", Context.MODE_PRIVATE);
        adopted = sp.getBoolean("adopted", false);
        kind = sp.getString("kind", c.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).getString("pet", "cat"));
        if (kind.equals("off")) kind = "cat";
        name = sp.getString("name", defaultName(kind));
        hunger = sp.getFloat("hunger", 80);
        happy = sp.getFloat("happy", 80);
        last = sp.getLong("last", System.currentTimeMillis());
        born = sp.getLong("born", System.currentTimeMillis());
        alive = sp.getBoolean("alive", true);
        streak = sp.getInt("streak", 0);
        best = sp.getInt("best", 0);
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

    /** Works out how hungry/sad it got since last time, and whether it died. */
    void update() {
        if (!adopted || !alive) return;
        long now = System.currentTimeMillis();
        if (now <= last) return;
        float hours = (now - last) / 3_600_000f;
        // when did hunger reach zero?
        if (hunger > 0 && hunger - hours * HUNGER_PER_HOUR <= 0) {
            long zeroAt = last + (long) (hunger / HUNGER_PER_HOUR * 3_600_000f);
            sp.edit().putLong("starving_since", zeroAt).apply();
        }
        hunger = Math.max(0, hunger - hours * HUNGER_PER_HOUR);
        happy = Math.max(0, happy - hours * HAPPY_PER_HOUR);
        last = now;
        long starving = sp.getLong("starving_since", 0);
        if (hunger <= 0 && starving > 0 && now - starving > STARVE_MS) {
            alive = false;
            streak = 0;
        }
        // missed a whole day of feeding: the streak breaks
        if (lastFedDay >= 0 && today() - lastFedDay > 1) streak = 0;
        save();
    }

    void save() {
        sp.edit().putBoolean("adopted", adopted).putString("kind", kind).putString("name", name)
                .putFloat("hunger", hunger).putFloat("happy", happy).putLong("last", last).putLong("born", born)
                .putBoolean("alive", alive).putInt("streak", streak).putInt("best", best).putLong("fed_day", lastFedDay).apply();
    }

    /** Returns a short message for the screen. */
    String feed() {
        if (!adopted) return "Adopt a pet first";
        if (!alive) return name + " is gone. Start over to get a new pet.";
        update();
        hunger = Math.min(100, hunger + 35);
        sp.edit().remove("starving_since").apply();
        long d = today();
        String msg;
        if (lastFedDay == d) msg = "Yum! " + name + " is eating.";
        else {
            streak = lastFedDay == d - 1 ? streak + 1 : 1;
            best = Math.max(best, streak);
            msg = streak > 1 ? "Yum! Streak: " + streak + " days" : "Yum! Your streak started";
        }
        lastFedDay = d;
        save();
        return msg;
    }

    String play() {
        if (!adopted) return "Adopt a pet first";
        if (!alive) return name + " is gone. Start over to get a new pet.";
        update();
        happy = Math.min(100, happy + 30);
        hunger = Math.max(0, hunger - 4);
        save();
        return name + " loved that!";
    }

    void adopt(String newKind, String newName) {
        adopted = true;
        kind = newKind;
        name = newName == null || newName.trim().isEmpty() ? defaultName(newKind) : newName.trim();
        hunger = 70; happy = 70;
        last = born = System.currentTimeMillis();
        alive = true;
        streak = 0;
        lastFedDay = -1;
        sp.edit().remove("starving_since").apply();
        save();
    }

    boolean sad() { return alive && (hunger < 30 || happy < 25); }
    boolean happyNow() { return alive && hunger >= 60 && happy >= 60; }

    String status() {
        if (!adopted) return "Tap to adopt a pet";
        if (!alive) return name + " died of hunger. Start over?";
        if (hunger <= 0) return name + " is starving! Feed now!";
        if (hunger < 30) return name + " is hungry";
        if (happy < 25) return name + " is bored. Play with it!";
        if (happyNow()) return name + " is happy";
        return name + " is okay";
    }

    int ageDays() { return (int) ((System.currentTimeMillis() - born) / 86_400_000L); }
}
