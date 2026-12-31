package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

/** Players who die twice in a row without a kill lose half of their upgrades and choose again for those slots. */
final class DeathPenalty {
    static final String DEATHS_PATH = "spree.death-penalty.deaths-without-kill";
    static final String NATURAL_PATH = "spree.death-penalty.natural-deaths";
    private static final String EXHAUSTED = SeasonProgress.EXHAUSTED;

    /** The names of the lost upgrades, and how many of their slots can be filled at the current Spree. */
    record Loss(List<String> upgrades, int open) {
    }

    private DeathPenalty() {
    }

    /** Counts the death. True when the player loses upgrades now, and then the count starts over. */
    static boolean died(PlayerDataStore.Profile profile, int limit, boolean naturalCounts, boolean byPlayer) {
        if (limit <= 0) {
            profile.deathsWithoutKill = 0;
            return false;
        }

        if (!byPlayer && !naturalCounts) {
            return false;
        }

        if (++profile.deathsWithoutKill < limit) {
            return false;
        }

        profile.deathsWithoutKill = 0;
        return true;
    }

    static int owned(SeasonProgress.State state) {
        return state.perks.size() + majorSlots(state).size();
    }

    /** Slots with a major upgrade, also when it is out of the cycle and has no replacement yet. */
    private static List<Integer> majorSlots(SeasonProgress.State state) {
        TreeMap<Integer, String> slots = new TreeMap<>(state.parked);
        slots.putAll(state.majors);
        return slots.entrySet().stream().filter(entry -> !EXHAUSTED.equals(entry.getValue())).map(Map.Entry::getKey).toList();
    }

    /** Removes a random half, rounded down. An upgrade goes only after the ones that need it, so none is left useless. */
    static Loss lose(SeasonProgress.State state, int level, RandomGenerator random) {
        Map<String, Integer> lost = new LinkedHashMap<>();
        int open = 0;
        for (int left = owned(state) / 2; left > 0; left--) {
            List<Integer> perks = new ArrayList<>(state.perks.keySet());
            List<Integer> majors = majorSlots(state)
                .stream()
                .filter(slot -> java.util.stream.Stream.of(state.majors.get(slot), state.parked.get(slot)).allMatch(id -> id == null || state.removable(id)))
                .toList();
            int pick = random.nextInt(perks.size() + majors.size());
            boolean perk = pick < perks.size();
            int slot = perk ? perks.get(pick) : majors.get(pick - perks.size());
            for (String id : clear(state, perk, slot)) {
                lost.merge(id, 1, Integer::sum);
            }

            if (slot <= level) {
                open++;
            }
        }

        List<String> names = new ArrayList<>();
        lost.forEach((id, copies) -> {
            SeasonProgress.Option option = SeasonProgress.OPTIONS.get(id);
            names.add((option == null ? id : option.name()) + (copies > 1 ? " x" + copies : ""));
        });
        return new Loss(names, open);
    }

    /** Empties a slot completely, so that it gets a new category and new options. */
    private static List<String> clear(SeasonProgress.State state, boolean perk, int slot) {
        TreeMap<Integer, String> slots = perk ? state.perks : state.majors;
        List<String> ids = new ArrayList<>();
        if (slots.containsKey(slot)) {
            ids.add(slots.remove(slot));
        }

        state.offers.remove((perk ? "p" : "m") + slot);
        if (!perk) {
            state.kinds.remove(slot);
            if (state.parked.containsKey(slot)) {
                ids.add(state.parked.remove(slot));
            }
        }

        // An unfinished Fate Sigil reroll of this slot is replaced by the new selection.
        if (state.reforgeKind.equals("P") == perk && state.reforge.remove(slot)) {
            state.offers.remove((perk ? "rp" : "rm") + slot);
            if (state.reforge.isEmpty()) {
                state.reforgeKind = "";
            }
        }

        return ids;
    }

    static void death(Player player, PlayerDataStore.Profile profile, FileConfiguration config, boolean byPlayer) {
        if (PracticeBuilds.locked()) {
            return;
        }

        int limit = config.getInt(DEATHS_PATH, 2);
        boolean loses = died(profile, limit, config.getBoolean(NATURAL_PATH, true), byPlayer);
        SeasonProgress.State state = Season3.state(player);
        int half = owned(state) / 2;
        if (half == 0) {
            return;
        }

        if (!loses) {
            if (limit > 1 && profile.deathsWithoutKill == limit - 1) {
                Season3.msg(player, "§cIf you die again before you kill a player, you lose half of your upgrades.");
            }

            return;
        }

        Loss loss = lose(state, SeasonProgress.level(profile.streak), ThreadLocalRandom.current());
        Season3.saveNow(player);
        Season3.msg(
            player,
            "§cYou died " + (limit == 1 ? "" : limit + " times in a row ") + "without a kill and lost " + half
                + (half == 1 ? " upgrade: §f" : " upgrades: §f") + String.join("§7, §f", loss.upgrades())
        );
        Season3.msg(
            player,
            loss.open() > 0
                ? "§eOpen /spree to choose from new options." + (loss.open() < half ? " §7" + loss.open() + " now, the rest when you regain Spree." : "")
                : "§eYou can choose from new options when you regain Spree."
        );
    }
}
