package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.ParticleCalls;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class CrimsonThreadBridge {
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = new HashSet<>();
    private static final Map<UUID, CrimsonThreadBridge.ThreadState> THREADS = new HashMap<>();
    private static final Map<UUID, Long> COOLDOWNS = new HashMap<>();
    private static final String ROOT = "legendary.weapons.bloodsbane.";
    private static final long ARM_MS = 8000L;
    private static Object DUST;
    private static Object RED;

    private CrimsonThreadBridge() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[BloodsBane/CrimsonThread] " + var0 + ": " + var1, var1);
        }
    }

    private static boolean compatible(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        } else if (!var0.isPrimitive()) {
            return var0.isInstance(var1);
        } else if (var0 == boolean.class) {
            return var1 instanceof Boolean;
        } else if (var0 == int.class) {
            return var1 instanceof Integer;
        } else if (var0 == long.class) {
            return var1 instanceof Long;
        } else if (var0 == float.class) {
            return var1 instanceof Float;
        } else if (var0 == double.class) {
            return var1 instanceof Double;
        } else if (var0 == short.class) {
            return var1 instanceof Short;
        } else {
            return var0 == byte.class ? var1 instanceof Byte : false;
        }
    }

    static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (ParticleCalls.accepts(var0, var1, var2)) {
            return ParticleCalls.spawn(var0, var1, var2);
        }

        if (var0 == null) {
            throw new IllegalArgumentException("Null receiver: " + var1);
        }

        Method var3 = null;
        int var4 = -1;

        for (Method var8 : MethodCache.named(var0.getClass(), var1)) {
            if (var8.getName().equals(var1) && var8.getParameterCount() == var2.length) {
                Class[] var9 = var8.getParameterTypes();
                int var10 = 0;
                boolean var11 = true;

                for (int var12 = 0; var12 < var2.length; var12++) {
                    if (!compatible(var9[var12], var2[var12])) {
                        var11 = false;
                        break;
                    }

                    if (var2[var12] != null && var9[var12] == var2[var12].getClass()) {
                        var10 += 3;
                    } else if (var9[var12].isInterface()) {
                        var10++;
                    }
                }

                if (var11 && var10 > var4) {
                    var3 = var8;
                    var4 = var10;
                }
            }
        }

        if (var3 == null) {
            throw new NoSuchMethodException(var1 + "/" + var2.length + " on " + var0.getClass());
        } else {
            return SpreeReflectionFix.invoke(var3, var0, var2);
        }
    }

    private static Object helper(String var0, Object... var1) throws ReflectiveOperationException {
        Class var2 = Class.forName("dev.howluma.spreecore.BloodsBaneTierBridge");
        Class[] var3 = new Class[var1.length];
        Arrays.fill(var3, Object.class);
        if ("action".equals(var0)) {
            var3[1] = String.class;
        }

        Method var4 = var2.getDeclaredMethod(var0, var3);
        var4.setAccessible(true);

        try {
            return var4.invoke(null, var1);
        } catch (InvocationTargetException var8) {
            Throwable var6 = var8.getCause();
            if (var6 instanceof ReflectiveOperationException var7) {
                throw var7;
            } else {
                throw new ReflectiveOperationException(var0 + " failed: " + var6, var6);
            }
        }
    }

    private static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    private static Object plugin(Object var0) throws ReflectiveOperationException {
        Field var1 = var0.getClass().getDeclaredField("plugin");
        var1.setAccessible(true);
        return var1.get(var0);
    }

    private static int option(Object var0, String var1, int var2, int var3, int var4) {
        try {
            Object var5 = call(plugin(var0), "getConfig");
            int var6 = ((Number)call(var5, "getInt", "legendary.weapons.bloodsbane." + var1, var2)).intValue();
            return Math.max(var3, Math.min(var4, var6));
        } catch (Throwable var7) {
            warn("config " + var1, var7);
            return var2;
        }
    }

    private static double decimal(Object var0, String var1, double var2, double var4, double var6) {
        try {
            Object var8 = call(plugin(var0), "getConfig");
            double var9 = ((Number)call(var8, "getDouble", "legendary.weapons.bloodsbane." + var1, var2)).doubleValue();
            return Double.isFinite(var9) ? Math.max(var4, Math.min(var6, var9)) : var2;
        } catch (Throwable var11) {
            warn("config " + var1, var11);
            return var2;
        }
    }

    private static UUID id(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "getUniqueId");
    }

    private static int streak(Object var0, Object var1) throws ReflectiveOperationException {
        return ((Number)helper("streak", var0, var1)).intValue();
    }

    private static boolean isPlayer(Object var0) {
        try {
            return Class.forName("org.bukkit.entity.Player").isInstance(var0);
        } catch (Throwable var2) {
            return false;
        }
    }

    private static boolean dead(Object var0) {
        try {
            return yes(call(var0, "isDead"));
        } catch (Throwable var2) {
            return false;
        }
    }

    private static boolean activeWeapon(Object var0, Object var1) throws ReflectiveOperationException {
        return BaneRuntime1848.isHeldUsable(var0, var1);
    }

    static void action(Object var0, String var1) {
        try {
            helper("action", var0, var1);
        } catch (Throwable var3) {
            warn("action bar", var3);
        }
    }

    private static void legacySwap(Object var0, Object var1) {
        try {
            Method var2 = Class.forName("dev.howluma.spreecore.BloodsBaneTierBridge")
                .getDeclaredMethod("onSwapLegacy", Object.class, Object.class);
            var2.setAccessible(true);
            var2.invoke(null, var0, var1);
        } catch (Throwable var3) {
            warn("Bloodstorm swap", var3);
        }
    }

    public static void onSwap(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            if (!activeWeapon(var0, var2)) {
                return;
            }

            call(var1, "setCancelled", true);
            if (yes(call(var2, "isSneaking"))) {
                legacySwap(var0, var1);
                return;
            }

            int var3 = option(var0, "crimson-thread-unlock", 5, 0, 100);
            if (streak(var0, var2) < var3) {
                action(var2, "&cCrimson Thread unlocks at Spree " + var3);
                return;
            }

            UUID var4 = id(var2);
            long var5 = System.currentTimeMillis();
            CrimsonThreadBridge.ThreadState var7 = THREADS.get(var4);
            if (var7 != null && var7.marked() && var7.markedUntil > var5) {
                if (var7.dashed) {
                    action(var2, "&8Crimson Thread &7| &cThreadstep already used");
                    return;
                }

                threadstep(var0, var7);
                return;
            }

            if (var7 != null && !var7.marked() && var7.armedAt + 8000L > var5) {
                action(var2, "&cCrimson Thread &8| &7Aim at a player to mark them");
                return;
            }

            THREADS.remove(var4);
            long var8 = COOLDOWNS.getOrDefault(var4, 0L);
            if (var8 > var5) {
                action(var2, "&cCrimson Thread &8| &7" + (var8 - var5 + 999L) / 1000L + "s cooldown");
                return;
            }

            THREADS.put(var4, new CrimsonThreadBridge.ThreadState(var4, var2, var5));
            ThreadAim1857.mark(var0, var2);
        } catch (Throwable var10) {
            warn("activation", var10);
        }
    }

    public static void onHit(Object var0, Object var1, Object var2, Object var3) {
    }

    private static void confirmMark(Object var0, Object var1, Object var2, Object var3, CrimsonThreadBridge.ThreadState var4) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                if (THREADS.get(var4.owner) != var4 || var4.marked() || var4.armedAt + 8000L <= System.currentTimeMillis()) {
                    return;
                }

                if (var3 == null) {
                    Object var10 = null;
                } else {
                    if (yes(call(var3, "isCancelled"))) {
                        return;
                    }

                    Object var5 = call(var3, "getFinalDamage");
                    if (!(var5 instanceof Number) || ((Number)var5).doubleValue() <= 0.0) {
                        return;
                    }
                }

                if (!yes(call(var2, "isOnline")) || !yes(call(var1, "isOnline")) || dead(var2) || dead(var1)) {
                    return;
                }

                if (!yes(helper("allowPlayerHit", var1, var2)) || !activeWeapon(var0, var1)) {
                    return;
                }

                long var6 = System.currentTimeMillis();
                var4.target = var2;
                var4.targetId = id(var2);
                var4.markedUntil = var6 + option(var0, "crimson-thread-duration-seconds", 7, 1, 30) * 1000L;
                int var8 = option(var0, "crimson-thread-cooldown-seconds", 45, 1, 3600);
                COOLDOWNS.put(var4.owner, var6 + var8 * 1000L);
                action(var1, "&4&lCRIMSON THREAD &8| &7Press F to Threadstep");
                action(var2, "&c&lMARKED &8| &7Blood's Bane has tethered you!");
                sound(var1, "minecraft:block.amethyst_cluster.hit", 0.85F, 0.72F);
                sound(var2, "minecraft:entity.warden.heartbeat", 0.8F, 1.4F);
                dustBurst(var2, 20);
                visual(var4, var0);
            } catch (Throwable var9) {
                warn("apply mark", var9);
            }
        }
    }

    private static void threadstep(Object var0, CrimsonThreadBridge.ThreadState var1) throws ReflectiveOperationException {
        CrimsonThreadPursuit1846.activate(var0, var1);
    }

    private static void push(CrimsonThreadBridge.ThreadState var0, double var1, double var3, int var5) {
        try (OwnParticles.Scope own = OwnParticles.by(var0.caster)) {
            try {
                if (!var0.dashed
                    || !yes(call(var0.caster, "isOnline"))
                    || !yes(call(var0.target, "isOnline"))
                    || dead(var0.caster)
                    || dead(var0.target)) {
                    return;
                }

                if (!call(var0.caster, "getWorld").equals(call(var0.target, "getWorld"))) {
                    return;
                }

                Object var6 = call(var0.caster, "getLocation");
                double var7 = n(var6, "getX");
                double var9 = n(var6, "getY");
                double var11 = n(var6, "getZ");
                double var13 = var1 - var7;
                double var15 = var3 - var11;
                double var17 = Math.hypot(var13, var15);
                if (var17 < 1.35
                    || !clearPath(var0.caster, var7, var9, var11, var1, n(call(var0.target, "getLocation"), "getY"), var3)) {
                    return;
                }

                double var19 = Math.min(var17, var5 == 0 ? 1.22 : 1.05);
                double var21 = yes(call(var0.caster, "isOnGround")) ? 0.15 : 0.045;
                Class var23 = Class.forName("org.bukkit.util.Vector");
                Object var24 = var23.getConstructor(double.class, double.class, double.class)
                    .newInstance(var13 / var17 * var19, var21, var15 / var17 * var19);
                call(var0.caster, "setVelocity", var24);
                if (var5 == 0) {
                    dustBurst(var0.caster, 15);
                }
            } catch (Throwable var25) {
                warn("velocity dash", var25);
            }
        }
    }

    private static boolean clearPath(Object var0, double var1, double var3, double var5, double var7, double var9, double var11) {
        try {
            Object var13 = call(var0, "getWorld");
            double var14 = Math.hypot(var7 - var1, var11 - var5);
            double var16 = Math.max(1.0, Math.ceil(var14 / 0.4));

            for (int var18 = 1; var18 <= var16; var18++) {
                double var19 = var18 / var16;
                int var21 = (int)Math.floor(var1 + (var7 - var1) * var19);
                int var22 = (int)Math.floor(var5 + (var11 - var5) * var19);
                double var23 = var3 + (var9 - var3) * var19;

                for (double var28 : new double[]{0.12, 1.42}) {
                    int var30 = (int)Math.floor(var23 + var28);
                    Object var31 = call(var13, "getBlockAt", var21, var30, var22);
                    if (!yes(call(var31, "isPassable"))) {
                        return false;
                    }
                }
            }

            return true;
        } catch (Throwable var32) {
            warn("dash collision check", var32);
            return false;
        }
    }

    private static double n(Object var0, String var1) throws ReflectiveOperationException {
        return ((Number)call(var0, var1)).doubleValue();
    }

    private static String fmt(double var0) {
        return var0 == (int)var0 ? Integer.toString((int)var0) : String.format(Locale.ROOT, "%.1f", var0);
    }

    private static void later(Object var0, Runnable var1, long var2) throws ReflectiveOperationException {
        Object var4 = Class.forName("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null);
        call(var4, "runTaskLater", var0, OwnParticles.carry(var1), Math.max(0L, var2));
    }

    private static void visual(CrimsonThreadBridge.ThreadState var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var0.caster)) {
            CrimsonThreadGlow1866.sync();
            if (THREADS.get(var0.owner) == var0 && var0.marked() && var0.markedUntil > System.currentTimeMillis()) {
                try {
                    if (!yes(call(var0.caster, "isOnline")) || !yes(call(var0.target, "isOnline"))) {
                        return;
                    }

                    Object var2 = call(var0.caster, "getLocation");
                    Object var3 = call(var0.target, "getLocation");
                    if (!call(var0.caster, "getWorld").equals(call(var0.target, "getWorld"))) {
                        return;
                    }

                    double var4 = n(var2, "getX");
                    double var6 = n(var2, "getY") + 1.25;
                    double var8 = n(var2, "getZ");
                    double var10 = n(var3, "getX");
                    double var12 = n(var3, "getY") + 1.25;
                    double var14 = n(var3, "getZ");
                    double var16 = Math.sqrt(
                        Math.pow(var4 - var10, 2.0) + Math.pow(var6 - var12, 2.0) + Math.pow(var8 - var14, 2.0)
                    );
                    if (var16 < 20.0) {
                        for (int var18 = 1; var18 <= Math.min(15.0, Math.ceil(var16 * 1.5)); var18++) {
                            double var19 = var18 / (Math.min(15.0, Math.ceil(var16 * 1.5)) + 1.0);
                            Object var21 = call(var2, "clone");
                            call(var21, "add", (var10 - var4) * var19, 1.25 + (var12 - var6) * var19, (var14 - var8) * var19);
                            dust(call(var0.caster, "getWorld"), var21, 1);
                        }
                    }

                    if (++var0.visualStep % 5 == 0) {
                        action(var0.caster, "&cCrimson Thread &8| &7F to Threadstep");
                        action(var0.target, "&cBlood's Bane &8| &7You are marked");
                    }

                    later(plugin(var1), () -> visual(var0, var1), 4L);
                } catch (Throwable var22) {
                    warn("thread visuals", var22);
                }
            }
        }
    }

    private static void afterimage(Object var0, Object var1, Object var2) {
        for (int var3 = 0; var3 < 3; var3++) {
            int var4 = var3;

            try {
                later(var2, () -> {
                    try {
                        Object var3x = call(var0, "getWorld");

                        for (int var4x = 0; var4x < 12; var4x++) {
                            double var5 = var4x * Math.PI / 6.0;
                            double var7 = 0.28 + var4x % 6 * 0.27;
                            Object var9 = call(var1, "clone");
                            call(var9, "add", Math.cos(var5) * 0.3, var7, Math.sin(var5) * 0.3);
                            dust(var3x, var9, Math.max(1, 3 - var4));
                        }
                    } catch (Throwable var10) {
                        warn("afterimage", var10);
                    }
                }, var4 * 3L);
            } catch (Throwable var6) {
                warn("afterimage scheduling", var6);
            }
        }
    }

    private static void dust(Object var0, Object var1, int var2) {
        try {
            if (DUST == null) {
                Class var3 = Class.forName("org.bukkit.Particle");
                Enum var10 = Enum.valueOf(var3.asSubclass(Enum.class), "DUST");
                DUST = var10;
                Class var11 = Class.forName("org.bukkit.Color");
                Class var6 = Class.forName("org.bukkit.Particle$DustOptions");
                Object var7 = var11.getMethod("fromRGB", int.class, int.class, int.class).invoke(null, 205, 30, 66);
                RED = var6.getConstructor(var11, float.class).newInstance(var7, 0.9F);
            }

            call(var0, "spawnParticle", DUST, var1, var2, RED);
        } catch (Throwable var9) {
            try {
                Class var4 = Class.forName("org.bukkit.Particle");
                Enum var5 = Enum.valueOf(var4.asSubclass(Enum.class), "CRIMSON_SPORE");
                call(var0, "spawnParticle", var5, var1, var2, 0.1, 0.2, 0.1, 0.01);
            } catch (Throwable var8) {
                warn("particle rendering", var8);
            }
        }
    }

    static void dustBurst(Object var0, int var1) {
        try {
            Object var2 = call(var0, "getLocation");
            call(var2, "add", 0.0, 1.0, 0.0);
            dust(call(var0, "getWorld"), var2, var1);
        } catch (Throwable var3) {
            warn("dust burst", var3);
        }
    }

    static void sound(Object var0, String var1, float var2, float var3) {
        try {
            Object var4 = call(var0, "getLocation");
            Object var5 = call(var0, "getWorld");
            call(var5, "playSound", var4, var1, var2, var3);
        } catch (Throwable var6) {
            warn("sound " + var1, var6);
        }
    }

    public static void onTick(Object var0) {
        long var1 = System.currentTimeMillis();
        Iterator var3 = THREADS.entrySet().iterator();

        while (var3.hasNext()) {
            CrimsonThreadBridge.ThreadState var4 = (CrimsonThreadBridge.ThreadState)((Entry)var3.next()).getValue();

            try {
                if (var4.marked() && var4.markedUntil <= var1
                    || !var4.marked() && var4.armedAt + 8000L <= var1
                    || !yes(call(var4.caster, "isOnline"))
                    || var4.marked() && !yes(call(var4.target, "isOnline"))) {
                    if (var4.marked() && var4.markedUntil <= var1) {
                        action(var4.caster, "&8Crimson Thread faded");
                        if (var4.target != null) {
                            action(var4.target, "&8Crimson Thread faded");
                        }

                        sound(var4.caster, "minecraft:block.chain.break", 0.45F, 1.3F);
                    }

                    var3.remove();
                }
            } catch (Throwable var6) {
                var3.remove();
                warn("state cleanup", var6);
            }
        }

        COOLDOWNS.entrySet().removeIf(var2 -> var2.getValue() + 120000L < var1);
        CrimsonThreadGlow1866.sync();
    }

    public static void onDeath(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getEntity");
            forget(id(var2));
        } catch (Throwable var3) {
            warn("death cleanup", var3);
        }
    }

    public static void onQuit(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            forget(id(var2));
        } catch (Throwable var3) {
            warn("quit cleanup", var3);
        }
    }

    private static void forget(UUID var0) {
        THREADS.remove(var0);
        THREADS.entrySet().removeIf(var1 -> var0.equals(var1.getValue().targetId));
        CrimsonThreadGlow1866.sync();
    }

    public static void clearAll() {
        CrimsonThreadGlow1866.shutdown();
        THREADS.clear();
        COOLDOWNS.clear();
        LegendaryCueBridge.clearAll();
    }

    public static List<String> updateLore(List<String> var0) {
        if (var0 == null) {
            return null;
        }

        ArrayList var1 = new ArrayList(var0.size() + 1);

        for (String var3 : var0) {
            if (var3.contains("Life Drain")) {
                var1.add("§c3 §7Crimson Thread §8- §7F: mark an enemy, F again to dash");
            } else if (!var3.contains("timed 4.5-heart attack")) {
                var1.add(var3);
            }
        }

        return var1;
    }

    private static final class ThreadState {
        final UUID owner;
        final Object caster;
        final long armedAt;
        UUID targetId;
        Object target;
        long markedUntil;
        boolean dashed;
        int visualStep;

        ThreadState(UUID var1, Object var2, long var3) {
            this.owner = var1;
            this.caster = var2;
            this.armedAt = var3;
        }

        boolean marked() {
            return this.targetId != null;
        }
    }
}
