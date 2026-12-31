package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public final class FrostbiteBridge {
    private static final String ROOT = "legendary.weapons.tundra.";
    private static final String MOVE_KEY = "frostbite_movement";
    private static final String ATTACK_KEY = "frostbite_attack";
    private static final Map<UUID, Long> NEXT_PROC = new ConcurrentHashMap<>();
    private static final Map<UUID, FrostbiteBridge.Effect> ACTIVE = new ConcurrentHashMap<>();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Logger LOG = Logger.getLogger("SpreeCore");

    private FrostbiteBridge() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0 + ":" + var1.getClass().getName())) {
            LOG.warning("[Tundra Frostbite] " + var0 + ": " + var1);
        }
    }

    private static Class<?> cls(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    private static Object invoke(Object var0, Method var1, Object... var2) throws ReflectiveOperationException {
        return SpreeReflectionFix.invoke(var1, var0, var2);
    }

    private static boolean accepts(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        } else {
            return !var0.isPrimitive()
                ? var0.isInstance(var1)
                : var0 == int.class && var1 instanceof Integer
                    || var0 == long.class && var1 instanceof Long
                    || var0 == double.class && var1 instanceof Double
                    || var0 == float.class && var1 instanceof Float
                    || var0 == boolean.class && var1 instanceof Boolean;
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (var0 == null) {
            throw new IllegalArgumentException(var1 + " called on null");
        }

        Method var3 = null;
        int var4 = -1;

        for (Method var8 : MethodCache.named(var0.getClass(), var1)) {
            if (var8.getName().equals(var1) && var8.getParameterCount() == var2.length) {
                Class[] var9 = var8.getParameterTypes();
                boolean var10 = true;
                int var11 = 0;

                for (int var12 = 0; var12 < var9.length; var12++) {
                    if (!accepts(var9[var12], var2[var12])) {
                        var10 = false;
                        break;
                    }

                    if (var2[var12] != null && var9[var12].equals(var2[var12].getClass())) {
                        var11 += 3;
                    } else if (var2[var12] != null && var9[var12].isInterface()) {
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
            throw new NoSuchMethodException(var1 + " on " + var0.getClass() + " with " + var2.length + " arguments");
        } else {
            return invoke(var0, var3, var2);
        }
    }

    private static Object field(Object var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    private static Object plugin(Object var0) throws ReflectiveOperationException {
        return field(var0, "plugin");
    }

    private static Object configuration(Object var0) throws ReflectiveOperationException {
        return call(plugin(var0), "getConfig");
    }

    private static int value(Object var0, String var1, int var2, int var3, int var4) {
        try {
            int var5 = ((Number)call(configuration(var0), "getInt", "legendary.weapons.tundra." + var1, var2)).intValue();
            return Math.max(var3, Math.min(var4, var5));
        } catch (Exception var6) {
            return var2;
        }
    }

    private static UUID uuid(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "getUniqueId");
    }

    private static boolean isPlayer(Object var0) throws ClassNotFoundException {
        return cls("org.bukkit.entity.Player").isInstance(var0);
    }

    private static Object key(String var0) throws ReflectiveOperationException {
        return cls("org.bukkit.NamespacedKey").getConstructor(String.class, String.class).newInstance("spreecore", var0);
    }

    private static Object attribute(Object var0, String var1) throws ReflectiveOperationException {
        Object var2 = cls("org.bukkit.attribute.Attribute").getField(var1).get(null);
        return call(var0, "getAttribute", var2);
    }

    private static void removeNamedModifier(Object var0, String var1) throws ReflectiveOperationException {
        if (var0 != null) {
            Collection var2 = (Collection)call(var0, "getModifiers");
            String var3 = "spreecore:" + var1;

            for (Object var5 : var2) {
                if (var3.equals(String.valueOf(call(var5, "getKey")))) {
                    Method var6 = cls("org.bukkit.attribute.AttributeInstance")
                        .getMethod("removeModifier", cls("org.bukkit.attribute.AttributeModifier"));
                    invoke(var0, var6, var5);
                }
            }
        }
    }

    private static void addModifier(Object var0, String var1, String var2, double var3) throws ReflectiveOperationException {
        Object var5 = attribute(var0, var1);
        if (var5 != null) {
            removeNamedModifier(var5, var2);
            Object var6 = cls("org.bukkit.attribute.AttributeModifier$Operation").getField("MULTIPLY_SCALAR_1").get(null);
            Object var7 = cls("org.bukkit.attribute.AttributeModifier")
                .getConstructor(
                    cls("org.bukkit.NamespacedKey"), double.class, cls("org.bukkit.attribute.AttributeModifier$Operation")
                )
                .newInstance(key(var2), -var3, var6);
            Method var8 = cls("org.bukkit.attribute.AttributeInstance")
                .getMethod("addTransientModifier", cls("org.bukkit.attribute.AttributeModifier"));
            invoke(var5, var8, var7);
        }
    }

    private static void clearModifiers(Object var0) throws ReflectiveOperationException {
        removeNamedModifier(attribute(var0, "MOVEMENT_SPEED"), "frostbite_movement");
        removeNamedModifier(attribute(var0, "ATTACK_SPEED"), "frostbite_attack");
    }

    private static void finish(UUID var0, FrostbiteBridge.Effect var1) {
        FrostbiteBridge.Effect var2 = ACTIVE.get(var0);
        if (var2 == var1) {
            if (var2.expires <= System.currentTimeMillis()) {
                if (ACTIVE.remove(var0, var2)) {
                    try {
                        clearModifiers(var2.target);
                    } catch (Exception var4) {
                        warn("remove modifiers", var4);
                    }
                }
            }
        }
    }

    private static void schedule(Object var0, UUID var1, FrostbiteBridge.Effect var2, int var3) throws ReflectiveOperationException {
        Object var4 = cls("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null);
        Object var5 = plugin(var0);
        Runnable var6 = () -> finish(var1, var2);
        call(var4, "runTaskLater", var5, var6, var3 + 2L);
    }

    private static void send(Object var0, String var1) {
        try {
            Method var2 = cls("dev.howluma.spreecore.Text").getMethod("action", cls("org.bukkit.entity.Player"), String.class);
            invoke(null, var2, var0, var1);
        } catch (Throwable var3) {
        }
    }

    public static void onMove(Object var0) {
        GlacialRiftBridge.onMove(var0);
    }

    public static void onQuit(Object var0) {
        GlacialRiftBridge.onQuit(var0);

        try {
            Object var1 = call(var0, "getPlayer");
            FrostbiteBridge.Effect var2 = ACTIVE.remove(uuid(var1));
            if (var2 != null) {
                clearModifiers(var1);
            }
        } catch (Throwable var3) {
            warn("logout cleanup", var3);
        }
    }

    public static void clearAll() {
        GlacialRiftBridge.clearAll();

        for (Entry var1 : ACTIVE.entrySet()) {
            try {
                clearModifiers(((FrostbiteBridge.Effect)var1.getValue()).target);
            } catch (Throwable var3) {
                warn("shutdown cleanup", var3);
            }
        }

        ACTIVE.clear();
        NEXT_PROC.clear();
    }

    public static void onProc(Object var0, Object var1, Object var2) {
        TundraMotionFix.frostbite(var0, var1, var2);
    }

    public static boolean isAffected(Object var0) {
        return TundraMotionFix.hasFrostbite(var0);
    }

    private static class Effect {
        final Object target;
        final long expires;
        final double fraction;

        Effect(Object var1, long var2, double var4) {
            this.target = var1;
            this.expires = var2;
            this.fraction = var4;
        }
    }
}
