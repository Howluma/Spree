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

public final class BaneFeedback1845 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.BaneFeedback");
    private static final Set<UUID> ACTIVE_SPEED = new HashSet<>();
    private static final Set<UUID> ACTIVE_STORM = new HashSet<>();
    private static final Map<UUID, Integer> LAST_COUNT = new HashMap<>();
    private static final Set<String> WARNED = new HashSet<>();
    private static int ticks;

    private BaneFeedback1845() {
    }

    private static Object field(Object var0, String var1) throws ReflectiveOperationException {
        Class var2 = var0 instanceof Class var3 ? var3 : var0.getClass();
        Field var4 = var2.getDeclaredField(var1);
        var4.setAccessible(true);
        return var4.get(var0 instanceof Class ? null : var0);
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.warning("[Blood's Bane visuals] " + var0 + ": " + var1);
        }
    }

    private static UUID id(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "getUniqueId");
    }

    private static void sound(Object var0, String var1, float var2, float var3) {
        CrimsonThreadBridge.sound(var0, var1, var2, var3);
    }

    private static void burst(Object var0, int var1) {
        CrimsonThreadBridge.dustBurst(var0, var1);
    }

    private static Map<UUID, Object> map(String var0) throws ReflectiveOperationException {
        return (Map<UUID, Object>)field(BloodsBaneTierBridge.class, var0);
    }

    public static void afterHit(Object var0, Object var1, Object var2, Object var3) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                if (Boolean.TRUE.equals(call(var3, "isCancelled"))) {
                    return;
                }

                if (((Number)call(var3, "getFinalDamage")).doubleValue() <= 0.0) {
                    return;
                }

                UUID var4 = id(var1);
                Object var5 = ((Map)field(var0, "baneCombos")).get(var4);
                if (var5 == null) {
                    return;
                }

                int var6 = ((Number)field(var5, "count")).intValue();
                int var7 = LAST_COUNT.getOrDefault(var4, 0);
                if (var6 < var7) {
                    LAST_COUNT.put(var4, var6);
                } else if (var6 > var7) {
                    LAST_COUNT.put(var4, var6);
                    if (var6 == 3 || var6 == 5 || var6 == 10) {
                        burst(var2, var6 == 10 ? 15 : 7);
                        sound(var1, "minecraft:block.amethyst_cluster.hit", 0.55F, var6 == 10 ? 0.7F : 1.2F);
                    }
                }

                Object var8 = map("SPEED").get(var4);
                if (var8 != null && ACTIVE_SPEED.add(var4)) {
                    CrimsonThreadBridge.action(var1, "&d&lRELENTLESS &8| &f+20% movement speed!");
                    CrimsonThreadBridge.action(var2, "&d&lRELENTLESS &8| &7Your opponent is empowered!");
                    burst(var1, 18);
                    sound(var1, "minecraft:entity.player.attack.sweep", 0.75F, 1.35F);
                    sound(var2, "minecraft:block.respawn_anchor.charge", 0.55F, 1.25F);
                }
            } catch (Throwable var9) {
                warn("combo hit", var9);
            }
        }
    }

    public static void tick(Object var0) {
        try {
            ticks++;
            Map var1 = map("SPEED");
            var var2 = map("STORMS");
            ACTIVE_SPEED.retainAll(var1.keySet());
            ACTIVE_STORM.retainAll(var2.keySet());
            LAST_COUNT.keySet().removeIf(var1x -> !var1.containsKey(var1x) && LAST_COUNT.size() > 512);

            for (Object var4 : new ArrayList(var1.values())) {
                Object var5 = field(var4, "player");
                UUID var6 = id(var5);
                if (ACTIVE_SPEED.add(var6)) {
                    CrimsonThreadBridge.action(var5, "&d&lRELENTLESS &8| &f+20% movement speed!");
                    sound(var5, "minecraft:entity.player.attack.sweep", 0.75F, 1.35F);
                    try (OwnParticles.Scope own = OwnParticles.by(var5)) {
                        burst(var5, 18);
                    }
                }

                if (ticks % 8 == 0) {
                    try (OwnParticles.Scope own = OwnParticles.by(var5)) {
                        burst(var5, 3);
                    }
                }
            }

            for (Entry var9 : new ArrayList<>(var2.entrySet())) {
                UUID var10 = (UUID)var9.getKey();
                Object var11 = Class.forName("org.bukkit.Bukkit").getMethod("getPlayer", UUID.class).invoke(null, var10);
                if (var11 != null) {
                    if (ACTIVE_STORM.add(var10)) {
                        CrimsonThreadBridge.action(var11, "&d&lBLOODSTORM &8| &7Crimson echoes are active!");
                        sound(var11, "minecraft:entity.wither.spawn", 0.55F, 1.4F);
                        sound(var11, "minecraft:block.respawn_anchor.charge", 0.8F, 0.85F);
                        try (OwnParticles.Scope own = OwnParticles.by(var11)) {
                            burst(var11, 26);
                        }
                    }

                    if (ticks % 7 == 0) {
                        try (OwnParticles.Scope own = OwnParticles.by(var11)) {
                            burst(var11, 4);
                        }
                    }
                }
            }
        } catch (Throwable var7) {
            warn("visual tick", var7);
        }
    }

    public static void clearAll() {
        ACTIVE_SPEED.clear();
        ACTIVE_STORM.clear();
        LAST_COUNT.clear();
        WARNED.clear();
        ticks = 0;
    }
}
