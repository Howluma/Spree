package dev.howluma.spreecore;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class Aquafier1857 implements Listener {
    private static final String ROOT = "legendary.weapons.aquafier.";
    private static final String BONUS_HEARTS = "legendary.weapons.aquafier.hydrokinetic-max-bonus-hearts";
    private static final String OLD_BONUS = "legendary.weapons.aquafier.hydrokinetic-max-bonus-damage";
    private static Aquafier1857 instance;
    private final SpreeCorePlugin plugin;
    private BukkitTask task;
    private long tick;
    private final Map<UUID, Long> riptideCD = new HashMap<>();
    private final Map<UUID, Long> maelstromCD = new HashMap<>();
    private final Map<UUID, AquaMath.Slip> slips = new HashMap<>();
    private final Map<UUID, Aquafier1857.Dash> dashes = new HashMap<>();
    private final Map<UUID, Aquafier1857.Landing> landings = new HashMap<>();
    private final Map<UUID, Aquafier1857.Vortex> vortices = new HashMap<>();
    private final Map<UUID, Aquafier1857.Motion> motion = new HashMap<>();
    private boolean warned;
    private final Method trueHit;

    static double bonusHearts(FileConfiguration var0) {
        return AquaMath.capHearts(
            var0 == null ? 5.0 : var0.getDouble("legendary.weapons.aquafier.hydrokinetic-max-bonus-hearts", 5.0)
        );
    }

    static boolean migrateBonusConfig(FileConfiguration var0) {
        if (!var0.isSet("legendary.weapons.aquafier.hydrokinetic-max-bonus-damage")) {
            return false;
        }

        var0.set("legendary.weapons.aquafier.hydrokinetic-max-bonus-hearts", bonusHearts(var0));
        var0.set("legendary.weapons.aquafier.hydrokinetic-max-bonus-damage", null);
        return true;
    }

    private Aquafier1857(SpreeCorePlugin var1) {
        this.plugin = var1;

        try {
            this.trueHit = StormbreakerTierBridge.class.getDeclaredMethod("trueHit", Object.class, Object.class, double.class);
            this.trueHit.setAccessible(true);
        } catch (ReflectiveOperationException var3) {
            throw new IllegalStateException(var3);
        }
    }

    public static void start(SpreeCorePlugin var0) {
        stop();
        if (migrateBonusConfig(var0.getConfig())) {
            var0.saveConfig();
        }

        instance = new Aquafier1857(var0);
        Bukkit.getPluginManager().registerEvents(instance, var0);
        instance.task = Bukkit.getScheduler().runTaskTimer(var0, instance::safeTick, 1L, 1L);
    }

    public static void stop() {
        if (instance != null) {
            if (instance.task != null) {
                instance.task.cancel();
            }

            instance = null;
        }
    }

    private int integer(String var1, int var2, int var3, int var4) {
        return Math.max(var3, Math.min(var4, this.plugin.getConfig().getInt("legendary.weapons.aquafier." + var1, var2)));
    }

    private double decimal(String var1, double var2, double var4, double var6) {
        return Math.max(var4, Math.min(var6, this.plugin.getConfig().getDouble("legendary.weapons.aquafier." + var1, var2)));
    }

    private boolean enabled() {
        return this.plugin.getConfig().getBoolean("legendary.enabled", true);
    }

    private int streak(Player var1) {
        return this.plugin.streaks().streak(var1);
    }

    private LegendaryType type(ItemStack var1) {
        return this.plugin.legendaries().type(var1);
    }

    private boolean main(Player var1) {
        return this.type(var1.getInventory().getItemInMainHand()) == LegendaryType.AQUAFIER;
    }

    private boolean held(Player var1) {
        return this.main(var1);
    }

    private boolean eligible(Player var1) {
        return var1.isOnline() && !var1.isDead() && var1.getGameMode() != GameMode.SPECTATOR;
    }

    private boolean enemy(Player var1, Player var2) {
        return !var1.getUniqueId().equals(var2.getUniqueId())
            && this.eligible(var2)
            && var2.getGameMode() != GameMode.CREATIVE
            && var1.getWorld().equals(var2.getWorld())
            && var1.getWorld().getPVP()
            && TundraTierBridge.canHitPlayer(var1, var2);
    }

    private boolean deal(Player var1, Player var2, double var3) {
        if (this.enemy(var1, var2) && !(var3 <= 0.0)) {
            try {
                return Boolean.TRUE.equals(this.trueHit.invoke(null, var1, var2, var3));
            } catch (ReflectiveOperationException var6) {
                this.warn(var6);
                return false;
            }
        } else {
            return false;
        }
    }

    private void warn(Throwable var1) {
        if (!this.warned) {
            this.warned = true;
            this.plugin.getLogger().warning("Aquafier: " + var1);
        }
    }

    private void safeTick() {
        try {
            this.tick();
        } catch (RuntimeException | LinkageError var2) {
            this.warn(var2);
        }
    }

    private static double dist(Location var0, Location var1) {
        return var0.getWorld().equals(var1.getWorld())
            ? AquaMath.sq(var0.getX() - var1.getX(), var0.getY() - var1.getY(), var0.getZ() - var1.getZ())
            : Double.POSITIVE_INFINITY;
    }

    private static Vector vec(Location var0, Location var1) {
        return new Vector(var1.getX() - var0.getX(), var1.getY() - var0.getY(), var1.getZ() - var0.getZ());
    }

    private static Vector scale(Vector var0, double var1) {
        return new Vector(var0.getX() * var1, var0.getY() * var1, var0.getZ() * var1);
    }

    private static Location at(Location var0, double var1, double var3, double var5) {
        return new Location(var0.getWorld(), var0.getX() + var1, var0.getY() + var3, var0.getZ() + var5);
    }

    private static double speed(Vector var0) {
        return Math.sqrt(AquaMath.sq(var0.getX(), var0.getY(), var0.getZ()));
    }

    private static Vector unit(Vector var0) {
        double var1 = speed(var0);
        return var1 < 1.0E-6 ? new Vector(0.0, 0.0, 0.0) : scale(var0, 1.0 / var1);
    }

    private void particles(Location var1, Particle var2, int var3, double var4) {
        OwnParticles.spawn(var1.getWorld(), var2, var1, var3, var4, var4, var4, 0.02);
    }

    private void sound(Location var1, String var2, float var3) {
        LegendaryFx216.aquaCue(var1, var2);
        var1.getWorld().playSound(var1, var2, 1.0F, var3);
    }

    private void action(Player var1, String var2) {
        Text.action(var1, "&3Aquafier &8| &b" + var2);
    }

    public static boolean swap(PlayerSwapHandItemsEvent var0) {
        Aquafier1857 var1 = instance;
        if (var1 == null || !var1.held(var0.getPlayer())) {
            return false;
        }

        if (var0.isCancelled()) {
            return true;
        }

        if (!var1.enabled()) {
            return true;
        }

        var0.setCancelled(true);
        if (var1.eligible(var0.getPlayer())) {
            var1.cast(var0.getPlayer());
        }

        return true;
    }

    public static boolean skipLegacy(PlayerInteractEvent var0) {
        return instance != null && instance.main(var0.getPlayer());
    }

    private void cast(Player var1) {
        if (var1.isSneaking()) {
            this.maelstrom(var1);
        } else {
            this.riptide(var1);
        }
    }

    private void riptide(Player var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            int var2 = this.integer("riptide-unlock", 5, 0, 100);
            if (this.streak(var1) < var2) {
                this.action(var1, "Riptide unlocks at " + var2 + " Sprees");
            } else {
                UUID var3 = var1.getUniqueId();
                long var4 = this.riptideCD.getOrDefault(var3, 0L);
                AquaMath.Slip var6 = this.slips.computeIfAbsent(var3, var0 -> new AquaMath.Slip());
                boolean var7 = var4 > this.tick
                    && this.streak(var1) >= this.integer("slipstream-unlock", 10, 0, 100)
                    && var6.consume(this.tick);
                if (!var7 && var4 > this.tick) {
                    this.action(var1, "Riptide cooldown: " + (var4 - this.tick + 19L) / 20L + "s");
                } else {
                    if (!var7) {
                        this.riptideCD.put(var3, this.tick + 20L * this.integer("riptide-cooldown-seconds", 15, 1, 600));
                        var6.first(this.tick, 20L * this.integer("slipstream-window-seconds", 3, 1, 10));
                    }

                    var1.setVelocity(
                        scale(unit(var1.getEyeLocation().getDirection()), this.decimal("riptide-velocity", 1.9, 0.2, 4.0))
                    );
                    var1.setFallDistance(0.0F);
                    Aquafier1857.Landing var8 = new Aquafier1857.Landing(var1.getWorld(), this.tick);
                    var8.airborne = !var1.isOnGround();
                    this.landings.put(var3, var8);
                    this.dashes.put(var3, new Aquafier1857.Dash(var1.getLocation()));
                    this.sound(var1.getLocation(), "minecraft:item.trident.riptide_2", 1.1F);
                    this.particles(var1.getLocation(), Particle.SPLASH, 28, 0.5);
                    this.action(var1, var7 ? "Slipstream!" : "Riptide!");
                }
            }
        }
    }

    private void maelstrom(Player var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            int var2 = this.integer("maelstrom-unlock", 15, 0, 100);
            if (this.streak(var1) < var2) {
                this.action(var1, "Maelstrom unlocks at " + var2 + " Sprees");
            } else {
                UUID var3 = var1.getUniqueId();
                long var4 = this.maelstromCD.getOrDefault(var3, 0L);
                if (var4 > this.tick) {
                    this.action(var1, "Maelstrom cooldown: " + (var4 - this.tick + 19L) / 20L + "s");
                } else {
                    double var6 = this.decimal("maelstrom-range-blocks", 15.0, 1.0, 32.0);
                    Location var8 = var1.getEyeLocation();
                    Vector var9 = unit(var8.getDirection());
                    RayTraceResult var10 = var1.getWorld()
                        .rayTrace(
                            var8,
                            var9,
                            var6,
                            FluidCollisionMode.NEVER,
                            true,
                            0.25,
                            var2x -> var2x instanceof Player var3x && this.enemy(var1, var3x)
                        );
                    Location var11;
                    if (var10 != null) {
                        Vector var12 = var10.getHitPosition();
                        var11 = new Location(var1.getWorld(), var12.getX(), var12.getY(), var12.getZ());
                    } else {
                        var11 = at(var8, var9.getX() * var6, var9.getY() * var6, var9.getZ() * var6);
                    }

                    if (!var11.getWorld().isChunkLoaded(var11.getBlockX() >> 4, var11.getBlockZ() >> 4)) {
                        this.action(var1, "Target chunk is not loaded");
                    } else {
                        Aquafier1857.Vortex var13 = new Aquafier1857.Vortex(
                            var1,
                            var11,
                            this.decimal("maelstrom-radius-blocks", 5.0, 1.0, 8.0),
                            20 * this.integer("maelstrom-duration-seconds", 3, 1, 10)
                        );
                        this.vortices.put(var3, var13);
                        this.maelstromCD.put(var3, this.tick + 20L * this.integer("maelstrom-cooldown-seconds", 45, 1, 600));
                        this.sound(var11, "minecraft:block.conduit.activate", 0.75F);
                        this.action(var1, "Maelstrom!");
                        this.drain(var13);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void hydro(EntityDamageByEntityEvent var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            if (this.enabled()
                && var1.getDamager() instanceof Player var2
                && this.main(var2)
                && this.eligible(var2)
                && this.streak(var2) >= 0
                && melee(var1)
                && !(var1.getDamage() <= 0.0)) {
                if (!(var1.getEntity() instanceof Player var8 && !this.enemy(var2, var8))) {
                    Aquafier1857.Motion var9 = this.motion.get(var2.getUniqueId());
                    double var10 = speed(var2.getVelocity());
                    if (var9 != null && this.tick - var9.tick() <= 2L) {
                        var10 = Math.max(var10, var9.speed());
                    }

                    double var6 = AquaMath.bonus(
                        var10, this.decimal("hydrokinetic-full-speed", 0.85, 0.05, 4.0), 2.0 * bonusHearts(this.plugin.getConfig())
                    );
                    if (var6 > 0.01) {
                        var1.setDamage(var1.getDamage() + var6);
                    }

                    if (var6 >= 1.5) {
                        this.particles(var1.getEntity().getLocation(), Particle.SPLASH, 8, 0.25);
                    }
                }
            }
        }
    }

    private static boolean melee(EntityDamageByEntityEvent var0) {
        return var0.getCause() == DamageCause.ENTITY_ATTACK || var0.getCause() == DamageCause.ENTITY_SWEEP_ATTACK;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void slip(EntityDamageByEntityEvent var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            if (this.enabled()
                && var1.getDamager() instanceof Player var2
                && var1.getEntity() instanceof Player var3
                && this.enemy(var2, var3)
                && this.main(var2)
                && melee(var1)
                && !(var1.getFinalDamage() <= 0.0)
                && this.streak(var2) >= this.integer("slipstream-unlock", 10, 0, 100)) {
                AquaMath.Slip var6 = this.slips.get(var2.getUniqueId());
                if (var6 != null && var6.hit(this.tick)) {
                    this.action(var2, "Slipstream ready - F for a second dash");
                    this.particles(var2.getLocation(), Particle.NAUTILUS, 18, 0.5);
                    this.sound(var2.getLocation(), "minecraft:block.conduit.activate", 1.5F);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void fall(EntityDamageEvent var1) {
        if (var1.getCause() == DamageCause.FALL && var1.getEntity() instanceof Player var2) {
            Aquafier1857.Landing var4 = this.landings.get(var2.getUniqueId());
            if (var4 != null && var4.world.equals(var2.getWorld()) && this.tick - var4.born <= 600L) {
                var1.setCancelled(true);
                var2.setFallDistance(0.0F);
                this.landings.remove(var2.getUniqueId());
            }
        }
    }

    @EventHandler
    public void death(PlayerDeathEvent var1) {
        this.clear(var1.getEntity());
    }

    @EventHandler
    public void quit(PlayerQuitEvent var1) {
        this.clear(var1.getPlayer());
    }

    @EventHandler
    public void world(PlayerChangedWorldEvent var1) {
        this.clear(var1.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent var1) {
        this.clear(var1.getPlayer());
    }

    private void clear(Player var1) {
        UUID var2 = var1.getUniqueId();
        this.motion.remove(var2);
        this.landings.remove(var2);
        this.dashes.remove(var2);
        this.vortices.remove(var2);
        this.slips.remove(var2);
    }

    private void tick() {
        this.tick++;
        if (!this.enabled()) {
            this.dashes.clear();
            this.vortices.clear();
            this.slips.clear();
        }

        for (Player var2 : Bukkit.getOnlinePlayers()) {
            UUID var3 = var2.getUniqueId();
            if (this.eligible(var2) && this.main(var2)) {
                Location var4 = var2.getLocation();
                Aquafier1857.Motion var5 = this.motion.get(var3);
                double var6 = speed(var2.getVelocity());
                if (var5 != null && this.tick - var5.tick() == 1L && dist(var5.last(), var4) <= 16.0) {
                    var6 = Math.max(var6, Math.sqrt(dist(var5.last(), var4)));
                }

                this.motion.put(var3, new Aquafier1857.Motion(var4, var6, this.tick));
            } else {
                this.motion.remove(var3);
            }

            Aquafier1857.Landing var19 = this.landings.get(var3);
            if (var19 != null) {
                if (!var19.world.equals(var2.getWorld()) || this.tick - var19.born > 600L || !this.eligible(var2)) {
                    this.landings.remove(var3);
                } else if (!var2.isOnGround()) {
                    var19.airborne = true;
                    var19.landed = -1L;
                    var2.setFallDistance(0.0F);
                } else if (var19.airborne) {
                    if (var19.landed < 0L) {
                        var19.landed = this.tick;
                    }

                    if (this.tick - var19.landed >= 2L) {
                        this.landings.remove(var3);
                    }
                } else if (this.tick - var19.born > 8L) {
                    this.landings.remove(var3);
                }
            }

            Aquafier1857.Dash var20 = this.dashes.get(var3);
            if (var20 != null) {
                Location var21 = var2.getLocation();
                if (this.eligible(var2) && var20.last.getWorld().equals(var21.getWorld()) && !(dist(var20.last, var21) > 36.0)) {
                    Location var7 = at(
                        var20.last,
                        (var21.getX() - var20.last.getX()) / 2.0,
                        0.8 + (var21.getY() - var20.last.getY()) / 2.0,
                        (var21.getZ() - var20.last.getZ()) / 2.0
                    );
                    double var8 = 2.0 + Math.sqrt(dist(var20.last, var21));

                    for (Entity var11 : var21.getWorld().getNearbyEntities(var7, var8, var8, var8)) {
                        if (var11 instanceof Player var12
                            && this.enemy(var2, var12)
                            && !var20.hit.contains(var12.getUniqueId())
                            && var2.hasLineOfSight(var12)) {
                            Location var13 = at(var12.getLocation(), 0.0, 0.8, 0.0);
                            double var14 = AquaMath.segmentDistanceSq(
                                var13.getX(),
                                var13.getY(),
                                var13.getZ(),
                                var20.last.getX(),
                                var20.last.getY() + 0.8,
                                var20.last.getZ(),
                                var21.getX(),
                                var21.getY() + 0.8,
                                var21.getZ()
                            );
                            if (var14 <= 1.6900000000000002) {
                                var20.hit.add(var12.getUniqueId());
                                if (this.deal(var2, var12, 2.0 * this.decimal("riptide-damage-hearts", 1.0, 0.0, 10.0))) {
                                    Vector var16 = unit(vec(var21, var12.getLocation()));
                                    var12.setVelocity(new Vector(var16.getX() * 0.75, 0.32, var16.getZ() * 0.75));
                                    try (OwnParticles.Scope own = OwnParticles.by(var2)) {
                                        this.particles(var13, Particle.SPLASH, 16, 0.4);
                                    }
                                }
                            }
                        }
                    }

                    try (OwnParticles.Scope own = OwnParticles.by(var2)) {
                        this.particles(var7, Particle.SPLASH, 10, 0.3);
                    }
                    var20.last = var21;
                    if (--var20.left <= 0) {
                        this.dashes.remove(var3);
                    }
                } else {
                    this.dashes.remove(var3);
                }
            }
        }

        for (Aquafier1857.Vortex var18 : new ArrayList<>(this.vortices.values())) {
            if (!this.eligible(var18.caster)
                || !var18.caster.getWorld().equals(var18.center.getWorld())
                || !var18.center.getWorld().isChunkLoaded(var18.center.getBlockX() >> 4, var18.center.getBlockZ() >> 4)) {
                this.vortices.remove(var18.caster.getUniqueId(), var18);
            } else if (++var18.age >= var18.duration) {
                this.vortices.remove(var18.caster.getUniqueId(), var18);
                this.burst(var18);
            } else {
                if (var18.age % 2 == 0) {
                    this.drain(var18);
                    this.pull(var18);
                }

                this.render(var18);
            }
        }

        if (this.tick % 100L == 0L) {
            this.riptideCD.values().removeIf(var1 -> var1 <= this.tick);
            this.maelstromCD.values().removeIf(var1 -> var1 <= this.tick);
            this.slips
                .entrySet()
                .removeIf(
                    var1 -> var1.getValue().until < this.tick
                        && (!var1.getValue().ready || this.riptideCD.getOrDefault(var1.getKey(), 0L) <= this.tick)
                );
        }
    }

    private boolean movable(Entity var1, Player var2) {
        return var1 instanceof Player var3
            ? this.enemy(var2, var3)
            : var1 instanceof TNTPrimed || var1 instanceof Projectile || var1 instanceof Item || var1 instanceof Minecart;
    }

    private void pull(Aquafier1857.Vortex var1) {
        for (Entity var3 : var1.center.getWorld().getNearbyEntities(var1.center, var1.radius, var1.radius, var1.radius)) {
            if (var3.isValid()
                && !var3.isDead()
                && this.movable(var3, var1.caster)
                && !(dist(var1.center, var3.getLocation()) > var1.radius * var1.radius)) {
                Vector var4 = vec(var3.getLocation(), var1.center);
                double var5 = speed(var4);
                if (!(var5 < 0.3)) {
                    Vector var7 = unit(var4);
                    Vector var8 = var3.getVelocity();
                    double var9 = Math.min(0.65, 0.18 + var5 * 0.12);
                    var3.setVelocity(
                        new Vector(
                            var8.getX() * 0.35 + var7.getX() * var9 - var7.getZ() * 0.14,
                            var8.getY() * 0.35 + var7.getY() * var9,
                            var8.getZ() * 0.35 + var7.getZ() * var9 + var7.getX() * 0.14
                        )
                    );
                }
            }
        }
    }

    private void burst(Aquafier1857.Vortex var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1.caster)) {
            this.drain(var1);
            this.sound(var1.center, "minecraft:entity.generic.splash", 0.65F);
            this.particles(var1.center, Particle.SPLASH, 80, var1.radius * 0.45);

            for (Entity var3 : var1.center.getWorld().getNearbyEntities(var1.center, var1.radius, var1.radius, var1.radius)) {
                if (var3.isValid()
                    && !var3.isDead()
                    && this.movable(var3, var1.caster)
                    && !(dist(var1.center, var3.getLocation()) > var1.radius * var1.radius)
                    && !(
                        var3 instanceof Player var4
                            && !this.deal(var1.caster, var4, 2.0 * this.decimal("maelstrom-damage-hearts", 2.0, 0.0, 10.0))
                    )) {
                    Vector var5 = unit(vec(var1.center, var3.getLocation()));
                    if (speed(var5) < 0.01) {
                        var5 = new Vector(1.0, 0.0, 0.0);
                    }

                    var3.setVelocity(new Vector(var5.getX() * 1.25, Math.max(0.42, var5.getY() * 0.9), var5.getZ() * 1.25));
                }
            }
        }
    }

    private void render(Aquafier1857.Vortex var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1.caster)) {
            for (int var2 = 0; var2 < 18; var2++) {
                double var3 = var2 * Math.PI / 9.0 + var1.age * 0.18;
                double var5 = var1.radius * (var2 % 2 == 0 ? 1.0 : 0.53);
                this.particles(
                    at(var1.center, Math.cos(var3) * var5, Math.sin(var3 * 2.0) * 0.35, Math.sin(var3) * var5),
                    Particle.SPLASH,
                    1,
                    0.0
                );
            }

            this.particles(var1.center, Particle.NAUTILUS, 4, 0.6);
        }
    }

    private void drain(Aquafier1857.Vortex var1) {
        if (this.plugin.getConfig().getBoolean("legendary.weapons.aquafier.maelstrom-absorb-water", true)) {
            World var2 = var1.center.getWorld();
            int var3 = (int)Math.ceil(var1.radius);
            int var4 = var1.center.getBlockX();
            int var5 = var1.center.getBlockY();
            int var6 = var1.center.getBlockZ();
            int var7 = 0;

            for (int var8 = var4 - var3; var8 <= var4 + var3; var8++) {
                for (int var9 = var6 - var3; var9 <= var6 + var3; var9++) {
                    if (var2.isChunkLoaded(var8 >> 4, var9 >> 4)) {
                        for (int var10 = Math.max(var2.getMinHeight(), var5 - var3);
                            var10 <= Math.min(var2.getMaxHeight() - 1, var5 + var3);
                            var10++
                        ) {
                            if (AquaMath.within(
                                var8 + 0.5 - var1.center.getX(),
                                var10 + 0.5 - var1.center.getY(),
                                var9 + 0.5 - var1.center.getZ(),
                                var1.radius
                            )) {
                                Block var11 = var2.getBlockAt(var8, var10, var9);
                                Material var12 = var11.getType();
                                boolean var13 = false;
                                if (var12 != Material.WATER
                                    && var12 != Material.BUBBLE_COLUMN
                                    && var12 != Material.KELP
                                    && var12 != Material.KELP_PLANT
                                    && var12 != Material.SEAGRASS
                                    && var12 != Material.TALL_SEAGRASS) {
                                    if (var11.getBlockData() instanceof Waterlogged var14 && var14.isWaterlogged()) {
                                        var14.setWaterlogged(false);
                                        var11.setBlockData(var14, false);
                                        var13 = true;
                                    }
                                } else {
                                    var11.setType(Material.AIR, false);
                                    var13 = true;
                                }

                                if (var13 && var7++ < 18) {
                                    Location var16 = new Location(var2, var8 + 0.5, var10 + 0.5, var9 + 0.5);
                                    Vector var17 = unit(vec(var16, var1.center));
                                    OwnParticles.spawn(var2, Particle.NAUTILUS, var16, 0, var17.getX(), var17.getY(), var17.getZ(), 0.3
                                    );
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static String fmt(double var0) {
        return BigDecimal.valueOf(var0).stripTrailingZeros().toPlainString();
    }

    private static String hearts(double var0) {
        return fmt(var0) + (var0 == 1.0 ? " heart" : " hearts");
    }

    private static Object loreConfig(Object var0) {
        if (var0 instanceof FileConfiguration) {
            return var0;
        } else if (var0 instanceof SpreeCorePlugin var1) {
            return var1.getConfig();
        } else {
            return instance == null ? null : instance.plugin.getConfig();
        }
    }

    private static void add(List<String> var0, String... var1) {
        for (String var5 : var1) {
            var0.add(LegendaryNamePalette.loreLine(var5));
        }
    }

    private static void tier(List<String> var0, int var1, int var2, String var3, boolean var4, String var5, String... var6) {
        add(var0, "");
        if (var1 < var2) {
            add(var0, "&8Locked until Spree &e" + var2);
        } else {
            add(var0, "&3&l" + var3 + " &8| " + (var4 ? "&7" : "&f") + var5 + " &8[" + var2 + "]");
            add(var0, var6);
        }
    }

    public static List<String> lore(List<String> var0, Object var1, int var2, Object var3, boolean var4) {
        return LegendaryLore1866.aquafier(var0, var1, var2, loreConfig(var3), var4);
    }

    public static List<String> createdLore(List<String> var0, Object var1, boolean var2) {
        return lore(var0, var1, 0, null, var2);
    }

    private static final class Dash {
        Location last;
        int left = 7;
        final Set<UUID> hit = new HashSet<>();

        Dash(Location var1) {
            this.last = var1;
        }
    }

    private static final class Landing {
        final World world;
        final long born;
        boolean airborne;
        long landed = -1L;

        Landing(World var1, long var2) {
            this.world = var1;
            this.born = var2;
        }
    }

    private record Motion(Location last, double speed, long tick) {
    }

    private static final class Vortex {
        final Player caster;
        final Location center;
        final double radius;
        final int duration;
        int age;

        Vortex(Player var1, Location var2, double var3, int var5) {
            this.caster = var1;
            this.center = var2;
            this.radius = var3;
            this.duration = var5;
        }
    }
}
