package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.UUID;
import java.util.logging.Logger;

public final class BaneEligibility1846 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.BaneEligibility");
    private static boolean warned;

    private BaneEligibility1846() {
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static Object field(Object var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    private static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    private static boolean online(Object var0) {
        try {
            return yes(call(var0, "isOnline")) && !yes(call(var0, "isDead"));
        } catch (Throwable var2) {
            return false;
        }
    }

    private static boolean sameWorld(Object var0, Object var1) {
        try {
            return call(var0, "getWorld").equals(call(var1, "getWorld"));
        } catch (Throwable var3) {
            return false;
        }
    }

    private static boolean different(Object var0, Object var1) {
        try {
            return !((UUID)call(var0, "getUniqueId")).equals((UUID)call(var1, "getUniqueId"));
        } catch (Throwable var3) {
            return false;
        }
    }

    private static void logOnce(String var0, Throwable var1) {
        if (!warned) {
            warned = true;
            LOG.warning("[BloodsBane] " + var0 + ": " + var1);
        }
    }

    public static boolean canUse(Object var0, Object var1, Object var2) {
        return LegendaryMultiplicity1850.allowBane(var0, var1, var2);
    }

    public static boolean confirmedHit(Object var0, Object var1, Object var2) {
        try {
            if (var0 != null && var1 != null && var0 != var1 && different(var0, var1) && sameWorld(var0, var1)) {
                if (yes(call(var2, "isCancelled")) || ((Number)call(var2, "getFinalDamage")).doubleValue() <= 0.0) {
                    return false;
                } else {
                    return "SPECTATOR".equals(String.valueOf(call(var1, "getGameMode"))) ? false : online(var0) && online(var1);
                }
            } else {
                return false;
            }
        } catch (Throwable var4) {
            logOnce("confirmed melee hit", var4);
            return false;
        }
    }

    public static boolean canPursue(Object var0, Object var1) {
        if (var0 == null || var1 == null || !online(var0) || !online(var1)) {
            return false;
        }

        if (different(var0, var1) && sameWorld(var0, var1)) {
            try {
                return !"SPECTATOR".equals(String.valueOf(call(var1, "getGameMode")));
            } catch (Throwable var3) {
                return false;
            }
        } else {
            return false;
        }
    }
}
