package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.ParticleCalls;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BloodButcherFeedback {
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> PENDING_BLEED_MESSAGES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> BLOODTHIRST_LAST_EFFECT = new ConcurrentHashMap<>();
    private static final String PREFIX = "legendary.weapons.butcherer.";

    private BloodButcherFeedback() {
    }

    private static Class<?> type(String var0) throws ReflectiveOperationException {
        return Class.forName(var0);
    }

    private static Object constant(String var0, String var1) throws ReflectiveOperationException {
        return type(var0).getField(var1).get(null);
    }

    private static Class<?> boxed(Class<?> var0) {
        if (var0 == int.class) {
            return Integer.class;
        } else if (var0 == double.class) {
            return Double.class;
        } else if (var0 == float.class) {
            return Float.class;
        } else if (var0 == long.class) {
            return Long.class;
        } else if (var0 == boolean.class) {
            return Boolean.class;
        } else if (var0 == short.class) {
            return Short.class;
        } else {
            return var0 == byte.class ? Byte.class : var0;
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (ParticleCalls.accepts(var0, var1, var2)) {
            return ParticleCalls.spawn(var0, var1, var2);
        }

        Method var3 = null;

        for (Method var7 : MethodCache.named(var0.getClass(), var1)) {
            if (var7.getName().equals(var1) && var7.getParameterCount() == var2.length) {
                boolean var8 = true;
                Class[] var9 = var7.getParameterTypes();

                for (int var10 = 0; var10 < var9.length; var10++) {
                    if (var2[var10] == null) {
                        if (var9[var10].isPrimitive()) {
                            var8 = false;
                        }
                    } else if (!boxed(var9[var10]).isAssignableFrom(var2[var10].getClass())) {
                        var8 = false;
                        break;
                    }
                }

                if (var8) {
                    var3 = var7;
                    break;
                }
            }
        }

        if (var3 == null) {
            throw new NoSuchMethodException(var0.getClass().getName() + "." + var1 + "/" + var2.length);
        }

        try {
            return SpreeReflectionFix.invoke(var3, var0, var2);
        } catch (InvocationTargetException var11) {
            throw new ReflectiveOperationException(var1, var11.getCause());
        }
    }

    private static Object call0(Object var0, String var1) throws ReflectiveOperationException {
        return call(var0, var1);
    }

    private static void warn(String var0, Exception var1) {
        if (WARNED.add(var0)) {
            System.err.println("[SpreeCore/BloodButcherFX] " + var0 + ": " + var1);
        }
    }

    private static void action(Object var0, String var1) throws ReflectiveOperationException {
        SpreeReflectionFix.invoke(
            type("dev.howluma.spreecore.Text").getMethod("action", type("org.bukkit.entity.Player"), String.class),
            null,
            new Object[]{var0, var1}
        );
    }

    private static boolean isPlayer(Object var0) throws ReflectiveOperationException {
        return type("org.bukkit.entity.Player").isInstance(var0);
    }

    private static UUID id(Object var0) throws ReflectiveOperationException {
        return (UUID)call0(var0, "getUniqueId");
    }

    private static String name(Object var0) throws ReflectiveOperationException {
        return String.valueOf(call0(var0, "getName"));
    }

    private static Object location(Object var0) throws ReflectiveOperationException {
        return call0(var0, "getLocation");
    }

    private static Object world(Object var0) throws ReflectiveOperationException {
        return call0(var0, "getWorld");
    }

    private static double coordinate(Object var0, String var1) throws ReflectiveOperationException {
        return ((Number)call0(var0, var1)).doubleValue();
    }

    private static Object at(Object var0, double var1, double var3, double var5) throws ReflectiveOperationException {
        return type("org.bukkit.Location")
            .getConstructor(type("org.bukkit.World"), double.class, double.class, double.class)
            .newInstance(var0, var1, var3, var5);
    }

    private static void sound(Object var0, Object var1, String var2, float var3, float var4) throws ReflectiveOperationException {
        call(var0, "playSound", var1, constant("org.bukkit.Sound", var2), var3, var4);
    }

    private static void dust(Object var0, Object var1, int var2, double var3, int var5, int var6, int var7, float var8) throws ReflectiveOperationException {
        Object var9 = constant("org.bukkit.Particle", "DUST");
        Object var10 = SpreeReflectionFix.invoke(
            type("org.bukkit.Color").getMethod("fromRGB", int.class, int.class, int.class),
            null,
            new Object[]{var5, var6, var7}
        );
        Object var11 = type("org.bukkit.Particle$DustOptions")
            .getConstructor(type("org.bukkit.Color"), float.class)
            .newInstance(var10, var8);
        call(var0, "spawnParticle", var9, var1, var2, var3, var3, var3, 0.0, var11);
    }

    private static void particle(Object var0, Object var1, String var2, int var3, double var4, double var6, double var8) throws ReflectiveOperationException {
        call(var0, "spawnParticle", constant("org.bukkit.Particle", var2), var1, var3, var4, var6, var8, 0.0);
    }

    private static void broadcast(Object var0, String var1, double var2, Object var4) throws ReflectiveOperationException {
        if (!(var2 <= 0.0)) {
            Object var5 = location(var0);
            Object var6 = world(var0);

            for (Object var9 : (Collection)call(var6, "getNearbyEntities", var5, var2, var2, var2)) {
                if (var9 != var4 && isPlayer(var9)) {
                    action(var9, var1);
                }
            }
        }
    }

    public static boolean claimPassiveCue(UUID var0, long var1, long var3) {
        if (var3 <= 0L) {
            return true;
        }

        Long var5 = BLOODTHIRST_LAST_EFFECT.get(var0);
        if (var5 != null && var1 >= var5 && var1 - var5 < var3) {
            return false;
        }

        BLOODTHIRST_LAST_EFFECT.put(var0, var1);
        if (BLOODTHIRST_LAST_EFFECT.size() > 2048) {
            BLOODTHIRST_LAST_EFFECT.entrySet().removeIf(var2 -> var1 - var2.getValue() > 120000L);
        }

        return true;
    }

    public static void bleedStart(Object var0) {
        LegendaryFx216.entity(var0, "blood_bleed");

        try {
            long var1 = System.currentTimeMillis();
            PENDING_BLEED_MESSAGES.put(id(var0), var1);
            Object var3 = world(var0);
            Object var4 = location(var0);
            double var5 = coordinate(var4, "getX");
            double var7 = coordinate(var4, "getY");
            double var9 = coordinate(var4, "getZ");
            sound(var3, var4, "ENTITY_PLAYER_ATTACK_CRIT", 1.25F, 0.62F);
            sound(var3, var4, "ENTITY_WITHER_HURT", 0.9F, 1.35F);
            dust(var3, at(var3, var5, var7 + 1.15, var9), 22, 0.58, 174, 12, 37, 1.25F);
            if (isPlayer(var0)) {
                action(var0, "&4&lBLEEDING! &c-1 true heart in 2s and 4s");
            }
        } catch (Exception var11) {
            warn("bleed start", var11);
        }
    }

    public static void confirmBleed(Object var0, Object var1) {
        try {
            UUID var2 = id(var1);
            Long var3 = PENDING_BLEED_MESSAGES.remove(var2);
            if (var3 == null || System.currentTimeMillis() - var3 > 350L) {
                return;
            }

            action(var0, "&4&lBLEED APPLIED! &c" + name(var1) + " is bleeding");
        } catch (Exception var4) {
            warn("bleed attacker notification", var4);
        }
    }

    public static void bleedPulse(Object var0) {
        LegendaryFx216.entity(var0, "blood_bleed");

        try {
            Object var1 = world(var0);
            Object var2 = location(var0);
            double var3 = coordinate(var2, "getX");
            double var5 = coordinate(var2, "getY");
            double var7 = coordinate(var2, "getZ");
            sound(var1, var2, "ENTITY_PLAYER_HURT", 0.75F, 0.7F);
            dust(var1, at(var1, var3, var5 + 1.0, var7), 12, 0.4, 139, 10, 28, 0.95F);
            if (isPlayer(var0)) {
                action(var0, "&cBleeding &8• &4-1 true heart");
            }
        } catch (Exception var9) {
            warn("bleed pulse", var9);
        }
    }

    public static void bloodRush(Object var0, double var1) {
        LegendaryFx216.entity(var0, "blood_rush");

        try {
            Object var3 = world(var0);
            Object var4 = location(var0);
            double var5 = coordinate(var4, "getX");
            double var7 = coordinate(var4, "getY");
            double var9 = coordinate(var4, "getZ");
            sound(var3, var4, "ENTITY_EVOKER_PREPARE_SUMMON", 1.45F, 0.58F);
            sound(var3, var4, "BLOCK_RESPAWN_ANCHOR_CHARGE", 1.3F, 0.88F);

            for (int var11 = 0; var11 < 24; var11++) {
                double var12 = var11 * Math.PI / 12.0;
                double var14 = 0.75;
                double var16 = 0.2 + var11 % 8 * 0.26;
                dust(
                    var3,
                    at(var3, var5 + Math.cos(var12) * var14, var7 + var16, var9 + Math.sin(var12) * var14),
                    2,
                    0.07,
                    195,
                    19,
                    48,
                    1.5F
                );
            }

            dust(var3, at(var3, var5, var7 + 1.0, var9), 22, 0.38, 255, 73, 75, 1.25F);
            action(var0, "&4&lBLOOD RUSH! &cStrength III &7| &c-5 hearts");
            broadcast(var0, "&c" + name(var0) + " &4activated &lBLOOD RUSH!", var1, var0);
        } catch (Exception var18) {
            warn("blood rush", var18);
        }
    }

    public static void bloodthirst(Object var0, Object var1, double var2, int var4) {
        if (!(var2 <= 0.0)) {
            try {
                if (!claimPassiveCue(id(var0), System.currentTimeMillis(), Math.max(0, var4))) {
                    return;
                }

                Object var5 = world(var0);
                Object var6 = location(var0);
                Object var7 = location(var1);
                double var8 = coordinate(var6, "getX");
                double var10 = coordinate(var6, "getY") + 1.1;
                double var12 = coordinate(var6, "getZ");
                double var14 = coordinate(var7, "getX");
                double var16 = coordinate(var7, "getY") + 1.1;
                double var18 = coordinate(var7, "getZ");

                for (int var20 = 1; var20 <= 7; var20++) {
                    double var21 = var20 / 8.0;
                    dust(
                        var5,
                        at(
                            var5,
                            var14 + (var8 - var14) * var21,
                            var16 + (var10 - var16) * var21,
                            var18 + (var12 - var18) * var21
                        ),
                        1,
                        0.055,
                        186,
                        13,
                        54,
                        1.15F
                    );
                }

                dust(var5, at(var5, var8, var10, var12), 9, 0.34, 247, 58, 91, 1.0F);
                particle(var5, at(var5, var8, var10, var12), "HEART", 2, 0.35, 0.3, 0.35);
                sound(var5, var7, "BLOCK_AMETHYST_BLOCK_CHIME", 1.1F, 0.65F);
                action(var0, String.format(Locale.US, "&4&lBLOODTHIRST &c+%.2f hearts", var2 / 2.0));
                if (isPlayer(var1)) {
                    action(var1, "&4&lBLOODTHIRST! &cYour health was siphoned");
                }
            } catch (Exception var23) {
                warn("bloodthirst", var23);
            }
        }
    }

    public static void crimsonCast(Object var0, double var1) {
        LegendaryFx216.entity(var0, "crimson_thread");

        try {
            Object var3 = world(var0);
            Object var4 = location(var0);
            sound(var3, var4, "ENTITY_PLAYER_ATTACK_SWEEP", 1.7F, 0.55F);
            sound(var3, var4, "ENTITY_WITHER_SHOOT", 1.2F, 0.86F);
            broadcast(var0, "&c" + name(var0) + " &4used &lCRIMSON CLEAVE!", var1, var0);
            Object var5 = call0(call0(var0, "getEyeLocation"), "getDirection");
            double var6 = coordinate(var5, "getX");
            double var8 = coordinate(var5, "getZ");
            double var10 = Math.hypot(var6, var8);
            if (var10 < 1.0E-4) {
                return;
            }

            var6 /= var10;
            var8 /= var10;
            double var12 = coordinate(var4, "getX");
            double var14 = coordinate(var4, "getY") + 1.1;
            double var16 = coordinate(var4, "getZ");

            for (int var18 = -6; var18 <= 6; var18++) {
                double var19 = var18 * Math.PI / 22.0;
                double var21 = var6 * Math.cos(var19) - var8 * Math.sin(var19);
                double var23 = var6 * Math.sin(var19) + var8 * Math.cos(var19);
                double var25 = 2.0 + 2.0 * Math.cos(var19);
                Object var27 = at(var3, var12 + var21 * var25, var14 + 0.25 * Math.cos(var19 * 2.0), var16 + var23 * var25);
                particle(var3, var27, "SWEEP_ATTACK", 1, 0.0, 0.0, 0.0);
                dust(var3, var27, 5, 0.14, 213, 12, 44, 1.65F);
            }
        } catch (Exception var28) {
            warn("crimson cleave cast", var28);
        }
    }

    public static void crimsonHit(Object var0) {
        LegendaryFx216.entity(var0, "crimson_thread");

        try {
            Object var1 = world(var0);
            Object var2 = location(var0);
            double var3 = coordinate(var2, "getX");
            double var5 = coordinate(var2, "getY");
            double var7 = coordinate(var2, "getZ");
            sound(var1, var2, "ENTITY_PLAYER_ATTACK_STRONG", 1.2F, 0.64F);
            dust(var1, at(var1, var3, var5 + 1.0, var7), 20, 0.48, 206, 18, 51, 1.25F);
            particle(var1, at(var1, var3, var5 + 1.0, var7), "DAMAGE_INDICATOR", 9, 0.35, 0.35, 0.35);
            if (isPlayer(var0)) {
                action(var0, "&4&lCRIMSON CLEAVE! &c-4 true hearts");
            }
        } catch (Exception var9) {
            warn("crimson cleave victim", var9);
        }
    }
}
