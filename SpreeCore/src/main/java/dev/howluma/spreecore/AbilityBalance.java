package dev.howluma.spreecore;

import java.util.List;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;

public final class AbilityBalance {
    private AbilityBalance() {
    }

    public static double perCopy(String var0) {
        String var1 = var0;
        switch (var0.hashCode()) {
            case -2031175266:
                if (var1.equals("blast_guard")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case -1714720249:
                if (var1.equals("endurance")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case -1376177026:
                if (var1.equals("precision")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case -1184809658:
                if (var1.equals("impact")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case -1057361851:
                if (var1.equals("agility")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case -1003141925:
                if (var1.equals("featherweight")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case -919880447:
                if (var1.equals("alchemy")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case -848170085:
                if (var1.equals("consumption")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case -799113323:
                if (var1.equals("recovery")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case -67824454:
                if (var1.equals("capacity")) {
                    return v("capacity.items");
                }
                break;
            case 9280860:
                if (var1.equals("preservation")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 13609900:
                if (var1.equals("attrition")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 106858757:
                if (var1.equals("power")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 108386675:
                if (var1.equals("reach")) {
                    return v("reach.blocks");
                }
                break;
            case 327209118:
                if (var1.equals("restoration")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 580472166:
                if (var1.equals("fieldcraft")) {
                    return v("fieldcraft.blocks");
                }
                break;
            case 961218153:
                if (var1.equals("efficiency")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 1266452202:
                if (var1.equals("swiftness")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 1301490771:
                if (var1.equals("quickload")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 1362704985:
                if (var1.equals("springstep")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 1555643375:
                if (var1.equals("guard_recovery")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 1605680418:
                if (var1.equals("vitality")) {
                    return v("vitality.hearts") * 2.0;
                }
                break;
            case 1653357265:
                if (var1.equals("resilience")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 1698162601:
                if (var1.equals("stability")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 1897914411:
                if (var1.equals("explosive_power")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 1957247896:
                if (var1.equals("insight")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 2019384512:
                if (var1.equals("fortitude")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 2117382084:
                if (var1.equals("dexterity")) {
                    return v(var0 + ".percent") / 100.0;
                }
                break;
            case 2134260957:
                if (var1.equals("velocity")) {
                    return v(var0 + ".percent") / 100.0;
                }
        }

        return 0.0;
    }

    public static double v(String var0) {
        return SeasonTalentBalance.value(var0);
    }

    public static boolean changed(String var0) {
        int var1 = var0.indexOf(46);
        if (var1 < 0) {
            return false;
        }

        for (SeasonTalentBalance.Field var2 : SeasonTalentBalance.fields(var0.substring(0, var1))) {
            if (var2.id().equals(var0)) {
                if (Double.compare(var2.def(), v(var0)) != 0) {
                    return true;
                }

                return false;
            }
        }

        return false;
    }

    public static boolean isTalent(String var0) {
        SeasonProgress.Option var1 = SeasonProgress.OPTIONS.get(var0);
        return var1 != null && var1.kind().equals("T");
    }

    public static double configDefault(String var0, double var1) {
        Object var4 = Season3.plugin;
        if (Season3.plugin instanceof JavaPlugin) {
            JavaPlugin var3 = (JavaPlugin)var4;
            FileConfiguration var5 = var3.getConfig();
            if (var5 == null) {
                return var1;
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

    public static double resurrectionHealth(double var0) {
        return Math.min(var0, Math.max(1.0, var0 * v("resurrection.percent") / 100.0));
    }

    public static List<?> retainedEffects(List<?> var0) {
        return intValue("resurrection.retain") == 1 ? var0 : List.of();
    }

    public static int intValue(String var0) {
        return (int)Math.round(v(var0));
    }

    public static int carryLimit(Object player, Object material) {
        boolean reserves = Season3.has(player, "expanded_reserves");
        int extra = (int)Math.round(AbilityBalance.perCopy("capacity") * (double)Season3.copies(player, "capacity"));
        return switch (Season3.str(material)) {
            case "TNT" -> 128 + extra + (reserves ? AbilityBalance.intValue("expanded_reserves.tnt") : 0);
            case "COBWEB" -> 64 + extra + (reserves ? AbilityBalance.intValue("expanded_reserves.webs") : 0);
            case "EXPERIENCE_BOTTLE" -> 64 + extra + (reserves ? 0 : 0);
            case "TOTEM_OF_UNDYING" -> AbilityBalance.intValue("undying.carry") + (reserves && Season3.has(player, "undying") ? AbilityBalance.intValue("expanded_reserves.totems") : 0);
            case "ENCHANTED_GOLDEN_APPLE" -> AbilityBalance.intValue("forbidden_fruit.carry") + extra + (reserves ? AbilityBalance.intValue("expanded_reserves.apples") : 0);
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

    public static Object rebuildNetherite(Object var0, boolean var1) {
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
        double var8 = v("ancient_edge.damage");
        var1 = var1 && var8 > 0.0 && Season27Netherite.netherite(var2) && !Season27Netherite.legendary(var0);
        if (var6
            || (var1 || var7 != null)
                && (
                    !var1
                        || var7 == null
                        || !(
                            Math.abs(Season3.num(Season27Netherite.call(Season27Netherite.mod(var7), "getAmount")) - var8)
                                < 1.0E-8
                        )
                )) {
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

            if (var1) {
                Season27Netherite.call(
                    var10,
                    "addModifier",
                    Season27Netherite.attribute(),
                    Season27Netherite.modifier(
                        Season27Netherite.namespaced("spreecore:netherite_specialist_damage"),
                        var8,
                        Season27Netherite.op(),
                        Season27Netherite.group()
                    ),
                    Season27Netherite.group(),
                    Season3.stat("io.papermc.paper.datacomponent.item.attribute.AttributeModifierDisplay", "reset")
                );
            }

            Object var15 = Season27Netherite.call(var10, "build");
            Object var16 = Season27Netherite.call(var0, "clone");
            boolean var13 = !var1 && Season27Netherite.entries(var15).equals(Season27Netherite.defaults(var3));
            if (!var1 && !var13 && var2.startsWith("DIAMOND_")) {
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

    public static int rapid(int var0, Object var1) {
        return Season3.has(var1, "rapid_impact")
            ? Math.max(1, (int)Math.round(var0 * (1.0 - v("rapid_impact.percent") / 100.0)))
            : var0;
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
            List.of("Perks, infusions, talents and privileges"),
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
    }
}
