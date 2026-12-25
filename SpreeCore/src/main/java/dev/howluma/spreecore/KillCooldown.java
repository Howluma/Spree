package dev.howluma.spreecore;

import org.bukkit.configuration.file.FileConfiguration;

/** Moves the saved wait before the same player gives Spree again from 5 to 30 minutes. Runs once. */
final class KillCooldown {
    static final String PATH = "spree.anti-farm.same-victim-cooldown-seconds";
    static final long SECONDS = 1800L;
    private static final long OLD = 300L;
    private static final String DONE = "spree.kill-cooldown-375-migrated";

    private KillCooldown() {
    }

    static boolean migrate(FileConfiguration config) {
        if (config.getBoolean(DONE, false)) {
            return false;
        }

        // Only the old default moves. A customised value stays.
        if (config.getLong(PATH, OLD) == OLD) {
            config.set(PATH, SECONDS);
        }
        config.set(DONE, true);
        return true;
    }
}
