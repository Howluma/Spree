package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Exchanges an upgrade saved at a Spree the player lost with one that is active now.
 *
 * <p>Death leaves the upgrades above the new Spree saved but inactive. A swap trades the two slots, so nothing is gained
 * or lost: the upgrade that goes out sits at the higher Spree and comes back when that Spree is regained.
 */
final class UpgradeSwap {
    private static final Map<UUID, Long> foughtAt = new HashMap<>();

    private UpgradeSwap() {
    }

    static boolean enabled() {
        return Season3.yes(Season3.call(Season3.config(), "getBoolean", "season3.upgrade-swaps.enabled", true));
    }

    /** The slot of a copy of this upgrade that is saved above the current Spree, or -1. */
    static int savedSlot(SeasonProgress.State state, int level, String id) {
        return slots(state, id)
            .entrySet()
            .stream()
            .filter(entry -> entry.getKey() > level && entry.getValue().equals(id))
            .mapToInt(Map.Entry::getKey)
            .findFirst()
            .orElse(-1);
    }

    /** Slots at or below the current Spree that a saved upgrade of this kind could take, one per upgrade. */
    static List<Integer> targets(SeasonProgress.State state, int level, String incoming) {
        Set<String> seen = new java.util.HashSet<>();
        return slots(state, incoming)
            .descendingMap()
            .entrySet()
            .stream()
            .filter(entry -> entry.getKey() <= level)
            .filter(entry -> SeasonProgress.OPTIONS.containsKey(entry.getValue()))
            .filter(entry -> !privilegeOnly(entry.getKey(), incoming))
            .filter(entry -> !entry.getValue().equals(incoming) && seen.add(entry.getValue()))
            .map(Map.Entry::getKey)
            .sorted()
            .toList();
    }

    /** Why these two slots cannot be traded, or an empty string when they can. */
    static String problem(SeasonProgress.State state, int level, String incoming, int from, int to) {
        var slots = slots(state, incoming);
        String outgoing = slots.get(to);
        if (from <= level || to > level || !incoming.equals(slots.get(from)) || outgoing == null || outgoing.equals(incoming)) {
            return "No longer available";
        }

        if (!SeasonProgress.enabled(SeasonProgress.OPTIONS.get(incoming))) {
            return "Disabled on this server";
        }

        if (!UpgradePool.offered(incoming)) {
            return "Resting in this rotation";
        }

        if (privilegeOnly(to, incoming)) {
            return "Only Privileges at 0 Spree";
        }

        if (perk(incoming)) {
            return "";
        }

        Set<String> before = state.active(level);
        trade(state, from, to);
        Set<String> after = state.active(level);
        trade(state, from, to);
        if (!after.contains(incoming)) {
            return "Requires " + name(SeasonProgress.OPTIONS.get(incoming).prerequisite());
        }

        return before.stream()
            .filter(id -> !id.equals(outgoing) && !after.contains(id))
            .findFirst()
            .map(id -> "Needed by " + name(id))
            .orElse("");
    }

    static boolean swap(SeasonProgress.State state, int level, String incoming, int from, int to) {
        if (!problem(state, level, incoming, from, to).isEmpty()) {
            return false;
        }

        if (perk(incoming)) {
            String outgoing = state.perks.put(to, incoming);
            state.perks.put(from, outgoing);
        } else {
            trade(state, from, to);
        }

        return true;
    }

    private static void trade(SeasonProgress.State state, int from, int to) {
        String major = state.majors.get(from);
        state.majors.put(from, state.majors.get(to));
        state.majors.put(to, major);
        String waiting = state.parked.remove(from);
        String other = state.parked.remove(to);
        if (waiting != null) {
            state.parked.put(to, waiting);
        }

        if (other != null) {
            state.parked.put(from, other);
        }

        for (int slot : new int[]{from, to}) {
            state.kinds.put(slot, SeasonProgress.OPTIONS.get(state.majors.get(slot)).kind());
        }
    }

    private static java.util.TreeMap<Integer, String> slots(SeasonProgress.State state, String id) {
        return perk(id) ? state.perks : state.majors;
    }

    /** The upgrade at 0 Spree is always a Privilege. */
    private static boolean privilegeOnly(int slot, String incoming) {
        SeasonProgress.Option option = SeasonProgress.OPTIONS.get(incoming);
        return slot == 0 && option != null && Set.of("I", "T").contains(option.kind());
    }

    private static boolean perk(String id) {
        SeasonProgress.Option option = SeasonProgress.OPTIONS.get(id);
        return option != null && option.kind().equals("P");
    }

    private static String name(String id) {
        SeasonProgress.Option option = SeasonProgress.OPTIONS.get(id);
        return option == null ? id : option.name();
    }

    /** Both players in a fight have to wait before they can swap. */
    static void fought(UUID victim, UUID attacker) {
        long now = System.currentTimeMillis();
        foughtAt.put(victim, now);
        foughtAt.put(attacker, now);
    }

    static long secondsUntilAllowed(UUID player, long now) {
        long wait = 1000L * Season3.integer(Season3.call(Season3.config(), "getInt", "season3.upgrade-swaps.combat-seconds", 10));
        long left = foughtAt.getOrDefault(player, 0L) + wait - now;
        if (left <= 0L) {
            foughtAt.remove(player);
        }

        return Math.max(0L, (left + 999L) / 1000L);
    }

    /** The line on an upgrade in Your Build, or an empty string when it has no copy to swap in. */
    static String buildLine(SeasonProgress.State state, int level, String id) {
        return enabled() && savedSlot(state, level, id) >= 0 && !targets(state, level, id).isEmpty() ? "§eClick to swap in" : "";
    }

    static void open(Object player, String incoming, int page) {
        if (PracticeBuilds.redirect(player)) {
            return;
        }

        SeasonProgress.State state = Season3.state(player);
        int level = Season3.levelOf(player);
        int from = savedSlot(state, level, incoming);
        if (from < 0 || refused(player, state)) {
            Season3.build(player, page);
            return;
        }

        Season3.Menu menu = Season3.menu(player, "Swap in " + name(incoming), 27);
        int index = 0;
        for (int to : targets(state, level, incoming)) {
            String outgoing = slots(state, incoming).get(to);
            String problem = problem(state, level, incoming, from, to);
            Season3.slot(
                menu,
                index++,
                Season3.option(outgoing, problem.isEmpty() ? "Click to swap out | Spree " + to : "Inactive swap: " + problem, 1),
                problem.isEmpty() ? () -> confirm(player, incoming, from, to, page) : null
            );
        }

        Season3.btn(menu, 18, "back", "§7Back", "ARROW", List.of(), () -> Season3.build(player, page));
        Season3.slot(menu, 22, Season3.option(incoming, "Saved at Spree " + from, 1), null);
        Season3.show(player, menu);
    }

    private static boolean refused(Object player, SeasonProgress.State state) {
        long wait = secondsUntilAllowed(Season3.uuid(player), System.currentTimeMillis());
        String reason = !enabled()
            ? "Swapping upgrades is disabled."
            : !state.reforge.isEmpty()
                ? "Finish your Fate Sigil selections first."
                : wait > 0L ? "You are in combat. Swap again in " + wait + "s." : "";
        if (!reason.isEmpty()) {
            Season3.msg(player, reason);
        }

        return !reason.isEmpty();
    }

    private static void confirm(Object player, String incoming, int from, int to, int page) {
        SeasonProgress.State state = Season3.state(player);
        String outgoing = slots(state, incoming).get(to);
        if (!PracticeBuilds.redirect(player)) {
            if (!refused(player, state)) {
                if (swap(state, Season3.levelOf(player), incoming, from, to)) {
                    Season3.saveNow(player);
                    Season3.refresh(player);
                    SpreeAchievements.edited(player);
                    MenuFeedback.claim(player, incoming);
                    Season3.call(Season3.streaks(), "update", player);
                    Season3.msg(player, "Swapped " + name(outgoing) + " for " + name(incoming) + ". " + name(outgoing) + " is saved at Spree " + from + ".");
                } else {
                    Season3.msg(player, "That swap is no longer available.");
                }
            }

            Season3.build(player, page);
        }
    }
}
