package dev.howluma.spreecore;

import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BossBar;

final class DragonFog257 {
    private DragonFog257() {
    }

    static void clear(Object var0) {
        try {
            if (var0 instanceof BossBar var1 && var1.hasFlag(BarFlag.CREATE_FOG)) {
                var1.removeFlag(BarFlag.CREATE_FOG);
            }
        } catch (RuntimeException | LinkageError var2) {
        }
    }
}
