package dev.howluma.spreecore;

import java.util.Map;
import org.bukkit.configuration.file.FileConfiguration;

/** Moves saved legendary unlock levels from the old 3, 5 and 7 Spree to 5, 10 and 15. Runs once. */
final class LegendaryUnlocks {
    private static final String DONE = "legendary.unlocks-370-migrated";
    private static final Map<Integer, Integer> LEVELS = Map.of(3, 5, 5, 10, 7, 15);
    private static final Map<String, Integer> OLD = Map.ofEntries(
        Map.entry("active-unlock-killstreak", 3),
        Map.entry("weapons.tundra.freeze-unlock", 3),
        Map.entry("weapons.tundra.shatterpoint-unlock", 5),
        Map.entry("weapons.tundra.glacial-rift-unlock", 7),
        Map.entry("weapons.butcherer.blood-rush-unlock", 3),
        Map.entry("weapons.butcherer.bloodthirst-unlock", 5),
        Map.entry("weapons.butcherer.crimson-cleave-unlock", 7),
        Map.entry("weapons.stormbreaker.thunderclap-unlock", 3),
        Map.entry("weapons.stormbreaker.stormbrand-unlock", 5),
        Map.entry("weapons.stormbreaker.tempest-unlock", 7),
        Map.entry("weapons.aquafier.riptide-unlock", 3),
        Map.entry("weapons.aquafier.slipstream-unlock", 5),
        Map.entry("weapons.aquafier.maelstrom-unlock", 7),
        Map.entry("weapons.bloodsbane.life-drain-unlock", 3),
        Map.entry("weapons.bloodsbane.crimson-thread-unlock", 3),
        Map.entry("weapons.bloodsbane.relentless-unlock", 5),
        Map.entry("weapons.bloodsbane.bloodstorm-unlock", 7)
    );

    private LegendaryUnlocks() {
    }

    static boolean migrate(FileConfiguration config) {
        if (config.getBoolean(DONE, false)) {
            return false;
        }

        OLD.forEach((name, old) -> {
            String path = "legendary." + name;
            // Only values that were never customised move.
            if (config.isSet(path) && config.getInt(path) == old) {
                config.set(path, LEVELS.get(old));
            }
        });
        config.set(DONE, true);
        return true;
    }
}
