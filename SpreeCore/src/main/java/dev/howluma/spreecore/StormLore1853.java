package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

public final class StormLore1853 {
    private static final String ROOT = "legendary.weapons.stormbreaker.";

    private StormLore1853() {
    }

    private static boolean isStorm(Object var0) {
        if (var0 == null) {
            return false;
        }

        try {
            Field var1 = var0.getClass().getField("id");
            Object var2 = var1.get(var0);
            return "stormbreaker".equals(normal(String.valueOf(var2)));
        } catch (ReflectiveOperationException var3) {
            return "stormbreaker".equals(normal(String.valueOf(var0)));
        }
    }

    private static String normal(String var0) {
        return var0.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").replace(" ", "");
    }

    private static Object config(Object var0) {
        if (var0 == null) {
            return null;
        }

        try {
            return var0.getClass().getMethod("getConfig").invoke(var0);
        } catch (ReflectiveOperationException var2) {
            return var0;
        }
    }

    private static int integer(Object var0, String var1, int var2) {
        int var10000;
        try {
            var10000 = var0.getClass()
                    .getMethod("getInt", String.class, int.class)
                    .invoke(var0, "legendary.weapons.stormbreaker." + var1, var2) instanceof Number var4
                ? Math.max(0, var4.intValue())
                : var2;
        } catch (Throwable var5) {
            return LegendaryTune1854.stormInt(var2, var1);
        }

        return LegendaryTune1854.stormInt(var10000, var1);
    }

    private static double decimal(Object var0, String var1, double var2) {
        double var9;
        try {
            double var5 = var0.getClass()
                    .getMethod("getDouble", String.class, double.class)
                    .invoke(var0, "legendary.weapons.stormbreaker." + var1, var2) instanceof Number var7
                ? var7.doubleValue()
                : var2;
            var9 = Double.isFinite(var5) && var5 >= 0.0 ? var5 : var2;
        } catch (Throwable var8) {
            return LegendaryTune1854.stormDouble(var2, var1);
        }

        return LegendaryTune1854.stormDouble(var9, var1);
    }

    private static String fmt(double var0) {
        return BigDecimal.valueOf(var0).stripTrailingZeros().toPlainString();
    }

    private static void line(List<String> var0, String var1) {
        var0.add(LegendaryNamePalette.loreLine(var1));
    }

    private static void locked(List<String> var0, int var1) {
        line(var0, "&8Locked until Spree &e" + var1);
    }

    private static List<String> generate(Object var0, int var1) {
        return LegendaryLore1866.storm(var0, var1);
    }

    public static List<String> forItem(Object var0, int var1, Object var2) {
        return isStorm(var0) ? generate(config(var2), var1) : null;
    }

    public static List<String> createdLore(Object var0, Object var1, boolean var2) {
        return LegendaryLore1866.createdStorm(var0, var1, var2);
    }
}
