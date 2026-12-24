package dev.howluma.spreecore;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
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
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.block.TNTPrimeEvent.PrimeCause;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerFishEvent.State;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Team;

public final class FlameRodTalent implements Listener {
    private final SpreeCorePlugin plugin;
    private final NamespacedKey temporaryFlame;
    private final Map<UUID, FlameRodTalent.ActiveHook> hooks = new HashMap<>();
    private final Map<UUID, Set<Inventory>> pending = new HashMap<>();
    private int ticks;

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

    private ItemStack convert(ItemStack original, boolean active) {
        if (original != null && original.getType() == Material.FISHING_ROD) {
            boolean ours = this.marked(original);
            if (!active || !ours && !original.containsEnchantment(Enchantment.FLAME)) {
                if (!active && !ours) {
                    return null;
                }

                ItemStack changed = original.clone();
                if (active) {
                    changed.addUnsafeEnchantment(Enchantment.FLAME, 1);
                } else {
                    changed.removeEnchantment(Enchantment.FLAME);
                }

                ItemMeta meta = changed.getItemMeta();
                if (active) {
                    meta.getPersistentDataContainer().set(this.temporaryFlame, PersistentDataType.BYTE, (byte)1);
                } else {
                    meta.getPersistentDataContainer().remove(this.temporaryFlame);
                }

                changed.setItemMeta(meta);
                return changed;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private void refreshPlayer(Player player, boolean active) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            PlayerInventory inventory = player.getInventory();
            ItemStack[] contents = inventory.getStorageContents();
            boolean changed = false;

            for (int i = 0; i < contents.length; i++) {
                ItemStack updated = this.convert(contents[i], active);
                if (updated != null) {
                    contents[i] = updated;
                    changed = true;
                }
            }

            if (changed) {
                inventory.setStorageContents(contents);
            }

            ItemStack off = this.convert(inventory.getItemInOffHand(), active);
            if (off != null) {
                inventory.setItemInOffHand(off);
            }
        }
    }

    public void refresh(Player player) {
        if (player.isOnline() && !player.isDead()) {
            this.refreshPlayer(player, this.empowered(player));
        }
    }

    private void restoreCarried(Player player) {
        this.refreshPlayer(player, false);
    }

    private void restoreOutside(Inventory inventory) {
        if (inventory != null && !(inventory instanceof PlayerInventory)) {
            ItemStack[] contents = inventory.getStorageContents();
            boolean changed = false;

            for (int i = 0; i < contents.length; i++) {
                ItemStack updated = this.convert(contents[i], false);
                if (updated != null) {
                    contents[i] = updated;
                    changed = true;
                }
            }

            if (changed) {
                inventory.setStorageContents(contents);
            }
        }
    }

    private void schedule(Player player, Inventory external) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            UUID id = player.getUniqueId();
            Set<Inventory> already = this.pending.get(id);
            if (already != null) {
                if (external != null) {
                    already.add(external);
                }
            } else {
                Set<Inventory> targets = Collections.newSetFromMap(new IdentityHashMap<>());
                if (external != null) {
                    targets.add(external);
                }

                this.pending.put(id, targets);
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    Set<Inventory> removed = this.pending.remove(id);
                    if (removed != null) {
                        for (Inventory target : removed) {
                            this.restoreOutside(target);
                        }
                    }

                    if (player.isOnline() && !player.isDead()) {
                        this.refresh(player);
                    }
                });
            }
        }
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
        if (owner != null && this.empowered(owner) && target.isOnline() && !target.isDead()) {
            Team team = owner.getScoreboard().getEntryTeam(owner.getName());
            boolean teammate = team != null && team.hasEntry(target.getName()) && !team.allowFriendlyFire();
            boolean permitted = FlameRodRules.canIgnitePlayer(
                true,
                owner.getWorld().getPVP() && owner.getWorld().equals(target.getWorld()),
                owner.getUniqueId().equals(target.getUniqueId()),
                teammate,
                target.getGameMode() == GameMode.SPECTATOR,
                active.attemptedPlayers.contains(target.getUniqueId())
            );
            if (permitted) {
                this.plugin.getConfig().getBoolean("talents.flame-rod.ignite-players", true);
                if (AbilityBalance.intValue("flame_rod.players") != 0) {
                    this.plugin.getConfig().getDouble("talents.flame-rod.player-fire-seconds", 4.0);
                    double duration = Math.max(0.0, Math.min(15.0, AbilityBalance.v("flame_rod.duration")));
                    if (FlameRodRules.fireTicks(duration) <= 0) {
                        return;
                    }

                    if (!active.attemptedPlayers.add(target.getUniqueId())) {
                        return;
                    }

                    EntityCombustByEntityEvent combust = new EntityCombustByEntityEvent(active.hook, target, (float)duration);
                    Bukkit.getPluginManager().callEvent(combust);
                    if (combust.isCancelled()) {
                        return;
                    }

                    int ticks = FlameRodRules.fireTicks(combust.getDuration());
                    if (ticks <= 0) {
                        return;
                    }

                    if (!active.ignitedPlayers.add(target.getUniqueId())) {
                        return;
                    }

                    target.setFireTicks(Math.max(target.getFireTicks(), ticks));
                    this.plugin.combat().recordFlameRodIgnition(owner, target);
                    if (this.plugin.getConfig().getBoolean("talents.flame-rod.player-fire-particles", true)) {
                        Location location = target.getLocation().add(0.0, 1.0, 0.0);
                        location.getWorld().spawnParticle(Particle.FLAME, location, 20, 0.24, 0.4, 0.24, 0.045);
                    }

                    if (this.plugin.getConfig().getBoolean("talents.flame-rod.player-fire-sound", true)) {
                        target.getWorld().playSound(target.getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.65F, 1.35F);
                    }

                    this.plugin.talentFeedback().passive(owner, "flame_rod");
                    return;
                }
            }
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
            world.spawnParticle(Particle.FLAME, center.clone().add(0.0, 0.45, 0.0), 19, 0.35, 0.3, 0.35, 0.025);
            world.playSound(center, Sound.ENTITY_TNT_PRIMED, 0.75F, 1.15F);
            this.plugin.talentFeedback().passive(owner, "flame_rod");
            return true;
        } else {
            return false;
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
        FishHook hook = active.hook;
        if (hook.isValid()) {
            Location current = hook.getLocation();
            if (hook.getHookedEntity() instanceof Player target) {
                this.ignitePlayer(active, target);
            }

            if (this.plugin.getConfig().getBoolean("talents.flame-rod.bobber-particles", true)) {
                current.getWorld().spawnParticle(Particle.FLAME, current, 4, 0.065, 0.065, 0.065, 0.008);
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

    public void tick() {
        this.ticks++;
        if (this.ticks % 10 == 0) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                this.refresh(player);
            }
        }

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

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void click(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            this.schedule(player, event.getView().getTopInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void drag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            this.schedule(player, event.getView().getTopInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void close(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            this.schedule(player, event.getInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void drop(PlayerDropItemEvent event) {
        ItemStack original = event.getItemDrop().getItemStack();
        ItemStack ordinary = this.convert(original, false);
        if (ordinary != null) {
            event.getItemDrop().setItemStack(ordinary);
        }

        this.schedule(event.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void death(PlayerDeathEvent event) {
        if (!event.getKeepInventory()) {
            for (int i = 0; i < event.getDrops().size(); i++) {
                ItemStack ordinary = this.convert(event.getDrops().get(i), false);
                if (ordinary != null) {
                    event.getDrops().set(i, ordinary);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void hopper(InventoryMoveItemEvent event) {
        if (this.marked(event.getItem())) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(this.plugin, () -> this.restoreOutside(event.getSource()));
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (event.getPlayer().isOnline()) {
                this.refresh(event.getPlayer());
            }
        }, 1L);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        this.pending.remove(player.getUniqueId());
        this.restoreCarried(player);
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
        this.pending.clear();

        for (Player player : Bukkit.getOnlinePlayers()) {
            this.restoreCarried(player);
        }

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
        final Set<UUID> attemptedPlayers = new HashSet<>();
        int ignited;

        ActiveHook(FishHook hook, UUID owner) {
            this.hook = hook;
            this.owner = owner;
            this.originalFire = hook.getVisualFire();
            this.previous = hook.getLocation().clone();
        }
    }
}
