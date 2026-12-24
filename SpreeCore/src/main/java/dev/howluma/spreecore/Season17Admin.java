package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class Season17Admin {
    private static final List<String> NEW_COMMANDS = List.of("setall", "hardreset", "hardrestart");
    private static final String RESET_USAGE = "/spree hardreset <player|uuid|@s> or /spree hardreset all confirm";

    private static boolean spreeCommand(Object var0) {
        String var1 = Season3.str(Season3.call(var0, "getName"));
        return var1.equalsIgnoreCase("spree") || var1.equalsIgnoreCase("spreeadmin");
    }

    private static String sub(String[] var0) {
        return var0.length == 0 ? "" : var0[0].toLowerCase(Locale.ROOT);
    }

    private static boolean resetCommand(String var0) {
        return var0.equals("hardreset") || var0.equals("hardrestart");
    }

    public static boolean command(Object var0, Object var1, Object var2, String[] var3) {
        if (!spreeCommand(var2)) {
            return CleanCommands.command(var0, var1, var2, var3);
        }

        String var4 = sub(var3);
        if (!NEW_COMMANDS.contains(var4)) {
            boolean var5 = CleanCommands.command(var0, var1, var2, var3);
            if (CleanCommands.permitted(var1, "spree.admin") && var4.equals("help")) {
                Season3.msg(var1, "/spree setall <0-15> | /spree hardreset <player|uuid|@s> or /spree hardreset all confirm");
            }

            return var5;
        } else {
            if (!CleanCommands.permitted(var1, "spree.admin")) {
                Season3.msg(var1, "Permission denied.");
                return true;
            }

            if (var4.equals("setall")) {
                if (var3.length != 2) {
                    Season3.msg(var1, "Usage: /spree setall <0-15>");
                    return true;
                } else {
                    return CleanCommands.command(var0, var1, var2, new String[]{"set", "all", var3[1]});
                }
            } else {
                try {
                    reset(var1, var3);
                } catch (IllegalArgumentException var6) {
                    Season3.msg(var1, var6.getMessage());
                } catch (RuntimeException | LinkageError var7) {
                    Season3.warn("hard reset", var7);
                    Season3.msg(var1, "Hard reset did not finish; some data may already have changed. Check the server log.");
                }

                return true;
            }
        }
    }

    private static Map<UUID, PlayerDataStore.Profile> profiles() {
        LinkedHashMap var0 = new LinkedHashMap();

        for (Object var2 : (Collection)Season3.call(Season3.data(), "all")) {
            PlayerDataStore.Profile var3 = (PlayerDataStore.Profile)var2;
            var0.put(var3.id, var3);
        }

        for (Object var5 : Season3.online()) {
            PlayerDataStore.Profile var6 = (PlayerDataStore.Profile)Season3.profile(var5);
            var0.put(var6.id, var6);
        }

        return var0;
    }

    private static void reset(Object var0, String[] var1) {
        if (var1.length >= 2 && var1.length <= 3) {
            boolean var2 = var1[1].equalsIgnoreCase("all");
            if (!var2 || var1.length == 3 && var1[2].equalsIgnoreCase("confirm")) {
                if (!var2 && var1.length != 2) {
                    throw new IllegalArgumentException("/spree hardreset <player|uuid|@s> or /spree hardreset all confirm");
                }

                ArrayList<PlayerDataStore.Profile> var3 = new ArrayList<>();
                if (var2) {
                    Map var4 = profiles();

                    for (UUID var6 : new ArrayList<>(Season3.store.states.keySet())) {
                        if (!var4.containsKey(var6)) {
                            var4.put(var6, (PlayerDataStore.Profile)Season3.call(Season3.data(), "get", var6));
                        }
                    }

                    var3.addAll(var4.values());
                } else {
                    Object var7 = var1[1].equalsIgnoreCase("@s") && Season3.player(var0)
                        ? Season3.profile(var0)
                        : CleanCommands.findProfile(var1[1]);
                    if (var7 == null) {
                        throw new IllegalArgumentException("Unknown player. Use a known player name or UUID.");
                    }

                    var3.add((PlayerDataStore.Profile)var7);
                }

                if (var3.isEmpty()) {
                    Season3.msg(var0, "No saved player profiles to reset.");
                } else {
                    invalidateMenus();

                    for (PlayerDataStore.Profile var10 : var3) {
                        resetBuild(var10, Season3.store);
                        clearRuntime(var10.id);
                        CleanCommands.applyLevel(var10, 0);
                        Object var12 = Season3.stat("org.bukkit.Bukkit", "getPlayer", var10.id);
                        if (var12 != null && !Season3.yes(Season3.call(var12, "isDead"))) {
                            Season3.guard("hard reset cleanup", () -> SeasonMechanics.cleanup(var12));
                        }
                    }

                    Season3.saveNow(null);

                    for (PlayerDataStore.Profile var11 : var3) {
                        Object var13 = Season3.stat("org.bukkit.Bukkit", "getPlayer", var11.id);
                        if (var13 != null) {
                            Season3.msg(
                                var13, "Your Spree build was hard reset by an admin. Earn Spree again to roll fresh upgrades."
                            );
                        }
                    }

                    Season3.msg(
                        var0,
                        "Hard reset " + var3.size() + " player(s) to Spree 0; all build rolls and rebirth inheritance cleared."
                    );
                }
            } else {
                Season3.msg(var0, "This permanently clears every saved build. Use /spree hardreset all confirm to proceed.");
            }
        } else {
            throw new IllegalArgumentException("/spree hardreset <player|uuid|@s> or /spree hardreset all confirm");
        }
    }

    static void resetBuild(PlayerDataStore.Profile var0, SeasonProgress.Store var1) {
        var1.states.put(var0.id, new SeasonProgress.State());
        var0.best = 0;
        var0.perkRolls.clear();
        var0.privilegeChoices.clear();
        var0.talentChoices.clear();
        var0.infusionChoices.clear();
        var0.talentOffers.clear();
        var0.retiredTalentMilestones.clear();
        var0.talentCooldowns.clear();
        var0.durabilityCredit = 0.0;
        var0.experienceCredit = 0.0;
        var0.craftedBalance = 0;
        var0.lastCraftedLoss = 0;
    }

    private static void clearRuntime(UUID var0) {
        Season3.speedUntil.remove(var0);
        Season3.ironUntil.remove(var0);
        Season3.tenacityUntil.remove(var0);
        Season3.riposteUntil.remove(var0);
        Season3.failsafeUntil.remove(var0);
        Season3.secondUntil.remove(var0);
        Season3.secondExtra.remove(var0);
        Season3.combos.keySet().removeIf(var1 -> var1.startsWith(var0 + ":"));
    }

    private static void invalidateMenus() {
        for (Object var1 : Season3.online()) {
            UUID var2 = Season3.uuid(var1);
            if (Season3.menus.containsKey(var2)) {
                boolean var3 = Season3.menuMatches(var1, Season3.call(var1, "getOpenInventory"));
                Season3.menus.remove(var2);
                if (var3) {
                    Season3.call(var1, "closeInventory");
                }
            }
        }

        Season3.menus.clear();
    }

    public static List<String> complete(Object var0, Object var1, String[] var2) {
        if (!spreeCommand(var1)) {
            return CleanCommands.complete(var0, var1, var2);
        }

        boolean var3 = CleanCommands.permitted(var0, "spree.admin");
        String var4 = sub(var2);
        String var5 = var2.length == 0 ? "" : var2[var2.length - 1];
        if (var2.length <= 1) {
            List var10 = CleanCommands.complete(var0, var1, var2);
            if (!var3) {
                return var10;
            }

            LinkedHashSet var12 = new LinkedHashSet();
            if (var10 != null) {
                var12.addAll(var10);
            }

            var12.addAll(NEW_COMMANDS);
            return CleanCommands.filtered(var12, var5);
        } else {
            if (!NEW_COMMANDS.contains(var4)) {
                return CleanCommands.complete(var0, var1, var2);
            }

            if (!var3) {
                return List.of();
            }

            if (var4.equals("setall") && var2.length == 2) {
                ArrayList var9 = new ArrayList();

                for (int var11 = 0; var11 <= 15; var11++) {
                    var9.add(Integer.toString(var11));
                }

                return CleanCommands.filtered(var9, var5);
            } else if (resetCommand(var4) && var2.length == 2) {
                LinkedHashSet var6 = new LinkedHashSet<>(List.of("all", "@s"));

                for (PlayerDataStore.Profile var8 : profiles().values()) {
                    if (var8.name != null && !var8.name.equalsIgnoreCase("Unknown")) {
                        var6.add(var8.name);
                    }
                }

                var6.addAll(CleanCommands.playerNames());
                return CleanCommands.filtered(var6, var5);
            } else {
                return resetCommand(var4) && var2.length == 3 && var2[1].equalsIgnoreCase("all")
                    ? CleanCommands.filtered(List.of("confirm"), var5)
                    : List.of();
            }
        }
    }
}
