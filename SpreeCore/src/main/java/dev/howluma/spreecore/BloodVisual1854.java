package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Logger;

public final class BloodVisual1854 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.BloodVisual");
    private static final Set<String> WARNED = new HashSet<>();
    private static final Map<UUID, Object> SEEN_STORM = new HashMap<>();
    private static final Map<UUID, Object> SEEN_THREAD = new HashMap<>();
    private static final Map<UUID, Long> LAST_HIT = new HashMap<>();
    private static Object DUST;
    private static Object SWEEP;
    private static Object SCULK;
    private static Object SPARK;
    private static Object CRIMSON;
    private static Object SOFT;
    private static Object PURPLE;
    private static long lastTick;

    private BloodVisual1854() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.warning("[Blood's Bane effects] " + var0 + ": " + var1);
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static Object reflect(Object var0, String var1) throws Exception {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    private static Object staticReflect(Class<?> var0, String var1) throws Exception {
        Field var2 = var0.getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(null);
    }

    private static Map<UUID, Object> map(Class<?> var0, String var1) throws Exception {
        return (Map<UUID, Object>)staticReflect(var0, var1);
    }

    private static UUID id(Object var0) throws Exception {
        return (UUID)call(var0, "getUniqueId");
    }

    private static Object player(UUID var0) throws Exception {
        Class var1 = Class.forName("org.bukkit.Bukkit");
        return var1.getMethod("getPlayer", UUID.class).invoke(null, var0);
    }

    private static boolean available(Object var0) {
        try {
            return var0 != null && Boolean.TRUE.equals(call(var0, "isOnline")) && !Boolean.TRUE.equals(call(var0, "isDead"));
        } catch (Throwable var2) {
            return false;
        }
    }

    private static Object particle(String var0) throws Exception {
        Class var1 = Class.forName("org.bukkit.Particle");
        return Enum.valueOf(var1.asSubclass(Enum.class), var0);
    }

    private static Object options(int var0, float var1) throws Exception {
        Class var2 = Class.forName("org.bukkit.Color");
        Class var3 = Class.forName("org.bukkit.Particle$DustOptions");
        Object var4 = var2.getMethod("fromRGB", int.class, int.class, int.class)
            .invoke(null, var0 >> 16 & 0xFF, var0 >> 8 & 0xFF, var0 & 0xFF);
        return var3.getConstructor(var2, float.class).newInstance(var4, var1);
    }

    private static boolean init() {
        if (DUST != null) {
            return true;
        }

        try {
            DUST = particle("DUST");
            SWEEP = particle("SWEEP_ATTACK");
            SPARK = particle("CRIT");

            try {
                SCULK = particle("SCULK_SOUL");
            } catch (Throwable var1) {
                SCULK = SPARK;
            }

            CRIMSON = options(14230100, 1.25F);
            SOFT = options(16748968, 0.85F);
            PURPLE = options(8399183, 1.45F);
            return true;
        } catch (Throwable var2) {
            warn("initialize", var2);
            DUST = null;
            return false;
        }
    }

    private static Object center(Object var0) throws Exception {
        return call(var0, "getLocation");
    }

    private static Object offset(Object var0, double var1, double var3, double var5) throws Exception {
        Object var7 = call(var0, "clone");
        call(var7, "add", var1, var3, var5);
        return var7;
    }

    private static void show(Object var0, Object var1, Object var2, int var3, Object var4) {
        try {
            call(var0, "spawnParticle", var2, var1, var3, 0.0, 0.0, 0.0, 0.0, var4);
        } catch (Throwable var6) {
            warn("spawn", var6);
        }
    }

    private static void ring(Object var0, double var1, double var3, int var5, Object var6) {
        try {
            if (!available(var0) || !init()) {
                return;
            }

            Object var7 = center(var0);
            Object var8 = call(var0, "getWorld");

            for (int var9 = 0; var9 < var5; var9++) {
                double var10 = (Math.PI * 2) * var9 / var5;
                Object var12 = offset(var7, Math.cos(var10) * var3, var1 + 0.04 * Math.sin(var10 * 2.0), Math.sin(var10) * var3);
                show(var8, var12, DUST, 1, var6);
            }
        } catch (Throwable var13) {
            warn("ring", var13);
        }
    }

    private static void burst(Object var0, int var1, Object var2) {
        try {
            if (!available(var0) || !init()) {
                return;
            }

            Object var3 = offset(center(var0), 0.0, 1.0, 0.0);
            Object var4 = call(var0, "getWorld");
            call(var4, "spawnParticle", DUST, var3, var1, 0.4, 0.57, 0.4, 0.035, var2);
        } catch (Throwable var5) {
            warn("burst", var5);
        }
    }

    private static void slash(Object var0) {
        try {
            if (!available(var0) || !init()) {
                return;
            }

            Object var1 = call(var0, "getWorld");
            Object var2 = center(var0);

            for (int var3 = 0; var3 < 10; var3++) {
                double var4 = (var3 - 4.5) / 9.0;
                show(
                    var1,
                    offset(var2, var4 * 1.1, 0.95 + 0.9 * (var4 + 0.5), 0.26 * Math.sin(var3 * 0.7)),
                    DUST,
                    1,
                    var3 % 3 == 0 ? SOFT : CRIMSON
                );
            }

            show(var1, offset(var2, 0.0, 1.2, 0.0), SWEEP, 1, null);
        } catch (Throwable var6) {
            warn("hit slash", var6);
        }
    }

    public static void afterHit(Object var0, Object var1, Object var2, Object var3) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                if (!available(var1) || !available(var2) || !init()) {
                    return;
                }

                if (!BaneRuntime1848.isHeldUsable(var0, var1)) {
                    return;
                }

                if (Boolean.TRUE.equals(call(var3, "isCancelled"))) {
                    return;
                }

                if (!(((Number)call(var3, "getFinalDamage")).doubleValue() > 0.0)) {
                    return;
                }

                if (BloodsBaneTierBridge.isEchoDamage(var3)) {
                    return;
                }

                long var4 = System.currentTimeMillis();
                UUID var6 = id(var1);
                if (var4 - LAST_HIT.getOrDefault(var6, 0L) < 90L) {
                    return;
                }

                LAST_HIT.put(var6, var4);
                slash(var2);
                burst(var2, 8, CRIMSON);
                Object var7 = map(BloodsBaneTierBridge.class, "STORMS").get(var6);
                if (var7 != null && ((Number)reflect(var7, "expires")).longValue() > var4) {
                    ring(var2, 1.05, 0.82, 15, SOFT);
                    burst(var2, 15, PURPLE);
                }
            } catch (Throwable var8) {
                warn("hit FX", var8);
            }
        }
    }

    public static void afterSwap(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                Object var2 = call(var1, "getPlayer");
                if (!available(var2) || !BaneRuntime1848.isHeldUsable(var0, var2) || !init()) {
                    return;
                }

                UUID var3 = id(var2);
                long var4 = System.currentTimeMillis();
                Object var6 = map(BloodsBaneTierBridge.class, "STORMS").get(var3);
                if (var6 != null && ((Number)reflect(var6, "expires")).longValue() > var4 && SEEN_STORM.put(var3, var6) != var6) {
                    ring(var2, 0.3, 1.55, 24, PURPLE);
                    ring(var2, 1.25, 1.08, 18, CRIMSON);
                    burst(var2, 25, SOFT);
                    CrimsonThreadBridge.sound(var2, "minecraft:entity.warden.sonic_boom", 0.5F, 1.7F);
                }

                Object var7 = map(CrimsonThreadBridge.class, "THREADS").get(var3);
                if (var7 != null) {
                    Object var8 = SEEN_THREAD.put(var3, var7);
                    if (var8 != var7) {
                        ring(var2, 0.25, 0.9, 14, CRIMSON);
                        burst(var2, 20, PURPLE);
                    }

                    if (Boolean.TRUE.equals(reflect(var7, "dashed"))) {
                        burst(var2, 16, SOFT);
                    }
                }
            } catch (Throwable var9) {
                warn("activation FX", var9);
            }
        }
    }

    public static void onEcho(Object var0, Object var1) {
        LegendaryFx216.entity(var1, "bloodsbane_echo");
        BloodHitFeedback1866.echoHit(var0, var1);
    }

    public static void tick() {
        long var0 = System.currentTimeMillis();
        if (var0 - lastTick >= 240L) {
            lastTick = var0;

            try {
                if (!init()) {
                    return;
                }

                for (Entry var3 : new ArrayList<>(map(BloodsBaneTierBridge.class, "SPEED").entrySet())) {
                    if (((Number)reflect(var3.getValue(), "until")).longValue() > var0) {
                        Object var4 = player((UUID)var3.getKey());
                        if (available(var4)) {
                            try (OwnParticles.Scope own = OwnParticles.by(var4)) {
                                ring(var4, 0.23, 0.52, 8, SOFT);
                                burst(var4, 3, CRIMSON);
                            }
                        }
                    }
                }

                for (Entry var9 : new ArrayList<>(map(BloodsBaneTierBridge.class, "STORMS").entrySet())) {
                    if (((Number)reflect(var9.getValue(), "expires")).longValue() > var0) {
                        Object var11 = player((UUID)var9.getKey());
                        if (available(var11)) {
                            try (OwnParticles.Scope own = OwnParticles.by(var11)) {
                                ring(var11, 0.4, 1.3, 14, PURPLE);
                                ring(var11, 1.5, 0.8, 12, CRIMSON);
                                burst(var11, 4, SOFT);
                            }
                        }
                    }
                }

                for (Entry var10 : new ArrayList<>(map(CrimsonThreadBridge.class, "THREADS").entrySet())) {
                    Object var12 = var10.getValue();
                    Object var5 = reflect(var12, "target");
                    if (var5 != null && ((Number)reflect(var12, "markedUntil")).longValue() > var0 && available(var5)) {
                        try (OwnParticles.Scope own = OwnParticles.by(var10.getKey())) {
                            ring(var5, 0.24, 0.75, 12, PURPLE);
                            ring(var5, 1.65, 0.6, 9, CRIMSON);
                        }
                    }
                }

                SEEN_STORM.keySet().retainAll(map(BloodsBaneTierBridge.class, "STORMS").keySet());
                SEEN_THREAD.keySet().retainAll(map(CrimsonThreadBridge.class, "THREADS").keySet());
                LAST_HIT.entrySet().removeIf(var2 -> var2.getValue() + 60000L < var0);
            } catch (Throwable var6) {
                warn("tick FX", var6);
            }
        }
    }

    public static void clear() {
        DUST = null;
        SWEEP = null;
        SCULK = null;
        SPARK = null;
        CRIMSON = null;
        SOFT = null;
        PURPLE = null;
        lastTick = 0L;
        SEEN_STORM.clear();
        SEEN_THREAD.clear();
        LAST_HIT.clear();
        WARNED.clear();
    }
}
