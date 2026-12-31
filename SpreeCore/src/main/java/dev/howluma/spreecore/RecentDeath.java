package dev.howluma.spreecore;

import org.bukkit.configuration.file.FileConfiguration;

/** A player who died recently gives no Spree to anyone. The tab list marks them. */
final class RecentDeath {
    static final String PATH = "spree.anti-farm.recent-death-minutes";
    static final String SYMBOL_PATH = "display.streak-indicators.recent-death-symbol";
    static final String SYMBOL = "☠";

    private RecentDeath() {
    }

    static long minutes(FileConfiguration config) {
        return Math.max(0L, config.getLong(PATH));
    }

    static boolean active(PlayerDataStore.Profile profile, long minutes, long now) {
        return profile.lastDeath > 0L && now - profile.lastDeath < minutes * 60000L;
    }
}
