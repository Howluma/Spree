package dev.howluma.spreecore;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

final class CombatTuning241 {
    private CombatTuning241() {
    }

    static boolean assistedSpear(Material var0) {
        return var0 == Material.WOODEN_SPEAR || var0 == Material.WOODEN_SPEAR;
    }

    static void applyPlayerDamage(Player var0, double var1) {
        if (var0 != null) {
            AttributeInstance var3 = var0.getAttribute(Attribute.ATTACK_DAMAGE);
            if (var3 != null) {
                double var4 = Double.isFinite(var1) ? Math.max(0.0, Math.min(2048.0, var1)) : 2.0;
                if (Double.compare(var3.getBaseValue(), var4) != 0) {
                    var3.setBaseValue(var4);
                }
            }
        }
    }

    static void applyOnline(double var0) {
        for (Player var3 : Bukkit.getOnlinePlayers()) {
            applyPlayerDamage(var3, var0);
        }
    }
}
