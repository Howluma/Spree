package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class StormbreakerTierBridge {
    private static final Logger LOG = Logger.getLogger("SpreeCore.Stormbreaker");
    private static final String ROOT = "legendary.weapons.stormbreaker.";
    private static final Set<String> WARNED = new HashSet<>();
    private static final Map<UUID, StormbreakerTierBridge.Charge> CHARGES = new HashMap<>();
    private static final Map<UUID, StormbreakerTierBridge.Brand> BRANDS = new HashMap<>();
    private static final Map<UUID, Long> CLAP_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> TEMPEST_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> BRAND_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, StormbreakerTierBridge.Tempest> STORMS = new HashMap<>();
    private static final ThreadLocal<StormbreakerTierBridge.DamageAttempt> INTERNAL_HIT = new ThreadLocal<>();
    private static Object plugin;
    private static Object manager;
    private static Object task;
    private static Object SPARK;
    private static Object DAMAGE_PARTICLE;
    private static Object GLOW;
    private static Object CLOUD;
    private static Object FLASH;

    private StormbreakerTierBridge() {
    }

    static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[Stormbreaker] " + var0 + ": " + var1, var1);
        }
    }

    private static Class<?> api(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    private static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    private static double num(Object var0, String var1) throws ReflectiveOperationException {
        return ((Number)call(var0, var1)).doubleValue();
    }

    private static int configInt(String var0, int var1, int var2, int var3) {
        int var10000;
        try {
            Object var4 = call(plugin, "getConfig");
            int var5 = ((Number)call(var4, "getInt", "legendary.weapons.stormbreaker." + var0, var1)).intValue();
            var10000 = Math.max(var2, Math.min(var3, var5));
        } catch (Throwable var6) {
            warn("config " + var0, var6);
            return LegendaryTune1854.stormInt(var1, var0);
        }

        return LegendaryTune1854.stormInt(var10000, var0);
    }

    private static double configDouble(String var0, double var1, double var3, double var5) {
        double var10000;
        try {
            Object var7 = call(plugin, "getConfig");
            double var8 = ((Number)call(var7, "getDouble", "legendary.weapons.stormbreaker." + var0, var1)).doubleValue();
            var10000 = Double.isFinite(var8) ? Math.max(var3, Math.min(var5, var8)) : var1;
        } catch (Throwable var10) {
            warn("config " + var0, var10);
            return LegendaryTune1854.stormDouble(var1, var0);
        }

        return LegendaryTune1854.stormDouble(var10000, var0);
    }

    private static boolean enabled() {
        try {
            return yes(call(call(plugin, "getConfig"), "getBoolean", "legendary.enabled", true));
        } catch (Throwable var1) {
            warn("legendary switch", var1);
            return false;
        }
    }

    private static UUID id(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "getUniqueId");
    }

    private static boolean isPlayer(Object var0) {
        try {
            return api("org.bukkit.entity.Player").isInstance(var0);
        } catch (Throwable var2) {
            return false;
        }
    }

    private static boolean online(Object var0) {
        try {
            return var0 != null && yes(call(var0, "isOnline")) && !yes(call(var0, "isDead"));
        } catch (Throwable var2) {
            return false;
        }
    }

    private static int streak(Object var0) throws ReflectiveOperationException {
        return ((Number)call(call(plugin, "streaks"), "streak", var0)).intValue();
    }

    private static boolean hasStormbreaker(Object var0) throws ReflectiveOperationException {
        if (!isPlayer(var0)) {
            return false;
        }

        Object var1 = call(call(var0, "getInventory"), "getItemInMainHand");
        Object var2 = call(manager, "type", var1);
        if (var2 == null) {
            return false;
        }

        Field var3 = var2.getClass().getField("id");
        return "stormbreaker".equals(var3.get(var2));
    }

    private static boolean qualifies(Object var0, int var1) throws ReflectiveOperationException {
        return enabled() && online(var0) && hasStormbreaker(var0) && streak(var0) >= var1;
    }

    private static boolean enemy(Object var0, Object var1) {
        try {
            return isPlayer(var0)
                && isPlayer(var1)
                && online(var0)
                && online(var1)
                && TundraTierBridge.canHitPlayer(var0, var1);
        } catch (Throwable var3) {
            warn("PvP/team check", var3);
            return false;
        }
    }

    private static Object loc(Object var0) throws ReflectiveOperationException {
        return call(var0, "getLocation");
    }

    private static Object world(Object var0) throws ReflectiveOperationException {
        return call(var0, "getWorld");
    }

    private static double distanceSq(Object var0, Object var1) throws ReflectiveOperationException {
        return !world(var0).equals(world(var1))
            ? Double.POSITIVE_INFINITY
            : ((Number)call(loc(var0), "distanceSquared", loc(var1))).doubleValue();
    }

    private static Collection<?> players() throws ReflectiveOperationException {
        return (Collection<?>)api("org.bukkit.Bukkit").getMethod("getOnlinePlayers").invoke(null);
    }

    private static Object player(UUID var0) throws ReflectiveOperationException {
        return api("org.bukkit.Bukkit").getMethod("getPlayer", UUID.class).invoke(null, var0);
    }

    private static void later(Runnable var0, long var1) throws ReflectiveOperationException {
        Object var3 = api("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null);
        call(var3, "runTaskLater", plugin, OwnParticles.carry(var0), Math.max(1L, var1));
    }

    private static void cue(Object var0, String var1) {
        try {
            CrimsonThreadBridge.action(var0, var1);
        } catch (Throwable var3) {
            warn("actionbar", var3);
        }
    }

    private static void sound(Object var0, String var1, float var2, float var3) {
        LegendaryFx216.stormCue(var0, var1);

        try {
            call(world(var0), "playSound", loc(var0), var1, var2, var3);
        } catch (Throwable var5) {
            warn("sound " + var1, var5);
        }
    }

    private static Object particle(String var0) throws Exception {
        return Enum.valueOf(api("org.bukkit.Particle").asSubclass(Enum.class), var0);
    }

    private static Object particle(String var0, String var1) throws Exception {
        try {
            return particle(var0);
        } catch (Throwable var3) {
            return particle(var1);
        }
    }

    private static void spawn(
        Object var0, Object var1, Object var2, int var3, double var4, double var6, double var8, double var10
    ) {
        try {
            call(var0, "spawnParticle", var2, var1, var3, var4, var6, var8, var10, null);
        } catch (Throwable var13) {
            warn("particle spawn", var13);
        }
    }

    private static void sparks(Object var0, int var1) {
        try {
            if (SPARK == null) {
                SPARK = particle("ELECTRIC_SPARK", "CRIT");
            }

            Object var2 = loc(var0);
            call(var2, "add", 0.0, 1.0, 0.0);
            spawn(world(var0), var2, SPARK, var1, 0.35, 0.55, 0.35, 0.025);
        } catch (Throwable var3) {
            warn("sparks", var3);
        }
    }

    private static void glowBurst(Object var0, int var1) {
        try {
            if (GLOW == null) {
                GLOW = particle("GLOW", "END_ROD");
            }

            Object var2 = loc(var0);
            call(var2, "add", 0.0, 1.05, 0.0);
            spawn(world(var0), var2, GLOW, var1, 0.28, 0.45, 0.28, 0.02);
        } catch (Throwable var3) {
            warn("glow", var3);
        }
    }

    private static void cloud(Object var0, int var1) {
        try {
            if (CLOUD == null) {
                CLOUD = particle("CLOUD", "WHITE_ASH");
            }

            Object var2 = loc(var0);
            call(var2, "add", 0.0, 0.18, 0.0);
            spawn(world(var0), var2, CLOUD, var1, 0.45, 0.12, 0.45, 0.01);
        } catch (Throwable var3) {
            warn("cloud", var3);
        }
    }

    private static void flash(Object var0) {
        try {
            if (FLASH == null) {
                FLASH = particle("FLASH", "END_ROD");
            }

            Object var1 = loc(var0);
            call(var1, "add", 0.0, 1.0, 0.0);
            spawn(world(var0), var1, FLASH, 1, 0.02, 0.02, 0.02, 0.0);
        } catch (Throwable var2) {
            warn("flash", var2);
        }
    }

    private static void ring(Object var0, double var1, int var3) {
        LegendaryFx216.entity(var0, "stormbreaker_cloud");

        try {
            if (SPARK == null) {
                SPARK = particle("ELECTRIC_SPARK", "CRIT");
            }

            if (GLOW == null) {
                GLOW = particle("GLOW", "END_ROD");
            }

            Object var4 = loc(var0);
            Object var5 = world(var0);

            for (int var6 = 0; var6 < var3; var6++) {
                double var7 = var6 * 2.0 * Math.PI / var3;
                Object var9 = call(var4, "clone");
                call(var9, "add", Math.cos(var7) * var1, 0.13, Math.sin(var7) * var1);
                spawn(var5, var9, SPARK, 1, 0.0, 0.0, 0.0, 0.0);
                if (var6 % 4 == 0) {
                    spawn(var5, var9, GLOW, 1, 0.02, 0.02, 0.02, 0.0);
                }
            }
        } catch (Throwable var10) {
            warn("shockwave visuals", var10);
        }
    }

    private static void pillarAt(Object var0, Object var1, double var2) {
        try {
            if (SPARK == null) {
                SPARK = particle("ELECTRIC_SPARK", "CRIT");
            }

            if (GLOW == null) {
                GLOW = particle("GLOW", "END_ROD");
            }

            for (int var4 = 0; var4 < 8; var4++) {
                Object var5 = call(var1, "clone");
                call(var5, "add", 0.0, var2 / 7.0 * var4, 0.0);
                spawn(var0, var5, SPARK, 2, 0.14, 0.05, 0.14, 0.01);
                if (var4 % 2 == 0) {
                    spawn(var0, var5, GLOW, 1, 0.08, 0.03, 0.08, 0.01);
                }
            }
        } catch (Throwable var6) {
            warn("pillar", var6);
        }
    }

    private static boolean trueHit(Object var0, Object var1, double var2) {
        return LegendaryCombat216.dealPlayer(var0, var1, var2);
    }

    private static boolean validHit(Object var0) {
        try {
            return !yes(call(var0, "isCancelled")) && num(var0, "getFinalDamage") > 0.0;
        } catch (Throwable var2) {
            return false;
        }
    }

    public static boolean onInteract(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            if (!hasStormbreaker(var2)) {
                return false;
            }

            Object var3 = call(var1, "getAction");
            return String.valueOf(var3).startsWith("RIGHT_CLICK");
        } catch (Throwable var4) {
            warn("legacy right-click suppression", var4);
            return false;
        }
    }

    public static boolean onSwap(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            if (!hasStormbreaker(var2)) {
                return false;
            }

            call(var1, "setCancelled", true);
            if (enabled() && online(var2)) {
                if (yes(call(var2, "isSneaking"))) {
                    tempest(var2);
                } else {
                    thunderclap(var2);
                }

                return true;
            } else {
                return true;
            }
        } catch (Throwable var3) {
            warn("F activation", var3);
            return false;
        }
    }

    public static boolean onDamage(Object var0, Object var1) {
        try {
            StormbreakerTierBridge.DamageAttempt var2 = INTERNAL_HIT.get();
            if (var2 != null) {
                var2.event = var1;
                return false;
            }

            Object var3 = call(var1, "getDamager");
            Object var4 = call(var1, "getEntity");
            if (!isPlayer(var3)) {
                return false;
            }

            boolean var5 = hasStormbreaker(var3);
            if (isPlayer(var4) && var3 != var4) {
                UUID var6 = id(var4);
                UUID var7 = id(var3);
                StormbreakerTierBridge.Brand var8 = BRANDS.get(var6);
                if (var8 != null
                    && var8.target.equals(var7)
                    && System.currentTimeMillis() < var8.expires
                    && !var8.pending
                    && enemy(var4, var3)
                    && validHit(var1)) {
                    var8.pending = true;
                    later(() -> dischargeAfterEvent(var8, var1, var4, var3), 1L);
                }

                if (!var5) {
                    return false;
                }

                if (enabled() && online(var3) && enemy(var3, var4) && validHit(var1)) {
                    StormbreakerTierBridge.Charge var9 = CHARGES.get(var7);
                    long var10 = System.currentTimeMillis();
                    if (var9 != null && !var9.pending && var9.chargedUntil > var10) {
                        call(
                            var1,
                            "setDamage",
                            num(var1, "getDamage") + configDouble("static-momentum-bonus-damage", 3.0, 0.0, 20.0)
                        );
                        var9.pending = true;
                        later(() -> chargedAfterEvent(var9, var1, var3, var4), 1L);
                    }

                    return false;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } catch (Throwable var12) {
            warn("melee damage", var12);
            return false;
        }
    }

    public static double adjustLegacyDouble(double var0, Object var2, String var3) {
        return "STORMBREAKER".equals(String.valueOf(var2)) && "passive-chance".equals(var3) ? 0.0 : var0;
    }

    private static void chargedAfterEvent(StormbreakerTierBridge.Charge var0, Object var1, Object var2, Object var3) {
        try (OwnParticles.Scope own = OwnParticles.by(var2)) {
            try {
                var0.pending = false;
                if (CHARGES.get(id(var2)) != var0 || !validHit(var1) || !online(var2)) {
                    return;
                }

                long var4 = System.currentTimeMillis();
                var0.chargedUntil = 0L;
                var0.distance = 0.0;
                var0.nextCharge = var4 + configInt("static-momentum-cooldown-seconds", 4, 0, 60) * 1000L;
                cue(var2, "&b&lSTATIC MOMENTUM &8| &7Charged hit unleashed!");
                cue(var3, "&b&lSHOCKED &8| &7A charged Stormbreaker hit struck you!");
                sound(var2, "minecraft:entity.lightning_bolt.impact", 0.7F, 1.65F);
                sound(var3, "minecraft:block.beacon.power_select", 0.65F, 1.8F);
                flash(var3);
                sparks(var3, 22);
                glowBurst(var3, 10);
                LegendaryTune1854.staticStrike(var3);
                if (streak(var2) >= configInt("stormbrand-unlock", 10, 0, 100)) {
                    BRANDS.put(
                        id(var2),
                        new StormbreakerTierBridge.Brand(
                            id(var2), id(var3), var4 + configInt("stormbrand-duration-seconds", 5, 1, 30) * 1000L
                        )
                    );
                    cue(var2, "&b&lSTORMBRAND &8| &7Your target is electrically marked");
                    cue(var3, "&b&lSTORMBRAND &8| &7Hitting the wielder will discharge this mark!");
                    flash(var3);
                    sparks(var3, 18);
                    glowBurst(var3, 8);
                    sound(var3, "minecraft:block.respawn_anchor.charge", 0.65F, 1.4F);
                }
            } catch (Throwable var6) {
                warn("charged hit confirmation", var6);
            }
        }
    }

    private static void dischargeAfterEvent(StormbreakerTierBridge.Brand var0, Object var1, Object var2, Object var3) {
        try (OwnParticles.Scope own = OwnParticles.by(var2)) {
            try {
                var0.pending = false;
                if (BRANDS.get(var0.owner) != var0 || !validHit(var1) || !online(var2) || !online(var3)) {
                    return;
                }

                if (!enemy(var2, var3)) {
                    return;
                }

                long var4 = System.currentTimeMillis();
                long var6 = BRAND_COOLDOWNS.getOrDefault(var0.target, 0L);
                if (var6 > var4) {
                    return;
                }

                if (!trueHit(var2, var3, configDouble("stormbrand-damage-hearts", 1.0, 0.0, 10.0) * 2.0)) {
                    return;
                }

                BRANDS.remove(var0.owner);
                BRAND_COOLDOWNS.put(var0.target, var4 + configInt("stormbrand-per-target-cooldown-seconds", 7, 1, 60) * 1000L);
                cue(var2, "&b&lSTORMBRAND &8| &7Counterattack discharged!");
                cue(var3, "&b&lSTORMBRAND &8| &71 heart true damage");
                sound(var3, "minecraft:entity.lightning_bolt.thunder", 0.45F, 1.5F);
                flash(var3);
                sparks(var3, 20);
                cloud(var3, 8);
                Object var8 = loc(var2);
                Object var9 = loc(var3);
                double var10 = num(var9, "getX") - num(var8, "getX");
                double var12 = num(var9, "getZ") - num(var8, "getZ");
                double var14 = Math.max(0.001, Math.hypot(var10, var12));
                Object var16 = api("org.bukkit.util.Vector")
                    .getConstructor(double.class, double.class, double.class)
                    .newInstance(var10 / var14 * 0.45, 0.16, var12 / var14 * 0.45);
                call(var3, "setVelocity", var16);
            } catch (Throwable var17) {
                warn("Stormbrand discharge", var17);
            }
        }
    }

    private static long remaining(Map<UUID, Long> var0, UUID var1) {
        return Math.max(0L, var0.getOrDefault(var1, 0L) - System.currentTimeMillis());
    }

    private static void locked(Object var0, int var1, String var2) {
        cue(var0, "&c" + var2 + " unlocks at Spree " + var1);
    }

    private static void thunderclap(Object var0) throws ReflectiveOperationException {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            int var1 = configInt("thunderclap-unlock", 5, 0, 100);
            if (streak(var0) < var1) {
                locked(var0, var1, "Thunderclap");
            } else {
                UUID var2 = id(var0);
                long var3 = remaining(CLAP_COOLDOWNS, var2);
                if (var3 > 0L) {
                    cue(var0, "&7Thunderclap ready in &f" + (var3 + 999L) / 1000L + "s");
                } else {
                    int var5 = configInt("thunderclap-cooldown-seconds", 35, 1, 300);
                    CLAP_COOLDOWNS.put(var2, System.currentTimeMillis() + var5 * 1000L);
                    double var6 = configDouble("thunderclap-radius-blocks", 4.0, 1.0, 12.0);
                    double var8 = configDouble("thunderclap-damage-hearts", 2.0, 0.0, 20.0);
                    cue(var0, "&b&lTHUNDERCLAP &8| &7Shockwave unleashed!");
                    sound(var0, "minecraft:item.trident.thunder", 1.0F, 0.75F);
                    sound(var0, "minecraft:entity.generic.explode", 0.7F, 1.25F);
                    flash(var0);
                    ring(var0, var6, 36);
                    ring(var0, Math.max(0.8, var6 * 0.66), 28);
                    cloud(var0, 16);
                    sparks(var0, 32);
                    glowBurst(var0, 12);

                    for (Object var11 : new ArrayList<>(players())) {
                        if (enemy(var0, var11)) {
                            try {
                                Object var12 = loc(var0);
                                Object var13 = loc(var11);
                                double var14 = num(var13, "getX") - num(var12, "getX");
                                double var16 = num(var13, "getZ") - num(var12, "getZ");
                                double var18 = num(var13, "getY") - num(var12, "getY");
                                double var20 = Math.hypot(var14, var16);
                                if (!(var20 > var6) && !(Math.abs(var18) > 2.7) && trueHit(var0, var11, var8 * 2.0)) {
                                    if (var20 < 0.01) {
                                        var14 = 1.0;
                                        var16 = 0.0;
                                        var20 = 1.0;
                                    }

                                    Class var22 = api("org.bukkit.util.Vector");
                                    Object var23 = var22.getConstructor(double.class, double.class, double.class)
                                        .newInstance(var14 / var20 * 2.25, 0.84, var16 / var20 * 2.25);
                                    call(var11, "setVelocity", var23);
                                    call(var11, "setSprinting", false);
                                    cue(var11, "&b&lTHUNDERCLAP &8| &73 hearts true damage and knockback!");
                                    sound(var11, "minecraft:entity.player.attack.knockback", 0.8F, 1.0F);
                                    flash(var11);
                                    sparks(var11, 18);
                                }
                            } catch (Throwable var24) {
                                warn("thunderclap target", var24);
                            }
                        }
                    }
                }
            }
        }
    }

    private static void tempest(Object var0) throws ReflectiveOperationException {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            int var1 = configInt("tempest-unlock", 15, 0, 100);
            if (streak(var0) < var1) {
                locked(var0, var1, "Tempest");
            } else {
                UUID var2 = id(var0);
                long var3 = remaining(TEMPEST_COOLDOWNS, var2);
                if (var3 > 0L) {
                    cue(var0, "&7Tempest ready in &f" + (var3 + 999L) / 1000L + "s");
                } else {
                    int var5 = configInt("tempest-cooldown-seconds", 75, 1, 600);
                    TEMPEST_COOLDOWNS.put(var2, System.currentTimeMillis() + var5 * 1000L);
                    StormbreakerTierBridge.Tempest var6 = new StormbreakerTierBridge.Tempest(var0, var2, world(var0));
                    STORMS.put(var2, var6);
                    cue(var0, "&b&lTEMPEST &8| &7Storm active for 8 seconds!");
                    sound(var0, "minecraft:entity.lightning_bolt.thunder", 0.75F, 0.8F);
                    flash(var0);
                    sparks(var0, 35);
                    cloud(var0, 16);
                    glowBurst(var0, 10);
                }
            }
        }
    }

    private static void tickStormOriginal1853(StormbreakerTierBridge.Tempest var0) throws ReflectiveOperationException {
        Object var1 = var0.caster;
        if (online(var1)
            && hasStormbreaker(var1)
            && streak(var1) >= configInt("tempest-unlock", 15, 0, 100)
            && var0.world.equals(world(var1))) {
            var0.ticks++;
            if (var0.ticks % 6 == 0) {
                sparks(var1, 6);
                cloud(var1, 3);
            }

            if (var0.ticks % 20 == 0) {
                cue(var1, "&b&lTEMPEST &8| &7The storm is hunting nearby enemies");
            }

            int var2 = configInt("tempest-duration-seconds", 8, 1, 30) * 20;
            int var3 = configInt("tempest-strike-interval-ticks", 40, 10, 120);
            if (var0.ticks % var3 == 0 && var0.ticks <= var2) {
                Object var4 = null;
                double var5 = Double.MAX_VALUE;
                double var7 = configDouble("tempest-radius-blocks", 7.0, 2.0, 20.0);

                for (Object var10 : players()) {
                    if (enemy(var1, var10)) {
                        double var11 = distanceSq(var1, var10);
                        if (var11 <= var7 * var7) {
                            telegraph(var0, var10);
                        }
                    }
                }

                if (var4 != null) {
                }
            }

            if (var0.ticks >= var2) {
                STORMS.remove(var0.id);
                cue(var1, "&8Tempest has ended");
            }
        } else {
            STORMS.remove(var0.id);
        }
    }

    private static void telegraph(StormbreakerTierBridge.Tempest var0, Object var1) throws ReflectiveOperationException {
        Object var2 = var0.caster;
        Object var3 = loc(var1);
        UUID var4 = id(var1);
        cue(var1, "&b&lLIGHTNING INCOMING &8| &7Move to dodge!");
        cue(var2, "&bTempest &8| &7Lightning charging...");
        sound(var1, "minecraft:block.respawn_anchor.charge", 0.8F, 1.6F);
        Object var5 = call(var3, "clone");
        call(var5, "add", 0.0, 0.12, 0.0);
        flash(var1);
        ringAt(var0.world, var5, 1.05, 16);
        pillarAt(var0.world, var5, 2.4);
        later(() -> {
            try {
                ringAt(var0.world, var5, 1.22, 20);
                sparks(var1, 10);
            } catch (Throwable var4x) {
            }
        }, Math.max(1L, configInt("tempest-warning-ticks", 15, 5, 30) / 2));
        later(
            () -> {
                try {
                    if (STORMS.get(var0.id) != var0 && var0.ticks < configInt("tempest-duration-seconds", 8, 1, 30) * 20) {
                        return;
                    }

                    if (!enemy(var2, var1)
                        || !world(var2).equals(var0.world)
                        || !hasStormbreaker(var2)
                        || streak(var2) < configInt("tempest-unlock", 15, 0, 100)) {
                        return;
                    }

                    Object var6 = loc(var1);
                    double var7 = num(var6, "getX") - num(var3, "getX");
                    double var9 = num(var6, "getZ") - num(var3, "getZ");
                    if (Math.hypot(var7, var9) > 1.35 || Math.abs(num(var6, "getY") - num(var3, "getY")) > 2.2) {
                        cue(var1, "&aTempest lightning dodged!");
                        return;
                    }

                    Object var11 = call(var3, "clone");
                    call(var0.world, "strikeLightningEffect", var11);
                    ringAt(var0.world, var5, 1.25, 20);
                    pillarAt(var0.world, var5, 2.9);
                    if (!trueHit(var2, var1, configDouble("tempest-strike-damage-hearts", 1.0, 0.0, 10.0) * 2.0)) {
                        return;
                    }

                    cue(var1, "&b&lTEMPEST &8| &71 heart true damage!");
                    cue(var2, "&b&lTEMPEST &8| &7Lightning struck a player");
                    sound(var1, "minecraft:entity.lightning_bolt.impact", 0.9F, 1.1F);
                    flash(var1);
                    sparks(var1, 24);
                    glowBurst(var1, 12);
                } catch (Throwable var12) {
                    warn("Tempest strike", var12);
                }
            },
            configInt("tempest-warning-ticks", 15, 5, 30)
        );
    }

    private static void ringAt(Object var0, Object var1, double var2, int var4) {
        try {
            if (SPARK == null) {
                SPARK = particle("ELECTRIC_SPARK", "CRIT");
            }

            if (GLOW == null) {
                GLOW = particle("GLOW", "END_ROD");
            }

            for (int var5 = 0; var5 < var4; var5++) {
                double var6 = var5 * 2.0 * Math.PI / var4;
                Object var8 = call(var1, "clone");
                call(var8, "add", var2 * Math.cos(var6), 0.0, var2 * Math.sin(var6));
                spawn(var0, var8, SPARK, 1, 0.0, 0.0, 0.0, 0.0);
                if (var5 % 4 == 0) {
                    spawn(var0, var8, GLOW, 1, 0.02, 0.02, 0.02, 0.0);
                }
            }
        } catch (Throwable var9) {
            warn("Tempest telegraph", var9);
        }
    }

    private static void tickCharge(Object var0, long var1) throws ReflectiveOperationException {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            UUID var3 = id(var0);
            if (!qualifies(var0, 0)) {
                CHARGES.remove(var3);
            } else {
                StormbreakerTierBridge.Charge var4 = CHARGES.computeIfAbsent(var3, var0x -> new StormbreakerTierBridge.Charge());
                Object var5 = loc(var0);
                Object var6 = world(var0);
                double var7 = num(var5, "getX");
                double var9 = num(var5, "getZ");
                if (var4.initialized && var4.world == var6) {
                    double var11 = Math.hypot(var7 - var4.x, var9 - var4.z);
                    var4.x = var7;
                    var4.z = var9;
                    if (var4.chargedUntil > 0L && var4.chargedUntil <= var1) {
                        var4.chargedUntil = 0L;
                        var4.distance = 0.0;
                        cue(var0, "&8Static Momentum charge faded");
                    }

                    if (var4.chargedUntil > var1) {
                        if (var1 % 500L < 45L) {
                            sparks(var0, 3);
                        }
                    } else if (var4.nextCharge <= var1 && !var4.pending) {
                        if (!(var11 < 0.005) && !(var11 > 1.9) && yes(call(var0, "isSprinting"))) {
                            var4.distance += var11;
                            if (var4.distance >= configDouble("static-momentum-distance-blocks", 10.0, 2.0, 50.0)) {
                                var4.distance = 0.0;
                                var4.chargedUntil = var1 + configInt("static-momentum-charge-expiry-seconds", 8, 1, 60) * 1000L;
                                cue(var0, "&b&lSTATIC MOMENTUM &8| &7Next hit is charged!");
                                sound(var0, "minecraft:block.amethyst_cluster.chime", 0.8F, 1.45F);
                                sparks(var0, 16);
                            }
                        }
                    }
                } else {
                    var4.world = var6;
                    var4.x = var7;
                    var4.z = var9;
                    var4.distance = 0.0;
                    var4.chargedUntil = 0L;
                    var4.initialized = true;
                }
            }
        }
    }

    public static void start(Object var0) {
        try {
            if (task != null) {
                stop();
            }

            plugin = var0;
            manager = call(var0, "legendaries");
            Object var1 = api("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null);
            task = call(var1, "runTaskTimer", var0, (Runnable) StormbreakerTierBridge::tick, 1L, 1L);
            LOG.info("Stormbreaker tiers active: Static Momentum / Thunderclap / Stormbrand / Tempest");
        } catch (Throwable var2) {
            warn("Stormbreaker startup", var2);
        }
    }

    public static void tick() {
        long var0 = System.currentTimeMillis();

        try {
            HashSet var2 = new HashSet();

            for (Object var4 : players()) {
                UUID var5 = id(var4);
                var2.add(var5);

                try {
                    tickCharge(var4, var0);
                } catch (Throwable var8) {
                    warn("charge tracking", var8);
                }
            }

            CHARGES.keySet().removeIf(var1 -> !var2.contains(var1));

            for (StormbreakerTierBridge.Brand var12 : new ArrayList<>(BRANDS.values())) {
                if (var12.expires >= var0 && var2.contains(var12.owner)) {
                    try {
                        Object var14 = player(var12.target);
                        if (var14 != null && online(var14) && var0 % 250L < 50L) {
                            try (OwnParticles.Scope own = OwnParticles.by(var12.owner)) {
                                sparks(var14, 6);
                                glowBurst(var14, 3);
                            }
                        }

                        if (var14 != null && online(var14) && var0 % 1000L < 50L) {
                            cue(var14, "&b&lSTORMBRAND &8| &7Hitting the wielder will discharge this mark!");
                        }
                    } catch (Throwable var7) {
                        warn("stormbrand visuals", var7);
                    }
                }
            }

            BRANDS.entrySet().removeIf(var3 -> var3.getValue().expires < var0 || !var2.contains(var3.getKey()));
            CLAP_COOLDOWNS.entrySet().removeIf(var2x -> var2x.getValue() + 120000L < var0);
            TEMPEST_COOLDOWNS.entrySet().removeIf(var2x -> var2x.getValue() + 120000L < var0);
            BRAND_COOLDOWNS.entrySet().removeIf(var2x -> var2x.getValue() + 120000L < var0);

            for (StormbreakerTierBridge.Tempest var13 : new ArrayList<>(STORMS.values())) {
                tickStorm(var13);
            }
        } catch (Throwable var9) {
            warn("Stormbreaker tick", var9);
        }
    }

    public static void stop() {
        try {
            if (task != null) {
                call(task, "cancel");
            }
        } catch (Throwable var1) {
            warn("timer shutdown", var1);
        }

        task = null;
        manager = null;
        plugin = null;
        SPARK = null;
        DAMAGE_PARTICLE = null;
        GLOW = null;
        CLOUD = null;
        FLASH = null;
        CHARGES.clear();
        BRANDS.clear();
        CLAP_COOLDOWNS.clear();
        TEMPEST_COOLDOWNS.clear();
        BRAND_COOLDOWNS.clear();
        STORMS.clear();
        INTERNAL_HIT.remove();
    }

    private static String color(String var0) {
        return var0.replace('&', '§');
    }

    public static List<String> loreForOriginal1853(Object var0, int var1, Object var2) {
        try {
            if (var0 == null || !"stormbreaker".equals(String.valueOf(var0.getClass().getField("id").get(var0)))) {
                return null;
            }
        } catch (Throwable var9) {
            return null;
        }

        String[] var3 = new String[]{
            "&8&lSTORMBREAKER &8| &bStormforged Axe",
            "",
            "&b0 &7Static Momentum &8- &7Passive",
            "&7Sprint 10 blocks to charge your next hit.",
            "&7Charged hit: &b+3 damage &7(before armor).",
            "",
            "&b3 &7Thunderclap &8- &7Offhand",
            "&7A 4-block shockwave dealing &b3 hearts true damage.",
            "&7Knocks enemies away. &8(35s cooldown)",
            "",
            "&b5 &7Stormbrand &8- &7Passive",
            "&7Charged hits mark enemies for &b5 seconds&7.",
            "&7Retaliating deals them &b1 heart true damage&7.",
            "",
            "&b7 &7Tempest &8- &7Sneak + Offhand",
            "&7An &b8-second storm &7with dodgeable lightning.",
            "&7Each strike: &b1 heart true damage&7. &8(75s)"
        };
        ArrayList var4 = new ArrayList();

        for (String var8 : var3) {
            var4.add(color(var8));
        }

        return var4;
    }

    public static List<String> replaceCreatedLore(List<String> var0, Object var1, Object var2, boolean var3) {
        List var4 = loreOnCreate(var1, var2, var3);
        return var4 == null ? var0 : var4;
    }

    public static List<String> replaceMigratedLore(List<String> var0, Object var1, int var2, Object var3) {
        List var4 = loreFor(var1, var2, var3);
        return var4 == null ? var0 : var4;
    }

    public static List<String> loreOnCreate(Object var0, Object var1, boolean var2) {
        List var3 = loreFor(var1, 0, null);
        if (var3 == null) {
            return null;
        }

        if (var2) {
            var3 = new ArrayList(var3);
            var3.add(color("&8Test Copy"));
        }

        return var3;
    }

    private static void tickStorm(StormbreakerTierBridge.Tempest var0) throws ReflectiveOperationException {
        try (OwnParticles.Scope own = OwnParticles.by(var0.caster)) {
            tickStormOriginal1853(var0);
            StormVisual1853.tick(var0);
        }
    }

    public static List loreFor(Object var0, int var1, Object var2) {
        List var10000 = StormLore1853.forItem(var0, var1, var2);
        if (var10000 == null) {
            var10000 = loreForOriginal1853(var0, var1, var2);
        }

        return var10000;
    }

    private static final class Brand {
        final UUID owner;
        final UUID target;
        final long expires;
        boolean pending;

        Brand(UUID var1, UUID var2, long var3) {
            this.owner = var1;
            this.target = var2;
            this.expires = var3;
        }
    }

    private static final class Charge {
        Object world;
        double x;
        double z;
        boolean initialized;
        double distance;
        long chargedUntil;
        long nextCharge;
        boolean pending;
    }

    private static final class DamageAttempt {
        Object event;
    }

    private static final class Tempest {
        final Object caster;
        final UUID id;
        final Object world;
        final Map<UUID, Integer> strikes = new HashMap<>();
        int ticks;

        Tempest(Object var1, UUID var2, Object var3) {
            this.caster = var1;
            this.id = var2;
            this.world = var3;
        }
    }
}
