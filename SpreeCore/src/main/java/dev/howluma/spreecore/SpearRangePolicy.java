package dev.howluma.spreecore;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.AttackRange;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class SpearRangePolicy {
    private static final String SETTING = "rod-combat-tuning.diamond-netherite-spear-close-range";
    private static final NamespacedKey[] KEYS = new NamespacedKey[]{
        key("original_margin"),
        key("applied_margin"),
        key("original_min"),
        key("applied_min"),
        key("original_creative_min"),
        key("applied_creative_min")
    };

    private SpearRangePolicy() {
    }

    private static NamespacedKey key(String var0) {
        return new NamespacedKey("spreecore", "wood_spear_" + var0);
    }

    static boolean higherTier(ItemStack var0) {
        if (var0 == null) {
            return false;
        }

        // Every spear but the wooden one, which has its own setting.
        Material var1 = var0.getType();
        return var1 != Material.WOODEN_SPEAR && var1.name().endsWith("_SPEAR");
    }

    static boolean minimumEnabled(boolean var0, ItemStack var1, JavaPlugin var2) {
        return higherTier(var1)
            ? var2.getConfig().getBoolean("rod-combat-tuning.diamond-netherite-spear-close-range", true)
            : var0;
    }

    static boolean needsWarmup(ItemStack var0, JavaPlugin var1) {
        if (higherTier(var0) && var1.getConfig().getBoolean("rod-combat-tuning.diamond-netherite-spear-close-range", true)) {
            AttackRange var2 = var0.getData(DataComponentTypes.ATTACK_RANGE);
            return var2 != null && (var2.minReach() > 0.0F || var2.minCreativeReach() > 0.0F);
        } else {
            return false;
        }
    }

    static void received(RodCombat333 var0, JavaPlugin var1, PlayerInventorySlotChangeEvent var2) {
        try {
            int var3 = var2.getSlot();
            if (var3 < 0 || var3 >= 9 || !needsWarmup(var2.getNewItemStack(), var1)) {
                return;
            }

            Player var4 = var2.getPlayer();
            Bukkit.getScheduler().runTask(var1, () -> {
                try {
                    if (!var4.isOnline() || var4.isDead()) {
                        return;
                    }

                    if (needsWarmup(var4.getInventory().getItem(var3), var1)) {
                        var0.tuneSlot(var4, var3);
                    }
                } catch (RuntimeException | LinkageError var5x) {
                    var0.warn(var5x);
                }
            });
        } catch (RuntimeException | LinkageError var5) {
            var0.warn(var5);
        }
    }

    private static boolean eq(float var0, float var1) {
        return Float.isFinite(var0) && Float.isFinite(var1) && Float.compare(var0, var1) == 0;
    }

    private static boolean pair(PersistentDataContainerView var0, int var1, float var2, float var3, boolean var4) {
        NamespacedKey var5 = KEYS[var1];
        NamespacedKey var6 = KEYS[var1 + 1];
        boolean var7 = var0.has(var5);
        boolean var8 = var0.has(var6);
        if (!var7 && !var8) {
            return eq(var2, var3);
        }

        if (var7 && var8) {
            Float var9 = var0.get(var5, PersistentDataType.FLOAT);
            Float var10 = var0.get(var6, PersistentDataType.FLOAT);
            if (var9 == null || var10 == null || !eq(var9, var2) || !eq(var10, var3)) {
                return false;
            } else if (eq(var2, var3)) {
                return true;
            } else {
                return var4 ? var3 >= var2 && var3 <= 0.6F : eq(var3, 0.0F);
            }
        } else {
            return false;
        }
    }

}
