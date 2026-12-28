package dev.howluma.spreecore;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class PracticeKillBridge {
    private static final String DEATH_EVENT = "dev.nandi0813.api.Event.FightDeathEvent";
    private static final String ROOT = "practice-compatibility.";
    private static final Set<String> WARNED = new HashSet<>();
    private static final Map<UUID, Long> RECENT = new HashMap<>();
    private static final ThreadLocal<PracticeKillBridge.Override> ATTRIBUTION = new ThreadLocal<>();
    private static Object plugin;
    private static Object listener;
    private static boolean initialized;

    private PracticeKillBridge() {
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            logger().log(Level.WARNING, "[Practice] " + var0, var1);
        }
    }

    private static Logger logger() {
        try {
            return (Logger)call(plugin, "getLogger");
        } catch (Throwable var1) {
            return Logger.getLogger("SpreeCore");
        }
    }

    private static void info(String var0) {
        logger().info("[Practice] " + var0);
    }

    private static boolean bool(String var0, boolean var1) {
        try {
            return Boolean.TRUE.equals(call(call(plugin, "getConfig"), "getBoolean", "practice-compatibility." + var0, var1));
        } catch (Throwable var3) {
            warn("configuration " + var0, var3);
            return var1;
        }
    }

    private static boolean online(Object var0) {
        try {
            return var0 != null && Boolean.TRUE.equals(call(var0, "isOnline"));
        } catch (Throwable var2) {
            return false;
        }
    }

    private static UUID id(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "getUniqueId");
    }

    private static Object bukkit(String var0, Object... var1) throws ReflectiveOperationException {
        Class var2 = Class.forName("org.bukkit.Bukkit");

        for (Method var6 : MethodCache.named(var2, var0)) {
            if (var6.getName().equals(var0) && var6.getParameterCount() == var1.length) {
                boolean var7 = true;

                for (int var8 = 0; var8 < var1.length; var8++) {
                    if (var1[var8] != null && !var6.getParameterTypes()[var8].isInstance(var1[var8])) {
                        var7 = false;
                    }
                }

                if (var7) {
                    return var6.invoke(null, var1);
                }
            }
        }

        throw new NoSuchMethodException("Bukkit." + var0);
    }

    private static Object field(Object var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    private static Object deathGuard(Object var0) throws ReflectiveOperationException {
        return field(var0, "deathGuard");
    }

    private static Object guardCall(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        for (Method var6 : MethodCache.declared(var0.getClass(), var1)) {
            if (var6.getName().equals(var1) && var6.getParameterCount() == var2.length) {
                var6.setAccessible(true);
                return var6.invoke(var0, var2);
            }
        }

        throw new NoSuchMethodException("DeathLifeGuard." + var1);
    }

    private static void later(Runnable var0, long var1) throws ReflectiveOperationException {
        call(bukkit("getScheduler"), "runTaskLater", plugin, var0, var1);
    }

    private static Object zonePlugin() throws ReflectiveOperationException {
        Object var0 = bukkit("getPluginManager");
        Object[] var1 = (Object[])call(var0, "getPlugins");

        for (Object var5 : var1) {
            String var6 = String.valueOf(call(var5, "getName")).toLowerCase(Locale.ROOT);
            if (var6.replaceAll("[^a-z]", "").contains("zonepractice") && Boolean.TRUE.equals(call(var5, "isEnabled"))) {
                return var5;
            }
        }

        return null;
    }

    public static void start(Object var0) {
        plugin = var0;

        try {
            later(PracticeKillBridge::register, 2L);
        } catch (Throwable var2) {
            warn("schedule API registration", var2);
        }
    }

    private static void register() {
        if (plugin != null && !initialized && bool("enabled", true)) {
            try {
                Object var0 = zonePlugin();
                if (var0 == null) {
                    info("ZonePractice Pro is not installed; native death handling unchanged.");
                    return;
                }

                ClassLoader var1 = var0.getClass().getClassLoader();
                Class var2 = Class.forName("dev.nandi0813.api.Event.FightDeathEvent", false, var1);
                Class var3 = Class.forName("org.bukkit.event.Listener");
                Class var4 = Class.forName("org.bukkit.event.Event");
                Class var5 = Class.forName("org.bukkit.event.EventPriority");
                Class var6 = Class.forName("org.bukkit.plugin.EventExecutor");
                Class var7 = Class.forName("org.bukkit.plugin.Plugin");
                Enum var8 = Enum.valueOf(var5.asSubclass(Enum.class), "MONITOR");
                InvocationHandler var9 = (var0x, var1x, var2x) -> objectMethod(var0x, var1x, var2x);
                listener = Proxy.newProxyInstance(plugin.getClass().getClassLoader(), new Class[]{var3}, var9);
                InvocationHandler var10 = (var0x, var1x, var2x) -> {
                    if ("execute".equals(var1x.getName()) && var2x != null && var2x.length == 2) {
                        handle(var2x[1]);
                        return null;
                    } else {
                        return objectMethod(var0x, var1x, var2x);
                    }
                };
                Object var11 = Proxy.newProxyInstance(plugin.getClass().getClassLoader(), new Class[]{var6}, var10);
                Object var12 = bukkit("getPluginManager");
                Method var13 = Class.forName("org.bukkit.plugin.PluginManager")
                    .getMethod("registerEvent", Class.class, var3, var5, var6, var7, boolean.class);
                var13.invoke(var12, var2, listener, var8, var11, plugin, false);
                initialized = true;
                info("Linked ZonePractice Pro FightDeathEvent for FFA/match Sprees (normal anti-farm and freeze rules apply).");
            } catch (Throwable var14) {
                listener = null;
                warn("could not register ZonePractice Pro FightDeathEvent; check installed plugin API version", var14);
            }
        }
    }

    private static Object objectMethod(Object object, Method method, Object[] objectArray) {
        return switch (method.getName()) {
            case "toString" -> "SpreeCorePracticeListener";
            case "hashCode" -> System.identityHashCode(object);
            case "equals" -> objectArray != null && objectArray.length > 0 && object == objectArray[0];
            default -> null;
        };
    }

    private static Object damageSource(Object var0) throws ReflectiveOperationException {
        try {
            Object var1 = call(var0, "getLastDamageCause");
            if (var1 != null) {
                Object var2 = call(var1, "getDamageSource");
                if (var2 != null) {
                    return var2;
                }
            }
        } catch (Throwable var6) {
        }

        Class var7 = Class.forName("org.bukkit.damage.DamageType");

        Object var8;
        try {
            var8 = var7.getField("GENERIC").get(null);
        } catch (NoSuchFieldException var5) {
            var8 = var7.getField("GENERIC_KILL").get(null);
        }

        Class var3 = Class.forName("org.bukkit.damage.DamageSource");
        Object var4 = var3.getMethod("builder", var7).invoke(null, var8);
        return call(var4, "build");
    }

    private static Object virtualDeath(Object var0) throws ReflectiveOperationException {
        Object var1 = damageSource(var0);
        Class var2 = Class.forName("org.bukkit.event.entity.PlayerDeathEvent");
        Constructor[] var3 = var2.getConstructors();
        Arrays.sort(var3, Comparator.comparingInt(Constructor::getParameterCount));
        ReflectiveOperationException var4 = null;

        for (Constructor var8 : var3) {
            Class[] var9 = var8.getParameterTypes();
            if (var9.length >= 5
                && var9[0].isInstance(var0)
                && var9[1].isInstance(var1)
                && List.class.isAssignableFrom(var9[2])
                && var9[3] == int.class) {
                Object[] var10 = new Object[var9.length];
                var10[0] = var0;
                var10[1] = var1;
                var10[2] = new ArrayList();

                for (int var11 = 3; var11 < var9.length; var11++) {
                    if (var9[var11] == int.class) {
                        var10[var11] = 0;
                    } else if (var9[var11] == boolean.class) {
                        var10[var11] = false;
                    } else {
                        var10[var11] = null;
                    }
                }

                try {
                    return var8.newInstance(var10);
                } catch (ReflectiveOperationException var12) {
                    var4 = var12;
                }
            }
        }

        throw var4 != null ? var4 : new NoSuchMethodException("Paper PlayerDeathEvent constructor not available");
    }

    private static void resetPracticeLife(Object var0, Object var1, int var2) {
        try {
            if (plugin == null || !online(var0)) {
                return;
            }

            if (Boolean.TRUE.equals(call(var0, "isDead"))) {
                if (var2 < 50) {
                    later(() -> resetPracticeLife(var0, var1, var2 + 1), 4L);
                }

                return;
            }

            guardCall(deathGuard(var1), "respawn", id(var0));
        } catch (Throwable var4) {
            warn("practice respawn guard", var4);
        }
    }

    public static void handle(Object var0) {
        if (initialized && plugin != null && bool("enabled", true)) {
            try {
                Object var1 = call(var0, "getFightType");
                String var2 = String.valueOf(var1);
                if ("FFA".equals(var2) && !bool("ffa", true)) {
                    return;
                }

                if ("MATCH".equals(var2) && !bool("matches", true)) {
                    return;
                }

                if (!"FFA".equals(var2) && !"MATCH".equals(var2)) {
                    return;
                }

                Object var3 = call(var0, "getVictim");
                Object var4 = call(var0, "getKiller");
                if (!online(var3)) {
                    return;
                }

                if (var4 != null && (!online(var4) || var4.equals(var3))) {
                    var4 = null;
                }

                UUID var5 = id(var3);
                long var6 = System.currentTimeMillis();
                Long var8 = RECENT.get(var5);
                if (var8 == null || var6 - var8 >= 500L) {
                    Object var9 = call(plugin, "streaks");
                    if (var9 == null) {
                        return;
                    }

                    Object var10 = deathGuard(var9);
                    if (guardCall(var10, "snapshot", var5) != null) {
                        return;
                    }

                    Object var11 = virtualDeath(var3);
                    ATTRIBUTION.set(new PracticeKillBridge.Override(var5, var4));

                    try {
                        call(var9, "death", var11);
                    } finally {
                        ATTRIBUTION.remove();
                    }

                    RECENT.put(var5, var6);
                    if (bool("log-transitions", false)) {
                        info(
                            var2
                                + " confirmed death: "
                                + call(var3, "getName")
                                + " credited="
                                + (var4 == null ? "none" : call(var4, "getName"))
                        );
                    }

                    later(() -> resetPracticeLife(var3, var9, 0), 4L);
                    return;
                }
            } catch (Throwable var21) {
                warn("handle practice death", var21);
                return;
            } finally {
                ATTRIBUTION.remove();
            }
        }
    }

    public static Object resolveKiller(Object var0, Object var1) {
        PracticeKillBridge.Override var2 = ATTRIBUTION.get();
        if (var2 == null) {
            return var0;
        }

        try {
            return var2.victim.equals(id(var1)) ? var2.killer : var0;
        } catch (Throwable var4) {
            return var0;
        }
    }

    public static void stop() {
        try {
            if (listener != null) {
                Class var0 = Class.forName("org.bukkit.event.HandlerList");
                Class var1 = Class.forName("org.bukkit.event.Listener");
                var0.getMethod("unregisterAll", var1).invoke(null, listener);
            }
        } catch (Throwable var2) {
            warn("unregister", var2);
        }

        listener = null;
        plugin = null;
        initialized = false;
        RECENT.clear();
        ATTRIBUTION.remove();
        WARNED.clear();
    }

    private record Override(UUID victim, Object killer) {
    }
}
