package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.LegendaryExpansion;
import io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

public final class CombatManager implements Listener {
    private final SpreeCorePlugin plugin;
    private final NamespacedKey detonatorKey;
    private final Map<UUID, CombatManager.Hit> lastHit = new HashMap<>();
    private final Map<UUID, Long> maceWarnings = new HashMap<>();
    private final Deque<CombatManager.Blast> recentBlasts = new ArrayDeque<>();
    private static final long BLAST_BRIDGE_MS = 500L;

    CombatManager(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.detonatorKey = new NamespacedKey(plugin, "tnt_detonator");
    }

    private FileConfiguration config() {
        return this.plugin.getConfig();
    }

    public Player killer(Player victim) {
        Player nativeKiller = victim.getKiller();
        if (nativeKiller != null && nativeKiller != victim && nativeKiller.isOnline()) {
            return nativeKiller;
        }

        CombatManager.Hit hit = this.lastHit.get(victim.getUniqueId());
        if (hit != null && !hit.attacker().equals(victim.getUniqueId())) {
            Player attacker = Bukkit.getPlayer(hit.attacker());
            if (attacker != null && attacker.isOnline()) {
                long now = System.currentTimeMillis();
                EntityDamageEvent lastDamage = victim.getLastDamageCause();
                DamageCause cause = lastDamage == null ? null : lastDamage.getCause();
                if (this.config().getBoolean("combat.pvp-environment-credit.enabled", true)
                    && CombatMath.creditedEnvironmentalDeath(
                        cause, now, hit.when(), this.config().getLong("combat.pvp-environment-credit.window-seconds", 12L)
                    )) {
                    return attacker;
                }

                boolean aftermath = lastDamage != null
                    && (CombatMath.environmentalCause(cause) || cause == DamageCause.ENTITY_EXPLOSION);
                return this.config().getBoolean("combat.explosive-kill-credit.enabled", true)
                        && hit.explosive()
                        && aftermath
                        && CombatMath.recent(
                            now, hit.when(), this.config().getLong("combat.explosive-kill-credit.window-seconds", 12L)
                        )
                    ? attacker
                    : null;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    public void recordFlameRodIgnition(Player attacker, Player victim) {
        if (attacker != null && victim != null && !attacker.equals(victim)) {
            this.lastHit
                .put(victim.getUniqueId(), new CombatManager.Hit(attacker.getUniqueId(), System.currentTimeMillis(), false));
        }
    }

    public void clearVictim(UUID id) {
        this.lastHit.remove(id);
    }

    private UUID directPlayer(Entity source) {
        if (source instanceof Player p) {
            return p.getUniqueId();
        } else {
            return source instanceof Projectile projectile && projectile.getShooter() instanceof Player player
                ? player.getUniqueId()
                : null;
        }
    }

    private UUID storedOwner(Entity entity) {
        String text = entity.getPersistentDataContainer().get(this.detonatorKey, PersistentDataType.STRING);
        if (text == null) {
            return null;
        }

        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private void rememberOwner(Entity entity, UUID player) {
        if (player != null) {
            entity.getPersistentDataContainer().set(this.detonatorKey, PersistentDataType.STRING, player.toString());
        }
    }

    private UUID tntOwner(TNTPrimed tnt) {
        UUID persistent = this.storedOwner(tnt);
        if (persistent != null) {
            return persistent;
        }

        UUID source = this.directPlayer(tnt.getSource());
        if (source != null) {
            this.rememberOwner(tnt, source);
        }

        return source;
    }

    private void rememberBlast(Location loc, UUID owner) {
        if (owner != null && loc.getWorld() != null) {
            long now = System.currentTimeMillis();
            this.expireBlasts(now);
            this.recentBlasts
                .addLast(new CombatManager.Blast(owner, loc.getWorld().getUID(), loc.getX(), loc.getY(), loc.getZ(), now));

            while (this.recentBlasts.size() > 80) {
                this.recentBlasts.removeFirst();
            }
        }
    }

    private void expireBlasts(long now) {
        while (!this.recentBlasts.isEmpty() && now - this.recentBlasts.peekFirst().when() > 500L) {
            this.recentBlasts.removeFirst();
        }
    }

    private UUID nearbyBlastOwner(Location location, double maxRadius) {
        if (location.getWorld() == null) {
            return null;
        }

        this.expireBlasts(System.currentTimeMillis());
        UUID candidate = null;
        double nearest = maxRadius * maxRadius;
        boolean ambiguous = false;

        for (CombatManager.Blast b : this.recentBlasts) {
            if (b.world().equals(location.getWorld().getUID())) {
                double distance = b.distanceSquared(location);
                if (!(distance > maxRadius * maxRadius)) {
                    if (candidate != null && !candidate.equals(b.owner())) {
                        ambiguous = true;
                    }

                    if (distance <= nearest) {
                        candidate = b.owner();
                        nearest = distance;
                    }
                }
            }
        }

        return ambiguous ? null : candidate;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTntSpawn(EntitySpawnEvent event) {
        if (event.getEntity() instanceof TNTPrimed tnt) {
            UUID owner = this.tntOwner(tnt);
            if (owner == null) {
                owner = this.nearbyBlastOwner(tnt.getLocation(), 11.0);
            }

            this.rememberOwner(tnt, owner);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIgnition(PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.HAND && event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block block = event.getClickedBlock();
            if (block != null) {
                Material type = block.getType();
                if (type == Material.TNT) {
                    Material held = event.getItem() == null ? Material.AIR : event.getItem().getType();
                    if (held == Material.FLINT_AND_STEEL || held == Material.FIRE_CHARGE) {
                        this.rememberBlast(block.getLocation().add(0.5, 0.5, 0.5), event.getPlayer().getUniqueId());
                    }
                } else if (type == Material.RESPAWN_ANCHOR || type.name().endsWith("_BED")) {
                    this.rememberBlast(block.getLocation().add(0.5, 0.5, 0.5), event.getPlayer().getUniqueId());
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTntPrime(TNTPrimeEvent event) {
        Entity origin = event.getPrimingEntity();
        UUID owner = origin instanceof TNTPrimed primed ? this.tntOwner(primed) : this.directPlayer(origin);
        if (owner != null) {
            this.rememberBlast(event.getBlock().getLocation().add(0.5, 0.5, 0.5), owner);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent event) {
        Entity e = event.getEntity();
        if (e instanceof TNTPrimed tnt) {
            this.rememberBlast(e.getLocation(), this.tntOwner(tnt));
        } else if (e instanceof EnderCrystal) {
            this.rememberBlast(e.getLocation(), this.storedOwner(e));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCrystalHit(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof EnderCrystal crystal) {
            UUID attacker = this.directPlayer(event.getDamager());
            if (attacker != null) {
                this.rememberOwner(crystal, attacker);
            }
        }
    }

    /** Who set off this TNT or end crystal, if known. */
    UUID explosiveOwner(Entity source) {
        return source instanceof TNTPrimed tnt ? this.tntOwner(tnt) : source instanceof EnderCrystal ? this.storedOwner(source) : null;
    }

    private UUID attacker(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (damager instanceof TNTPrimed tnt) {
            UUID owner = this.tntOwner(tnt);
            return owner != null ? owner : this.directPlayer(event.getDamageSource().getCausingEntity());
        } else if (damager instanceof EnderCrystal crystal) {
            return this.storedOwner(crystal);
        } else {
            UUID direct = this.directPlayer(damager);
            if (direct != null) {
                return direct;
            }

            Entity causing = event.getDamageSource().getCausingEntity();
            return causing instanceof TNTPrimed tnt ? this.tntOwner(tnt) : this.directPlayer(causing);
        }
    }

    /** The player who gets credit for this damage, including end crystals, respawn anchors and beds, or null. */
    Player creditedPlayer(EntityDamageEvent event) {
        UUID owner = null;
        if (event instanceof EntityDamageByEntityEvent hit) {
            owner = this.attacker(hit);
        } else if (event.getCause() == DamageCause.BLOCK_EXPLOSION) {
            owner = this.nearbyBlastOwner(event.getEntity().getLocation(), 12.0);
        }

        return owner == null ? null : Bukkit.getPlayer(owner);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAttemptMaceSmash(EntityAttemptSmashAttackEvent event) {
        if (!LegendaryExpansion.bypassMace(event)) {
            if (event.getEntity() instanceof Player attacker
                && event.getWeapon().getType() == Material.MACE
                && !this.plugin.progression().hasPrivilege(attacker, "mace_wielder")) {
                event.setResult(Result.DENY);
                this.warnMace(attacker);
            }
        }
    }

    private void warnMace(Player attacker) {
        long now = System.currentTimeMillis();
        if (now - this.maceWarnings.getOrDefault(attacker.getUniqueId(), 0L) >= 1200L) {
            Text.action(attacker, "&cMace locked. &7Choose &9Mace Wielder &7in /spree.");
            this.maceWarnings.put(attacker.getUniqueId(), now);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBalanceDamage(EntityDamageByEntityEvent event) {
        if (!LegendaryRepair217.faultlineHit(event)) {
            if (event.getDamager() instanceof Player attacker
                && attacker.getInventory().getItemInMainHand().getType() == Material.MACE
                && (
                    event.getCause() == DamageCause.ENTITY_ATTACK
                        || event.getCause() == DamageCause.ENTITY_SWEEP_ATTACK
                        || DamageType.MACE_SMASH.equals(event.getDamageSource().getDamageType())
                )) {
                if (!this.plugin.progression().hasPrivilege(attacker, "mace_wielder")) {
                    event.setCancelled(true);
                    this.warnMace(attacker);
                    return;
                }

                if (event.getEntity() instanceof Player victim && this.config().getBoolean("combat.mace.enabled", true)) {
                    double multiplier = MaceDamageLimits.cappedMultiplier(
                        this.config().getDouble("combat.mace.player-damage-multiplier", 0.75),
                        this.plugin.streaks().streak(victim),
                        this.config().getDouble("combat.mace.bonus-damage-per-victim-streak", 0.025)
                    );
                    event.setDamage(CombatBalance244.maceDamage(event.getDamage(), multiplier, event, this.config()));
                }
            }

            if (event.getEntity() instanceof Player victim) {
                if (this.config().getBoolean("combat.tnt.enabled", true)) {
                    TNTPrimed tnt = event.getDamager() instanceof TNTPrimed direct
                        ? direct
                        : (event.getDamageSource().getDirectEntity() instanceof TNTPrimed sourced ? sourced : null);
                    if (tnt != null) {
                        double multiplier = TntFalloffMath.adjustMultiplier(
                            CombatMath.streakDamageMultiplier(
                                1.0,
                                this.plugin.streaks().streak(victim),
                                this.config().getDouble("combat.tnt.bonus-damage-per-victim-streak", 0.05)
                            ),
                            tnt.getLocation().distance(victim.getLocation()),
                            this.config().getDouble("combat.tnt.extra-edge-falloff", 0.15),
                            this.config().getDouble("combat.tnt.falloff-radius-blocks", 8.0)
                        );
                        UUID owner = this.tntOwner(tnt);
                        if (owner == null) {
                            owner = this.directPlayer(event.getDamageSource().getCausingEntity());
                        }

                        // Hits near the center keep their damage. Only the outer part of the blast gets weaker.
                        if (owner != null
                            && !victim.getUniqueId().equals(owner)
                            && Bukkit.getPlayer(owner) instanceof Player user
                            && Season3.has(user, "unrestrained")) {
                            multiplier = TntFalloffMath.adjustMultiplier(
                                multiplier,
                                tnt.getLocation().distance(victim.getLocation()),
                                AbilityBalance.v("unrestrained.falloff") / 100.0,
                                this.config().getDouble("combat.tnt.falloff-radius-blocks", 8.0)
                            );
                        }

                        event.setDamage(CombatMath.scaleDamage(event.getDamage(), multiplier));
                    }
                }
            }
        }
    }

    public void onMinecartExplosionDamage(EntityDamageEvent var1) {
        CartDebufferIntegration.apply(this.plugin, var1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageCredited(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim && !(event.getFinalDamage() <= 0.0)) {
            UUID player = this.attacker(event);
            if (player != null && !player.equals(victim.getUniqueId())) {
                boolean explosive = event.getDamager() instanceof TNTPrimed
                    || event.getDamager() instanceof EnderCrystal
                    || event.getCause() == DamageCause.ENTITY_EXPLOSION;
                this.lastHit.put(victim.getUniqueId(), new CombatManager.Hit(player, System.currentTimeMillis(), explosive));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplosionDamage(EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent)
            && event.getEntity() instanceof Player victim
            && !(event.getFinalDamage() <= 0.0)
            && event.getCause() == DamageCause.BLOCK_EXPLOSION) {
            UUID owner = this.nearbyBlastOwner(victim.getLocation(), 12.0);
            if (owner != null && !owner.equals(victim.getUniqueId())) {
                this.lastHit.put(victim.getUniqueId(), new CombatManager.Hit(owner, System.currentTimeMillis(), true));
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.clearVictim(event.getPlayer().getUniqueId());
        this.maceWarnings.remove(event.getPlayer().getUniqueId());
    }

    private record Blast(UUID owner, UUID world, double x, double y, double z, long when) {
        double distanceSquared(Location l) {
            double dx = this.x - l.getX();
            double dy = this.y - l.getY();
            double dz = this.z - l.getZ();
            return dx * dx + dy * dy + dz * dz;
        }
    }

    private record Hit(UUID attacker, long when, boolean explosive) {
    }
}
