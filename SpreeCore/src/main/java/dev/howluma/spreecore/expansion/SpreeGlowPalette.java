package dev.howluma.spreecore.expansion;

import org.bukkit.configuration.file.FileConfiguration;

public final class SpreeGlowPalette {
    private static final String KEY = "display.streak-indicators.tier-colors.";
    private static final String[] BOLD = new String[]{"&7&l", "&a&l", "&e&l", "&6&l", "&c&l", "&d&l"};

    private SpreeGlowPalette() {
    }

    public static String color(String var0, int var1) {
        if (var1 < 0) {
            return "&c&l";
        } else {
            return var0 != null && !var0.isEmpty() ? var0 : BOLD[Math.min(5, var1 / 3)];
        }
    }

    public static boolean migrate(FileConfiguration var0) {
        String var1 = var0.getString("display.streak-indicators.tier-colors.5", null);
        String var2 = var0.getString("display.streak-indicators.tier-colors.10", null);
        if (var1 == null && var2 == null) {
            return false;
        }

        String var3 = var0.getString("display.streak-indicators.tier-colors.15", null);
        boolean var4 = false;

        for (int var5 = 3; var5 <= 12; var5 += 3) {
            if (var0.getString("display.streak-indicators.tier-colors." + var5, null) != null) {
                var4 = true;
            }
        }

        String[] var10 = new String[]{
            null,
            var1,
            var2,
            var3,
            var0.getString("display.streak-indicators.tier-colors.20", null),
            var0.getString("display.streak-indicators.tier-colors.25", null)
        };
        var0.set("display.streak-indicators.tier-colors.5", null);
        var0.set("display.streak-indicators.tier-colors.10", null);

        for (int var6 = 1; var6 <= 5; var6++) {
            String var7 = "display.streak-indicators.tier-colors." + 3 * var6;
            String var8 = var0.getString(var7, null);
            if (var8 == null || var6 == 5 && (!var4 || var8.equalsIgnoreCase("&6"))) {
                String var9 = var10[var6];
                var0.set(var7, var9 == null ? BOLD[var6].substring(0, 2) : var9);
            }
        }

        return true;
    }
}
