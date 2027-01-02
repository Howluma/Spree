package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.util.TriState;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Egg;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.block.TNTPrimeEvent.PrimeCause;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerFishEvent.State;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Team;

/** Flame Rod: every projectile its owner shoots or throws is on fire. */
public final class FlameRodTalent implements Listener {
    private static final NamespacedKey LIT = new NamespacedKey("spreecore", "flame_rod_lit");
    /** As long as an arrow from a Flame bow burns. */
    private static final int BURNING_TICKS = 2000;
    private final SpreeCorePlugin plugin;
    private final NamespacedKey temporaryFlame;
    private final Map<UUID, FlameRodTalent.ActiveHook> hooks = new HashMap<>();

    FlameRodTalent(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.temporaryFlame = new NamespacedKey(plugin, "flame_rod_temporary_enchant");
    }

    private boolean empowered(Player player) {
        return player.isOnline()
            && !player.isDead()
            && this.plugin.getConfig().getBoolean("talents.flame-rod.enabled", true)
            && this.plugin.progression().hasTalent(player, "flame_rod");
    }

    private boolean marked(ItemStack stack) {
        return stack != null
            && stack.getType() == Material.FISHING_ROD
            && stack.hasItemMeta()
            && stack.getItemMeta().getPersistentDataContainer().has(this.temporaryFlame, PersistentDataType.BYTE);
    }

    /** Before 3.83 this upgrade put a temporary Flame I on carried rods. Takes it off a rod that still has it. */
    private boolean restore(ItemStack stack) {
        if (!this.marked(stack)) {
            return false;
        }

        ItemMeta meta = stack.getItemMeta();
        meta.removeEnchant(Enchantment.FLAME);
        meta.getPersistentDataContainer().remove(this.temporaryFlame);
        stack.setItemMeta(meta);
        return true;
    }

    private void restoreAll(Inventory inventory) {
        ItemStack[] contents = inventory.getContents();

        for (int i = 0; i < contents.length; i++) {
            if (this.restore(contents[i])) {
                inventory.setItem(i, contents[i]);
            }
        }
    }

    /** True for a projectile that this upgrade set on fire. */
    static boolean lit(Entity entity) {
        return entity instanceof Projectile && entity.getPersistentDataContainer().has(LIT, PersistentDataType.BYTE);
    }

    /**
     * Arrows, tridents, snowballs and eggs really burn, so the game lets them light TNT and TNT minecarts. Everything else
     * (potions, pearls, wind charges, bottles, fireworks) only looks like it burns. Bobbers are handled by cast().
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void launch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile instanceof FishHook)
            && !(projectile instanceof Firework rocket && rocket.getAttachedTo() != null)
            && projectile.getShooter() instanceof Player owner
            && this.empowered(owner)) {
            if (projectile instanceof AbstractArrow || projectile instanceof Snowball || projectile instanceof Egg) {
                projectile.getPersistentDataContainer().set(LIT, PersistentDataType.BYTE, (byte)1);
                projectile.setFireTicks(Math.max(projectile.getFireTicks(), BURNING_TICKS));
            } else {
                projectile.setVisualFire(TriState.TRUE);
            }
        }
    }

    /** The game lets only arrows burn what they hit, so this does it for tridents, snowballs and eggs. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void hit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (event.getHitEntity() instanceof LivingEntity target
            && !(target instanceof ArmorStand)
            && lit(projectile)
            && projectile.getFireTicks() > 0
            && (projectile instanceof Trident || !(projectile instanceof AbstractArrow))
            && projectile.getShooter() instanceof Player owner
            && !(target instanceof Player player && blocks(player, projectile))) {
            this.ignite(projectile, owner, target);
        }
    }

    /** Applies the upgrade's own fire duration to its burning arrows. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void arrowFire(EntityCombustByEntityEvent event) {
        if (event.getCombuster() instanceof AbstractArrow arrow && !(arrow instanceof Trident) && lit(arrow)) {
            float seconds = (float)seconds();
            if (seconds <= 0.0F || event.getEntity() instanceof Player && AbilityBalance.intValue("flame_rod.players") == 0) {
                event.setCancelled(true);
            } else {
                event.setDuration(seconds);
            }
        }
    }

    private static double seconds() {
        return Math.max(0.0, Math.min(15.0, AbilityBalance.v("flame_rod.duration")));
    }

    private static boolean blocks(Player target, Projectile projectile) {
        return target.isBlocking() && FlameRodMath.facing(target.getLocation().getDirection(), projectile.getVelocity());
    }

    private void stop(FlameRodTalent.ActiveHook active) {
        if (active.hook.isValid()) {
            active.hook.setVisualFire(active.originalFire);
        }
    }

    private boolean holdingRod(Player player) {
        return player.getInventory().getItemInMainHand().getType() == Material.FISHING_ROD
            || player.getInventory().getItemInOffHand().getType() == Material.FISHING_ROD;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void cast(PlayerFishEvent event) {
        Player owner = event.getPlayer();
        FishHook hook = event.getHook();
        UUID id = hook.getUniqueId();
        if (event.getState() == State.FISHING) {
            if (this.empowered(owner) && this.holdingRod(owner)) {
                FlameRodTalent.ActiveHook previous = this.hooks.remove(id);
                if (previous != null) {
                    this.stop(previous);
                }

                FlameRodTalent.ActiveHook active = new FlameRodTalent.ActiveHook(hook, owner.getUniqueId());
                this.hooks.put(id, active);
                hook.setVisualFire(TriState.TRUE);
                if (this.plugin.getConfig().getBoolean("talents.flame-rod.cast-sound", true)) {
                    owner.playSound(owner.getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.35F, 1.6F);
                }
            }
        } else {
            FlameRodTalent.ActiveHook active = this.hooks.get(id);
            if (active != null) {
                if (event.getState() == State.IN_GROUND) {
                    this.searchTnt(active, hook.getLocation());
                } else {
                    if (event.getState() == State.CAUGHT_ENTITY && event.getCaught() instanceof Player caught) {
                        this.ignitePlayer(active, caught);
                    }

                    if (event.getState() == State.REEL_IN
                        || event.getState() == State.CAUGHT_ENTITY
                        || event.getState() == State.CAUGHT_FISH
                        || event.getState() == State.FAILED_ATTEMPT) {
                        this.hooks.remove(id);
                        this.stop(active);
                    }
                }
            }
        }
    }

    private void ignitePlayer(FlameRodTalent.ActiveHook active, Player target) {
        Player owner = Bukkit.getPlayer(active.owner);
        if (owner != null && !active.ignitedPlayers.contains(target.getUniqueId()) && this.ignite(active.hook, owner, target)) {
            active.ignitedPlayers.add(target.getUniqueId());
        }
    }

    private boolean ignite(Projectile source, Player owner, LivingEntity target) {
        try (OwnParticles.Scope own = OwnParticles.by(owner)) {
            if (!this.empowered(owner) || target.isDead()) {
                return false;
            }

            if (target instanceof Player player) {
                Team team = owner.getScoreboard().getEntryTeam(owner.getName());
                boolean teammate = team != null && team.hasEntry(player.getName()) && !team.allowFriendlyFire();
                if (!player.isOnline()
                    || AbilityBalance.intValue("flame_rod.players") == 0
                    || !FlameRodRules.canIgnitePlayer(
                        true,
                        owner.getWorld().getPVP() && owner.getWorld().equals(player.getWorld()),
                        owner.getUniqueId().equals(player.getUniqueId()),
                        teammate,
                        player.getGameMode() == GameMode.SPECTATOR,
                        false
                    )) {
                    return false;
                }
            }

            double duration = seconds();
            if (FlameRodRules.fireTicks(duration) <= 0) {
                return false;
            }

            EntityCombustByEntityEvent combust = new EntityCombustByEntityEvent(source, target, (float)duration);
            Bukkit.getPluginManager().callEvent(combust);
            int ticks = FlameRodRules.fireTicks(combust.getDuration());
            if (combust.isCancelled() || ticks <= 0) {
                return false;
            }

            target.setFireTicks(Math.max(target.getFireTicks(), ticks));
            if (target instanceof Player player) {
                this.plugin.combat().recordFlameRodIgnition(owner, player);
            }

            if (this.plugin.getConfig().getBoolean("talents.flame-rod.player-fire-particles", true)) {
                Location location = target.getLocation().add(0.0, 1.0, 0.0);
                OwnParticles.spawn(location.getWorld(), Particle.FLAME, location, 20, 0.24, 0.4, 0.24, 0.045);
            }

            if (this.plugin.getConfig().getBoolean("talents.flame-rod.player-fire-sound", true)) {
                target.getWorld().playSound(target.getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.65F, 1.35F);
            }

            this.plugin.talentFeedback().passive(owner, "flame_rod");
            return true;
        }
    }

    private String positionKey(Block block) {
        Location location = block.getLocation();
        return location.getWorld().getUID()
            + ":"
            + location.getBlockX()
            + ":"
            + location.getBlockY()
            + ":"
            + location.getBlockZ();
    }

    private boolean prime(Block block, FlameRodTalent.ActiveHook active, Player owner) {
        try (OwnParticles.Scope own = OwnParticles.by(owner)) {
            if (block.getType() != Material.TNT) {
                return false;
            }

            TNTPrimeEvent permission = new TNTPrimeEvent(block, PrimeCause.PROJECTILE, active.hook, null);
            Bukkit.getPluginManager().callEvent(permission);
            if (!permission.isCancelled() && block.getType() == Material.TNT) {
                BlockData old = block.getBlockData();
                Location center = block.getLocation().add(0.5, 0.0, 0.5);
                block.setType(Material.AIR, false);

                try {
                    TNTPrimed tnt = block.getWorld().spawn(center, TNTPrimed.class);
                    tnt.setSource(owner);
                    this.plugin.getConfig().getInt("talents.flame-rod.tnt-fuse-ticks", 80);
                    tnt.setFuseTicks(Math.max(1, Math.min(72000, AbilityBalance.fuseTicks("flame_rod.fuse"))));
                } catch (RuntimeException ex) {
                    if (block.getType() == Material.AIR) {
                        block.setBlockData(old, false);
                    }

                    this.plugin.getLogger().warning("Flame Rod could not ignite TNT at " + center + ": " + ex);
                    return false;
                }

                World world = block.getWorld();
                OwnParticles.spawn(world, Particle.FLAME, center.clone().add(0.0, 0.45, 0.0), 19, 0.35, 0.3, 0.35, 0.025);
                world.playSound(center, Sound.ENTITY_TNT_PRIMED, 0.75F, 1.15F);
                this.plugin.talentFeedback().passive(owner, "flame_rod");
                return true;
            } else {
                return false;
            }
        }
    }

    private boolean searchTnt(FlameRodTalent.ActiveHook active, Location sample) {
        if (sample.getWorld() == null) {
            return false;
        }

        int bx = sample.getBlockX();
        int by = sample.getBlockY();
        int bz = sample.getBlockZ();
        this.plugin.getConfig().getInt("talents.flame-rod.max-ignitions-per-cast", 1);
        int max = Math.max(1, Math.min(16, AbilityBalance.intValue("flame_rod.ignitions")));
        if (active.ignited >= max) {
            return false;
        }

        Player player = Bukkit.getPlayer(active.owner);
        if (player != null && this.empowered(player)) {
            this.plugin.getConfig().getDouble("talents.flame-rod.contact-tolerance", 0.5);
            double tolerance = Math.max(0.05, Math.min(0.7, AbilityBalance.v("flame_rod.tolerance")));
            World world = sample.getWorld();

            for (int x = bx - 1; x <= bx + 1; x++) {
                for (int y = by - 1; y <= by + 1; y++) {
                    for (int z = bz - 1; z <= bz + 1; z++) {
                        if (world.isChunkLoaded(x >> 4, z >> 4)
                            && FlameRodMath.touchesBlock(sample.getX(), sample.getY(), sample.getZ(), x, y, z, tolerance)) {
                            Block block = world.getBlockAt(x, y, z);
                            if (block.getType() == Material.TNT) {
                                String key = this.positionKey(block);
                                if (active.attempted.add(key) && this.prime(block, active, player)) {
                                    active.ignited++;
                                    return true;
                                }
                            }
                        }
                    }
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private void updateHook(FlameRodTalent.ActiveHook active) {
        try (OwnParticles.Scope own = OwnParticles.by(active.owner)) {
            FishHook hook = active.hook;
            if (hook.isValid()) {
                Location current = hook.getLocation();
                if (hook.getHookedEntity() instanceof Player target) {
                    this.ignitePlayer(active, target);
                }

                if (this.plugin.getConfig().getBoolean("talents.flame-rod.bobber-particles", true)) {
                    OwnParticles.spawn(current.getWorld(), Particle.FLAME, current, 4, 0.065, 0.065, 0.065, 0.008);
                }

                this.plugin.getConfig().getInt("talents.flame-rod.max-ignitions-per-cast", 1);
                int max = Math.max(1, Math.min(16, AbilityBalance.intValue("flame_rod.ignitions")));
                if (active.ignited < max
                    && active.previous.getWorld() != null
                    && active.previous.getWorld().equals(current.getWorld())) {
                    double dx = current.getX() - active.previous.getX();
                    double dy = current.getY() - active.previous.getY();
                    double dz = current.getZ() - active.previous.getZ();
                    double squared = dx * dx + dy * dy + dz * dz;
                    int samples = squared > 144.0 ? 1 : FlameRodMath.samples(dx, dy, dz);

                    for (int i = 1; i <= samples; i++) {
                        double f = (double)i / samples;
                        Location step = active.previous.clone().add(dx * f, dy * f, dz * f);
                        if (this.searchTnt(active, step)) {
                            break;
                        }
                    }
                } else if (active.ignited < max) {
                    this.searchTnt(active, current);
                }

                active.previous = current.clone();
            }
        }
    }

    public void tick() {
        Iterator<FlameRodTalent.ActiveHook> iter = this.hooks.values().iterator();

        while (iter.hasNext()) {
            FlameRodTalent.ActiveHook active = iter.next();
            Player owner = Bukkit.getPlayer(active.owner);
            if (owner != null && this.empowered(owner) && active.hook.isValid()) {
                this.updateHook(active);
            } else {
                this.stop(active);
                iter.remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void open(InventoryOpenEvent event) {
        this.restoreAll(event.getInventory());
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        this.restoreAll(event.getPlayer().getInventory());
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Iterator<FlameRodTalent.ActiveHook> iter = this.hooks.values().iterator();

        while (iter.hasNext()) {
            FlameRodTalent.ActiveHook active = iter.next();
            if (active.owner.equals(player.getUniqueId())) {
                this.stop(active);
                iter.remove();
            }
        }
    }

    public void shutdown() {
        for (FlameRodTalent.ActiveHook active : this.hooks.values()) {
            this.stop(active);
        }

        this.hooks.clear();
    }

    private static final class ActiveHook {
        final FishHook hook;
        final UUID owner;
        final TriState originalFire;
        Location previous;
        final Set<String> attempted = new HashSet<>();
        final Set<UUID> ignitedPlayers = new HashSet<>();
        int ignited;

        ActiveHook(FishHook hook, UUID owner) {
            this.hook = hook;
            this.owner = owner;
            this.originalFire = hook.getVisualFire();
            this.previous = hook.getLocation().clone();
        }
    }
}
