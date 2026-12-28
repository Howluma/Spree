package dev.howluma.spreecore;

public final class SpreeMath {
    public static final int BENEFIT_CAP = 30;

    private SpreeMath() {
    }

    public static int benefitLevel(int var0) {
        return SeasonProgress.level(var0);
    }

    public static int clamp(int var0, int var1) {
        return SeasonProgress.level(var0);
    }

    public static int killGain(int var0) {
        return 1;
    }

    public static int killGain(int var0, int var1, int var2, int var3) {
        return 1;
    }

    public static int deathStreak(int var0) {
        return Season3.loss(var0);
    }

    public static int naturalDeathStreak(int var0) {
        return Season3.loss(var0);
    }

    public static double maxHealthPoints(int var0, double var1, double var3) {
        return 20.0;
    }

    public static boolean canUseMace(int streak, int requiredLevel) {
        return streak >= Math.max(1, requiredLevel);
    }

    public static int withdrawRemaining(int streak, int amount) {
        if (streak > 0 && amount > 0 && amount <= streak) {
            return streak - amount;
        } else {
            throw new IllegalArgumentException("Invalid Spree withdrawal.");
        }
    }

    public static int applyKill(int current, int gain, int cap) {
        return (int)Math.min(Math.max(0, cap), Math.max(0L, current) + Math.max(0L, gain));
    }
}
