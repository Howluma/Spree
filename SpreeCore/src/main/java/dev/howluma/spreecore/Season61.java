package dev.howluma.spreecore;

import java.util.Set;

/** Upgrades replaced since 3.61. Their owners get that choice back instead of a different upgrade they did not pick. */
final class Season61 {
    static final Set<String> REPLACED = Set.of("concussion", "adrenaline", "chainbreaker", "portable_cache", "silkstride");

    private Season61() {
    }

    static SeasonProgress.State migrate(SeasonProgress.State state) {
        // Copies the levels, not the entries: a TreeMap reuses entries on removal, so a kept entry can change its level.
        for (int level : java.util.List.copyOf(state.majors.keySet())) {
            if (REPLACED.contains(state.majors.get(level))) {
                state.majors.remove(level);
                state.kinds.remove(level);
            }
        }

        state.inherited.removeAll(REPLACED);
        state.cooldowns.keySet().removeAll(REPLACED);
        state.offers.replaceAll((key, ids) -> ids.stream().filter(id -> !REPLACED.contains(id)).toList());
        state.offers.values().removeIf(java.util.List::isEmpty);
        return state;
    }

    static void migrateSettings() {
        SeasonProgress.DISABLED.removeAll(REPLACED);
        SeasonProgress.WEIGHTS.keySet().removeAll(REPLACED);
        SeasonProgress.COOLDOWNS.keySet().removeAll(REPLACED);
    }
}
