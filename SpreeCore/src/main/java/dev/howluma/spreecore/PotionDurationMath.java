package dev.howluma.spreecore;

import org.bukkit.event.entity.EntityPotionEffectEvent.Cause;

public final class PotionDurationMath {
    private PotionDurationMath() {
    }

    public static boolean isPotionSource(Cause cause) {
        return switch (cause) {
            case POTION_DRINK, POTION_SPLASH, AREA_EFFECT_CLOUD, ARROW, FOOD -> true;
            default -> false;
        };
    }

    public static int extraTicks(int baseDurationTicks, double bonusFraction) {
        if (baseDurationTicks > 0 && Double.isFinite(bonusFraction) && !(bonusFraction <= 0.0)) {
            double safeFraction = Math.min(0.3, bonusFraction);
            return (int)Math.min(2147483646L - baseDurationTicks, Math.max(0L, Math.round(baseDurationTicks * safeFraction)));
        } else {
            return 0;
        }
    }
}
