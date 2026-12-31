package dev.howluma.spreecore;

import java.util.Set;
import java.util.TreeMap;

final class Season25 {
    static boolean perkClaimed(TreeMap<?, ?> var0, Object var1) {
        return Integer.valueOf(0).equals(var1) || var0.containsKey(var1);
    }

    static int minChoice(SeasonProgress.State var0, String var1, String var2) {
        if (Set.of("M", "I", "T", "V").contains(var2)) {
            if ("m0".equals(var1) && !var0.majors.containsKey(0) && (var2.equals("M") || var2.equals(var0.kinds.get(0)))) {
                return 0;
            }

            if ("rm0".equals(var1) && var0.majors.containsKey(0) && var0.reforge.contains(0) && var2.equals(var0.reforgeKind)) {
                return 0;
            }
        }

        return 1;
    }

    static SeasonProgress.State migrate(SeasonProgress.State var0) {
        Season24.migrate(var0);
        var0.perks.remove(0);
        var0.offers.remove("p0");
        var0.offers.remove("rp0");
        if ("P".equals(var0.reforgeKind) && var0.reforge.remove(0) && var0.reforge.isEmpty()) {
            var0.reforgeKind = "";
        }

        return var0;
    }

    static boolean reforgeCanWait(SeasonProgress.State var0, int level) {
        // Empty slots stay open to claim while the reroll waits for a higher Spree. DeathPenalty can empty any slot.
        return var0.reforge.isEmpty()
            || !var0.majors.containsKey(0) && var0.reforge.first() > 0
            || var0.reforge.first() > level && var0.pending(level) > 0;
    }

    static int minAdmin(boolean var0) {
        return var0 ? 1 : 0;
    }

    static String nextMajorLabel(int var0, SeasonProgress.State var1) {
        return !var1.majors.containsKey(0) ? "0" : (var0 == 15 ? "Maximum" : String.valueOf((var0 / 3 + 1) * 3));
    }
}
