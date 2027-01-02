package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.IntStream;

public final class CleanCommands {
    static final List<String> PLAYER = Season24.filter(List.of("build", "claim", "rebirth", "top", "upgrades", "withdraw", "hud", "particles"));
    static final Set<String> ADMIN_ALIASES = Set.of("craftedstorage", "set", "freeze", "give", "nospree");
    static final List<String> ADMIN = Season24.filter(
        List.of(
            "settings",
            "set",
            "inspect",
            "editor",
            "catalog",
            "perk",
            "major",
            "inherit",
            "remove",
            "rebirthcount",
            "enable",
            "weight",
            "cooldown",
            "give",
            "nospree",
            "freeze",
            "reload",
            "locator",
            "bloodsbane",
            "craftedstorage",
            "rotation"
        )
    );
    static final String USAGE = "/spree [build|claim|rebirth|top|withdraw [amount|all]|hud|particles]";

    static int bounded(String var0, int var1, int var2) {
        int var3 = Integer.parseInt(var0);
        if (var3 >= var1 && var3 <= var2) {
            return var3;
        } else {
            throw new IllegalArgumentException("Expected " + var1 + "-" + var2 + ".");
        }
    }

    static void require(boolean var0, String var1) {
        if (!var0) {
            throw new IllegalArgumentException(var1);
        }
    }

    static boolean permitted(Object var0, String var1) {
        return Season3.yes(Season3.maybe(var0, "hasPermission", var1));
    }

    public static boolean command(Object var0, Object var1, Object var2, String[] var3) {
        if (MannequinRewards.command(var1, var2, var3)) {
            return true;
        }

        String var4 = Season3.str(Season3.call(var2, "getName")).toLowerCase(Locale.ROOT);
        String var5 = var3.length == 0 ? "" : var3[0].toLowerCase(Locale.ROOT);

        try {
            if (var4.equals("spree") && ADMIN_ALIASES.contains(var5)) {
                var4 = "spreeadmin";
            }

            if (var4.equals("legendary")) {
                Season3.call(var0, "legendaryCommand", var1, var3);
                return true;
            }

            if (var4.equals("spree")) {
                if (var5.equals("top") && var3.length == 1) {
                    int var16 = 0;

                    for (Object var20 : (Collection)Season3.call(Season3.data(), "leaders", 10)) {
                        Season3.msg(
                            var1,
                            ++var16
                                + ". "
                                + Season3.str(Season3.field(var20, "name"))
                                + " | "
                                + SeasonProgress.level(Season3.integer(Season3.field(var20, "streak")))
                                + " Spree"
                        );
                    }

                    if (var16 == 0) {
                        Season3.msg(var1, "No players yet.");
                    }

                    return true;
                } else {
                    if (!Season3.player(var1)) {
                        Season3.msg(var1, "Use /spree top from console.");
                        return true;
                    }

                    if (var5.equals("withdraw")) {
                        Season3.call(var0, "withdraw", var1, var3);
                        return true;
                    }

                    if (var3.length > 1) {
                        Season3.msg(var1, "/spree [build|claim|upgrades|top|withdraw [amount|all]|hud|particles]");
                        return true;
                    }

                    switch (var5) {
                        case "":
                            Season3.open(var1);
                            break;
                        case "build":
                            Season3.build(var1, 0);
                            break;
                        case "upgrades":
                            UpgradeGuide.home(var1);
                            break;
                        case "claim":
                            Season3.claim(var1);
                            break;
                        case "rebirth":
                            Season3.rebirth(var1, new LinkedHashSet<>());
                            break;
                        case "hud":
                            Object var19 = Season3.profile(var1);
                            boolean var21 = !Season3.yes(Season3.field(var19, "hideHud"));
                            Season3.put(var19, "hideHud", var21);
                            Season3.call(Season3.data(), "dirty");
                            Season3.call(Season3.data(), "save");
                            Season3.msg(var1, "Spree HUD " + (var21 ? "hidden" : "shown") + ".");
                            break;
                        default:
                            Season3.msg(var1, "/spree [build|claim|upgrades|top|withdraw [amount|all]|hud|particles]");
                    }

                    return true;
                }
            } else {
                if (!var4.equals("spreeadmin")) {
                    return false;
                }

                if (!permitted(var1, "spree.admin")) {
                    Season3.msg(var1, "Permission denied.");
                    return true;
                }

                switch (var5) {
                    case "":
                        if (Season3.player(var1)) {
                            adminMenu(var1);
                        } else {
                            help(var1);
                        }

                        return true;
                    case "help":
                        help(var1);
                        return true;
                    case "settings":
                        if (Season3.player(var1)) {
                            SeasonSettings.home(var1);
                        } else {
                            Season3.msg(var1, "Open /spreeadmin settings in game.");
                        }

                        return true;
                    case "set":
                        setLevelCommand(var1, var3);
                        break;
                    case "give":
                        require(
                            var3.length >= 3 && var3.length <= 4,
                            "/spree give <player> <spree|crafted_spree|fate_sigil> [amount]"
                        );
                        Object var8 = SeasonAdmin.target(var3[1]);
                        require(var8 != null, "Player must be online.");
                        int var9 = var3.length == 4 ? bounded(var3[3], 1, 64) : 1;
                        switch (GiveAliases20.canonical(var3[2].toLowerCase(Locale.ROOT))) {
                            case "spree":
                                Season3.call(Season3.streaks(), "giveSpreeItem", var8, var9);
                                break;
                            case "sigil":
                                Season3.call(Season3.call(Season3.plugin, "fate"), "give", var8, var9);
                                break;
                            case "crafted":
                                Object var12 = Season3.newObj(
                                    "dev.howluma.spreecore.CraftedSpree",
                                    new Class[]{Season3.type("dev.howluma.spreecore.SpreeCorePlugin")},
                                    Season3.plugin
                                );

                                for (int var13 = 0; var13 < var9; var13++) {
                                    SeasonMechanics.giveOrDrop(var8, Season3.call(var12, "create", 1));
                                }
                                break;
                            default:
                                throw new IllegalArgumentException("Item must be spree, crafted_spree or fate_sigil.");
                        }

                        Season3.msg(
                            var1, "Gave " + var9 + " " + var3[2] + " to " + Season3.str(Season3.call(var8, "getName")) + "."
                        );
                        break;
                    case "nospree":
                        noSpreeCommand(var1, var3);
                        break;
                    case "freeze":
                        freezeCommand(var1, var3);
                        break;
                    case "reload":
                        require(var3.length == 1, "/spreeadmin reload");
                        Season3.call(Season3.plugin, "reloadSpreeConfiguration");
                        Season3.msg(var1, "Configuration reloaded.");
                        break;
                    case "locator":
                    case "bloodsbane":
                        require(var3.length == 2 && Set.of("on", "off").contains(var3[1]), "/spreeadmin " + var5 + " <on|off>");
                        Season3.call(
                            Season3.call(Season3.plugin, "events"),
                            var5.equals("locator") ? "setLocator" : "setBloodsBane",
                            var3[1].equals("on")
                        );
                        Season3.msg(var1, var5 + ": " + var3[1]);
                        break;
                    case "craftedstorage":
                        craftedStorage(var1, var3);
                        break;
                    default:
                        if (!SeasonAdmin.command(var1, "spreeadmin", var3)) {
                            help(var1);
                        }
                }

                return true;
            }
        } catch (RuntimeException | LinkageError var14) {
            Season3.msg(
                var1, "Command failed: " + (var14.getMessage() == null ? var14.getClass().getSimpleName() : var14.getMessage())
            );
            return true;
        }
    }

    static Object findProfile(String var0) {
        for (Object var2 : Season3.online()) {
            if (Season3.str(Season3.call(var2, "getName")).equalsIgnoreCase(var0)
                || Season3.uuid(var2).toString().equalsIgnoreCase(var0)) {
                return Season3.profile(var2);
            }
        }

        for (Object var4 : (Collection)Season3.call(Season3.data(), "all")) {
            if (Season3.str(Season3.field(var4, "name")).equalsIgnoreCase(var0)
                || Season3.str(Season3.field(var4, "id")).equalsIgnoreCase(var0)) {
                return var4;
            }
        }

        return null;
    }

    static void applyLevel(Object var0, int var1) {
        Season3.call(Season3.streaks(), "adminOverrideStreak", Season3.field(var0, "id"), var1);
        require(Season3.integer(Season3.field(var0, "streak")) == var1, "Spree could not be set; check the server log.");
    }

    static void setLevelCommand(Object var0, String[] var1) {
        require(permitted(var0, "spree.admin"), "Permission denied.");
        require(
            var1.length == 3 || var1.length == 2 && Season3.player(var0),
            "/spree set <player|all> <0-15> (or /spree set <0-15> for yourself)"
        );
        int var2 = bounded(var1[var1.length - 1], 0, 15);
        String var3 = var1.length == 2 ? Season3.str(Season3.call(var0, "getName")) : var1[1];
        if (var3.equalsIgnoreCase("all") && var1.length == 3) {
            LinkedHashMap var8 = new LinkedHashMap();

            for (Object var6 : (Collection)Season3.call(Season3.data(), "all")) {
                var8.put((UUID)Season3.field(var6, "id"), var6);
            }

            for (Object var11 : Season3.online()) {
                Object var7 = Season3.profile(var11);
                var8.put(Season3.uuid(var11), var7);
            }

            for (Object var12 : var8.values()) {
                applyLevel(var12, var2);
            }

            Season3.call(Season3.data(), "dirty");
            Season3.call(Season3.data(), "save");
            Season3.msg(var0, "Set " + var8.size() + " players to " + var2 + " Spree.");
        } else {
            Object var4 = (var1.length == 2 || var3.equalsIgnoreCase("@s")) && Season3.player(var0)
                ? Season3.profile(var0)
                : findProfile(var3);
            require(var4 != null, "Unknown player.");
            applyLevel(var4, var2);
            Season3.call(Season3.data(), "dirty");
            Season3.call(Season3.data(), "save");
            Season3.msg(var0, "Set " + Season3.str(Season3.field(var4, "name")) + " to " + var2 + " Spree.");
        }
    }

    static boolean frozen() {
        return Season3.yes(Season3.call(Season3.call(Season3.plugin, "events"), "freezeActive"));
    }

    public static boolean blockFrozenItem(Object var0) {
        if (!frozen()) {
            return false;
        }

        Season3.msg(var0, "Spree is frozen. Your item was kept.");
        return true;
    }

    static void freezeCommand(Object var0, String[] var1) {
        require(permitted(var0, "spree.admin"), "Permission denied.");
        require(var1.length <= 2, "/spree freeze [on|off|status|15m]");
        Object var2 = Season3.call(Season3.plugin, "events");
        String var3 = var1.length == 1 ? "status" : var1[1].toLowerCase(Locale.ROOT);
        switch (var3) {
            case "off":
                Season3.call(var2, "stopFreeze");
            case "status":
                break;
            case "on":
                Season3.call(var2, "startFreeze", Long.MAX_VALUE);
                break;
            default:
                long var6 = StreakFreezeMath.parseSeconds(var3);
                require(var6 > 0L, "Invalid duration. Use on, off, 15m, 90s, 2h or status.");
                Season3.call(var2, "startFreeze", var6);
        }

        Season3.msg(
            var0,
            Season3.yes(Season3.call(var2, "freezeActive"))
                ? "Spree frozen: " + Season3.str(Season3.call(var2, "freezeRemainingText"))
                : "Spree freeze is off."
        );
    }

    /** Players on this list never give Spree: not when killed, not by dying and not with /spree withdraw. */
    static void noSpreeCommand(Object sender, String[] args) {
        require(permitted(sender, "spree.admin"), "Permission denied.");
        String choice = args.length == 3 ? args[2].toLowerCase(Locale.ROOT) : "on";
        require(
            args.length == 1 || (args.length == 2 || args.length == 3) && Set.of("on", "off").contains(choice),
            "/spreeadmin nospree [<player> [on|off]]"
        );
        PlayerDataStore data = ((SpreeCorePlugin)Season3.plugin).data();
        if (args.length == 1) {
            List<String> names = data.all().stream().filter(profile -> profile.givesNoSpree).map(profile -> profile.name).toList();
            Season3.msg(sender, names.isEmpty() ? "Every player can give Spree." : "Give no Spree: " + String.join(", ", filtered(names, "")));
            return;
        }

        PlayerDataStore.Profile profile = (PlayerDataStore.Profile)findProfile(args[1]);
        require(profile != null, "Unknown player. They must have joined once.");
        setNoSpree(sender, profile, choice.equals("on"));
    }

    static void setNoSpree(Object sender, PlayerDataStore.Profile profile, boolean blocked) {
        PlayerDataStore data = ((SpreeCorePlugin)Season3.plugin).data();
        profile.givesNoSpree = blocked;
        data.dirty();
        data.save();
        Season3.msg(sender, profile.name + (blocked ? " no longer gives Spree." : " can give Spree again."));
    }

    /** With no argument this switches between the two rules. */
    static void craftedStorage(Object sender, String[] args) {
        require(
            args.length == 1 || args.length == 2 && Set.of("any", "ender", "status").contains(args[1].toLowerCase(Locale.ROOT)),
            "/spree craftedstorage [any|ender|status]"
        );
        SpreeCorePlugin plugin = (SpreeCorePlugin)Season3.plugin;
        boolean before = SpreeStorage243.anywhere(plugin);
        String choice = args.length == 1 ? (before ? "ender" : "any") : args[1].toLowerCase(Locale.ROOT);
        boolean anywhere = choice.equals("status") ? before : choice.equals("any");
        if (anywhere != before) {
            plugin.getConfig().set(SpreeStorage243.ANYWHERE, anywhere);
            plugin.saveConfig();
            SpreeItemText.changed(plugin);
        }

        Season3.msg(
            sender,
            anywhere
                ? "Crafted Spree can be stored in any container."
                : "Crafted Spree can only be stored in ender chests and inventories."
        );
    }

    static void help(Object var0) {
        Season3.msg(var0, "/spreeadmin settings | In-game configuration");
        Season3.msg(var0, "/spreeadmin set <player|all> <0-15> | inspect <player> | editor <player>");
        Season3.msg(
            var0, "/spree give <player> <spree|crafted_spree|fate_sigil> [amount] | freeze [on|off|duration|status] | reload"
        );
        Season3.msg(var0, "/spree craftedstorage [any|ender|status] | Where Crafted Spree can be stored");
        Season3.msg(var0, "/spreeadmin nospree [<player> [on|off]] | Players who never give Spree");
        SeasonAdmin.help(var0);
        Season3.msg(var0, "/spreeadmin locator|bloodsbane <on|off>");
        MannequinRewards.help(var0);
    }

    static List<String> filtered(Collection<String> var0, String var1) {
        return var0.stream()
            .filter(var1x -> var1x.toLowerCase(Locale.ROOT).startsWith(var1.toLowerCase(Locale.ROOT)))
            .distinct()
            .sorted()
            .toList();
    }

    static List<String> playerNames() {
        return Season3.online().stream().map(var0 -> Season3.str(Season3.call(var0, "getName"))).toList();
    }

    public static List<String> complete(Object var0, Object var1, String[] var2) {
        String var3 = Season3.str(Season3.call(var1, "getName"));
        String var4 = var2.length == 0 ? "" : var2[var2.length - 1];
        String var5 = var2.length == 0 ? "" : var2[0].toLowerCase(Locale.ROOT);
        List var6 = List.of();
        if (var3.equals("spree") && ADMIN_ALIASES.contains(var5) && var2.length > 1) {
            var3 = "spreeadmin";
        }

        if (var3.equals("spree")) {
            if (var2.length <= 1) {
                ArrayList var7 = new ArrayList<>(Season3.player(var0) ? PLAYER : List.of("top"));
                if (permitted(var0, "spree.admin")) {
                    var7.addAll(ADMIN_ALIASES);
                }

                var6 = var7;
            } else if (var2.length == 2 && var5.equals("withdraw")) {
                var6 = List.of("1", "3", "5", "all");
            }
        } else if (var3.equals("spreeadmin") && permitted(var0, "spree.admin")) {
            if (var2.length <= 1) {
                var6 = ADMIN;
            } else if (var2.length == 2) {
                if (var5.equals("set")) {
                    ArrayList var8 = new ArrayList<>(playerNames());
                    var8.add("all");
                    if (Season3.player(var0)) {
                        var8.addAll(List.of("@s", "0", "3", "6", "9", "12", "15"));
                    }

                    var6 = var8;
                } else if (Set.of("inspect", "editor", "perk", "major", "inherit", "remove", "rebirthcount", "give", "nospree")
                    .contains(var5)) {
                    var6 = playerNames();
                } else if (Set.of("enable", "weight", "cooldown").contains(var5)) {
                    var6 = SeasonProgress.OPTIONS
                        .values()
                        .stream()
                        .filter(var1x -> !var5.equals("cooldown") || var1x.kind().equals("T"))
                        .map(SeasonProgress.Option::id)
                        .toList();
                } else if (var5.equals("catalog")) {
                    var6 = List.of("P", SeasonProgress.MAJOR);
                } else if (var5.equals("freeze")) {
                    var6 = List.of("on", "15m", "30m", "1h", "off", "status");
                } else if (Set.of("locator", "bloodsbane").contains(var5)) {
                    var6 = List.of("on", "off");
                } else if (var5.equals("rotation")) {
                    var6 = List.of("status", "next", "restart");
                } else if (var5.equals("craftedstorage")) {
                    var6 = List.of("any", "ender", "status");
                }
            } else if (var2.length == 3) {
                if (var5.equals("set")) {
                    var6 = List.of("0", "3", "6", "9", "12", "15");
                } else if (var5.equals("nospree")) {
                    var6 = List.of("on", "off");
                } else if (var5.equals("give")) {
                    var6 = List.of("spree", "crafted", "sigil", "crafted_spree", "fate_sigil");
                } else if (var5.equals("major")) {
                    var6 = List.of("3", "6", "9", "12", "15");
                } else if (var5.equals("perk")) {
                    var6 = IntStream.rangeClosed(0, 15).mapToObj(Integer::toString).toList();
                } else if (var5.equals("enable")) {
                    var6 = List.of("true", "false");
                } else if (Set.of("inherit", "remove").contains(var5)) {
                    var6 = SeasonProgress.OPTIONS
                        .values()
                        .stream()
                        .filter(var1x -> var5.equals("remove") || !var1x.kind().equals("P"))
                        .map(SeasonProgress.Option::id)
                        .toList();
                }
            } else if (var2.length == 4 && Set.of("perk", "major").contains(var5)) {
                ArrayList var9 = new ArrayList<>(
                    SeasonProgress.OPTIONS
                        .values()
                        .stream()
                        .filter(var1x -> var1x.kind().equals("P") == var5.equals("perk"))
                        .map(SeasonProgress.Option::id)
                        .toList()
                );
                var9.add("clear");
                var6 = var9;
            }
        } else if (var3.equals("legendary") && var2.length <= 1) {
            var6 = permitted(var0, "spree.admin")
                ? List.of("list", "status", "refresh", "admin", "hide", "show", "give")
                : List.of("list", "status", "refresh");
        }

        return MannequinRewards.complete(filtered(var6, var4), var0, var1, var2);
    }

    public static void cartStartup(Object var0) {
        Object var1 = Season3.stat("org.bukkit.Bukkit", "getPluginManager");
        if (Season3.yes(Season3.maybe(var1, "isPluginEnabled", "CartDebuffer"))) {
            ((Logger)Season3.call(var0, "getLogger"))
                .warning("Remove standalone CartDebuffer to avoid duplicate explosion handling.");
        }
    }

    public static void adminMenu(Object var0) {
        if (permitted(var0, "spree.admin")) {
            Season3.Menu var1 = Season3.menu(var0, "Spree Admin", 27, "admin");
            Season3.btn(
                var1,
                10,
                "players",
                "§b§lPlayers",
                "PLAYER_HEAD",
                List.of("Edit Spree and player builds"),
                () -> adminPlayers(var0, 0)
            );
            Season3.btn(
                var1,
                13,
                "settings",
                "§b§lSettings",
                "COMPARATOR",
                List.of("Edit live server configuration"),
                () -> SeasonSettings.home(var0)
            );
            Season3.btn(
                var1,
                16,
                "build",
                "§6§lUpgrade Catalog",
                "BOOK",
                List.of("Configure upgrades and roll weights"),
                () -> SeasonSettings.catalogHome(var0)
            );
            Season3.btn(var1, 22, "help", "Commands", "PAPER", List.of("View admin commands"), () -> {
                Season3.call(var0, "closeInventory");
                help(var0);
            });
            MannequinRewards.menu(var0, var1);
            Season3.show(var0, var1);
        }
    }

    static void adminPlayers(Object var0, int var1) {
        if (!permitted(var0, "spree.admin")) {
            Season3.msg(var0, "Permission denied.");
        } else {
            List var2 = Season3.online()
                .stream()
                .sorted(
                    Comparator.comparing(var0x -> Season3.str(Season3.call(var0x, "getName")), String.CASE_INSENSITIVE_ORDER)
                )
                .toList();
            int var3 = Season3.menuSize(var2.size());
            int var4 = Season3.pageCapacity(var3);
            int var5 = var3 - 9;
            int var6 = Math.max(0, Math.min(var1, Math.max(0, (var2.size() - 1) / var4)));
            Season3.Menu var7 = Season3.menu(var0, "Spree Admin | Players", var3);

            for (int var8 = var6 * var4; var8 < Math.min(var2.size(), (var6 + 1) * var4); var8++) {
                Object var9 = var2.get(var8);
                Season3.btn(
                    var7,
                    var8 - var6 * var4,
                    "profile",
                    "§b" + Season3.str(Season3.call(var9, "getName")),
                    "PLAYER_HEAD",
                    Season24.playerLore(
                        "Spree " + Season3.levelOf(var9), "Rebirth " + Season3.state(var9).rebirth, "Click to edit build"
                    ),
                    () -> SeasonAdmin.editor(var0, var9, 0)
                );
            }

            Season3.btn(var7, var5 + 4, "back", "Back", "ARROW", List.of(), () -> adminMenu(var0));
            if (var6 > 0) {
                Season3.btn(var7, var5, "back", "Previous", "ARROW", List.of(), () -> adminPlayers(var0, var6 - 1));
            }

            if ((var6 + 1) * var4 < var2.size()) {
                Season3.btn(var7, var5 + 8, "next", "Next", "ARROW", List.of(), () -> adminPlayers(var0, var6 + 1));
            }

            Season3.show(var0, var7);
        }
    }
}
