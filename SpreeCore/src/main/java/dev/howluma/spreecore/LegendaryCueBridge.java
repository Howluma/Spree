package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LegendaryCueBridge {
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = new HashSet<>();
    private static final Map<UUID, Long> ICE = new HashMap<>();
    private static final Map<UUID, Long> SHATTER = new HashMap<>();
    private static final Map<UUID, Long> FROST = new HashMap<>();
    private static final Map<UUID, Long> RIFT = new HashMap<>();
    private static final ThreadLocal<Set<UUID>> RIFT_BEFORE = new ThreadLocal<>();
    private static final ThreadLocal<LegendaryCueBridge.Hit> DAMAGE = new ThreadLocal<>();

    private LegendaryCueBridge() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[LegendaryCue] " + var0 + ": " + var1, var1);
        }
    }

    private static boolean player(Object var0) {
        try {
            return Class.forName("org.bukkit.entity.Player").isInstance(var0);
        } catch (Throwable var2) {
            return false;
        }
    }

    private static UUID id(Object var0) throws Exception {
        return (UUID)CrimsonThreadBridge.call(var0, "getUniqueId");
    }

    private static double num(Object var0, String var1) throws Exception {
        return ((Number)CrimsonThreadBridge.call(var0, var1)).doubleValue();
    }

    public static void onFrostbite(Object var0, Object var1, Object var2) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                if (!player(var2) || !FrostbiteBridge.isAffected(var2)) {
                    return;
                }

                long var3 = System.currentTimeMillis();
                UUID var5 = id(var1);
                if (var3 < FROST.getOrDefault(var5, 0L)) {
                    return;
                }

                FROST.put(var5, var3 + 9000L);
                CrimsonThreadBridge.action(var2, "&b&lFROSTBITE &8| &7Your movement and attacks are slowed!");
                CrimsonThreadBridge.action(var1, "&b&lFROSTBITE &8| &7You chilled your opponent");
                snow(var2, 18);
                CrimsonThreadBridge.sound(var2, "minecraft:block.glass.break", 0.8F, 1.6F);
                CrimsonThreadBridge.sound(var2, "minecraft:block.powder_snow.step", 0.65F, 0.75F);
                CrimsonThreadBridge.sound(var1, "minecraft:block.amethyst_block.hit", 0.6F, 1.6F);
            } catch (Throwable var6) {
                warn("frostbite", var6);
            }
        }
    }

    public static void onIceLock(Object var0, Object var1, Object var2) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            try {
                if (!player(var2)) {
                    return;
                }

                Field var3 = var0.getClass().getDeclaredField("frozen");
                var3.setAccessible(true);
                if (!(var3.get(var0) instanceof Map var5)) {
                    return;
                }

                long var6 = System.currentTimeMillis();
                UUID var8 = id(var2);
                if (!(var5.get(var8) instanceof Long var9 && var9 > var6 + 150L)) {
                    return;
                }

                if (var6 < ICE.getOrDefault(var8, 0L)) {
                    return;
                }

                ICE.put(var8, var6 + 1800L);
                CrimsonThreadBridge.action(var2, "&b&lICE LOCK &8| &7You have been frozen in place!");
                CrimsonThreadBridge.action(var1, "&b&lICE LOCK &8| &7Your target has been frozen");
                snow(var2, 30);
                CrimsonThreadBridge.sound(var2, "minecraft:block.glass.break", 0.85F, 0.58F);
                CrimsonThreadBridge.sound(var2, "minecraft:block.amethyst_cluster.fall", 0.7F, 0.65F);
            } catch (Throwable var11) {
                warn("Ice Lock feedback", var11);
            }
        }
    }

    public static void beforeShatter(Object var0, Object var1) {
        try {
            DAMAGE.set(new LegendaryCueBridge.Hit(var1, num(var1, "getDamage")));
        } catch (Throwable var3) {
            DAMAGE.remove();
        }
    }

    public static void afterShatter(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            LegendaryCueBridge.Hit var2 = DAMAGE.get();
            DAMAGE.remove();
            if (var2 != null && var2.event == var1) {
                try {
                    if (Boolean.TRUE.equals(CrimsonThreadBridge.call(var1, "isCancelled"))) {
                        return;
                    }

                    double var3 = num(var1, "getDamage");
                    if (var3 < var2.before + 0.001 || var2.before <= 0.0) {
                        return;
                    }

                    Object var5 = CrimsonThreadBridge.call(var1, "getEntity");
                    Object var6 = CrimsonThreadBridge.call(var1, "getDamager");
                    if (!player(var6) || !player(var5)) {
                        return;
                    }

                    long var7 = System.currentTimeMillis();
                    UUID var9 = id(var6);
                    if (var7 < SHATTER.getOrDefault(var9, 0L)) {
                        return;
                    }

                    SHATTER.put(var9, var7 + 1100L);
                    CrimsonThreadBridge.action(var5, "&b&lSHATTERPOINT &8| &7Your frost was shattered!");
                    CrimsonThreadBridge.action(var6, "&b&lSHATTERPOINT &8| &7Bonus damage triggered");
                    snow(var5, 20);
                    CrimsonThreadBridge.sound(var5, "minecraft:block.glass.break", 0.65F, 0.9F);
                    CrimsonThreadBridge.sound(var6, "minecraft:block.amethyst_cluster.hit", 0.55F, 1.1F);
                } catch (Throwable var10) {
                    warn("Shatterpoint feedback", var10);
                }
            }
        }
    }

    private static void snow(Object var0, int var1) {
        LegendaryFx216.entity(var0, "tundra_freeze");

        try {
            Class var2 = Class.forName("org.bukkit.Particle");
            Enum var3 = Enum.valueOf(var2.asSubclass(Enum.class), "SNOWFLAKE");
            Object var4 = CrimsonThreadBridge.call(var0, "getLocation");
            CrimsonThreadBridge.call(var4, "add", 0.0, 1.0, 0.0);
            CrimsonThreadBridge.call(
                CrimsonThreadBridge.call(var0, "getWorld"), "spawnParticle", var3, var4, var1, 0.32, 0.6, 0.32, 0.04
            );
        } catch (Throwable var5) {
            warn("snowflake particle", var5);
        }
    }

    private static Map<?, ?> currentRiftSlow() throws Exception {
        Field var0 = GlacialRiftBridge.class.getDeclaredField("SLOWED");
        var0.setAccessible(true);
        return (Map<?, ?>)var0.get(null);
    }

    public static void beforeRift() {
        try {
            HashSet var0 = new HashSet();

            for (Object var2 : currentRiftSlow().keySet()) {
                if (var2 instanceof UUID var3) {
                    var0.add(var3);
                }
            }

            RIFT_BEFORE.set(var0);
        } catch (Throwable var4) {
            RIFT_BEFORE.remove();
            warn("frost trail snapshot", var4);
        }
    }

    public static void afterRift() {
        Set var0 = RIFT_BEFORE.get();
        RIFT_BEFORE.remove();
        if (var0 != null) {
            try {
                long var1 = System.currentTimeMillis();

                for (Entry var4 : currentRiftSlow().entrySet()) {
                    if (var4.getKey() instanceof UUID var5 && !var0.contains(var5) && var1 >= RIFT.getOrDefault(var5, 0L)) {
                        Object var10 = var4.getValue();
                        Field var7 = var10.getClass().getDeclaredField("player");
                        var7.setAccessible(true);
                        Object var8 = var7.get(var10);
                        if (player(var8)) {
                            RIFT.put(var5, var1 + 5000L);
                            CrimsonThreadBridge.action(var8, "&b&lFROZEN TERRITORY &8| &7Movement and attacks slowed!");
                            Field owner = var10.getClass().getDeclaredField("owner");
                            owner.setAccessible(true);
                            try (OwnParticles.Scope own = OwnParticles.by(owner.get(var10))) {
                                snow(var8, 20);
                            }
                            CrimsonThreadBridge.sound(var8, "minecraft:block.powder_snow.step", 0.8F, 0.7F);
                            CrimsonThreadBridge.sound(var8, "minecraft:block.snow.break", 0.6F, 0.8F);
                        }
                    }
                }
            } catch (Throwable var9) {
                warn("frost trail entry feedback", var9);
            }
        }
    }

    public static void clearAll() {
        ICE.clear();
        FROST.clear();
        SHATTER.clear();
        RIFT.clear();
        DAMAGE.remove();
        RIFT_BEFORE.remove();
    }

    private record Hit(Object event, double before) {
    }
}
