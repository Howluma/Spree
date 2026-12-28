package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class BaneRuntime1848 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.BaneRuntime");
    private static final Set<String> WARNED = new HashSet<>();

    private BaneRuntime1848() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[BloodsBane] " + var0, var1);
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    private static Object item(Object var0) throws ReflectiveOperationException {
        return call(call(var0, "getInventory"), "getItemInMainHand");
    }

    private static Object plugin(Object var0) throws ReflectiveOperationException {
        Field var1 = var0.getClass().getDeclaredField("plugin");
        var1.setAccessible(true);
        return var1.get(var0);
    }

    private static boolean enabled(Object var0) throws ReflectiveOperationException {
        return yes(call(call(plugin(var0), "getConfig"), "getBoolean", "legendary.enabled", true));
    }

    private static boolean isBane(Object var0, Object var1) throws ReflectiveOperationException {
        Object var2 = call(var0, "type", var1);
        return var2 != null && "BLOODSBANE".equals(String.valueOf(var2));
    }

    public static boolean isHeldBane(Object var0, Object var1) {
        try {
            return isBane(var0, item(var1));
        } catch (Throwable var3) {
            warn("item recognition", var3);
            return false;
        }
    }

    public static boolean isHeldUsable(Object var0, Object var1) {
        try {
            if (yes(call(var1, "isOnline")) && !yes(call(var1, "isDead"))) {
                Object var2 = item(var1);
                return isBane(var0, var2) && enabled(var0) && BaneEligibility1846.canUse(var0, var1, var2);
            } else {
                return false;
            }
        } catch (Throwable var3) {
            warn("ability check", var3);
            return false;
        }
    }

    public static boolean skipLegacyInteract(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            return isBane(var0, item(var2));
        } catch (Throwable var3) {
            warn("right-click interception", var3);
            return false;
        }
    }

    public static void onSwap(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            if (!isBane(var0, item(var2))) {
                return;
            }

            call(var1, "setCancelled", true);
            if (!isHeldUsable(var0, var2)) {
                CrimsonThreadBridge.action(var2, "&cBlood's Bane &8| &7Ability currently unavailable");
                return;
            }

            if (yes(call(var2, "isSneaking"))) {
                Method var3 = BloodsBaneTierBridge.class.getDeclaredMethod("onSwapLegacy", Object.class, Object.class);
                var3.setAccessible(true);

                try {
                    var3.invoke(null, var0, var1);
                } catch (InvocationTargetException var5) {
                    throw new ReflectiveOperationException(var5.getCause());
                }
            } else {
                CrimsonThreadBridge.onSwap(var0, var1);
            }
        } catch (Throwable var6) {
            warn("Offhand activation", var6);
        }
    }
}
