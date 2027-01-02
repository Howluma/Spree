package dev.howluma.spreecore;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class SeasonUI {
    static final Map<String, Character> PANELS = Map.ofEntries(
        Map.entry("main", '\ue810'),
        Map.entry("main_claim", '\ue811'),
        Map.entry("main_rebirth", '\ue812'),
        Map.entry("roll", '\ue813'),
        Map.entry("category", '\ue814'),
        Map.entry("fate", '\ue815'),
        Map.entry("admin", '\ue816'),
        Map.entry("settings", '\ue817'),
        Map.entry("rebirth", '\ue818'),
        Map.entry("reforge", '\ue819'),
        Map.entry("edit", '\ue81a'),
        Map.entry("build27", '\ue81d'),
        Map.entry("build54", '\ue81e'),
        Map.entry("player_editor", '\ue81f')
    );

    static boolean packed(Object var0) {
        return Season3.packLoaded.contains(Season3.uuid(var0))
            || Season3.yes(Season3.call(Season3.config(), "getBoolean", "season3.force-menu-backgrounds", false));
    }

    static String title(String var0, int var1, String var2, boolean var3) {
        if (!var3) {
            return "§8" + var0;
        }

        char var4 = PANELS.getOrDefault(var2, Character.valueOf((char)(var1 == 54 ? '\ue803' : '\ue801')));
        return "§f\ue800" + var4 + "\ue802§f" + var0;
    }

    static String choiceLabels(List<String> var0) {
        if (var0.size() != 3) {
            return "";
        }

        StringBuilder var2 = new StringBuilder();

        for (int var3 = 0; var3 < 3; var3++) {
            int var4 = SeasonProgress.LABELS.indexOf(var0.get(var3));
            if (var4 < 0) {
                return "";
            }

            if (var3 > 0) {
                var2.append('\ue81b');
            }

            var2.append((char)(59648 + var4));
        }

        return var2.append('\ue81c').toString();
    }

    static Object component(String var0) {
        Object var1 = Season3.stat("net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer", "legacySection");
        Object var2 = Season3.call(var1, "deserialize", var0);
        return Season3.call(
            var2, "decoration", Season3.constant("net.kyori.adventure.text.format.TextDecoration", "ITALIC"), false
        );
    }

    static void decorate(Object var0, String var1, List<String> var2) {
        try {
            Season3.call(var0, "displayName", component(var1));
            ArrayList var3 = new ArrayList();

            for (String var5 : var2) {
                var3.add(component(var5));
            }

            Season3.call(var0, "lore", var3);
        } catch (RuntimeException | LinkageError var10) {
            Season3.call(var0, "setDisplayName", var1);
            Season3.call(var0, "setLore", var2);
        }

        try {
            Class var11 = Season3.type("org.bukkit.inventory.ItemFlag");
            ArrayList var12 = new ArrayList();

            for (String var6 : List.of(
                "HIDE_ATTRIBUTES",
                "HIDE_ENCHANTS",
                "HIDE_ADDITIONAL_TOOLTIP",
                "HIDE_UNBREAKABLE",
                "HIDE_DYE",
                "HIDE_DESTROYS",
                "HIDE_PLACED_ON"
            )) {
                try {
                    var12.add(Season3.constant(var11.getName(), var6));
                } catch (RuntimeException var8) {
                }
            }

            Object var14 = Array.newInstance(var11, var12.size());

            for (int var15 = 0; var15 < var12.size(); var15++) {
                Array.set(var14, var15, var12.get(var15));
            }

            Season3.call(var0, "addItemFlags", var14);
        } catch (RuntimeException | LinkageError var9) {
        }

        CombatExtensions.noGlint(var0);
    }

    static String modelVariant(String var0, String var1) {
        String var2 = var1.toLowerCase(Locale.ROOT);
        if (var2.equals("keep") || var2.contains("| selected")) {
            return var0 + "_selected";
        } else {
            return !var2.contains("inactive") && !var2.startsWith("0 active") && !var2.equals("disabled")
                ? var0
                : var0 + "_inactive";
        }
    }

    static String fallbackMaterial(String var0, String var1) {
        return CombatExtensions.safeMaterial(var0, var1);
    }

    static String categoryDescription(String var0) {
        return switch (var0) {
            case "P" -> "Repeatable stat bonuses";
            default -> "Abilities, effects and gear";
        };
    }

    private static final Pattern COOLDOWN = Pattern.compile("; (\\d+)s cooldown$");

    /** Melee abilities only count hits with swords, axes, tools and fists. See Season3.ordinary. */
    private static final Pattern MELEE = Pattern.compile("(?i)\\bmelee\\b(?! reach)");

    /** Concussive Blow and Breakthrough count ordinary axes and swords only. */
    private static final Pattern NORMAL_WEAPON = Pattern.compile("\\b(axe|sword) hits\\b");

    /** Puts the cooldown that applies now in place of the default one. */
    static String withCooldown(SeasonProgress.Option option, String text) {
        int cooldown = defaultCooldown(option);
        return cooldown <= 0
            ? text
            : COOLDOWN.matcher(text).replaceFirst("; " + SeasonProgress.COOLDOWNS.getOrDefault(option.id(), cooldown) + "s cooldown");
    }

    static List<String> effectLines(SeasonProgress.Option option) {
        String text = option.text();
        List<String> lines = new ArrayList<>();
        Matcher cooldown = COOLDOWN.matcher(text);
        boolean waits = cooldown.find();
        lines.addAll(Season3.wrap(waits ? text.substring(0, cooldown.start()) : text, 34));
        if (MELEE.matcher(text).find()) {
            lines.add("§8No mace, spear, trident, legendary");
        } else if (NORMAL_WEAPON.matcher(text).find()) {
            lines.add("§8No legendaries");
        }

        if (waits) {
            lines.add("§7Cooldown: §f" + cooldown.group(1) + "s");
        }

        return lines;
    }

    static int defaultCooldown(SeasonProgress.Option var0) {
        if (!var0.kind().equals("T")) {
            return 0;
        }

        Matcher var1 = COOLDOWN.matcher(var0.rawText());
        int cooldown = var1.find() ? Integer.parseInt(var1.group(1)) : 0;
        // The only Talent whose default cooldown can also be set in config.yml.
        return var0.id().equals("escape_artist") && Season3.plugin instanceof org.bukkit.plugin.java.JavaPlugin plugin
            ? plugin.getConfig().getInt("talents.escape-artist.cooldown-seconds", cooldown)
            : cooldown;
    }

    static List<Integer> centered(int var0, int var1) {
        return switch (var0) {
            case 1 -> List.of(var1 * 9 + 4);
            case 2 -> List.of(var1 * 9 + 2, var1 * 9 + 6);
            case 3 -> List.of(var1 * 9 + 1, var1 * 9 + 4, var1 * 9 + 7);
            default -> throw new IllegalArgumentException("Expected 1-3 choices");
        };
    }
}
