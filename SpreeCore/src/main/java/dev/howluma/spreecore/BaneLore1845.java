package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BaneLore1845 {
    private static final String PATH = "legendary.weapons.bloodsbane.";

    private BaneLore1845() {
    }

    private static String shade(String var0) {
        return var0.replace('&', '§');
    }

    private static void line(List<String> var0, String var1) {
        var0.add(shade(var1));
    }

    private static Object getConfig(Object var0) {
        if (var0 == null) {
            return null;
        }

        try {
            try {
                Field var1 = var0.getClass().getDeclaredField("plugin");
                var1.setAccessible(true);
                Object var2 = var1.get(var0);
                if (var2 != null) {
                    var0 = var2;
                }
            } catch (NoSuchFieldException var3) {
            }

            Method var5 = var0.getClass().getMethod("getConfig");
            return SpreeReflectionFix.invoke(var5, var0, new Object[0]);
        } catch (Throwable var4) {
            return null;
        }
    }

    private static int intCfg(Object var0, String var1, int var2) {
        if (var0 == null) {
            return var2;
        }

        try {
            Method var3 = var0.getClass().getMethod("getInt", String.class, int.class);
            return ((Number)SpreeReflectionFix.invoke(var3, var0, new Object[]{"legendary.weapons.bloodsbane." + var1, var2}))
                .intValue();
        } catch (Throwable var4) {
            return var2;
        }
    }

    private static double doubleCfg(Object var0, String var1, double var2) {
        if (var0 == null) {
            return var2;
        }

        try {
            Method var4 = var0.getClass().getMethod("getDouble", String.class, double.class);
            return ((Number)SpreeReflectionFix.invoke(var4, var0, new Object[]{"legendary.weapons.bloodsbane." + var1, var2}))
                .doubleValue();
        } catch (Throwable var5) {
            return var2;
        }
    }

    private static String number(double var0) {
        return Math.abs(var0 - Math.rint(var0)) < 1.0E-7
            ? Long.toString(Math.round(var0))
            : String.format(Locale.ROOT, "%.1f", var0);
    }

    private static String name(Object var0) {
        if (var0 == null) {
            return "";
        }

        try {
            Field var1 = var0.getClass().getField("id");
            return String.valueOf(var1.get(var0)).toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        } catch (Throwable var2) {
            return String.valueOf(var0).toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        }
    }

    private static void locked(List<String> var0, int var1) {
        line(var0, "&8Unlocks at &d" + var1 + " &8Spree");
    }

    public static List<String> lore(Object var0, int var1, Object var2, boolean var3) {
        String var4 = name(var0);
        if (!var4.equals("bloodsbane") && !var4.equals("blood's bane")) {
            return null;
        }

        Object var5 = getConfig(var2);
        int var6 = Math.max(0, var1);
        int var7 = intCfg(var5, "combo-reset-seconds", 7);
        int var8 = intCfg(var5, "combo-max-stacks", 10);
        double var9 = doubleCfg(var5, "combo-per-hit", 0.04) * 100.0;
        int var11 = intCfg(var5, "crimson-thread-unlock", 5);
        int var12 = intCfg(var5, "crimson-thread-duration-seconds", 7);
        int var13 = intCfg(var5, "crimson-thread-cooldown-seconds", 45);
        int var14 = intCfg(var5, "relentless-unlock", 10);
        double var15 = 20.0;
        byte var17 = 3;
        int var18 = intCfg(var5, "relentless-combo-window-seconds", 10);
        int var19 = intCfg(var5, "bloodstorm-unlock", 15);
        int var20 = intCfg(var5, "bloodstorm-duration-seconds", 8);
        int var21 = intCfg(var5, "bloodstorm-cooldown-seconds", 75);
        int var22 = intCfg(var5, "bloodstorm-max-echoes", 5);
        double var23 = doubleCfg(var5, "bloodstorm-echo-fraction", 0.25) * 100.0;
        ArrayList var25 = new ArrayList();
        line(var25, "&8&lLEGENDARY &8| &7Ability Progression");
        line(var25, "&8&m----------------------------");
        line(var25, "");
        line(var25, "&d&lBLOODLUST &8| &7Passive");
        line(var25, "&7Consecutive hits: &d+" + number(var9) + "% &7damage per stack");
        line(var25, "&7Max: &d" + var8 + " stacks &8(&d+" + number(var9 * var8) + "%&8)");
        line(var25, "&7Combo resets after &f" + var7 + "s &7or changing targets");
        line(var25, "");
        line(var25, "&d&lCRIMSON THREAD &8| &fOffhand");
        if (var6 >= var11) {
            line(var25, "&7Look at an enemy and press F to mark");
            line(var25, "&7Mark lasts &d" + var12 + "s&7; Offhand again to dash");
            line(var25, "&7No range limit &8| &7Cooldown: &f" + var13 + "s");
            line(var25, "&8Velocity dash stops at terrain; no teleport");
        } else {
            locked(var25, var11);
        }

        line(var25, "");
        line(var25, "&d&lRELENTLESS &8| &7Passive");
        if (var6 >= var14) {
            line(var25, "&7Reach &d" + var17 + " combo hits &7for &d+" + number(var15) + "% &7speed");
            line(var25, "&7Movement attribute boost while combo lasts");
            line(var25, "&7Combo window extends to &f" + var18 + " seconds");
        } else {
            locked(var25, var14);
        }

        line(var25, "");
        line(var25, "&d&lBLOODSTORM &8| &fSneak + Offhand");
        if (var6 >= var19) {
            line(var25, "&7Empowered for &d" + var20 + "s&7; hits leave echoes");
            line(var25, "&7Up to &d" + var22 + " &7echoes at &d" + number(var23) + "% &7hit damage");
            line(var25, "&7Cooldown: &f" + var21 + "s");
        } else {
            locked(var25, var19);
        }

        if (var3) {
            line(var25, "");
            line(var25, "&8Test Copy");
        }

        return var25;
    }
}
