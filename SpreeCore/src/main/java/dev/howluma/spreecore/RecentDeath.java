package dev.howluma.spreecore;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;

/** A player who died recently gives no Spree, except to players they damaged since. The tab list marks them. */
final class RecentDeath implements Listener {
    static final String PATH = "spree.anti-farm.recent-death-minutes";
    static final String SYMBOL_PATH = "display.streak-indicators.recent-death-symbol";
    static final String SYMBOL = "☠";
    private final SpreeCorePlugin plugin;

    private RecentDeath(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    static void install(SpreeCorePlugin plugin) {
        Bukkit.getPluginManager().registerEvents(new RecentDeath(plugin), plugin);
    }

    static long minutes(FileConfiguration config) {
        return Math.max(0L, config.getLong(PATH));
    }

    static boolean active(PlayerDataStore.Profile profile, long minutes, long now) {
        return profile.lastDeath > 0L && now - profile.lastDeath < minutes * 60000L;
    }

    /** Whether this kill gives nothing. Ask before {@link #died}, which starts the time again. */
    static boolean protects(PlayerDataStore.Profile victim, PlayerDataStore.Profile killer, long minutes, long now) {
        return active(victim, minutes, now) && !victim.damagedSinceDeath.contains(killer.id);
    }

    static void died(PlayerDataStore.Profile victim, long now) {
        victim.lastDeath = now;
        victim.damagedSinceDeath.clear();
    }

    static void damaged(SpreeCorePlugin plugin, Player attacker, Player target) {
        // What a dead player left behind, such as an arrow in the air, belongs to the life that ended.
        if (attacker == null || attacker.equals(target) || attacker.isDead()) {
            return;
        }

        PlayerDataStore.Profile profile = plugin.data().get(attacker);
        if (active(profile, minutes(plugin.getConfig()), System.currentTimeMillis())
            && profile.damagedSinceDeath.add(target.getUniqueId())) {
            plugin.data().dirty();
        }
    }

    @SuppressWarnings("deprecation")
    private static double beforeAbsorption(EntityDamageEvent event) {
        // The absorption part is negative. Damage that only costs absorption hearts counts too.
        return event.getFinalDamage() - event.getDamage(DamageModifier.ABSORPTION);
    }

    /** Thorns does not count, or hitting a protected player would be enough to lift the protection. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player target && event.getCause() != DamageCause.THORNS && beforeAbsorption(event) > 0.0) {
            damaged(this.plugin, this.plugin.combat().creditedPlayer(event), target);
        }
    }
}
