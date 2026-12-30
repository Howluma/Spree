package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LegendaryMenuParity1849 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.LegendaryParity");
    private static final Set<String> WARNED = new HashSet<>();

    private LegendaryMenuParity1849() {
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[LegendaryParity] " + var0, var1);
        }
    }

    private static boolean containsCopyLore(Object var0) throws ReflectiveOperationException {
        Object var1 = call(var0, "getLore");
        if (var1 instanceof Collection) {
            for (Object var4 : (Collection)var1) {
                if (var4 instanceof String var5
                    && var5.replaceAll("(?i)[\\u00a7&][0-9a-fk-orx]", "").toLowerCase(Locale.ROOT).contains("test copy")) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    public static boolean normalizeOne(Object var0, Object var1) {
        if (var1 == null) {
            return false;
        }

        try {
            Object var2 = call(var0, "type", var1);
            if (var2 == null) {
                return false;
            }

            Object var3 = call(var1, "getItemMeta");
            if (var3 == null) {
                return false;
            }

            Field var4 = var0.getClass().getDeclaredField("testId");
            var4.setAccessible(true);
            Object var5 = var4.get(var0);
            Object var6 = call(var3, "getPersistentDataContainer");
            boolean var7 = Boolean.TRUE.equals(call(var6, "has", var5));
            boolean var8 = containsCopyLore(var3);
            if (!var7 && !var8) {
                return false;
            }

            Object var9 = call(var0, "create", var2, false);
            Object var10 = call(var9, "getItemMeta");
            if (var10 == null) {
                return false;
            }

            call(var6, "remove", var5);
            call(var3, "setDisplayName", call(var10, "getDisplayName"));
            call(var3, "setLore", call(var10, "getLore"));
            call(var1, "setItemMeta", var3);
            return true;
        } catch (Throwable var11) {
            warn("normalize legacy menu copy", var11);
            return false;
        }
    }

    public static void normalizeInventory(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getInventory");
            if (call(var2, "getContents") instanceof Object[] var4) {
                for (Object var8 : var4) {
                    normalizeOne(var0, var8);
                }
            }
        } catch (Throwable var9) {
            warn("normalize inventory", var9);
        }
    }

    public static void normalizeHeld(Object var0, Object var1) {
        try {
            normalizeOne(var0, call(call(var1, "getInventory"), "getItemInMainHand"));
        } catch (Throwable var3) {
            warn("normalize held", var3);
        }
    }
}
