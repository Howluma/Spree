package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

public final class LegendaryLore1866 {
    private static final String AQUA = "legendary.weapons.aquafier.";
    private static final String STORM = "legendary.weapons.stormbreaker.";

    private LegendaryLore1866() {
    }

    public static List<String> aquafier(List<String> var0, Object var1, int var2, Object var3, boolean var4) {
        if (!id(var1).equals("aquafier")) {
            return var0;
        }

        ConfigurationSection var5 = config(var3);
        List var6 = header();
        double var7 = decimal(var5, "legendary.weapons.aquafier.", "hydrokinetic-max-bonus-hearts", 5.0, 0.0, 5.0);
        section(
            var6,
            var2,
            0,
            "&3",
            "HYDROKINETIC",
            "Passive",
            "&7Movement speed increases melee damage",
            "&7Up to &b+" + hearts(var7) + " &7bonus before armor"
        );
        section(
            var6,
            var2,
            integer(var5, "legendary.weapons.aquafier.", "riptide-unlock", 5, 0, 100),
            "&3",
            "RIPTIDE",
            "Offhand",
            "&7Dash in the direction you are looking",
            "&7Deals &b"
                + hearts(decimal(var5, "legendary.weapons.aquafier.", "riptide-damage-hearts", 1.0, 0.0, 10.0))
                + " &7true damage on contact",
            "&7Knocks foes back; prevents dash fall damage",
            "&8Cooldown: &f" + integer(var5, "legendary.weapons.aquafier.", "riptide-cooldown-seconds", 15, 1, 600) + "s"
        );
        section(
            var6,
            var2,
            integer(var5, "legendary.weapons.aquafier.", "slipstream-unlock", 10, 0, 100),
            "&3",
            "SLIPSTREAM",
            "Passive",
            "&7Hit an enemy in melee within &b"
                + integer(var5, "legendary.weapons.aquafier.", "slipstream-window-seconds", 3, 1, 10)
                + "s &7of Riptide",
            "&7Grants &b1 extra dash &7during its cooldown",
            "&7Press &fOffhand &7again to use it"
        );
        boolean var9 = var5 == null || var5.getBoolean("legendary.weapons.aquafier.maelstrom-absorb-water", true);
        section(
            var6,
            var2,
            integer(var5, "legendary.weapons.aquafier.", "maelstrom-unlock", 15, 0, 100),
            "&3",
            "MAELSTROM",
            "Sneak + Offhand",
            "&7Vortex: &b"
                + fmt(decimal(var5, "legendary.weapons.aquafier.", "maelstrom-radius-blocks", 5.0, 1.0, 8.0))
                + "-block radius &7for &f"
                + integer(var5, "legendary.weapons.aquafier.", "maelstrom-duration-seconds", 3, 1, 10)
                + "s",
            "&7Pulls foes, TNT, projectiles, items and carts",
            var9 ? "&7Absorbs nearby water, then bursts outward" : "&7Finishes with an outward burst",
            "&7Burst: &b"
                + hearts(decimal(var5, "legendary.weapons.aquafier.", "maelstrom-damage-hearts", 2.0, 0.0, 10.0))
                + " &7true damage and knockback",
            "&8Range: &f"
                + fmt(decimal(var5, "legendary.weapons.aquafier.", "maelstrom-range-blocks", 15.0, 1.0, 32.0))
                + " blocks &8| Cooldown: &f"
                + integer(var5, "legendary.weapons.aquafier.", "maelstrom-cooldown-seconds", 45, 1, 600)
                + "s"
        );
        finish(var6, var4);
        return var6;
    }

    public static List<String> storm(Object var0, int var1) {
        return storm(var0, var1, false);
    }

    private static List<String> storm(Object var0, int var1, boolean var2) {
        ConfigurationSection var3 = config(var0);
        List var4 = header();
        double var5 = stormDouble(var3, "static-momentum-bonus-damage", 3.0, 0.0, 20.0) / 2.0;
        section(
            var4,
            var1,
            0,
            "&6",
            "STATIC MOMENTUM",
            "Passive",
            "&7Sprint &e"
                + fmt(stormDouble(var3, "static-momentum-distance-blocks", 10.0, 2.0, 50.0))
                + " blocks &7to charge your next melee hit",
            "&7Adds &e+" + hearts(var5) + " &7bonus before armor",
            "&8Charge: &f"
                + stormInt(var3, "static-momentum-charge-expiry-seconds", 8, 1, 60)
                + "s &8| Cooldown: &f"
                + stormInt(var3, "static-momentum-cooldown-seconds", 4, 0, 60)
                + "s"
        );
        section(
            var4,
            var1,
            stormInt(var3, "thunderclap-unlock", 5, 0, 100),
            "&6",
            "THUNDERCLAP",
            "Offhand",
            "&7Unleash a shockwave within &e" + fmt(stormDouble(var3, "thunderclap-radius-blocks", 4.0, 1.0, 12.0)) + " blocks",
            "&7Deals &e" + hearts(stormDouble(var3, "thunderclap-damage-hearts", 2.0, 0.0, 20.0)) + " &7true damage",
            "&7Launches enemies back with strong knockback",
            "&8Cooldown: &f" + stormInt(var3, "thunderclap-cooldown-seconds", 35, 1, 300) + "s"
        );
        section(
            var4,
            var1,
            stormInt(var3, "stormbrand-unlock", 10, 0, 100),
            "&6",
            "STORMBRAND",
            "Passive",
            "&7Charged hits mark an enemy for &e" + stormInt(var3, "stormbrand-duration-seconds", 5, 1, 30) + "s",
            "&7If they hit you: &e" + hearts(stormDouble(var3, "stormbrand-damage-hearts", 1.0, 0.0, 10.0)) + " &7true damage",
            "&7Discharges once and knocks them back",
            "&8Cooldown: &f" + stormInt(var3, "stormbrand-per-target-cooldown-seconds", 7, 1, 60) + "s &8per target"
        );
        section(
            var4,
            var1,
            stormInt(var3, "tempest-unlock", 15, 0, 100),
            "&6",
            "TEMPEST",
            "Sneak + Offhand",
            "&7Storm follows you for &e"
                + stormInt(var3, "tempest-duration-seconds", 8, 1, 30)
                + "s &7within &e"
                + fmt(stormDouble(var3, "tempest-radius-blocks", 7.0, 2.0, 20.0))
                + " blocks",
            "&7Targets all nearby foes every &e"
                + fmt(stormInt(var3, "tempest-strike-interval-ticks", 40, 10, 120) / 20.0)
                + "s",
            "&7Each strike: &e" + hearts(stormDouble(var3, "tempest-strike-damage-hearts", 1.0, 0.0, 10.0)) + " &7true damage",
            "&8Warning: &f" + fmt(stormInt(var3, "tempest-warning-ticks", 15, 5, 30) / 20.0) + "s &8| No hit cap",
            "&8Cooldown: &f" + stormInt(var3, "tempest-cooldown-seconds", 75, 1, 600) + "s"
        );
        finish(var4, var2);
        return var4;
    }

    public static List<String> createdStorm(Object var0, Object var1, boolean var2) {
        return id(var0).equals("stormbreaker") ? storm(var1, 0, var2) : null;
    }

    private static List<String> header() {
        ArrayList var0 = new ArrayList();
        line(var0, "&8&lLEGENDARY &8| &7Ability Progression");
        line(var0, "&8&m----------------------------");
        return var0;
    }

    private static void section(List<String> var0, int var1, int var2, String var3, String var4, String var5, String... var6) {
        line(var0, "");
        line(var0, var3 + "&l" + var4 + " &8| " + (var5.equals("Passive") ? "&7" : "&f") + var5 + " &8[" + var2 + "]");
        if (Math.max(0, var1) < var2) {
            line(var0, "&8&lLOCKED &8| &7Unlocks at &f" + var2 + " &7Spree");
        } else {
            String[] var10 = var6;
            int var9 = var6.length;

            for (int var8 = 0; var8 < var9; var8++) {
                String var7 = var10[var8];
                line(var0, var7);
            }
        }
    }

    private static void finish(List<String> var0, boolean var1) {
        if (var1) {
            line(var0, "");
            line(var0, "&8Test Copy");
        }
    }

    private static void line(List<String> var0, String var1) {
        var0.add(LegendaryNamePalette.loreLine(var1));
    }

    private static String id(Object var0) {
        if (var0 == null) {
            return "";
        }

        String var1 = String.valueOf(var0);

        try {
            var1 = String.valueOf(var0.getClass().getField("id").get(var0));
        } catch (ReflectiveOperationException var2) {
        }

        return var1.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").replace(" ", "");
    }

    private static ConfigurationSection config(Object var0) {
        if (var0 instanceof ConfigurationSection var1) {
            return var1;
        } else if (var0 instanceof JavaPlugin var2) {
            return var2.getConfig();
        } else {
            if (var0 != null) {
                for (Class var3 = var0.getClass(); var3 != null; var3 = var3.getSuperclass()) {
                    try {
                        Field var4 = var3.getDeclaredField("plugin");
                        var4.setAccessible(true);
                        Object var5 = var4.get(var0);
                        if (var5 instanceof JavaPlugin var6) {
                            return var6.getConfig();
                        }

                        if (var5 instanceof ConfigurationSection var7) {
                            return var7;
                        }
                    } catch (NoSuchFieldException var8) {
                        continue;
                    } catch (ReflectiveOperationException | SecurityException var9) {
                    }
                    break;
                }
            }

            return null;
        }
    }

    private static int integer(ConfigurationSection var0, String var1, String var2, int var3, int var4, int var5) {
        int var6 = var0 == null ? var3 : var0.getInt(var1 + var2, var3);
        return Math.max(var4, Math.min(var5, var6));
    }

    private static double decimal(ConfigurationSection var0, String var1, String var2, double var3, double var5, double var7) {
        double var9 = var0 == null ? var3 : var0.getDouble(var1 + var2, var3);
        if (!Double.isFinite(var9)) {
            var9 = var3;
        }

        return Math.max(var5, Math.min(var7, var9));
    }

    private static int stormInt(ConfigurationSection var0, String var1, int var2, int var3, int var4) {
        return LegendaryTune1854.stormInt(integer(var0, "legendary.weapons.stormbreaker.", var1, var2, var3, var4), var1);
    }

    private static double stormDouble(ConfigurationSection var0, String var1, double var2, double var4, double var6) {
        return LegendaryTune1854.stormDouble(decimal(var0, "legendary.weapons.stormbreaker.", var1, var2, var4, var6), var1);
    }

    private static String fmt(double var0) {
        return BigDecimal.valueOf(var0).stripTrailingZeros().toPlainString();
    }

    private static String hearts(double var0) {
        return fmt(var0) + (var0 == 1.0 ? " heart" : " hearts");
    }
}
