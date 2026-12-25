package dev.howluma.spreecore;

public final class MaceDamageLimits {
    private MaceDamageLimits() {
    }

    public static double cappedMultiplier(double var0, int var2, double var3) {
        return Math.min(1.0, CombatMath.streakDamageMultiplier(var0, var2, var3));
    }
}
