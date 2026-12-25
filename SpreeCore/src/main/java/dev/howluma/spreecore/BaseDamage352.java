package dev.howluma.spreecore;

import org.bukkit.configuration.file.FileConfiguration;

final class BaseDamage352 {
    static final double BASE = 2.0;
    private static final String KEY = "spree.base-attack-damage";

    private BaseDamage352() {
    }

    static boolean migrate(FileConfiguration var0) {
        double var1 = var0.getDouble("spree.base-attack-damage", 2.0);
        if (var1 != 1.0 && var1 != 1.5) {
            return false;
        }

        var0.set("spree.base-attack-damage", 2.0);
        return true;
    }
}
