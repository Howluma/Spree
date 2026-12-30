package dev.howluma.spreecore;

import java.util.List;
import java.util.Set;

public final class Season24 {
    static int majorRemainder(int var0, int var1) {
        return var0 % var1;
    }

    static int minChoice(SeasonProgress.State var0, String var1, String var2) {
        return !"P".equals(var2)
                || (!"p0".equals(var1) || var0.perks.containsKey(0))
                    && (!"rp0".equals(var1) || !var0.reforge.contains(0) || !"P".equals(var0.reforgeKind))
            ? 1
            : 0;
    }

    static int minAdmin(boolean var0) {
        return var0 ? 0 : 1;
    }

    static int perkSlot(int var0) {
        return var0 == 8 ? 49 : var0;
    }

    static SeasonProgress.State migrate(SeasonProgress.State var0) {
        var0.rebirth = 0;
        var0.inherited.clear();
        return var0;
    }

    static List<String> filter(List<String> var0) {
        return var0.stream().filter(var0x -> !Set.of("rebirth", "inherit", "rebirthcount").contains(var0x)).toList();
    }

    static List<String> lore4(Object var0, Object var1, Object var2, Object var3) {
        return List.of(var2.toString(), var3.toString());
    }

    static List<String> lore3(Object var0, Object var1, Object var2) {
        return List.of(var2.toString());
    }

    static List<String> playerLore(Object var0, Object var1, Object var2) {
        return List.of(var0.toString(), var2.toString());
    }

    static String inspect(int var0, int var1, int var2) {
        return "Spree " + var0 + " | Pending " + var2;
    }

    static void ignoreMsg(Object var0, String var1) {
    }

    static void ignoreButton(Season3.Menu var0, int var1, String var2, String var3, String var4, List<?> var5, Runnable var6) {
    }

    static String adminAction(String var0) {
        return Set.of("inherit", "rebirthcount", "rebirth").contains(var0) ? "removed" : var0;
    }

    static String playerAction(String var0) {
        return "rebirth".equals(var0) ? "removed" : var0;
    }
}
