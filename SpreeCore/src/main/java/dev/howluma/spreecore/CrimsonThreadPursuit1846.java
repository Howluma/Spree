package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

public final class CrimsonThreadPursuit1846 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.CrimsonThreadPursuit");
    private static boolean warned;

    private CrimsonThreadPursuit1846() {
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static Object field(Object var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    private static void set(Object var0, String var1, Object var2) throws ReflectiveOperationException {
        Field var3 = var0.getClass().getDeclaredField(var1);
        var3.setAccessible(true);
        var3.set(var0, var2);
    }

    private static double n(Object var0, String var1) throws ReflectiveOperationException {
        return ((Number)call(var0, var1)).doubleValue();
    }

    private static void warn(String var0, Throwable var1) {
        if (!warned) {
            warned = true;
            LOG.warning("[CrimsonThread] " + var0 + ": " + var1);
        }
    }

    private static Object plugin(Object var0) throws ReflectiveOperationException {
        Field var1 = var0.getClass().getDeclaredField("plugin");
        var1.setAccessible(true);
        return var1.get(var0);
    }

    private static void later(Object var0, Runnable var1, long var2) throws ReflectiveOperationException {
        Object var4 = Class.forName("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null);
        call(var4, "runTaskLater", plugin(var0), OwnParticles.carry(var1), Math.max(1L, var2));
    }

    private static boolean active(Object var0) throws ReflectiveOperationException {
        Field var1 = CrimsonThreadBridge.class.getDeclaredField("THREADS");
        var1.setAccessible(true);
        Map var2 = (Map)var1.get(null);
        return var2.get((UUID)field(var0, "owner")) == var0;
    }

    private static boolean clearShortPath(
        Object var0, double var1, double var3, double var5, double var7, double var9, double var11
    ) {
        try {
            Method var13 = CrimsonThreadBridge.class
                .getDeclaredMethod(
                    "clearPath",
                    Object.class,
                    double.class,
                    double.class,
                    double.class,
                    double.class,
                    double.class,
                    double.class
                );
            var13.setAccessible(true);
            return Boolean.TRUE.equals(var13.invoke(null, var0, var1, var3, var5, var7, var9, var11));
        } catch (Throwable var14) {
            warn("collision test", var14);
            return false;
        }
    }

    private static void afterimage(Object var0, Object var1, Object var2) {
        try {
            Method var3 = CrimsonThreadBridge.class.getDeclaredMethod("afterimage", Object.class, Object.class, Object.class);
            var3.setAccessible(true);
            var3.invoke(null, var0, var1, plugin(var2));
        } catch (Throwable var4) {
            warn("afterimage", var4);
        }
    }

    private static void cue(Object var0, String var1) {
        CrimsonThreadBridge.action(var0, var1);
    }

    public static void activate(Object var0, Object var1) {
        try {
            if (!active(var1)) {
                return;
            }

            Object var2 = field(var1, "caster");
            Object var3 = field(var1, "target");
            long var4 = (Long)field(var1, "markedUntil");
            if (System.currentTimeMillis() >= var4 || !BaneEligibility1846.canPursue(var2, var3)) {
                cue(var2, "&cCrimson Thread target is no longer available");
                return;
            }

            set(var1, "dashed", true);
            cue(var2, "&4&lTHREADSTEP &8| &7Pursuing your marked opponent!");
            cue(var3, "&c&lTHREADSTEP &8| &7Blood's Bane is dashing toward you!");
            CrimsonThreadBridge.sound(var2, "minecraft:entity.breeze.jump", 0.9F, 0.9F);
            CrimsonThreadBridge.sound(var3, "minecraft:entity.player.attack.sweep", 0.8F, 0.6F);
            try (OwnParticles.Scope own = OwnParticles.by(var2)) {
                afterimage(var2, call(var2, "getLocation"), var0);
            }
            push(var0, var1, 0);
        } catch (Throwable var6) {
            warn("dash activation", var6);
        }
    }

    private static void push(Object var0, Object var1, int var2) {
        try {
            if (!active(var1) || !(Boolean)field(var1, "dashed")) {
                return;
            }

            Object var3 = field(var1, "caster");
            Object var4 = field(var1, "target");
            if (System.currentTimeMillis() >= (Long)field(var1, "markedUntil") || !BaneEligibility1846.canPursue(var3, var4)) {
                return;
            }

            if (var2 >= 150) {
                return;
            }

            Object var5 = call(var3, "getLocation");
            Object var6 = call(var4, "getLocation");
            double var7 = n(var5, "getX");
            double var9 = n(var5, "getY");
            double var11 = n(var5, "getZ");
            double var13 = n(var6, "getX");
            double var15 = n(var6, "getY");
            double var17 = n(var6, "getZ");
            Object var19 = call(var6, "getDirection");
            double var20 = n(var19, "getX");
            double var22 = n(var19, "getZ");
            double var24 = Math.hypot(var20, var22);
            if (var24 < 0.001) {
                var20 = 1.0;
                var22 = 0.0;
                var24 = 1.0;
            }

            double var26 = var22 / var24;
            double var28 = -var20 / var24;
            double var30 = (var7 - var13) * var26 + (var11 - var17) * var28 >= 0.0 ? 1.0 : -1.0;
            double var32 = var13 + var26 * var30 * 1.35;
            double var34 = var17 + var28 * var30 * 1.35;
            double var36 = var32 - var7;
            double var38 = var34 - var11;
            double var40 = Math.hypot(var36, var38);
            if (var40 < 1.6 && Math.abs(var15 - var9) < 2.0) {
                cue(var3, "&4&lTHREADSTEP &8| &7You're in striking range!");
                CrimsonThreadBridge.sound(var3, "minecraft:entity.player.attack.sweep", 0.8F, 1.3F);
                try (OwnParticles.Scope own = OwnParticles.by(var3)) {
                    CrimsonThreadBridge.dustBurst(var3, 12);
                }
                return;
            }

            if (var40 < 0.001) {
                return;
            }

            double var42 = Math.min(1.05, var40);
            double var44 = var36 / var40 * var42;
            double var46 = var38 / var40 * var42;
            double var48 = Math.max(-0.25, Math.min(0.34, (var15 - var9) * 0.13));
            boolean var50 = Boolean.TRUE.equals(call(var3, "isOnGround"));
            double var51 = var50 ? Math.max(0.14, var48) : Math.max(-0.14, var48);
            if (!clearShortPath(var3, var7, var9, var11, var7 + var44, var9 + Math.max(0.0, var51), var11 + var46)) {
                cue(var3, "&cThreadstep stopped: terrain is blocking the path");
                CrimsonThreadBridge.sound(var3, "minecraft:block.chain.break", 0.55F, 1.1F);
                return;
            }

            Class var53 = Class.forName("org.bukkit.util.Vector");
            Object var54 = var53.getConstructor(double.class, double.class, double.class).newInstance(var44, var51, var46);
            call(var3, "setVelocity", var54);
            if (var2 % 4 == 0) {
                try (OwnParticles.Scope own = OwnParticles.by(var3)) {
                    CrimsonThreadBridge.dustBurst(var3, 3);
                }
            }

            later(var0, () -> push(var0, var1, var2 + 1), 1L);
        } catch (Throwable var55) {
            warn("dash movement", var55);
        }
    }
}
