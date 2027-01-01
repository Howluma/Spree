package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.DarkheartEffects;
import dev.howluma.spreecore.expansion.HailstormVisuals;
import dev.howluma.spreecore.expansion.LegendaryExpansion;
import dev.howluma.spreecore.expansion.UnifiedLegendaryLore;
import io.papermc.paper.event.entity.EntityLoadCrossbowEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class FinalLegendaries1868 implements Listener {
    private static FinalLegendaries1868 instance;
    private final SpreeCorePlugin plugin;
    private final Method trueHit;
    private BukkitTask task;
    private long tick;
    private final Map<UUID, Long> reload = new HashMap<>();
    private final Map<UUID, Long> frenzyUntil = new HashMap<>();
    private final Map<UUID, Long> frenzyCD = new HashMap<>();
    private final Map<UUID, Long> railCD = new HashMap<>();
    private final Map<UUID, Long> chainCD = new HashMap<>();
    private final Map<UUID, Long> exchangeCD = new HashMap<>();
    private final Map<UUID, Long> lastTrigger = new HashMap<>();
    private final Map<UUID, FinalLegendaries1868.Burst> bursts = new HashMap<>();
    private final Map<UUID, FinalLegendaries1868.Chain> chains = new HashMap<>();
    private final Map<UUID, FinalLegendaries1868.Attack> attacks = new HashMap<>();
    private final Map<FinalLegendaries1868.Pair, Long> pullCD = new HashMap<>();
    private final Set<FinalLegendaries1868.Shot> shots = new LinkedHashSet<>();
    private static final NamespacedKey HAIL_COOLDOWN = Objects.requireNonNull(
        NamespacedKey.fromString("howluma:hailstorm_reload")
    );
    private final Map<UUID, FinalLegendaries1868.PendingPull> pendingPulls = new HashMap<>();
    private boolean synthetic;
    private boolean warned;
    private EntityDamageByEntityEvent secondaryEvent;
    private static final DustOptions SHADOW = new DustOptions(Color.fromRGB(78, 29, 116), 1.2F);
    private static final DustOptions ICE = new DustOptions(Color.fromRGB(117, 207, 255), 0.85F);

    private FinalLegendaries1868(SpreeCorePlugin var1) {
        this.plugin = var1;

        try {
            this.trueHit = StormbreakerTierBridge.class.getDeclaredMethod("trueHit", Object.class, Object.class, double.class);
            this.trueHit.setAccessible(true);
        } catch (ReflectiveOperationException var3) {
            throw new IllegalStateException("SpreeCore true-damage bridge unavailable", var3);
        }
    }

    public static void start(SpreeCorePlugin var0) {
        stop();
        instance = new FinalLegendaries1868(var0);
        Bukkit.getPluginManager().registerEvents(instance, var0);
        instance.task = Bukkit.getScheduler().runTaskTimer(var0, instance::safeTick, 1L, 1L);
    }

    public static void stop() {
        if (instance != null) {
            if (instance.task != null) {
                instance.task.cancel();
            }

            instance.removeAllShots();

            for (Player var1 : Bukkit.getOnlinePlayers()) {
                if (var1.getCooldown(HAIL_COOLDOWN) > 0) {
                    var1.setCooldown(HAIL_COOLDOWN, 0);
                }
            }

            HandlerList.unregisterAll(instance);
            instance = null;
        }
    }

    private boolean enabled() {
        return this.plugin.getConfig().getBoolean("legendary.enabled", true);
    }

    private int streak(Player var1) {
        return Season3.legacyLevel(this.plugin.streaks().streak(var1));
    }

    private LegendaryType type(ItemStack var1) {
        return this.plugin.legendaries().type(var1);
    }

    private LegendaryType held(Player var1) {
        return this.type(var1.getInventory().getItemInMainHand());
    }

    private boolean main(Player var1, LegendaryType var2) {
        return this.held(var1) == var2;
    }

    private boolean eligible(Player var1) {
        return var1.isOnline() && !var1.isDead() && var1.getGameMode() != GameMode.SPECTATOR;
    }

    private boolean enemy(Player var1, Player var2) {
        return !var1.equals(var2)
            && this.eligible(var2)
            && var2.getGameMode() != GameMode.CREATIVE
            && var1.getWorld().equals(var2.getWorld())
            && var1.getWorld().getPVP()
            && TundraTierBridge.canHitPlayer(var1, var2);
    }

    private boolean valid(Player var1, LegendaryType var2, int var3) {
        return this.enabled() && this.eligible(var1) && this.main(var1, var2) && this.streak(var1) >= var3;
    }

    private static Vector flat(Vector var0) {
        return new Vector(var0.getX(), 0.0, var0.getZ());
    }

    private static Vector between(Location var0, Location var1) {
        return var1.toVector().subtract(var0.toVector());
    }

    private static boolean loaded(Location var0) {
        return var0.getWorld() != null
            && var0.getY() >= var0.getWorld().getMinHeight()
            && var0.getY() < var0.getWorld().getMaxHeight()
            && var0.getWorld().isChunkLoaded(var0.getBlockX() >> 4, var0.getBlockZ() >> 4);
    }

    private void action(Player var1, String var2) {
        Text.action(var1, var2);
    }

    private void sound(Location var1, String var2, float var3) {
        var1.getWorld().playSound(var1, var2, 0.85F, var3);
    }

    private void sound(Location var1, String var2, float var3, float var4) {
        var1.getWorld().playSound(var1, var2, var3, var4);
    }

    public static ItemStack prepareItem(ItemStack var0, LegendaryType var1) {
        if (var0 != null && var1 == LegendaryType.HAILSTORM) {
            ItemMeta var2 = var0.getItemMeta();
            if (var2 == null) {
                return var0;
            }

            UseCooldownComponent var3 = var2.getUseCooldown();
            if (var2.hasUseCooldown() && HAIL_COOLDOWN.equals(var3.getCooldownGroup())) {
                return var0;
            }

            var3.setCooldownSeconds(0.05F);
            var3.setCooldownGroup(HAIL_COOLDOWN);
            var2.setUseCooldown(var3);
            var0.setItemMeta(var2);
            return var0;
        } else {
            return var0;
        }
    }

    private void prepareInventory(Player var1) {
        PlayerInventory var2 = var1.getInventory();

        for (int var3 = 0; var3 < var2.getSize(); var3++) {
            ItemStack var4 = var2.getItem(var3);
            if (var4 != null && var4.getType() == Material.CROSSBOW && this.type(var4) == LegendaryType.HAILSTORM) {
                ItemMeta var5 = var4.getItemMeta();
                if (var5 == null || !var5.hasUseCooldown() || !HAIL_COOLDOWN.equals(var5.getUseCooldown().getCooldownGroup())) {
                    var2.setItem(var3, prepareItem(var4, LegendaryType.HAILSTORM));
                }
            }
        }
    }

    private void visualCooldown(Player var1, int var2) {
        var1.setCooldown(HAIL_COOLDOWN, Math.max(0, var2));
    }

    private void beginReload(Player var1, int var2) {
        this.reload.put(var1.getUniqueId(), this.tick + var2);
        this.visualCooldown(var1, var2);
        this.sound(var1.getEyeLocation(), "minecraft:item.crossbow.loading_end", 0.5F, 0.85F);
    }

    private void launchIce(Player var1, boolean var2, boolean var3) {
        LegendaryExpansion.hailstormFired(var1);
        FinalLegendaries1868.Shot var4 = new FinalLegendaries1868.Shot(var1, var2, var3);
        Location var5 = var4.pos.clone().add(var4.dir.clone().multiply(0.45));
        if (loaded(var5)) {
            float var6 = var2 ? 1.8F : 0.28F;
            var4.visual = var5.getWorld()
                .spawn(
                    var5,
                    BlockDisplay.class,
                    var2x -> {
                        var2x.setBlock((var2 ? Material.BLUE_ICE : Material.PACKED_ICE).createBlockData());
                        var2x.setGravity(false);
                        var2x.setPersistent(false);
                        var2x.setInvulnerable(true);
                        var2x.setTransformation(
                            new Transformation(
                                new Vector3f(-var6 / 2.0F, -var6 / 2.0F, -var6 / 2.0F),
                                new Quaternionf(),
                                new Vector3f(var6, var6, var6),
                                new Quaternionf()
                            )
                        );
                        var2x.setTeleportDuration(1);
                        var2x.setInterpolationDuration(1);
                        var2x.setViewRange(1.5F);
                        var2x.addScoreboardTag("spree_hailstorm_projectile");
                    }
                );
        }

        this.shots.add(var4);
        if (var2) {
            this.sound(var1.getEyeLocation(), "minecraft:entity.breeze.shoot", 1.0F, 0.65F);
            this.sound(var1.getEyeLocation(), "minecraft:block.glass.break", 0.85F, 0.75F);
        } else {
            this.sound(var1.getEyeLocation(), "minecraft:item.crossbow.shoot", 0.65F, 1.55F);
            this.sound(var1.getEyeLocation(), "minecraft:block.glass.hit", 0.55F, 1.85F);
        }

        HailstormVisuals.onShot(var4);
    }

    private void removeShot(FinalLegendaries1868.Shot var1) {
        HailstormVisuals.onRemove(var1);
        if (var1.visual != null) {
            var1.visual.remove();
            var1.visual = null;
        }

        this.shots.remove(var1);
    }

    private void removeAllShots() {
        for (FinalLegendaries1868.Shot var2 : new ArrayList<>(this.shots)) {
            this.removeShot(var2);
        }
    }

    private void iceImpact(Location var1, boolean var2) {
        LegendaryFx216.iceImpact(var1, var2);
        if (loaded(var1)) {
            OwnParticles.spawn(var1.getWorld(), Particle.BLOCK,
                    var1,
                    var2 ? 12 : 6,
                    0.14,
                    0.14,
                    0.14,
                    0.04,
                    (var2 ? Material.BLUE_ICE : Material.PACKED_ICE).createBlockData()
                );
            this.sound(var1, "minecraft:block.glass.break", var2 ? 0.8F : 0.45F, var2 ? 0.8F : 1.45F);
        }
    }

    private void dust(Location var1, DustOptions var2) {
        if (loaded(var1)) {
            OwnParticles.spawn(var1.getWorld(), Particle.DUST, var1, 1, 0.0, 0.0, 0.0, 0.0, var2);
        }
    }

    private void warn(Throwable var1) {
        if (!this.warned) {
            this.warned = true;
            this.plugin.getLogger().warning("Final legendaries: " + var1);
        }
    }

    private boolean ready(Map<UUID, Long> var1, Player var2, String var3) {
        long var4 = var1.getOrDefault(var2.getUniqueId(), 0L);
        if (var4 <= this.tick) {
            return true;
        }

        this.action(var2, "&7" + var3 + " cooldown: &f" + (var4 - this.tick + 19L) / 20L + "s");
        return false;
    }

    private void safeTick() {
        try {
            this.update();
        } catch (RuntimeException | LinkageError var2) {
            this.warn(var2);
        }
    }

    public static boolean skipInteract(PlayerInteractEvent var0) {
        if (instance == null) {
            return false;
        }

        LegendaryType var1 = instance.held(var0.getPlayer());
        return var1 == LegendaryType.DARKHEART || var1 == LegendaryType.HAILSTORM;
    }

    public static boolean skipShot(EntityShootBowEvent var0) {
        return instance != null && instance.type(var0.getBow()) == LegendaryType.HAILSTORM;
    }

    public static boolean skipSwap(PlayerSwapHandItemsEvent var0) {
        if (instance == null) {
            return false;
        }

        LegendaryType var1 = instance.held(var0.getPlayer());
        return var1 == LegendaryType.DARKHEART || var1 == LegendaryType.HAILSTORM;
    }

    public static String visibleName(Player var0) {
        return !var0.hasPotionEffect(PotionEffectType.INVISIBILITY) && !var0.isInvisible() ? var0.getName() : "??????";
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void fire(PlayerInteractEvent var1) {
        if (!LegendaryExpansion.nativeInteract(var1)) {
            if (var1.getHand() == EquipmentSlot.HAND
                && (var1.getAction() == Action.RIGHT_CLICK_AIR || var1.getAction() == Action.RIGHT_CLICK_BLOCK)) {
                Player var2 = var1.getPlayer();
                if (this.main(var2, LegendaryType.HAILSTORM)) {
                    if (var1.getAction() != Action.RIGHT_CLICK_BLOCK || var1.useItemInHand() != Result.DENY) {
                        var1.setCancelled(true);
                        if (this.valid(var2, LegendaryType.HAILSTORM, 0)) {
                            UUID var3 = var2.getUniqueId();
                            this.prepareInventory(var2);
                            this.lastTrigger.put(var3, this.tick);
                            this.tryBurst(var2);
                        }
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void lockedFood(PlayerInteractEvent var1) {
        ItemStack var2 = var1.getItem();
        if (var2 != null
            && var2.getType() == Material.ENCHANTED_GOLDEN_APPLE
            && (var1.getAction() == Action.RIGHT_CLICK_AIR || var1.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            Player var3 = var1.getPlayer();
            if (!this.plugin.progression().hasPrivilege(var3, "forbidden_fruit")) {
                var1.setUseItemInHand(Result.DENY);
                if (var1.getAction() == Action.RIGHT_CLICK_AIR) {
                    var1.setCancelled(true);
                }

                this.action(var3, "&cYou need the Forbidden Fruit upgrade.");
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void vanillaShot(EntityShootBowEvent var1) {
        if (this.type(var1.getBow()) == LegendaryType.HAILSTORM) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void vanillaLoad(EntityLoadCrossbowEvent var1) {
        if (this.type(var1.getCrossbow()) == LegendaryType.HAILSTORM) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void swap(PlayerSwapHandItemsEvent var1) {
        if (!LegendaryExpansion.nativeSwap(var1)) {
            Player var2 = var1.getPlayer();
            LegendaryType var3 = this.held(var2);
            if (var3 == LegendaryType.HAILSTORM || var3 == LegendaryType.DARKHEART) {
                var1.setCancelled(true);
                int var4 = var2.isSneaking() ? 7 : 3;
                if (!this.valid(var2, var3, var4)) {
                    this.action(var2, "&7Unlocks at Spree &f" + Season3.threshold(var4));
                } else {
                    if (var3 == LegendaryType.HAILSTORM) {
                        if (var2.isSneaking()) {
                            this.rail(var2);
                        } else {
                            this.frenzy(var2);
                        }
                    } else if (var2.isSneaking()) {
                        this.exchange(var2);
                    } else {
                        this.chain(var2);
                    }
                }
            }
        }
    }

    private void tryBurst(Player var1) {
        UUID var2 = var1.getUniqueId();
        if (!this.bursts.containsKey(var2)) {
            boolean var3 = this.frenzyUntil.getOrDefault(var2, 0L) > this.tick && this.streak(var1) >= 3;
            if (this.reload.getOrDefault(var2, 0L) > this.tick) {
                if (this.tick % 10L == 0L) {
                    this.action(
                        var1, "&bIcebreaker &8| &7Reloading: &f" + (this.reload.get(var2) - this.tick + 19L) / 20L + "s"
                    );
                }
            } else {
                FinalLegendaries1868.Burst var4 = new FinalLegendaries1868.Burst(this.tick, var3);
                this.bursts.put(var2, var4);
                this.visualCooldown(var1, 1 + (var4.left - 1) * var4.interval + (var3 ? 10 : 200));
            }
        }
    }

    private void frenzy(Player var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            if (this.ready(this.frenzyCD, var1, "Cold Frenzy")) {
                UUID var2 = var1.getUniqueId();
                this.frenzyCD.put(var2, this.tick + 1800L);
                this.frenzyUntil.put(var2, this.tick + 200L);
                this.bursts.remove(var2);
                this.reload.remove(var2);
                this.visualCooldown(var1, 0);
                this.sound(var1.getLocation(), "minecraft:block.conduit.activate", 1.4F);
                this.sound(var1.getLocation(), "minecraft:block.amethyst_block.chime", 0.65F, 1.35F);
                this.action(var1, "&bCold Frenzy &7| &f10s");
                LegendaryFx216.entity(var1, "hailstorm_frenzy");
            }
        }
    }

    private void rail(Player var1) {
        if (this.ready(this.railCD, var1, "Glacial Rail")) {
            UUID var2 = var1.getUniqueId();
            this.railCD.put(var2, this.tick + 900L);
            this.sound(var1.getEyeLocation(), "minecraft:block.beacon.power_select", 1.4F);
            this.action(var1, "&bGlacial Rail &7| Charging...");
            HailstormVisuals.beginCharge(var1);
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                if (this.valid(var1, LegendaryType.HAILSTORM, 7)) {
                    this.launchIce(var1, true, false);
                }
            }, 15L);
        }
    }

    private boolean trueDamage(Player var1, Player var2, double var3, Vector var5) {
        if (this.enemy(var1, var2) && !(var3 <= 0.0)) {
            int var6 = var2.getNoDamageTicks();
            double var7 = var2.getLastDamage();
            Vector var9 = var2.getVelocity().clone();
            boolean var10 = this.synthetic;
            this.synthetic = true;

            try {
                var2.setNoDamageTicks(0);
                boolean var11 = Boolean.TRUE.equals(this.trueHit.invoke(null, var1, var2, var3));
                if (var11 && !var2.isDead()) {
                    var2.setVelocity(var9);
                }

                return var11;
            } catch (ReflectiveOperationException | RuntimeException var16) {
                this.warn(var16);
                return false;
            } finally {
                this.synthetic = var10;
                if (!var2.isDead()) {
                    var2.setLastDamage(var7);
                    var2.setNoDamageTicks(var6);
                }
            }
        } else {
            return false;
        }
    }

    private boolean shield(Player var1, Vector var2) {
        Vector var3 = flat(var1.getEyeLocation().getDirection());
        Vector var4 = flat(var2);
        return var1.isBlocking()
            && var3.lengthSquared() > 1.0E-4
            && var4.lengthSquared() > 1.0E-4
            && var3.normalize().dot(var4.normalize()) < 0.0;
    }

    private boolean advance(FinalLegendaries1868.Shot var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1.owner)) {
            LegendaryRework242.iceAura(var1);
            Player var2 = Bukkit.getPlayer(var1.owner);
            if (var2 != null && this.eligible(var2) && this.enabled() && var2.getWorld().equals(var1.pos.getWorld())) {
                double var3 = var1.rail ? 8.0 : 3.0;
                int var5 = 0;

                label127:
                while (var3 > 0.001 && var5++ < 64) {
                    if (!loaded(var1.pos) || !var1.pos.getWorld().getWorldBorder().isInside(var1.pos)) {
                        return false;
                    }

                    double var6 = Math.min(var3, 0.75);
                    Location var8 = var1.pos.clone().add(var1.dir.clone().multiply(var6));
                    if (!loaded(var8)) {
                        return false;
                    }

                    RayTraceResult var9 = var1.pos
                        .getWorld()
                        .rayTrace(
                            var1.pos,
                            var1.dir,
                            var6,
                            FluidCollisionMode.NEVER,
                            true,
                            var1.rail ? 1.0 : 0.14,
                            var3x -> var3x instanceof Player var4
                                && this.enemy(var2, var4)
                                && !var1.hit.contains(var4.getUniqueId())
                        );
                    if (var9 == null) {
                        var1.pos = var8;
                        var3 -= var6;
                        var1.traveled += var6;
                        if (var5 % 4 == 0) {
                            this.dust(var1.pos, ICE);
                        }
                    } else {
                        Vector var10 = var9.getHitPosition();
                        double var11 = Math.min(var6, Math.max(0.01, var10.distance(var1.pos.toVector())));
                        var3 -= var11;
                        var1.traveled += var11;
                        var1.pos = var10.toLocation(var1.pos.getWorld());
                        this.dust(var1.pos, ICE);
                        if (var9.getHitEntity() instanceof Player var13) {
                            var1.hit.add(var13.getUniqueId());
                            if (!var1.rail && this.shield(var13, var1.dir)) {
                                this.sound(var13.getLocation(), "minecraft:item.shield.block", 1.2F);
                                return false;
                            }

                            boolean var19 = this.trueDamage(var2, var13, var1.rail ? 6.0 : 1.0, var1.dir);
                            if (var19) {
                                this.iceImpact(var1.pos, var1.rail);
                            }

                            if (!var1.rail) {
                                return false;
                            }

                            var1.pos.add(var1.dir.clone().multiply(0.03));
                        } else {
                            Block var20 = var9.getHitBlock();
                            BlockFace var15 = var9.getHitBlockFace();
                            if (var20 == null || var15 == null) {
                                return false;
                            }

                            if (var1.rail && var20.getType() == Material.COBWEB) {
                                double var21 = 0.04;

                                while (true) {
                                    if (var21 < 1.85) {
                                        Location var18 = var1.pos.clone().add(var1.dir.clone().multiply(var21));
                                        if (!loaded(var18)) {
                                            return false;
                                        }

                                        if (var18.getBlock().equals(var20)) {
                                            var21 += 0.1;
                                            continue;
                                        }
                                    }

                                    var1.pos.add(var1.dir.clone().multiply(var21));
                                    var3 -= var21;
                                    var1.traveled += var21;
                                    continue label127;
                                }
                            }

                            if (var1.rail || !var1.bounce || !var20.getType().isSolid()) {
                                this.iceImpact(var1.pos, var1.rail);
                                return false;
                            }

                            Vector var16 = var15.getDirection();
                            var1.dir.subtract(var16.clone().multiply(2.0 * var1.dir.dot(var16))).normalize();
                            var1.bounce = false;
                            var1.pos.add(var16.multiply(0.035));
                            this.sound(var1.pos, "minecraft:block.glass.hit", 1.4F);
                            this.iceImpact(var1.pos, false);
                        }
                    }

                    if (!var1.rail && var1.traveled >= 64.0) {
                        return false;
                    }
                }

                return var1.visual == null || var1.visual.isValid() && var1.visual.teleport(var1.pos);
            } else {
                return false;
            }
        }
    }

    private Player target(Player var1, double var2) {
        Location var4 = var1.getEyeLocation();
        RayTraceResult var5 = var1.getWorld()
            .rayTrace(
                var4,
                var4.getDirection(),
                var2,
                FluidCollisionMode.NEVER,
                true,
                0.28,
                var2x -> var2x instanceof Player var3 && this.enemy(var1, var3)
            );
        return var5 != null && var5.getHitEntity() instanceof Player var6 ? var6 : null;
    }

    private void chain(Player var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            if (this.ready(this.chainCD, var1, "Soulbound")) {
                Player var2 = this.target(var1, 7.0);
                if (var2 == null) {
                    this.action(var1, "&7No enemy within 7 blocks");
                } else {
                    this.chains.put(var1.getUniqueId(), new FinalLegendaries1868.Chain(var2.getUniqueId(), this.tick + 120L));
                    this.chainCD.put(var1.getUniqueId(), this.tick + 700L);
                    this.sound(var1.getLocation(), "minecraft:block.chain.place", 0.75F);
                    this.sound(var2.getLocation(), "minecraft:block.chain.place", 0.7F, 0.7F);
                    this.action(var1, "&5Soulbound &7| &f6s");
                    LegendaryFx216.entity(var1, "soulbound_chain");
                    LegendaryFx216.entity(var2, "soulbound_chain");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void move(PlayerMoveEvent var1) {
        if (!(var1 instanceof PlayerTeleportEvent) && var1.getTo() != null) {
            Player var2 = var1.getPlayer();
            Location var3 = var1.getTo();

            for (Entry var5 : this.chains.entrySet()) {
                FinalLegendaries1868.Chain var6 = (FinalLegendaries1868.Chain)var5.getValue();
                if (var6.end > this.tick) {
                    Player var7 = Bukkit.getPlayer((UUID)var5.getKey());
                    Player var8 = Bukkit.getPlayer(var6.target);
                    if (var7 != null && var8 != null && this.enemy(var7, var8)) {
                        Player var9 = var2.equals(var7) ? var8 : (var2.equals(var8) ? var7 : null);
                        if (var9 != null && var3.getWorld().equals(var9.getWorld())) {
                            Location var10 = var9.getLocation();
                            Vector var11 = between(var10, var3);
                            double var12 = var11.length();
                            double var14 = var10.distance(var1.getFrom());
                            if (!(var12 <= 7.0) && !(var12 <= var14)) {
                                Vector var16 = var11.normalize();
                                Vector var17 = var2.getVelocity();
                                double var18 = var17.dot(var16);
                                if (var18 > 0.0) {
                                    var17.subtract(var16.clone().multiply(var18));
                                }

                                if (var2.equals(var8)) {
                                    var17.subtract(var16.clone().multiply(0.2));
                                }

                                var2.setVelocity(var17);
                                Location var20 = var10.clone().add(var16.multiply(Math.min(6.98, var14)));
                                var20.setYaw(var3.getYaw());
                                var20.setPitch(var3.getPitch());
                                if (this.clearBody(var2, var20)) {
                                    var1.setTo(var20);
                                } else {
                                    var1.setTo(var1.getFrom());
                                }

                                if (this.tick % 8L == 0L) {
                                    this.sound(var2.getLocation(), "minecraft:block.chain.hit", 1.0F);
                                }

                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent var1) {
        Player var2 = var1.getPlayer();
        Location var3 = var1.getTo();
        if (var3 != null) {
            for (Entry var5 : this.chains.entrySet()) {
                FinalLegendaries1868.Chain var6 = (FinalLegendaries1868.Chain)var5.getValue();
                if (var6.end > this.tick) {
                    Player var7 = Bukkit.getPlayer((UUID)var5.getKey());
                    Player var8 = Bukkit.getPlayer(var6.target);
                    if (var7 != null && var8 != null && this.enemy(var7, var8)) {
                        Player var9 = var2.equals(var7) ? var8 : (var2.equals(var8) ? var7 : null);
                        if (var9 != null
                            && (!var9.getWorld().equals(var3.getWorld()) || var9.getLocation().distanceSquared(var3) > 49.0001)
                            )
                         {
                            var1.setCancelled(true);
                            return;
                        }
                    }
                }
            }
        }
    }

    private boolean clearBody(Player var1, Location var2) {
        if (loaded(var2) && var2.getWorld().getWorldBorder().isInside(var2)) {
            BoundingBox var3 = var1.getBoundingBox();
            Location var4 = var1.getLocation();
            double var5 = var2.getX() - var4.getX();
            double var7 = var2.getY() - var4.getY();
            double var9 = var2.getZ() - var4.getZ();

            for (int var11 = (int)Math.floor(var3.getMinX() + var5 + 1.0E-5);
                var11 <= (int)Math.floor(var3.getMaxX() + var5 - 1.0E-5);
                var11++
            ) {
                for (int var12 = (int)Math.floor(var3.getMinY() + var7 + 1.0E-5);
                    var12 <= (int)Math.floor(var3.getMaxY() + var7 - 1.0E-5);
                    var12++
                ) {
                    for (int var13 = (int)Math.floor(var3.getMinZ() + var9 + 1.0E-5);
                        var13 <= (int)Math.floor(var3.getMaxZ() + var9 - 1.0E-5);
                        var13++
                    ) {
                        Location var14 = new Location(var2.getWorld(), var11, var12, var13);
                        if (!loaded(var14) || !var14.getBlock().isPassable()) {
                            return false;
                        }
                    }
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private void exchange(Player var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            if (this.ready(this.exchangeCD, var1, "Abyssal Exchange")) {
                Player var2 = this.target(var1, 12.0);
                if (var2 == null) {
                    this.action(var1, "&7No visible target within 12 blocks");
                } else if (!this.bound(var1) && !this.bound(var2)) {
                    this.sound(var1.getLocation(), "minecraft:entity.enderman.stare", 0.8F);
                    this.sound(var2.getLocation(), "minecraft:entity.enderman.stare", 0.8F);
                    this.action(var1, "&5Abyssal Exchange &7| Charging...");
                    this.exchangeCD.put(var1.getUniqueId(), this.tick + 1200L);
                    Bukkit.getScheduler()
                        .runTaskLater(
                            this.plugin,
                            OwnParticles.carry(var1, () -> {
                                if (this.valid(var1, LegendaryType.DARKHEART, 7)
                                    && this.enemy(var1, var2)
                                    && var1.hasLineOfSight(var2)
                                    && !(var1.getLocation().distanceSquared(var2.getLocation()) > 144.0)
                                    && !this.bound(var1)
                                    && !this.bound(var2)) {
                                    Location var3 = var1.getLocation();
                                    Location var4 = var2.getLocation();
                                    Location var5 = var4.clone();
                                    Location var6 = var3.clone();
                                    var5.setYaw(var3.getYaw());
                                    var5.setPitch(var3.getPitch());
                                    var6.setYaw(var4.getYaw());
                                    var6.setPitch(var4.getPitch());
                                    if (!this.clearBody(var1, var5) || !this.clearBody(var2, var6)) {
                                        this.action(var1, "&7Unsafe exchange destination");
                                    } else if (var1.teleport(var5, TeleportCause.PLUGIN)) {
                                        if (!var2.teleport(var6, TeleportCause.PLUGIN)) {
                                            if (!var1.teleport(var3, TeleportCause.PLUGIN)) {
                                                this.plugin
                                                    .getLogger()
                                                    .warning("Darkheart exchange rollback blocked by a teleport listener");
                                            }
                                        } else {
                                            this.sound(var5, "minecraft:entity.enderman.teleport", 0.8F);
                                            DarkheartEffects.exchangeSuccessful(var1, var2);
                                            this.sound(var6, "minecraft:entity.enderman.teleport", 0.8F);

                                            for (int var7 = 0; var7 < 10; var7++) {
                                                this.dust(var5.clone().add(0.0, var7 * 0.16, 0.0), SHADOW);
                                                this.dust(var6.clone().add(0.0, var7 * 0.16, 0.0), SHADOW);
                                            }
                                        }
                                    }
                                }
                            }),
                            10L
                        );
                } else {
                    this.action(var1, "&7Cannot exchange while Soulbound");
                }
            }
        }
    }

    private boolean bound(Player var1) {
        for (Entry var3 : this.chains.entrySet()) {
            if (((FinalLegendaries1868.Chain)var3.getValue()).end > this.tick
                && (
                    ((UUID)var3.getKey()).equals(var1.getUniqueId())
                        || ((FinalLegendaries1868.Chain)var3.getValue()).target.equals(var1.getUniqueId())
                )) {
                return true;
            }
        }

        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void preAttack(PrePlayerAttackEntityEvent var1) {
        Player var2 = var1.getPlayer();
        if (this.valid(var2, LegendaryType.DARKHEART, 0) && var1.willAttack()) {
            boolean var3 = !var2.isOnGround();
            double var4 = var2.getAttackCooldown();
            boolean var6 = var4 >= 0.9 && (!var3 && !var2.isSprinting() || var3 && this.streak(var2) >= 5);
            this.attacks
                .put(
                    var2.getUniqueId(),
                    new FinalLegendaries1868.Attack(var1.getAttacked().getUniqueId(), this.tick, var6, var3, var4)
                );
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void suppressNativeSweep(EntityDamageByEntityEvent var1) {
        if (!this.synthetic
            && var1.getDamager() instanceof Player var2
            && this.valid(var2, LegendaryType.DARKHEART, 0)
            && var1.getCause() == DamageCause.ENTITY_SWEEP_ATTACK) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void sweep(EntityDamageByEntityEvent var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            if (this.synthetic) {
                this.secondaryEvent = var1;
            } else if (var1.getDamager() instanceof Player var2
                && var1.getCause() == DamageCause.ENTITY_ATTACK
                && this.valid(var2, LegendaryType.DARKHEART, 0)
                && !(var1.getFinalDamage() <= 0.0)) {
                FinalLegendaries1868.Attack var16 = this.attacks.remove(var2.getUniqueId());
                if (var16 != null
                    && var16.sweep
                    && this.tick - var16.tick <= 2L
                    && var16.target.equals(var1.getEntity().getUniqueId())) {
                    if (!(var1.getEntity() instanceof Player var4 && !this.enemy(var2, var4))) {
                        double var17 = var1.getDamage();
                        if (var2.getAttribute(Attribute.ATTACK_DAMAGE) != null) {
                            var17 = var2.getAttribute(Attribute.ATTACK_DAMAGE).getValue();
                            int var6 = var2.getInventory().getItemInMainHand().getEnchantmentLevel(Enchantment.SHARPNESS);
                            if (var6 > 0) {
                                var17 += 0.5 * var6 + 0.5;
                            }
                        }

                        double var18 = var17;
                        Location var8 = var2.getLocation().clone();
                        Vector var9 = flat(var2.getEyeLocation().getDirection());
                        if (var9.lengthSquared() < 1.0E-4) {
                            var9 = new Vector(0, 0, 1);
                        }

                        var9.normalize();
                        Vector var10 = var9;
                        UUID var11 = var1.getEntity().getUniqueId();
                        ArrayList<Player> var12 = new ArrayList<>();
                        if (var1.getEntity() instanceof Player var13) {
                            this.queuePull(var2, var13);
                        }

                        for (Entity var21 : var2.getWorld().getNearbyEntities(var8, 4.0, 4.0, 4.0)) {
                            if (var21 instanceof Player var15
                                && !var15.getUniqueId().equals(var11)
                                && this.enemy(var2, var15)
                                && inSweep(var8, var10, var15)
                                && var2.hasLineOfSight(var15)) {
                                var12.add(var15);
                            }
                        }

                        this.sound(var8, "minecraft:entity.player.attack.sweep", 0.9F, 0.65F);
                        this.sound(var8, "minecraft:block.chain.hit", 0.55F, 0.8F);

                        for (int var20 = 0; var20 <= 18; var20++) {
                            double var22 = Math.atan2(var10.getZ(), var10.getX()) - (Math.PI / 2) + var20 * Math.PI / 18.0;
                            this.dust(var8.clone().add(Math.cos(var22) * 3.5, 0.95, Math.sin(var22) * 3.5), SHADOW);
                        }

                        Bukkit.getScheduler()
                            .runTask(
                                this.plugin,
                                () -> {
                                    if (this.enabled() && this.eligible(var2) && var2.getWorld().equals(var8.getWorld())) {
                                        for (Player var7 : var12) {
                                            if (this.enemy(var2, var7) && var2.hasLineOfSight(var7)) {
                                                boolean var8x = false;
                                                if (!var8x) {
                                                    this.secondaryEvent = null;
                                                    this.synthetic = true;

                                                    try {
                                                        var7.damage(var18, var2);
                                                        var8x = this.secondaryEvent != null
                                                            && this.secondaryEvent.getEntity().equals(var7)
                                                            && !this.secondaryEvent.isCancelled()
                                                            && this.secondaryEvent.getFinalDamage() > 0.0;
                                                    } finally {
                                                        this.synthetic = false;
                                                        this.secondaryEvent = null;
                                                    }
                                                }

                                                if (var8x && !var7.isDead()) {
                                                    this.queuePull(var2, var7);
                                                }
                                            }
                                        }
                                    }
                                }
                            );
                    }
                }
            }
        }
    }

    private static boolean inSweep(Location var0, Vector var1, Player var2) {
        if (!var0.getWorld().equals(var2.getWorld())) {
            return false;
        }

        Vector var3 = between(var0, var2.getLocation());
        return var3.lengthSquared() <= 16.0001 && flat(var3).dot(var1) >= -1.0E-4;
    }

    private void queuePull(Player var1, Player var2) {
        if (this.enemy(var1, var2)) {
            FinalLegendaries1868.Pair var3 = new FinalLegendaries1868.Pair(var1.getUniqueId(), var2.getUniqueId());
            if (this.pullCD.getOrDefault(var3, 0L) <= this.tick) {
                if (!(flat(between(var2.getLocation(), var1.getLocation())).lengthSquared() < 0.09)) {
                    this.pullCD.put(var3, this.tick + 30L);
                    this.pendingPulls
                        .put(var2.getUniqueId(), new FinalLegendaries1868.PendingPull(var1.getUniqueId(), this.tick + 2L));
                    Bukkit.getScheduler().runTask(this.plugin, () -> {
                        FinalLegendaries1868.PendingPull var3x = this.pendingPulls.get(var2.getUniqueId());
                        if (var3x != null && var3x.source.equals(var1.getUniqueId())) {
                            this.pendingPulls.remove(var2.getUniqueId());
                            if (this.enabled() && this.eligible(var1) && this.enemy(var1, var2) && var1.hasLineOfSight(var2)) {
                                Vector var4 = this.pullVector(var1, var2);
                                if (var4 != null) {
                                    var2.setVelocity(var4);
                                    try (OwnParticles.Scope own = OwnParticles.by(var1)) {
                                        this.pullFeedback(var2);
                                    }
                                }
                            }
                        }
                    });
                }
            }
        }
    }

    private Vector pullVector(Player var1, Player var2) {
        Vector var3 = flat(between(var2.getLocation(), var1.getLocation()));
        double var4 = var3.length();
        if (var4 < 0.3) {
            return null;
        }

        double var6 = Math.min(1.05, Math.max(0.38, (var4 - 0.35) * 0.3));
        Vector var8 = var3.multiply(var6 / var4);
        var8.setY(var2.isOnGround() ? 0.2 : Math.max(-0.1, Math.min(0.18, var2.getVelocity().getY())));
        return var8;
    }

    private void pullFeedback(Player var1) {
        LegendaryFx216.entity(var1, "darkheart_sweep");
        Location var2 = var1.getLocation().add(0.0, 1.0, 0.0);
        this.sound(var2, "minecraft:block.chain.hit", 0.75F, 0.7F);
        this.sound(var2, "minecraft:entity.phantom.flap", 0.45F, 0.7F);
        OwnParticles.spawn(var2.getWorld(), Particle.DUST, var2, 9, 0.25, 0.3, 0.25, 0.0, SHADOW);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void reverseKnockback(PlayerVelocityEvent var1) {
        Player var2 = var1.getPlayer();
        FinalLegendaries1868.PendingPull var3 = this.pendingPulls.get(var2.getUniqueId());
        if (var3 != null && var3.end >= this.tick) {
            Player var4 = Bukkit.getPlayer(var3.source);
            if (var4 != null && this.enabled() && this.eligible(var4) && this.enemy(var4, var2) && var4.hasLineOfSight(var2)) {
                Vector var5 = this.pullVector(var4, var2);
                if (var5 != null) {
                    this.pendingPulls.remove(var2.getUniqueId());
                    var1.setVelocity(var5);
                    try (OwnParticles.Scope own = OwnParticles.by(var4)) {
                        this.pullFeedback(var2);
                    }
                }
            }
        }
    }

    private void update() {
        this.tick++;
        if (!this.enabled()) {
            this.bursts.clear();
            this.removeAllShots();
            this.chains.clear();
            this.frenzyUntil.clear();
            this.pendingPulls.clear();
            DarkheartEffects.tick(this);
        } else {
            if (this.tick % 20L == 0L) {
                for (Player var2 : Bukkit.getOnlinePlayers()) {
                    this.prepareInventory(var2);
                }
            }

            Iterator var10 = this.bursts.entrySet().iterator();

            while (var10.hasNext()) {
                Entry var16 = (Entry)var10.next();
                Player var3 = Bukkit.getPlayer((UUID)var16.getKey());
                FinalLegendaries1868.Burst var4 = (FinalLegendaries1868.Burst)var16.getValue();
                if (var3 == null
                    || !this.valid(var3, LegendaryType.HAILSTORM, 0)
                    || var4.frenzy && (this.frenzyUntil.getOrDefault(var16.getKey(), 0L) <= this.tick || this.streak(var3) < 3)
                    )
                 {
                    if (var3 != null) {
                        this.beginReload(var3, 200);
                    } else {
                        this.reload.put((UUID)var16.getKey(), this.tick + 200L);
                    }

                    var10.remove();
                } else if (this.tick >= var4.next) {
                    this.launchIce(var3, false, this.streak(var3) >= 5);
                    var4.left--;
                    var4.next = this.tick + var4.interval;
                    if (var4.left == 0) {
                        this.beginReload(var3, var4.frenzy ? 10 : 200);
                        var10.remove();
                    }
                }
            }

            for (Entry var17 : this.frenzyUntil.entrySet()) {
                Player var22 = Bukkit.getPlayer((UUID)var17.getKey());
                if ((Long)var17.getValue() > this.tick
                    && var22 != null
                    && this.valid(var22, LegendaryType.HAILSTORM, 3)
                    && this.tick - this.lastTrigger.getOrDefault(var17.getKey(), -100L) <= 5L
                    && this.reload.getOrDefault(var17.getKey(), 0L) <= this.tick
                    && !this.bursts.containsKey(var17.getKey())) {
                    this.tryBurst(var22);
                }
            }

            for (FinalLegendaries1868.Shot var18 : new ArrayList<>(this.shots)) {
                if (this.shots.contains(var18) && !this.advance(var18)) {
                    this.removeShot(var18);
                }
            }

            var10 = this.chains.entrySet().iterator();

            while (var10.hasNext()) {
                Entry var19 = (Entry)var10.next();
                Player var23 = Bukkit.getPlayer((UUID)var19.getKey());
                Player var25 = Bukkit.getPlayer(((FinalLegendaries1868.Chain)var19.getValue()).target);
                if (((FinalLegendaries1868.Chain)var19.getValue()).end <= this.tick
                    || var23 == null
                    || var25 == null
                    || !this.eligible(var23)
                    || !this.enemy(var23, var25)) {
                    var10.remove();
                } else if (this.tick % 3L == 0L) {
                    Location var5 = var23.getLocation().add(0.0, 1.0, 0.0);
                    Location var6 = var25.getLocation().add(0.0, 1.0, 0.0);
                    Vector var7 = between(var5, var6);
                    int var8 = Math.min(32, Math.max(1, (int)(var7.length() * 3.0)));

                    try (OwnParticles.Scope own = OwnParticles.by(var23)) {
                        for (int var9 = 0; var9 <= var8; var9++) {
                            this.dust(var5.clone().add(var7.clone().multiply((double)var9 / var8)), SHADOW);
                        }
                    }
                }
            }

            for (Entry var20 : this.frenzyUntil.entrySet()) {
                if ((Long)var20.getValue() == this.tick) {
                    this.reload.merge((UUID)var20.getKey(), this.tick + 200L, Math::max);
                    Player var24 = Bukkit.getPlayer((UUID)var20.getKey());
                    if (var24 != null) {
                        this.visualCooldown(var24, (int)(this.reload.get(var20.getKey()) - this.tick));
                    }
                }
            }

            this.pendingPulls.entrySet().removeIf(var1 -> var1.getValue().end < this.tick);
            if (this.tick % 100L == 0L) {
                this.pullCD.entrySet().removeIf(var1 -> var1.getValue() <= this.tick);
                this.attacks.entrySet().removeIf(var1 -> this.tick - var1.getValue().tick > 2L);
                this.frenzyUntil.entrySet().removeIf(var1 -> var1.getValue() <= this.tick);
                this.lastTrigger.entrySet().removeIf(var1 -> this.tick - var1.getValue() > 200L);

                for (var var21 : List.of(this.reload, this.frenzyCD, this.railCD, this.chainCD, this.exchangeCD)) {
                    var21.entrySet().removeIf(var1 -> (Long)var1.getValue() <= this.tick);
                }
            }

            DarkheartEffects.tick(this);
        }
    }

    private void clear(Player var1) {
        UUID var2 = var1.getUniqueId();
        if (this.bursts.remove(var2) != null || this.frenzyUntil.getOrDefault(var2, 0L) > this.tick) {
            this.reload.merge(var2, this.tick + 200L, Math::max);
        }

        this.frenzyUntil.remove(var2);
        this.lastTrigger.remove(var2);
        this.attacks.remove(var2);
        this.chains.entrySet().removeIf(var1x -> var1x.getKey().equals(var2) || var1x.getValue().target.equals(var2));
        this.pendingPulls.entrySet().removeIf(var1x -> var1x.getKey().equals(var2) || var1x.getValue().source.equals(var2));

        for (FinalLegendaries1868.Shot var4 : new ArrayList<>(this.shots)) {
            if (var4.owner.equals(var2)) {
                this.removeShot(var4);
            }
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent var1) {
        Player var2 = var1.getPlayer();
        Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (var2.isOnline()) {
                this.prepareInventory(var2);
                int var2x = (int)Math.max(0L, this.reload.getOrDefault(var2.getUniqueId(), 0L) - this.tick);
                if (var2x > 0) {
                    this.visualCooldown(var2, var2x);
                }
            }
        });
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

    private static void lines(List<String> var0, String... var1) {
        for (String var5 : var1) {
            var0.add(LegendaryNamePalette.loreLine(var5));
        }
    }

    private static void tier(List<String> var0, int var1, int var2, String var3, String var4, String var5, String... var6) {
        lines(var0, "");
        if (var1 < var2) {
            lines(var0, "&8Locked until Spree &e" + var2);
        } else {
            lines(var0, var5 + "&l" + var3 + " &8| &7" + var4 + " &8[" + var2 + "]");
            lines(var0, var6);
        }
    }

    public static List<String> lore(List<String> var0, Object var1, int var2, boolean var3) {
        return UnifiedLegendaryLore.renderOrOriginal(var0, var1, var2, var3, null);
    }

    private record Attack(UUID target, long tick, boolean sweep, boolean airborne, double strength) {
    }

    private static final class Burst {
        int left = 7;
        long next;
        final int interval;
        final boolean frenzy;

        Burst(long var1, boolean var3) {
            this.next = var1;
            this.frenzy = var3;
            this.interval = var3 ? 1 : 3;
        }
    }

    private record Chain(UUID target, long end) {
    }

    private record Pair(UUID source, UUID target) {
    }

    private record PendingPull(UUID source, long end) {
    }

    private static final class Shot {
        final UUID owner;
        Location pos;
        Vector dir;
        final boolean rail;
        boolean bounce;
        final Set<UUID> hit = new HashSet<>();
        double traveled;
        BlockDisplay visual;

        Shot(Player var1, boolean var2, boolean var3) {
            this.owner = var1.getUniqueId();
            this.pos = var1.getEyeLocation();
            this.dir = this.pos.getDirection().normalize();
            this.rail = var2;
            this.bounce = var3;
        }
    }
}
