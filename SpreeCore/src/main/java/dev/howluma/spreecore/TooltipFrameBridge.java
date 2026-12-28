package dev.howluma.spreecore;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;

public final class TooltipFrameBridge {
    private static final Set<String> WARNED = new HashSet<>();
    private static final Logger LOG = Logger.getLogger("SpreeCore");

    private TooltipFrameBridge() {
    }

    private static void warn(String var0, Exception var1) {
        if (WARNED.add(var0 + var1.getClass().getName())) {
            LOG.warning("[Tooltip frames] " + var0 + ": " + var1);
        }
    }

    private static Object invoke(Object var0, String var1, Class<?>[] var2, Object... var3) throws ReflectiveOperationException {
        Method var4 = var0.getClass().getMethod(var1, var2);
        return SpreeReflectionFix.invoke(var4, var0, var3);
    }

    private static Class<?> cls(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    private static Object get(Object var0, String var1) throws ReflectiveOperationException {
        return invoke(var0, var1, new Class[0]);
    }

    private static Object key(String var0) throws ReflectiveOperationException {
        return cls("org.bukkit.NamespacedKey").getConstructor(String.class, String.class).newInstance("howluma", var0);
    }

    private static boolean apply(Object var0, String var1) {
        if (var0 == null) {
            return false;
        }

        try {
            Object var2 = get(var0, "getItemMeta");
            if (var2 == null) {
                return false;
            }

            Object var3 = key(var1);
            Class var4 = cls("org.bukkit.inventory.meta.ItemMeta");
            Object var5 = SpreeReflectionFix.invoke(var4.getMethod("getTooltipStyle"), var2, new Object[0]);
            if (var3.equals(var5)) {
                return false;
            }

            SpreeReflectionFix.invoke(
                var4.getMethod("setTooltipStyle", cls("org.bukkit.NamespacedKey")), var2, new Object[]{var3}
            );
            invoke(var0, "setItemMeta", new Class[]{var4}, var2);
            return true;
        } catch (Exception var6) {
            warn("apply " + var1, var6);
            return false;
        }
    }

    private static boolean isDroppedToken(Object var0, Object var1) {
        try {
            Object var2 = get(var1, "getItemMeta");
            if (var2 == null) {
                return false;
            }

            Object var3 = get(var2, "getPersistentDataContainer");
            Field var4 = var0.getClass().getDeclaredField("tokenOwner");
            var4.setAccessible(true);
            Object var5 = var4.get(var0);
            Object var6 = cls("org.bukkit.persistence.PersistentDataType").getField("STRING").get(null);

            for (Method var10 : MethodCache.named(var3.getClass(), "has")) {
                if (var10.getName().equals("has")
                    && var10.getParameterCount() == 2
                    && var10.getParameterTypes()[0].isInstance(var5)) {
                    Object var11 = SpreeReflectionFix.invoke(var10, var3, new Object[]{var5, var6});
                    if (Boolean.TRUE.equals(var11)) {
                        return true;
                    }
                }
            }
        } catch (Exception var12) {
            warn("check dropped token", var12);
        }

        return false;
    }

    public static void refresh(Object var0, Object var1) {
        try {
            Field var2 = var0.getClass().getDeclaredField("plugin");
            var2.setAccessible(true);
            Object var3 = var2.get(var0);
            Object var4 = get(var1, "getInventory");
            Object[] var5 = (Object[])get(var4, "getContents");
            Class var6 = cls("org.bukkit.inventory.ItemStack");
            Object var7 = get(var3, "fate");
            int var8 = 0;

            for (Object var12 : var5) {
                if (var12 != null) {
                    if (!Boolean.TRUE.equals(invoke(var0, "isSpreeItem", new Class[]{var6}, var12))
                        && !isDroppedToken(var0, var12)) {
                        if (var7 != null
                            && Boolean.TRUE.equals(invoke(var7, "isSigil", new Class[]{var6}, var12))
                            && apply(var12, "spree")) {
                            var8++;
                        }
                    } else if (apply(var12, "spree")) {
                        var8++;
                    }
                }
            }

            if (var8 > 0) {
                invoke(var4, "setContents", new Class[]{Array.newInstance(var6, 0).getClass()}, (Object)var5);
            }
        } catch (Exception var13) {
            warn("refresh existing items", var13);
        }
    }
}
