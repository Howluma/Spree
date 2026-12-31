package dev.howluma.spreecore;

import java.util.List;
import java.util.Set;

/** A menu to browse every Perk, Infusion, Talent and Privilege. It changes nothing. Opened with /spree upgrades. */
final class UpgradeGuide {
    private static final List<String> KINDS = List.of("P", "I", "T", "V");
    private static final List<String> MATERIALS = List.of("PAPER", "AMETHYST_SHARD", "BLAZE_POWDER", "TRIPWIRE_HOOK");

    private UpgradeGuide() {
    }

    static List<SeasonProgress.Option> options(String kind) {
        return SeasonProgress.OPTIONS.values().stream().filter(option -> option.kind().equals(kind) && SeasonProgress.enabled(option)).toList();
    }

    private static String status(String id, Set<String> active) {
        return active.contains(id) ? "Active in your build" : UpgradePool.offered(id) ? "" : "Inactive in this rotation";
    }

    /** Seven upgrades to a row, one column in from the left. Pages hold five rows. */
    static int slot(int index) {
        return index / 7 * 9 + index % 7 + 1;
    }

    static void home(Object player) {
        Season3.Menu menu = Season3.menu(player, "All Upgrades", 27);
        for (int index = 0; index < KINDS.size(); index++) {
            String kind = KINDS.get(index);
            category(player, menu, 10 + index * 2, kind, "§eClick to see all " + options(kind).size());
        }

        Season3.back(player, menu, 22);
        Season3.show(player, menu);
    }

    private static void category(Object player, Season3.Menu menu, int slot, String kind, String action) {
        Season3.btn(
            menu,
            slot,
            "category_" + kind.toLowerCase(java.util.Locale.ROOT),
            Season3.color(kind) + "§l" + name(kind),
            MATERIALS.get(KINDS.indexOf(kind)),
            List.of("§f" + SeasonUI.categoryDescription(kind), "", action),
            () -> list(player, kind, 0)
        );
    }

    private static String name(String kind) {
        return Season3.kindName(kind) + "s";
    }

    static void list(Object player, String kind, int wanted) {
        List<SeasonProgress.Option> options = options(kind);
        int page = Math.clamp(wanted, 0, Math.max(0, (options.size() - 1) / 35));
        Season3.Menu menu = Season3.menu(player, "All " + name(kind), 54);
        Set<String> active = Season3.state(player).active(Season3.levelOf(player));
        for (int index = page * 35; index < Math.min(options.size(), (page + 1) * 35); index++) {
            String id = options.get(index).id();
            Season3.slot(menu, slot(index - page * 35), Season3.option(id, status(id, active), 1, UpgradePool.line(id)), null);
        }

        // The other categories sit left of the back button.
        int slot = 46;
        for (String other : KINDS) {
            if (!other.equals(kind)) {
                category(player, menu, slot, other, "§eClick to open");
                slot++;
            }
        }

        Season3.btn(menu, 49, "back", "§7Back", "ARROW", List.of(), () -> home(player));
        if (page > 0) {
            Season3.btn(menu, 45, "back", "Previous", "ARROW", List.of(), () -> list(player, kind, page - 1));
        }

        if ((page + 1) * 35 < options.size()) {
            Season3.btn(menu, 53, "next", "Next", "ARROW", List.of(), () -> list(player, kind, page + 1));
        }

        Season3.show(player, menu);
    }
}
