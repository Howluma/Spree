package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.LegendaryVisualParity;
import java.util.Locale;

public final class LegendaryFrameStyles {
    private LegendaryFrameStyles() {
    }

    public static String idFor(Object var0) {
        String var10000 = LegendaryVisualParity.tooltipId(var0);
        if (var10000 != null) {
            return var10000;
        }

        if (var0 == null) {
            return "legendary";
        }

        String var1 = String.valueOf(var0).toLowerCase(Locale.ROOT);
        switch (var1) {
            case "tundra":
            case "butcherer":
            case "stormbreaker":
            case "aquafier":
            case "darkheart":
            case "hailstorm":
            case "bloodsbane":
                return var1;
            default:
                return "legendary";
        }
    }

    public static String keyFor(Object var0) {
        return "howluma:" + idFor(var0);
    }
}
