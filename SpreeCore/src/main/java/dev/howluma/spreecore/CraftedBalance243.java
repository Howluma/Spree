package dev.howluma.spreecore;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class CraftedBalance243 {
    static int clamp(int var0, int var1) {
        return Math.max(0, Math.min(Math.max(0, var1), var0));
    }

    static int next(int var0, int var1, int var2, boolean var3) {
        return 0;
    }

    public static void beforeAssign(PlayerDataStore.Profile var0, int var1, String var2) {
        var0.craftedBalance = 0;
        var0.lastCraftedLoss = 0;
    }

    public static void load(PlayerDataStore.Profile var0, ConfigurationSection var1, File var2) {
        var0.craftedBalance = 0;
        var0.lastCraftedLoss = 0;
    }

    static int recover(Path var0, int var1) {
        return 0;
    }

    public static void save(YamlConfiguration var0, String var1, PlayerDataStore.Profile var2) {
        var0.set(var1.concat("crafted-spree-balance"), null);
    }

    static List<ItemStack> plan(ItemStack var0, int var1, ItemStack var2, int var3, int var4) {
        ArrayList var5 = new ArrayList();
        append(var5, var0, var1, var4);
        append(var5, var2, var3, var4);
        return var5;
    }

    private static void append(List<ItemStack> var0, ItemStack var1, int var2, int var3) {
        if (var2 > 0) {
            int var4 = Math.max(1, Math.min(64, Math.min(var3, var1.getMaxStackSize())));

            while (var2 > 0) {
                ItemStack var5 = var1.clone();
                int var6 = Math.min(var2, var4);
                var5.setAmount(var6);
                var0.add(var5);
                var2 -= var6;
            }
        }
    }

    public static StreakManager.WithdrawalResult withdraw(
        SpreeCorePlugin var0, StreakManager var1, Player var2, int var3, int var4
    ) {
        PlayerDataStore.Profile var5 = var1.get(var2);
        int var6 = Math.min(var3, clamp(0, var4));
        int var7 = var3 - var6;
        PlayerInventory var8 = var2.getInventory();
        ItemStack[] var9 = var8.getStorageContents();

        for (int var10 = 0; var10 < var9.length; var10++) {
            if (var9[var10] != null) {
                var9[var10] = var9[var10].clone();
            }
        }

        List<ItemStack> var14 = plan(
            var6 == 0 ? null : new CraftedSpree(var0).create(1),
            var6,
            var7 == 0 ? null : var1.createSpreeItem(1),
            var7,
            var8.getMaxStackSize()
        );
        if (!var8.addItem(var14.toArray(new ItemStack[0])).isEmpty()) {
            var8.setStorageContents(var9);
            return new StreakManager.WithdrawalResult(false, "Not enough inventory space for these Spree items.", 0, var4);
        }

        int var11 = var4 - var3;

        try {
            var1.setStreak(var2.getUniqueId(), var11, false);
        } catch (RuntimeException | LinkageError var13) {
            if (var5.streak == var4) {
                var8.setStorageContents(var9);
            }

            throw var13;
        }

        if (var5.streak != var11) {
            if (var5.streak == var4) {
                var8.setStorageContents(var9);
            }

            return new StreakManager.WithdrawalResult(false, "Spree changed during withdrawal.", 0, var5.streak);
        } else {
            return new StreakManager.WithdrawalResult(true, "Withdrew " + var7 + " Spree.", var3, var11);
        }
    }

    public static void drop(SpreeCorePlugin var0, StreakManager var1, Player var2, int var3) {
        SpreeItemFix1851.dropNatural(var1, var2, var3);
    }
}
