package dev.howluma.spreecore;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Vanilla armor loses a quarter of the hit's damage as durability, so a fast spear charge wears it quickly. A spear hit
 * wears each armor piece by a fixed amount instead (Spear Mastery setting "Armor wear per spear hit"), for jabs and charges.
 */
final class SpearArmorWear implements Listener {
    static final String WEAR = "combat.spear.armor-wear-per-hit";
    /** The spear hit a player took this tick, and the armor pieces it has already worn. */
    private record Hit(int tick, Set<Material> worn) {
    }

    private final Map<UUID, Hit> hits = new HashMap<>();

    /**
     * Wear left when a hit of {@code original} points, of which {@code damage} got past Unbreaking, is limited to
     * {@code limit} points. It draws from the original points, so Unbreaking keeps its normal chance per point.
     */
    static int limited(int original, int damage, int limit, RandomGenerator random) {
        int points = Math.max(original, damage);
        if (points <= limit) {
            return damage;
        }

        int left = damage;
        int kept = 0;
        for (int i = 0; i < limit; i++) {
            if (random.nextInt(points - i) < left) {
                left--;
                kept++;
            }
        }

        return kept;
    }

    /** Runs before the armor wears. Any other damage in the same tick ends the spear hit. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void hit(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (event.getDamageSource().getDamageType() == DamageType.SPEAR) {
                this.hits.put(player.getUniqueId(), new Hit(Bukkit.getCurrentTick(), EnumSet.noneOf(Material.class)));
            } else {
                this.hits.remove(player.getUniqueId());
            }
        }
    }

    /** Lowest priority, so Attrition applies to the limited wear. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void wear(PlayerItemDamageEvent event) {
        Hit hit = this.hits.get(event.getPlayer().getUniqueId());
        // Only the first wear of each piece is the hit itself. Thorns wears the piece again afterwards.
        if (hit != null
            && hit.tick() == Bukkit.getCurrentTick()
            && SeasonMechanics.armor(event.getItem())
            && hit.worn().add(event.getItem().getType())) {
            int limit = Math.max(1, ((org.bukkit.configuration.file.FileConfiguration)Season3.config()).getInt(WEAR, 1));
            int damage = limited(event.getOriginalDamage(), event.getDamage(), limit, ThreadLocalRandom.current());
            if (damage <= 0) {
                event.setCancelled(true);
            } else {
                event.setDamage(damage);
            }
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        this.hits.remove(event.getPlayer().getUniqueId());
    }
}
