package dev.howluma.spreecore;

import java.util.logging.Logger;

public final class LegendaryTune1854 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.Stormbreaker");
    private static boolean warned;

    private LegendaryTune1854() {
    }

    public static double stormDouble(double var0, String var2) {
        return "thunderclap-damage-hearts".equals(var2) ? Math.max(3.0, var0) : var0;
    }

    public static int stormInt(int var0, String var1) {
        return switch (var1) {
            case "tempest-strike-interval-ticks" -> 10;
            case "tempest-warning-ticks" -> 5;
            default -> var0;
        };
    }

    public static void staticStrike(Object var0) {
        if (var0 != null) {
            try {
                Object var1 = CrimsonThreadBridge.call(var0, "getWorld");
                Object var2 = CrimsonThreadBridge.call(var0, "getLocation");
                CrimsonThreadBridge.call(var1, "strikeLightningEffect", var2);
                CrimsonThreadBridge.sound(var0, "minecraft:entity.lightning_bolt.thunder", 0.5F, 1.55F);
            } catch (Throwable var3) {
                if (!warned) {
                    warned = true;
                    LOG.warning("[Stormbreaker] Static Momentum lightning visual failed: " + var3);
                }
            }
        }
    }
}
