package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.logging.Logger;

public final class GlacialRiftBridge {
    private static final String ROOT = "legendary.weapons.tundra.";
    private static final String SLOW_MOVE = "glacial_rift_slow_movement";
    private static final String SLOW_ATTACK = "glacial_rift_slow_attack";
    private static final String BOOST_MOVE = "glacial_rift_frostwalker";
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, GlacialRiftBridge.Rift> ACTIVE = new LinkedHashMap<>();
    private static final Map<UUID, GlacialRiftBridge.Affected> SLOWED = new HashMap<>();
    private static final Map<UUID, GlacialRiftBridge.Affected> BOOSTED = new HashMap<>();
    private static final Map<UUID, Double> AIR_ADJUSTED = new HashMap<>();
    private static Object ticker;
    private static volatile LongSupplier CLOCK = System::currentTimeMillis;
    private static final Object DUST_DATA = dustData();

    private GlacialRiftBridge() {
    }

    private static Class<?> cls(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    private static boolean accepts(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        } else {
            return !var0.isPrimitive()
                ? var0.isInstance(var1)
                : var0 == boolean.class && var1 instanceof Boolean
                    || var0 == int.class && var1 instanceof Integer
                    || var0 == long.class && (var1 instanceof Long || var1 instanceof Integer)
                    || var0 == float.class && (var1 instanceof Float || var1 instanceof Integer)
                    || var0 == double.class && (var1 instanceof Double || var1 instanceof Float || var1 instanceof Integer);
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (var0 == null) {
            throw new NullPointerException("null receiver: " + var1);
        }

        Method var3 = null;
        int var4 = Integer.MIN_VALUE;

        for (Method var8 : MethodCache.named(var0.getClass(), var1)) {
            if (var8.getName().equals(var1) && var8.getParameterCount() == var2.length) {
                Class[] var9 = var8.getParameterTypes();
                boolean var10 = true;
                byte var11 = 0;

                for (int var12 = 0; var12 < var9.length; var12++) {
                    if (!accepts(var9[var12], var2[var12])) {
                        var10 = false;
                        break;
                    }

                    if (var2[var12] != null && var9[var12].equals(var2[var12].getClass())) {
                        var11 += 4;
                    } else if (var2[var12] != null && var9[var12].isInterface()) {
                        var11 += 2;
                    }
                }

                if (var10 && var11 > var4) {
                    var3 = var8;
                    var4 = var11;
                }
            }
        }

        if (var3 == null) {
            throw new NoSuchMethodException(var0.getClass().getName() + "." + var1 + "/" + var2.length);
        } else {
            return SpreeReflectionFix.invoke(var3, var0, var2);
        }
    }

    private static Object plugin(Object var0) throws ReflectiveOperationException {
        Field var1 = var0.getClass().getDeclaredField("plugin");
        var1.setAccessible(true);
        return var1.get(var0);
    }

    private static Object config(Object var0) throws ReflectiveOperationException {
        return call(plugin(var0), "getConfig");
    }

    private static double number(Object var0, String var1, double var2, double var4, double var6) {
        double var10000;
        try {
            var10000 = Math.max(
                var4, Math.min(var6, ((Number)call(var0, "getDouble", "legendary.weapons.tundra." + var1, var2)).doubleValue())
            );
        } catch (Exception var9) {
            return TundraBalance1845.overrideDouble(var1, var2);
        }

        return TundraBalance1845.overrideDouble(var1, var10000);
    }

    private static UUID id(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "getUniqueId");
    }

    private static double pos(Object var0, String var1) throws ReflectiveOperationException {
        return ((Number)call(var0, var1)).doubleValue();
    }

    private static void warn(String var0, Throwable var1) {
        String var2 = var0 + ":" + var1.getClass().getName();
        if (WARNED.add(var2)) {
            LOG.warning("[Glacial Rift] " + var0 + ": " + var1);
        }
    }

    private static void action(Object var0, String var1) {
        try {
            Method var2 = cls("dev.howluma.spreecore.Text").getMethod("action", cls("org.bukkit.entity.Player"), String.class);
            SpreeReflectionFix.invoke(var2, null, new Object[]{var0, var1});
        } catch (Exception var3) {
        }
    }

    private static Object symbol(String var0, String var1) throws ReflectiveOperationException {
        return cls(var0).getField(var1).get(null);
    }

    private static Object soundSymbol(String var0) throws ReflectiveOperationException {
        return symbol("org.bukkit.Sound", var0);
    }

    private static void sound(Object var0, Object var1, String var2, float var3, float var4) {
        try {
            call(var0, "playSound", var1, soundSymbol(var2), var3, var4);
        } catch (Exception var6) {
        }
    }

    private static Object at(Object var0, double var1, double var3, double var5) throws ReflectiveOperationException {
        return call(call(var0, "clone"), "add", var1, var3, var5);
    }

    private static void particle(Object var0, Object var1, String var2, int var3, double var4, Object var6) {
        try {
            Object var7 = symbol("org.bukkit.Particle", var2);
            SpreeReflectionFix.spawnParticle(
                var0, "spawnParticle", new Object[]{var7, var1, var3, var4, var4, var4, 0.002, var6}
            );
        } catch (Exception var8) {
            warn("particle " + var2, var8);
        }
    }

    private static Object dustData() {
        try {
            Class var0 = cls("org.bukkit.Color");
            Class var1 = cls("org.bukkit.Particle$DustOptions");
            Object var2 = var0.getMethod("fromRGB", int.class, int.class, int.class).invoke(null, 69, 202, 249);
            return var1.getConstructor(var0, float.class).newInstance(var2, 0.75F);
        } catch (Exception var3) {
            return null;
        }
    }

    public static void cast(Object var0, Object var1) {
        label39: {
            label38: {
                try {
                    long var2 = CLOCK.getAsLong();
                    UUID var4 = id(var1);
                    long var5 = COOLDOWNS.getOrDefault(var4, 0L);
                    if (var5 > var2) {
                        action(var1, "&b&lGLACIAL RIFT &8| &7Cooldown: &f" + (int)Math.ceil((var5 - var2) / 1000.0) + "s");
                        break label39;
                    }

                    if (!Boolean.TRUE.equals(call(var1, "isOnline"))) {
                        break label38;
                    }

                    Object var7 = call(var1, "getWorld");
                    Object var8 = config(var0);
                    int var9 = (int)number(var8, "glacial-rift-cooldown-seconds", 65.0, 5.0, 300.0);
                    GlacialRiftBridge.Rift var10 = new GlacialRiftBridge.Rift(var0, var1, var7, var4, var2, var8);
                    Object var11 = call(var1, "getLocation");
                    addSample(var10, var11, var2);
                    GlacialRiftBridge.Rift var12 = ACTIVE.put(var4, var10);

                    try {
                        ensureTicking(var0);
                    } catch (Throwable var14) {
                        ACTIVE.remove(var4);
                        if (var12 != null) {
                            ACTIVE.put(var4, var12);
                        }

                        throw var14;
                    }

                    COOLDOWNS.put(var4, var2 + var9 * 1000L);
                    action(
                        var1, "&b&lGLACIAL RIFT &8| &7Frozen trail active for &f" + (int)((var10.endsAt - var2) / 1000L) + "s"
                    );
                    sound(var7, var11, "BLOCK_GLASS_BREAK", 0.9F, 0.7F);
                    sound(var7, var11, "BLOCK_AMETHYST_BLOCK_CHIME", 0.7F, 1.2F);
                } catch (Throwable var15) {
                    warn("activation", var15);
                }

                TundraMotionFix.onCast(var0);
                return;
            }

            TundraMotionFix.onCast(var0);
            return;
        }

        TundraMotionFix.onCast(var0);
    }

    private static void ensureTicking(Object var0) throws ReflectiveOperationException {
        if (ticker == null) {
            Object var1 = cls("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null);
            Object var2 = plugin(var0);
            ticker = call(var1, "runTaskTimer", var2, (Runnable) GlacialRiftBridge::tick, 0L, 2L);
        }
    }

    private static void stopTicking() {
        Object var0 = ticker;
        ticker = null;
        if (var0 != null) {
            try {
                call(var0, "cancel");
            } catch (Exception var2) {
                warn("cancel timer", var2);
            }
        }
    }

    private static boolean online(Object var0, Object var1) {
        try {
            return Boolean.TRUE.equals(call(var0, "isOnline")) && var1.equals(call(var0, "getWorld"));
        } catch (Exception var3) {
            return false;
        }
    }

    private static void addSample(GlacialRiftBridge.Rift var0, Object var1, long var2) throws ReflectiveOperationException {
        double var4 = pos(var1, "getX");
        double var6 = pos(var1, "getY");
        double var8 = pos(var1, "getZ");
        if (var0.sampled) {
            double var10 = var6 - var0.lastY;
            double var12 = Math.hypot(var4 - var0.lastX, var8 - var0.lastZ);
            if (var12 < 0.55 && Math.abs(var10) < 1.8) {
                GlacialRiftBridge.Node var14 = var0.nodes.peekLast();
                if (var14 != null) {
                    var14.expires = var2 + var0.lingerMillis;
                    GlacialRiftTrail1841.pin(var0);
                    return;
                }
            }

            if (var12 > 0.65 && var12 <= 5.0 && Math.abs(var10) < 2.5) {
                int var24 = Math.min(8, (int)Math.ceil(var12 / 0.65));
                double var15 = var0.lastX;
                double var17 = var0.lastY;
                double var19 = var0.lastZ;

                for (int var21 = 1; var21 < var24; var21++) {
                    double var22 = (double)var21 / var24;
                    addNode(
                        var0,
                        var15 + (var4 - var15) * var22,
                        var17 + (var6 - var17) * var22,
                        var19 + (var8 - var19) * var22,
                        var2
                    );
                }
            }
        }

        addNode(var0, var4, var6, var8, var2);
        var0.lastX = var4;
        var0.lastY = var6;
        var0.lastZ = var8;
        var0.sampled = true;
        GlacialRiftTrail1841.pin(var0);
    }

    private static void addNode(GlacialRiftBridge.Rift var0, double var1, double var3, double var5, long var7) {
        var0.nodes.addLast(new GlacialRiftBridge.Node(var1, var3, var5, var7 + var0.lingerMillis));

        while (var0.nodes.size() > 450) {
            var0.nodes.removeFirst();
        }

        draw(var0, var1, var3, var5, true);
    }

    private static void draw(GlacialRiftBridge.Rift var0, double var1, double var3, double var5, boolean var7) {
        try {
            Object var8 = call(var0.owner, "getLocation");
            double var9 = var1 - pos(var8, "getX");
            double var11 = var5 - pos(var8, "getZ");
            if (var9 * var9 + var11 * var11 > 8100.0) {
                return;
            }

            Object var13 = at(var8, var1 - pos(var8, "getX"), var3 - pos(var8, "getY") + 0.1, var5 - pos(var8, "getZ"));
            if (DUST_DATA != null) {
                particle(var0.world, var13, "DUST", var7 ? 2 : 1, 0.18, DUST_DATA);
                if (var7) {
                    particle(var0.world, at(var13, 0.7, 0.0, -0.45), "DUST", 1, 0.08, DUST_DATA);
                    particle(var0.world, at(var13, -0.65, 0.0, 0.55), "DUST", 1, 0.08, DUST_DATA);
                }
            }

            particle(var0.world, var13, "SNOWFLAKE", var7 ? 3 : 1, var7 ? 0.45 : 0.2, null);
        } catch (Exception var14) {
            warn("render frost", var14);
        }
    }

    private static boolean inside(GlacialRiftBridge.Rift var0, Object var1) throws ReflectiveOperationException {
        Object var2 = call(var1, "getLocation");
        double var3 = pos(var2, "getX");
        double var5 = pos(var2, "getY");
        double var7 = pos(var2, "getZ");
        double var9 = var0.radius * var0.radius;

        for (GlacialRiftBridge.Node var12 : var0.nodes) {
            if (var5 >= var12.y - 1.0 && var5 <= var12.y + 2.7) {
                double var13 = var12.x - var3;
                double var15 = var12.z - var7;
                if (var13 * var13 + var15 * var15 <= var9) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean hasPermissionToChill(GlacialRiftBridge.Rift var0, Object var1) {
        try {
            return TundraTierBridge.canHitPlayer(var0.owner, var1);
        } catch (Exception var3) {
            warn("PVP check", var3);
            return false;
        }
    }

    private static void tick() {
        try {
            tickInternal();
        } catch (Throwable var1) {
            warn("tick", var1);
            clearAll();
        }
    }

    private static void tickInternalLegacy() throws ReflectiveOperationException {
        long var0 = CLOCK.getAsLong();
        HashMap<UUID, Affected> var2 = new HashMap<>();
        HashMap<UUID, Affected> var3 = new HashMap<>();
        Iterator var4 = ACTIVE.entrySet().iterator();

        while (var4.hasNext()) {
            GlacialRiftBridge.Rift var5 = (GlacialRiftBridge.Rift)((Entry)var4.next()).getValue();
            if (var0 <= var5.endsAt && online(var5.owner, var5.world)) {
                addSample(var5, call(var5.owner, "getLocation"), var0);
            }

            while (!var5.nodes.isEmpty() && var5.nodes.peekFirst().expires <= var0) {
                var5.nodes.removeFirst();
            }

            if (var5.nodes.isEmpty() && var0 > var5.endsAt) {
                var4.remove();
            } else if (!var5.nodes.isEmpty()) {
                if (++var5.visualCursor % 2 == 0) {
                    int var6 = 0;

                    for (GlacialRiftBridge.Node var8 : var5.nodes) {
                        if ((var6++ + var5.visualCursor) % 9 == 0 && var6 < 450) {
                            draw(var5, var8.x, var8.y, var8.z, false);
                        }
                    }
                }

                if (online(var5.owner, var5.world) && var5.buffFraction > 0.0 && inside(var5, var5.owner)) {
                    var3.put(var5.ownerId, new GlacialRiftBridge.Affected(var5.owner, var5.buffFraction));
                }

                Collection var16 = (Collection)call(var5.world, "getPlayers");
                HashSet var17 = new HashSet();

                for (Object var9 : var16) {
                    if (var9 != var5.owner
                        && online(var9, var5.world)
                        && hasPermissionToChill(var5, var9)
                        && inside(var5, var9)) {
                        UUID var10 = id(var9);
                        var17.add(var10);
                        GlacialRiftBridge.Affected var11 = (GlacialRiftBridge.Affected)var2.get(var10);
                        if (var11 == null || var11.fraction < var5.slowFraction) {
                            var2.put(var10, new GlacialRiftBridge.Affected(var9, var5.slowFraction));
                        }

                        long var12 = var5.entered.computeIfAbsent(var10, var2x -> var0);
                        if (var0 - var12 >= var5.dwellMillis && !var5.frozen.contains(var10)) {
                            try {
                                TundraTierBridge.applyFreeze(var5.manager, var9, var5.freezeMillis);
                                var5.frozen.add(var10);
                                action(var9, "&b&lDEEP FREEZE &8| &7Trapped in Glacial Rift!");
                                sound(var5.world, call(var9, "getLocation"), "BLOCK_GLASS_BREAK", 0.8F, 0.55F);
                            } catch (Exception var15) {
                                warn("deep freeze", var15);
                            }
                        }
                    }
                }

                var5.entered.keySet().retainAll(var17);
            }
        }

        var2.entrySet().removeIf(var0x -> FrostbiteBridge.isAffected(((GlacialRiftBridge.Affected)var0x.getValue()).player));
        synchronizeModifiers(SLOWED, var2, "glacial_rift_slow_movement", "glacial_rift_slow_attack");
        synchronizeModifiers(BOOSTED, var3, "glacial_rift_frostwalker", null);
        if (ACTIVE.isEmpty()) {
            stopTicking();
        }
    }

    private static Object key(String var0) throws ReflectiveOperationException {
        return cls("org.bukkit.NamespacedKey").getConstructor(String.class, String.class).newInstance("spreecore", var0);
    }

    private static Object attribute(Object var0, String var1) throws ReflectiveOperationException {
        return call(var0, "getAttribute", symbol("org.bukkit.attribute.Attribute", var1));
    }

    private static void removeModifier(Object var0, String var1, String var2) throws ReflectiveOperationException {
        Object var3 = attribute(var0, var1);
        if (var3 != null) {
            Collection var4 = (Collection)call(var3, "getModifiers");

            for (Object var6 : new ArrayList(var4)) {
                if (("spreecore:" + var2).equals(String.valueOf(call(var6, "getKey")))) {
                    Method var7 = cls("org.bukkit.attribute.AttributeInstance")
                        .getMethod("removeModifier", cls("org.bukkit.attribute.AttributeModifier"));
                    SpreeReflectionFix.invoke(var7, var3, new Object[]{var6});
                }
            }
        }
    }

    private static void installModifierLegacy(Object var0, String var1, String var2, double var3) throws ReflectiveOperationException {
        Object var5 = attribute(var0, var1);
        if (var5 != null) {
            removeModifier(var0, var1, var2);
            Object var6 = symbol("org.bukkit.attribute.AttributeModifier$Operation", "MULTIPLY_SCALAR_1");
            Object var7 = cls("org.bukkit.attribute.AttributeModifier")
                .getConstructor(
                    cls("org.bukkit.NamespacedKey"), double.class, cls("org.bukkit.attribute.AttributeModifier$Operation")
                )
                .newInstance(key(var2), var3, var6);
            Method var8 = cls("org.bukkit.attribute.AttributeInstance")
                .getMethod("addTransientModifier", cls("org.bukkit.attribute.AttributeModifier"));
            SpreeReflectionFix.invoke(var8, var5, new Object[]{var7});
        }
    }

    private static void clearModifierPair(Object var0, String var1, String var2) throws ReflectiveOperationException {
        removeModifier(var0, "MOVEMENT_SPEED", var1);
        if (var2 != null) {
            removeModifier(var0, "ATTACK_SPEED", var2);
        }
    }

    private static void synchronizeModifiers(
        Map<UUID, GlacialRiftBridge.Affected> var0, Map<UUID, GlacialRiftBridge.Affected> var1, String var2, String var3
    ) {
        Iterator var4 = var0.entrySet().iterator();

        while (var4.hasNext()) {
            Entry var5 = (Entry)var4.next();
            GlacialRiftBridge.Affected var6 = (GlacialRiftBridge.Affected)var1.get(var5.getKey());
            if (var6 == null || !(Math.abs(var6.fraction - ((GlacialRiftBridge.Affected)var5.getValue()).fraction) < 1.0E-6)) {
                try {
                    clearModifierPair(((GlacialRiftBridge.Affected)var5.getValue()).player, var2, var3);
                } catch (Exception var11) {
                    warn("remove " + var2, var11);
                }

                var4.remove();
            }
        }

        for (Entry var13 : var1.entrySet()) {
            if (!var0.containsKey(var13.getKey())) {
                GlacialRiftBridge.Affected var14 = (GlacialRiftBridge.Affected)var13.getValue();

                try {
                    double var7 = var3 == null ? var14.fraction : -var14.fraction;
                    installModifier(var14.player, "MOVEMENT_SPEED", var2, var7);
                    if (var3 != null) {
                        installModifier(var14.player, "ATTACK_SPEED", var3, var7);
                    }

                    var0.put((UUID)var13.getKey(), var14);
                } catch (Exception var10) {
                    try {
                        clearModifierPair(var14.player, var2, var3);
                    } catch (Exception var9) {
                    }

                    warn("add " + var2, var10);
                }
            }
        }
    }

    public static boolean isChilled(Object var0) {
        try {
            return SLOWED.containsKey(id(var0));
        } catch (Exception var2) {
            return false;
        }
    }

    public static void onFrostbiteActivated(Object var0) {
        try {
            GlacialRiftBridge.Affected var1 = SLOWED.remove(id(var0));
            if (var1 != null) {
                clearModifierPair(var1.player, "glacial_rift_slow_movement", "glacial_rift_slow_attack");
            }
        } catch (Exception var2) {
            warn("Frostbite overlap", var2);
        }
    }

    public static void onMoveOld1839(Object var0) {
        try {
            if (cls("org.bukkit.event.player.PlayerTeleportEvent").isInstance(var0)) {
                return;
            }

            if (Boolean.TRUE.equals(call(var0, "isCancelled"))) {
                return;
            }

            Object var1 = call(var0, "getPlayer");
            UUID var2 = id(var1);
            if (Boolean.TRUE.equals(call(var1, "isOnGround"))
                || Boolean.TRUE.equals(call(var1, "isFlying"))
                || Boolean.TRUE.equals(call(var1, "isGliding"))
                || Boolean.TRUE.equals(call(var1, "isInsideVehicle"))) {
                AIR_ADJUSTED.remove(var2);
                return;
            }

            GlacialRiftBridge.Affected var3 = SLOWED.get(var2);
            double var4 = FrostbiteBridge.airSlowFraction(var1);
            double var6 = Math.max(var3 == null ? 0.0 : var3.fraction, var4);
            if (var6 <= 1.0E-6) {
                AIR_ADJUSTED.remove(var2);
                return;
            }

            Double var8 = AIR_ADJUSTED.get(var2);
            if (var8 != null && Math.abs(var8 - var6) < 1.0E-6) {
                return;
            }

            Object var9 = call(var1, "getVelocity");
            double var10 = pos(var9, "getX");
            double var12 = pos(var9, "getY");
            double var14 = pos(var9, "getZ");
            double var16 = var10 * var10 + var14 * var14;
            if (!Double.isFinite(var16) || !Double.isFinite(var12)) {
                return;
            }

            if (var16 >= 1.0E-6 && var16 <= 2.25) {
                call(var9, "setX", var10 * (1.0 - var6));
                call(var9, "setZ", var14 * (1.0 - var6));
                call(var1, "setVelocity", var9);
            }

            AIR_ADJUSTED.put(var2, var6);
        } catch (Exception var18) {
            warn("airborne velocity", var18);
        }
    }

    public static void onQuit(Object var0) {
        try {
            Object var1 = call(var0, "getPlayer");
            UUID var2 = id(var1);
            ACTIVE.remove(var2);
            AIR_ADJUSTED.remove(var2);
            GlacialRiftBridge.Affected var3 = SLOWED.remove(var2);
            if (var3 != null) {
                clearModifierPair(var3.player, "glacial_rift_slow_movement", "glacial_rift_slow_attack");
            }

            var3 = BOOSTED.remove(var2);
            if (var3 != null) {
                clearModifierPair(var3.player, "glacial_rift_frostwalker", null);
            }

            for (GlacialRiftBridge.Rift var5 : ACTIVE.values()) {
                var5.entered.remove(var2);
            }

            if (ACTIVE.isEmpty()) {
                stopTicking();
                synchronizeModifiers(SLOWED, Collections.emptyMap(), "glacial_rift_slow_movement", "glacial_rift_slow_attack");
                synchronizeModifiers(BOOSTED, Collections.emptyMap(), "glacial_rift_frostwalker", null);
            }
        } catch (Exception var6) {
            warn("quit cleanup", var6);
        }
    }

    public static void clearAll() {
        stopTicking();
        ACTIVE.clear();
        COOLDOWNS.clear();
        AIR_ADJUSTED.clear();
        synchronizeModifiers(SLOWED, Collections.emptyMap(), "glacial_rift_slow_movement", "glacial_rift_slow_attack");
        synchronizeModifiers(BOOSTED, Collections.emptyMap(), "glacial_rift_frostwalker", null);
    }

    private static void tickInternal() throws ReflectiveOperationException {
        LegendaryCueBridge.beforeRift();
        tickInternalLegacy();
        LegendaryCueBridge.afterRift();
    }

    public static void onMove(Object var0) {
    }

    private static void installModifier(Object var0, String var1, String var2, double var3) {
        TundraMotionFix.riftModifier(var0, var1, var2, var3);
    }

    private static final class Affected {
        final Object player;
        final double fraction;

        Affected(Object var1, double var2) {
            this.player = var1;
            this.fraction = var2;
        }
    }

    private static final class Node {
        final double x;
        final double y;
        final double z;
        long expires;

        Node(double var1, double var3, double var5, long var7) {
            this.x = var1;
            this.y = var3;
            this.z = var5;
            this.expires = var7;
        }
    }

    private static final class Rift {
        final UUID ownerId;
        final Object owner;
        final Object manager;
        final Object world;
        final long endsAt;
        final long lingerMillis;
        final long dwellMillis;
        final long freezeMillis;
        final double radius;
        final double slowFraction;
        final double buffFraction;
        final Deque<GlacialRiftBridge.Node> nodes = new ArrayDeque<>();
        final Map<UUID, Long> entered = new HashMap<>();
        final Set<UUID> frozen = new HashSet<>();
        double lastX;
        double lastY;
        double lastZ;
        boolean sampled;
        int visualCursor;

        Rift(Object var1, Object var2, Object var3, UUID var4, long var5, Object var7) {
            this.manager = var1;
            this.owner = var2;
            this.world = var3;
            this.ownerId = var4;
            this.endsAt = var5
                + (long)(1000.0 * GlacialRiftBridge.number(var7, "glacial-rift-duration-seconds", 8.0, 1.0, 20.0));
            this.lingerMillis = (long)(
                1000.0 * GlacialRiftBridge.number(var7, "glacial-rift-trail-linger-seconds", 3.0, 0.5, 10.0)
            );
            this.radius = GlacialRiftBridge.number(var7, "glacial-rift-width-blocks", 3.0, 1.0, 8.0) / 2.0;
            this.slowFraction = GlacialRiftBridge.number(var7, "glacial-rift-slow-percent", 20.0, 1.0, 80.0) / 100.0;
            this.buffFraction = GlacialRiftBridge.number(var7, "glacial-rift-self-speed-percent", 10.0, 0.0, 50.0) / 100.0;
            this.dwellMillis = (long)(
                1000.0 * GlacialRiftBridge.number(var7, "glacial-rift-deep-freeze-after-seconds", 2.5, 0.5, 10.0)
            );
            this.freezeMillis = (long)(
                1000.0 * GlacialRiftBridge.number(var7, "glacial-rift-deep-freeze-seconds", 0.75, 0.1, 3.0)
            );
        }
    }
}
