package dev.howluma.spreecore;

import java.util.WeakHashMap;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

public final class CapacitySync {
    private static final WeakHashMap<Player, Integer> applied = new WeakHashMap<>();

    private CapacitySync() {
    }

    public static int bonus(Object var0) {
        return CapacityMath.bonus(AbilityBalance.perCopy("capacity") * Season3.copies(var0, "capacity"));
    }

    public static void refreshChanged(Object var0) {
        if (var0 instanceof Player var1 && var1.isOnline() && !var1.isDead() && var1.getGameMode() != GameMode.CREATIVE) {
            Object var3 = Season3.plugin;
            if (Season3.plugin instanceof SpreeCorePlugin) {
                SpreeCorePlugin var2 = (SpreeCorePlugin)var3;
                if (var2.capacity() != null) {
                    int var4 = bonus(var1);
                    Integer var5 = applied.get(var1);
                    if (var5 == null || var5 != var4) {
                        var2.capacity().refresh(var1);
                        applied.put(var1, var4);
                    }

                    return;
                }
            }
        }
    }
}
