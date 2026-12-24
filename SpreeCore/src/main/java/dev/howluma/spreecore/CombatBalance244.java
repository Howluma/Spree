package dev.howluma.spreecore;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public final class CombatBalance244 {
    public static final String CART_BASE = "combat.tnt-minecart.base-cap-hearts";
    private static final String OLD_LEFT = "combat.tnt-minecart.full-hit-health-left-hearts";
    public static final String CART_RATE = "combat.tnt-minecart.bonus-hearts-per-two-victim-spree";
    public static final String SMASH_BONUS = "combat.mace.short-smash-bonus-fraction";
    public static final String SMASH_CAP = "combat.mace.short-smash-boost-cap-hearts";

    private CombatBalance244() {
    }

    static double bounded(double var0, double var2, double var4) {
        return Double.isFinite(var0) && var0 >= 0.0 && var0 <= var4 ? var0 : var2;
    }

    public static double cartBonusPoints(int var0, int var1, double var2) {
        int var4 = Math.max(0, Math.min(var0, Math.max(0, var1))) / 2;
        return var4 * 2.0 * bounded(var2, 0.5, 5.0);
    }

    public static double cartBaseHearts(FileConfiguration var0) {
        return bounded(var0.getDouble("combat.tnt-minecart.base-cap-hearts", 7.0), 7.0, 100.0);
    }

    public static double cartCapMath(int var0, int var1, double var2, double var4) {
        return 2.0 * bounded(var2, 7.0, 100.0) + cartBonusPoints(var0, var1, var4);
    }

    public static double cartCapMath(double var0, double var2, int var4, int var5, double var6, double var8, double var10) {
        return cartCapMath(var4, var5, var2, var10);
    }

    public static boolean migrateCart(FileConfiguration var0) {
        boolean var1 = false;
        if (var0.get("combat.tnt-minecart.full-hit-health-left-hearts", null) != null) {
            var0.set("combat.tnt-minecart.full-hit-health-left-hearts", null);
            var1 = true;
        }

        String var2 = "combat.tnt-minecart.cap-increase-per-victim-streak-hearts";
        if (var0.get(var2, null) != null) {
            var0.set(var2, null);
            var1 = true;
        }

        var1 |= normalize(var0, "combat.tnt-minecart.base-cap-hearts", 7.0, 100.0);
        var1 |= normalize(var0, "combat.tnt-minecart.bonus-hearts-per-two-victim-spree", 0.5, 5.0);
        String var3 = "combat.tnt-minecart.debuffer.entity-damage.modes.distance-falloff.full-damage-radius";
        if (var0.get(var3, null) == null) {
            var0.set(var3, 1.1);
            var1 = true;
        }

        String var4 = "combat.tnt-minecart.balance-revision";
        if (!(var0.get(var4, null) instanceof Number var6 && var6.intValue() >= 2146)) {
            var0.set(var4, 2146);
            var1 = true;
        }

        return var1;
    }

    public static double maceDamage(double var0, double var2, EntityDamageByEntityEvent var4, FileConfiguration var5) {
        return MaceShort245.damage(var0, var2, var4, var5);
    }

    public static String validate(String var0, Object var1) {
        double var2 = var0.equals("combat.tnt-minecart.base-cap-hearts")
            ? 100.0
            : (
                var0.equals("combat.tnt-minecart.bonus-hearts-per-two-victim-spree")
                    ? 5.0
                    : (
                        var0.equals("combat.mace.short-smash-bonus-fraction")
                            ? 1.0
                            : (var0.equals("combat.mace.short-smash-boost-cap-hearts") ? 8.0 : -1.0)
                    )
            );
        if (var2 < 0.0) {
            return null;
        } else {
            return var1 instanceof Number var4
                    && Double.isFinite(var4.doubleValue())
                    && !(var4.doubleValue() < (var0.equals("combat.mace.short-smash-boost-cap-hearts") ? 1 : 0))
                    && !(var4.doubleValue() > var2)
                ? null
                : "Enter a number from "
                    + (var0.equals("combat.mace.short-smash-boost-cap-hearts") ? 1 : 0)
                    + " to "
                    + var2
                    + ".";
        }
    }

    public static String label(String var0) {
        return switch (var0) {
            case "combat.tnt-minecart.base-cap-hearts" -> "Cart Base Damage Cap (Hearts)";
            case "combat.tnt-minecart.bonus-hearts-per-two-victim-spree" -> "Cart Bonus Hearts Per 2 Victim Spree";
            case "combat.mace.short-smash-bonus-fraction" -> "Mace Short Smash Curve Strength";
            case "combat.mace.short-smash-boost-cap-hearts" -> "Mace Short Smash Cap (After Armor Hearts)";
            default -> null;
        };
    }

    public static void backup(SpreeCorePlugin var0) {
        Path var1 = var0.getDataFolder().toPath();
        Path var2 = var1.resolve("config.yml");
        Path var3 = var1.resolve("config.pre-2.1.46.yml");

        try {
            if (Files.isRegularFile(var2) && !Files.exists(var3)) {
                Files.copy(var2, var3);
            }
        } catch (FileAlreadyExistsException var5) {
        } catch (Exception var6) {
            var0.getLogger().warning("Could not back up SpreeCore config: " + var6.getMessage());
        }
    }

    public static void migrate(SpreeCorePlugin var0) {
        FileConfiguration var1 = var0.getConfig();
        Configuration var2 = var1.getDefaults();
        boolean var3 = false;
        if (var2 != null) {
            for (String var5 : var2.getKeys(true)) {
                if (!var2.isConfigurationSection(var5) && var1.get(var5, null) == null) {
                    boolean var6 = false;

                    for (int var7 = var5.indexOf(46); var7 >= 0; var7 = var5.indexOf(46, var7 + 1)) {
                        Object var8 = var1.get(var5.substring(0, var7), null);
                        if (var8 != null && !var1.isConfigurationSection(var5.substring(0, var7))) {
                            var6 = true;
                            break;
                        }
                    }

                    if (!var6) {
                        Object var15 = var2.get(var5);
                        if (var15 != null) {
                            var1.set(var5, var15);
                            var3 = true;
                        }
                    }
                }
            }
        }

        var3 |= migrateCart(var1);
        if (!Boolean.TRUE.equals(var1.get("migrations.short-mace-245", null))) {
            var1.set("combat.mace.short-smash-bonus-fraction", 1.0);
            double var13 = var1.get("combat.mace.short-smash-boost-cap-hearts", null) instanceof Number var16
                ? var16.doubleValue()
                : 8.0;
            var1.set(
                "combat.mace.short-smash-boost-cap-hearts",
                Double.isFinite(var13) && var13 >= 1.0 && var13 <= 8.0 ? var13 : 8.0
            );
            var1.set("migrations.short-mace-245", true);
            var3 = true;
        }

        var3 |= normalize(var1, "combat.mace.short-smash-bonus-fraction", 1.0, 1.0);
        if (!(
            var1.get("combat.mace.short-smash-boost-cap-hearts", null) instanceof Number var14
                && Double.isFinite(var14.doubleValue())
                && !(var14.doubleValue() < 1.0)
                && !(var14.doubleValue() > 8.0)
        )) {
            var1.set("combat.mace.short-smash-boost-cap-hearts", 8.0);
            var3 = true;
        }

        if (var3) {
            var0.saveConfig();
            var0.getLogger()
                .info("SpreeCore config: filled missing defaults and validated new combat settings; existing values preserved.");
        }
    }

    private static boolean normalize(FileConfiguration var0, String var1, double var2, double var4) {
        if (var0.get(var1, null) instanceof Number var7
            && Double.isFinite(var7.doubleValue())
            && var7.doubleValue() >= 0.0
            && var7.doubleValue() <= var4) {
            return false;
        } else {
            var0.set(var1, var2);
            return true;
        }
    }
}
