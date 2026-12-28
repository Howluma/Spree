package dev.howluma.spreecore;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

public final class PracticeBuilds {
    public static final int API = 2;
    private static Plugin owner;
    private static boolean fixed;
    private static boolean applying;

    private PracticeBuilds() {
    }

    private static void require(Plugin var0) {
        if (var0 != null
            && var0.isEnabled()
            && "SpreePractice".equals(var0.getName())
            && Bukkit.getPluginManager().getPlugin("SpreePractice") == var0
            && Bukkit.isPrimaryThread()) {
            Object var2 = Season3.plugin;
            if (Season3.plugin instanceof SpreeCorePlugin) {
                SpreeCorePlugin var1 = (SpreeCorePlugin)var2;
                if (var1.isEnabled() && Season3.store != null) {
                    return;
                }
            }

            throw new IllegalStateException("SpreeCore progression is unavailable.");
        } else {
            throw new IllegalStateException("Practice progression requires the active SpreePractice plugin.");
        }
    }

    public static void mode(Plugin var0, boolean var1) {
        require(var0);
        owner = var0;
        fixed = var1;
    }

    public static boolean locked() {
        return fixed && owner != null && owner.isEnabled();
    }

    static boolean blocksLevel() {
        return locked() && !applying;
    }

    static boolean redirect(Object var0) {
        if (locked() && var0 instanceof Player var1) {
            var1.performCommand("practicebuild");
            return true;
        } else {
            return false;
        }
    }

    static boolean blockOldClick(Object var0) {
        HumanEntity var3;
        if (locked() && var0 instanceof InventoryClickEvent var1 && (var3 = var1.getWhoClicked()) instanceof Player) {
            Player var2 = (Player)var3;
            if (!Season3.menuMatches(var2, var1.getView())) {
                return false;
            }

            String var4 = var1.getView().getTitle();
            if (!var4.contains("SPREE  ")
                && !var4.contains("Your Build")
                && !var4.contains("Choose a category")
                && !var4.contains(" | Spree ")
                && !var4.contains("Fate Sigil")
                && !var4.contains("Fate |")) {
                return false;
            }

            var1.setCancelled(true);
            Bukkit.getScheduler().runTask(owner, () -> {
                if (var2.isOnline()) {
                    var2.performCommand("practicebuild");
                }
            });
            return true;
        } else {
            return false;
        }
    }

    private static SpreeCorePlugin core() {
        return (SpreeCorePlugin)Season3.plugin;
    }

    private static SeasonProgress.State state(Player var0) {
        return Season3.state(var0);
    }

    public static int level(Plugin var0, Player var1) {
        require(var0);
        return Season3.levelOf(var1);
    }

    public static Map<Integer, String> choices(Plugin var0, Player var1, boolean var2) {
        require(var0);
        return new TreeMap<>(var2 ? state(var1).perks : state(var1).majors);
    }

    public static List<String[]> options(Plugin var0, Player var1, boolean var2, int var3) {
        require(var0);
        SeasonProgress.State var4 = state(var1);
        int var5 = level(var0, var1);
        checkSlot(var2, var3, var5);
        String var10000 = (var2 ? var4.perks : var4.majors).get(var3);
        ArrayList var6 = new ArrayList();

        for (SeasonProgress.Option var7 : SeasonProgress.OPTIONS.values()) {
            if (eligible(var4, var7, var2, var3, var5, locked())) {
                var6.add(new String[]{var7.id(), var7.kind(), var7.name(), var7.material(), var7.text()});
            }
        }

        return var6;
    }

    public static String[] describe(Plugin var0, String var1) {
        require(var0);
        SeasonProgress.Option var2 = SeasonProgress.OPTIONS.get(var1);
        return !SeasonProgress.enabled(var2)
            ? null
            : new String[]{var2.id(), var2.kind(), var2.name(), var2.material(), var2.text()};
    }

    public static boolean menuPacked(Plugin var0, Player var1) {
        require(var0);
        return SeasonUI.packed(var1);
    }

    public static ItemStack menuItem(Plugin var0, Player var1, String var2, String var3) {
        require(var0);
        ItemStack var4 = (ItemStack)Season3.option(var2, var3, 1);
        if (!SeasonUI.packed(var1)) {
            ItemMeta var5 = var4.getItemMeta();
            if (var5 != null) {
                var5.setItemModel(null);
                var4.setItemMeta(var5);
            }
        }

        return var4;
    }

    public static String menuTitle(Plugin var0, Player var1, String var2, int var3, List<String> var4) {
        require(var0);
        boolean var5 = SeasonUI.packed(var1) && core().getConfig().getBoolean("season3.custom-menu-backgrounds", true);
        boolean var6 = var4.size() == 3;
        return SeasonUI.title((var5 && var6 ? SeasonUI.choiceLabels(var4) : "") + var2, var3, var6 ? "roll" : "", var5);
    }

    private static String prefix(boolean var0, int var1) {
        return "practice:" + (var0 ? "p" : "m") + ":" + var1 + ":";
    }

    private static String key(boolean var0, int var1, String var2) {
        return prefix(var0, var1) + var2;
    }

    private static void checkKind(boolean var0, int var1, String var2) {
        if (var0 ? var2.equals("P") : Set.of("I", "T", "V").contains(var2)) {
            if (locked() && !var0 && !category(var1).equals(var2)) {
                throw new IllegalArgumentException("That category is fixed in six-spree build mode.");
            }
        } else {
            throw new IllegalArgumentException("Choose the correct ability category.");
        }
    }

    private static void checkChange(SeasonProgress.State var0, boolean var1, int var2, int var3) {
        checkSlot(var1, var2, var3);
        if (locked() && var3 != 6) {
            throw new IllegalArgumentException("Wait for your forced build to initialize.");
        }

        String var4 = (var1 ? var0.perks : var0.majors).get(var2);
        if (locked() && var4 != null && SeasonProgress.enabled(SeasonProgress.OPTIONS.get(var4))) {
            throw new IllegalArgumentException("This slot is already locked for the session.");
        }
    }

    public static String offeredKind(Plugin var0, Player var1, boolean var2, int var3) {
        require(var0);
        checkSlot(var2, var3, level(var0, var1));
        if (var2) {
            return "P";
        }

        if (locked()) {
            return category(var3);
        }

        for (String var4 : List.of("I", "T", "V")) {
            if (!state(var1).offers.getOrDefault(key(false, var3, var4), List.of()).isEmpty()) {
                return var4;
            }
        }

        return "";
    }

    public static List<String[]> roll(Plugin var0, Player var1, boolean var2, int var3, String var4, boolean var5) {
        require(var0);
        SeasonProgress.State var6 = state(var1);
        int var7 = level(var0, var1);
        checkChange(var6, var2, var3, var7);
        checkKind(var2, var3, var4);
        if (locked() && var5) {
            throw new IllegalArgumentException("Rerolling is disabled in forced build mode.");
        }

        String var8 = offeredKind(var0, var1, var2, var3);
        if (!var8.isBlank() && !var8.equals(var4)) {
            throw new IllegalArgumentException("Choose from your existing " + var8 + " category roll first.");
        }

        String var9 = key(var2, var3, var4);
        List var10 = var6.offers.getOrDefault(var9, List.of());
        List<String> var11 = rolled(var6, var2, var3, var7, var4, var5, locked());
        if (!var10.equals(var11)) {
            if (var11.isEmpty()) {
                var6.offers.remove(var9);
            } else {
                var6.offers.put(var9, List.copyOf(var11));
            }

            Season3.save();
        }

        return var11.stream().map(var1x -> describe(var0, var1x)).toList();
    }

    private static List<String> candidates(
        SeasonProgress.State var0, boolean var1, int var2, int var3, String var4, boolean var5
    ) {
        String var6 = (var1 ? var0.perks : var0.majors).get(var2);
        ArrayList var7 = new ArrayList();

        for (SeasonProgress.Option var8 : SeasonProgress.OPTIONS.values()) {
            if (var4.equals(var8.kind()) && !var8.id().equals(var6) && eligible(var0, var8, var1, var2, var3, var5)) {
                var7.add(var8.id());
            }
        }

        return var7;
    }

    private static List<String> rolled(
        SeasonProgress.State var0, boolean var1, int var2, int var3, String var4, boolean var5, boolean var6
    ) {
        List var7 = candidates(var0, var1, var2, var3, var4, var6);
        List<String> var8 = var0.offers.getOrDefault(key(var1, var2, var4), List.of());
        ArrayList var9 = new ArrayList();
        if (!var5) {
            for (String var10 : var8) {
                if (var9.size() < 3 && var7.remove(var10)) {
                    var9.add(var10);
                }
            }
        }

        while (var9.size() < 3 && !var7.isEmpty()) {
            int var13 = var7.stream()
                .mapToInt(var0x -> Math.max(1, Math.min(100, SeasonProgress.WEIGHTS.getOrDefault(var0x, 1))))
                .sum();
            int var14 = ThreadLocalRandom.current().nextInt(var13);
            int var12 = 0;

            while (
                var12 < var7.size() - 1
                    && (var14 -= Math.max(1, Math.min(100, SeasonProgress.WEIGHTS.getOrDefault(var7.get(var12), 1)))) >= 0
            ) {
                var12++;
            }

            var9.add((String)var7.remove(var12));
        }

        return var9;
    }

    public static int randomize(Plugin var0, Player var1, int var2) {
        require(var0);
        boolean var3 = locked();
        int var4 = level(var0, var1);
        if (var3 && var4 != 6) {
            throw new IllegalArgumentException("Wait for your forced build to initialize.");
        }

        if (var2 >= 0 && var2 <= 15) {
            int var5 = var3 ? 6 : Math.min(var2, var4);
            SeasonProgress.State var6 = state(var1);
            SeasonProgress.State var7 = new SeasonProgress.State();
            var7.cooldowns.putAll(var6.cooldowns);
            if (var3) {
                var7.perks.putAll(var6.perks);
                var7.majors.putAll(var6.majors);
                var7.kinds.putAll(var6.kinds);
                var7.offers.putAll(var6.offers);
            }

            int var8 = 0;

            for (int var9 = 0; var9 <= var5; var9++) {
                if (var9 > 0 && fillRandom(var7, true, var9, var5, "P", var3)) {
                    var8++;
                }

                if (var9 % 3 == 0) {
                    String var10 = var3 ? category(var9) : randomCategory(var7, var9, var5);
                    if (fillRandom(var7, false, var9, var5, var10, var3)) {
                        var8++;
                    }
                }
            }

            if (var8 == 0) {
                return 0;
            }

            if (var3 && !completeSix(var7)) {
                throw new IllegalArgumentException("Forced build cannot be completed with the current enabled abilities.");
            }

            Season3.store.states.put(var1.getUniqueId(), var7);
            saveRefresh(var1);
            MenuFeedback.batch(var1, var6, var7);
            return var8;
        } else {
            throw new IllegalArgumentException("Invalid maximum spree.");
        }
    }

    private static String randomCategory(SeasonProgress.State var0, int var1, int var2) {
        List var3 = List.of("I", "T", "V")
            .stream()
            .filter(var3x -> !candidates(var0, false, var1, var2, var3x, false).isEmpty())
            .toList();
        if (var3.isEmpty()) {
            throw new IllegalArgumentException(
                "No eligible major upgrades at Spree " + var1 + ". Ask an admin to check enabled abilities."
            );
        } else {
            return (String)var3.get(ThreadLocalRandom.current().nextInt(var3.size()));
        }
    }

    private static boolean fillRandom(SeasonProgress.State var0, boolean var1, int var2, int var3, String var4, boolean var5) {
        TreeMap var6 = var1 ? var0.perks : var0.majors;
        SeasonProgress.Option var7 = SeasonProgress.OPTIONS.get(var6.get(var2));
        if (var5 && SeasonProgress.enabled(var7) && var4.equals(var7.kind())) {
            return false;
        }

        var6.remove(var2);
        if (!var1) {
            var0.kinds.remove(var2);
        }

        List var8 = rolled(var0, var1, var2, var3, var4, false, var5);
        if (var8.isEmpty()) {
            throw new IllegalArgumentException(
                "No eligible " + var4 + " upgrades at Spree " + var2 + ". Ask an admin to check enabled abilities."
            );
        }

        String var9 = (String)var8.get(ThreadLocalRandom.current().nextInt(var8.size()));
        var6.put(var2, var9);
        if (!var1) {
            var0.kinds.put(var2, var4);
        }

        var0.offers.keySet().removeIf(var2x -> var2x.startsWith(prefix(var1, var2)) || !var2x.startsWith("practice:"));
        return true;
    }

    public static void chooseFree(Plugin var0, Player var1, boolean var2, int var3, String var4) {
        require(var0);
        if (locked()) {
            throw new IllegalArgumentException("Unrestricted builds are disabled in forced build mode.");
        }

        applyChoice(var0, var1, var2, var3, var4, true);
    }

    static String category(int var0) {
        return switch (var0) {
            case 0 -> "I";
            default -> "";
            case 3 -> "T";
            case 6 -> "V";
        };
    }

    static void checkSlot(boolean var0, int var1, int var2) {
        if (var0 ? var1 < 1 || var1 > var2 : var1 < 0 || var1 > var2 || var1 % 3 != 0) {
            throw new IllegalArgumentException("That milestone is not unlocked.");
        }
    }

    static boolean eligible(
        SeasonProgress.State var0, SeasonProgress.Option var1, boolean var2, int var3, int var4, boolean var5
    ) {
        if (SeasonProgress.enabled(var1) && var2 == var1.kind().equals("P")) {
            if (var2 || !var5 || category(var3).equals(var1.kind()) && var1.prerequisite().isEmpty()) {
                if (var2) {
                    return true;
                } else {
                    String var6 = var0.majors.get(var3);
                    if (var1.id().equals(var6)) {
                        return var1.prerequisite().isEmpty() || var0.active(Math.min(var4, var3)).contains(var1.prerequisite());
                    } else {
                        return var6 != null && !var0.removable(var6)
                            ? false
                            : var0.eligible(var1.kind(), var4, var3).contains(var1.id());
                    }
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    static boolean completeSix(SeasonProgress.State var0) {
        if (var0.perks.size() == 6 && var0.majors.size() == 3 && var0.inherited.isEmpty()) {
            for (int var1 = 1; var1 <= 6; var1++) {
                SeasonProgress.Option var2 = SeasonProgress.OPTIONS.get(var0.perks.get(var1));
                if (!SeasonProgress.enabled(var2) || !var2.kind().equals("P")) {
                    return false;
                }
            }

            int[] var4;
            int var3 = (var4 = new int[]{0, 3, 6}).length;

            for (int var7 = 0; var7 < var3; var7++) {
                int var6 = var4[var7];
                SeasonProgress.Option var5 = SeasonProgress.OPTIONS.get(var0.majors.get(var6));
                if (!SeasonProgress.enabled(var5)
                    || !category(var6).equals(var5.kind())
                    || !var5.prerequisite().isEmpty()
                    || !category(var6).equals(var0.kinds.get(var6))) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    public static boolean complete(Plugin var0, Player var1) {
        require(var0);
        return level(var0, var1) == 6 && completeSix(state(var1));
    }

    public static void choose(Plugin var0, Player var1, boolean var2, int var3, String var4) {
        require(var0);
        SeasonProgress.State var5 = state(var1);
        int var6 = level(var0, var1);
        checkChange(var5, var2, var3, var6);
        SeasonProgress.Option var7 = SeasonProgress.OPTIONS.get(var4);
        if (!SeasonProgress.enabled(var7)) {
            throw new IllegalArgumentException("That choice is unavailable.");
        }

        checkKind(var2, var3, var7.kind());
        if (!var5.offers.getOrDefault(key(var2, var3, var7.kind()), List.of()).contains(var4)) {
            throw new IllegalArgumentException("Select one of your three rolled choices.");
        }

        applyChoice(var0, var1, var2, var3, var4, false);
    }

    private static void applyChoice(Plugin var0, Player var1, boolean var2, int var3, String var4, boolean var5) {
        int var6 = level(var0, var1);
        SeasonProgress.State var7 = state(var1);
        checkChange(var7, var2, var3, var6);
        TreeMap var8 = var2 ? var7.perks : var7.majors;
        String var9 = (String)var8.get(var3);
        if (!var2 && var9 != null && !Objects.equals(var9, var4) && !var7.removable(var9)) {
            throw new IllegalArgumentException("Remove dependent upgrades first (or clear your build).");
        }

        if (var5 && "clear".equals(var4)) {
            var8.remove(var3);
            if (!var2) {
                var7.kinds.remove(var3);
            }
        } else {
            SeasonProgress.Option var10 = SeasonProgress.OPTIONS.get(var4);
            if (!eligible(var7, var10, var2, var3, var6, locked())) {
                throw new IllegalArgumentException("Upgrade unavailable or prerequisites missing.");
            }

            var8.put(var3, var4);
            if (!var2) {
                var7.kinds.put(var3, var10.kind());
            }
        }

        var7.offers.keySet().removeIf(var2x -> var2x.startsWith(prefix(var2, var3)) || !var2x.startsWith("practice:"));
        var7.reforge.clear();
        var7.reforgeKind = "";
        var7.resetPending = -1;
        saveRefresh(var1);
        MenuFeedback.practiceClaim(var1, var4, var9);
    }

    private static void clear(SeasonProgress.State var0) {
        var0.perks.clear();
        var0.majors.clear();
        var0.kinds.clear();
        var0.inherited.clear();
        var0.offers.clear();
        var0.reforge.clear();
        var0.reforgeKind = "";
        var0.resetPending = -1;
        var0.rebirth = 0;
        var0.reserve = 0.0;
    }

    public static void reset(Plugin var0, Player var1) {
        require(var0);
        if (locked()) {
            throw new IllegalArgumentException("Clearing is disabled in forced build mode.");
        }

        clear(state(var1));
        saveRefresh(var1);
    }

    public static void beginSix(Plugin var0, Player var1) {
        require(var0);
        if (!locked()) {
            throw new IllegalStateException("Build mode is off.");
        }

        clear(state(var1));
        set(var1, 6);
        saveRefresh(var1);
    }

    public static void setLevel(Plugin var0, Player var1, int var2) {
        require(var0);
        if (var2 < 0 || var2 > 15) {
            throw new IllegalArgumentException("Spree must be 0-15.");
        }

        if (locked() && var2 != 6) {
            throw new IllegalStateException("Spree is fixed at 6 in build mode.");
        }

        set(var1, var2);
        saveRefresh(var1);
    }

    private static void set(Player var0, int var1) {
        applying = true;

        try {
            core().streaks().adminOverrideStreak(var0.getUniqueId(), var1);
        } finally {
            applying = false;
        }
    }

    private static void saveRefresh(Player var0) {
        Season3.saveNow(var0);
        if (!var0.isDead()) {
            core().streaks().update(var0);
        }

        core().streaks().tabName(var0);
    }

    public static String capture(Plugin var0, Player var1) throws IOException {
        require(var0);
        Properties var2 = new Properties();
        state(var1).write(var2, "");
        var2.setProperty("practice-level", Integer.toString(level(var0, var1)));
        ByteArrayOutputStream var3 = new ByteArrayOutputStream();
        var2.store(var3, null);
        return Base64.getEncoder().encodeToString(var3.toByteArray());
    }

    public static void restore(Plugin var0, Player var1, String var2) throws IOException {
        require(var0);
        Properties var3 = new Properties();
        var3.load(new ByteArrayInputStream(Base64.getDecoder().decode(var2)));
        int var4 = SeasonProgress.level(Integer.parseInt(var3.getProperty("practice-level")));
        SeasonProgress.State var5 = SeasonProgress.State.read(var3, "");
        state(var1).cooldowns.forEach((var1x, var2x) -> var5.cooldowns.merge(var1x, var2x, Math::max));
        Season3.store.states.put(var1.getUniqueId(), var5);
        set(var1, var4);
        saveRefresh(var1);
    }
}
