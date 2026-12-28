package dev.howluma.spreecore;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class SpreeItemFix1851 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.SpreeItems");
    private static final Set<String> WARNED = new HashSet<>();
    private static final int MAX_ITEMS_PER_DROP = 4096;

    private SpreeItemFix1851() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[SpreeItems] " + var0 + ": " + var1, var1);
        }
    }

    private static boolean match(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        }

        if (!var0.isPrimitive()) {
            return var0.isInstance(var1);
        }

        return switch (var0.getName()) {
            case "boolean" -> var1 instanceof Boolean;
            case "int" -> var1 instanceof Integer;
            case "long" -> var1 instanceof Long;
            case "double" -> var1 instanceof Double;
            case "float" -> var1 instanceof Float;
            case "byte" -> var1 instanceof Byte;
            case "short" -> var1 instanceof Short;
            default -> false;
        };
    }

    private static Object invoke(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (var0 == null) {
            throw new IllegalArgumentException("Receiver absent: " + var1);
        }

        Method var3 = null;
        int var4 = -1;

        for (Method var8 : MethodCache.named(var0.getClass(), var1)) {
            if (var8.getName().equals(var1) && var8.getParameterCount() == var2.length) {
                Class[] var9 = var8.getParameterTypes();
                boolean var10 = true;
                int var11 = 0;

                for (int var12 = 0; var12 < var9.length; var12++) {
                    if (!match(var9[var12], var2[var12])) {
                        var10 = false;
                        break;
                    }

                    if (var2[var12] != null && var9[var12] == var2[var12].getClass()) {
                        var11 += 3;
                    } else if (var9[var12].isInterface()) {
                        var11++;
                    }
                }

                if (var10 && var11 > var4) {
                    var3 = var8;
                    var4 = var11;
                }
            }
        }

        if (var3 == null) {
            throw new NoSuchMethodException(var0.getClass() + "." + var1 + "/" + var2.length);
        }

        try {
            return SpreeReflectionFix.invoke(var3, var0, var2);
        } catch (InvocationTargetException var13) {
            Throwable var14 = var13.getCause();
            if (var14 instanceof ReflectiveOperationException var15) {
                throw var15;
            } else {
                throw new ReflectiveOperationException("Invocation failed for " + var1 + ": " + var14, var14);
            }
        }
    }

    private static int number(Object var0) {
        return ((Number)var0).intValue();
    }

    private static Object create(Object var0, int var1) throws ReflectiveOperationException {
        if (var1 >= 1 && var1 <= 64) {
            return invoke(var0, "createSpreeItem", var1);
        } else {
            throw new IllegalArgumentException("spree stack out of range: " + var1);
        }
    }

    private static int value(Object var0, Object var1) throws ReflectiveOperationException {
        if (var1 == null) {
            return 0;
        }

        Method var2 = null;

        for (Method var6 : MethodCache.declared(var0.getClass(), "token")) {
            if (var6.getName().equals("token") && var6.getParameterCount() == 1) {
                var2 = var6;
                break;
            }
        }

        if (var2 == null) {
            throw new NoSuchMethodException("StreakManager.token(ItemStack)");
        }

        var2.setAccessible(true);

        try {
            Object var8 = var2.invoke(var0, var1);
            return var8 == null ? 0 : number(invoke(var8, "value"));
        } catch (InvocationTargetException var7) {
            Throwable var9 = var7.getCause();
            if (var9 instanceof ReflectiveOperationException var10) {
                throw var10;
            } else {
                throw new ReflectiveOperationException("Legacy token parser failed: " + var9, var9);
            }
        }
    }

    private static void drops(Object var0, Object var1, Object var2, int var3) throws ReflectiveOperationException {
        int var4 = var3;

        while (var4 > 0) {
            int var5 = Math.min(var4, 64);
            Object var6 = create(var0, var5);
            invoke(var1, "dropItemNaturally", var2, var6);
            var4 -= var5;
        }
    }

    public static void dropNatural(Object var0, Object var1, int var2) {
        try {
            byte var3 = 0;
            if (var3 < 0 || var2 <= 0) {
                return;
            }

            int var4 = Math.min(var2, 4096);
            if (var4 != var2) {
                LOG.warning("Configured death reward " + var2 + " capped to " + var4 + " physical items");
            }

            drops(var0, invoke(var1, "getWorld"), invoke(var1, "getLocation"), var4);
        } catch (Throwable var5) {
            warn("natural-death Spree drops", var5);
        }
    }

    public static void onPickup(Object var0, Object var1) {
        try {
            Object var2 = invoke(var1, "getEntity");
            if (!isPlayer(var2)) {
                return;
            }

            Object var3 = invoke(var1, "getItem");
            Object var4 = invoke(var3, "getItemStack");
            if (Boolean.TRUE.equals(invoke(var0, "isSpreeItem", var4))) {
                return;
            }

            int var5 = value(var0, var4);
            if (var5 <= 0) {
                return;
            }

            int var6 = number(invoke(var4, "getAmount"));
            int var7 = (int)Math.min((long)var5 * Math.max(1, var6), 4096L);
            Object var8 = create(var0, Math.min(var7, 64));
            invoke(var1, "setCancelled", true);
            invoke(var3, "setItemStack", var8);
            if (var7 > 64) {
                drops(var0, invoke(var3, "getWorld"), invoke(var3, "getLocation"), var7 - 64);
            }
        } catch (Throwable var9) {
            warn("legacy token pickup conversion", var9);
        }
    }

    private static boolean isPlayer(Object var0) throws ReflectiveOperationException {
        try {
            return Class.forName("org.bukkit.entity.Player").isInstance(var0);
        } catch (ClassNotFoundException var2) {
            return var0 != null
                && Arrays.stream(var0.getClass().getMethods()).anyMatch(var0x -> var0x.getName().equals("getInventory"));
        }
    }

    public static void normalizeHand(Object var0, Object var1) {
        try {
            Object var2 = invoke(var1, "getAction");
            if (!String.valueOf(var2).startsWith("RIGHT_CLICK")) {
                return;
            }

            Object var3 = invoke(var1, "getHand");
            if (var3 == null) {
                return;
            }

            String var4 = String.valueOf(var3);
            if (!var4.equals("HAND") && !var4.equals("OFF_HAND")) {
                return;
            }

            Object var5 = invoke(var1, "getPlayer");
            Object var6 = invoke(var5, "getInventory");
            Object var7 = invoke(var6, var4.equals("HAND") ? "getItemInMainHand" : "getItemInOffHand");
            if (var7 == null || Boolean.TRUE.equals(invoke(var0, "isSpreeItem", var7))) {
                return;
            }

            int var8 = value(var0, var7);
            if (var8 <= 0) {
                return;
            }

            int var9 = number(invoke(var7, "getAmount"));
            int var10 = (int)Math.min((long)var8 * Math.max(1, var9), 4096L);
            Object var11 = create(var0, Math.min(var10, 64));
            invoke(var6, var4.equals("HAND") ? "setItemInMainHand" : "setItemInOffHand", var11);
            if (var10 > 64) {
                drops(var0, invoke(var5, "getWorld"), invoke(var5, "getLocation"), var10 - 64);
            }
        } catch (Throwable var12) {
            warn("legacy token hand conversion", var12);
        }
    }

    public static void redeemOne(Object var0, Object var1, int var2) {
        try {
            int var3 = number(invoke(var0, "streak", var1));
            int var4 = number(invoke(var0, "cap"));
            if (var3 >= var4 || var2 <= 0) {
                return;
            }

            int var5 = (int)Math.min(var4, (long)var3 + var2);
            invoke(var0, "setStreak", invoke(var1, "getUniqueId"), var5, false);
        } catch (Throwable var6) {
            warn("right-click Spree redemption", var6);
        }
    }
}
