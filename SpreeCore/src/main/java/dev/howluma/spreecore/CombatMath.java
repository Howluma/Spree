package dev.howluma.spreecore;

import java.util.function.DoubleUnaryOperator;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

public final class CombatMath {
    private CombatMath() {
    }

    public static double scaleDamage(double damage, double multiplier) {
        if (Double.isFinite(damage) && Double.isFinite(multiplier) && !(damage < 0.0) && !(multiplier < 0.0)) {
            return damage * multiplier;
        } else {
            throw new IllegalArgumentException("Damage and multiplier must be finite and non-negative");
        }
    }

    public static double streakDamageMultiplier(double base, int victimStreak, double bonusPerStreak) {
        if (Double.isFinite(base) && Double.isFinite(bonusPerStreak) && !(base < 0.0) && !(bonusPerStreak < 0.0)) {
            return base + Math.max(0, victimStreak) * bonusPerStreak;
        } else {
            throw new IllegalArgumentException("Multipliers must be finite and non-negative");
        }
    }

    public static double minecartCapHealthPoints(int victimStreak, double baseHearts, double heartsPerStreak) {
        if (Double.isFinite(baseHearts) && Double.isFinite(heartsPerStreak) && !(baseHearts < 0.0) && !(heartsPerStreak < 0.0)) {
            return 2.0 * (baseHearts + Math.max(0, victimStreak) * heartsPerStreak);
        } else {
            throw new IllegalArgumentException("Heart caps must be finite and non-negative");
        }
    }

    public static double capRawDamage(double rawDamage, double maxFinalDamage, DoubleUnaryOperator finalDamageAtRaw) {
        if (Double.isFinite(rawDamage)
            && Double.isFinite(maxFinalDamage)
            && !(rawDamage < 0.0)
            && !(maxFinalDamage < 0.0)
            && finalDamageAtRaw != null) {
            if (rawDamage == 0.0) {
                return 0.0;
            }

            if (finalDamageAtRaw.applyAsDouble(rawDamage) <= maxFinalDamage) {
                return rawDamage;
            }

            double low = 0.0;
            double high = rawDamage;

            for (int i = 0; i < 28; i++) {
                double mid = low + (high - low) * 0.5;
                double result = finalDamageAtRaw.applyAsDouble(mid);
                if (!Double.isFinite(result)) {
                    throw new IllegalArgumentException("Final damage must be finite");
                }

                if (result > maxFinalDamage) {
                    high = mid;
                } else {
                    low = mid;
                }
            }

            return low;
        } else {
            throw new IllegalArgumentException("Damage caps must be finite and non-negative");
        }
    }

    public static boolean environmentalCause(DamageCause cause) {
        if (cause == null) {
            return false;
        }

        return switch (cause) {
            case FALL, VOID, FIRE, FIRE_TICK, LAVA, DROWNING, SUFFOCATION, CONTACT, CAMPFIRE, HOT_FLOOR, FREEZE, CRAMMING, BLOCK_EXPLOSION, LIGHTNING, MAGIC, POISON, WITHER, STARVATION, FLY_INTO_WALL, FALLING_BLOCK, WORLD_BORDER, DRYOUT, MELTING -> true;
            default -> false;
        };
    }

    public static boolean creditedEnvironmentalDeath(
        DamageCause cause, long nowMillis, long hitMillis, long creditWindowSeconds
    ) {
        return environmentalCause(cause) && recent(nowMillis, hitMillis, creditWindowSeconds);
    }

    public static boolean recent(long nowMillis, long recordedMillis, long windowSeconds) {
        return recordedMillis > 0L
            && nowMillis >= recordedMillis
            && nowMillis - recordedMillis <= Math.max(0L, windowSeconds) * 1000L;
    }
}
