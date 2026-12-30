package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.LegendaryVisualParity;
import java.util.Locale;

public final class LegendaryNamePalette {
    private LegendaryNamePalette() {
    }

    private static LegendaryNamePalette.Tone tone(String var0) {
        if (var0 == null) {
            return null;
        }

        return switch (var0.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "")) {
            case "tundra" -> new LegendaryNamePalette.Tone("tundra", "Tundra Tanto", 12972282, 5288398);
            case "butcherer", "bloodbutcher" -> new LegendaryNamePalette.Tone("butcherer", "Blood Butcher", 16745117, 13056860);
            case "stormbreaker" -> new LegendaryNamePalette.Tone("stormbreaker", "Stormbreaker", 16769953, 14853199);
            case "aquafier" -> new LegendaryNamePalette.Tone("aquafier", "Aquafier", 9233879, 3651498);
            case "darkheart" -> new LegendaryNamePalette.Tone("darkheart", "Darkheart", 11978470, 7375024);
            case "hailstorm" -> new LegendaryNamePalette.Tone("hailstorm", "Hailstorm", 9487359, 3633086);
            case "bloodsbane", "bloodsbanelegacy" -> new LegendaryNamePalette.Tone(
                "bloodsbane", "Blood's Bane", 14857432, 10380442
            );
            default -> null;
        };
    }

    public static String nameForId(String var0) {
        String var10000 = LegendaryVisualParity.gradientName(var0);
        if (var10000 != null) {
            return LegendaryVisualParity.nameForType(var10000, var0);
        }

        LegendaryNamePalette.Tone var1 = tone(var0);
        if (var1 == null) {
            return LegendaryVisualParity.nameForType(var0 == null ? "" : var0, var0);
        }

        StringBuilder var2 = new StringBuilder();
        String var3 = var1.title;
        int var4 = (int)var3.chars().filter(var0x -> var0x != 32).count();
        int var5 = 0;

        for (int var6 = 0; var6 < var3.length(); var6++) {
            char var7 = var3.charAt(var6);
            if (var7 == ' ') {
                var2.append(' ');
            } else {
                double var8 = var4 < 2 ? 0.0 : (double)(var5++) / (var4 - 1);
                var2.append(hex(blend(var1.light, var1.dark, var8))).append("§l").append(var7);
            }
        }

        return LegendaryVisualParity.nameForType(var2.toString(), var0);
    }

    public static String boldName(Object var0) {
        return var0 == null ? "" : nameForId(String.valueOf(var0));
    }

    public static String loreLine(String var0) {
        if (var0 == null) {
            return "";
        } else {
            String var1 = var0.replace('&', '§');
            if (var1.contains("LEGENDARY") && var1.contains("Blood's Bane")) {
                return hex(13207219) + "§lLEGENDARY §8| " + nameForId("bloodsbane");
            } else if (var1.contains("LEGENDARY") && var1.contains("Stormbreaker")) {
                return hex(15840602) + "§lLEGENDARY §8| " + nameForId("stormbreaker");
            } else if (!var1.startsWith("§c§l")
                || !var1.contains("BLOODLUST")
                    && !var1.contains("CRIMSON THREAD")
                    && !var1.contains("RELENTLESS")
                    && !var1.contains("BLOODSTORM")) {
                return !var1.startsWith("§b§l")
                        || !var1.contains("STATIC MOMENTUM")
                            && !var1.contains("THUNDERCLAP")
                            && !var1.contains("STORMBRAND")
                            && !var1.contains("TEMPEST")
                    ? var1
                    : hex(15840602) + "§l" + var1.substring(4);
            } else {
                return hex(13207219) + "§l" + var1.substring(4);
            }
        }
    }

    private static int blend(int var0, int var1, double var2) {
        int var4 = (int)Math.round((var0 >> 16 & 0xFF) * (1.0 - var2) + (var1 >> 16 & 0xFF) * var2);
        int var5 = (int)Math.round((var0 >> 8 & 0xFF) * (1.0 - var2) + (var1 >> 8 & 0xFF) * var2);
        int var6 = (int)Math.round((var0 & 0xFF) * (1.0 - var2) + (var1 & 0xFF) * var2);
        return var4 << 16 | var5 << 8 | var6;
    }

    private static String hex(int var0) {
        String var1 = String.format(Locale.ROOT, "%06x", var0);
        StringBuilder var2 = new StringBuilder("§x");

        for (int var3 = 0; var3 < 6; var3++) {
            var2.append('§').append(var1.charAt(var3));
        }

        return var2.toString();
    }

    private record Tone(String id, String title, int light, int dark) {
    }
}
