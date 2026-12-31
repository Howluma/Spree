package dev.howluma.spreecore;

import java.util.List;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;

public final class AbilityBalance {
    private AbilityBalance() {
    }

    public static double perCopy(String id) {
        return switch (id) {
            case "vitality" -> v("vitality.hearts") * 2.0;
            case "agility", "attrition", "dexterity", "fortitude", "leech", "power", "restoration", "stability" ->
                v(id + ".percent") / 100.0;
            default -> 0.0;
        };
    }

    /** The most copies of this perk that a player can have. */
    public static int maxCopies(String id) {
        SeasonProgress.Option perk = SeasonProgress.OPTIONS.get(id);
        return perk != null && perk.kind().equals("P") ? intValue(id + ".max") : Integer.MAX_VALUE;
    }

    public static double v(String var0) {
        return SeasonTalentBalance.value(var0);
    }

    public static double configDefault(String var0, double var1) {
        Object var4 = Season3.plugin;
        if (Season3.plugin instanceof JavaPlugin) {
            JavaPlugin var3 = (JavaPlugin)var4;
            FileConfiguration var5 = var3.getConfig();
            if (var5 == null) {
                return var1;
            }

            switch (var0) {
                case "forbidden_fruit.duration":
                    return var5.getDouble("privileges.enchanted-apple-max-effect-seconds", var1);
                case "forbidden_fruit.cooldown":
                    return var5.getDouble("privileges.enchanted-apple-cooldown-seconds", var1);
                case "escape_artist.phase":
                    return var5.getInt("talents.escape-artist.phase-ticks", (int)Math.round(var1 * 20.0)) / 20.0;
            }

            String var6 = var0;
            switch (var0.hashCode()) {
                case -1930168262:
                    if (var6.equals("demolitionist.cap")) {
                        return var5.getDouble("combat.tnt-minecart.base-cap-hearts", var1);
                    }
                    break;
                case -1740579686:
                    if (var6.equals("flame_rod.tolerance")) {
                        return var5.getDouble("talents.flame-rod.contact-tolerance", var1);
                    }
                    break;
                case -1533762998:
                    if (var6.equals("mace_wielder.cooldown")) {
                        return var5.getDouble("combat.mace.slam-cooldown-seconds", var1);
                    }
                    break;
                case 719187327:
                    if (var6.equals("flame_rod.players")) {
                        return var5.getBoolean("talents.flame-rod.ignite-players", true) ? 1 : 0;
                    }
                    break;
                case 858411700:
                    if (var6.equals("flame_rod.fuse")) {
                        return var5.getInt("talents.flame-rod.tnt-fuse-ticks", (int)Math.round(var1 * 20.0)) / 20.0;
                    }
                    break;
                case 1150297487:
                    if (var6.equals("windrunner.percent")) {
                        return (var5.getDouble("talents.windrunner.velocity-multiplier", 1.0 + var1 / 100.0) - 1.0) * 100.0;
                    }
                    break;
                case 1243650919:
                    if (var6.equals("flame_rod.duration")) {
                        return var5.getDouble("talents.flame-rod.player-fire-seconds", var1);
                    }
                    break;
                case 1703734365:
                    if (var6.equals("sixth_sense.duration")) {
                        return var5.getDouble("talents.battle-sense.duration-seconds", var1);
                    }
                    break;
                case 1795580083:
                    if (var6.equals("flame_rod.ignitions")) {
                        return var5.getInt("talents.flame-rod.max-ignitions-per-cast", (int)var1);
                    }
            }

            return var1;
        } else {
            return var1;
        }
    }

    public static double configDefaultReversed(double var0, String var2) {
        return configDefault(var2, var0);
    }

    public static int fuseTicks(String var0) {
        return Math.max(1, (int)Math.round(v(var0) * 20.0));
    }

    public static int intValue(String var0) {
        return (int)Math.round(v(var0));
    }

    /** The smash cooldown of this player's maces, with Rapid Impact. */
    static int smashSeconds(Object player) {
        double left = Season3.has(player, "rapid_impact") ? 1.0 - v("rapid_impact.percent") / 100.0 : 1.0;
        return Math.max(1, (int)Math.round(intValue("mace_wielder.cooldown") * left));
    }

    public static int carryLimit(Object player, Object material) {
        return switch (Season3.str(material)) {
            case "TNT" -> 128;
            case "COBWEB", "EXPERIENCE_BOTTLE" -> 64;
            case "TOTEM_OF_UNDYING" -> AbilityBalance.intValue("undying.carry");
            case "ENCHANTED_GOLDEN_APPLE" -> AbilityBalance.intValue("forbidden_fruit.carry");
            default -> -1;
        };
    }

    public static int amplifier(PotionEffectType var0, int var1) {
        String var2 = var0.getKey().getKey();
        String var3 = var2;
        switch (var2.hashCode()) {
            case 3333041:
                if (var3.equals("luck")) {
                    return intValue("fortunate.level") - 1;
                }
                break;
            case 99050123:
                if (var3.equals("haste")) {
                    return intValue("invigorated.level") - 1;
                }
                break;
            case 1032770443:
                if (var3.equals("regeneration")) {
                    return intValue("regeneration.level") - 1;
                }
                break;
            case 1223501183:
                if (var3.equals("weaving")) {
                    return intValue("weaver.level") - 1;
                }
        }

        return var1;
    }

    /** Takes off the damage that Netherite Specialist and Ancient Edge used to add to items. */
    public static Object rebuildNetherite(Object var0) {
        if (var0 == null) {
            return var0;
        }

        String var2 = Season3.material(var0);
        if (!Season27Netherite.relevant(var2)) {
            return var0;
        }

        Object var3 = Season27Netherite.call(var0, "getType");
        Object var4 = Season27Netherite.componentType();
        List var5 = Season27Netherite.entries(Season27Netherite.call(var0, "getData", var4));
        boolean var6 = var5.stream()
            .anyMatch(var0x -> "spreecore:netherite_specialist_base".equals(Season27Netherite.key(var0x)));
        Object var7 = var5.stream()
            .filter(var0x -> "spreecore:netherite_specialist_damage".equals(Season27Netherite.key(var0x)))
            .findFirst()
            .orElse(null);
        if (var6 || var7 != null) {
            Object var10 = Season3.stat("io.papermc.paper.datacomponent.item.ItemAttributeModifiers", "itemAttributes");

            for (Object var11 : var5) {
                if (!Season27Netherite.own(var11)) {
                    Season27Netherite.add(
                        var10,
                        var11,
                        var6 && Season27Netherite.base(var11)
                            ? Season27Netherite.adjust(var11, 0.5)
                            : Season27Netherite.mod(var11)
                    );
                }
            }

            Object var15 = Season27Netherite.call(var10, "build");
            Object var16 = Season27Netherite.call(var0, "clone");
            boolean var13 = Season27Netherite.entries(var15).equals(Season27Netherite.defaults(var3));
            if (!var13 && var2.startsWith("DIAMOND_")) {
                var13 = Season27Netherite.entries(var15)
                    .equals(Season27Netherite.defaults(SeasonMechanics.mat("NETHERITE_" + var2.substring(8))));
            }

            if (var13) {
                Season27Netherite.call(var16, "resetData", var4);
            } else {
                Season27Netherite.call(var16, "setData", var4, var15);
            }

            return var16;
        } else {
            return var0;
        }
    }

    public static int fleetLevel() {
        return intValue("fleetfoot.level") - 1;
    }

    public static int phoenixLevel() {
        return intValue("phoenix.level") - 1;
    }

    public static int tic(String var0, int var1) {
        return var0.equals("battle-sense.duration-seconds") ? intValue("sixth_sense.duration") : var1;
    }

    public static double tdc(String var0, double var1) {
        return var0.equals("windrunner.velocity-multiplier") ? 1.0 + v("windrunner.percent") / 100.0 : var1;
    }

    public static String projectionKey(String var0) {
        return var0 + "|" + v("reflex.delay") + "|" + v("bastion.angle");
    }

    public static void button(Object var0, SeasonProgress.Option var1, String var2, int var3, Season3.Menu var4) {
        int var5 = SeasonTalentBalance.fields(var1.id()).size();
        if (var5 > 0) {
            Season3.btn(
                var4,
                24,
                "weight",
                "Effect Balance",
                "COMPARATOR",
                List.of("Edit " + var5 + " effect settings", "Saved globally"),
                () -> SeasonTalentBalance.open(var0, var1, var2, var3)
            );
        }
    }

    public static void shortcut(Object var0, Season3.Menu var1) {
        Season3.btn(
            var1,
            42,
            "category_t",
            "Ability Balance",
            "COMPARATOR",
            List.of("Perks and major upgrades"),
            () -> {
                if (SeasonAdmin.allowed(var0)) {
                    SeasonSettings.catalogHome(var0);
                }
            }
        );
    }

    public static void afterWrite(boolean var0) {
        if (var0) {
            refreshAll();
        }
    }

    public static void refreshAll() {
        for (Object var0 : Season3.online()) {
            Season3.refresh(var0);
            SeasonMechanics.projectHands(var0);
        }

        AbilityText.changed();
    }
}
