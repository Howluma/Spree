package dev.howluma.spreecore;

public final class MaceSmashMath {
    private MaceSmashMath() {
    }

    public static int overlayTicks(long remainingMillis) {
        if (remainingMillis <= 0L) {
            return 0;
        }

        long ticks = remainingMillis / 50L + (remainingMillis % 50L == 0L ? 0 : 1);
        return (int)Math.min(72000L, ticks);
    }

    public static boolean successfulAttempt(boolean originalResult, boolean allow, boolean deny) {
        return !deny && (allow || originalResult);
    }

    public static boolean connects(boolean maceSmashDamageType, boolean cancelled, double finalDamage, boolean blockedByShield) {
        return maceSmashDamageType && !cancelled && !blockedByShield && Double.isFinite(finalDamage) && finalDamage > 0.0;
    }
}
