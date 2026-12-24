package dev.howluma.spreecore;

import java.util.Collection;
import java.util.Set;

final class AftershockMace {
    private static Object key;
    private static Object type;
    private static Object enchantment;

    private static Object key() {
        if (key == null) {
            key = SeasonMechanics.key("aftershock_wind_burst");
        }

        return key;
    }

    private static Object type() {
        if (type == null) {
            type = SeasonMechanics.ptype("STRING");
        }

        return type;
    }

    private static Object enchantment() {
        if (enchantment == null) {
            try {
                enchantment = Season3.constant("org.bukkit.enchantments.Enchantment", "WIND_BURST");
            } catch (RuntimeException var2) {
                Object var1 = Season3.stat("org.bukkit.NamespacedKey", "minecraft", "wind_burst");
                enchantment = Season3.stat("org.bukkit.enchantments.Enchantment", "getByKey", var1);
            }

            if (enchantment == null) {
                throw new IllegalStateException("Wind Burst enchantment missing");
            }
        }

        return enchantment;
    }

    private static boolean mace(Object var0) {
        return var0 != null && "MACE".equals(Season3.material(var0));
    }

    private static boolean marked(Object var0) {
        return Season3.maybe(var0, "get", key(), type()) != null;
    }

    private static int level(Object var0) {
        return Season3.integer(Season3.call(var0, "getEnchantLevel", enchantment()));
    }

    private static boolean eligible(Object var0) {
        return SeasonMechanics.combatPlayer(var0) && Season3.has(var0, "aftershock");
    }

    static boolean normalize(Object var0) {
        try {
            if (!mace(var0)) {
                return false;
            }

            Object var1 = Season3.call(var0, "getItemMeta");
            Object var2 = Season3.call(var1, "getPersistentDataContainer");
            if (!marked(var2)) {
                return false;
            }

            if (level(var1) == 1) {
                Season3.call(var1, "removeEnchant", enchantment());
            }

            Season3.call(var2, "remove", key());
            return Season3.yes(Season3.call(var0, "setItemMeta", var1));
        } catch (RuntimeException | LinkageError var3) {
            Season3.warn("Aftershock enchant cleanup", var3);
            return false;
        }
    }

    private static boolean project(Object var0, boolean var1) {
        if (!mace(var0)) {
            return false;
        }

        if (!var1) {
            return normalize(var0);
        }

        Object var2 = Season3.call(var0, "getItemMeta");
        Object var3 = Season3.call(var2, "getPersistentDataContainer");
        int var4 = level(var2);
        if (var4 > 0) {
            if (var4 > 1 && marked(var3)) {
                Season3.call(var3, "remove", key());
                return Season3.yes(Season3.call(var0, "setItemMeta", var2));
            } else {
                return false;
            }
        } else {
            if (!Season3.yes(Season3.call(var2, "addEnchant", enchantment(), 1, true))) {
                return false;
            }

            Season3.call(var3, "set", key(), type(), "1");
            return Season3.yes(Season3.call(var0, "setItemMeta", var2));
        }
    }

    static void sync(Object var0) {
        Season3.guard("Aftershock held mace", () -> {
            if (Season3.player(var0)) {
                Object var1 = SeasonMechanics.inventory(var0);
                Object var2 = Season3.call(var1, "getItemInMainHand");
                if (mace(var2) && project(var2, eligible(var0))) {
                    Season3.call(var1, "setItemInMainHand", var2);
                }

                Object var3 = Season3.call(var1, "getItemInOffHand");
                if (normalize(var3)) {
                    Season3.call(var1, "setItemInOffHand", var3);
                }
            }
        });
    }

    private static void slot(Object var0, int var1, boolean var2) {
        if (var1 >= 0 && var1 <= 40) {
            Object var3 = Season3.call(var0, "getItem", var1);
            if (mace(var3) && project(var3, var2)) {
                Season3.call(var0, "setItem", var1, var3);
            }
        }
    }

    private static void held(Object var0) {
        Object var1 = Season3.call(var0, "getPlayer");
        Object var2 = SeasonMechanics.inventory(var1);
        slot(var2, Season3.integer(Season3.call(var0, "getPreviousSlot")), false);
        slot(var2, Season3.integer(Season3.call(var0, "getNewSlot")), eligible(var1));
    }

    private static void swap(Object var0) {
        Object var1 = Season3.call(var0, "getPlayer");
        Object var2 = Season3.call(var0, "getMainHandItem");
        Object var3 = Season3.call(var0, "getOffHandItem");
        if (project(var2, eligible(var1))) {
            Season3.call(var0, "setMainHandItem", var2);
        }

        if (normalize(var3)) {
            Season3.call(var0, "setOffHandItem", var3);
        }
    }

    private static void click(Object var0) {
        Object var1 = Season3.call(var0, "getCurrentItem");
        if (normalize(var1)) {
            Season3.call(var0, "setCurrentItem", var1);
        }

        Object var2 = Season3.call(var0, "getCursor");
        if (normalize(var2)) {
            Season3.call(var0, "setCursor", var2);
        }

        Object var3 = Season3.call(var0, "getWhoClicked");
        if (Season3.player(var3)) {
            String var4 = Season3.str(Season3.call(var0, "getClick"));
            Object var5 = SeasonMechanics.inventory(var3);
            if ("NUMBER_KEY".equals(var4)) {
                slot(var5, Season3.integer(Season3.call(var0, "getHotbarButton")), false);
            } else if ("SWAP_OFFHAND".equals(var4)) {
                slot(var5, 40, false);
            }
        }
    }

    private static void drag(Object var0) {
        Object var1 = Season3.call(var0, "getWhoClicked");
        if (Season3.player(var1)) {
            Season3.next(() -> SeasonMechanics.normalizeStale(var1));
        }
    }

    private static void death(Object var0) {
        Object var1 = Season3.call(var0, "getDrops");
        if (var1 instanceof Collection) {
            for (Object var4 : (Collection)var1) {
                normalize(var4);
            }
        }
    }

    private static void pickup(Object var0) {
        Object var1 = Season3.call(var0, "getItem");
        Object var2 = Season3.call(var1, "getItemStack");
        if (normalize(var2)) {
            Season3.call(var1, "setItemStack", var2);
        }
    }

    private static void gamemode(Object var0) {
        String var1 = Season3.str(Season3.call(var0, "getNewGameMode"));
        if (!Set.of("SURVIVAL", "ADVENTURE").contains(var1)) {
            Object var2 = Season3.call(var0, "getPlayer");
            Object var3 = SeasonMechanics.inventory(var2);
            Object[] var4 = (Object[])Season3.call(var3, "getContents");

            for (int var5 = 0; var5 < var4.length; var5++) {
                if (normalize(var4[var5])) {
                    Season3.call(var3, "setItem", var5, var4[var5]);
                }
            }
        }
    }

    static void install() {
        Season3.reg("player.PlayerItemHeldEvent", "MONITOR", true, AftershockMace::held);
        Season3.reg("player.PlayerSwapHandItemsEvent", "MONITOR", true, AftershockMace::swap);
        Season3.reg("inventory.InventoryClickEvent", "LOWEST", true, AftershockMace::click);
        Season3.reg("entity.PlayerDeathEvent", "LOWEST", false, AftershockMace::death);
        Season3.reg("entity.EntityPickupItemEvent", "LOWEST", true, AftershockMace::pickup);
        Season3.reg("player.PlayerGameModeChangeEvent", "MONITOR", true, AftershockMace::gamemode);
    }
}
