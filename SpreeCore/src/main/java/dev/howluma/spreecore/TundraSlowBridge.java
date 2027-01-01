package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.ParticleCalls;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class TundraSlowBridge {
    private static final Logger LOG = Logger.getLogger("SpreeCore.TundraSlow");
    private static final Set<String> WARNED = new HashSet<>();
    private static final Map<UUID, TundraSlowBridge.Active> TRACKED = new HashMap<>();
    private static int ticks;
    private static final String MOVE_KEY = "tundra_movement_1845";
    private static final String ATTACK_KEY = "tundra_frost_attack_1839";

    private TundraSlowBridge() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[TundraSlow] " + var0 + ": " + var1, var1);
        }
    }

    private static Object field(Object var0, String var1) throws ReflectiveOperationException {

        for (Class var2 = var0 instanceof Class<?> var3 ? var3 : var0.getClass(); var2 != null; var2 = var2.getSuperclass()) {
            try {
                Field var5 = var2.getDeclaredField(var1);
                var5.setAccessible(true);
                return var5.get(var0 instanceof Class ? null : var0);
            } catch (NoSuchFieldException var4) {
            }
        }

        throw new NoSuchFieldException(var1);
    }

    private static boolean fits(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        } else if (!var0.isPrimitive()) {
            return var0.isInstance(var1);
        } else if (var0 == float.class
            || var0 == double.class
            || var0 == long.class
            || var0 == int.class
            || var0 == short.class
            || var0 == byte.class) {
            return var1 instanceof Number;
        } else {
            return var0 == boolean.class ? var1 instanceof Boolean : var0 == char.class && var1 instanceof Character;
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (ParticleCalls.accepts(var0, var1, var2)) {
            return ParticleCalls.spawn(var0, var1, var2);
        }

        Method var3 = null;
        int var4 = -1;

        for (Method var8 : MethodCache.named(var0.getClass(), var1)) {
            if (var8.getName().equals(var1) && var8.getParameterCount() == var2.length) {
                Class[] var9 = var8.getParameterTypes();
                boolean var10 = true;
                int var11 = 0;

                for (int var12 = 0; var12 < var9.length; var12++) {
                    if (!fits(var9[var12], var2[var12])) {
                        var10 = false;
                        break;
                    }

                    if (var2[var12] != null && var9[var12].equals(var2[var12].getClass())) {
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
        } else {
            return SpreeReflectionFix.invoke(var3, var0, var2);
        }
    }

    private static Object attr(Object var0, String var1) throws ReflectiveOperationException {
        Class var2 = Class.forName("org.bukkit.attribute.Attribute");
        Object var3 = var2.getField(var1).get(null);
        return call(var0, "getAttribute", var3);
    }

    private static Object key(String var0) throws ReflectiveOperationException {
        return Class.forName("org.bukkit.NamespacedKey")
            .getConstructor(String.class, String.class)
            .newInstance("spreecore", var0);
    }

    private static Object modifier(String var0, double var1) throws ReflectiveOperationException {
        Class var3 = Class.forName("org.bukkit.NamespacedKey");
        Class var4 = Class.forName("org.bukkit.attribute.AttributeModifier$Operation");
        Class var5 = Class.forName("org.bukkit.attribute.AttributeModifier");
        Enum var6 = Enum.valueOf(var4.asSubclass(Enum.class), "MULTIPLY_SCALAR_1");
        Constructor var7 = var5.getConstructor(var3, double.class, var4);
        return var7.newInstance(key(var0), var1, var6);
    }

    private static boolean valid(Object var0) {
        try {
            return Boolean.TRUE.equals(call(var0, "isOnline")) && !Boolean.TRUE.equals(call(var0, "isDead"));
        } catch (Throwable var2) {
            return false;
        }
    }

    private static UUID id(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "getUniqueId");
    }

    private static Map<?, ?> table(String var0, String var1) throws ReflectiveOperationException {
        if (field(Class.forName(var0), var1) instanceof Map var3) {
            return var3;
        } else {
            throw new IllegalStateException("Unexpected map: " + var1);
        }
    }

    private static Map<UUID, TundraSlowBridge.Effect> effects(long var0) throws ReflectiveOperationException {
        HashMap<UUID, Effect> var2 = new HashMap<>();
        Map<?, ?> var3 = table("dev.howluma.spreecore.TundraMotionFix", "FROST");

        for (Entry var5 : new ArrayList<>(var3.entrySet())) {
            if (var5.getKey() instanceof UUID var6 && var5.getValue() != null) {
                Object var20 = var5.getValue();
                long var8 = ((Number)field(var20, "expires")).longValue();
                if (var8 > var0) {
                    Object var10 = field(var20, "target");
                    if (var10 != null && valid(var10)) {
                        double var11 = ((Number)field(var20, "fraction")).doubleValue();
                        if (Double.isFinite(var11) && var11 > 0.0) {
                            TundraSlowBridge.Effect var13 = var2.computeIfAbsent(
                                var6, var1 -> new TundraSlowBridge.Effect(var10)
                            );
                            var13.owner = field(var20, "owner");
                            var13.slow = Math.max(var13.slow, Math.min(0.8, var11));
                        }
                    }
                }
            }
        }

        for (String var21 : new String[]{"SLOWED", "BOOSTED"}) {
            Map<?, ?> var22 = table("dev.howluma.spreecore.GlacialRiftBridge", var21);

            for (Entry var23 : new ArrayList<>(var22.entrySet())) {
                if (var23.getKey() instanceof UUID var24 && var23.getValue() != null) {
                    Object var25 = var23.getValue();
                    Object var26 = field(var25, "player");
                    if (var26 != null && valid(var26)) {
                        double var14 = ((Number)field(var25, "fraction")).doubleValue();
                        if (Double.isFinite(var14) && !(var14 <= 0.0)) {
                            TundraSlowBridge.Effect var16 = var2.computeIfAbsent(
                                var24, var1 -> new TundraSlowBridge.Effect(var26)
                            );
                            if (var21.equals("SLOWED")) {
                                if (var16.owner == null) {
                                    var16.owner = field(var25, "owner");
                                }

                                var16.slow = Math.max(var16.slow, Math.min(0.8, var14));
                            } else {
                                var16.boost = Math.max(var16.boost, Math.min(0.8, var14));
                            }
                        }
                    }
                }
            }
        }

        return var2;
    }

    private static Object getModifier(Object var0, Object var1) throws ReflectiveOperationException {
        return call(var0, "getModifier", var1);
    }

    private static void remove(Object var0, String var1, String var2) throws ReflectiveOperationException {
        Object var3 = attr(var0, var1);
        if (var3 != null) {
            Object var4 = getModifier(var3, key(var2));
            if (var4 != null) {
                call(var3, "removeModifier", var4);
            }
        }
    }

    private static void ensure(Object var0, String var1, String var2, double var3) throws ReflectiveOperationException {
        Object var5 = attr(var0, var1);
        if (var5 == null) {
            warn(var1 + " unavailable", new IllegalStateException("Missing attribute on player"));
        } else {
            Object var6 = getModifier(var5, key(var2));
            if (var6 != null) {
                double var7 = ((Number)call(var6, "getAmount")).doubleValue();
                if (Math.abs(var7 - var3) < 1.0E-5) {
                    return;
                }

                call(var5, "removeModifier", var6);
            }

            if (!(Math.abs(var3) <= 1.0E-7)) {
                Object var9 = modifier(var2, var3);
                call(var5, "addTransientModifier", var9);
                if (getModifier(var5, key(var2)) == null) {
                    throw new IllegalStateException("Modifier " + var1 + " was not installed");
                }
            }
        }
    }

    private static void snow(Object var0, int var1) {
        try {
            Class var2 = Class.forName("org.bukkit.Particle");
            Enum var3 = Enum.valueOf(var2.asSubclass(Enum.class), "SNOWFLAKE");
            Object var4 = call(var0, "getLocation");
            call(var4, "add", 0.0, 1.0, 0.0);
            Object var5 = call(var0, "getWorld");
            call(var5, "spawnParticle", var3, var4, var1, 0.3, 0.5, 0.3, 0.02);
        } catch (Throwable var6) {
        }
    }

    private static boolean frozen(UUID var0) throws ReflectiveOperationException {
        return table("dev.howluma.spreecore.TundraMotionFix", "FROZEN").containsKey(var0);
    }

    private static void restoreWalk(UUID var0, Object var1) throws ReflectiveOperationException {
        Object var2 = table("dev.howluma.spreecore.TundraMotionFix", "MOTION").get(var0);
        if (var2 != null) {
            float var3 = ((Number)field(var2, "originalWalk")).floatValue();
            float var4 = ((Number)call(var1, "getWalkSpeed")).floatValue();
            if (Math.abs(var4 - var3) > 1.0E-5F) {
                call(var1, "setWalkSpeed", var3);
            }
        }
    }

    private static void removeAll(Object var0) throws ReflectiveOperationException {
        if (var0 != null) {
            remove(var0, "MOVEMENT_SPEED", "tundra_movement_1845");
            remove(var0, "ATTACK_SPEED", "tundra_frost_attack_1839");
        }
    }

    private static void slowAir(Object var0, double var1, TundraSlowBridge.Active var3) throws ReflectiveOperationException {
        if (!Boolean.TRUE.equals(call(var0, "isOnGround"))
            && !Boolean.TRUE.equals(call(var0, "isFlying"))
            && !Boolean.TRUE.equals(call(var0, "isGliding"))
            && !Boolean.TRUE.equals(call(var0, "isInsideVehicle"))) {
            if (ticks % 2 == 0) {
                Object var4 = call(var0, "getVelocity");
                double var5 = ((Number)call(var4, "getX")).doubleValue();
                double var7 = ((Number)call(var4, "getY")).doubleValue();
                double var9 = ((Number)call(var4, "getZ")).doubleValue();
                double var11 = Math.hypot(var5, var9);
                if (Double.isFinite(var11) && Double.isFinite(var7)) {
                    double var13 = 0.28 * (1.0 - var1);
                    if (!(var11 < var13 + 0.008) && !(var11 > 0.52)) {
                        double var15 = Math.max(var13, var11 * 0.88);
                        if (!(var15 >= var11 - 1.0E-4)) {
                            Class var17 = Class.forName("org.bukkit.util.Vector");
                            Object var18 = var17.getConstructor(double.class, double.class, double.class)
                                .newInstance(var5 * var15 / var11, var7, var9 * var15 / var11);
                            call(var0, "setVelocity", var18);
                        }
                    }
                }
            }
        }
    }

    public static void tick() {
        try {
            long var0 = System.currentTimeMillis();
            ticks++;
            Map<UUID, Effect> var2 = effects(var0);

            for (Entry var4 : var2.entrySet()) {
                UUID var5 = (UUID)var4.getKey();
                TundraSlowBridge.Effect var6 = (TundraSlowBridge.Effect)var4.getValue();
                double var7 = var6.slow > 0.0 ? -var6.slow : var6.boost;
                if (var7 != 0.0) {
                    TundraSlowBridge.Active var9 = TRACKED.get(var5);
                    boolean var10 = var9 == null;
                    if (var10) {
                        var9 = new TundraSlowBridge.Active(var6.player, var7);
                        TRACKED.put(var5, var9);
                    } else {
                        var9.player = var6.player;
                        var9.amount = var7;
                    }

                    try {
                        ensure(var6.player, "MOVEMENT_SPEED", "tundra_movement_1845", var7);
                        if (var6.slow > 0.0) {
                            ensure(var6.player, "ATTACK_SPEED", "tundra_frost_attack_1839", -var6.slow);
                        }

                        if (!frozen(var5)) {
                            restoreWalk(var5, var6.player);
                            if (var6.slow > 0.0) {
                                slowAir(var6.player, var6.slow, var9);
                            }
                        }

                        if (var6.slow > 0.0 && (var10 || ticks % 6 == 0)) {
                            try (OwnParticles.Scope own = OwnParticles.by(var6.owner)) {
                                snow(var6.player, var10 ? 10 : 3);
                            }
                        }
                    } catch (Throwable var13) {
                        warn("apply speed/attack for " + var5, var13);
                    }
                }
            }

            for (Entry var16 : new ArrayList<>(TRACKED.entrySet())) {
                if (!var2.containsKey(var16.getKey())) {
                    try {
                        removeAll(((TundraSlowBridge.Active)var16.getValue()).player);
                    } catch (Throwable var12) {
                        warn("expire status", var12);
                    }

                    TRACKED.remove(var16.getKey());
                }
            }
        } catch (Throwable var14) {
            warn("tick", var14);
        }
    }

    public static void onLeave(Object var0) {
        if (var0 != null) {
            try {
                TundraSlowBridge.Active var1 = TRACKED.remove(id(var0));
                removeAll(var1 == null ? var0 : var1.player);
            } catch (Throwable var2) {
                warn("player cleanup", var2);
            }
        }
    }

    public static void clearAll() {
        for (TundraSlowBridge.Active var1 : new ArrayList<>(TRACKED.values())) {
            try {
                removeAll(var1.player);
            } catch (Throwable var3) {
                warn("shutdown cleanup", var3);
            }
        }

        TRACKED.clear();
        WARNED.clear();
        ticks = 0;
    }

    private static final class Active {
        Object player;
        double amount;
        long nextAirUpdate;

        Active(Object var1, double var2) {
            this.player = var1;
            this.amount = var2;
        }
    }

    private static final class Effect {
        Object player;
        double slow;
        double boost;
        Object owner;

        Effect(Object var1) {
            this.player = var1;
        }
    }
}
