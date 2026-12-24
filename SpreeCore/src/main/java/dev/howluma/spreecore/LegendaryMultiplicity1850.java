package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;

public final class LegendaryMultiplicity1850 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.LegendaryMultiplicity");
    private static final Set<String> WARNED = new HashSet<>();

    private LegendaryMultiplicity1850() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.warning("[LegendaryMultiplicity] " + var0 + ": " + var1);
        }
    }

    private static Object field(Object var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    public static boolean isForgeBusy(Object var0) {
        if (var0 == null) {
            return true;
        }

        try {
            long var1 = ((Number)field(var0, "endsAt")).longValue();
            boolean var3 = Boolean.TRUE.equals(field(var0, "pending"));
            return var1 > 0L || var3;
        } catch (Throwable var4) {
            warn("forge busy check", var4);
            return true;
        }
    }

    public static boolean allowBane(Object var0, Object var1, Object var2) {
        if (var0 != null && var1 != null && var2 != null) {
            try {
                Object var3 = CrimsonThreadBridge.call(var0, "type", var2);
                return "BLOODSBANE".equals(String.valueOf(var3));
            } catch (Throwable var4) {
                warn("Blood's Bane item recognition", var4);
                return false;
            }
        } else {
            return false;
        }
    }

    public static boolean blockedStorage(Object var0, Object var1) {
        if (var0 != null && var1 != null) {
            try {
                Object var2 = CrimsonThreadBridge.call(var0, "type", var1);
                if (var2 == null) {
                    return false;
                }

                if (!Boolean.TRUE.equals(CrimsonThreadBridge.call(var2, "forgeable"))) {
                    return false;
                }

                Object var3 = field(var0, "plugin");
                Object var4 = CrimsonThreadBridge.call(var3, "getConfig");
                return Boolean.TRUE.equals(CrimsonThreadBridge.call(var4, "getBoolean", "legendary.prevent-storage", true));
            } catch (Throwable var5) {
                warn("general storage rule", var5);
                return false;
            }
        } else {
            return false;
        }
    }
}
