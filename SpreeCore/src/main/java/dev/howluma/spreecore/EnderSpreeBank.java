package dev.howluma.spreecore;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Location;

final class EnderSpreeBank {
    private static boolean direct(Object var0, Object var1) {
        return var1 != null
            && "HEART_OF_THE_SEA".equals(Season3.material(var1))
            && Season3.yes(Season3.call(var0, "bankDirect", var1));
    }

    private static boolean bundle(Object var0) {
        if (var0 == null) {
            return false;
        }

        String var1 = Season3.material(var0);
        return var1.equals("BUNDLE") || var1.endsWith("_BUNDLE");
    }

    private static boolean container(Object var0) {
        return var0 != null && (bundle(var0) || Season3.material(var0).endsWith("SHULKER_BOX"));
    }

    private static Object[] extract(Object var0, Object var1) {
        return (Object[])Season3.call(var0, "bankExtract", var1);
    }

    private static List<?> removed(Object[] var0) {
        return (List<?>)var0[1];
    }

    static boolean contains(Object var0, Object var1) {
        return direct(var0, var1) || container(var1) && !removed(extract(var0, var1)).isEmpty();
    }

    private static String type(Object var0) {
        return Season3.str(Season3.call(var0, "getType"));
    }

    static boolean allowed(Object var0) {
        return Set.of("ENDER_CHEST", "CRAFTING", "WORKBENCH", "CREATIVE").contains(type(var0));
    }

    private static void deny(Object var0, Object var1, Object var2) {
        Season3.call(var0, "bankDeny", var1, var2);
    }

    static void click(Object var0, Object var1) {
        if (!Season3.yes(Season3.maybe(var1, "isCancelled"))) {
            Object var2 = Season3.call(Season3.call(var1, "getView"), "getTopInventory");
            Object var3 = Season3.call(var1, "getWhoClicked");
            Object var4 = Season3.call(var1, "getCursor");
            Object var5 = Season3.call(var1, "getCurrentItem");
            int var6 = Season3.integer(Season3.call(var1, "getRawSlot"));
            boolean var7 = var6 >= 0 && var6 < Season3.integer(Season3.call(var2, "getSize"));
            boolean var8 = "ENDER_CHEST".equals(type(var2));
            boolean var9 = contains(var0, var4);
            boolean var10 = contains(var0, var5);
            if ((!var9 || !bundle(var5)) && (!var10 || !bundle(var4)) || var8 && var7) {
                if (!allowed(var2) && var6 >= 0) {
                    if (var7) {
                        Object var11 = Season3.call(var3, "getInventory");
                        int var12 = Season3.integer(Season3.call(var1, "getHotbarButton"));
                        boolean var13 = var12 >= 0 && var12 <= 8 && contains(var0, Season3.call(var11, "getItem", var12));
                        boolean var14 = "SWAP_OFFHAND".equals(Season3.str(Season3.call(var1, "getClick")))
                            && contains(var0, Season3.call(var11, "getItemInOffHand"));
                        if (var9 || var13 || var14) {
                            deny(var0, var1, var3);
                        }
                    } else if (Season3.yes(Season3.call(var1, "isShiftClick")) && var10) {
                        deny(var0, var1, var3);
                    }
                }
            } else {
                deny(var0, var1, var3);
            }
        }
    }

    static void blockPlace(Object var0, Object var1) {
        Object var2 = Season3.call(var1, "getItemInHand");
        if (container(var2) && contains(var0, var2)) {
            deny(var0, var1, Season3.call(var1, "getPlayer"));
        }
    }

    private static Object natural(Object var0, Object var1) {
        Location point = CustomItemProtection206.dropPoint((Location)Season3.call(var0, "getLocation"));
        return Season3.call(Season3.call(var0, "getWorld"), "dropItemNaturally", point, var1);
    }

    static List<?> scale(List<?> var0, int var1) {
        if (var1 > 1 && !var0.isEmpty()) {
            ArrayList var2 = new ArrayList();

            for (Object var4 : var0) {
                long var5 = (long)var1 * Season3.integer(Season3.call(var4, "getAmount"));
                int var7 = Math.max(1, Math.min(64, Season3.integer(Season3.call(var4, "getMaxStackSize"))));

                while (var5 > 0L) {
                    int var8 = (int)Math.min(var5, var7);
                    Object var9 = Season3.call(var4, "clone");
                    Season3.call(var9, "setAmount", var8);
                    var2.add(var9);
                    var5 -= var8;
                }
            }

            return var2;
        } else {
            return var0;
        }
    }

    private static long dropSlot(Object var0, Object var1, int var2, Object var3, Object var4, List<?> var5) {
        ArrayList var6 = new ArrayList();
        long var7 = 0L;
        Season3.call(var1, "setItem", var2, var4);

        try {
            for (Object var13 : var5) {
                Object var14 = natural(var0, var13);
                // Not isValid(): in a chunk that is still loading, a real drop is not valid yet.
                if (var14 == null || Season3.yes(Season3.maybe(var14, "isDead"))) {
                    throw new IllegalStateException("Spree item spawn was rejected");
                }

                var6.add(var14);
                var7 += Season3.integer(Season3.call(var13, "getAmount"));
            }

            return var7;
        } catch (RuntimeException | LinkageError var12) {
            for (Object var11 : var6) {
                Season3.maybe(var11, "remove");
            }

            Season3.call(var1, "setItem", var2, var3);
            Season3.warn("ender Spree drop rolled back", var12);
            return 0L;
        }
    }

    static void death(Object var0, Object var1) {
        Season3.guard(
            "ender chest Spree death drop",
            () -> {
                Object var2 = Season3.call(var1, "getEntity");
                Object var3 = Season3.call(var2, "getEnderChest");
                long var4 = 0L;

                for (int var6 = 0; var6 < Season3.integer(Season3.call(var3, "getSize")); var6++) {
                    Object var7 = Season3.call(var3, "getItem", var6);
                    if (var7 != null && Season3.yes(Season3.call(var0, "bankDirectAll", var7))) {
                        var4 += dropSlot(var2, var3, var6, var7, null, List.of(var7));
                    } else if (container(var7)) {
                        Object[] var8 = (Object[])Season3.call(var0, "bankExtractAll", var7);
                        List var9 = removed(var8);
                        if (!var9.isEmpty()) {
                            var4 += dropSlot(var2, var3, var6, var7, var8[0], var9);
                        }
                    }
                }

                if (var4 > 0L) {
                    Season3.msg(
                        var2,
                        "§c"
                            + var4
                            + " stored Spree item"
                            + (var4 == 1L ? "" : "s")
                            + " dropped from your ender chest on death."
                    );
                }
            }
        );
    }

    static void cursor(Object var0, Object var1) {
        Season3.guard("carried Spree bundle", () -> {
            Object var2 = Season3.call(var1, "getItemOnCursor");
            if (container(var2)) {
                Object[] var3 = extract(var0, var2);
                List var4 = removed(var3);
                if (!var4.isEmpty()) {
                    Season3.call(var1, "setItemOnCursor", var3[0]);
                    Object var5 = Array.newInstance(Season3.type("org.bukkit.inventory.ItemStack"), var4.size());

                    for (int var6 = 0; var6 < var4.size(); var6++) {
                        Array.set(var5, var6, var4.get(var6));
                    }

                    Object var11 = Season3.call(var1, "getInventory");
                    if (Season3.call(var11, "addItem", var5) instanceof Map var8) {
                        for (Object var10 : var8.values()) {
                            natural(var1, var10);
                        }
                    }
                }
            }
        });
    }

    static void capSigil(Object var0, Object var1) {
        Season3.guard("max Spree Fate Sigil reward", () -> {
            Object var2 = Season3.call(Season3.call(var0, "fate"), "item");
            Season3.call(var2, "setAmount", 1);
            natural(var1, var2);
        });
    }
}
