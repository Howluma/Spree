package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.ParticleCalls;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Logger;

public final class LegendaryRework242 {
    private static final String ROOT = "dev.howluma.spreecore.";
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = new HashSet<>();
    private static Object plugin;
    private static final Map<UUID, Long> parallaxArmed = new HashMap<>();
    private static final Map<UUID, Long> crossArmed = new HashMap<>();
    private static long lastHud;
    private static final Map<String, String[]> TUNING = Map.ofEntries(
        Map.entry("tundra.glacial-rift-cooldown-seconds", new String[]{"65", "55"}),
        Map.entry("tundra.glacial-rift-duration-seconds", new String[]{"8", "10"}),
        Map.entry("tundra.glacial-rift-width-blocks", new String[]{"3.0", "4.5"}),
        Map.entry("tundra.glacial-rift-slow-percent", new String[]{"25", "40"}),
        Map.entry("tundra.glacial-rift-deep-freeze-after-seconds", new String[]{"2.5", "1.25"}),
        Map.entry("tundra.glacial-rift-deep-freeze-seconds", new String[]{"0.75", "1.25"}),
        Map.entry("tundra.glacial-rift-self-speed-percent", new String[]{"20", "30"}),
        Map.entry("bloodsbane.combo-per-hit", new String[]{"0.04", "0.06"}),
        Map.entry("bloodsbane.combo-reset-seconds", new String[]{"7", "9"}),
        Map.entry("bloodsbane.relentless-speed-percent", new String[]{"20.0", "25.0"}),
        Map.entry("bloodsbane.bloodstorm-echo-fraction", new String[]{"0.25", "0.40"}),
        Map.entry("bloodsbane.bloodstorm-max-echoes", new String[]{"5", "7"}),
        Map.entry("bloodsbane.bloodstorm-echo-delay-ticks", new String[]{"10", "6"}),
        Map.entry("bloodsbane.bloodstorm-cooldown-seconds", new String[]{"75", "60"})
    );
    private static final Map<String, int[]> COLORS = Map.of(
        "deadpoint",
        new int[]{15758441, 6826553},
        "faultline",
        new int[]{15049066, 7094065},
        "parallax",
        new int[]{16110463, 8871980},
        "crescendo",
        new int[]{16103850, 9858660},
        "flicker",
        new int[]{11857870, 3568728}
    );

    static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.warning("[Legendary 2.1.42] " + var0 + ": " + var1);
        }
    }

    private static Class<?> cls(String var0) throws Exception {
        return Class.forName(var0);
    }

    private static Class<?> box(Class<?> var0) {
        if (var0 == boolean.class) {
            return Boolean.class;
        } else if (var0 == int.class) {
            return Integer.class;
        } else if (var0 == long.class) {
            return Long.class;
        } else if (var0 == double.class) {
            return Double.class;
        } else if (var0 == float.class) {
            return Float.class;
        } else {
            return var0 == byte.class ? Byte.class : var0;
        }
    }

    private static boolean matches(Class<?>[] var0, Object[] var1) {
        if (var0.length != var1.length) {
            return false;
        }

        for (int var2 = 0; var2 < var0.length; var2++) {
            if (var1[var2] == null ? var0[var2].isPrimitive() : !box(var0[var2]).isInstance(var1[var2])) {
                return false;
            }
        }

        return true;
    }

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        if (ParticleCalls.accepts(var0, var1, var2)) {
            return ParticleCalls.spawn(var0, var1, var2);
        }

        Class var3 = var0 instanceof Class var4 ? var4 : var0.getClass();
        Object var10 = var0 instanceof Class ? null : var0;

        for (Method var8 : MethodCache.named(var3, var1)) {
            if (var8.getName().equals(var1)
                && matches(var8.getParameterTypes(), var2)
                && (var10 != null || Modifier.isStatic(var8.getModifiers()))) {
                var8.trySetAccessible();
                return var8.invoke(var10, var2);
            }
        }

        for (Class var11 = var3; var11 != null; var11 = var11.getSuperclass()) {
            for (Method var9 : MethodCache.declared(var11, var1)) {
                if (var9.getName().equals(var1)
                    && matches(var9.getParameterTypes(), var2)
                    && (var10 != null || Modifier.isStatic(var9.getModifiers()))) {
                    var9.setAccessible(true);
                    return var9.invoke(var10, var2);
                }
            }
        }

        throw new NoSuchMethodException(var3.getName() + "." + var1);
    }

    private static Object maybe(Object var0, String var1, Object... var2) {
        try {
            return call(var0, var1, var2);
        } catch (Throwable var4) {
            return null;
        }
    }

    private static Object field(Object var0, String var1) throws Exception {
        Class var2 = var0 instanceof Class var3 ? var3 : var0.getClass();
        Field var4 = var2.getDeclaredField(var1);
        var4.setAccessible(true);
        return var4.get(var0 instanceof Class ? null : var0);
    }

    private static Object constant(String var0, String var1) throws Exception {
        return cls(var0).getField(var1).get(null);
    }

    private static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    private static double num(Object var0) {
        return var0 instanceof Number var1 ? var1.doubleValue() : 0.0;
    }

    private static UUID id(Object var0) throws Exception {
        return (UUID)call(var0, "getUniqueId");
    }

    private static Object main(Object var0) throws Exception {
        return call(call(var0, "getInventory"), "getItemInMainHand");
    }

    private static String relic(Object var0) throws Exception {
        if (var0 != null && plugin != null) {
            Object var1 = call(call(plugin, "legendaries"), "type", var0);
            return var1 == null ? "" : String.valueOf(field(var1, "id"));
        } else {
            return "";
        }
    }

    private static boolean player(Object var0) throws Exception {
        return var0 != null && cls("org.bukkit.entity.Player").isInstance(var0);
    }

    private static boolean eligible(Object var0, Object var1) throws Exception {
        return player(var1)
            && yes(call(cls("dev.howluma.spreecore.LegendaryRepair217"), "canTarget", var0, var1))
            && !var0.equals(var1);
    }

    private static boolean los(Object var0, Object var1) {
        return yes(maybe(var0, "hasLineOfSight", var1));
    }

    private static boolean trueHit(Object var0, Object var1, double var2) throws Exception {
        return yes(call(cls("dev.howluma.spreecore.LegendaryCombat216"), "deal", var0, var1, var2));
    }

    private static Object loc(Object var0) throws Exception {
        return call(var0, "getLocation");
    }

    private static Object add(Object var0, double var1, double var3, double var5) throws Exception {
        return call(call(var0, "clone"), "add", var1, var3, var5);
    }

    private static Object vec(double var0, double var2, double var4) throws Exception {
        return cls("org.bukkit.util.Vector")
            .getConstructor(double.class, double.class, double.class)
            .newInstance(var0, var2, var4);
    }

    private static double x(Object var0) throws Exception {
        return num(call(var0, "getX"));
    }

    private static double y(Object var0) throws Exception {
        return num(call(var0, "getY"));
    }

    private static double z(Object var0) throws Exception {
        return num(call(var0, "getZ"));
    }

    private static void particles(Object var0, String var1, int var2, double var3, double var5, double var7, double var9) throws Exception {
        Object var11 = constant("org.bukkit.Particle", var1);
        call(call(var0, "getWorld"), "spawnParticle", var11, var0, var2, var3, var5, var7, var9);
    }

    private static void fx(Object var0, String var1, int var2, double var3, double var5, double var7, double var9) {
        try {
            particles(var0, var1, var2, var3, var5, var7, var9);
        } catch (Throwable var12) {
            warn("particle " + var1, var12);
        }
    }

    private static void sound(Object var0, String var1, float var2, float var3) {
        try {
            Object var4 = loc(var0);
            call(call(var4, "getWorld"), "playSound", var4, var1, var2, var3);
        } catch (Throwable var5) {
            warn("sound", var5);
        }
    }

    private static void action(Object var0, String var1) {
        try {
            call(cls("dev.howluma.spreecore.Text"), "actionDirect", var0, var1);
        } catch (Throwable var3) {
            warn("action bar", var3);
        }
    }

    private static void effect(Object var0, String var1, int var2, int var3) {
        try {
            Object var4 = constant("org.bukkit.potion.PotionEffectType", var1);
            Object var5 = cls("org.bukkit.potion.PotionEffect")
                .getConstructor(
                    cls("org.bukkit.potion.PotionEffectType"),
                    int.class,
                    int.class,
                    boolean.class,
                    boolean.class,
                    boolean.class
                )
                .newInstance(var4, var2, var3, false, true, true);
            call(var0, "addPotionEffect", var5);
        } catch (Throwable var6) {
            warn("effect " + var1, var6);
        }
    }

    private static void ring(Object var0, double var1, String var3) {
        try {
            Object var4 = loc(var0);

            for (int var5 = 0; var5 < 24; var5++) {
                double var6 = var5 * Math.PI / 12.0;
                fx(add(var4, var1 * Math.cos(var6), 0.3, var1 * Math.sin(var6)), var3, 1, 0.04, 0.05, 0.04, 0.0);
            }
        } catch (Throwable var8) {
            warn("ring", var8);
        }
    }

    private static Collection<?> nearbyPlayers(Object var0) throws Exception {
        return (Collection<?>)call(call(var0, "getWorld"), "getPlayers");
    }

    private static double distance(Object var0, Object var1) throws Exception {
        return num(call(loc(var0), "distance", loc(var1)));
    }

    private static void push(Object var0, Object var1, double var2, double var4) throws Exception {
        Object var6 = loc(var0);
        Object var7 = loc(var1);
        double var8 = x(var7) - x(var6);
        double var10 = z(var7) - z(var6);
        double var12 = Math.hypot(var8, var10);
        if (var12 < 1.0E-5) {
            Object var14 = call(var6, "getDirection");
            var8 = x(var14);
            var10 = z(var14);
            var12 = Math.max(1.0E-5, Math.hypot(var8, var10));
        }

        call(var1, "setVelocity", vec(var8 / var12 * var2, var4, var10 / var12 * var2));
    }

    private static void later(Runnable var0, long var1) throws Exception {
        Object var3 = call(cls("org.bukkit.Bukkit"), "getScheduler");
        call(var3, "runTaskLater", plugin, OwnParticles.carry(var0), var1);
    }

    private static Map<Object, Object> map(Object var0, String var1) throws Exception {
        return (Map<Object, Object>)field(var0, var1);
    }

    private static long deadline(Object var0, String var1, UUID var2) throws Exception {
        return (long)num(map(var0, var1).get(var2));
    }

    private static boolean unlocked(Object var0, Object var1, int var2) throws Exception {
        return yes(call(var0, "unlocked", var1, var2));
    }

    private static boolean ready(Object var0, Object var1, String var2) throws Exception {
        return yes(call(var0, "ready", var1, var2));
    }

    private static void cooldown(Object var0, Object var1, String var2, double var3) throws Exception {
        call(var0, "cooldown", var1, var2, var3);
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    public static void install(Object var0) {
        plugin = var0;

        try {
            Object var1 = call(var0, "getConfig");
            String var2 = "legendary.rework-242-migrated";
            if (!yes(call(var1, "getBoolean", var2, false))) {
                for (Entry var4 : TUNING.entrySet()) {
                    String var5 = "legendary.weapons." + (String)var4.getKey();
                    double var6 = Double.parseDouble(((String[])var4.getValue())[0]);
                    double var8 = Double.parseDouble(((String[])var4.getValue())[1]);
                    double var10 = num(call(var1, "getDouble", var5, var6));
                    if (Math.abs(var10 - var6) < 1.0E-8
                        || ((String)var4.getKey()).equals("tundra.glacial-rift-slow-percent") && var10 == 20.0
                        || ((String)var4.getKey()).equals("tundra.glacial-rift-self-speed-percent") && var10 == 10.0) {
                        Number var12;
                        if (var8 == Math.rint(var8)) {
                            var12 = (int)var8;
                        } else {
                            var12 = var8;
                        }

                        call(var1, "set", var5, var12);
                    }
                }

                call(var1, "set", var2, true);
                call(var0, "saveConfig");
            }
        } catch (Throwable var13) {
            warn("configuration migration", var13);
        }
    }

    public static boolean offhandBlocked(Object var0) {
        try {
            Object var1 = call(var0, "getPlayer");
            if ("OFF_HAND".equals(String.valueOf(call(var0, "getHand"))) && "aquafier".equals(relic(main(var1)))) {
                Object var2 = call(var0, "getItem");
                if (var2 != null && String.valueOf(call(var2, "getType")).endsWith("_SPEAR")) {
                    call(var0, "setUseItemInHand", constant("org.bukkit.event.Event$Result", "DENY"));
                    call(var0, "setCancelled", true);
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } catch (Throwable var3) {
            warn("Aquafier offhand", var3);
            return false;
        }
    }

    public static boolean active(Object var0, Object var1, String var2) {
        try {
            if ("deadpoint".equals(var2)) {
                if (!unlocked(var0, var1, 3)) {
                    action(var1, "&7Phantom Thrust unlocks at Spree 5.");
                    return true;
                }

                if (!ready(var0, var1, "riposte")) {
                    return true;
                }

                cooldown(var0, var1, "riposte", 22.0);
                map(var0, "counterUntil").remove(id(var1));
                map(var0, "thrustUntil").put(id(var1), now() + 8000L);
                ring(var1, 1.3, "ELECTRIC_SPARK");
                sound(var1, "minecraft:item.trident.return", 1.0F, 0.8F);
                action(var1, "&3Phantom Thrust &fARMED (8s) &7| Next jab");
                return true;
            } else if ("parallax".equals(var2)) {
                if (!unlocked(var0, var1, 3)) {
                    action(var1, "&7Singularity unlocks at Spree 5.");
                    return true;
                }

                if (!ready(var0, var1, "arcshift")) {
                    return true;
                }

                cooldown(var0, var1, "arcshift", 24.0);
                parallaxArmed.put(id(var1), now() + 10000L);
                ring(var1, 1.0, "PORTAL");
                sound(var1, "minecraft:block.amethyst_block.chime", 1.0F, 0.7F);
                action(var1, "&6Singularity &fARMED (10s)");
                return true;
            } else {
                return false;
            }
        } catch (Throwable var4) {
            warn("active " + var2, var4);
            return "deadpoint".equals(var2) || "parallax".equals(var2);
        }
    }

    public static boolean ultimate(Object var0, Object var1, String var2) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            if (!"deadpoint".equals(var2) && !"parallax".equals(var2)) {
                return false;
            }

            try {
                if (!unlocked(var0, var1, 7)) {
                    action(var1, "&7Signature ability unlocks at Spree 15.");
                    return true;
                }

                if ("parallax".equals(var2)) {
                    if (!ready(var0, var1, "crossfire")) {
                        return true;
                    }

                    cooldown(var0, var1, "crossfire", 55.0);
                    crossArmed.put(id(var1), now() + 12000L);
                    parallaxArmed.remove(id(var1));
                    ring(var1, 1.7, "END_ROD");
                    sound(var1, "minecraft:block.beacon.power_select", 1.0F, 1.3F);
                    action(var1, "&6Crossfire &fARMED (12s)");
                    return true;
                } else {
                    if (!ready(var0, var1, "breakneck")) {
                        return true;
                    }

                    cooldown(var0, var1, "breakneck", 45.0);
                    map(var0, "breakneckUntil").put(id(var1), now() + 1200L);
                    Object var3 = call(var1, "getVelocity");
                    Object var4 = call(loc(var1), "getDirection");
                    double var5 = x(var3);
                    double var7 = z(var3);
                    Object var9 = maybe(var1, "getCurrentInput");
                    if (var9 != null) {
                        double var10 = (yes(maybe(var9, "isForward")) ? 1 : 0) - (yes(maybe(var9, "isBackward")) ? 1 : 0);
                        double var12 = (yes(maybe(var9, "isRight")) ? 1 : 0) - (yes(maybe(var9, "isLeft")) ? 1 : 0);
                        if (var10 != 0.0 || var12 != 0.0) {
                            double var14 = Math.toRadians(num(call(loc(var1), "getYaw")));
                            var5 = -Math.sin(var14) * var10 - Math.cos(var14) * var12;
                            var7 = Math.cos(var14) * var10 - Math.sin(var14) * var12;
                        }
                    }

                    double var17 = Math.hypot(var5, var7);
                    if (var17 < 0.12) {
                        var5 = x(var4);
                        var7 = z(var4);
                        var17 = Math.max(0.001, Math.hypot(var5, var7));
                    }

                    call(
                        var1,
                        "setVelocity",
                        vec(var5 / var17 * 2.45, Math.max(0.11, Math.min(0.75, y(var4) * 1.05)), var7 / var17 * 2.45)
                    );
                    ring(var1, 2.0, "SWEEP_ATTACK");
                    sound(var1, "minecraft:item.trident.riptide_3", 1.0F, 0.9F);

                    for (int var18 = 1; var18 <= 5; var18++) {
                        later(() -> {
                            try {
                                if ("deadpoint".equals(relic(main(var1)))) {
                                    fx(add(loc(var1), 0.0, 0.8, 0.0), "CLOUD", 12, 0.4, 0.3, 0.4, 0.04);
                                    ring(var1, 1.15, "ELECTRIC_SPARK");
                                }
                            } catch (Throwable var2x) {
                                warn("breakneck trail", var2x);
                            }
                        }, var18 * 2L);
                    }

                    return true;
                }
            } catch (Throwable var16) {
                warn("ultimate " + var2, var16);
                return true;
            }
        }
    }

    public static void phantom(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                if (!"deadpoint".equals(relic(main(var1))) || !unlocked(var0, var1, 3)) {
                    return;
                }

                Object var2 = call(var1, "getEyeLocation");
                Object var3 = call(var2, "getDirection");
                double var4 = x(var3);
                double var6 = y(var3);
                double var8 = z(var3);
                HashSet var10 = new HashSet();
                sound(var1, "minecraft:item.trident.throw", 1.2F, 0.7F);
                Collection var11 = nearbyPlayers(var1);

                for (double var12 = 0.5; var12 <= 9.5; var12 += 0.4) {
                    Object var14 = add(var2, var4 * var12, var6 * var12, var8 * var12);
                    if (yes(call(call(call(var14, "getBlock"), "getType"), "isSolid"))) {
                        break;
                    }

                    fx(var14, "ELECTRIC_SPARK", 4, 0.18, 0.18, 0.18, 0.03);
                    if ((int)(var12 * 10.0) % 3 == 0) {
                        fx(var14, "SWEEP_ATTACK", 1, 0.0, 0.0, 0.0, 0.0);
                    }

                    for (Object var16 : var11) {
                        if (eligible(var1, var16) && !var10.contains(id(var16)) && los(var1, var16)) {
                            Object var17 = add(loc(var16), 0.0, 0.9, 0.0);
                            if (!(num(call(var17, "distance", var14)) > 1.5)) {
                                var10.add(id(var16));
                                if (trueHit(var1, var16, 6.0)) {
                                    push(var1, var16, 1.65, 0.28);
                                    fx(var17, "CRIT", 18, 0.35, 0.45, 0.35, 0.15);
                                    sound(var16, "minecraft:entity.player.attack.knockback", 1.0F, 0.7F);
                                }
                            }
                        }
                    }
                }
            } catch (Throwable var18) {
                warn("phantom thrust", var18);
            }
        }
    }

    public static void upheaval(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                ring(var1, 4.4, "CLOUD");
                ring(var1, 2.2, "CRIT");
                sound(var1, "minecraft:block.anvil.land", 1.3F, 0.7F);

                for (Object var3 : nearbyPlayers(var1)) {
                    if (eligible(var1, var3) && !(distance(var1, var3) > 4.8) && los(var1, var3)) {
                        call(var3, "setVelocity", vec(0.0, 1.0, 0.0));
                        effect(var3, "SLOW_FALLING", 60, 0);
                        fx(add(loc(var3), 0.0, 0.8, 0.0), "CLOUD", 18, 0.45, 0.65, 0.45, 0.04);
                    }
                }

                call(var1, "setVelocity", vec(0.0, 1.15, 0.0));
            } catch (Throwable var4) {
                warn("upheaval", var4);
            }
        }
    }

    public static void earthHit(Object var0, Object var1, Object var2, double var3) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                if (eligible(var1, var2) && los(var1, var2) && trueHit(var1, var2, 5.0)) {
                    call(var2, "setVelocity", vec(0.0, 0.8, 0.0));
                    effect(var2, "SLOWNESS", 50, 1);
                    effect(var2, "WEAKNESS", 50, 0);
                    fx(add(loc(var2), 0.0, 0.8, 0.0), "CLOUD", 18, 0.4, 0.3, 0.4, 0.08);
                }
            } catch (Throwable var6) {
                warn("earthsplitter", var6);
            }
        }
    }

    public static void shoot(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                if (yes(call(var1, "isCancelled"))) {
                    return;
                }

                Object var2 = call(var1, "getEntity");
                Object var3 = call(var1, "getBow");
                Object var4 = call(var1, "getProjectile");
                if (!player(var2) || !"parallax".equals(relic(var3)) || !cls("org.bukkit.entity.AbstractArrow").isInstance(var4)) {
                    return;
                }

                double var5 = num(call(var1, "getForce"));
                if (var5 >= 0.95) {
                    call(var4, "addScoreboardTag", "spree242_parallax_full");
                    if (unlocked(var0, var2, 5)) {
                        call(var4, "addScoreboardTag", "spree242_parallax_mark");
                    }
                }

                UUID var7 = id(var2);
                if (crossArmed.getOrDefault(var7, 0L) > now() && unlocked(var0, var2, 7)) {
                    crossArmed.remove(var7);
                    call(var4, "addScoreboardTag", "spree242_parallax_cross");
                    fx(add(loc(var2), 0.0, 1.2, 0.0), "END_ROD", 28, 0.8, 0.5, 0.8, 0.1);
                    sound(var2, "minecraft:block.beacon.activate", 0.9F, 1.5F);
                } else if (parallaxArmed.getOrDefault(var7, 0L) > now() && unlocked(var0, var2, 3)) {
                    parallaxArmed.remove(var7);
                    call(var4, "addScoreboardTag", "spree242_parallax_singularity");
                    fx(add(loc(var2), 0.0, 1.2, 0.0), "PORTAL", 22, 0.45, 0.4, 0.45, 0.05);
                }
            } catch (Throwable var8) {
                warn("parallax shot", var8);
            }
        }
    }

    private static boolean tag(Object var0, String var1) {
        return maybe(var0, "getScoreboardTags") instanceof Set var3 && var3.contains("spree242_parallax_" + var1);
    }

    public static void bowDamage(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                if (yes(call(var1, "isCancelled"))) {
                    return;
                }

                Object var2 = call(var1, "getDamager");
                Object var3 = call(var1, "getEntity");
                if (!tag(var2, "full") && !tag(var2, "cross") && !tag(var2, "singularity")) {
                    return;
                }

                Object var4 = maybe(var2, "getShooter");
                if (!eligible(var4, var3) || num(call(var1, "getFinalDamage")) <= 0.0) {
                    return;
                }

                double var5 = tag(var2, "full") ? 1.5 : 0.0;
                if (tag(var2, "mark") && distance(var4, var3) >= 15.0) {
                    var5 += 2.5;
                    call(var0, "reduceCooldown", var4, "arcshift", 3000L);
                }

                if (tag(var2, "cross")) {
                    var5 += 4.0;
                }

                if (var5 > 0.0) {
                    call(var1, "setDamage", num(call(var1, "getDamage")) + var5);
                }

                fx(add(loc(var3), 0.0, 1.0, 0.0), "END_ROD", 18, 0.4, 0.5, 0.4, 0.08);
                sound(var3, "minecraft:block.amethyst_block.hit", 0.8F, 1.4F);
                if (tag(var2, "singularity")) {
                    later(() -> {
                        try {
                            if (!yes(call(var1, "isCancelled")) && !yes(call(var3, "isDead"))) {
                                ring(var3, 3.0, "PORTAL");

                                for (Object var4x : nearbyPlayers(var3)) {
                                    if (eligible(var4, var4x) && !(distance(var3, var4x) > 3.5) && los(var3, var4x)) {
                                        effect(var4x, "SLOWNESS", 60, 1);
                                        if (!var4x.equals(var3)) {
                                            Object var5x = loc(var4x);
                                            Object var6 = loc(var3);
                                            double var7x = x(var6) - x(var5x);
                                            double var9 = z(var6) - z(var5x);
                                            double var11 = Math.hypot(var7x, var9);
                                            if (var11 > 0.1) {
                                                call(var4x, "setVelocity", vec(var7x / var11 * 0.7, 0.18, var9 / var11 * 0.7));
                                            }
                                        }
                                    }
                                }
                            }
                        } catch (Throwable var13) {
                            warn("singularity impact", var13);
                        }
                    }, 1L);
                }

                if (tag(var2, "cross")) {
                    later(
                        () -> {
                            try {
                                if (yes(call(var1, "isCancelled"))) {
                                    return;
                                }

                                ring(var3, 3.5, "END_ROD");

                                for (Object var4x : nearbyPlayers(var3)) {
                                    if (!var4x.equals(var3)
                                        && eligible(var4, var4x)
                                        && !(distance(var3, var4x) > 5.5)
                                        && los(var3, var4x)
                                        && trueHit(var4, var4x, 4.0)) {
                                        fx(add(loc(var4x), 0.0, 1.0, 0.0), "ELECTRIC_SPARK", 18, 0.3, 0.5, 0.3, 0.1);
                                        sound(var4x, "minecraft:block.amethyst_block.break", 0.8F, 1.0F);
                                    }
                                }
                            } catch (Throwable var5x) {
                                warn("crossfire impact", var5x);
                            }
                        },
                        1L
                    );
                }
            } catch (Throwable var7) {
                warn("bow hit", var7);
            }
        }
    }

    public static void bowTrail(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                Object var2 = call(var1, "getEntity");
                if (tag(var2, "cross") || tag(var2, "singularity")) {
                    Object var3 = loc(var2);
                    fx(var3, tag(var2, "cross") ? "END_ROD" : "PORTAL", 24, 0.35, 0.35, 0.35, 0.05);
                }
            } catch (Throwable var4) {
                warn("bow impact", var4);
            }
        }
    }

    public static void flickerFX(Object var0, Object var1, Object var2) {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            try {
                if (yes(call(var2, "isCancelled")) || num(call(var2, "getFinalDamage")) <= 0.0) {
                    return;
                }

                Object var3 = add(loc(var1), 0.0, 1.0, 0.0);
                fx(var3, "SWEEP_ATTACK", 2, 0.15, 0.2, 0.15, 0.0);
                fx(var3, "CRIT", 10, 0.3, 0.45, 0.3, 0.15);
            } catch (Throwable var4) {
                warn("flicker FX", var4);
            }
        }
    }

    public static void flickerDash(Object var0) {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            ring(var0, 1.2, "ELECTRIC_SPARK");

            try {
                for (int var1 = 1; var1 <= 4; var1++) {
                    later(() -> {
                        try {
                            fx(add(loc(var0), 0.0, 0.7, 0.0), "CLOUD", 8, 0.2, 0.4, 0.2, 0.05);
                        } catch (Throwable var2x) {
                            warn("flicker trail", var2x);
                        }
                    }, var1 * 2L);
                }
            } catch (Throwable var2) {
                warn("flicker dash", var2);
            }
        }
    }

    private static String fmt(long var0, boolean var2) {
        long var3 = Math.max(0L, (var0 + (var2 ? 19 : 999)) / (var2 ? 20 : 1000));
        return var3 == 0L ? "&aReady" : "&e" + var3 + "s";
    }

    private static String cd(Object var0, String var1, UUID var2, String var3, boolean var4, long var5) throws Exception {
        return "&7" + var3 + " &f" + fmt(deadline(var0, var1, var2) - var5, var4);
    }

    private static Object instance(String var0) throws Exception {
        return field(cls("dev.howluma.spreecore." + var0), "instance");
    }

    private static String expansionCd(Object var0, UUID var1, String var2, String var3) throws Exception {
        long var5 = map(var0, "timeouts").get(var1) instanceof Map var7 ? (long)num(var7.get(var2)) : 0L;
        return "&7" + var3 + " &f" + fmt(var5 - now(), false);
    }

    public static void hud(Object var0) {
        if (now() - lastHud >= 500L) {
            lastHud = now();

            try {
                parallaxArmed.values().removeIf(var0x -> var0x < now());
                crossArmed.values().removeIf(var0x -> var0x < now());

                for (Object var2 : (Collection)call(cls("org.bukkit.Bukkit"), "getOnlinePlayers")) {
                    try {
                        String var3 = relic(main(var2));
                        UUID var4 = id(var2);
                        String var5 = "";
                        String var6 = "";
                        long var7 = now();
                        if ("aquafier".equals(var3)) {
                            Object var9 = instance("Aquafier1857");
                            if (var9 != null) {
                                long var10 = (long)num(field(var9, "tick"));
                                var5 = cd(var9, "riptideCD", var4, "Riptide", true, var10);
                                var6 = cd(var9, "maelstromCD", var4, "Maelstrom", true, var10);
                            }

                            Object var25 = call(var2, "getInventory");
                            Object var11 = call(var25, "getItemInOffHand");
                            if (String.valueOf(call(var11, "getType")).endsWith("_SPEAR")
                                && yes(maybe(var2, "isHandRaised"))
                                && "OFF_HAND".equals(String.valueOf(maybe(var2, "getActiveItemHand")))) {
                                maybe(var2, "clearActiveItem");
                            }
                        } else if ("tundra".equals(var3)) {
                            Object var18 = call(plugin, "legendaries");
                            Object var26 = map(var18, "cooldowns").get(var4);
                            long var29 = 0L;
                            if (var26 instanceof Map<?, ?> var13) {
                                for (Entry var15 : var13.entrySet()) {
                                    if (String.valueOf(var15.getKey()).equals("TUNDRA")) {
                                        var29 = (long)num(var15.getValue());
                                    }
                                }
                            }

                            var5 = "&7Ice Lock " + fmt(var29 - var7, false);
                            var6 = cd(
                                cls("dev.howluma.spreecore.GlacialRiftBridge"), "COOLDOWNS", var4, "Glacial Rift", false, var7
                            );
                        } else if ("butcherer".equals(var3)) {
                            Class var19 = cls("dev.howluma.spreecore.BloodButcherTierBridge");
                            var5 = cd(var19, "RUSH_COOLDOWNS", var4, "Blood Rush", false, var7);
                            var6 = cd(var19, "CLEAVE_COOLDOWNS", var4, "Crimson Cleave", false, var7);
                        } else if ("stormbreaker".equals(var3)) {
                            Class var20 = cls("dev.howluma.spreecore.StormbreakerTierBridge");
                            var5 = cd(var20, "CLAP_COOLDOWNS", var4, "Thunderclap", false, var7);
                            var6 = cd(var20, "TEMPEST_COOLDOWNS", var4, "Tempest", false, var7);
                        } else if ("bloodsbane".equals(var3)) {
                            var5 = cd(
                                cls("dev.howluma.spreecore.CrimsonThreadBridge"),
                                "COOLDOWNS",
                                var4,
                                "Crimson Thread",
                                false,
                                var7
                            );
                            var6 = cd(
                                cls("dev.howluma.spreecore.BloodsBaneTierBridge"),
                                "NEXT_STORM",
                                var4,
                                "Bloodstorm",
                                false,
                                var7
                            );
                        } else if (!"darkheart".equals(var3) && !"hailstorm".equals(var3)) {
                            String[] var22 = switch (var3) {
                                case "deadpoint" -> new String[]{"riposte", "Phantom Thrust", "breakneck", "Breakneck"};
                                case "faultline" -> new String[]{"upheaval", "Upheaval", "earthsplitter", "Earthsplitter"};
                                case "parallax" -> new String[]{"arcshift", "Singularity", "crossfire", "Crossfire"};
                                case "crescendo" -> new String[]{"runebreak", "Runebreak", "grandfinale", "Grand Finale"};
                                case "flicker" -> new String[]{"feintstep", "Feintstep", "bladewaltz", "Blade Waltz"};
                                default -> null;
                            };
                            if (var22 != null) {
                                var5 = expansionCd(var0, var4, var22[0], var22[1]);
                                var6 = expansionCd(var0, var4, var22[2], var22[3]);
                            }
                        } else {
                            Object var21 = instance("FinalLegendaries1868");
                            if (var21 != null) {
                                long var27 = (long)num(field(var21, "tick"));
                                if (var3.equals("darkheart")) {
                                    var5 = cd(var21, "chainCD", var4, "Soulbound", true, var27);
                                    var6 = cd(var21, "exchangeCD", var4, "Exchange", true, var27);
                                } else {
                                    var5 = cd(var21, "frenzyCD", var4, "Cold Frenzy", true, var27);
                                    var6 = cd(var21, "railCD", var4, "Glacial Rail", true, var27);
                                }
                            }
                        }

                        if ("deadpoint".equals(var3)) {
                            String var23 = expansionCd(var0, var4, "lunge", "Lunge");
                            if (!unlocked(var0, var2, 3)) {
                                action(var2, var23);
                                continue;
                            }

                            var5 = var23 + " &8| " + var5;
                            if (deadline(var0, "thrustUntil", var4) > var7) {
                                var5 = var5 + " &bARMED " + fmt(deadline(var0, "thrustUntil", var4) - var7, false);
                            }
                        }

                        if ("parallax".equals(var3)) {
                            long var24 = parallaxArmed.getOrDefault(var4, 0L);
                            long var31 = crossArmed.getOrDefault(var4, 0L);
                            if (var24 > var7) {
                                var5 = var5 + " &bARMED " + fmt(var24 - var7, false);
                            }

                            if (var31 > var7) {
                                var6 = var6 + " &bARMED " + fmt(var31 - var7, false);
                            }
                        }

                        if (!var5.isEmpty() && unlocked(var0, var2, 3)) {
                            action(var2, var5 + (unlocked(var0, var2, 7) && !var6.isEmpty() ? " &8| " + var6 : ""));
                        }
                    } catch (Throwable var16) {
                        warn("cooldown HUD player", var16);
                    }
                }
            } catch (Throwable var17) {
                warn("cooldown HUD", var17);
            }
        }
    }

    public static void clear(Object var0) {
        try {
            UUID var1 = id(var0);
            parallaxArmed.remove(var1);
            crossArmed.remove(var1);
        } catch (Throwable var2) {
        }
    }

    public static void eventClear(Object var0) {
        Object var1 = maybe(var0, "getPlayer");
        if (var1 == null) {
            var1 = maybe(var0, "getEntity");
        }

        clear(var1);
    }

    public static void skipEarthLaunch(Object var0, Object var1, double var2, double var4, double var6) {
    }

    public static void iceAura(Object var0) {
        try {
            if (!yes(field(var0, "rail"))) {
                return;
            }

            Object var1 = field(var0, "pos");

            for (int var2 = 0; var2 < 12; var2++) {
                double var3 = var2 * Math.PI / 6.0;
                fx(
                    add(var1, 0.95 * Math.cos(var3), 0.85 + 0.65 * Math.sin(var3), 0.65 * Math.sin(var3)),
                    "SNOWFLAKE",
                    2,
                    0.1,
                    0.1,
                    0.1,
                    0.02
                );
            }

            fx(add(var1, 0.0, 0.8, 0.0), "CLOUD", 6, 0.6, 0.6, 0.6, 0.04);
        } catch (Throwable var5) {
            warn("glacial rail visual", var5);
        }
    }

    public static boolean clearBowCooldown(Object var0) {
        try {
            if (!"parallax".equals(relic(var0))) {
                return false;
            }

            Object var1 = call(var0, "getItemMeta");
            if (!yes(maybe(var1, "hasUseCooldown"))) {
                return false;
            }

            call(var1, "setUseCooldown", (Object) null);
            call(var0, "setItemMeta", var1);
            return true;
        } catch (Throwable var2) {
            warn("clear old Parallax cooldown", var2);
            return false;
        }
    }

    private static String title(String var0) {
        return var0.substring(0, 1).toUpperCase(Locale.ROOT) + var0.substring(1);
    }

    public static String gradient(String var0) {
        if (!COLORS.containsKey(var0)) {
            return null;
        }

        String var1 = title(var0);
        int[] var2 = COLORS.get(var0);
        StringBuilder var3 = new StringBuilder();

        for (int var4 = 0; var4 < var1.length(); var4++) {
            String var5 = String.format(Locale.ROOT, "%06x", rgb(var2[0], var2[1], (double)var4 / (var1.length() - 1)));
            var3.append("§x");

            for (char var9 : var5.toCharArray()) {
                var3.append('§').append(var9);
            }

            var3.append("§l").append(var1.charAt(var4));
        }

        return var3.toString();
    }

    private static int rgb(int var0, int var1, double var2) {
        int var4 = 0;

        for (byte var5 = 0; var5 < 24; var5 += 8) {
            var4 |= (int)Math.round((var0 >> var5 & 0xFF) * (1.0 - var2) + (var1 >> var5 & 0xFF) * var2) << var5;
        }

        return var4;
    }

    public static boolean applyName(Object var0, String var1) {
        if (!COLORS.containsKey(var1)) {
            return false;
        }

        try {
            Class var2 = cls("net.kyori.adventure.text.Component");
            Class var14 = cls("net.kyori.adventure.text.format.TextColor");
            Class var4 = cls("net.kyori.adventure.text.format.TextDecoration");
            Object var5 = call(var2, "empty");
            Object var6 = constant(var4.getName(), "BOLD");
            Object var7 = constant(var4.getName(), "ITALIC");
            String var8 = title(var1);
            int[] var9 = COLORS.get(var1);

            for (int var10 = 0; var10 < var8.length(); var10++) {
                Object var11 = call(var2, "text", var8.substring(var10, var10 + 1));
                var11 = call(var11, "color", call(var14, "color", rgb(var9[0], var9[1], (double)var10 / (var8.length() - 1))));
                var11 = call(var11, "decoration", var6, true);
                var11 = call(var11, "decoration", var7, false);
                var5 = call(var5, "append", var11);
            }

            Object var15 = maybe(var0, "displayName");
            if (var5.equals(var15)) {
                return false;
            }

            call(var0, "displayName", var5);
            return true;
        } catch (Throwable var13) {
            warn("gradient item name", var13);

            try {
                String var3 = gradient(var1);
                if (!var3.equals(maybe(var0, "getDisplayName"))) {
                    call(var0, "setDisplayName", var3);
                    return true;
                }
            } catch (Throwable var12) {
            }

            return false;
        }
    }

    public static boolean upgradeDamage(Object var0, String var1) {
        if (!"deadpoint".equals(var1)) {
            return false;
        }

        try {
            Object var2 = constant("org.bukkit.attribute.Attribute", "ATTACK_DAMAGE");
            Object var3 = call(var0, "getAttributeModifiers", var2);
            if (!(var3 instanceof Iterable)) {
                return false;
            }

            for (Object var6 : (Iterable)var3) {
                Object var7 = call(var6, "getKey");
                if ("spreecore:expansion_damage".equals(String.valueOf(var7))) {
                    if (Math.abs(num(call(var6, "getAmount")) - 9.0) < 1.0E-8) {
                        return false;
                    }

                    Object var8 = call(var6, "getOperation");
                    Object var9 = call(var6, "getSlotGroup");
                    Object var10 = cls("org.bukkit.attribute.AttributeModifier")
                        .getConstructor(
                            cls("org.bukkit.NamespacedKey"),
                            double.class,
                            cls("org.bukkit.attribute.AttributeModifier$Operation"),
                            cls("org.bukkit.inventory.EquipmentSlotGroup")
                        )
                        .newInstance(var7, 9.0, var8, var9);
                    call(var0, "removeAttributeModifier", var2, var6);
                    if (!yes(call(var0, "addAttributeModifier", var2, var10))) {
                        call(var0, "addAttributeModifier", var2, var6);
                        return false;
                    }

                    return true;
                }
            }
        } catch (Throwable var11) {
            warn("Deadpoint damage migration", var11);
        }

        return false;
    }

    public static void verifyTrue(Object var0) {
        try {
            Object var1 = ((ThreadLocal)field(cls("dev.howluma.spreecore.LegendaryCombat216"), "ACTIVE")).get();
            if (var1 == null
                || field(var1, "event") != var0
                || yes(call(var0, "isCancelled"))
                || num(call(var0, "getDamage")) <= 0.0) {
                return;
            }

            double var2 = num(field(var1, "points"));
            double var4 = num(call(var0, "getFinalDamage"));
            if (Math.abs(var2 - var4) > 1.0E-5) {
                for (Object var9 : cls("org.bukkit.event.entity.EntityDamageEvent$DamageModifier").getEnumConstants()) {
                    if (!"BASE".equals(String.valueOf(var9)) && yes(call(var0, "isApplicable", var9))) {
                        call(var0, "setDamage", var9, 0.0);
                    }
                }

                var4 = num(call(var0, "getFinalDamage"));
                if (Math.abs(var2 - var4) > 1.0E-5) {
                    warn("true damage amount mismatch", new IllegalStateException("expected " + var2 + " final " + var4));
                }
            }
        } catch (Throwable var10) {
            warn("true damage validation", var10);
        }
    }

    public static boolean bowInteract(Object var0) {
        try {
            return "parallax".equals(relic(main(call(var0, "getPlayer"))));
        } catch (Throwable var2) {
            return false;
        }
    }

    public static void quickdraw(Object var0, Object var1, double var2) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            if (!(var2 <= 0.0)) {
                try {
                    Object var4 = call(var1, "getDamager");
                    Object var5 = call(var1, "getEntity");
                    if (!eligible(var4, var5)) {
                        return;
                    }

                    later(
                        () -> {
                            try {
                                if (!yes(call(var1, "isCancelled"))
                                    && num(call(var1, "getFinalDamage")) > 0.0
                                    && eligible(var4, var5)
                                    && trueHit(var4, var5, var2)) {
                                    fx(add(loc(var5), 0.0, 1.0, 0.0), "ELECTRIC_SPARK", 15, 0.2, 0.45, 0.2, 0.1);
                                }
                            } catch (Throwable var6x) {
                                warn("quickdraw true damage", var6x);
                            }
                        },
                        1L
                    );
                } catch (Throwable var6) {
                    warn("quickdraw schedule", var6);
                }
            }
        }
    }
}
