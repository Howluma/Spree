package dev.howluma.spreecore.expansion;

import dev.howluma.spreecore.OwnParticles;
import dev.howluma.spreecore.LegendaryFx216;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Logger;

public final class DarkheartEffects {
    private static final Map<UUID, UUID> active = new HashMap<>();
    private static Object plugin;
    private static long lastTick = -1L;
    private static boolean warned;

    private DarkheartEffects() {
    }

    public static void install(Object var0) {
        plugin = var0;
        warned = false;
    }

    public static void shutdown() {
        active.clear();
        plugin = null;
        lastTick = -1L;
    }

    public static void tick(Object var0) {
        if (plugin != null && var0 != null) {
            try {
                long var1 = ((Number)field(var0, "tick")).longValue();
                if (var1 == lastTick) {
                    return;
                }

                lastTick = var1;
                Map<?, ?> var3 = (Map)field(var0, "chains");
                HashSet var4 = new HashSet();

                for (Entry var6 : new ArrayList<>(var3.entrySet())) {
                    UUID var7 = (UUID)var6.getKey();
                    Object var8 = var6.getValue();
                    UUID var9 = (UUID)field(var8, "target");
                    long var10 = ((Number)field(var8, "end")).longValue();
                    if (var10 > var1) {
                        Object var12 = player(var7);
                        Object var13 = player(var9);
                        if (var12 != null && var13 != null && sameWorld(var12, var13) && online(var12) && online(var13)) {
                            var4.add(var7);
                            UUID var14 = active.put(var7, var9);
                            if (!var9.equals(var14)) {
                                cue(var12, "minecraft:block.respawn_anchor.deplete", 0.9F, 0.72F);
                                cue(var13, "minecraft:block.chain.place", 1.0F, 0.66F);
                            }

                            if (var1 % 5L == 0L) {
                                weakness(var13);
                            }
                        }
                    }
                }

                active.keySet().retainAll(var4);
            } catch (Throwable var15) {
                if (!warned) {
                    warned = true;
                    log("Darkheart chain debuff temporarily unavailable: " + var15);
                }

                active.clear();
            }
        }
    }

    public static void exchangeSuccessful(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            LegendaryFx216.entity(var1, "abyssal_exchange");
            LegendaryFx216.entity(var0, "abyssal_exchange");
            if (plugin != null && var1 != null) {
                try {
                    potion(var1, "BLINDNESS", 100, 0, true, true);
                    potion(var1, "WITHER", 100, 4, true, true);
                    cue(var1, "minecraft:block.respawn_anchor.deplete", 1.15F, 0.65F);
                    cue(var0, "minecraft:entity.enderman.teleport", 0.9F, 1.1F);
                } catch (Throwable var3) {
                    log("Abyssal Exchange debuffs failed: " + var3);
                }
            }
        }
    }

    private static void weakness(Object var0) {
        try {
            Object var1 = potionType("WEAKNESS");
            Object var2 = quiet(var0, "getPotionEffect", var1);
            if (var2 != null) {
                int var3 = ((Number)call(var2, "getAmplifier")).intValue();
                int var4 = ((Number)call(var2, "getDuration")).intValue();
                if (var3 > 0 || var3 == 0 && var4 > 40) {
                    return;
                }
            }

            potion(var0, "WEAKNESS", 16, 0, false, true);
        } catch (Throwable var5) {
            if (!warned) {
                warned = true;
                log("Weakness application unavailable: " + var5);
            }
        }
    }

    private static void potion(Object var0, String var1, int var2, int var3, boolean var4, boolean var5) throws Exception {
        Object var6 = potionType(var1);
        Class var7 = Class.forName("org.bukkit.potion.PotionEffect");
        Object var8 = var7.getConstructor(
                Class.forName("org.bukkit.potion.PotionEffectType"),
                int.class,
                int.class,
                boolean.class,
                boolean.class,
                boolean.class
            )
            .newInstance(var6, var2, var3, false, var4, var5);
        call(var0, "addPotionEffect", var8);
    }

    private static Object potionType(String var0) throws Exception {
        return Class.forName("org.bukkit.potion.PotionEffectType").getField(var0).get(null);
    }

    private static void cue(Object var0, String var1, float var2, float var3) {
        try {
            Object var4 = call(var0, "getWorld");
            call(var4, "playSound", call(var0, "getLocation"), var1, var2, var3);
        } catch (Throwable var5) {
        }
    }

    private static Object player(UUID var0) throws Exception {
        return Class.forName("org.bukkit.Bukkit").getMethod("getPlayer", UUID.class).invoke(null, var0);
    }

    private static boolean sameWorld(Object var0, Object var1) {
        return Objects.equals(quiet(var0, "getWorld"), quiet(var1, "getWorld"));
    }

    private static boolean online(Object var0) {
        return Boolean.TRUE.equals(quiet(var0, "isOnline")) && !Boolean.TRUE.equals(quiet(var0, "isDead"));
    }

    private static Object field(Object var0, String var1) throws Exception {
        Class var2 = var0.getClass();
        Field var3 = null;

        while (var2 != null) {
            try {
                var3 = var2.getDeclaredField(var1);
                break;
            } catch (NoSuchFieldException var5) {
                var2 = var2.getSuperclass();
            }
        }

        if (var3 == null) {
            throw new NoSuchFieldException(var1);
        }

        var3.setAccessible(true);
        return var3.get(var0);
    }

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    private static Object quiet(Object var0, String var1, Object... var2) {
        try {
            return call(var0, var1, var2);
        } catch (Throwable var4) {
            return null;
        }
    }

    private static void log(String var0) {
        if (quiet(plugin, "getLogger") instanceof Logger var2) {
            var2.warning("[Darkheart] " + var0);
        }
    }
}
