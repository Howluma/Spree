package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.UnifiedLegendaryLore;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class LegendaryLore1841 {
    private LegendaryLore1841() {
    }

    private static String c(String var0) {
        return LegendaryNamePalette.loreLine(var0);
    }

    private static String fmt(double var0) {
        return var0 == Math.rint(var0) ? Long.toString((long)var0) : String.format(Locale.ROOT, "%.1f", var0);
    }

    private static String typeId(Object var0) {
        if (var0 == null) {
            return "";
        }

        try {
            Field var1 = var0.getClass().getField("id");
            var1.setAccessible(true);
            return String.valueOf(var1.get(var0)).toLowerCase(Locale.ROOT);
        } catch (ReflectiveOperationException var2) {
            return String.valueOf(var0).toLowerCase(Locale.ROOT).replace("_", "");
        }
    }

    private static Object config(Object var0) {
        try {
            if (var0 == null) {
                Class var1 = Class.forName("org.bukkit.Bukkit");
                Object var2 = var1.getMethod("getPluginManager").invoke(null);
                var0 = invoke(var2, "getPlugin", "SpreeCore");
            }

            return var0 == null ? null : invoke(var0, "getConfig");
        } catch (ReflectiveOperationException | RuntimeException var3) {
            return null;
        }
    }

    private static Object invoke(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (var0 == null) {
            throw new IllegalArgumentException("null receiver");
        }

        for (Method var6 : MethodCache.named(var0.getClass(), var1)) {
            if (var6.getName().equals(var1) && var6.getParameterCount() == var2.length) {
                Class[] var7 = var6.getParameterTypes();
                boolean var8 = true;

                for (int var9 = 0; var9 < var2.length; var9++) {
                    if (var2[var9] == null) {
                        if (var7[var9].isPrimitive()) {
                            var8 = false;
                            break;
                        }
                    } else if (var7[var9].isPrimitive()) {
                        if ((var7[var9] != int.class || !(var2[var9] instanceof Integer))
                            && (var7[var9] != double.class || !(var2[var9] instanceof Double))
                            && (var7[var9] != long.class || !(var2[var9] instanceof Long))
                            && (var7[var9] != boolean.class || !(var2[var9] instanceof Boolean))
                            && (var7[var9] != float.class || !(var2[var9] instanceof Float))) {
                            var8 = false;
                            break;
                        }
                    } else if (!var7[var9].isInstance(var2[var9])) {
                        var8 = false;
                        break;
                    }
                }

                if (var8) {
                    return SpreeReflectionFix.invoke(var6, var0, var2);
                }
            }
        }

        throw new NoSuchMethodException(var0.getClass().getName() + "." + var1);
    }

    private static int integer(Object var0, String var1, String var2, int var3) {
        try {
            return var0 == null ? var3 : ((Number)invoke(var0, "getInt", var1 + var2, var3)).intValue();
        } catch (Throwable var5) {
            return var3;
        }
    }

    private static double decimal(Object var0, String var1, String var2, double var3) {
        try {
            double var5 = var0 == null ? var3 : ((Number)invoke(var0, "getDouble", var1 + var2, var3)).doubleValue();
            return Double.isFinite(var5) ? var5 : var3;
        } catch (Throwable var7) {
            return var3;
        }
    }

    private static void add(List<String> var0, String... var1) {
        for (String var5 : var1) {
            var0.add(c(var5));
        }
    }

    private static String ratioPercent(double var0) {
        return fmt(var0 * 100.0) + "%";
    }

    private static List<String> forItemLegacy(Object var0, int var1, Object var2) {
        return byId(typeId(var0), config(var2), false);
    }

    public static List<String> replaceMigratedLore(List<String> var0, Object var1, int var2, Object var3) {
        return UnifiedLegendaryLore.renderOrOriginal(var0, var1, var2, false, var3);
    }

    private static List<String> replaceCreatedLoreLegacy(List<String> var0, Object var1, Object var2, boolean var3) {
        Object var4 = null;

        try {
            Field var5 = var1.getClass().getDeclaredField("plugin");
            var5.setAccessible(true);
            var4 = var5.get(var1);
        } catch (ReflectiveOperationException | RuntimeException var6) {
        }

        List var7 = byId(typeId(var2), config(var4), var3);
        return var7 == null ? var0 : var7;
    }

    private static List<String> byId(String var0, Object var1, boolean var2) {
        return switch (var0) {
            case "bloodsbane", "bloods_bane", "blood's bane" -> bane(var1, var2);
            case "stormbreaker", "storm_breaker" -> storm(var1, var2);
            default -> null;
        };
    }

    private static List<String> bane(Object var0, boolean var1) {
        String var2 = "legendary.weapons.bloodsbane.";
        double var3 = decimal(var0, var2, "combo-per-hit", 0.04);
        int var5 = integer(var0, var2, "combo-max-stacks", 10);
        int var6 = integer(var0, var2, "combo-reset-seconds", 7);
        int var7 = integer(var0, var2, "crimson-thread-unlock", 5);
        int var8 = integer(var0, var2, "crimson-thread-duration-seconds", 7);
        double var9 = decimal(var0, var2, "crimson-thread-dash-range-blocks", 6.0);
        int var11 = integer(var0, var2, "crimson-thread-cooldown-seconds", 45);
        int var12 = integer(var0, var2, "relentless-unlock", 10);
        double var13 = decimal(var0, var2, "relentless-speed-percent", 10.0);
        byte var15 = 5;
        int var16 = integer(var0, var2, "relentless-combo-window-seconds", 10);
        int var17 = integer(var0, var2, "bloodstorm-unlock", 15);
        int var18 = integer(var0, var2, "bloodstorm-duration-seconds", 8);
        int var19 = integer(var0, var2, "bloodstorm-max-echoes", 5);
        double var20 = decimal(var0, var2, "bloodstorm-echo-fraction", 0.25);
        int var22 = integer(var0, var2, "bloodstorm-cooldown-seconds", 75);
        ArrayList var23 = new ArrayList();
        add(
            var23,
            "&c&lLEGENDARY &8| &fBlood's Bane",
            "&8&m----------------------------",
            "",
            "&c&lBLOODLUST &8| &7Passive &8[0]",
            "&7Combo hits: &c+" + ratioPercent(var3) + " &7damage each,",
            "&7up to &c" + ratioPercent(var3 * var5) + "&7. Resets after &f" + var6 + "s&7.",
            "",
            "&c&lCRIMSON THREAD &8| &fF &8[" + var7 + "]",
            "&7Next hit marks for &c" + var8 + "s&7; F again to dash.",
            "&7Range &f" + fmt(var9) + " blocks &8| &7Cooldown &f" + var11 + "s",
            "",
            "&c&lRELENTLESS &8| &7Passive &8[" + var12 + "]",
            "&7At &f" + var15 + " combo hits&7: &c+" + fmt(var13) + "% &7move speed.",
            "&7Combo window becomes &f" + var16 + "s&7.",
            "",
            "&c&lBLOODSTORM &8| &fSneak + F &8[" + var17 + "]",
            "&7For &f" + var18 + "s&7, hits trigger up to &c" + var19 + " &7echoes.",
            "&7Each echo: &c" + ratioPercent(var20) + " &7hit damage.",
            "&7Cooldown &f" + var22 + "s"
        );
        if (var1) {
            add(var23, "", "&8Test Copy");
        }

        return var23;
    }

    private static List<String> storm(Object var0, boolean var1) {
        String var2 = "legendary.weapons.stormbreaker.";
        double var3 = decimal(var0, var2, "static-momentum-distance-blocks", 10.0);
        double var5 = decimal(var0, var2, "static-momentum-bonus-damage", 3.0);
        int var7 = integer(var0, var2, "static-momentum-charge-expiry-seconds", 8);
        int var8 = integer(var0, var2, "static-momentum-cooldown-seconds", 4);
        int var9 = integer(var0, var2, "thunderclap-unlock", 5);
        double var10 = decimal(var0, var2, "thunderclap-radius-blocks", 4.0);
        double var12 = decimal(var0, var2, "thunderclap-damage-hearts", 2.0);
        int var14 = integer(var0, var2, "thunderclap-cooldown-seconds", 35);
        int var15 = integer(var0, var2, "stormbrand-unlock", 10);
        int var16 = integer(var0, var2, "stormbrand-duration-seconds", 5);
        double var17 = decimal(var0, var2, "stormbrand-damage-hearts", 1.0);
        int var19 = integer(var0, var2, "tempest-unlock", 15);
        int var20 = integer(var0, var2, "tempest-duration-seconds", 8);
        double var21 = decimal(var0, var2, "tempest-radius-blocks", 7.0);
        double var23 = decimal(var0, var2, "tempest-strike-damage-hearts", 1.0);
        int var25 = integer(var0, var2, "tempest-strike-interval-ticks", 40);
        int var26 = integer(var0, var2, "tempest-cooldown-seconds", 75);
        ArrayList var27 = new ArrayList();
        add(
            var27,
            "&b&lLEGENDARY &8| &fStormbreaker",
            "&8&m----------------------------",
            "",
            "&b&lSTATIC MOMENTUM &8| &7Passive &8[0]",
            "&7Sprint &f" + fmt(var3) + " blocks &7to charge a hit.",
            "&7+&b" + fmt(var5) + " attack damage &7(before armor).",
            "&8" + var7 + "s charge  &8|  &7" + var8 + "s cooldown",
            "",
            "&b&lTHUNDERCLAP &8| &fF &8[" + var9 + "]",
            "&7Shockwave: &f" + fmt(var10) + " blocks&7, &b" + fmt(var12) + " hearts &7true damage.",
            "&7Knockback &8| &7Cooldown &f" + var14 + "s",
            "",
            "&b&lSTORMBRAND &8| &7Passive &8[" + var15 + "]",
            "&7Charged hits mark foes for &f" + var16 + "s&7.",
            "&7If they hit you, they take &b" + fmt(var17) + " heart &7true.",
            "",
            "&b&lTEMPEST &8| &fSneak + F &8[" + var19 + "]",
            "&7Storm for &f" + var20 + "s&7 within &f" + fmt(var21) + " blocks&7.",
            "&7Every &f" + fmt(var25 / 20.0) + "s&7: &b" + fmt(var23) + " heart &7true lightning.",
            "&7Cooldown &f" + var26 + "s"
        );
        if (var1) {
            add(var27, "", "&8Test Copy");
        }

        return var27;
    }

    public static List forItemOriginal1853(Object var0, int var1, Object var2) {
        return UnifiedLegendaryLore.render(var0, var1, false, var2);
    }

    public static List replaceCreatedLoreOriginal1853(List var0, Object var1, Object var2, boolean var3) {
        return UnifiedLegendaryLore.renderOrOriginal(var0, var2, 0, var3, var1);
    }

    public static List replaceCreatedLore(List var0, Object var1, Object var2, boolean var3) {
        return UnifiedLegendaryLore.renderOrOriginal(var0, var2, 0, var3, var1);
    }

    public static List forItem(Object var0, int var1, Object var2) {
        return UnifiedLegendaryLore.render(var0, var1, false, var2);
    }
}
