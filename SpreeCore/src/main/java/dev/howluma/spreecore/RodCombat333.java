package dev.howluma.spreecore;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.AttackRange;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.event.player.PlayerFishEvent.State;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

public final class RodCombat333 implements Listener {
    private static RodCombat333 live;
    private final JavaPlugin plugin;
    private final NamespacedKey original;
    private final NamespacedKey applied;
    private final NamespacedKey minOriginal;
    private final NamespacedKey minApplied;
    private final NamespacedKey creativeMinOriginal;
    private final NamespacedKey creativeMinApplied;
    private RodCombat333.Jab activeJab;
    private final Map<UUID, RodCombat333.GroundPull> groundPulls = new HashMap<>();
    private BukkitTask task;
    private boolean warned;

    static RodCombat333.Jab beginJab(Player var0) {
        RodCombat333 var1 = live;
        if (var1 == null) {
            return null;
        }

        try {
            var1.tuneSlot(var0, var0.getInventory().getHeldItemSlot());
        } catch (RuntimeException | LinkageError var3) {
            var1.warn(var3);
        }

        RodCombat333.Jab var2 = new RodCombat333.Jab(var0, var1.activeJab);
        var1.activeJab = var2;
        return var2;
    }

    static void endJab(RodCombat333.Jab var0) {
        RodCombat333 var1 = live;
        if (var1 != null && var0 != null && var1.activeJab == var0) {
            var1.activeJab = var0.previous;
        }
    }

    static double livingMargin(ItemStack var0) {
        try {
            if (var0 != null) {
                AttackRange var1 = var0.getData(DataComponentTypes.ATTACK_RANGE);
                if (var1 != null) {
                    return Math.max(0.125, var1.hitboxMargin());
                }
            }
        } catch (RuntimeException | LinkageError var2) {
        }

        return 0.125;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void livingContact(EntityDamageByEntityEvent var1) {
        WoodenSpearPvP.damageGuard(this, live, var1);
        RodCombat333.Jab var2 = this.activeJab;
        if (live == this
            && var2 != null
            && var1.getDamager() instanceof Player var3
            && var3.getUniqueId().equals(var2.attacker.getUniqueId())
            && var1.getEntity() instanceof LivingEntity) {
            var2.livingContact = true;
        }
    }

    private RodCombat333(JavaPlugin var1) {
        this.plugin = var1;
        this.original = new NamespacedKey(var1, "wood_spear_original_margin");
        this.applied = new NamespacedKey(var1, "wood_spear_applied_margin");
        this.minOriginal = new NamespacedKey(var1, "wood_spear_original_min");
        this.minApplied = new NamespacedKey(var1, "wood_spear_applied_min");
        this.creativeMinOriginal = new NamespacedKey(var1, "wood_spear_original_creative_min");
        this.creativeMinApplied = new NamespacedKey(var1, "wood_spear_applied_creative_min");
    }

    public static void install(JavaPlugin var0) {
        try {
            shutdown();
            RodCombat333 var1 = new RodCombat333(var0);
            live = var1;
            Bukkit.getPluginManager().registerEvents(var1, var0);
            var1.task = Bukkit.getScheduler().runTaskTimer(var0, var1::tick, 1L, 1L);
            WoodenSpearPvP.install(var0);
            var0.getLogger()
                .info("SpreeCore: rod lift, cast speed, grounded pull friction and wooden spear combat assistance enabled.");
        } catch (RuntimeException | LinkageError var2) {
            shutdown();
            var0.getLogger().log(Level.WARNING, "SpreeCore: additional rod combat assistance unavailable", var2);
        }
    }

    public static void shutdown() {
        WoodenSpearPvP.shutdown();
        RodCombat333 var0 = live;
        live = null;
        if (var0 != null) {
            if (var0.task != null) {
                var0.task.cancel();
            }

            var0.groundPulls.clear();
        }
    }

    private boolean flag(String var1) {
        return this.plugin.getConfig().getBoolean("rod-combat-tuning." + var1, true);
    }

    private double val(String var1, double var2, double var4, double var6) {
        return RodCombatMath.clamp(this.plugin.getConfig().getDouble("rod-combat-tuning." + var1, var2), var4, var6, var2);
    }

    void warn(Throwable var1) {
        if (!this.warned) {
            this.warned = true;
            this.plugin.getLogger().log(Level.WARNING, "SpreeCore rod combat tuning: a mechanic failed safely.", var1);
        }
    }

    private static boolean valid(Entity var0) {
        return var0.isValid() && !var0.isDead();
    }

    private static boolean wood(ItemStack var0) {
        return SpearTntAssist.anySpear(var0);
    }

    private static Vector v(double var0, double var2, double var4) {
        return new Vector(var0, var2, var4);
    }

    private static boolean touchingFloor(TNTPrimed var0) {
        if (var0.isOnGround()) {
            return true;
        }

        if (Math.abs(var0.getVelocity().getY()) > 0.08) {
            return false;
        }

        BoundingBox var1 = var0.getBoundingBox();
        if (var1 == null) {
            return false;
        }

        double var2 = (var1.getMinX() + var1.getMaxX()) * 0.5;
        double var4 = (var1.getMinZ() + var1.getMaxZ()) * 0.5;
        double var6 = var1.getMinY() + 0.04;

        for (double[] var11 : new double[][]{
            {var2, var4},
            {var1.getMinX() + 0.08, var4},
            {var1.getMaxX() - 0.08, var4},
            {var2, var1.getMinZ() + 0.08},
            {var2, var1.getMaxZ() - 0.08}
        }) {
            if (var0.getWorld()
                    .rayTraceBlocks(
                        new Location(var0.getWorld(), var11[0], var6, var11[1]),
                        v(0.0, -1.0, 0.0),
                        0.12,
                        FluidCollisionMode.NEVER,
                        true
                    )
                != null) {
                return true;
            }
        }

        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void fish(PlayerFishEvent var1) {
        if (live == this && this.flag("enabled")) {
            try {
                if (var1.getState() == State.FISHING) {
                    FishHook var8 = var1.getHook();
                    Vector var11 = var8.getVelocity();
                    double var12 = this.val("cast-speed-multiplier", 1.05, 1.0, 1.15);
                    if (var12 != 1.0) {
                        var8.setVelocity(v(var11.getX() * var12, var11.getY() * var12, var11.getZ() * var12));
                    }

                    return;
                }

                if (var1.getState() != State.CAUGHT_ENTITY
                    || !(
                        var1.getCaught() instanceof TNTPrimed var2
                            && valid(var2)
                            && var2.getWorld() == var1.getPlayer().getWorld()
                    )) {
                    return;
                }

                Vector var9 = var2.getVelocity();
                boolean var4 = this.flag("grounded-pull-friction") && touchingFloor(var2);
                double var5 = RodCombatMath.lift(
                    var1.getPlayer().getEyeLocation().getDirection().getY(), this.val("max-upward-pull-boost", 0.18, 0.0, 0.35)
                );
                if (var5 > 0.0) {
                    var9 = v(var9.getX(), var9.getY() + var5, var9.getZ());
                    var2.setVelocity(var9);
                }

                this.groundPulls.remove(var2.getUniqueId());
                if (var4) {
                    this.groundPulls.put(var2.getUniqueId(), new RodCombat333.GroundPull(var2, Bukkit.getCurrentTick()));
                }
            } catch (RuntimeException | LinkageError var7) {
                this.warn(var7);
            }
        }
    }

    private void groundPullTick() {
        if (this.flag("enabled") && this.flag("grounded-pull-friction")) {
            int var1 = Bukkit.getCurrentTick();
            int var2 = (int)Math.round(this.val("grounded-pull-friction-ticks", 5.0, 1.0, 8.0));
            double var3 = this.val("grounded-pull-horizontal-retention", 0.78, 0.686, 0.81);
            Iterator var5 = this.groundPulls.values().iterator();

            while (var5.hasNext()) {
                RodCombat333.GroundPull var6 = (RodCombat333.GroundPull)var5.next();
                TNTPrimed var7 = var6.tnt;
                int var8 = var1 - var6.start;
                if (!valid(var7)
                    || var7.getWorld() != var6.world
                    || var8 < 0
                    || var8 > var2 + 1
                    || var6.corrected >= var2
                    || !touchingFloor(var7)) {
                    var5.remove();
                } else if (var1 != var6.lastTick) {
                    if (var6.expected != null && var1 - var6.lastTick != 1) {
                        var5.remove();
                    } else {
                        var6.lastTick = var1;
                        Vector var9 = var7.getLocation().toVector();
                        Vector var10 = var7.getVelocity();
                        double var11 = var9.getX() - var6.position.getX();
                        double var13 = var9.getZ() - var6.position.getZ();
                        if (Math.hypot(var11, var13) < 0.025) {
                            if (var6.expected != null || var8 > 1) {
                                var5.remove();
                            }
                        } else if (var6.expected != null
                            && !RodCombatMath.consistentMovement(var6.expected.getX(), var6.expected.getZ(), var11, var13)) {
                            var5.remove();
                        } else {
                            var6.position = var9;
                            if (!var7.isOnGround()) {
                                var6.expected = var10;
                            } else {
                                double var15 = RodCombatMath.groundScale(var11, var13, var10.getX(), var10.getZ(), var3);
                                if (var15 <= 1.0) {
                                    var5.remove();
                                } else {
                                    Vector var17 = v(var10.getX() * var15, var10.getY(), var10.getZ() * var15);
                                    var7.setVelocity(var17);
                                    var6.expected = var17;
                                    var6.corrected++;
                                    if (var6.corrected >= var2) {
                                        var5.remove();
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            this.groundPulls.clear();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void newImpulse(EntityKnockbackEvent var1) {
        if (var1.getEntity() instanceof TNTPrimed) {
            this.groundPulls.remove(var1.getEntity().getUniqueId());
        }
    }

    private static RodCombat333.RangeChange rangeChange(
        float var0, Float var1, Float var2, boolean var3, float var4, boolean var5
    ) {
        boolean var6 = var1 != null && var2 != null && Math.abs(var0 - var2) > 1.0E-5;
        if (var6) {
            var1 = null;
            var2 = null;
        }

        float var7 = var1 == null ? var0 : var1;
        float var8 = var3 ? (var5 ? Math.max(var7, var4) : Math.min(var7, var4)) : var7;
        Float var9 = var3 && Math.abs(var8 - var7) > 1.0E-5 ? var7 : null;
        Float var10 = var9 == null ? null : var8;
        return new RodCombat333.RangeChange(
            var8,
            var9,
            var10,
            var6 || Math.abs(var0 - var8) > 1.0E-5 || !Objects.equals(var1, var9) || !Objects.equals(var2, var10)
        );
    }

    private RodCombat333.RangeChange change(
        ItemStack var1, NamespacedKey var2, NamespacedKey var3, float var4, boolean var5, float var6, boolean var7
    ) {
        return rangeChange(
            var4,
            var1.getPersistentDataContainer().get(var2, PersistentDataType.FLOAT),
            var1.getPersistentDataContainer().get(var3, PersistentDataType.FLOAT),
            var5,
            var6,
            var7
        );
    }

    private static void saveRange(
        PersistentDataContainer var0, NamespacedKey var1, NamespacedKey var2, RodCombat333.RangeChange var3
    ) {
        if (var3.original() == null) {
            var0.remove(var1);
            var0.remove(var2);
        } else {
            var0.set(var1, PersistentDataType.FLOAT, var3.original());
            var0.set(var2, PersistentDataType.FLOAT, var3.applied());
        }
    }

    private boolean tune(ItemStack var1) {
        if (!wood(var1)) {
            return false;
        }

        AttackRange var2 = var1.getData(DataComponentTypes.ATTACK_RANGE);
        if (var2 == null) {
            return false;
        }

        boolean var3 = this.flag("enabled") && this.flag("wooden-spear-hit-assist");
        boolean var4 = SpearRangePolicy.minimumEnabled(var3 && this.flag("wooden-spear-close-range"), var1, this.plugin);
        float var5 = (float)Math.min(
            0.6,
            this.val("wooden-spear-hitbox-margin", 0.3, 0.125, 0.6)
                + this.val("wooden-spear-extra-hitbox-margin", 0.15, 0.0, 0.3)
        );
        RodCombat333.RangeChange var6 = this.change(
            var1,
            this.original,
            this.applied,
            var2.hitboxMargin(),
            var3 & CombatTuning241.assistedSpear(var1.getType()),
            var5,
            true
        );
        RodCombat333.RangeChange var7 = this.change(var1, this.minOriginal, this.minApplied, var2.minReach(), var4, 0.0F, false);
        RodCombat333.RangeChange var8 = this.change(
            var1, this.creativeMinOriginal, this.creativeMinApplied, var2.minCreativeReach(), var4, 0.0F, false
        );
        if (!var6.changed() && !var7.changed() && !var8.changed()) {
            return false;
        }

        var1.setData(
            DataComponentTypes.ATTACK_RANGE,
            AttackRange.attackRange()
                .minReach(var7.value())
                .maxReach(var2.maxReach())
                .minCreativeReach(var8.value())
                .maxCreativeReach(var2.maxCreativeReach())
                .mobFactor(var2.mobFactor())
                .hitboxMargin(var6.value())
                .build()
        );
        var1.editPersistentDataContainer(var4x -> {
            saveRange(var4x, this.original, this.applied, var6);
            saveRange(var4x, this.minOriginal, this.minApplied, var7);
            saveRange(var4x, this.creativeMinOriginal, this.creativeMinApplied, var8);
        });
        return true;
    }

    void tuneSlot(Player var1, int var2) {
        ItemStack var3 = var1.getInventory().getItem(var2);
        if (wood(var3)) {
            ItemStack var4 = var3.clone();
            if (this.tune(var4)) {
                var1.getInventory().setItem(var2, var4);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void held(PlayerItemHeldEvent var1) {
        if (live == this) {
            try {
                this.tuneSlot(var1.getPlayer(), var1.getNewSlot());
            } catch (RuntimeException | LinkageError var3) {
                this.warn(var3);
            }
        }
    }

    private void tick() {
        if (live == this) {
            try {
                this.groundPullTick();
            } catch (RuntimeException | LinkageError var3) {
                this.groundPulls.clear();
                this.warn(var3);
            }

            try {
                for (Player var2 : Bukkit.getOnlinePlayers()) {
                    if (!var2.isDead()) {
                        this.tuneSlot(var2, var2.getInventory().getHeldItemSlot());
                    }
                }
            } catch (RuntimeException | LinkageError var4) {
                this.warn(var4);
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void woodenKnockback(EntityKnockbackEvent var1) {
        WoodenSpearPvP.knockbackGuard(this, live, var1);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void observeWoodenKnockback(EntityKnockbackEvent var1) {
        WoodenSpearPvP.observeGuard(this, live, var1);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void woodenVelocity(PlayerVelocityEvent var1) {
        WoodenSpearPvP.velocityGuard(this, live, var1);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void spearRangeAcquired(PlayerInventorySlotChangeEvent var1) {
        if (live == this) {
            SpearRangePolicy.received(this, this.plugin, var1);
        }
    }

    private static final class GroundPull {
        final TNTPrimed tnt;
        final World world;
        final int start;
        Vector position;
        Vector expected;
        int corrected;
        int lastTick;

        GroundPull(TNTPrimed var1, int var2) {
            this.tnt = var1;
            this.world = var1.getWorld();
            this.start = var2;
            this.lastTick = var2;
            this.position = var1.getLocation().toVector();
        }
    }

    static final class Jab {
        final Player attacker;
        final float yaw;
        final RodCombat333.Jab previous;
        boolean livingContact;
        final Map<UUID, Vector> approved = new HashMap<>();
        final Map<UUID, EntityPushedByEntityAttackEvent> changed = new HashMap<>();
        final Set<UUID> cancelled = new HashSet<>();

        Jab(Player var1, RodCombat333.Jab var2) {
            this.attacker = var1;
            this.yaw = var1.getEyeLocation().getYaw();
            this.previous = var2;
        }
    }

    private record RangeChange(float value, Float original, Float applied, boolean changed) {
    }
}
