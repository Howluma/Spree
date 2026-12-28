package dev.howluma.spreecore;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.AttackRange;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import java.lang.reflect.Method;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

final class WoodenSpearPvP {
    private static final String KEY = "rod-combat-tuning.";
    private static JavaPlugin plugin;
    private static WoodenSpearPvP.Jab active;
    private static boolean warned;
    private static final Map<UUID, WoodenSpearPvP.Pending> pending = new HashMap<>();

    static void install(JavaPlugin var0) {
        plugin = var0;
        active = null;
        pending.clear();
        warned = false;
    }

    static void shutdown() {
        plugin = null;
        active = null;
        pending.clear();
    }

    private static boolean flag(String var0, boolean var1) {
        return plugin != null && plugin.getConfig().getBoolean("rod-combat-tuning." + var0, var1);
    }

    private static double number(String var0, double var1, double var3, double var5) {
        double var7 = plugin.getConfig().getDouble("rod-combat-tuning." + var0, var1);
        return Double.isFinite(var7) ? Math.max(var3, Math.min(var5, var7)) : var1;
    }

    private static void debug(String var0) {
        if (flag("wooden-spear-debug", false)) {
            plugin.getLogger().info("[WoodenSpear] " + var0);
        }
    }

    private static void warn(Throwable var0) {
        if (plugin != null && !warned) {
            warned = true;
            plugin.getLogger().warning("Wooden spear PvP assistance unavailable: " + var0);
        }
    }

    private static boolean wood(Player var0) {
        ItemStack var1 = var0.getInventory().getItemInMainHand();
        return var1 != null && CombatTuning241.assistedSpear(var1.getType());
    }

    private static boolean valid(Player var0) {
        return var0.isOnline()
            && var0.isValid()
            && !var0.isDead()
            && !var0.isInvulnerable()
            && var0.getGameMode() != GameMode.SPECTATOR
            && var0.getGameMode() != GameMode.CREATIVE;
    }

    private static boolean same(Entity var0, Entity var1) {
        return var0 != null && var1 != null && var0.getUniqueId().equals(var1.getUniqueId());
    }

    private static double[] vec(Vector var0) {
        return new double[]{var0.getX(), var0.getY(), var0.getZ()};
    }

    private static Vector vector(double[] var0) {
        return new Vector(var0[0], var0[1], var0[2]);
    }

    private static double[] lo(BoundingBox var0) {
        return new double[]{var0.getMinX(), var0.getMinY(), var0.getMinZ()};
    }

    private static double[] hi(BoundingBox var0) {
        return new double[]{var0.getMaxX(), var0.getMaxY(), var0.getMaxZ()};
    }

    private static double length(double[] var0) {
        return Math.sqrt(var0[0] * var0[0] + var0[1] * var0[1] + var0[2] * var0[2]);
    }

    private static double[] subtract(double[] var0, double[] var1) {
        return new double[]{var0[0] - var1[0], var0[1] - var1[1], var0[2] - var1[2]};
    }

    private static double dot(double[] var0, double[] var1) {
        return var0[0] * var1[0] + var0[1] * var1[1] + var0[2] * var1[2];
    }

    private static boolean finite(Vector var0) {
        return Double.isFinite(var0.getX()) && Double.isFinite(var0.getY()) && Double.isFinite(var0.getZ());
    }

    private static double clearRange(Player var0, Location var1, double[] var2, double[] var3, double var4) {
        RayTraceResult var6 = var0.getWorld().rayTraceBlocks(var1, vector(var3), var4, FluidCollisionMode.NEVER, true);
        return var6 == null ? var4 : Math.min(var4, length(subtract(vec(var6.getHitPosition()), var2)));
    }

    static double[] correctedDirection(
        double[] var0, double[] var1, double[] var2, double[] var3, double var4, double var6, double var8
    ) {
        if (!Double.isFinite(SpearAssistMath.hit(var0, var1, var2, var3, var4, var6, var8))) {
            return null;
        } else if (SpearAssistMath.nearestSquared(var0, var2, var3) > var8 * var8) {
            return null;
        } else {
            double[] var10 = new double[]{(var2[0] + var3[0]) * 0.5, (var2[1] + var3[1]) * 0.5, (var2[2] + var3[2]) * 0.5};
            double var11 = Math.max(var6, Math.min(var8, dot(subtract(var10, var0), var1)));
            double[] var13 = SpearAssistMath.visiblePoint(var0, var1, var11, var2, var3);
            double[] var14 = subtract(var13, var0);
            double var15 = length(var14);
            if (Double.isFinite(var15) && !(var15 < 0.01) && !(var15 > var8) && !(dot(var14, var1) <= 0.0)) {
                double[] var17 = new double[]{var14[0] / var15, var14[1] / var15, var14[2] / var15};
                return dot(var17, var1) < Math.cos(Math.toRadians(24.0)) ? null : var17;
            } else {
                return null;
            }
        }
    }

    private static WoodenSpearPvP.Aim aim(Player var0, Map<?, ?> var1) throws ReflectiveOperationException {
        ItemStack var2 = var0.getInventory().getItemInMainHand();
        AttackRange var3 = var2.getData(DataComponentTypes.ATTACK_RANGE);
        if (var3 == null) {
            return null;
        }

        boolean var4 = var0.getGameMode() == GameMode.CREATIVE;
        double var5 = flag("wooden-spear-close-range", true) ? 0.0 : (var4 ? var3.minCreativeReach() : var3.minReach());
        double var7 = Math.min(var4 ? 6.5 : 4.5, var4 ? var3.maxCreativeReach() : var3.maxReach());
        if (!(var7 <= 0.0) && !(var5 > var7)) {
            double var9 = number("wooden-spear-pvp-ray-tolerance", 0.65, 0.0, 0.8);
            Location var11 = var0.getEyeLocation();
            double[] var12 = vec(var11.toVector());
            double[] var13 = vec(var11.getDirection());
            double var14 = clearRange(var0, var11, var12, var13, var7);
            WoodenSpearPvP.Aim var16 = null;
            List<Entity> var17 = var0.getNearbyEntities(var7 + 1.0, var7 + 1.0, var7 + 1.0);

            for (Entity var19 : var17) {
                if (!same(var0, var19)
                    && var19.isValid()
                    && !var19.isDead()
                    && (var19 instanceof LivingEntity || var19 instanceof TNTPrimed)) {
                    BoundingBox var20 = var19.getBoundingBox();
                    double[] var21 = lo(var20);
                    double[] var22 = hi(var20);
                    if (Double.isFinite(SpearAssistMath.hit(var12, var13, var21, var22, 0.0, var5, var14))) {
                        return null;
                    }

                    if (var19 instanceof Player var23 && valid(var23) && var0.canSee(var23) && var0.getWorld().getPVP()) {
                        double[] var24 = correctedDirection(var12, var13, var21, var22, var9, var5, var14);
                        if (var24 != null) {
                            double var25 = clearRange(var0, var11, var12, var24, var7);
                            if (Double.isFinite(SpearAssistMath.hit(var12, var24, var21, var22, 0.0, var5, var25))) {
                                double var27 = 1.0 - dot(var13, var24);
                                if (var16 == null || var27 < var16.score) {
                                    var16 = new WoodenSpearPvP.Aim(var24, var23, var27);
                                }
                            }
                        }
                    }
                }
            }

            if (var16 == null && flag("wooden-spear-pvp-flick-assist", true) && var1 != null) {
                if (!(var1.get(var0.getUniqueId()) instanceof Deque var42)) {
                    return null;
                } else {
                    Iterator var43 = var42.descendingIterator();

                    while (var43.hasNext()) {
                        Object var44 = var43.next();
                        Method var45 = var44.getClass().getMethod("tick");
                        Method var46 = var44.getClass().getMethod("world");
                        Method var47 = var44.getClass().getMethod("eye");
                        var45.setAccessible(true);
                        var46.setAccessible(true);
                        var47.setAccessible(true);
                        int var48 = Bukkit.getCurrentTick() - ((Number)var45.invoke(var44)).intValue();
                        if (var48 >= 0 && var48 <= 2 && var46.invoke(var44) == var0.getWorld()) {
                            Location var26 = (Location)var47.invoke(var44);
                            if (!(length(subtract(vec(var26.toVector()), var12)) > 0.75)) {
                                double[] var49 = vec(var26.getDirection());
                                if (!(dot(var49, var13) < Math.cos(Math.toRadians(35.0))) && !(dot(var49, var13) > 0.99999)) {
                                    double var28 = clearRange(var0, var11, var12, var49, var7);

                                    for (Entity var31 : var17) {
                                        if (var31 instanceof Player var32
                                            && !same(var0, var32)
                                            && valid(var32)
                                            && var0.canSee(var32)
                                            && var0.getWorld().getPVP()) {
                                            BoundingBox var33 = var32.getBoundingBox();
                                            double[] var34 = lo(var33);
                                            double[] var35 = hi(var33);
                                            double[] var36 = correctedDirection(var12, var49, var34, var35, 0.12, var5, var28);
                                            if (var36 != null && !(dot(var36, var13) < Math.cos(Math.toRadians(35.0)))) {
                                                double var37 = clearRange(var0, var11, var12, var36, var7);
                                                if (Double.isFinite(
                                                    SpearAssistMath.hit(var12, var36, var34, var35, 0.0, var5, var37)
                                                )) {
                                                    double var39 = 1.0 - dot(var49, var36);
                                                    if (var16 == null || var39 < var16.score) {
                                                        var16 = new WoodenSpearPvP.Aim(var36, var32, var39);
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (var16 != null) {
                                        return var16;
                                    }
                                }
                            }
                        }
                    }

                    return null;
                }
            } else {
                return var16;
            }
        } else {
            return null;
        }
    }

    private static boolean tntFree(Object var0, Object var1) throws ReflectiveOperationException {
        if (var0 != null && var1 == null) {
            Method var2 = var0.getClass().getMethod("target");
            var2.setAccessible(true);
            return var2.invoke(var0) == null;
        } else {
            return false;
        }
    }

    private static WoodenSpearPvP.Rotation rotate(Player var0, WoodenSpearPvP.Aim var1) throws ReflectiveOperationException {
        Object var2 = var0.getClass().getMethod("getHandle").invoke(var0);
        Method var3 = var2.getClass().getMethod("setYRot", float.class);
        Method var4 = var2.getClass().getMethod("setXRot", float.class);
        float var5 = ((Number)var2.getClass().getMethod("getYRot").invoke(var2)).floatValue();
        float var6 = ((Number)var2.getClass().getMethod("getXRot").invoke(var2)).floatValue();
        double[] var7 = var1.direction;
        float var8 = (float)Math.toDegrees(Math.atan2(-var7[0], var7[2]));
        float var9 = (float)Math.toDegrees(Math.atan2(-var7[1], Math.hypot(var7[0], var7[2])));
        var3.invoke(var2, var8);

        try {
            var4.invoke(var2, var9);
        } catch (ReflectiveOperationException | RuntimeException var11) {
            var3.invoke(var2, var5);
            throw var11;
        }

        return new WoodenSpearPvP.Rotation(var2, var3, var4, var5, var6, var8, var9);
    }

    static void runNative(Runnable var0, Player var1, Object var2, Object var3, Map<?, ?> var4) {
        if (plugin != null && flag("enabled", true) && wood(var1)) {
            WoodenSpearPvP.Jab var5 = active;
            WoodenSpearPvP.Rotation var6 = null;
            WoodenSpearPvP.Jab var7 = null;

            try {
                pending.entrySet().removeIf(var0x -> Bukkit.getCurrentTick() - var0x.getValue().tick > 1);
                var7 = new WoodenSpearPvP.Jab(
                    var1, var1.getInventory().getItemInMainHand().getEnchantmentLevel(Enchantment.KNOCKBACK)
                );
                active = var7;
                if (flag("wooden-spear-hit-assist", true) && flag("wooden-spear-pvp-ray-assist", true) && tntFree(var2, var3)) {
                    WoodenSpearPvP.Aim var8 = aim(var1, var4);
                    if (var8 != null) {
                        var6 = rotate(var1, var8);
                        debug(var1.getName() + " corrected near-miss toward " + var8.target.getName());
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError var16) {
                warn(var16);
            }

            try {
                var0.run();
            } finally {
                if (var6 != null) {
                    try {
                        var6.restore();
                    } catch (ReflectiveOperationException | RuntimeException | LinkageError var15) {
                        warn(var15);
                    }
                }

                active = var5;
                if (var7 != null) {
                    debug(
                        var1.getName()
                            + " jab: damage="
                            + var7.damage.size()
                            + ", denied="
                            + var7.denied.size()
                            + ", knockback="
                            + var7.changed.size()
                    );
                }
            }
        } else {
            var0.run();
        }
    }

    static void clear(Player var0) {
        pending.remove(var0.getUniqueId());
    }

    static void damageGuard(Object var0, Object var1, EntityDamageByEntityEvent var2) {
        if (var0 == var1) {
            try {
                damage(var2);
            } catch (RuntimeException | LinkageError var4) {
                warn(var4);
            }
        }
    }

    static void knockbackGuard(Object var0, Object var1, EntityKnockbackEvent var2) {
        if (var0 == var1) {
            try {
                knockback(var2);
            } catch (RuntimeException | LinkageError var4) {
                warn(var4);
            }
        }
    }

    static void observeGuard(Object var0, Object var1, EntityKnockbackEvent var2) {
        if (var0 == var1) {
            try {
                observe(var2);
            } catch (RuntimeException | LinkageError var4) {
                warn(var4);
            }
        }
    }

    static void velocityGuard(Object var0, Object var1, PlayerVelocityEvent var2) {
        if (var0 == var1) {
            try {
                velocity(var2);
            } catch (RuntimeException | LinkageError var4) {
                warn(var4);
            }
        }
    }

    static void damage(EntityDamageByEntityEvent var0) {
        if (var0.getEntity() instanceof Player var1) {
            UUID var6 = var1.getUniqueId();
            pending.remove(var6);
            WoodenSpearPvP.Jab var3 = active;
            if (var3 != null && same(var0.getDamager(), var3.attacker)) {
                double var4 = var0.getFinalDamage();
                if (var0.isApplicable(DamageModifier.ABSORPTION)) {
                    var4 -= Math.min(0.0, var0.getDamage(DamageModifier.ABSORPTION));
                }

                if (!var0.isCancelled() && var4 > 0.0 && valid(var1)) {
                    if (!var3.denied.contains(var6)) {
                        var3.damage.add(var6);
                    }
                } else {
                    var3.denied.add(var6);
                    var3.damage.remove(var6);
                }
            }
        }
    }

    private static boolean ownKnockback(EntityKnockbackEvent var0, WoodenSpearPvP.Jab var1, UUID var2) {
        if (var1 != null && var1.damage.contains(var2) && !var1.denied.contains(var2)) {
            String var3 = var0.getCause().name();
            if (!var3.equals("ENTITY_ATTACK") && !var3.equals("PUSH") && !var3.equals("UNKNOWN")) {
                return false;
            } else {
                return var0 instanceof EntityPushedByEntityAttackEvent var4
                    ? same(var4.getPushedBy(), var1.attacker)
                    : var3.equals("ENTITY_ATTACK") || var3.equals("PUSH") || var3.equals("UNKNOWN");
            }
        } else {
            return false;
        }
    }

    static double[] redirect(
        float var0, double var1, double var3, double var5, double var7, int var9, double var10, double var12
    ) {
        if (Double.isFinite(var1)
            && Double.isFinite(var3)
            && Double.isFinite(var5)
            && Double.isFinite(var7)
            && Double.isFinite(var10)
            && Double.isFinite(var12)) {
            if (!(Math.hypot(var5, var7) < 1.0E-6) && !(var10 >= 1.0)) {
                double var14 = Math.hypot(var5 + var1 * 0.5, var7 + var3 * 0.5);
                double var16 = (0.44 + 0.24 * Math.max(0, Math.min(2, var9))) * (1.0 - Math.max(0.0, var10));
                double var18 = Math.min(var12, Math.max(var16, var14));
                if (!(var18 > 0.0)) {
                    return null;
                }

                double var20 = Math.toRadians(var0);
                return new double[]{-Math.sin(var20) * var18 - var1, Math.cos(var20) * var18 - var3};
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    static void knockback(EntityKnockbackEvent var0) {
        if (var0.getEntity() instanceof Player var1) {
            UUID var11 = var1.getUniqueId();
            WoodenSpearPvP.Jab var3 = active;
            if (!ownKnockback(var0, var3, var11)) {
                if (!var0.isCancelled()) {
                    pending.remove(var11);
                }
            } else if (!var0.isCancelled() && flag("wooden-spear-knockback-displacement", true) && valid(var1)) {
                try {
                    Vector var4 = var1.getVelocity();
                    Vector var5 = var0.getKnockback();
                    if (!finite(var4) || !finite(var5)) {
                        return;
                    }

                    AttributeInstance var6 = var1.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
                    double var7 = var6 == null ? 0.0 : var6.getValue();
                    double[] var9 = redirect(
                        var3.yaw,
                        var4.getX(),
                        var4.getZ(),
                        var5.getX(),
                        var5.getZ(),
                        var3.kb,
                        var7,
                        number("wooden-spear-max-knockback", 0.95, 0.25, 1.5)
                    );
                    if (var9 == null) {
                        return;
                    }

                    var0.setKnockback(new Vector(var9[0], var5.getY(), var9[1]));
                    var3.changed.put(var11, var0);
                } catch (RuntimeException | LinkageError var10) {
                    warn(var10);
                }
            }
        }
    }

    static void observe(EntityKnockbackEvent var0) {
        if (var0.getEntity() instanceof Player var1) {
            UUID var10 = var1.getUniqueId();
            WoodenSpearPvP.Jab var3 = active;
            if (ownKnockback(var0, var3, var10)) {
                if (var0.isCancelled()) {
                    pending.remove(var10);
                    var3.denied.add(var10);
                    var3.changed.remove(var10);
                } else if (var3.changed.get(var10) == var0) {
                    Vector var4 = var0.getKnockback();
                    Vector var5 = var1.getVelocity();
                    if (finite(var4) && finite(var5)) {
                        double var6 = var5.getX() + var4.getX();
                        double var8 = var5.getZ() + var4.getZ();
                        pending.put(
                            var10,
                            new WoodenSpearPvP.Pending(
                                var1.getWorld(), Bukkit.getCurrentTick(), var6, var8, var3.attacker.getUniqueId()
                            )
                        );
                        debug(
                            var1.getName() + " approved horizontal velocity=" + var6 + "," + var8 + " cause=" + var0.getCause()
                        );
                    }
                }
            }
        }
    }

    static void velocity(PlayerVelocityEvent var0) {
        Player var1 = var0.getPlayer();
        WoodenSpearPvP.Pending var2 = pending.remove(var1.getUniqueId());
        if (var2 != null
            && !var0.isCancelled()
            && flag("wooden-spear-knockback-displacement", true)
            && valid(var1)
            && var1.getWorld() == var2.world
            && Bukkit.getCurrentTick() - var2.tick <= 1) {
            Vector var3 = var0.getVelocity();
            if (finite(var3)) {
                var0.setVelocity(new Vector(var2.x, var3.getY(), var2.z));
                debug(var1.getName() + " outgoing displacement applied");
            }
        }
    }

    private record Aim(double[] direction, Player target, double score) {
    }

    private static final class Jab {
        final Player attacker;
        final float yaw;
        final int kb;
        final int tick;
        final Set<UUID> damage = new HashSet<>();
        final Set<UUID> denied = new HashSet<>();
        final Map<UUID, EntityKnockbackEvent> changed = new HashMap<>();

        Jab(Player var1, int var2) {
            this.attacker = var1;
            this.yaw = var1.getEyeLocation().getYaw();
            this.kb = var2;
            this.tick = Bukkit.getCurrentTick();
        }
    }

    private record Pending(World world, int tick, double x, double z, UUID attacker) {
    }

    private record Rotation(Object handle, Method yaw, Method pitch, float y, float p, float correctedY, float correctedP) {
        void restore() throws ReflectiveOperationException {
            Method var1 = this.handle.getClass().getMethod("getYRot");
            Method var2 = this.handle.getClass().getMethod("getXRot");
            if (Math.abs(((Number)var1.invoke(this.handle)).floatValue() - this.correctedY) < 0.01
                && Math.abs(((Number)var2.invoke(this.handle)).floatValue() - this.correctedP) < 0.01) {
                this.yaw.invoke(this.handle, this.y);
                this.pitch.invoke(this.handle, this.p);
            }
        }
    }
}
