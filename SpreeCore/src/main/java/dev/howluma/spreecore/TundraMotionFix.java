package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Logger;

public final class TundraMotionFix {
    private static final String PREFIX = "[TundraPhysics] ";
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = new HashSet<>();
    private static final Map<UUID, TundraMotionFix.Freeze> FROZEN = new HashMap<>();
    private static final Map<UUID, TundraMotionFix.Frost> FROST = new HashMap<>();
    private static final Map<UUID, Long> NEXT_FROST = new HashMap<>();
    private static final Map<UUID, TundraMotionFix.Motion> MOTION = new HashMap<>();
    private static final String ATTACK_KEY = "tundra_frost_attack_1839";
    private static final String GRAVITY_KEY = "tundra_air_gravity_1839";
    private static final String JUMP_KEY = "tundra_air_jump_1839";
    private static final List<String> KEYS = List.of(
        "tundra_frost_attack_1839", "tundra_air_gravity_1839", "tundra_air_jump_1839"
    );
    private static Object PLUGIN;
    private static Object TASK;

    private TundraMotionFix() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0 + ":" + var1.getClass().getName())) {
            LOG.warning("[TundraPhysics] " + var0 + ": " + var1);
        }
    }

    private static Object field(Object var0, String var1) {
        try {

            for (Class var3 = var0 instanceof Class<?> var2 ? var2 : var0.getClass(); var3 != null; var3 = var3.getSuperclass()) {
                try {
                    Field var4 = var3.getDeclaredField(var1);
                    var4.setAccessible(true);
                    return var4.get(var0 instanceof Class ? null : var0);
                } catch (NoSuchFieldException var5) {
                }
            }
        } catch (ReflectiveOperationException | SecurityException var6) {
            throw new IllegalStateException(var1, var6);
        }

        throw new IllegalStateException("Missing field " + var1);
    }

    private static boolean fits(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        } else if (!var0.isPrimitive()) {
            return var0.isInstance(var1);
        } else if (var0 == boolean.class) {
            return var1 instanceof Boolean;
        } else if (var0 == float.class || var0 == double.class) {
            return var1 instanceof Number;
        } else {
            return var0 != int.class && var0 != long.class && var0 != short.class && var0 != byte.class
                ? var0 == char.class && var1 instanceof Character
                : var1 instanceof Number;
        }
    }

    private static Object invoke(Object var0, String var1, Object... var2) {
        if (var0 == null) {
            throw new IllegalArgumentException("Null receiver for " + var1);
        }

        try {
            Method var3 = null;

            for (Method var7 : MethodCache.named(var0.getClass(), var1)) {
                if (var7.getName().equals(var1) && var7.getParameterCount() == var2.length) {
                    Class[] var8 = var7.getParameterTypes();
                    boolean var9 = true;

                    for (int var10 = 0; var10 < var8.length; var10++) {
                        if (!fits(var8[var10], var2[var10])) {
                            var9 = false;
                            break;
                        }
                    }

                    if (var9) {
                        var3 = var7;
                        break;
                    }
                }
            }

            if (var3 == null) {
                throw new NoSuchMethodException(var0.getClass().getName() + "." + var1 + "/" + var2.length);
            } else {
                return SpreeReflectionFix.invoke(var3, var0, var2);
            }
        } catch (InvocationTargetException var11) {
            throw new IllegalStateException(var1, var11.getCause());
        } catch (ReflectiveOperationException var12) {
            throw new IllegalStateException(var1, var12);
        }
    }

    private static Object optional(Object var0, String var1, Object... var2) {
        try {
            return invoke(var0, var1, var2);
        } catch (RuntimeException var4) {
            return null;
        }
    }

    private static Object shared(String var0, String var1) {
        try {
            return Class.forName(var0).getField(var1).get(null);
        } catch (Exception var3) {
            return null;
        }
    }

    private static Object staticCall(String var0, String var1, Class<?>[] var2, Object... var3) {
        try {
            return Class.forName(var0).getMethod(var1, var2).invoke(null, var3);
        } catch (InvocationTargetException var5) {
            throw new IllegalStateException(var1, var5.getCause());
        } catch (ReflectiveOperationException var6) {
            throw new IllegalStateException(var1, var6);
        }
    }

    private static UUID id(Object var0) {
        return (UUID)invoke(var0, "getUniqueId");
    }

    private static double num(Object var0, String var1) {
        return ((Number)invoke(var0, var1)).doubleValue();
    }

    private static boolean isPlayer(Object var0) {
        if (var0 == null) {
            return false;
        }

        try {
            return Class.forName("org.bukkit.entity.Player").isInstance(var0);
        } catch (ClassNotFoundException var2) {
            return false;
        }
    }

    private static boolean online(Object var0) {
        return !Boolean.FALSE.equals(optional(var0, "isOnline")) && !Boolean.TRUE.equals(optional(var0, "isDead"));
    }

    private static Object plugin(Object var0) {
        return field(var0, "plugin");
    }

    private static Object config(Object var0) {
        return invoke(plugin(var0), "getConfig");
    }

    private static int setting(Object var0, String var1, int var2) {
        int var10000;
        try {
            var10000 = ((Number)invoke(config(var0), "getInt", "legendary.weapons.tundra." + var1, var2)).intValue();
        } catch (Exception var4) {
            return TundraBalance1845.overrideInt(var1, var2);
        }

        return TundraBalance1845.overrideInt(var1, var10000);
    }

    private static Object vector(double var0, double var2, double var4) {
        try {
            return Class.forName("org.bukkit.util.Vector")
                .getConstructor(double.class, double.class, double.class)
                .newInstance(var0, var2, var4);
        } catch (ReflectiveOperationException var7) {
            throw new IllegalStateException("Vector", var7);
        }
    }

    private static Object copyLocation(Object var0) {
        Object var1 = optional(var0, "clone");
        return var1 != null ? var1 : var0;
    }

    private static boolean sameWorld(Object var0, Object var1) {
        return Objects.equals(invoke(var0, "getWorld"), invoke(var1, "getWorld"));
    }

    private static double dist2(Object var0, Object var1) {
        double var2 = num(var0, "getX") - num(var1, "getX");
        double var4 = num(var0, "getY") - num(var1, "getY");
        double var6 = num(var0, "getZ") - num(var1, "getZ");
        return var2 * var2 + var4 * var4 + var6 * var6;
    }

    private static Object withLook(Object var0, Object var1) {
        Object var2 = copyLocation(var0);
        invoke(var2, "setYaw", ((Number)invoke(var1, "getYaw")).floatValue());
        invoke(var2, "setPitch", ((Number)invoke(var1, "getPitch")).floatValue());
        return var2;
    }

    private static void zeroVelocity(Object var0) {
        invoke(var0, "setVelocity", vector(0.0, 0.0, 0.0));
    }

    private static void ensureTicking(Object var0) {
        try {
            if (TASK != null && PLUGIN == plugin(var0)) {
                return;
            }

            PLUGIN = plugin(var0);
            Object var1 = staticCall("org.bukkit.Bukkit", "getScheduler", new Class[0]);
            Class var2 = Class.forName("org.bukkit.plugin.Plugin");
            Class var3 = Class.forName("org.bukkit.scheduler.BukkitScheduler");
            Method var4 = var3.getMethod("runTaskTimer", var2, Runnable.class, long.class, long.class);
            TASK = SpreeReflectionFix.invoke(var4, var1, new Object[]{PLUGIN, (Runnable) TundraMotionFix::tick, 1L, 1L});
        } catch (Throwable var5) {
            warn("tick scheduler", var5);
        }
    }

    private static void cancelTick() {
        Object var0 = TASK;
        TASK = null;
        if (var0 != null) {
            optional(var0, "cancel");
        }
    }

    public static void frostbite(Object var0, Object var1, Object var2) {
        if (isPlayer(var1) && isPlayer(var2) && var1 != var2) {
            try {
                if (!canHit(var1, var2)) {
                    return;
                }

                long var3 = System.currentTimeMillis();
                UUID var5 = id(var1);
                if (var3 < NEXT_FROST.getOrDefault(var5, 0L)) {
                    return;
                }

                int var6 = Math.max(1, Math.min(30, setting(var0, "slow-seconds", 2)));
                int var7 = Math.max(0, Math.min(120, setting(var0, "frostbite-cooldown-seconds", 10)));
                double var8 = Math.min(0.8, Math.max(0.01, setting(var0, "frostbite-slow-percent", 20) / 100.0));
                NEXT_FROST.put(var5, var3 + var7 * 1000L);
                UUID var10 = id(var2);
                FROST.put(var10, new TundraMotionFix.Frost(var2, var3 + var6 * 1000L, var8));
                ensureTicking(var0);
                updateNative();
                LegendaryCueBridge.onFrostbite(var0, var1, var2);
            } catch (Throwable var11) {
                warn("Frostbite activation", var11);
            }
        }
    }

    public static boolean canHit(Object var0, Object var1) {
        if (isPlayer(var0) && isPlayer(var1)) {
            try {
                if (var0 != var1 && !id(var0).equals(id(var1))) {
                    Object var2 = invoke(var0, "getWorld");
                    if (var2 == null || !var2.equals(invoke(var1, "getWorld"))) {
                        return false;
                    }

                    if (!Boolean.TRUE.equals(invoke(var2, "getPVP"))) {
                        return false;
                    }

                    if ("SPECTATOR".equals(String.valueOf(invoke(var1, "getGameMode")))) {
                        return false;
                    }

                    if (Boolean.TRUE.equals(optional(var1, "isInvulnerable"))) {
                        return false;
                    }

                    Object var3 = invoke(var0, "getScoreboard");
                    if (var3 != null) {
                        Object var4 = optional(var3, "getEntryTeam", String.valueOf(invoke(var0, "getName")));
                        if (var4 != null
                            && Boolean.TRUE.equals(optional(var4, "hasEntry", String.valueOf(invoke(var1, "getName"))))
                            && !Boolean.TRUE.equals(optional(var4, "allowFriendlyFire"))) {
                            return false;
                        }
                    }

                    return true;
                } else {
                    return false;
                }
            } catch (Throwable var5) {
                warn("PVP eligibility", var5);
                return false;
            }
        } else {
            return false;
        }
    }

    public static boolean hasFrostbite(Object var0) {
        if (!isPlayer(var0)) {
            return false;
        }

        TundraMotionFix.Frost var1 = FROST.get(id(var0));
        return var1 != null && var1.expires > System.currentTimeMillis();
    }

    public static double legacyAirSlow(Object var0) {
        return 0.0;
    }

    public static void afterTundraHit(Object var0, Object var1, Object var2) {
        if (isPlayer(var2)) {
            try {
                Map var3 = (Map)field(var0, "frozen");
                UUID var4 = id(var2);
                Long var5 = (Long)var3.get(var4);
                if (var5 == null || var5 <= System.currentTimeMillis()) {
                    return;
                }

                TundraMotionFix.Freeze var6 = FROZEN.get(var4);
                if (var6 == null || var6.expires != var5) {
                    lock(var0, var2, var5);
                }

                var3.remove(var4);
            } catch (Throwable var7) {
                warn("Ice Lock", var7);
            }
        }
    }

    public static void applyDeepFreeze(Object var0, Object var1, long var2) {
        if (!isPlayer(var1)) {
            try {
                Method var8 = TundraTierBridge.class
                    .getDeclaredMethod("applyFreezeLegacy", Object.class, Object.class, long.class);
                var8.setAccessible(true);
                var8.invoke(null, var0, var1, var2);
            } catch (Throwable var6) {
                warn("mob freeze", var6);
            }
        } else {
            try {
                long var4 = System.currentTimeMillis() + Math.max(50L, var2);
                lock(var0, var1, var4);
            } catch (Throwable var7) {
                warn("Deep Freeze", var7);
            }
        }
    }

    private static void lock(Object var0, Object var1, long var2) {
        UUID var4 = id(var1);
        TundraMotionFix.Freeze var5 = FROZEN.get(var4);
        if (var5 != null) {
            unlock(var4, var5);
        }

        MOTION.computeIfAbsent(var4, var1x -> new TundraMotionFix.Motion(var1));
        Object var6 = copyLocation(invoke(var1, "getLocation"));
        boolean var7 = Boolean.TRUE.equals(invoke(var1, "hasGravity"));
        TundraMotionFix.Freeze var8 = new TundraMotionFix.Freeze(var1, var6, var7, var2);
        FROZEN.put(var4, var8);
        zeroVelocity(var1);
        invoke(var1, "setGravity", false);
        invoke(var1, "setWalkSpeed", 0.0F);
        ensureTicking(var0);
    }

    public static void onMove(Object var0) {
        try {
            Object var1 = invoke(var0, "getPlayer");
            TundraMotionFix.Freeze var2 = FROZEN.get(id(var1));
            if (var2 == null) {
                return;
            }

            if (var2.expires <= System.currentTimeMillis() || !online(var1)) {
                unlock(id(var1), var2);
                return;
            }

            Object var3 = invoke(var0, "getTo");
            if (var3 == null) {
                return;
            }

            if (!sameWorld(var2.anchor, var3)) {
                unlock(id(var1), var2);
                return;
            }

            if (dist2(var3, var2.anchor) > 1.0E-7) {
                invoke(var0, "setTo", withLook(var2.anchor, var3));
            }
        } catch (Throwable var4) {
            warn("movement lock", var4);
        }
    }

    private static void unlock(UUID var0, TundraMotionFix.Freeze var1) {
        if (FROZEN.remove(var0, var1)) {
            try {
                invoke(var1.player, "setGravity", var1.gravity);
                TundraMotionFix.Motion var2 = MOTION.get(var0);
                if (var2 != null) {
                    invoke(var1.player, "setWalkSpeed", var2.originalWalk);
                    var2.slow = Double.NaN;
                    var2.boost = Double.NaN;
                }
            } catch (Throwable var3) {
                warn("freeze release", var3);
            }
        }
    }

    private static Map<UUID, TundraMotionFix.Zone> zones(String var0) {
        HashMap var1 = new HashMap();

        try {
            if (!(field(Class.forName("dev.howluma.spreecore.GlacialRiftBridge"), var0) instanceof Map<?, ?> var3)) {
                return var1;
            }

            for (Entry var5 : new ArrayList<>(var3.entrySet())) {
                if (var5.getKey() instanceof UUID var6 && var5.getValue() != null) {
                    Object var12 = var5.getValue();
                    Object var8 = field(var12, "player");
                    double var9 = ((Number)field(var12, "fraction")).doubleValue();
                    if (isPlayer(var8) && var9 > 0.0) {
                        var1.put(var6, new TundraMotionFix.Zone(var8, Math.min(0.8, var9)));
                    }
                }
            }
        } catch (Throwable var11) {
            warn("Glacial Rift " + var0, var11);
        }

        return var1;
    }

    private static void updateNative() {
        long var0 = System.currentTimeMillis();
        Map var2 = zones("SLOWED");
        Map var3 = zones("BOOSTED");
        HashSet<UUID> var4 = new HashSet<>(MOTION.keySet());
        var4.addAll(FROST.keySet());
        var4.addAll(var2.keySet());
        var4.addAll(var3.keySet());

        for (UUID var6 : var4) {
            TundraMotionFix.Frost var7 = FROST.get(var6);
            if (var7 != null && (var7.expires <= var0 || !online(var7.target))) {
                FROST.remove(var6, var7);
                var7 = null;
            }

            TundraMotionFix.Zone var8 = (TundraMotionFix.Zone)var2.get(var6);
            TundraMotionFix.Zone var9 = (TundraMotionFix.Zone)var3.get(var6);
            Object var10 = var7 != null
                ? var7.target
                : (
                    var8 != null
                        ? var8.player
                        : (var9 != null ? var9.player : (MOTION.containsKey(var6) ? MOTION.get(var6).player : null))
                );
            if (var10 != null) {
                if (!online(var10)) {
                    endMotion(var6);
                } else {
                    double var11 = Math.max(var7 != null ? var7.fraction : 0.0, var8 != null ? var8.fraction : 0.0);
                    double var13 = var11 > 0.0 ? 0.0 : (var9 != null ? var9.fraction : 0.0);
                    if (var11 != 0.0 || var13 != 0.0) {
                        try {
                            TundraMotionFix.Motion var15 = MOTION.computeIfAbsent(
                                var6, var1 -> new TundraMotionFix.Motion(var10)
                            );
                            if (!Double.isFinite(var15.slow)
                                || !Double.isFinite(var15.boost)
                                || Math.abs(var15.slow - var11) > 1.0E-6
                                || Math.abs(var15.boost - var13) > 1.0E-6) {
                                var15.slow = var11;
                                var15.boost = var13;
                                if (!FROZEN.containsKey(var6)) {
                                    invoke(
                                        var10,
                                        "setWalkSpeed",
                                        (float)Math.max(-1.0, Math.min(1.0, var15.originalWalk * (1.0 - var11 + var13)))
                                    );
                                }

                                setModifier(var10, "ATTACK_SPEED", "tundra_frost_attack_1839", var8 != null ? 0.0 : -var11);
                                double var16 = 1.0 - var11;
                                setModifier(var10, "GRAVITY", "tundra_air_gravity_1839", var16 * var16 - 1.0);
                                setModifier(var10, "JUMP_STRENGTH", "tundra_air_jump_1839", var16 - 1.0);
                                if (var11 > 0.0
                                    && !Boolean.TRUE.equals(optional(var10, "isOnGround"))
                                    && !Boolean.TRUE.equals(optional(var10, "isFlying"))
                                    && !Boolean.TRUE.equals(optional(var10, "isGliding"))
                                    && !Boolean.TRUE.equals(optional(var10, "isInsideVehicle"))) {
                                    Object var18 = invoke(var10, "getVelocity");
                                    invoke(
                                        var10,
                                        "setVelocity",
                                        vector(
                                            num(var18, "getX") * (1.0 - var11),
                                            num(var18, "getY") * (1.0 - var11),
                                            num(var18, "getZ") * (1.0 - var11)
                                        )
                                    );
                                }
                            }
                        } catch (Throwable var19) {
                            warn("native speed", var19);
                        }
                    } else if (!FROZEN.containsKey(var6)) {
                        endMotion(var6);
                    }
                }
            }
        }

        NEXT_FROST.entrySet().removeIf(var2x -> var2x.getValue() < var0 - 60000L);
        TundraSlowBridge.tick();
    }

    private static Object attr(Object var0, String var1) {
        Object var2 = shared("org.bukkit.attribute.Attribute", var1);
        return var2 == null ? null : optional(var0, "getAttribute", var2);
    }

    private static Object attrKey(String var0) {
        try {
            return Class.forName("org.bukkit.NamespacedKey")
                .getConstructor(String.class, String.class)
                .newInstance("spreecore", var0);
        } catch (Throwable var2) {
            warn("modifier key", var2);
            return null;
        }
    }

    private static void setModifier(Object var0, String var1, String var2, double var3) {
        Object var5 = attr(var0, var1);
        if (var5 != null) {
            Object var6 = attrKey(var2);
            if (var6 != null) {
                Object var7 = optional(var5, "getModifier", var6);
                if (var7 != null) {
                    invoke(var5, "removeModifier", var7);
                }

                if (!(Math.abs(var3) < 1.0E-8)) {
                    try {
                        Class var8 = Class.forName("org.bukkit.NamespacedKey");
                        Class var9 = Class.forName("org.bukkit.attribute.AttributeModifier$Operation");
                        Enum var10 = Enum.valueOf(var9, "MULTIPLY_SCALAR_1");
                        Object var11 = Class.forName("org.bukkit.attribute.AttributeModifier")
                            .getConstructor(var8, double.class, var9)
                            .newInstance(var6, var3, var10);
                        invoke(var5, "addTransientModifier", var11);
                        if (optional(var5, "getModifier", var6) == null) {
                            warn("transient " + var1, new IllegalStateException("modifier not installed"));
                        }
                    } catch (Throwable var12) {
                        warn("modifier " + var1, var12);
                    }
                }
            }
        }
    }

    private static void endMotion(UUID var0) {
        TundraMotionFix.Motion var1 = MOTION.remove(var0);
        if (var1 != null) {
            Object var2 = var1.player;

            try {
                if (!FROZEN.containsKey(var0)) {
                    invoke(var2, "setWalkSpeed", var1.originalWalk);
                }

                for (String var4 : List.of("ATTACK_SPEED", "GRAVITY", "JUMP_STRENGTH")) {
                    String var5 = var4.equals("ATTACK_SPEED")
                        ? "tundra_frost_attack_1839"
                        : (var4.equals("GRAVITY") ? "tundra_air_gravity_1839" : "tundra_air_jump_1839");
                    setModifier(var2, var4, var5, 0.0);
                }
            } catch (Throwable var6) {
                warn("motion restoration", var6);
            }
        }
    }

    private static void tick() {
        try {
            long var0 = System.currentTimeMillis();

            for (Entry var3 : new ArrayList<>(FROZEN.entrySet())) {
                UUID var4 = (UUID)var3.getKey();
                TundraMotionFix.Freeze var5 = (TundraMotionFix.Freeze)var3.getValue();
                Object var6 = var5.player;
                if (var0 < var5.expires && online(var6)) {
                    Object var7 = invoke(var6, "getLocation");
                    if (!sameWorld(var5.anchor, var7)) {
                        unlock(var4, var5);
                    } else {
                        zeroVelocity(var6);
                        if (dist2(var5.anchor, var7) > 0.0025) {
                            invoke(var6, "teleport", withLook(var5.anchor, var7));
                        }
                    }
                } else {
                    unlock(var4, var5);
                }
            }

            updateNative();
            if (FROZEN.isEmpty()
                && FROST.isEmpty()
                && MOTION.isEmpty()
                && zones("SLOWED").isEmpty()
                && zones("BOOSTED").isEmpty()) {
                cancelTick();
            }
        } catch (Throwable var8) {
            warn("tick", var8);
        }
    }

    public static void riftModifier(Object var0, String var1, String var2, double var3) {
        if (!"MOVEMENT_SPEED".equals(var1)) {
            try {
                Method var5 = GlacialRiftBridge.class
                    .getDeclaredMethod("installModifierLegacy", Object.class, String.class, String.class, double.class);
                var5.setAccessible(true);
                var5.invoke(null, var0, var1, var2, var3);
            } catch (Throwable var6) {
                warn("rift modifier", var6);
            }
        }
    }

    public static void onCast(Object var0) {
        ensureTicking(var0);
    }

    public static void onLeave(Object var0) {
        if (!isPlayer(var0)) {
            TundraSlowBridge.onLeave(var0);
        } else {
            UUID var1 = id(var0);
            TundraMotionFix.Freeze var2 = FROZEN.get(var1);
            if (var2 != null) {
                unlock(var1, var2);
            }

            FROST.remove(var1);
            NEXT_FROST.remove(var1);
            endMotion(var1);
            TundraSlowBridge.onLeave(var0);
        }
    }

    public static void clearAll() {
        for (Entry var1 : new ArrayList<>(FROZEN.entrySet())) {
            unlock((UUID)var1.getKey(), (TundraMotionFix.Freeze)var1.getValue());
        }

        for (UUID var3 : new ArrayList<>(MOTION.keySet())) {
            endMotion(var3);
        }

        FROST.clear();
        NEXT_FROST.clear();
        MOTION.clear();
        FROZEN.clear();
        cancelTick();
        PLUGIN = null;
        WARNED.clear();
        TundraSlowBridge.clearAll();
    }

    static final class Freeze {
        final Object player;
        final Object anchor;
        final boolean gravity;
        final long expires;

        Freeze(Object var1, Object var2, boolean var3, long var4) {
            this.player = var1;
            this.anchor = var2;
            this.gravity = var3;
            this.expires = var4;
        }
    }

    static final class Frost {
        final Object target;
        final long expires;
        final double fraction;

        Frost(Object var1, long var2, double var4) {
            this.target = var1;
            this.expires = var2;
            this.fraction = var4;
        }
    }

    static final class Motion {
        final Object player;
        final float originalWalk;
        double slow = Double.NaN;
        double boost = Double.NaN;
        boolean appliedAttack;
        boolean appliedGravity;
        boolean appliedJump;

        Motion(Object var1) {
            this.player = var1;
            this.originalWalk = ((Number)TundraMotionFix.invoke(var1, "getWalkSpeed")).floatValue();
        }
    }

    private record Zone(Object player, double fraction) {
    }
}
