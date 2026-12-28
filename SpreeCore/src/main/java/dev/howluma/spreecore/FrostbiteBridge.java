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

    private static boolean canAffect(Object var0, Object var1) throws ReflectiveOperationException {
        if (var1 == var0 || uuid(var0).equals(uuid(var1))) {
            return false;
        }

        if (!isPlayer(var1)) {
            return true;
        }

        Object var2 = call(var0, "getWorld");
        if (!var2.equals(call(var1, "getWorld"))) {
            return false;
        }

        if (!Boolean.TRUE.equals(call(var2, "getPVP"))) {
            return false;
        }

        if ("SPECTATOR".equals(String.valueOf(call(var1, "getGameMode")))) {
            return false;
        }

        if (Boolean.TRUE.equals(call(var1, "isInvulnerable"))) {
            return false;
        }

        Object var3 = call(var0, "getScoreboard");
        Object var4 = call(var3, "getEntryTeam", String.valueOf(call(var0, "getName")));
        return var4 == null
            || !Boolean.TRUE.equals(call(var4, "hasEntry", String.valueOf(call(var1, "getName"))))
            || Boolean.TRUE.equals(call(var4, "allowFriendlyFire"));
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

    private static void onProcLegacy(Object var0, Object var1, Object var2) {
        try {
            if (!Boolean.TRUE.equals(call(configuration(var0), "getBoolean", "legendary.enabled", true))) {
                return;
            }

            if (!canAffect(var1, var2)) {
                return;
            }

            UUID var3 = uuid(var1);
            long var4 = System.currentTimeMillis();
            if (NEXT_PROC.getOrDefault(var3, 0L) > var4) {
                return;
            }

            int var6 = value(var0, "slow-seconds", 2, 1, 30);
            int var7 = value(var0, "frostbite-cooldown-seconds", 10, 0, 120);
            double var8 = value(var0, "frostbite-slow-percent", 20, 1, 80) / 100.0;
            UUID var10 = uuid(var2);
            FrostbiteBridge.Effect var11 = ACTIVE.get(var10);
            if (var11 != null) {
                clearModifiers(var11.target);
            }

            try {
                addModifier(var2, "MOVEMENT_SPEED", "frostbite_movement", var8);
                addModifier(var2, "ATTACK_SPEED", "frostbite_attack", var8);
            } catch (Exception var16) {
                try {
                    clearModifiers(var2);
                } catch (Exception var14) {
                }

                throw var16;
            }

            GlacialRiftBridge.onFrostbiteActivated(var2);
            FrostbiteBridge.Effect var12 = new FrostbiteBridge.Effect(var2, var4 + var6 * 1000L, var8);
            ACTIVE.put(var10, var12);

            try {
                schedule(var0, var10, var12, var6 * 20);
            } catch (Exception var15) {
                ACTIVE.remove(var10, var12);
                clearModifiers(var2);
                throw var15;
            }

            NEXT_PROC.put(var3, var4 + var7 * 1000L);
            if (isPlayer(var1)) {
                send(var1, "&b&lFROSTBITE &8| &7Target slowed &f" + (int)Math.round(var8 * 100.0) + "% &7for &f" + var6 + "s");
            }

            if (isPlayer(var2)) {
                send(var2, "&b&lFROSTBITE &8| &7Movement and attack speed &f-" + (int)Math.round(var8 * 100.0) + "%");
            }
        } catch (Throwable var17) {
            warn("activation", var17);
        }
    }

    public static void onMove(Object var0) {
        GlacialRiftBridge.onMove(var0);
    }

    public static double airSlowFractionOld1839(Object var0) {
        if (var0 == null) {
            return 0.0;
        }

        try {
            FrostbiteBridge.Effect var1 = ACTIVE.get(uuid(var0));
            return var1 != null && var1.expires > System.currentTimeMillis() ? var1.fraction : 0.0;
        } catch (Exception var2) {
            return 0.0;
        }
    }

    public static boolean isAffectedOld1839(Object var0) {
        if (var0 == null) {
            return false;
        }

        try {
            FrostbiteBridge.Effect var1 = ACTIVE.get(uuid(var0));
            return var1 != null && var1.expires > System.currentTimeMillis();
        } catch (Exception var2) {
            return false;
        }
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

    public static void onProcOld1839(Object var0, Object var1, Object var2) {
        onProcLegacy(var0, var1, var2);
        LegendaryCueBridge.onFrostbite(var0, var1, var2);
    }

    public static void onProc(Object var0, Object var1, Object var2) {
        TundraMotionFix.frostbite(var0, var1, var2);
    }

    public static boolean isAffected(Object var0) {
        return TundraMotionFix.hasFrostbite(var0);
    }

    public static double airSlowFraction(Object var0) {
        return 0.0;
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
