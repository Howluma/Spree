package dev.howluma.spreecore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import org.bukkit.plugin.java.JavaPlugin;

/** Upgrades removed in 3.105 or later and not brought back since. Their owners get those selections back and choose something else. */
final class Season105 {
    static final Set<String> REMOVED = Set.of(
        "insight", "efficiency", "preservation", "endurance", "swiftness", "reach", "explosive_power", "alchemy", "scale",
        "consumption", "capacity", "impact", "fieldcraft",
        "heavy_impact", "unrestrained", "spear_mastery",
        "turtle_master", "living_fortress", "vanguard", "toxicologist", "shulker_crafter", "heavy_draw",
        "expanded_reserves", "ballistic_demolition", "ancient_edge", "ambrosia", "eternal_arsenal", "overload", "potency",
        // 3.110: everyone can use Riptide.
        "tidewalker"
    );

    private Season105() {
    }

    static SeasonProgress.State migrate(SeasonProgress.State state) {
        // Some Perks came back as Infusions in 3.106. Copies saved as Perks before that are gone too.
        state.perks.values().removeIf(id -> SeasonProgress.OPTIONS.containsKey(id) ? !SeasonProgress.OPTIONS.get(id).kind().equals("P") : REMOVED.contains(id));
        for (int slot : List.copyOf(state.majors.keySet())) {
            if (REMOVED.contains(state.majors.get(slot))) {
                state.majors.remove(slot);
                state.kinds.remove(slot);
            }
        }

        // Some Privileges from before 3.105 are Infusions or Talents now.
        state.kinds.replaceAll((slot, kind) -> {
            SeasonProgress.Option option = SeasonProgress.OPTIONS.get(state.majors.get(slot));
            return option == null ? kind : option.kind();
        });
        // Until 3.106 a player first chose between Infusion, Talent and Privilege. Those selections start over with any major.
        for (int slot : List.copyOf(state.kinds.keySet())) {
            if (!state.majors.containsKey(slot)) {
                state.kinds.remove(slot);
                state.offers.remove("m" + slot);
            }
        }

        if (Set.of("I", "T", "V", "?").contains(state.reforgeKind)) {
            state.reforgeKind = SeasonProgress.MAJOR;
            state.offers.keySet().removeIf(key -> key.startsWith("rm"));
        }

        rename(state.cooldowns, "lunge", "lancer");
        state.cooldowns.remove("riptide");
        state.inherited.removeAll(REMOVED);
        state.cooldowns.keySet().removeAll(REMOVED);
        state.offers.replaceAll((key, ids) -> ids.stream().filter(id -> !REMOVED.contains(id)).toList());
        state.offers.values().removeIf(List::isEmpty);
        dropEmptyRerolls(state);
        return state;
    }

    /** A Fate Sigil reroll of a slot that is empty now is a normal selection. */
    static void dropEmptyRerolls(SeasonProgress.State state) {
        boolean perks = state.reforgeKind.equals("P");
        if (state.reforge.removeIf(slot -> !(perks ? state.perks : state.majors).containsKey(slot)) && state.reforge.isEmpty()) {
            state.reforgeKind = "";
        }
    }

    private static <T> void rename(Map<String, T> values, String from, String to) {
        T value = values.remove(from);
        if (value != null) {
            values.put(to, value);
        }
    }

    /** Moves balance settings that 3.105 stores elsewhere, so numbers changed in the menu stay. */
    static void migrateBalance() {
        Path file = SeasonTalentBalance.file();
        if (file == null || !Files.exists(file) || !(Season3.plugin instanceof JavaPlugin plugin)) {
            return;
        }

        try {
            Properties saved = new Properties();
            try (InputStream in = Files.newInputStream(file)) {
                saved.load(in);
            }

            Map<String, Double> old = takeOld(saved);
            if (!old.isEmpty()) {
                Files.copy(file, file.resolveSibling("season3-talent-balance.pre-3.105.properties"), StandardCopyOption.REPLACE_EXISTING);
                try (OutputStream out = Files.newOutputStream(file)) {
                    saved.store(out, "SpreeCore talent balance (percent, hearts, seconds and blocks as shown in menu)");
                }

                old.forEach((id, value) -> {
                    if (id.endsWith(".cooldown")) {
                        SeasonProgress.COOLDOWNS.put(id.substring(0, id.indexOf('.')), (int)Math.max(1, Math.min(3600, Math.round(value))));
                    } else {
                        plugin.getConfig().set(id.equals("spear_mastery.cap") ? SpearCap.CAP : SpearArmorWear.WEAR, value);
                    }
                });
                SeasonProgress.persistSettings();
                plugin.saveConfig();
                plugin.getLogger().info("3.105: these saved balance values moved: " + old);
            }
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            plugin.getLogger().warning("Could not move the saved balance to 3.105: " + error.getMessage());
        }
    }

    /** Takes the settings that moved out of the saved balance. The TNT falloff only gets a new name. */
    static Map<String, Double> takeOld(Properties saved) {
        Object falloff = saved.remove("unrestrained.falloff");
        if (falloff != null) {
            saved.putIfAbsent("tnt_user.falloff", falloff);
        }

        saved.remove("tidewalker.cooldown");
        Map<String, Double> old = new TreeMap<>();
        for (String id : List.of("lancer.cooldown", "shield_bash.cooldown", "gust_chain.cooldown", "spear_mastery.cap", "spear_mastery.wear")) {
            if (saved.remove(id) instanceof String value) {
                try {
                    double number = Double.parseDouble(value);
                    if (Double.isFinite(number) && number > 0.0) {
                        old.put(id, number);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }

        return old;
    }

    static void migrateSettings() {
        SeasonProgress.DISABLED.removeAll(REMOVED);
        SeasonProgress.WEIGHTS.keySet().removeAll(REMOVED);
        SeasonProgress.COOLDOWNS.keySet().removeAll(REMOVED);
    }
}
