package dev.howluma.spreecore;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

/** A player without any armor for over a minute gives no Spree and loses none. The minute keeps players from undressing in a lost fight. */
final class NoArmorProtection implements Listener {
    static final String PATH = "spree.anti-farm.no-armor-seconds";
    private final SpreeCorePlugin plugin;

    private NoArmorProtection(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    static void install(SpreeCorePlugin plugin) {
        NoArmorProtection protection = new NoArmorProtection(plugin);
        Bukkit.getPluginManager().registerEvents(protection, plugin);
        Bukkit.getOnlinePlayers().forEach(protection::check);
    }

    static long seconds(FileConfiguration config) {
        return Math.max(0L, config.getLong(PATH));
    }

    /** Elytra, heads and pumpkins are no armor. */
    static boolean armor(String material) {
        return material.endsWith("_HELMET")
            || material.endsWith("_CHESTPLATE")
            || material.endsWith("_LEGGINGS")
            || material.endsWith("_BOOTS");
    }

    private static boolean unarmored(Player player) {
        for (ItemStack item : player.getInventory().getArmorContents()) {
            if (item != null && armor(item.getType().name())) {
                return false;
            }
        }

        return true;
    }

    static boolean expired(long since, long seconds, long now) {
        return seconds > 0L && since > 0L && now - since > seconds * 1000L;
    }

    /** Whether killing this player gives nothing and costs them nothing. Ask while the player still wears what they died in. */
    static boolean protects(Player victim, PlayerDataStore.Profile profile, long seconds, long now) {
        return unarmored(victim) && expired(profile.unarmoredSince, seconds, now);
    }

    private void check(Player player) {
        PlayerDataStore.Profile profile = this.plugin.data().get(player);
        if (!unarmored(player)) {
            profile.unarmoredSince = 0L;
        } else if (profile.unarmoredSince == 0L) {
            profile.unarmoredSince = System.currentTimeMillis();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void changed(PlayerArmorChangeEvent event) {
        this.check(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        this.check(event.getPlayer());
    }

    /** A new life starts a new minute. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void respawn(PlayerRespawnEvent event) {
        this.plugin.data().get(event.getPlayer()).unarmoredSince = 0L;
        this.check(event.getPlayer());
    }
}
