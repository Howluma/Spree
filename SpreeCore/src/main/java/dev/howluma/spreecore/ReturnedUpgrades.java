package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Perks that 3.105 removed and 3.106 brought back as single Infusions: Precision, Piercing, Resilience, Velocity and Quickload. */
final class ReturnedUpgrades implements Listener {
    private static final Set<String> HARMFUL = Set.of(
        "slowness", "mining_fatigue", "nausea", "blindness", "hunger", "weakness", "poison", "wither", "levitation", "darkness", "unluck"
    );
    private final JavaPlugin plugin;
    private final Set<UUID> shortening = new HashSet<>();
    private final Map<UUID, Load> loads = new HashMap<>();

    /** A bow or crossbow being loaded. The fraction carries parts of a tick over to the next one. */
    private record Load(Material type, EquipmentSlot hand, int left, double fraction) {
    }

    private ReturnedUpgrades(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    static void install(JavaPlugin plugin) {
        ReturnedUpgrades upgrades = new ReturnedUpgrades(plugin);
        Bukkit.getPluginManager().registerEvents(upgrades, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> Bukkit.getOnlinePlayers().forEach(upgrades::load), 1L, 1L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void precision(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim
            && CombatExtensions.ordinaryHit(event, victim)
            && event.getDamager() instanceof Player attacker
            && Season3.has(attacker, "precision")
            && SeasonMechanics.critical(attacker)
            && !attacker.hasPotionEffect(PotionEffectType.BLINDNESS)
            && !attacker.isSwimming()) {
            event.setDamage(event.getDamage() * (1.0 + CombatExtensions.frac("precision.damage")));
        }
    }

    /** Only takes absorption that is left after the hit, so the bonus never reaches normal health and never changes armor wear. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void piercing(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim
            && event.isApplicable(DamageModifier.ABSORPTION)
            && CombatExtensions.ordinaryHit(event, victim)
            && Season3.has(event.getDamager(), "piercing")) {
            double absorbed = -event.getDamage(DamageModifier.ABSORPTION);
            double left = victim.getAbsorptionAmount() - absorbed;
            if (absorbed > 0.0 && left > 0.0) {
                victim.setAbsorptionAmount(absorbed + Math.max(0.0, left - absorbed * CombatExtensions.frac("piercing.damage")));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void resilience(EntityPotionEffectEvent event) {
        PotionEffect effect = event.getNewEffect();
        if (effect == null
            || !(event.getEntity() instanceof Player player)
            || !event.isOverride() && event.getOldEffect() != null
            || effect.getDuration() <= 1
            || !HARMFUL.contains(effect.getType().getKey().getKey())
            || this.shortening.contains(player.getUniqueId())
            || !Season3.has(player, "resilience")) {
            return;
        }

        int ticks = Math.max(1, (int)Math.round(effect.getDuration() * (1.0 - CombatExtensions.frac("resilience.reduction"))));
        if (ticks < effect.getDuration()) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (CombatExtensions.combat(player) && this.shortening.add(player.getUniqueId())) {
                    try {
                        player.addPotionEffect(effect.withDuration(ticks));
                    } finally {
                        this.shortening.remove(player.getUniqueId());
                    }
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void velocity(ProjectileLaunchEvent event) {
        // Bobbers get their speed after this event.
        if (!(event.getEntity() instanceof FishHook)) {
            faster(event.getEntity());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void cast(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.FISHING) {
            faster(event.getHook());
        }
    }

    private static void faster(Projectile projectile) {
        if (projectile.getShooter() instanceof Player shooter && Season3.has(shooter, "velocity")) {
            projectile.setVelocity(projectile.getVelocity().multiply(1.0 + CombatExtensions.frac("velocity.speed")));
        }
    }

    /** Quickload: takes extra ticks off the time that is left to load. */
    private void load(Player player) {
        Material type = player.hasActiveItem() ? player.getActiveItem().getType() : Material.AIR;
        int left = player.getActiveItemRemainingTime();
        if (type != Material.BOW && type != Material.CROSSBOW || left < 1 || !Season3.has(player, "quickload")) {
            this.loads.remove(player.getUniqueId());
            return;
        }

        Load load = this.loads.get(player.getUniqueId());
        boolean same = load != null && load.type == type && load.hand == player.getActiveItemHand() && left <= load.left + 1;
        double extra = (same ? load.fraction : 0.0) + 1.0 / (1.0 - CombatExtensions.frac("quickload.reduction")) - 1.0;
        int skip = Math.min(left - 1, (int)extra);
        if (skip > 0) {
            player.setActiveItemRemainingTime(left - skip);
        }

        this.loads.put(player.getUniqueId(), new Load(type, player.getActiveItemHand(), left - skip, extra - skip));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void ricochet(PlayerInteractEvent event) {
        RicochetTnt.interact(event);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        this.loads.remove(event.getPlayer().getUniqueId());
    }
}
