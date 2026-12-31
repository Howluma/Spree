package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

final class SeasonAdmin {
    static boolean allowed(Object var0) {
        return Season3.yes(Season3.maybe(var0, "hasPermission", "spree.admin"));
    }

    static String label(SeasonProgress.Option var0) {
        return var0.id()
            + " | "
            + var0.name()
            + (var0.ready() ? (SeasonProgress.enabled(var0) ? "" : " [disabled]") : " [pending]");
    }

    static Object target(String var0) {
        try {
            return Season3.stat("org.bukkit.Bukkit", "getPlayer", UUID.fromString(var0));
        } catch (IllegalArgumentException var2) {
            return Season3.stat("org.bukkit.Bukkit", "getPlayerExact", var0);
        }
    }

    static void update(Object var0) {
        Season3.saveNow(var0);
        Season3.refresh(var0);
        Season3.call(Season3.streaks(), "update", var0);
        SpreeAchievements.edited(var0);
    }

    static void help(Object var0) {
        Season3.msg(var0, "/spreeadmin catalog [P|I|T|V] | inspect <player> | editor <player>");
        Season3.msg(var0, "/spreeadmin perk <player> <1-15> <id|clear>");
        Season3.msg(var0, "/spreeadmin major <player> <0|3|6|9|12|15> <id|clear>");
        Season3.msg(var0, "/spreeadmin remove <player> <id>");
        Season3.msg(var0, "/spreeadmin enable <id> <true|false> | weight <id> <1-100> | cooldown <id> <seconds>");
        Season3.msg(var0, "/spreeadmin rotation [status|next|restart]: see the upgrade cycle, start the next one, or start again with the first");
    }

    static boolean command(Object var0, String var1, String[] var2) {
        if (!var1.equals("spreeadmin") || var2.length == 0) {
            return false;
        }

        if (!allowed(var0)) {
            Season3.msg(var0, "Permission denied.");
            return true;
        }

        try {
            String var3 = Season24.adminAction(var2[0].toLowerCase(Locale.ROOT));
            if (!Set.of(
                    "catalog",
                    "enable",
                    "weight",
                    "cooldown",
                    "inspect",
                    "editor",
                    "perk",
                    "major",
                    "inherit",
                    "remove",
                    "rebirthcount",
                    "rotation"
                )
                .contains(var3)) {
                return false;
            }

            if (var3.equals("rotation")) {
                String action = var2.length == 2 ? var2[1].toLowerCase(Locale.ROOT) : "status";
                if (var2.length > 2 || !Set.of("status", "next", "restart").contains(action)) {
                    throw new IllegalArgumentException("Use /spreeadmin rotation [status|next|restart].");
                }

                if (action.equals("next") && UpgradePool.running()) {
                    UpgradePool.advance();
                } else if (action.equals("restart") && UpgradePool.running()) {
                    UpgradePool.restart();
                }

                for (String line : UpgradePool.status()) {
                    Season3.msg(var0, line);
                }
                return true;
            }

            if (var3.equals("catalog")) {
                String var17 = var2.length == 2 ? var2[1].toUpperCase(Locale.ROOT) : "";
                if (var2.length <= 2 && (var17.isEmpty() || List.of("P", "I", "T", "V").contains(var17))) {
                    if (Season3.player(var0)) {
                        catalog(var0, var17, 0);
                        return true;
                    }

                    if (var17.isEmpty()) {
                        Season3.msg(var0, "Choose a catalog: P (perks), I (infusions), T (talents), V (privileges).");
                        return true;
                    }

                    for (SeasonProgress.Option var22 : SeasonProgress.OPTIONS.values()) {
                        if (var22.kind().equals(var17)) {
                            Season3.msg(var0, label(var22));
                        }
                    }

                    return true;
                }

                throw new IllegalArgumentException("Use /spreeadmin catalog [P|I|T|V].");
            }

            if (Set.of("enable", "weight", "cooldown").contains(var3)) {
                if (var2.length != 3) {
                    throw new IllegalArgumentException("Specify upgrade ID and value.");
                }

                SeasonProgress.Option var16 = optionById(var2[1]);
                String var18 = var2[2];
                if (var3.equals("enable")) {
                    if (!Set.of("true", "false").contains(var18)) {
                        throw new IllegalArgumentException("Use true or false.");
                    }

                    if (!var16.ready() && Boolean.parseBoolean(var18)) {
                        throw new IllegalArgumentException("This mechanic is not ready for testing.");
                    }

                    if (Boolean.parseBoolean(var18)) {
                        SeasonProgress.DISABLED.remove(var16.id());
                    } else {
                        SeasonProgress.DISABLED.add(var16.id());
                    }
                } else {
                    int var20 = Integer.parseInt(var18);
                    if (var3.equals("weight")) {
                        if (var20 < 1 || var20 > 100) {
                            throw new IllegalArgumentException("Weight 1-100.");
                        }

                        SeasonProgress.WEIGHTS.put(var16.id(), var20);
                    } else {
                        if (!var16.kind().equals("T") || var20 < 1 || var20 > 3600) {
                            throw new IllegalArgumentException("Talent cooldown 1-3600 seconds.");
                        }

                        SeasonProgress.COOLDOWNS.put(var16.id(), var20);
                    }
                }

                SeasonProgress.persistSettings();

                for (Object var23 : Season3.online()) {
                    Season3.refresh(var23);
                }

                Season3.msg(var0, "Updated " + var16.name() + ".");
                return true;
            }

            if (var2.length < 2) {
                help(var0);
                return true;
            }

            Object var4 = target(var2[1]);
            if (var4 == null) {
                throw new IllegalArgumentException("Player must be online.");
            }

            SeasonProgress.State var5 = Season3.state(var4);
            int var6 = Season3.levelOf(var4);
            switch (var3) {
                case "inspect":
                    Season3.msg(var0, Season24.inspect(var6, var5.rebirth, var5.pending(var6)));
                    Season3.msg(var0, "Perks: " + var5.perks);
                    Season3.msg(var0, "Majors: " + var5.majors);
                    if (!var5.parked.isEmpty()) {
                        Season3.msg(var0, "Waiting for their cycle: " + var5.parked);
                    }

                    Season24.ignoreMsg(var0, "Inherited: " + var5.inherited);
                    Season3.msg(var0, "Active major upgrades: " + var5.active(var6));
                    Season3.msg(var0, "TNT access: " + (Season3.canUseTnt(var4) ? "Allowed" : Season3.tntDenial(var4)));
                    break;
                case "editor":
                    if (!Season3.player(var0)) {
                        throw new IllegalArgumentException("Use commands from console.");
                    }

                    editor(var0, var4, 0);
                    break;
                case "perk":
                case "major":
                    if (var2.length != 4) {
                        throw new IllegalArgumentException("Specify milestone and upgrade ID or clear.");
                    }

                    int var26 = Integer.parseInt(var2[2]);
                    boolean var10 = var3.equals("perk");
                    if (var26 >= Season25.minAdmin(var10) && var26 <= 15 && (var10 || var26 % 3 == 0)) {
                        String var11 = var2[3];
                        TreeMap var12 = var10 ? var5.perks : var5.majors;
                        String var13 = (String)var12.get(var26);
                        if (!var10 && var13 != null && !var13.equals(var11) && !var5.removable(var13)) {
                            throw new IllegalArgumentException("Remove dependent specializations first.");
                        }

                        if (var11.equals("clear")) {
                            var12.remove(var26);
                            if (!var10) {
                                var5.kinds.remove(var26);
                                var5.parked.remove(var26);
                            }
                        } else {
                            SeasonProgress.Option var14 = optionById(var11);
                            if (!SeasonProgress.enabled(var14) || var10 != var14.kind().equals("P")) {
                                throw new IllegalArgumentException("Wrong category or disabled option.");
                            }

                            if (!Objects.equals(var13, var11) && !var5.eligible(var14.kind(), 15, var26).contains(var11)) {
                                throw new IllegalArgumentException(
                                    var10 ? "This player already has the most copies." : "Already owned, not in the current pool, missing prerequisite, or not a Privilege at Spree 0."
                                );
                            }

                            var12.put(var26, var11);
                            if (!var10) {
                                var5.kinds.put(var26, var14.kind());
                                var5.parked.remove(var26);
                            }
                        }

                        var5.offers.clear();
                        update(var4);
                        Season3.msg(
                            var0,
                            "Milestone updated."
                                + (
                                    var26 > var6 && !var11.equals("clear")
                                        ? " Saved but inactive until Spree " + var26 + "."
                                        : ""
                                )
                        );
                        break;
                    }

                    throw new IllegalArgumentException("Invalid milestone.");
                case "inherit":
                    if (var2.length != 3) {
                        throw new IllegalArgumentException("Specify upgrade ID.");
                    }

                    SeasonProgress.Option var25 = optionById(var2[2]);
                    if (!var25.kind().equals("P")
                        && SeasonProgress.enabled(var25)
                        && !var5.owned().contains(var25.id())
                        && (var25.prerequisite().isEmpty() || var5.inherited.contains(var25.prerequisite()))) {
                        var5.inherited.add(var25.id());
                        var5.offers.clear();
                        update(var4);
                        Season3.msg(var0, "Inherited " + var25.name());
                        break;
                    }

                    throw new IllegalArgumentException("Invalid inherited upgrade or missing inherited prerequisite.");
                case "remove":
                    if (var2.length != 3) {
                        throw new IllegalArgumentException("Specify upgrade ID.");
                    }

                    String var24 = var2[2];
                    if (!var5.removable(var24)) {
                        throw new IllegalArgumentException("Remove dependent specializations first.");
                    }

                    var5.inherited.remove(var24);
                    var5.majors.values().removeIf(var24::equals);
                    var5.parked.values().removeIf(var24::equals);
                    var5.kinds.keySet().removeIf(slot -> !var5.majors.containsKey(slot) && !var5.parked.containsKey(slot));
                    var5.perks.values().removeIf(var24::equals);
                    var5.offers.clear();
                    update(var4);
                    Season3.msg(var0, "Removed " + var24);
                    break;
                case "rebirthcount":
                    if (var2.length != 3) {
                        throw new IllegalArgumentException("Specify count.");
                    }

                    int var9 = Integer.parseInt(var2[2]);
                    if (var9 < 0) {
                        throw new IllegalArgumentException("Nonnegative count required.");
                    }

                    var5.rebirth = var9;
                    update(var4);
                    Season3.msg(var0, "Rebirth count updated (retained upgrades unchanged).");
                    break;
                default:
                    help(var0);
            }
        } catch (RuntimeException var15) {
            Season3.msg(var0, "Admin: " + var15.getMessage());
        }

        return true;
    }

    static SeasonProgress.Option optionById(String var0) {
        SeasonProgress.Option var1 = SeasonProgress.OPTIONS.get(var0);
        if (var1 == null) {
            throw new IllegalArgumentException("Unknown upgrade: " + var0);
        } else {
            return var1;
        }
    }

    static void editor(Object var0, Object var1, int var2) {
        if (allowed(var0)) {
            if (!Season3.yes(Season3.call(var1, "isOnline"))) {
                Season3.msg(var0, "Player is no longer online.");
                CleanCommands.adminMenu(var0);
            } else {
                SeasonProgress.State var3 = Season3.state(var1);
                int var4 = Season3.levelOf(var1);
                Season3.Menu var5 = Season3.menu(
                    var0, Season3.str(Season3.call(var1, "getName")) + " | Edit Build", 54, "player_editor"
                );

                for (int var6 = 1; var6 <= 15; var6++) {
                    int var7 = var6;
                    String var8 = var3.perks.get(var6);
                    String var9 = "Spree " + var6 + (var6 > var4 ? " | inactive" : "") + " | Click to edit";
                    Season3.slot(
                        var5,
                        Season24.perkSlot(9 + var6 - 1),
                        var8 == null
                            ? Season3.icon("category_p", "§bPerk " + var6, "PAPER", List.of(var9), 1)
                            : Season3.option(var8, var9, 1),
                        () -> editMilestone(var0, var1, var7, true, 0)
                    );
                }

                for (int var10 = 0; var10 <= 15; var10 += 3) {
                    int var11 = var10;
                    String var12 = var3.majors.get(var10);
                    String var13 = "Spree " + var10 + (var10 > var4 ? " | inactive" : "") + " | Click to edit";
                    Season3.slot(
                        var5,
                        36 + var10 / 3 + 1,
                        var12 != null && !"__exhausted__".equals(var12)
                            ? Season3.option(var12, var13, 1)
                            : Season3.icon("claim", "§6Major " + var10, "AMETHYST_SHARD", List.of(var13), 1),
                        () -> editMilestone(var0, var1, var11, false, 0)
                    );
                }

                Season3.btn(
                    var5,
                    47,
                    "profile",
                    "§bSpree " + var4 + " / 15",
                    "NETHER_STAR",
                    Season24.lore3("Rebirth " + var3.rebirth, "Inherited: " + var3.inherited.size(), "Click to change Spree"),
                    () -> editLevel(var0, var1, var4)
                );
                Season24.ignoreButton(
                    var5,
                    49,
                    "build",
                    "§dInherited",
                    "BOOK",
                    List.of("View inherited upgrades", "Use inherit/remove commands to edit"),
                    () -> inherited(var0, var1, 0)
                );
                PlayerDataStore.Profile profile = (PlayerDataStore.Profile)Season3.profile(var1);
                Season3.btn(
                    var5,
                    49,
                    profile.givesNoSpree ? "toggle_off" : "toggle_on",
                    profile.givesNoSpree ? "§cGives no Spree" : "§aGives Spree",
                    profile.givesNoSpree ? "GRAY_DYE" : "LIME_DYE",
                    List.of("§7Kills, deaths and /spree withdraw", "§eClick to change"),
                    () -> {
                        if (allowed(var0)) {
                            CleanCommands.setNoSpree(var0, profile, !profile.givesNoSpree);
                            editor(var0, var1, 0);
                        }
                    }
                );
                Season3.btn(var5, 51, "back", "Back", "ARROW", List.of(), () -> CleanCommands.adminMenu(var0));
                Season3.show(var0, var5);
            }
        }
    }

    static void editLevel(Object var0, Object var1, int var2) {
        if (allowed(var0) && Season3.yes(Season3.call(var1, "isOnline"))) {
            Season3.Menu var3 = Season3.menu(var0, "Spree: " + var2 + " / 15", 27, "edit");
            Season3.btn(
                var3,
                4,
                "profile",
                "§b" + Season3.str(Season3.call(var1, "getName")),
                "NETHER_STAR",
                List.of("Current: " + Season3.levelOf(var1), "Pending: " + var2),
                null
            );
            int[] var4 = new int[]{10, 11, 15, 16};
            int[] var5 = new int[]{-5, -1, 1, 5};

            for (int var6 = 0; var6 < 4; var6++) {
                int var7 = var5[var6];
                int var8 = Math.max(0, Math.min(15, var2 + var7));
                Season3.btn(
                    var3,
                    var4[var6],
                    var7 < 0 ? "minus" : "plus",
                    (var7 < 0 ? "§c" : "§a+") + var7,
                    var7 < 0 ? "RED_DYE" : "LIME_DYE",
                    List.of("New Spree: " + var8),
                    () -> editLevel(var0, var1, var8)
                );
            }

            Season3.btn(var3, 18, "back", "Cancel", "ARROW", List.of(), () -> editor(var0, var1, 0));
            Season3.btn(
                var3,
                22,
                "confirm",
                "§aSet Spree",
                "LIME_DYE",
                List.of("Set to " + var2),
                () -> {
                    if (allowed(var0) && Season3.yes(Season3.call(var1, "isOnline"))) {
                        try {
                            CleanCommands.setLevelCommand(
                                var0, new String[]{"set", Season3.uuid(var1).toString(), String.valueOf(var2)}
                            );
                        } catch (RuntimeException | LinkageError var4x) {
                            Season3.msg(var0, "Set Spree failed: " + var4x.getMessage());
                        }

                        editor(var0, var1, 0);
                    }
                }
            );
            Season3.btn(
                var3,
                26,
                "reload",
                "Reset draft",
                "CLOCK",
                List.of("Return to current Spree"),
                () -> editLevel(var0, var1, Season3.levelOf(var1))
            );
            Season3.show(var0, var3);
        }
    }

    static List<SeasonProgress.Option> milestoneOptions(SeasonProgress.State var0, int var1, boolean var2) {
        ArrayList var3 = new ArrayList();

        for (String var5 : var2 ? List.of("P") : List.of("I", "T", "V")) {
            for (String var7 : var0.eligible(var5, 15, var1)) {
                var3.add(SeasonProgress.OPTIONS.get(var7));
            }
        }

        return var3;
    }

    static void editMilestone(Object var0, Object var1, int var2, boolean var3, int var4) {
        if (allowed(var0) && Season3.yes(Season3.call(var1, "isOnline"))) {
            SeasonProgress.State var5 = Season3.state(var1);
            String var6 = (var3 ? var5.perks : var5.majors).get(var2);
            List var7 = milestoneOptions(var5, var2, var3);
            int var8 = Season3.menuSize(var7.size());
            int var9 = Season3.pageCapacity(var8);
            int var10 = var8 - 9;
            var4 = Math.max(0, Math.min(var4, Math.max(0, (var7.size() - 1) / var9)));
            int var11 = var4;
            Season3.Menu var12 = Season3.menu(
                var0, (var3 ? "Perk " : "Major ") + var2 + (var7.size() > var9 ? " | " + (var4 + 1) : ""), var8
            );

            for (int var13 = var4 * var9; var13 < Math.min(var7.size(), (var4 + 1) * var9); var13++) {
                SeasonProgress.Option var14 = (SeasonProgress.Option)var7.get(var13);
                Season3.slot(
                    var12,
                    var13 - var4 * var9,
                    Season3.option(var14.id(), "Click to assign", 1),
                    () -> {
                        if (allowed(var0)) {
                            command(
                                var0,
                                "spreeadmin",
                                new String[]{
                                    var3 ? "perk" : "major",
                                    Season3.str(Season3.call(var1, "getName")),
                                    String.valueOf(var2),
                                    var14.id()
                                }
                            );
                            editor(var0, var1, 0);
                        }
                    }
                );
            }

            if (var6 != null) {
                Season3.btn(
                    var12,
                    var10 + 2,
                    "confirm",
                    "§cClear selection",
                    "BARRIER",
                    List.of("Remove the upgrade at this milestone"),
                    () -> {
                        command(
                            var0,
                            "spreeadmin",
                            new String[]{
                                var3 ? "perk" : "major",
                                Season3.str(Season3.call(var1, "getName")),
                                String.valueOf(var2),
                                "clear"
                            }
                        );
                        editor(var0, var1, 0);
                    }
                );
            }

            Season3.btn(var12, var10 + 4, "back", "Back", "ARROW", List.of(), () -> editor(var0, var1, 0));
            if (var4 > 0) {
                Season3.btn(
                    var12,
                    var10,
                    "back",
                    "Previous",
                    "ARROW",
                    List.of(),
                    () -> editMilestone(var0, var1, var2, var3, var11 - 1)
                );
            }

            if ((var4 + 1) * var9 < var7.size()) {
                Season3.btn(
                    var12,
                    var10 + 8,
                    "next",
                    "Next",
                    "ARROW",
                    List.of(),
                    () -> editMilestone(var0, var1, var2, var3, var11 + 1)
                );
            }

            Season3.show(var0, var12);
        }
    }

    static void inherited(Object var0, Object var1, int var2) {
        if (allowed(var0) && Season3.yes(Season3.call(var1, "isOnline"))) {
            ArrayList var3 = new ArrayList<>(Season3.state(var1).inherited);
            int var4 = Season3.menuSize(var3.size());
            int var5 = Season3.pageCapacity(var4);
            int var6 = var4 - 9;
            int var7 = Math.max(0, Math.min(var2, Math.max(0, (var3.size() - 1) / var5)));
            Season3.Menu var8 = Season3.menu(var0, "Inherited upgrades", var4);

            for (int var9 = var7 * var5; var9 < Math.min(var3.size(), (var7 + 1) * var5); var9++) {
                Season3.slot(var8, var9 - var7 * var5, Season3.option((String)var3.get(var9), "Inherited", 1), null);
            }

            Season3.btn(var8, var6 + 4, "back", "Back", "ARROW", List.of(), () -> editor(var0, var1, 0));
            if (var7 > 0) {
                Season3.btn(var8, var6, "back", "Previous", "ARROW", List.of(), () -> inherited(var0, var1, var7 - 1));
            }

            if ((var7 + 1) * var5 < var3.size()) {
                Season3.btn(var8, var6 + 8, "next", "Next", "ARROW", List.of(), () -> inherited(var0, var1, var7 + 1));
            }

            Season3.show(var0, var8);
        }
    }

    static void catalog(Object var0, String var1, int var2) {
        if (var1.isEmpty()) {
            SeasonSettings.catalogHome(var0);
        } else {
            SeasonSettings.catalog(var0, var1, var2);
        }
    }
}
