package dev.howluma.spreecore;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.StringJoiner;

final class SeasonSettings {
    static final List<SeasonSettings.Group> GROUPS = List.of(
        new SeasonSettings.Group(
            "Combat",
            "settings_combat",
            "IRON_SWORD",
            TntSelfDamage.combatSettings(
                ShieldPolicy.combatSettings(
                    List.of(
                        "combat.mace.slam-cooldown-seconds",
                        "combat.mace.cooldown-overlay",
                        "combat.mace.impact-",
                        "combat.spear.",
                        "combat.tnt.enabled",
                        "combat.tnt-minecart.enabled",
                        "combat.tnt-minecart.debuffer.settings.shield-block.",
                        "combat.tnt-minecart.debuffer.entity-damage.modes.distance-falloff.",
                        "combat.pvp-environment-credit.",
                        "combat.explosive-kill-credit.",
                        "tnt-chain-ignition."
                    )
                )
            )
        ),
        new SeasonSettings.Group(
            "Rod & Spear",
            "settings_rod",
            "FISHING_ROD",
            List.of("rod-assist.", "rod-combat-tuning.", "spear-tnt-assist.", "wind-charge-tnt-assist.", "talents.flame-rod.")
        ),
        new SeasonSettings.Group(
            "Progression & Rules",
            "settings_rules",
            "BOOK",
            List.of(
                "spree.anti-farm.",
                "season3.rotation.",
                "season3.upgrade-swaps.",
                "spree.death-penalty.",
                "spree.withdrawal.",
                "spree.crafted-spree-any-container",
                "item-rules.count-contained-items",
                "item-rules.scan-interval-ticks",
                "item-rules.notification-cooldown-seconds",
                "privileges.enchanted-apple-cooldown-seconds",
                "privileges.enchanted-apple-max-effect-seconds",
                "item-rules.strength.",
                "item-rules.invisibility.",
                "item-rules.sharpness.",
                "enchanting."
            )
        ),
        new SeasonSettings.Group(
            "Display & Feedback",
            "settings_display",
            "GLOWSTONE_DUST",
            List.of(
                "display.streak-indicators.",
                "combat-feedback.",
                "talents.feedback.",
                "general.actionbar-interval-ticks",
                "season3.custom-menu-backgrounds",
                "season3.force-menu-backgrounds"
            )
        ),
        new SeasonSettings.Group(
            "Server Utilities",
            "settings_server",
            "COMPARATOR",
            List.of(
                "launch.",
                "admin-alerts.",
                "container-history.",
                "wandering-traders.",
                "villagers.",
                "spawn-zone.",
                "oak-saplings.",
                "king-of-the-hill.",
                "teleport-control.spawn-enabled",
                "teleport-control.home-enabled",
                "trial-vaults.enabled",
                "practice-compatibility.",
                "general.save-interval-seconds"
            )
        ),
        new SeasonSettings.Group(
            "Legendary Weapons",
            "settings_legendary",
            "NETHERITE_SWORD",
            List.of(
                "legendary.weapons.", "legendary.enabled", "legendary.prevent-storage", "legendary.announce-death-of-holder"
            )
        )
    );

    static boolean matches(String var0, String var1) {
        return !var1.endsWith(".") && !var1.endsWith("-") ? var0.equals(var1) : var0.startsWith(var1);
    }

    static boolean allowedPath(SeasonSettings.Group var0, String var1) {
        return !var1.endsWith("-unlock")
            && !var1.endsWith(".minimum-leader-streak")
            && !var1.endsWith(".debug")
            && !var1.contains("debug-")
            && var0.prefixes.stream().anyMatch(var1x -> matches(var1, var1x));
    }

    static String name(String var0) {
        StringJoiner var1 = new StringJoiner(" ");

        for (String var5 : var0.replace('_', '-').split("-")) {
            if (!var5.isEmpty()) {
                var1.add(Character.toUpperCase(var5.charAt(0)) + var5.substring(1));
            }
        }

        return var1.toString();
    }

    static Object editor() {
        return Season3.call(Season3.plugin, "settings");
    }

    static Object setting(String var0) {
        return Season3.call(editor(), "find", var0);
    }

    static Object current(String var0, Object var1) {
        return Season3.call(Season3.config(), "get", var0, var1);
    }

    static String shortLabel(String var0) {
        if ("combat.tnt.igniter-self-damage-multiplier".equals(var0)) {
            return "TNT Self-Damage Multiplier";
        } else if ("combat.shield-stuns.followup-delay-ticks".equals(var0)) {
            return "Shield Stun Delay (ticks)";
        } else if ("combat.shield-disables.enabled".equals(var0)) {
            return "Shield Disables";
        } else if ("combat.shield-stuns.enabled".equals(var0)) {
            return "Shield Stuns";
        } else {
            String[] var1 = var0.split("\\.");
            String var2 = name(var1[var1.length - 1]);
            if (var0.startsWith("legendary.weapons.") && var1.length >= 4) {
                return name(var1[2]) + " | " + var2;
            } else if (var0.startsWith("combat.mace.")) {
                return "Mace | " + var2;
            } else if (var0.startsWith("season3.rotation.")) {
                return "Upgrade Rotation | " + var2;
            } else if (var0.startsWith("oak-saplings.")) {
                return "Oak Saplings | " + var2;
            } else if (var0.startsWith("spawn-zone.")) {
                return "Spawn Zone | " + var2;
            } else if (var0.startsWith("king-of-the-hill.")) {
                return "King of the Hill | " + var2;
            } else if (var0.startsWith("container-history.")) {
                return "Container History | " + var2;
            } else if (var0.startsWith("enchanting.")) {
                return "Enchanting | " + (var0.startsWith("enchanting.max-levels.") ? "Max " : var0.startsWith("enchanting.weights.") ? "Odds: " : "") + var2;
            } else if (var0.startsWith("combat.tnt-minecart.")) {
                return "Cart | " + var2;
            } else if (var0.startsWith("rod-assist.")) {
                return "Rod | " + var2;
            } else if (var0.startsWith("rod-combat-tuning.")) {
                return "Rod | " + var2;
            } else if (var0.startsWith("spear-tnt-assist.")) {
                return "Spear | " + var2;
            } else {
                return var0.startsWith("wind-charge-tnt-assist.") ? "Wind | " + var2 : var2;
            }
        }
    }

    static List<String> keys(SeasonSettings.Group var0) {
        Object var1 = Season3.call(Season3.config(), "getDefaults");
        return var1 == null
            ? List.of()
            : ((Set<?>)Season3.call(var1, "getKeys", true))
                .stream()
                .map(Object::toString)
                .filter(var1x -> allowedPath(var0, var1x))
                .filter(var1x -> {
                    Object var2 = Season3.call(var1, "get", var1x);
                    return var2 instanceof Boolean || var2 instanceof Number;
                })
                .sorted()
                .toList();
    }

    static void home(Object var0) {
        if (SeasonAdmin.allowed(var0)) {
            Season3.Menu var1 = Season3.menu(var0, "Settings", 45, "settings");
            int[] var2 = new int[]{10, 13, 16, 28, 31, 34};

            for (int var3 = 0; var3 < GROUPS.size(); var3++) {
                SeasonSettings.Group var4 = GROUPS.get(var3);
                Season3.btn(
                    var1,
                    var2[var3],
                    var4.icon,
                    "§b§l" + var4.title,
                    var4.material,
                    List.of("§7Configure " + keys(var4).size() + " settings", "§eClick to open"),
                    () -> group(var0, var4, 0)
                );
            }

            Season3.btn(var1, 36, "back", "Back", "ARROW", List.of(), () -> CleanCommands.adminMenu(var0));
            Season3.btn(
                var1,
                40,
                "category_t",
                "§6§lUpgrade Settings",
                "AMETHYST_SHARD",
                List.of("Enable or disable upgrades", "Change weights, cooldowns and effect balance"),
                () -> catalogHome(var0)
            );
            Season3.btn(var1, 44, "reload", "Reload Settings", "CLOCK", List.of("Reload saved configuration"), () -> {
                if (SeasonAdmin.allowed(var0)) {
                    Season3.call(Season3.plugin, "reloadSpreeConfiguration");
                    Season3.msg(var0, "Settings reloaded.");
                    home(var0);
                }
            });
            SeasonTalentBalance.shortcut(var0, var1);
            Season3.show(var0, var1);
        }
    }

    static void group(Object var0, SeasonSettings.Group var1, int var2) {
        if (SeasonAdmin.allowed(var0)) {
            List var3 = keys(var1);
            int var4 = Season3.menuSize(var3.size());
            int var5 = Season3.pageCapacity(var4);
            int var6 = var4 - 9;
            int var7 = Math.max(0, Math.min(var2, Math.max(0, (var3.size() - 1) / var5)));
            Season3.Menu var8 = Season3.menu(var0, var1.title + (var3.size() > var5 ? " | " + (var7 + 1) : ""), var4);

            for (int var9 = var7 * var5; var9 < Math.min(var3.size(), (var7 + 1) * var5); var9++) {
                String var10 = (String)var3.get(var9);
                Object var11 = setting(var10);
                if (var11 != null) {
                    Object var12 = Season3.call(var11, "defaultValue");
                    Object var13 = current(var10, var12);
                    boolean var14 = var12 instanceof Boolean;
                    String var15 = var14 ? (Season3.yes(var13) ? "toggle_on" : "toggle_off") : var1.icon;
                    Season3.btn(
                        var8,
                        var9 - var7 * var5,
                        var15,
                        "§b" + shortLabel(var10),
                        var14 ? (Season3.yes(var13) ? "LIME_DYE" : "GRAY_DYE") : var1.material,
                        List.of("§7Current: §f" + var13, "§7Default: §f" + var12, "", "§eClick to edit"),
                        () -> edit(var0, var1, var7, var10, var13)
                    );
                }
            }

            Season3.btn(var8, var6 + 4, "back", "Back", "ARROW", List.of(), () -> home(var0));
            if (var7 > 0) {
                Season3.btn(var8, var6, "back", "Previous", "ARROW", List.of(), () -> group(var0, var1, var7 - 1));
            }

            if ((var7 + 1) * var5 < var3.size()) {
                Season3.btn(var8, var6 + 8, "next", "Next", "ARROW", List.of(), () -> group(var0, var1, var7 + 1));
            }

            Season3.show(var0, var8);
        }
    }

    static String number(Object var0, BigDecimal var1) {
        return !(var0 instanceof Integer) && !(var0 instanceof Long)
            ? var1.stripTrailingZeros().toPlainString()
            : var1.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    static Object adjust(Object var0, Object var1, int var2) {
        if (var0 instanceof Number && var1 instanceof Number) {
            BigDecimal var3 = new BigDecimal(var0.toString());
            BigDecimal var4 = !(var1 instanceof Integer) && !(var1 instanceof Long) ? new BigDecimal("0.05") : BigDecimal.ONE;
            BigDecimal var5 = var3.add(var4.multiply(BigDecimal.valueOf(var2)))
                .max(BigDecimal.ZERO)
                .min(new BigDecimal("1000000"));
            String var6 = number(var1, var5);
            if (var1 instanceof Integer) {
                return Integer.valueOf(var6);
            } else {
                if (var1 instanceof Long) {
                    return Long.valueOf(var6);
                }
                return Double.valueOf(var6);
            }
        } else {
            return var0;
        }
    }

    static void edit(Object var0, SeasonSettings.Group var1, int var2, String var3, Object var4) {
        if (SeasonAdmin.allowed(var0) && allowedPath(var1, var3)) {
            Object var5 = setting(var3);
            if (var5 == null) {
                group(var0, var1, var2);
            } else {
                Object var6 = Season3.call(var5, "defaultValue");
                Object var7 = current(var3, var6);
                Season3.Menu var8 = Season3.menu(var0, "Value: " + var4, 27, "edit");
                Season3.btn(
                    var8,
                    4,
                    var1.icon,
                    "§b§l" + shortLabel(var3),
                    var1.material,
                    List.of("§7Current: §f" + var7, "§7New: §e" + var4, "§7Default: §f" + var6),
                    null
                );
                if (var6 instanceof Boolean) {
                    Season3.btn(
                        var8,
                        13,
                        Season3.yes(var4) ? "toggle_on" : "toggle_off",
                        Season3.yes(var4) ? "§aEnabled" : "§7Disabled",
                        Season3.yes(var4) ? "LIME_DYE" : "GRAY_DYE",
                        List.of("Click to toggle pending value"),
                        () -> edit(var0, var1, var2, var3, !Season3.yes(var4))
                    );
                } else if (var6 instanceof Number) {
                    int[] var9 = new int[]{10, 11, 15, 16};
                    int[] var10 = new int[]{-10, -1, 1, 10};

                    for (int var11 = 0; var11 < 4; var11++) {
                        int var12 = var10[var11];
                        Object var13 = adjust(var4, var6, var12);
                        String var14 = !(var6 instanceof Integer) && !(var6 instanceof Long)
                            ? number(var6, BigDecimal.valueOf(var12).multiply(new BigDecimal("0.05")))
                            : String.valueOf(var12);
                        Season3.btn(
                            var8,
                            var9[var11],
                            var12 < 0 ? "minus" : "plus",
                            (var12 < 0 ? "§c" : "§a") + (var12 > 0 ? "+" : "") + var14,
                            var12 < 0 ? "RED_DYE" : "LIME_DYE",
                            List.of("New value: " + var13),
                            () -> edit(var0, var1, var2, var3, var13)
                        );
                    }
                }

                Season3.btn(
                    var8, 18, "back", "Cancel", "ARROW", List.of("Discard pending changes"), () -> group(var0, var1, var2)
                );
                Season3.btn(var8, 22, "confirm", "§aSave Changes", "LIME_DYE", List.of("§7Apply: §f" + var4), () -> {
                    if (SeasonAdmin.allowed(var0)) {
                        Object var5x = Season3.call(editor(), "set", var3, String.valueOf(var4));
                        Season3.msg(var0, Season3.str(Season3.call(var5x, "message")));
                        if (Season3.yes(Season3.call(var5x, "success"))) {
                            group(var0, var1, var2);
                        } else {
                            edit(var0, var1, var2, var3, var4);
                        }
                    }
                });
                Season3.btn(
                    var8,
                    26,
                    "reload",
                    "Reset to Default",
                    "CLOCK",
                    List.of("Set pending value to " + var6, "Save to apply"),
                    () -> edit(var0, var1, var2, var3, var6)
                );
                Season3.show(var0, var8);
            }
        }
    }

    static void catalogHome(Object var0) {
        if (SeasonAdmin.allowed(var0)) {
            Season3.Menu var1 = Season3.menu(var0, "Upgrade settings", 27);
            String[] var2 = new String[]{"P", SeasonProgress.MAJOR};
            int[] var4 = new int[]{11, 15};

            for (int var5 = 0; var5 < 2; var5++) {
                String var6 = var2[var5];
                Season3.btn(
                    var1,
                    var4[var5],
                    Season3.kindIcon(var6),
                    Season3.color(var6) + Season3.kindName(var6) + "s",
                    Season3.kindMaterial(var6),
                    List.of("Browse and configure upgrades"),
                    () -> catalog(var0, var6, 0)
                );
            }

            Season3.btn(var1, 22, "back", "Back", "ARROW", List.of(), () -> home(var0));
            Season3.show(var0, var1);
        }
    }

    static void catalog(Object var0, String var1, int var2) {
        if (SeasonAdmin.allowed(var0)) {
            List var3 = SeasonProgress.OPTIONS
                .values()
                .stream()
                .filter(var1x -> var1.isEmpty() || SeasonProgress.fits(var1x, var1))
                .toList();
            int var4 = Season3.menuSize(var3.size());
            int var5 = Season3.pageCapacity(var4);
            int var6 = var4 - 9;
            int var7 = Math.max(0, Math.min(var2, Math.max(0, (var3.size() - 1) / var5)));
            Season3.Menu var8 = Season3.menu(
                var0, (var1.isEmpty() ? "All Upgrades" : Season3.kindName(var1) + "s") + " | " + (var7 + 1), var4
            );

            for (int var9 = var7 * var5; var9 < Math.min(var3.size(), (var7 + 1) * var5); var9++) {
                SeasonProgress.Option var10 = (SeasonProgress.Option)var3.get(var9);
                Season3.slot(
                    var8,
                    var9 - var7 * var5,
                    Season3.option(var10.id(), SeasonProgress.enabled(var10) ? "Enabled | Click to edit" : "Disabled", 1),
                    () -> editOption(var0, var10, var1, var7)
                );
            }

            Season3.btn(var8, var6 + 4, "back", "Back", "ARROW", List.of(), () -> catalogHome(var0));
            if (var7 > 0) {
                Season3.btn(var8, var6, "back", "Previous", "ARROW", List.of(), () -> catalog(var0, var1, var7 - 1));
            }

            if ((var7 + 1) * var5 < var3.size()) {
                Season3.btn(var8, var6 + 8, "next", "Next", "ARROW", List.of(), () -> catalog(var0, var1, var7 + 1));
            }

            Season3.show(var0, var8);
        }
    }

    static void editOption(Object var0, SeasonProgress.Option var1, String var2, int var3) {
        if (SeasonAdmin.allowed(var0)) {
            Season3.Menu var4 = Season3.menu(var0, "Upgrade | " + var1.name(), 27);
            Season3.slot(var4, 4, Season3.option(var1.id(), SeasonProgress.enabled(var1) ? "Enabled" : "Disabled", 1), null);
            Season3.btn(
                var4,
                10,
                SeasonProgress.enabled(var1) ? "toggle_on" : "toggle_off",
                SeasonProgress.enabled(var1) ? "§aEnabled" : "§7Disabled",
                SeasonProgress.enabled(var1) ? "LIME_DYE" : "GRAY_DYE",
                List.of("Click to toggle", "Also affects owned upgrades"),
                () -> {
                    if (SeasonAdmin.allowed(var0)) {
                        SeasonAdmin.command(
                            var0,
                            "spreeadmin",
                            new String[]{"enable", var1.id(), String.valueOf(!SeasonProgress.enabled(var1))}
                        );
                        editOption(var0, var1, var2, var3);
                    }
                }
            );
            Season3.btn(
                var4,
                13,
                "weight",
                "§bRoll Weight: " + SeasonProgress.WEIGHTS.getOrDefault(var1.id(), 1),
                "GOLD_NUGGET",
                List.of("Default: 1 | Range: 1-100", "Click to change"),
                () -> editOptionNumber(var0, var1, var2, var3, false, SeasonProgress.WEIGHTS.getOrDefault(var1.id(), 1))
            );
            int var5 = SeasonUI.defaultCooldown(var1);
            if (var5 > 0) {
                Season3.btn(
                    var4,
                    16,
                    "cooldown",
                    "§6Cooldown: " + SeasonProgress.COOLDOWNS.getOrDefault(var1.id(), var5) + "s",
                    "CLOCK",
                    List.of("Default: " + var5 + "s", "Click to change"),
                    () -> editOptionNumber(var0, var1, var2, var3, true, SeasonProgress.COOLDOWNS.getOrDefault(var1.id(), var5))
                );
            }

            Season3.btn(var4, 22, "back", "Back", "ARROW", List.of(), () -> catalog(var0, var2, var3));
            SeasonTalentBalance.addButton(var0, var1, var2, var3, var4);
            Season3.show(var0, var4);
        }
    }

    static void editOptionNumber(Object var0, SeasonProgress.Option var1, String var2, int var3, boolean var4, int var5) {
        if (SeasonAdmin.allowed(var0)) {
            Season3.Menu var6 = Season3.menu(var0, (var4 ? "Cooldown: " : "Weight: ") + var5 + (var4 ? "s" : ""), 27, "edit");
            int var7 = var4 ? SeasonUI.defaultCooldown(var1) : 1;
            Season3.btn(
                var6,
                4,
                var4 ? "cooldown" : "weight",
                "§b" + var1.name() + ": §f" + var5 + (var4 ? "s" : ""),
                var4 ? "CLOCK" : "GOLD_NUGGET",
                List.of("Default: " + var7),
                null
            );
            int[] var8 = new int[]{10, 11, 15, 16};
            int[] var9 = new int[]{-10, -1, 1, 10};

            for (int var10 = 0; var10 < 4; var10++) {
                int var11 = var9[var10];
                int var12 = Math.max(1, Math.min(var4 ? 3600 : 100, var5 + var11));
                Season3.btn(
                    var6,
                    var8[var10],
                    var11 < 0 ? "minus" : "plus",
                    (var11 < 0 ? "§c" : "§a+") + var11,
                    var11 < 0 ? "RED_DYE" : "LIME_DYE",
                    List.of("New value: " + var12),
                    () -> editOptionNumber(var0, var1, var2, var3, var4, var12)
                );
            }

            Season3.btn(var6, 18, "back", "Cancel", "ARROW", List.of(), () -> editOption(var0, var1, var2, var3));
            Season3.btn(
                var6,
                22,
                "confirm",
                "§aSave Changes",
                "LIME_DYE",
                List.of("Apply " + var5),
                () -> {
                    if (SeasonAdmin.allowed(var0)) {
                        SeasonAdmin.command(
                            var0, "spreeadmin", new String[]{var4 ? "cooldown" : "weight", var1.id(), String.valueOf(var5)}
                        );
                        editOption(var0, var1, var2, var3);
                    }
                }
            );
            Season3.btn(
                var6,
                26,
                "reload",
                "Reset to Default",
                "CLOCK",
                List.of("Set pending value to " + var7),
                () -> editOptionNumber(var0, var1, var2, var3, var4, var7)
            );
            Season3.show(var0, var6);
        }
    }

    record Group(String title, String icon, String material, List<String> prefixes) {
    }
}
