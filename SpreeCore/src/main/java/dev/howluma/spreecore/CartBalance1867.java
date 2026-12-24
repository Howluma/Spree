package dev.howluma.spreecore;

import org.bukkit.configuration.file.FileConfiguration;

public final class CartBalance1867 {
    public static final String CART = "combat.tnt-minecart.";
    public static final String DISTANCE = "combat.tnt-minecart.debuffer.entity-damage.modes.distance-falloff.";

    private CartBalance1867() {
    }

    public static double finiteOr(double var0, double var2) {
        return Double.isFinite(var0) ? var0 : var2;
    }

    public static double falloffFactor(double distance, double inner, double outer, String mode) {
        if (!Double.isFinite(distance) || distance < 0.0) {
            return 0.0;
        }
        double radius = Math.max(0.0, CartBalance1867.finiteOr(outer, 8.0));
        double fullDamageRadius = Math.max(0.0, Math.min(radius, CartBalance1867.finiteOr(inner, 1.1)));
        if (distance <= fullDamageRadius) {
            return 1.0;
        }
        if (distance >= radius || radius <= fullDamageRadius) {
            return 0.0;
        }
        double factor = (radius - distance) / (radius - fullDamageRadius);
        return switch (mode == null ? "quadratic" : mode.toLowerCase(java.util.Locale.ROOT)) {
            case "quadratic" -> factor * factor;
            case "exponential" -> -Math.expm1(-3.0 * factor) / -Math.expm1(-3.0);
            default -> factor;
        };
    }

    public static boolean migrate(FileConfiguration var0) {
        return CombatBalance244.migrateCart(var0);
    }
}
