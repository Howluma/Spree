package dev.howluma.spreecore;

import java.util.Set;

/** Upgrades replaced in 3.61. Their owners get that choice back instead of a different upgrade they did not pick. */
final class Season61 {
    static final Set<String> REPLACED = Set.of("adrenaline", "chainbreaker", "portable_cache");

    private Season61() {
    }

    static SeasonProgress.State migrate(SeasonProgress.State state) {
        for (var entry : new java.util.ArrayList<>(state.majors.entrySet())) {
            if (REPLACED.contains(entry.getValue())) {
                state.majors.remove(entry.getKey());
                state.kinds.remove(entry.getKey());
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
