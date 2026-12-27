package dev.howluma.spreecore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SeasonTalentBalance {
    private static final Map<String, SeasonTalentBalance.Field> FIELDS = new LinkedHashMap<>();
    private static volatile Map<String, Double> values = Map.of();
    private static final Map<UUID, String> speedSources = new HashMap<>();
    private static final Pattern TOKEN = Pattern.compile("\\{(#?)([a-z_.]+)\\}");
    private static final Pattern CHOICE = Pattern.compile("\\[([a-z_.]+)(?:>=([0-9.]+))?\\?([^|\\]]*)\\|([^\\]]*)\\]");
    private static final String[] LEVELS = {"0", "I", "II", "III", "IV", "V"};

    private static void field(String var0, String var1, double var2, double var4, double var6, double var8, String var10) {
        if (FIELDS.put(var0, new SeasonTalentBalance.Field(var0, var1, var2, var4, var6, var8, var10)) != null) {
            throw new IllegalStateException(var0);
        }
    }

    static String fmt(double var0) {
        return BigDecimal.valueOf(var0).stripTrailingZeros().toPlainString();
    }

    static double defaultValue(String id) {
        return FIELDS.get(id).def();
    }

    static double value(String var0) {
        SeasonTalentBalance.Field var1 = FIELDS.get(var0);
        if (var1 == null) {
            throw new IllegalArgumentException(var0);
        }

        Map<String, Double> var10000 = values;
        double var2 = var1.def();
        return var10000.getOrDefault(var0, AbilityBalance.configDefault(var0, var2));
    }

    public static double d(String var0, double var1, double var3) {
        return var3 + var1 * value(var0);
    }

    public static int i(String var0, double var1, double var3) {
        return (int)Math.round(d(var0, var1, var3));
    }

    public static long j(String var0, double var1, double var3) {
        return Math.round(d(var0, var1, var3));
    }

    public static float f(String var0, double var1, double var3) {
        return (float)d(var0, var1, var3);
    }

    static Path file() {
        Path var0 = SeasonProgress.settings;
        return var0 == null ? null : var0.resolveSibling("season3-talent-balance.properties");
    }

    public static void load() {
        Path var0 = file();
        if (var0 != null) {
            if (!Files.exists(var0)) {
                values = Map.of();
            } else {
                try (InputStream var1 = Files.newInputStream(var0)) {
                    Properties var2 = new Properties();
                    var2.load(var1);
                    LinkedHashMap var3 = new LinkedHashMap();

                    for (SeasonTalentBalance.Field var5 : FIELDS.values()) {
                        String var6 = var2.getProperty(var5.id());
                        if (var6 != null) {
                            try {
                                var3.put(var5.id(), var5.clamp(Double.parseDouble(var6)));
                            } catch (NumberFormatException var9) {
                                Logger.getLogger("SpreeCore").warning("Ignoring invalid talent setting " + var5.id());
                            }
                        }
                    }

                    values = Map.copyOf(var3);
                } catch (IOException | IllegalArgumentException var11) {
                    Logger.getLogger("SpreeCore")
                        .warning("Unable to load talent balance; retaining last known values: " + var11.getMessage());
                }
            }
        }
    }

    static boolean write(String var0, double var1) {
        SeasonTalentBalance.Field var3 = FIELDS.get(var0);
        Path var4 = file();
        if (var3 != null && var4 != null) {
            LinkedHashMap<String, Double> var5 = new LinkedHashMap<>(values);
            double var6 = var3.clamp(var1);
            if (var6 == AbilityBalance.configDefaultReversed(var3.def(), var0)) {
                var5.remove(var0);
            } else {
                var5.put(var0, var6);
            }

            Properties var8 = new Properties();
            var5.forEach((var1x, var2) -> var8.setProperty(var1x, fmt(var2)));
            Path var9 = null;

            try {
                Files.createDirectories(var4.getParent());
                var9 = Files.createTempFile(var4.getParent(), "talent-balance-", ".tmp");

                try (OutputStream var10 = Files.newOutputStream(var9)) {
                    var8.store(var10, "SpreeCore talent balance (percent, hearts, seconds and blocks as shown in menu)");
                }

                try {
                    Files.move(var9, var4, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException var25) {
                    Files.move(var9, var4, StandardCopyOption.REPLACE_EXISTING);
                }

                values = Map.copyOf(var5);
                return true;
            } catch (IOException var27) {
                Logger.getLogger("SpreeCore").warning("Unable to save talent balance: " + var27.getMessage());
                return false;
            } finally {
                if (var9 != null) {
                    try {
                        Files.deleteIfExists(var9);
                    } catch (IOException var23) {
                    }
                }
            }
        } else {
            return false;
        }
    }

    /**
     * Fills the numbers of a catalog text with the current balance settings, so a description always shows what applies now.
     * {@code {window}} is this ability's setting with its unit and {@code {lancer.cooldown}} is another ability's.
     * {@code {#hits}} leaves the unit out. {@code [delay?a|b]} is a when the setting is above 0 and b otherwise, and
     * {@code [step>=0.4?a|b]} compares it with a number.
     */
    static String description(String id, String text) {
        String chosen = CHOICE.matcher(text).replaceAll(match -> {
            double now = value(settingId(id, match.group(1)));
            boolean first = match.group(2) == null ? now > 0.0 : now >= Double.parseDouble(match.group(2));
            return Matcher.quoteReplacement(match.group(first ? 3 : 4));
        });
        return TOKEN.matcher(chosen).replaceAll(match -> {
            Field field = FIELDS.get(settingId(id, match.group(2)));
            double now = value(field.id());
            return Matcher.quoteReplacement(match.group(1).isEmpty() ? field.inText(now) : fmt(now));
        });
    }

    private static String settingId(String ability, String name) {
        String id = name.contains(".") ? name : ability + "." + name;
        if (!FIELDS.containsKey(id)) {
            throw new IllegalArgumentException("Unknown setting in the description of " + ability + ": " + name);
        }

        return id;
    }

    public static int legacyCooldown(String var0, int var1) {
        return var0.equals("escape_artist") ? SeasonProgress.COOLDOWNS.getOrDefault(var0, var1) : var1;
    }

    public static int escapeTicks() {
        return i("escape_artist.phase", 20.0, 0.0);
    }

    public static int additionalMending(int var0) {
        return var0 * Math.max(0, i("field_repair.multiplier", 1.0, -1.0));
    }

    public static Object speedPut(Map<UUID, Long> var0, Object var1, Object var2, String var3) {
        long var4 = System.currentTimeMillis();
        speedSources.keySet().removeIf(var3x -> var0.getOrDefault(var3x, 0L) <= var4);
        UUID var6 = (UUID)var1;
        speedSources.put(var6, var3);
        return var0.put(var6, (Long)var2);
    }

    public static double speedBonus(Object var0) {
        String var1 = speedSources.get(Season3.uuid(var0));
        if (var1 == null) {
            return 0.6;
        } else {
            return Season3.has(var0, var1) ? d(var1 + ".speed", 0.01, 0.0) : 0.0;
        }
    }

    public static void clearSpeed() {
        speedSources.clear();
    }

    static List<SeasonTalentBalance.Field> fields(String var0) {
        return FIELDS.values().stream().filter(var1 -> var1.id().startsWith(var0 + ".")).toList();
    }

    public static void shortcut(Object var0, Season3.Menu var1) {
        AbilityBalance.shortcut(var0, var1);
    }

    public static void addButton(Object var0, SeasonProgress.Option var1, String var2, int var3, Season3.Menu var4) {
        AbilityBalance.button(var0, var1, var2, var3, var4);
    }

    static void open(Object var0, SeasonProgress.Option var1, String var2, int var3) {
        if (SeasonAdmin.allowed(var0)) {
            Season3.Menu var4 = Season3.menu(var0, var1.name() + " Balance", 45);
            List var5 = fields(var1.id());
            int[] var6 = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

            for (int var7 = 0; var7 < var5.size(); var7++) {
                SeasonTalentBalance.Field var8 = (SeasonTalentBalance.Field)var5.get(var7);
                Season3.btn(
                    var4,
                    var6[var7],
                    "weight",
                    var8.label() + ": " + var8.display(value(var8.id())),
                    "PAPER",
                    List.of("Default: " + var8.display(var8.def()), "Click to edit"),
                    () -> edit(var0, var1, var2, var3, var8, value(var8.id()))
                );
            }

            Season3.btn(
                var4,
                4,
                "category_t",
                var1.name(),
                var1.material(),
                List.of("Edits apply to all players", "Current cooldowns and active timers are not reset"),
                null
            );
            Season3.btn(var4, 40, "back", "Back", "ARROW", List.of(), () -> {
                if (SeasonAdmin.allowed(var0)) {
                    SeasonSettings.editOption(var0, var1, var2, var3);
                }
            });
            Season3.show(var0, var4);
        }
    }

    static void edit(
        Object var0, SeasonProgress.Option var1, String var2, int var3, SeasonTalentBalance.Field var4, double var5
    ) {
        if (SeasonAdmin.allowed(var0)) {
            var5 = var4.clamp(var5);
            double var7 = var5;
            Season3.Menu var9 = Season3.menu(var0, var4.label(), 45);
            Season3.btn(
                var9,
                4,
                "weight",
                var4.display(var7),
                "PAPER",
                List.of(
                    "Saved: " + var4.display(value(var4.id())),
                    "Default: " + var4.display(var4.def()),
                    "Range: " + var4.display(var4.min()) + " - " + var4.display(var4.max())
                ),
                null
            );
            adjust(var9, 10, var0, var1, var2, var3, var4, var7, -10);
            adjust(var9, 12, var0, var1, var2, var3, var4, var7, -1);
            adjust(var9, 14, var0, var1, var2, var3, var4, var7, 1);
            adjust(var9, 16, var0, var1, var2, var3, var4, var7, 10);
            Season3.btn(
                var9,
                22,
                "reload",
                "Restore Default",
                "CLOCK",
                List.of(var4.display(var4.def()), "Press Save to apply"),
                () -> edit(var0, var1, var2, var3, var4, var4.def())
            );
            Season3.btn(
                var9, 36, "back", "Cancel", "ARROW", List.of("Discard unsaved changes"), () -> open(var0, var1, var2, var3)
            );
            Season3.btn(
                var9,
                44,
                "confirm",
                "Save Changes",
                "LIME_DYE",
                List.of("Apply: " + var4.display(var7), "Persists after restart"),
                () -> {
                    if (SeasonAdmin.allowed(var0)) {
                        boolean var10000 = write(var4.id(), var7);
                        AbilityBalance.afterWrite(var10000);
                        if (var10000) {
                            Season3.msg(var0, var1.name() + " - " + var4.label() + " set to " + var4.display(var7));
                            open(var0, var1, var2, var3);
                        } else {
                            Season3.msg(var0, "Unable to save talent balance; no change applied.");
                            edit(var0, var1, var2, var3, var4, var7);
                        }
                    }
                }
            );
            Season3.show(var0, var9);
        }
    }

    static void adjust(
        Season3.Menu var0,
        int var1,
        Object var2,
        SeasonProgress.Option var3,
        String var4,
        int var5,
        SeasonTalentBalance.Field var6,
        double var7,
        int var9
    ) {
        double var10 = var6.step() * var9;
        String var12 = var10 > 0.0 ? "+" : "";
        String var13 = var10 > 0.0 ? "LIME_DYE" : "RED_DYE";
        Season3.btn(
            var0,
            var1,
            var10 > 0.0 ? "plus" : "minus",
            var12 + var6.display(var10),
            var13,
            List.of("New value: " + var6.display(var6.clamp(var7 + var10))),
            () -> edit(var2, var3, var4, var5, var6, var7 + var10)
        );
    }

    static {
        field("combo_breaker.damage", "Bonus damage", 30.0, 0.0, 200.0, 1.0, "%");
        field("combo_breaker.hits", "Hits required", 3.0, 1.0, 12.0, 1.0, " hits");
        field("combo_breaker.window", "Combo window", 12.0, 0.25, 60.0, 1.0, "s");
        field("bloodlust.heal", "Healing", 4.0, 0.0, 10.0, 0.5, " hearts");
        field("bloodlust.hits", "Hits required", 4.0, 1.0, 12.0, 1.0, " hits");
        field("bloodlust.window", "Combo window", 12.0, 0.25, 60.0, 1.0, "s");
        field("momentum.damage", "Bonus damage", 45.0, 0.0, 200.0, 1.0, "%");
        field("momentum.window", "Hit window", 3.0, 0.25, 30.0, 0.25, "s");
        field("concussive_blow.duration", "Debuff duration", 5.0, 0.25, 30.0, 0.25, "s");
        field("concussive_blow.slowness", "Slowness level", 2.0, 1.0, 5.0, 1.0, "");
        field("concussive_blow.weakness", "Weakness level", 1.0, 1.0, 5.0, 1.0, "");
        field("riposte.damage", "Bonus damage", 60.0, 0.0, 200.0, 1.0, "%");
        field("riposte.window", "Hit window", 3.0, 0.25, 30.0, 0.25, "s");
        field("harpoon.damage", "True damage", 2.0, 0.0, 10.0, 0.5, " hearts");
        field("breakthrough.stun", "Shield stun duration", 4.0, 0.25, 30.0, 0.25, "s");
        field("breakthrough.hits", "Hits required", 3.0, 1.0, 12.0, 1.0, " hits");
        field("breakthrough.window", "Combo window", 12.0, 0.25, 60.0, 1.0, "s");
        field("fracture.wear", "Armor wear multiplier", 3.0, 1.0, 8.0, 1.0, "x");
        field("fracture.hits", "Hits required", 3.0, 1.0, 12.0, 1.0, " hits");
        field("fracture.window", "Combo window", 12.0, 0.25, 60.0, 1.0, "s");
        field("laceration.damage", "Total bleed damage", 2.5, 0.0, 10.0, 0.5, " hearts");
        field("laceration.hits", "Hits required", 2.0, 1.0, 12.0, 1.0, " hits");
        field("laceration.window", "Combo window", 5.0, 0.25, 30.0, 0.25, "s");
        field("laceration.duration", "Bleed duration", 4.0, 1.0, 12.0, 1.0, "s");
        field("crosswind.damage", "Bonus damage", 45.0, 0.0, 200.0, 1.0, "%");
        field("crosswind.window", "Hit window", 4.0, 0.25, 30.0, 0.25, "s");
        field("second_wind.threshold", "Trigger health", 3.0, 0.5, 10.0, 0.5, " hearts");
        field("second_wind.absorption", "Absorption", 4.0, 0.0, 20.0, 0.5, " hearts");
        field("second_wind.duration", "Duration", 10.0, 0.25, 30.0, 0.25, "s");
        field("iron_will.reduction", "Damage reduction", 20.0, 0.0, 90.0, 1.0, "%");
        field("iron_will.threshold", "Minimum hit damage", 4.0, 0.0, 10.0, 0.5, " hearts");
        field("iron_will.duration", "Duration", 5.0, 0.25, 30.0, 0.25, "s");
        field("tenacity.reduction", "Damage reduction", 15.0, 0.0, 90.0, 1.0, "%");
        field("tenacity.duration", "Duration", 4.0, 0.25, 30.0, 0.25, "s");
        field("emergency_rations.threshold", "Trigger health", 5.0, 0.5, 10.0, 0.5, " hearts");
        field("emergency_rations.speed", "Extra consumption speed (300% = 75% less time)", 300.0, 0.0, 900.0, 1.0, "%");
        field("failsafe.threshold", "Durability threshold", 15.0, 0.0, 100.0, 1.0, "%");
        field("failsafe.duration", "Protection duration", 15.0, 0.25, 60.0, 1.0, "s");
        field("field_repair.threshold", "Armor durability threshold", 25.0, 0.0, 100.0, 1.0, "%");
        field("field_repair.multiplier", "Mending multiplier", 2.0, 1.0, 6.0, 1.0, "x");
        field("field_repair.duration", "Duration", 6.0, 0.25, 30.0, 0.25, "s");
        field("escape_artist.phase", "Web phase duration", 4.0, 0.25, 10.0, 0.25, "s");
        field("repulse.threshold", "Trigger health", 4.0, 0.5, 10.0, 0.5, " hearts");
        field("repulse.radius", "Blast radius", 5.0, 1.0, 10.0, 0.5, " blocks");
        field("repulse.strength", "Knockback speed", 1.1, 0.1, 3.0, 0.1, " blocks/tick");
        field("repulse.speed", "Bonus movement speed", 40.0, 0.0, 150.0, 1.0, "%");
        field("repulse.duration", "Speed duration", 4.0, 0.25, 30.0, 0.25, "s");
        field("pursuit.speed", "Bonus movement speed", 60.0, 0.0, 150.0, 1.0, "%");
        field("pursuit.duration", "Duration", 5.5, 0.25, 30.0, 0.25, "s");
        field("aftershock.cap", "Mace damage cap", 5.0, 0.5, 15.0, 0.5, " hearts");
        field("aftershock.window", "Smash chain window", 4.0, 0.25, 15.0, 0.25, "s");
        field("cart_breach.stun", "Enemy shield disable", 5.0, 0.25, 10.0, 0.25, "s");
        field("cart_breach.through", "Damage through the shield", 50.0, 0.0, 100.0, 1.0, "%");
        field("interruption.window", "Weakened golden apples last", 4.0, 0.25, 30.0, 0.25, "s");
        field("interruption.hunger", "Golden apple hunger reduction", 75.0, 0.0, 100.0, 1.0, "%");
        field("interruption.saturation", "Golden apple saturation reduction", 75.0, 0.0, 100.0, 1.0, "%");
        field("interruption.regeneration", "Golden apple regeneration time reduction", 75.0, 0.0, 100.0, 1.0, "%");
        field("interruption.absorption", "Golden apple absorption reduction", 75.0, 0.0, 100.0, 1.0, "%");
        field("armorer.repair", "Armor repair", 8.0, 0.0, 100.0, 1.0, "%");
        field("airburst.fuse", "Remaining fuse", 0.75, 0.05, 4.0, 0.05, "s");
        field("grapple.range", "Maximum range", 24.0, 1.0, 32.0, 1.0, " blocks");
        field("grapple.speed", "Maximum pull velocity", 2.3, 0.1, 5.0, 0.1, "");
        field("grapple.base", "Base pull velocity", 0.3, 0.0, 1.0, 0.05, "");
        field("grapple.acceleration", "Pull per block", 0.16, 0.0, 0.5, 0.01, "");
        field("grapple.vertical", "Vertical speed cap", 1.25, 0.1, 3.0, 0.05, "");
        field("grapple.lift", "Upward lift", 0.25, 0.0, 1.0, 0.05, "");
        field("siphon.amount", "Saturation transferred", 6.0, 0.0, 20.0, 0.5, " points");
        field("siphon.hits", "Hits required", 3.0, 1.0, 12.0, 1.0, " hits");
        field("siphon.window", "Combo window", 10.0, 0.25, 60.0, 1.0, "s");
        field("seismic_landing.fall", "Required fall distance", 5.0, 1.0, 20.0, 0.5, " blocks");
        field("seismic_landing.radius", "Shockwave radius", 4.0, 1.0, 8.0, 0.5, " blocks");
        field("seismic_landing.damage", "Maximum raw damage", 2.5, 0.5, 10.0, 0.5, " hearts");
        field("agility.percent", "Movement speed", 2.0, 0.0, 100.0, 1.0, "%");
        field("power.percent", "Melee damage", 2.0, 0.0, 100.0, 1.0, "%");
        field("fortitude.percent", "Incoming damage reduction", 2.0, 0.0, 20.0, 1.0, "%");
        field("dexterity.percent", "Attack speed", 3.0, 0.0, 100.0, 1.0, "%");
        field("stability.percent", "Knockback resistance", 4.0, 0.0, 20.0, 1.0, "%");
        field("restoration.percent", "Healing received", 5.0, 0.0, 100.0, 1.0, "%");
        field("endurance.percent", "Exhaustion reduction", 5.0, 0.0, 20.0, 1.0, "%");
        field("efficiency.percent", "Mining speed", 5.0, 0.0, 100.0, 1.0, "%");
        field("preservation.percent", "Durability preservation", 5.0, 0.0, 20.0, 1.0, "%");
        field("insight.percent", "Experience gained", 5.0, 0.0, 100.0, 1.0, "%");
        field("alchemy.percent", "Beneficial potion duration", 5.0, 0.0, 100.0, 1.0, "%");
        field("leech.percent", "Melee damage returned as health", 6.0, 0.0, 100.0, 1.0, "%");
        field("leech.max", "Most copies that count", 5.0, 1.0, 15.0, 1.0, "");
        field("piercing.percent", "Extra melee damage to absorption", 10.0, 0.0, 100.0, 1.0, "%");
        field("explosive_power.percent", "Explosion damage", 5.0, 0.0, 100.0, 1.0, "%");
        field("recovery.percent", "Talent cooldown reduction", 7.0, 0.0, 20.0, 1.0, "%");
        field("scale.percent", "Player scale reduction", 6.0, 0.0, 20.0, 1.0, "%");
        field("scale.max", "Most copies that count", 3.0, 1.0, 15.0, 1.0, "");
        field("swiftness.percent", "Sneaking and land-crawling speed", 8.0, 0.0, 100.0, 1.0, "%");
        field("consumption.percent", "Eating/drinking speed", 5.0, 0.0, 100.0, 1.0, "%");
        field("guard_recovery.seconds", "Shield stun reduction", 0.5, 0.0, 5.0, 0.05, "s");
        field("guard_recovery.max", "Most copies that count", 2.0, 1.0, 15.0, 1.0, "");
        field("velocity.percent", "Projectile velocity", 4.0, 0.0, 100.0, 1.0, "%");
        field("impact.percent", "Melee knockback", 3.0, 0.0, 100.0, 1.0, "%");
        field("vitality.hearts", "Maximum health", 0.5, 0.0, 5.0, 0.5, " hearts");
        field("reach.blocks", "Melee reach", 0.05, 0.0, 0.3, 0.01, " blocks");
        field("capacity.items", "Stack and carry allowance", 2.0, 0.0, 32.0, 1.0, " items");
        field("fleetfoot.level", "Speed level", 1.0, 1.0, 5.0, 1.0, "");
        field("invigorated.level", "Haste level", 1.0, 1.0, 5.0, 1.0, "");
        field("regeneration.level", "Regeneration level", 1.0, 1.0, 5.0, 1.0, "");
        field("phoenix.level", "Fire Resistance level", 1.0, 1.0, 5.0, 1.0, "");
        field("fortunate.level", "Luck level", 5.0, 1.0, 5.0, 1.0, "");
        field("weaver.level", "Weaving level", 1.0, 1.0, 5.0, 1.0, "");
        field("overflow.cap", "Maximum absorption", 2.0, 0.0, 10.0, 0.5, " hearts");
        field("golden_aegis.bonus", "Extra absorption", 1.0, 0.0, 10.0, 0.5, " hearts");
        field("unburdened.percent", "Reduced item-use slowdown", 35.0, 0.0, 60.0, 1.0, "%");
        field("catalyst.percent", "Beneficial splash intensity", 100.0, 0.0, 100.0, 1.0, "%");
        field("bastion.angle", "Total additional blocking angle", 30.0, 0.0, 180.0, 1.0, " degrees");
        field("deep_reserve.reserve", "Extra saturation capacity", 10.0, 0.0, 40.0, 1.0, " points");
        field("resolve.percent", "Maximum damage reduction", 25.0, 0.0, 90.0, 1.0, "%");
        field("resolve.start_at", "Health where reduction begins", 50.0, 1.0, 100.0, 1.0, "%");
        field("resolve.max_at", "Health for maximum reduction", 20.0, 0.0, 99.0, 1.0, "%");
        field("free_spirit.step", "Extra step height", 0.4, 0.0, 1.5, 0.05, " blocks");
        field("free_spirit.control", "Airborne control bonus", 100.0, 0.0, 300.0, 1.0, "%");
        field("vital_exchange.hunger", "Hunger restored", 20.0, 0.0, 20.0, 1.0, " points");
        field("vital_exchange.saturation", "Saturation restored", 10.0, 0.0, 20.0, 0.5, " points");
        field("sixth_sense.duration", "Health display duration", 8.0, 1.0, 60.0, 0.25, "s");
        field("reflex.delay", "Shield raising delay", 0.0, 0.0, 2.0, 0.25, "s");
        field("onslaught.percent", "Critical damage while sprinting", 50.0, 0.0, 100.0, 1.0, "%");
        field("windrunner.percent", "Self wind charge propulsion", 25.0, 0.0, 100.0, 1.0, "%");
        field("flame_rod.duration", "Fire duration", 4.0, 0.0, 15.0, 0.25, "s");
        field("flame_rod.fuse", "TNT fuse duration", 4.0, 0.25, 3600.0, 0.25, "s");
        field("flame_rod.ignitions", "Maximum TNT ignitions per bobber cast", 1.0, 1.0, 16.0, 1.0, "");
        field("flame_rod.tolerance", "Bobber collision tolerance", 0.5, 0.05, 0.7, 0.05, " blocks");
        field("flame_rod.players", "Ignite enemy players", 1.0, 0.0, 1.0, 1.0, " (1=yes)");
        field("resurrection.percent", "Maximum health restored on pop", 100.0, 0.0, 100.0, 1.0, "%");
        field("resurrection.retain", "Retain beneficial potion effects", 1.0, 0.0, 1.0, 1.0, " (1=yes)");
        field("executioner.percent", "Bonus melee damage", 25.0, 0.0, 200.0, 1.0, "%");
        field("executioner.threshold", "Target health threshold", 50.0, 0.0, 100.0, 1.0, "%");
        field("sunder.duration", "Extra shield stun", 1.0, 0.0, 10.0, 0.25, "s");
        field("scavenger.percent", "Conservation chance", 15.0, 0.0, 100.0, 1.0, "%");
        field("rebound.propulsion", "Own TNT propulsion bonus", 35.0, 0.0, 200.0, 1.0, "%");
        field("disruptor.percent", "Armor toughness ignored", 75.0, 0.0, 100.0, 1.0, "%");
        field("disruptor.defense", "Armor points ignored", 15.0, 0.0, 100.0, 1.0, "%");
        field("bulwark.percent", "Extra absorption protection", 50.0, 0.0, 200.0, 1.0, "%");
        field("mace_wielder.cap", "Damage cap", 7.0, 0.0, 30.0, 0.5, " hearts");
        field("mace_wielder.cooldown", "Smash cooldown", 60.0, 1.0, 300.0, 0.25, "s");
        field("heavy_impact.percent", "Ordinary mace damage retained", 65.0, 0.0, 100.0, 1.0, "%");
        field("rapid_impact.percent", "Smash cooldown reduction", 50.0, 0.0, 95.0, 1.0, "%");
        field("tnt_user.cap", "Damage cap", 9.0, 0.0, 30.0, 0.5, " hearts");
        field("unrestrained.falloff", "Damage lost at the blast's edge", 40.0, 0.0, 100.0, 1.0, "%");
        field("ricochet.percent", "Bounce speed retained", 75.0, 0.0, 150.0, 1.0, "%");
        field("demolitionist.cap", "Starting cart damage cap", 6.0, 0.0, 30.0, 0.5, " hearts");
        field("overload.percent", "Outer explosion damage bonus", 25.0, 0.0, 200.0, 1.0, "%");
        field("spear_mastery.cap", "Default spear cap", 3.0, 0.5, 20.0, 0.25, " hearts");
        field("spear_mastery.wear", "Armor wear per spear hit", 1.0, 1.0, 20.0, 1.0, " durability");
        field("ancient_edge.damage", "Extra weapon damage", 0.5, 0.0, 5.0, 0.1, " damage");
        field("heavy_draw.level", "Highest Punch level", 1.0, 1.0, 5.0, 1.0, "");
        field("undying.carry", "Base totem carry limit", 1.0, 1.0, 16.0, 1.0, " items");
        field("forbidden_fruit.carry", "Base enchanted apple allowance", 4.0, 1.0, 64.0, 1.0, " items");
        field("forbidden_fruit.duration", "Apple effect duration", 60.0, 1.0, 300.0, 0.25, "s");
        field("forbidden_fruit.cooldown", "Wait between apples", 30.0, 1.0, 300.0, 1.0, "s");
        field("ambrosia.duration", "Apple effect duration", 120.0, 1.0, 300.0, 0.25, "s");
        field("lancer.cooldown", "Lunge cooldown", 15.0, 1.0, 120.0, 0.25, "s");
        field("vanguard.cooldown", "Lunge cooldown", 7.5, 1.0, 120.0, 0.25, "s");
        field("toxicologist.duration", "Tipped arrow duration", 5.0, 1.0, 60.0, 0.25, "s");
        field("toxicologist.carry", "Carry limit per tipped arrow type", 16.0, 1.0, 512.0, 1.0, " items");
        field("potency.duration", "Tipped arrow duration", 10.0, 1.0, 60.0, 0.25, "s");
        field("expanded_reserves.tnt", "Extra TNT", 64.0, 0.0, 512.0, 1.0, " items");
        field("expanded_reserves.webs", "Extra cobwebs", 64.0, 0.0, 512.0, 1.0, " items");
        field("expanded_reserves.arrows", "Extra tipped arrows of each type", 16.0, 0.0, 512.0, 1.0, " items");
        field("expanded_reserves.totems", "Extra totems", 1.0, 0.0, 16.0, 1.0, " items");
        field("expanded_reserves.apples", "Extra enchanted apples", 2.0, 0.0, 32.0, 1.0, " items");
        field("tidewalker.cooldown", "Riptide cooldown", 30.0, 1.0, 300.0, 0.25, "s");
        field("fieldcraft.blocks", "Block interaction reach", 0.1, 0.0, 0.5, 0.01, " blocks");
        field("resilience.percent", "Harmful potion duration reduction", 5.0, 0.0, 30.0, 1.0, "%");
        field("blast_guard.percent", "Explosion damage reduction", 4.0, 0.0, 30.0, 1.0, "%");
        field("attrition.percent", "Extra armor and shield wear", 2.0, 0.0, 20.0, 1.0, "%");
        field("quickload.percent", "Bow and crossbow charge time reduction", 4.0, 0.0, 20.0, 1.0, "%");
        field("precision.percent", "Additional ordinary melee critical damage", 4.0, 0.0, 30.0, 1.0, "%");
        field("airburst.stun", "Enemy shield disable", 2.0, 0.25, 10.0, 0.25, "s");
        field("webbreaker.launch", "Minimum upward velocity", 0.95, 0.1, 2.0, 0.05, " blocks/tick");
        field("webbreaker.clearance", "Web clearance above player", 1.5, 0.0, 4.0, 0.25, " blocks");
        field("ballistic_demolition.cap", "Flaming projectile minecart damage cap", 8.0, 0.0, 30.0, 0.5, " hearts");
        field("shield_bash.distance", "Dash distance", 3.5, 0.5, 8.0, 0.25, " blocks");
        field("shield_bash.speed", "Forward speed", 0.9, 0.2, 2.0, 0.05, " blocks/tick");
        field("shield_bash.damage", "Raw damage per enemy", 1.5, 0.0, 10.0, 0.5, " hearts");
        field("shield_bash.slow", "Movement reduction", 50.0, 0.0, 95.0, 1.0, "%");
        field("shield_bash.jump", "Jump strength reduction", 100.0, 0.0, 100.0, 1.0, "%");
        field("shield_bash.duration", "Debuff duration", 3.0, 0.25, 10.0, 0.25, "s");
        field("shield_bash.cooldown", "Ability cooldown", 12.0, 1.0, 300.0, 0.25, "s");
        field("gust_chain.window", "Second throw window", 3.0, 0.25, 10.0, 0.25, "s");
        field("gust_chain.strength", "Directed launch impulse", 1.1, 0.1, 3.0, 0.05, " blocks/tick");
        field("gust_chain.max_speed", "Safety speed cap", 3.5, 0.5, 8.0, 0.25, " blocks/tick");
        field("gust_chain.cooldown", "Ability cooldown", 12.0, 1.0, 300.0, 0.25, "s");
        FIELDS.remove("airburst.fuse");
        field("ricochet.ground_restitution", "Ground impact rebound", 60.0, 0.0, 100.0, 1.0, "%");
        field("ricochet.ground_momentum", "Forward momentum lift", 20.0, 0.0, 50.0, 1.0, "%");
        field("ricochet.ground_retention", "Minimum ground speed retained", 88.0, 0.0, 100.0, 1.0, "%");
        field("ricochet.ground_cap", "Maximum custom upward speed", 0.48, 0.1, 0.85, 0.01, "");
    }

    record Field(String id, String label, double def, double min, double max, double step, String unit) {
        double clamp(double var1) {
            return !Double.isFinite(var1)
                ? this.def
                : Math.max(this.min, Math.min(this.max, Math.round(var1 * 1000.0) / 1000.0));
        }

        String display(double var1) {
            return RawDamageDisplay.format(this.label, var1, this.unit);
        }

        /** Like {@link #display}, but reads well inside a sentence: effect levels in Roman numerals and "1 heart", not "1 hearts". */
        String inText(double now) {
            if (this.unit.isEmpty() && this.label.endsWith("level") && now == Math.rint(now) && now >= 0.0 && now < LEVELS.length) {
                return LEVELS[(int)now];
            }

            String shown = this.display(now);
            return shown.matches("1 [a-z]+s") ? shown.substring(0, shown.length() - 1) : shown;
        }
    }
}
