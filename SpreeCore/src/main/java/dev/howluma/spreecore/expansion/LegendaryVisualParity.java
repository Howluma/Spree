package dev.howluma.spreecore.expansion;

import dev.howluma.spreecore.LegendaryRework242;
import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;

public final class LegendaryVisualParity {
    private static final Map<String, LegendaryVisualParity.Hue> HUES = Map.of(
        "deadpoint",
        new LegendaryVisualParity.Hue("Deadpoint", 15758441, 6826553),
        "faultline",
        new LegendaryVisualParity.Hue("Faultline", 15049066, 7094065),
        "parallax",
        new LegendaryVisualParity.Hue("Parallax", 16110463, 8871980),
        "crescendo",
        new LegendaryVisualParity.Hue("Crescendo", 16103850, 9858660),
        "flicker",
        new LegendaryVisualParity.Hue("Flicker", 11857870, 3568728)
    );

    private LegendaryVisualParity() {
    }

    private static String id(Object var0) {
        if (var0 == null) {
            return "";
        } else if (var0 instanceof String var3) {
            return simplify(var3);
        } else {
            try {
                Field var1 = var0.getClass().getField("id");
                return simplify(String.valueOf(var1.get(var0)));
            } catch (Throwable var2) {
                return simplify(String.valueOf(var0));
            }
        }
    }

    private static String simplify(String var0) {
        return var0.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").replace(" ", "");
    }

    public static String gradientName(String var0) {
        return LegendaryRework242.gradient(var0);
    }

    public static String nameForType(String var0, String var1) {
        String var2 = gradientName(var1);
        return var2 == null ? var0 : var2;
    }

    public static void extendDropGlowColors(Map<String, String> var0, Map<String, String> var1) {
        Map<String, String> var2 = Map.of(
            "deadpoint", "RED", "faultline", "GOLD", "parallax", "YELLOW", "crescendo", "WHITE", "flicker", "GREEN"
        );

        for (Entry var4 : var2.entrySet()) {
            var0.put((String)var4.getKey(), (String)var4.getValue());
            var1.put(
                (String)var4.getKey(),
                "spree_l_" + ((String)var4.getKey()).substring(0, Math.min(5, ((String)var4.getKey()).length()))
            );
        }
    }

    public static String tooltipId(Object var0) {
        String var1 = id(var0);
        return HUES.containsKey(var1) ? var1 : null;
    }

    private record Hue(String name, int highlight, int shadow) {
    }
}
