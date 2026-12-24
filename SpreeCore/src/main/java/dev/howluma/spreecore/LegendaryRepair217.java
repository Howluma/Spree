package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.PublicBukkitMethods;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LegendaryRepair217 {
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = new HashSet<>();

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    private static Object field(String var0, String var1) throws Exception {
        return Class.forName(var0).getField(var1).get(null);
    }

    private static Object key(String var0) throws Exception {
        return Class.forName("org.bukkit.NamespacedKey")
            .getConstructor(String.class, String.class)
            .newInstance("spreecore", var0);
    }

    private static String tag(Object var0, String var1) throws Exception {
        if ("relic".equals(var1)) {
            return LegendaryIdentity.id(var0);
        } else if (var0 != null && Boolean.TRUE.equals(call(var0, "hasItemMeta"))) {
            Object var2 = call(var0, "getItemMeta");
            return var2 == null
                ? ""
                : Objects.toString(
                    call(
                        call(var2, "getPersistentDataContainer"),
                        "get",
                        key(var1),
                        field("org.bukkit.persistence.PersistentDataType", "STRING")
                    ),
                    ""
                );
        } else {
            return "";
        }
    }

    private static String material(Object var0) throws Exception {
        return var0 == null ? "AIR" : String.valueOf(call(var0, "getType"));
    }

    private static Object main(Object var0) throws Exception {
        return call(call(var0, "getInventory"), "getItemInMainHand");
    }

    public static boolean faultline(Object var0) {
        try {
            return "MACE".equals(material(var0)) && "faultline".equals(tag(var0, "relic"));
        } catch (Throwable var2) {
            warn("Faultline identity", var2);
            return false;
        }
    }

    public static boolean faultlineHit(Object var0) {
        try {
            Object var1 = call(var0, "getDamager");
            return Class.forName("org.bukkit.entity.Player").isInstance(var1) && faultline(main(var1));
        } catch (Throwable var2) {
            return false;
        }
    }

    public static boolean faultlineAttempt(Object var0) {
        try {
            return Class.forName("org.bukkit.entity.Player").isInstance(call(var0, "getEntity"))
                && faultline(call(var0, "getWeapon"));
        } catch (Throwable var2) {
            return false;
        }
    }

    public static boolean canTarget(Object var0, Object var1) {
        try {
            return var0 != null
                && var1 != null
                && !var0.equals(var1)
                && Boolean.TRUE.equals(call(var0, "isOnline"))
                && !Boolean.TRUE.equals(call(var0, "isDead"))
                && Boolean.TRUE.equals(call(var1, "isOnline"))
                && !Boolean.TRUE.equals(call(var1, "isDead"))
                && Objects.equals(call(var0, "getWorld"), call(var1, "getWorld"))
                && !Boolean.TRUE.equals(call(var1, "isInvulnerable"))
                && !Set.of("CREATIVE", "SPECTATOR").contains(String.valueOf(call(var1, "getGameMode")))
                && TundraTierBridge.canHitPlayer(var0, var1);
        } catch (Throwable var3) {
            return false;
        }
    }

    public static boolean entityImpact(Object var0) {
        try {
            return call(var0, "getHitEntity") != null;
        } catch (Throwable var2) {
            return false;
        }
    }

    public static boolean cancelled(Object var0) {
        try {
            return Boolean.TRUE.equals(call(var0, "isCancelled"));
        } catch (Throwable var2) {
            return true;
        }
    }

    public static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[Legendary repair] " + var0, var1);
        }
    }

    public static boolean bowDraw(Object var0, Object var1, Map<UUID, Integer> var2) {
        try {
            if (!"parallax".equals(tag(main(var1), "relic"))) {
                return false;
            }

            String var3 = String.valueOf(call(var1, "getGameMode"));
            if (Set.of("SPECTATOR", "CREATIVE").contains(var3)) {
                return false;
            }

            UUID var4 = (UUID)call(var1, "getUniqueId");
            if (var2.getOrDefault(var4, -2) == -1) {
                return false;
            }

            if ("RIGHT_CLICK_AIR".equals(String.valueOf(call(var0, "getAction")))) {
                call(var0, "setUseItemInHand", field("org.bukkit.event.Event$Result", "ALLOW"));
            }

            return true;
        } catch (Throwable var5) {
            warn("Parallax draw", var5);
            return false;
        }
    }

    public static void maintainAmmo(Object var0, Map<UUID, Integer> var1) {
        removeAmmo(var0, var1);
    }

    public static void removeAmmo(Object var0, Map<UUID, Integer> var1) {
        try {
            UUID var2 = (UUID)call(var0, "getUniqueId");
            var1.containsKey(var2);
            if (false) {
                return;
            }

            Object var3 = call(var0, "getInventory");
            Object[] var4 = (Object[])call(var3, "getContents");

            for (int var5 = 0; var5 < var4.length; var5++) {
                if ("ARROW".equals(material(var4[var5])) && "parallax_ammo".equals(tag(var4[var5], "virtual_ammo"))) {
                    call(var3, "setItem", var5, null);
                }
            }

            var1.remove(var2);
        } catch (Throwable var6) {
            warn("Parallax ammo removal", var6);
        }
    }

    public static void cleanupShots(Map<UUID, ?> var0, Map<UUID, UUID> var1, Set<UUID> var2) {
        try {
            for (UUID var4 : new ArrayList<>(var0.keySet())) {
                Object var5 = var0.get(var4);
                if (var5 != null) {
                    Field var6 = var5.getClass().getDeclaredField("owner");
                    Field var7 = var5.getClass().getDeclaredField("start");
                    var6.setAccessible(true);
                    var7.setAccessible(true);
                    Object var8 = var6.get(var5);
                    Object var9 = call(call(var8, "getWorld"), "getEntity", var4);
                    if (var9 == null
                        || !Boolean.TRUE.equals(call(var9, "isValid"))
                        || Boolean.TRUE.equals(call(var9, "isDead"))
                        || System.currentTimeMillis() - var7.getLong(var5) > 8500L) {
                        var0.remove(var4);
                        var1.values().removeIf(var4::equals);
                        var2.remove(var4);
                        if (var9 != null && Boolean.TRUE.equals(call(var9, "isValid"))) {
                            call(var9, "remove");
                        }
                    }
                }
            }

            var2.retainAll(var0.keySet());
        } catch (Throwable var10) {
            warn("Parallax projectile cleanup", var10);
        }
    }

    public static void trail(Object var0, boolean var1) {
        try {
            Object var2 = call(var0, "getLocation");
            Object var3 = call(var0, "getVelocity");
            double var4 = ((Number)call(var3, "length")).doubleValue();
            if (var4 < 0.02) {
                return;
            }

            Object var6 = call(
                call(var2, "clone"), "subtract", call(call(var3, "clone"), "multiply", Math.min(1.0, 2.5 / var4))
            );
            LegendaryFx216.segment(var6, var2, var1 ? 16766071 : 6605823, var1 ? 16777215 : 14875135, 0.18, 16);
        } catch (Throwable var7) {
            warn("Parallax trail", var7);
        }
    }

    public static void bowCooldown(Object var0, double var1) {
        try {
            Object var3 = main(var0);
            if (!"parallax".equals(tag(var3, "relic"))) {
                return;
            }

            call(var0, "setCooldown", var3, (int)Math.ceil(var1 * 20.0));
        } catch (Throwable var4) {
            warn("Parallax cooldown overlay", var4);
        }
    }

    public static void hitCue(Object var0, Object var1, String var2) {
        if (canTarget(var0, var1)) {
            LegendaryFx216.entity(var1, var2);
        }
    }

    public static void chainBeam(Object var0, Object var1) {
        LegendaryFx216.betweenEntities(var0, var1, 16766071, 14677759);
    }

    public static void fullInventoryCue(Object var0) {
        LegendaryFx216.sound(var0, "minecraft:block.amethyst_block.chime", 0.9F, 0.8F);
        LegendaryFx216.entity(var0, "parallax_charge");
    }

    public static void crossfireLaunch(Object var0, Object var1) {
        try {
            Object var2 = call(var0, "getEyeLocation");
            Object var3 = call(var2, "getDirection");
            double var4 = ((Number)call(var3, "getX")).doubleValue();
            double var6 = ((Number)call(var3, "getZ")).doubleValue();
            double var8 = Math.max(0.01, Math.hypot(var4, var6));
            Object var10 = call(
                call(var2, "clone"), "add", var4 * 3.0, ((Number)call(var3, "getY")).doubleValue() * 3.0, var6 * 3.0
            );

            for (int var14 : new int[]{-1, 1}) {
                Object var15 = call(call(var2, "clone"), "add", var14 * var6 / var8 * 1.45, -0.35, -var14 * var4 / var8 * 1.45);
                LegendaryFx216.segment(var15, var10, 16764261, 16777215, 0.16, 28);
            }

            LegendaryFx216.sound(var0, "minecraft:entity.illusioner.cast_spell", 1.25F, 1.2F);
        } catch (Throwable var16) {
            warn("Crossfire convergence", var16);
        }
    }

    public static boolean readyPlayer(Object var0) {
        try {
            return Boolean.TRUE.equals(call(var0, "isOnline"))
                && !Boolean.TRUE.equals(call(var0, "isDead"))
                && !"SPECTATOR".equals(String.valueOf(call(var0, "getGameMode")));
        } catch (Throwable var2) {
            return false;
        }
    }

    public static void bowImpact(Object var0, Object var1) {
        LegendaryFx216.entity(var1, "parallax_ricochet");
        LegendaryFx216.sound(var1, "minecraft:entity.arrow.hit_player", 1.0F, 1.2F);
    }

    public static boolean generated(Map<UUID, Boolean> var0, Object var1) {
        try {
            return Boolean.TRUE.equals(var0.get((UUID)call(var1, "getUniqueId")));
        } catch (Throwable var3) {
            return false;
        }
    }

    public static void bladeOrbit(Object var0, Map<UUID, Integer> var1, Map<UUID, Long> var2) {
        try {
            UUID var3 = (UUID)call(var0, "getUniqueId");
            int var4 = var1.getOrDefault(var3, 0);
            if (var4 <= 0
                || var2.getOrDefault(var3, 0L) < System.currentTimeMillis()
                || !"crescendo".equals(tag(main(var0), "relic"))) {
                return;
            }

            Object var5 = call(var0, "getLocation");
            Object var6 = call(var5, "getDirection");
            double var7 = ((Number)call(var6, "getX")).doubleValue();
            double var9 = ((Number)call(var6, "getZ")).doubleValue();
            double var11 = Math.max(0.01, Math.hypot(var7, var9));

            for (int var13 = 0; var13 < var4; var13++) {
                double var14 = (var13 - (var4 - 1) * 0.5) * 0.82;
                Object var16 = call(
                    call(var5, "clone"),
                    "add",
                    (-var7 * Math.cos(var14) + var9 * Math.sin(var14)) / var11 * 1.25,
                    1.85,
                    (-var9 * Math.cos(var14) - var7 * Math.sin(var14)) / var11 * 1.25
                );
                LegendaryFx216.location(var16, "crescendo_blade");
            }
        } catch (Throwable var17) {
            warn("Grand Finale blades", var17);
        }
    }

    public static void wave(Object var0, Object var1, int var2) {
        try {
            LegendaryFx216.shockwave(var1, 2.0 + 0.4 * var2);
            LegendaryFx216.sound(var0, "minecraft:entity.generic.explode", 1.0F, 0.8F + 0.13F * var2);
        } catch (Throwable var4) {
            warn("Earthsplitter wave", var4);
        }
    }

    public static void safeLaunch(Object var0, double var1, double var3, double var5) {
        try {
            Object var7 = call(var0, "getVelocity");
            call(var7, "setX", var1);
            call(var7, "setY", var3);
            call(var7, "setZ", var5);
            call(var0, "setVelocity", var7);
        } catch (Throwable var8) {
            warn("Legendary launch", var8);
        }
    }
}
