package dev.howluma.spreecore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Changes that saved data needs for the 3.77 balance. */
final class Season77 {
    /** Perks replaced in 3.77 and 3.78. Their owners get those selections back. */
    static final Set<String> REPLACED = Set.of("featherweight", "springstep", "deflection", "marksman");
    private static final String DONE = "migrations.balance-377";
    /** Settings that 3.77 gives a new value. A value saved in the menu would hide it. */
    private static final Set<String> CHANGED = Set.of(
        "combo_breaker.damage",
        "combo_breaker.hits",
        "emergency_rations.threshold",
        "emergency_rations.speed",
        "cart_breach.stun",
        "demolitionist.cap",
        "ballistic_demolition.cap",
        "vital_exchange.hunger",
        "vital_exchange.saturation",
        "executioner.percent",
        "executioner.threshold",
        "recovery.percent",
        "scale.percent",
        "consumption.percent",
        "capacity.items"
    );
    /** Damage bonuses that only go up. A higher saved value stays. */
    private static final Set<String> RAISED = Set.of("momentum.damage", "riposte.damage", "crosswind.damage");

    private Season77() {
    }

    static SeasonProgress.State migrate(SeasonProgress.State state) {
        state.perks.values().removeIf(REPLACED::contains);
        state.inherited.removeAll(REPLACED);
        state.offers.replaceAll((key, ids) -> ids.stream().filter(id -> !REPLACED.contains(id)).toList());
        state.offers.values().removeIf(List::isEmpty);
        return state;
    }

    static void migrateSettings() {
        SeasonProgress.DISABLED.removeAll(REPLACED);
        SeasonProgress.WEIGHTS.keySet().removeAll(REPLACED);
    }

    /** Copies above a perk's limit do nothing, so their owners get those selections back. */
    static boolean trim(SeasonProgress.State state) {
        boolean changed = false;
        for (String perk : new TreeSet<>(state.perks.values())) {
            int left = AbilityBalance.maxCopies(perk);
            for (Map.Entry<Integer, String> entry : new ArrayList<>(state.perks.entrySet())) {
                if (perk.equals(entry.getValue()) && --left < 0) {
                    state.perks.remove(entry.getKey());
                    changed = true;
                }
            }
        }

        if (changed) {
            Season105.dropEmptyRerolls(state);
        }

        return changed;
    }

    static void trimCopies() {
        boolean changed = false;
        for (SeasonProgress.State state : Season3.store.states.values()) {
            changed |= trim(state);
        }

        if (changed) {
            Season3.save();
        }
    }

    /** Removes saved values that would hide the new balance. Runs once and keeps a copy of the old file. */
    static void migrateBalance() {
        Path file = SeasonTalentBalance.file();
        if (!(Season3.plugin instanceof JavaPlugin plugin) || file == null || plugin.getConfig().getBoolean(DONE, false)) {
            return;
        }

        FileConfiguration config = plugin.getConfig();
        try {
            if (Files.exists(file)) {
                Properties saved = new Properties();
                try (InputStream in = Files.newInputStream(file)) {
                    saved.load(in);
                }

                Map<String, String> removed = removeOld(saved);
                if (!removed.isEmpty()) {
                    Files.copy(file, file.resolveSibling("season3-talent-balance.pre-3.77.properties"), StandardCopyOption.REPLACE_EXISTING);
                    try (OutputStream out = Files.newOutputStream(file)) {
                        saved.store(out, "SpreeCore talent balance (percent, hearts, seconds and blocks as shown in menu)");
                    }

                    plugin.getLogger().info("3.77 balance: these saved values were replaced by the new defaults: " + removed);
                }
            }

            if (SeasonProgress.COOLDOWNS.remove("cart_breach") != null) {
                SeasonProgress.persistSettings();
            }

            config.set(DONE, true);
            plugin.saveConfig();
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            Logger.getLogger("SpreeCore").warning("Could not update the saved balance to 3.77: " + error.getMessage());
        }
    }

    static Map<String, String> removeOld(Properties saved) {
        Map<String, String> removed = new HashMap<>();
        for (String id : saved.stringPropertyNames()) {
            String value = saved.getProperty(id);
            if (CHANGED.contains(id) || RAISED.contains(id) && below(value, SeasonTalentBalance.defaultValue(id))) {
                removed.put(id, value);
                saved.remove(id);
            }
        }

        return removed;
    }

    private static boolean below(String value, double limit) {
        try {
            return Double.parseDouble(value) < limit;
        } catch (NumberFormatException error) {
            return true;
        }
    }
}
