package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

final class MannequinRewards {
    static final String KEY = "spree.mannequin-reward-mode";
    static final String APPROVED = "spree_reward";
    static final String DISABLED = "spree_reward_disabled";
    static final String SPENT = "spree_reward_spent";
    static final List<String> MODES = List.of("off", "drop", "direct");
    static final List<String> ACTIONS = List.of("off", "drop", "direct", "status", "spawn", "mark", "unmark");

    static void install() {
        Season3.reg("entity.CreatureSpawnEvent", "MONITOR", true, MannequinRewards::onSpawn);
        Season3.reg("entity.EntityDeathEvent", "MONITOR", true, MannequinRewards::onDeath);
    }

    static String mode() {
        String var0 = Season3.str(Season3.call(Season3.config(), "getString", "spree.mannequin-reward-mode", "off"))
            .toLowerCase(Locale.ROOT);
        return MODES.contains(var0) ? var0 : "off";
    }

    static void setMode(Object var0, String var1) {
        Season3.cfg("spree.mannequin-reward-mode", var1);
        Season3.call(Season3.plugin, "saveConfig");
        Season3.msg(var0, "Mannequin Spree rewards: " + var1.toUpperCase(Locale.ROOT) + ".");
        if (!var1.equals("off") && CleanCommands.frozen()) {
            Season3.msg(var0, "Spree is frozen; mannequin rewards are paused until it is unfrozen.");
        }
    }

    static boolean mannequin(Object var0) {
        return var0 != null && "MANNEQUIN".equals(Season3.str(Season3.maybe(var0, "getType")));
    }

    static boolean tagged(Object var0, String var1) {
        return Season3.maybe(var0, "getScoreboardTags") instanceof Collection var3 && var3.contains(var1);
    }

    static void mark(Object var0) {
        Season3.call(var0, "removeScoreboardTag", "spree_reward_disabled");
        Season3.call(var0, "addScoreboardTag", "spree_reward");
    }

    static boolean commandSpawned(Object var0) {
        return "COMMAND".equals(Season3.str(Season3.maybe(var0, "getEntitySpawnReason")));
    }

    static void onSpawn(Object var0) {
        Object var1 = Season3.call(var0, "getEntity");
        if (mannequin(var1)
            && !tagged(var1, "spree_reward_disabled")
            && ("COMMAND".equals(Season3.str(Season3.maybe(var0, "getSpawnReason"))) || commandSpawned(var1))) {
            mark(var1);
        }
    }

    static void onDeath(Object var0) {
        Object var1 = Season3.call(var0, "getEntity");
        if (mannequin(var1) && !tagged(var1, "spree_reward_disabled") && !tagged(var1, "spree_reward_spent")) {
            if (tagged(var1, "spree_reward") || commandSpawned(var1)) {
                String var2 = mode();
                if (!var2.equals("off") && !CleanCommands.frozen()) {
                    Object var3 = Season3.maybe(var0, "getDamageSource");
                    Object var4 = Season3.maybe(var3, "getCausingEntity");
                    if (!Season3.player(var4)) {
                        var4 = Season3.maybe(var1, "getKiller");
                    }

                    if (!Season3.player(var4)) {
                        Object var5 = Season3.maybe(var1, "getLastDamageCause");
                        if (var5 != null) {
                            var4 = SeasonMechanics.ownerOfDamage(var5);
                        }
                    }

                    if (Season3.player(var4)) {
                        if (var2.equals("drop")) {
                            Object var7 = Season3.call(Season3.streaks(), "createSpreeItem", 1);
                            if (var7 == null) {
                                return;
                            }

                            if (!Season3.yes(Season3.call(var1, "addScoreboardTag", "spree_reward_spent"))) {
                                return;
                            }

                            Season3.call(
                                Season3.call(var1, "getWorld"), "dropItemNaturally", Season3.call(var1, "getLocation"), var7
                            );
                        } else {
                            int var8 = Season3.levelOf(var4);
                            if (!Season3.yes(Season3.call(var1, "addScoreboardTag", "spree_reward_spent"))) {
                                return;
                            }

                            Season3.call(Season3.streaks(), "addStreak", var4, 1);
                            int var6 = Season3.levelOf(var4) - var8;
                            if (var6 > 0) {
                                Season3.msg(var4, "+" + var6 + " Spree from mannequin.");
                            }
                        }
                    }
                }
            }
        }
    }

    static boolean relevant(Object var0, String[] var1) {
        String var2 = Season3.str(Season3.call(var0, "getName")).toLowerCase(Locale.ROOT);
        return (var2.equals("spreeadmin") || var2.equals("spree")) && var1.length > 0 && var1[0].equalsIgnoreCase("mannequin");
    }

    static boolean command(Object var0, Object var1, String[] var2) {
        if (!relevant(var1, var2)) {
            return false;
        } else if (!CleanCommands.permitted(var0, "spree.admin")) {
            Season3.msg(var0, "You do not have permission.");
            return true;
        } else {
            Season3.guard("mannequin command", () -> run(var0, var2));
            return true;
        }
    }

    static void run(Object var0, String[] var1) {
        String var2 = var1.length > 1 ? var1[1].toLowerCase(Locale.ROOT) : "status";
        if (var1.length > 2 || !ACTIONS.contains(var2)) {
            help(var0);
        } else if (MODES.contains(var2)) {
            setMode(var0, var2);
        } else if (var2.equals("status")) {
            Season3.msg(
                var0,
                "Mannequin Spree rewards: "
                    + mode().toUpperCase(Locale.ROOT)
                    + (CleanCommands.frozen() ? " (Spree frozen)" : "")
            );
            help(var0);
        } else if (!Season3.player(var0)) {
            Season3.msg(var0, "Use this action in game as an admin.");
        } else if (var2.equals("spawn")) {
            Object var4 = Season3.call(
                Season3.call(var0, "getWorld"),
                "spawnEntity",
                Season3.call(var0, "getLocation"),
                Season3.constant("org.bukkit.entity.EntityType", "MANNEQUIN")
            );
            mark(var4);
            Season3.call(var4, "setInvulnerable", false);
            Season3.msg(var0, "Spawned a reward-enabled mannequin.");
        } else {
            Object var3 = Season3.maybe(var0, "getTargetEntity", 32);
            if (!mannequin(var3)) {
                Season3.msg(var0, "Look directly at a mannequin within 32 blocks.");
            } else {
                if (var2.equals("mark")) {
                    mark(var3);
                    Season3.msg(var0, "Mannequin is reward-enabled.");
                } else {
                    Season3.call(var3, "removeScoreboardTag", "spree_reward");
                    Season3.call(var3, "addScoreboardTag", "spree_reward_disabled");
                    Season3.msg(var0, "Mannequin rewards disabled for this mannequin.");
                }
            }
        }
    }

    static void help(Object var0) {
        Season3.msg(var0, "/spreeadmin mannequin <off|drop|direct|status|spawn|mark|unmark>");
    }

    static List<String> complete(List<String> var0, Object var1, Object var2, String[] var3) {
        String var4 = Season3.str(Season3.call(var2, "getName")).toLowerCase(Locale.ROOT);
        if ((var4.equals("spree") || var4.equals("spreeadmin")) && CleanCommands.permitted(var1, "spree.admin")) {
            String var5 = var3.length == 0 ? "" : var3[var3.length - 1].toLowerCase(Locale.ROOT);
            if (var3.length <= 1 && "mannequin".startsWith(var5)) {
                ArrayList<String> var6 = new ArrayList<>(var0 == null ? List.of() : var0);
                if (!var6.contains("mannequin")) {
                    var6.add("mannequin");
                }

                var6.sort(String::compareTo);
                return var6;
            } else {
                return var3.length == 2 && var3[0].equalsIgnoreCase("mannequin")
                    ? ACTIONS.stream().filter(var1x -> var1x.startsWith(var5)).sorted().toList()
                    : var0;
            }
        } else {
            return var0;
        }
    }

    static void menu(Object var0, Season3.Menu var1) {
        String var2 = mode();
        Season3.btn(
            var1,
            24,
            "settings",
            "§b§lMannequin Rewards",
            "ARMOR_STAND",
            List.of(
                "§7Mode: §f" + var2.toUpperCase(Locale.ROOT),
                "§7Off → Drop → Direct",
                "§7Click to cycle reward mode",
                "§7One Spree per rewarded mannequin"
            ),
            () -> {
                if (CleanCommands.permitted(var0, "spree.admin")) {
                    setMode(var0, MODES.get((MODES.indexOf(mode()) + 1) % MODES.size()));
                    CleanCommands.adminMenu(var0);
                }
            }
        );
    }
}
