package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Vehicle;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class WindTntAssist implements Listener {
    private static final String KEY = "wind-charge-tnt-assist.";
    private static WindTntAssist live;
    private final JavaPlugin plugin;
    private final Map<UUID, WindTntAssist.Flight> flights = new HashMap<>();
    private final Map<UUID, Integer> blasts = new HashMap<>();
    private final Map<UUID, WindTntMath.V> assistedDirections = new HashMap<>();
    private BukkitTask task;
    private boolean warned;

    private WindTntAssist(JavaPlugin var1) {
        this.plugin = var1;
    }

    public static void install(JavaPlugin var0) {
        WindTntAssist var1 = new WindTntAssist(var0);
        Bukkit.getPluginManager().registerEvents(var1, var0);
        var1.task = Bukkit.getScheduler().runTaskTimer(var0, var1::tick, 1L, 1L);
        live = var1;
    }

    public static void shutdown() {
        WindTntAssist var0 = live;
        live = null;
        if (var0 != null) {
            if (var0.task != null) {
                var0.task.cancel();
            }

            var0.flights.clear();
            var0.blasts.clear();
            var0.assistedDirections.clear();
        }
    }

    private boolean enabled() {
        return this.plugin.getConfig().getBoolean("wind-charge-tnt-assist.enabled", true);
    }

    private double setting(String var1, double var2, double var4, double var6) {
        return WindTntMath.config(this.plugin.getConfig().getDouble("wind-charge-tnt-assist." + var1, var2), var2, var4, var6);
    }

    private static WindTntMath.V vec(Vector var0) {
        return new WindTntMath.V(var0.getX(), var0.getY(), var0.getZ());
    }

    private static Vector bvec(WindTntMath.V var0) {
        return new Vector(var0.x(), var0.y(), var0.z());
    }

    private static WindTntMath.V vec(Location var0) {
        return vec(var0.toVector());
    }

    private static Location loc(World var0, WindTntMath.V var1) {
        return new Location(var0, var1.x(), var1.y(), var1.z());
    }

    private static WindTntMath.Box box(Entity var0) {
        BoundingBox var1 = var0.getBoundingBox();
        return new WindTntMath.Box(
            new WindTntMath.V(var1.getMinX(), var1.getMinY(), var1.getMinZ()),
            new WindTntMath.V(var1.getMaxX(), var1.getMaxY(), var1.getMaxZ())
        );
    }

    private static boolean target(Entity var0) {
        return var0 instanceof TNTPrimed && var0.isValid() && !var0.isDead() && !var0.isOnGround() && !var0.isInvulnerable();
    }

    private static boolean playerCharge(WindCharge var0) {
        return var0.getShooter() instanceof Player;
    }

    private void warn(RuntimeException var1) {
        if (!this.warned) {
            this.warned = true;
            this.plugin.getLogger().warning("Wind charge TNT assist error: " + var1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void launch(ProjectileLaunchEvent var1) {
        if (this.enabled() && var1.getEntity() instanceof WindCharge var2 && playerCharge(var2)) {
            this.flights.put(var2.getUniqueId(), new WindTntAssist.Flight(var2, var2.getLocation(), Bukkit.getCurrentTick()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void hit(ProjectileHitEvent var1) {
        if (var1.getEntity() instanceof WindCharge var2) {
            this.flights.remove(var2.getUniqueId());
        }
    }

    private void tick() {
        int var1 = Bukkit.getCurrentTick();
        this.blasts.entrySet().removeIf(var1x -> var1 - var1x.getValue() > 40);
        if (!this.enabled()) {
            this.flights.clear();
        } else {
            for (WindTntAssist.Flight var3 : new ArrayList<>(this.flights.values())) {
                WindCharge var4 = var3.charge();
                UUID var5 = var4.getUniqueId();
                if (this.flights.containsKey(var5)) {
                    if (var4.isValid() && !var4.isDead() && var1 - var3.born() <= 300 && playerCharge(var4)) {
                        Location var6 = var4.getLocation();

                        try {
                            WindTntMath.V var7 = vec(var6);
                            WindTntMath.V var8 = vec(var4.getVelocity());
                            if (var8.finite() && var7.finite() && !(var8.len() > 4.0)) {
                                double var9 = this.setting("extra-hitbox-margin", 0.65, 0.0, 1.5);
                                if (var9 > 0.0) {
                                    WindTntMath.V var11 = vec(var3.previous());
                                    boolean var12 = var6.getWorld().equals(var3.previous().getWorld());
                                    WindTntMath.V var13 = var7.minus(var11);
                                    WindTntAssist.Candidate var14 = null;
                                    if (var12 && var13.len() > 0.001 && var13.len() <= 4.0) {
                                        var14 = this.find(var4, var6.getWorld(), var11, var13, var9);
                                    }

                                    if (var14 == null) {
                                        var14 = this.find(var4, var6.getWorld(), var7, var8, var9);
                                    }

                                    if (var14 != null) {
                                        if (!clear(var6.getWorld(), var7, var14.point())) {
                                            this.flights.put(var5, new WindTntAssist.Flight(var4, var6, var3.born()));
                                        } else {
                                            this.flights.remove(var5);
                                            ProjectileHitEvent var15 = new ProjectileHitEvent(var4, var14.tnt(), null, null);
                                            Bukkit.getPluginManager().callEvent(var15);
                                            if (!var15.isCancelled()
                                                && var4.isValid()
                                                && target(var14.tnt())
                                                && var4.teleport(loc(var6.getWorld(), var14.point()))) {
                                                this.assistedDirections.put(var5, var8);

                                                try {
                                                    var4.explode();
                                                    if (var4.isValid()) {
                                                        var4.remove();
                                                    }
                                                } finally {
                                                    this.assistedDirections.remove(var5);
                                                }
                                            }
                                        }
                                        continue;
                                    }
                                }

                                this.flights.put(var5, new WindTntAssist.Flight(var4, var6, var3.born()));
                            } else {
                                this.flights.remove(var5);
                            }
                        } catch (RuntimeException var20) {
                            this.flights.remove(var5);
                            this.warn(var20);
                        }
                    } else {
                        this.flights.remove(var5);
                    }
                }
            }
        }
    }

    private static boolean loaded(World var0, WindTntMath.V var1) {
        return var0.isChunkLoaded((int)Math.floor(var1.x() / 16.0), (int)Math.floor(var1.z() / 16.0));
    }

    private static boolean clear(World var0, WindTntMath.V var1, WindTntMath.V var2) {
        if (loaded(var0, var1) && loaded(var0, var2)) {
            WindTntMath.V var3 = var2.minus(var1);
            double var4 = var3.len();
            if (var4 < 0.001) {
                return true;
            }

            RayTraceResult var6 = var0.rayTraceBlocks(loc(var0, var1), bvec(var3.unit()), var4, FluidCollisionMode.NEVER, true);
            return var6 == null;
        } else {
            return false;
        }
    }

    private WindTntAssist.Candidate find(WindCharge var1, World var2, WindTntMath.V var3, WindTntMath.V var4, double var5) {
        WindTntMath.V var7 = var3.plus(var4);
        if (loaded(var2, var3) && loaded(var2, var7)) {
            double var8 = var4.len();
            if (var8 < 0.001) {
                return null;
            }

            double var10 = 1.0;
            RayTraceResult var12 = var2.rayTraceBlocks(loc(var2, var3), bvec(var4.unit()), var8, FluidCollisionMode.NEVER, true);
            if (var12 != null) {
                var10 = Math.min(var10, vec(var12.getHitPosition()).minus(var3).len() / var8);
            }

            double var13 = var8 * 0.5 + var5 + 1.5;
            Collection<Entity> var15 = var2.getNearbyEntities(loc(var2, var3.plus(var4.times(0.5))), var13, var13, var13);
            WindTntAssist.Candidate var16 = null;
            UUID var17 = var1.getUniqueId();
            ProjectileSource var18 = var1.getShooter();

            for (Entity var20 : var15) {
                if (!var20.getUniqueId().equals(var17)
                    && !var20.equals(var18)
                    && var20.isValid()
                    && !var20.isDead()
                    && !target(var20)
                    && (
                        var20 instanceof LivingEntity
                            || var20 instanceof Vehicle
                            || var20 instanceof TNTPrimed
                            || var20 instanceof EnderCrystal
                            || var20 instanceof Projectile
                    )) {
                    double[] var21 = WindTntMath.interval(var3, var4, box(var20), 0.2);
                    if (var21 != null) {
                        var10 = Math.min(var10, var21[0]);
                    }
                }
            }

            for (Entity var28 : var15) {
                if (target(var28)) {
                    WindTntMath.Box var29 = box(var28);
                    double[] var22 = WindTntMath.interval(var3, var4, var29, var5);
                    if (var22 != null && !(var22[0] > var10)) {
                        double var23 = WindTntMath.closest(
                            var3, var4, var29.center(), new double[]{var22[0], Math.min(var22[1], var10)}
                        );
                        double[] var25 = WindTntMath.interval(var3, var4, var29, 0.0);
                        if (var25 != null && var25[0] <= var10) {
                            var23 = Math.min(var23, var25[0]);
                        }

                        if (!(var23 >= var10) || !(var10 < 1.0)) {
                            WindTntMath.V var26 = var3.plus(var4.times(var23));
                            if (clear(var2, var26, var29.center())
                                && (
                                    var16 == null
                                        || var23 < var16.t()
                                        || var23 == var16.t()
                                            && var29.center().minus(var26).len()
                                                < box(var16.tnt()).center().minus(var16.point()).len()
                                )) {
                                var16 = new WindTntAssist.Candidate((TNTPrimed)var28, var26, var23);
                            }
                        }
                    }
                }
            }

            return var16;
        } else {
            return null;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void explode(EntityExplodeEvent var1) {
        if (this.enabled() && var1.getEntity() instanceof WindCharge var2 && playerCharge(var2)) {
            UUID var19 = var2.getUniqueId();
            this.flights.remove(var19);
            if (this.blasts.putIfAbsent(var19, Bukkit.getCurrentTick()) == null) {
                try {
                    Location var4 = var1.getLocation();
                    World var5 = var4.getWorld();
                    WindTntMath.V var6 = vec(var4);
                    WindTntMath.V var7 = this.assistedDirections.getOrDefault(var19, vec(var2.getVelocity()));
                    double var8 = this.setting("airborne-blast-radius", 2.5, 0.5, 5.0);
                    double var10 = this.setting("extra-airborne-impulse", 0.9, 0.0, 2.5);
                    if (var10 == 0.0) {
                        return;
                    }

                    for (Entity var13 : var5.getNearbyEntities(var4, var8, var8, var8)) {
                        if (target(var13)) {
                            WindTntMath.V var14 = box(var13).center();
                            WindTntMath.V var15 = WindTntMath.bonus(var14, var6, var7, var8, var10);
                            if (!(var15.len() < 1.0E-4) && clear(var5, var6, var14)) {
                                WindTntMath.V var16 = vec(var13.getVelocity());
                                if (var16.finite()) {
                                    WindTntMath.V var17 = var16.plus(var15);
                                    if (var17.finite()) {
                                        var13.setVelocity(bvec(var17));
                                    }
                                }
                            }
                        }
                    }
                } catch (RuntimeException var18) {
                    this.warn(var18);
                }
            }
        }
    }

    private record Candidate(TNTPrimed tnt, WindTntMath.V point, double t) {
    }

    private record Flight(WindCharge charge, Location previous, int born) {
    }
}
