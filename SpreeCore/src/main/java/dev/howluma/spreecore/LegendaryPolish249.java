package dev.howluma.spreecore;

import io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class LegendaryPolish249 {
    private static final Set<String> IDS = Set.of(
        "tundra",
        "butcherer",
        "stormbreaker",
        "aquafier",
        "darkheart",
        "hailstorm",
        "bloodsbane",
        "deadpoint",
        "faultline",
        "parallax",
        "crescendo",
        "flicker"
    );

    private LegendaryPolish249() {
    }

    public static boolean normalizeMeta(Object var0, String var1) {
        if (var0 instanceof ItemMeta var2 && var1 != null && IDS.contains(var1)) {
            boolean var3 = false;
            if (!var2.isUnbreakable()) {
                var2.setUnbreakable(true);
                var3 = true;
            }

            if (!var2.hasEnchantmentGlintOverride() || !Boolean.FALSE.equals(var2.getEnchantmentGlintOverride())) {
                var2.setEnchantmentGlintOverride(Boolean.FALSE);
                var3 = true;
            }

            if (var2.hasEnchant(Enchantment.UNBREAKING)) {
                var3 |= var2.removeEnchant(Enchantment.UNBREAKING);
            }

            if (var2.hasEnchant(Enchantment.MENDING)) {
                var3 |= var2.removeEnchant(Enchantment.MENDING);
            }

            try {
                ItemFlag var4 = ItemFlag.valueOf("HIDE_UNBREAKABLE");
                if (var2.hasItemFlag(var4)) {
                    var2.removeItemFlags(var4);
                    var3 = true;
                }
            } catch (IllegalArgumentException var5) {
            }

            if ("faultline".equals(var1) && var2.hasUseCooldown()) {
                var2.setUseCooldown(null);
                var3 = true;
            }

            return var3;
        } else {
            return false;
        }
    }

    public static boolean normalizeStack(Object var0, String var1) {
        if (var0 instanceof ItemStack var2 && var1 != null && IDS.contains(var1)) {
            ItemMeta var3 = var2.getItemMeta();
            return normalizeMeta(var3, var1) && var2.setItemMeta(var3);
        } else {
            return false;
        }
    }

    public static boolean faultline(ItemStack var0) {
        return LegendaryIdentity.canonical(var0, "faultline");
    }

    private static void clear(Player var0) {
        if (var0.getCooldown(Material.MACE) > 0) {
            var0.setCooldown(Material.MACE, 0);
        }
    }

    public static boolean bypassAttempt(Object var0) {
        if (var0 instanceof EntityAttemptSmashAttackEvent var1
            && var1.getEntity() instanceof Player var2
            && faultline(var1.getWeapon())) {
            clear(var2);
            return true;
        } else {
            return false;
        }
    }

    public static boolean overlayAllowed(Object var0) {
        if (var0 instanceof Player var1 && faultline(var1.getInventory().getItemInMainHand())) {
            clear(var1);
            return false;
        } else {
            return true;
        }
    }

    public static void clearIfHolding(Object var0) {
        overlayAllowed(var0);
    }

    public static void onHeld(Object var0) {
        if (var0 instanceof PlayerItemHeldEvent var1
            && !var1.isCancelled()
            && faultline(var1.getPlayer().getInventory().getItem(var1.getNewSlot()))) {
            clear(var1.getPlayer());
        }
    }
}
