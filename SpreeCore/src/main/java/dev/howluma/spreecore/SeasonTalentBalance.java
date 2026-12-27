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
    private static final Map<String, String> DESCRIPTIONS = new HashMap<>();
    private static final Pattern TOKEN = Pattern.compile("\\{([a-z_.]+)\\}");
    private static final Pattern COOLDOWN = Pattern.compile("; [0-9]+s cooldown$");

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

    public static String description(String var0, String var1) {
        String var2 = DESCRIPTIONS.get(var0);
        if (var2 == null) {
            return var1;
        }

        boolean var3 = FIELDS.keySet()
            .stream()
            .anyMatch(var1x -> var1x.startsWith(var0 + ".") && AbilityBalance.changed(var1x));
        if (!var3) {
            return var1;
        }

        Matcher var4 = TOKEN.matcher(var2);
        StringBuilder var5 = new StringBuilder();

        while (var4.find()) {
            String var6 = var0 + "." + var4.group(1);
            SeasonTalentBalance.Field var7 = FIELDS.get(var6);
            String var8 = var7 == null ? var4.group() : var7.display(value(var6));
            if (var4.group(1).equals("hits")) {
                var8 = fmt(value(var6));
            }

            var4.appendReplacement(var5, Matcher.quoteReplacement(var8));
        }

        var4.appendTail(var5);
        Matcher var9 = COOLDOWN.matcher(var1);
        if (var9.find() & AbilityBalance.isTalent(var0)) {
            var5.append(var9.group());
        }

        return var5.toString();
    }

    public static int legacyCooldown(String var0, int var1) {
        return var0.equals("escape_artist") ? SeasonProgress.COOLDOWNS.getOrDefault(var0, var1) : var1;
    }

    public static int escapeTicks(int var0) {
        return values.containsKey("escape_artist.phase") ? i("escape_artist.phase", 20.0, 0.0) : var0;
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
        DESCRIPTIONS.put(
            "combo_breaker", "{hits} consecutive melee hits within {window} without retaliation deal {damage} more damage"
        );
        DESCRIPTIONS.put("bloodlust", "{hits} fully charged hits within {window} heal {heal}");
        DESCRIPTIONS.put("momentum", "Melee after self propulsion within {window} deals {damage} extra damage");
        DESCRIPTIONS.put(
            "concussive_blow",
            "Fully charged critical axe hit inflicts Slowness {slowness} and Weakness {weakness} for {duration}"
        );
        DESCRIPTIONS.put("riposte", "Melee within {window} of blocking deals {damage} more damage");
        DESCRIPTIONS.put("harpoon", "Hooking an enemy deals {damage} true damage");
        DESCRIPTIONS.put("breakthrough", "{hits} consecutive blocked sword hits within {window} stun shield for {stun}");
        DESCRIPTIONS.put("fracture", "{hits} fully charged hits within {window} apply {wear} armor wear");
        DESCRIPTIONS.put("laceration", "{hits} critical hits in {window} cause {damage} bleed damage over {duration}");
        DESCRIPTIONS.put(
            "crosswind", "Melee within {window} after displacing target with wind charge deals {damage} more damage"
        );
        DESCRIPTIONS.put("second_wind", "Cross below {threshold} to gain {absorption} absorption for {duration}");
        DESCRIPTIONS.put(
            "iron_will", "A hit of {threshold} or more deals {reduction} less, as does all damage for the next {duration}"
        );
        DESCRIPTIONS.put("tenacity", "Shield stun grants {reduction} damage reduction for {duration}");
        DESCRIPTIONS.put("emergency_rations", "Below {threshold}, gain {speed} extra consumption speed on the next consumable");
        DESCRIPTIONS.put("failsafe", "Armor below {threshold} durability is protected for {duration}");
        DESCRIPTIONS.put(
            "field_repair", "XP bottle at armor durability below {threshold} grants {multiplier} Mending for {duration}"
        );
        DESCRIPTIONS.put("escape_artist", "Phase lowest cobweb layer for {phase}");
        DESCRIPTIONS.put(
            "repulse",
            "Dropping below {threshold} throws enemies within {radius} away from you and grants {speed} speed for {duration}"
        );
        DESCRIPTIONS.put("pursuit", "Disable shield to gain {speed} base movement speed for {duration}");
        DESCRIPTIONS.put(
            "aftershock",
            "Wind Burst I while held; {cap} mace damage cap; successful smash chains within {window} do not reapply cooldown"
        );
        DESCRIPTIONS.put("cart_breach", "When an enemy blocks your TNT minecart blast, disable their shield for {stun} and {through} of the damage goes through");
        DESCRIPTIONS.put(
            "interruption",
            "Hitting a player who is eating a golden apple makes their golden apples give {hunger} less hunger, {saturation} less saturation, {regeneration} less regeneration time and {absorption} less absorption for {window}"
        );
        DESCRIPTIONS.put("armorer", "Kill repairs {repair} of each worn armor piece");
        DESCRIPTIONS.put("airburst", "Sneak reel airborne TNT to shorten fuse to {fuse}");
        DESCRIPTIONS.put(
            "grapple",
            "Sneak reel solid-block anchored bobber within {range}; pull velocity cap {speed}, vertical cap {vertical}"
        );
        DESCRIPTIONS.put("siphon", "{hits} charged melee hits in {window} steal up to {amount} saturation");
        DESCRIPTIONS.put(
            "seismic_landing",
            "Land after falling {fall} to knock back visible enemies within {radius}; up to {damage}, falling with distance"
        );
        field("agility.percent", "Movement speed", 2.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("agility", "Movement speed: {percent} per selection");
        field("power.percent", "Melee damage", 2.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("power", "Melee damage: {percent} per selection");
        field("fortitude.percent", "Incoming damage reduction", 2.0, 0.0, 20.0, 1.0, "%");
        DESCRIPTIONS.put("fortitude", "Incoming damage reduction: {percent} per selection");
        field("dexterity.percent", "Attack speed", 3.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("dexterity", "Attack speed: {percent} per selection");
        field("stability.percent", "Knockback resistance", 4.0, 0.0, 20.0, 1.0, "%");
        DESCRIPTIONS.put("stability", "Knockback resistance: {percent} per selection");
        field("restoration.percent", "Healing received", 5.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("restoration", "Healing received: {percent} per selection");
        field("endurance.percent", "Exhaustion reduction", 5.0, 0.0, 20.0, 1.0, "%");
        DESCRIPTIONS.put("endurance", "Exhaustion reduction: {percent} per selection");
        field("efficiency.percent", "Mining speed", 5.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("efficiency", "Mining speed: {percent} per selection");
        field("preservation.percent", "Durability preservation", 5.0, 0.0, 20.0, 1.0, "%");
        DESCRIPTIONS.put("preservation", "Durability preservation: {percent} per selection");
        field("insight.percent", "Experience gained", 5.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("insight", "Experience gained: {percent} per selection");
        field("alchemy.percent", "Beneficial potion duration", 5.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("alchemy", "Beneficial potion duration: {percent} per selection");
        field("leech.percent", "Melee damage returned as health", 6.0, 0.0, 100.0, 1.0, "%");
        field("leech.max", "Most copies that count", 5.0, 1.0, 15.0, 1.0, "");
        field("piercing.percent", "Extra melee damage to absorption", 10.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("piercing", "Ordinary melee hits deal {percent} more damage to absorption hearts per selection");
        DESCRIPTIONS.put("leech", "Ordinary melee hits on players heal {percent} of the damage dealt per selection; up to {max} copies");
        field("explosive_power.percent", "Explosion damage", 5.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("explosive_power", "Explosion damage: {percent} per selection");
        field("recovery.percent", "Talent cooldown reduction", 7.0, 0.0, 20.0, 1.0, "%");
        DESCRIPTIONS.put("recovery", "Talent cooldown reduction: {percent} per selection");
        field("scale.percent", "Player scale reduction", 6.0, 0.0, 20.0, 1.0, "%");
        field("scale.max", "Most copies that count", 3.0, 1.0, 15.0, 1.0, "");
        field("swiftness.percent", "Sneaking and land-crawling speed", 8.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("swiftness", "Sneaking and land-crawling speed: {percent} per selection");
        field("consumption.percent", "Eating/drinking speed", 5.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("consumption", "Eating/drinking speed: {percent} per selection");
        field("guard_recovery.seconds", "Shield stun reduction", 0.5, 0.0, 5.0, 0.05, "s");
        field("guard_recovery.max", "Most copies that count", 2.0, 1.0, 15.0, 1.0, "");
        field("velocity.percent", "Projectile velocity", 4.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("velocity", "Projectile velocity: {percent} per selection");
        field("impact.percent", "Melee knockback", 3.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("impact", "Melee knockback: {percent} per selection");
        field("vitality.hearts", "Maximum health", 0.5, 0.0, 5.0, 0.5, " hearts");
        DESCRIPTIONS.put("vitality", "+{hearts} maximum health per selection");
        field("reach.blocks", "Melee reach", 0.05, 0.0, 0.3, 0.01, " blocks");
        DESCRIPTIONS.put("reach", "+{blocks} melee reach per selection");
        field("capacity.items", "Stack and carry allowance", 2.0, 0.0, 32.0, 1.0, " items");
        DESCRIPTIONS.put("capacity", "+{items} eligible stack size and carry allowance per selection; shift-right transfer");
        field("fleetfoot.level", "Speed level", 1.0, 1.0, 5.0, 1.0, "");
        DESCRIPTIONS.put("fleetfoot", "Permanent Speed level {level}");
        field("invigorated.level", "Haste level", 1.0, 1.0, 5.0, 1.0, "");
        DESCRIPTIONS.put("invigorated", "Permanent Haste level {level}");
        field("regeneration.level", "Regeneration level", 1.0, 1.0, 5.0, 1.0, "");
        DESCRIPTIONS.put("regeneration", "Permanent Regeneration level {level}");
        field("phoenix.level", "Fire Resistance level", 1.0, 1.0, 5.0, 1.0, "");
        DESCRIPTIONS.put("phoenix", "Permanent Fire Resistance level {level}");
        field("fortunate.level", "Luck level", 5.0, 1.0, 5.0, 1.0, "");
        DESCRIPTIONS.put("fortunate", "Permanent Luck level {level}");
        field("weaver.level", "Weaving level", 1.0, 1.0, 5.0, 1.0, "");
        DESCRIPTIONS.put("weaver", "Permanent Weaving level {level}");
        field("overflow.cap", "Maximum absorption", 2.0, 0.0, 10.0, 0.5, " hearts");
        DESCRIPTIONS.put("overflow", "Excess healing becomes up to {cap} absorption; stacks with golden apples");
        field("golden_aegis.bonus", "Extra absorption", 1.0, 0.0, 10.0, 0.5, " hearts");
        DESCRIPTIONS.put("golden_aegis", "Golden apples grant {bonus} extra absorption");
        field("unburdened.percent", "Reduced item-use slowdown", 35.0, 0.0, 60.0, 1.0, "%");
        DESCRIPTIONS.put("unburdened", "{percent} less item-use movement slowdown");
        field("catalyst.percent", "Beneficial splash intensity", 100.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("catalyst", "Beneficial splash intensity: {percent}");
        field("bastion.angle", "Total additional blocking angle", 30.0, 0.0, 180.0, 1.0, " degrees");
        DESCRIPTIONS.put("bastion", "Widen shield blocking angle by {angle}");
        field("deep_reserve.reserve", "Extra saturation capacity", 10.0, 0.0, 40.0, 1.0, " points");
        DESCRIPTIONS.put("deep_reserve", "Eat at full hunger; reserve {reserve} extra saturation");
        field("resolve.percent", "Maximum damage reduction", 25.0, 0.0, 90.0, 1.0, "%");
        DESCRIPTIONS.put(
            "resolve", "Gain damage reduction below {start_at} health, scaling up to {percent} at {max_at} health or less"
        );
        field("resolve.start_at", "Health where reduction begins", 50.0, 1.0, 100.0, 1.0, "%");
        field("resolve.max_at", "Health for maximum reduction", 20.0, 0.0, 99.0, 1.0, "%");
        field("free_spirit.step", "Extra step height", 0.4, 0.0, 1.5, 0.05, " blocks");
        DESCRIPTIONS.put("free_spirit", "Extra step height {step}; airborne control {control}");
        field("free_spirit.control", "Airborne control bonus", 100.0, 0.0, 300.0, 1.0, "%");
        field("vital_exchange.hunger", "Hunger restored", 20.0, 0.0, 20.0, 1.0, " points");
        DESCRIPTIONS.put("vital_exchange", "Healing potions restore {hunger} hunger and {saturation} saturation");
        field("vital_exchange.saturation", "Saturation restored", 10.0, 0.0, 20.0, 0.5, " points");
        field("sixth_sense.duration", "Health display duration", 8.0, 1.0, 60.0, 0.25, "s");
        DESCRIPTIONS.put("sixth_sense", "Display enemy health for {duration} after damaging them");
        field("reflex.delay", "Shield raising delay", 0.0, 0.0, 2.0, 0.25, "s");
        DESCRIPTIONS.put("reflex", "Shield blocks after {delay}");
        field("onslaught.percent", "Critical damage while sprinting", 50.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put(
            "onslaught", "Charged falling hits are critical while sprinting: {percent} more weapon damage, like a normal critical. Excludes maces"
        );
        field("windrunner.percent", "Self wind charge propulsion", 25.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("windrunner", "{percent} stronger self wind charge propulsion");
        field("flame_rod.duration", "Fire duration", 4.0, 0.0, 15.0, 0.25, "s");
        DESCRIPTIONS.put(
            "flame_rod",
            "All your projectiles are on fire. Arrows, tridents, snowballs and eggs burn what they hit for {duration} and light TNT."
                + " Bobbers burn players and light TNT. Others only look on fire"
        );
        field("flame_rod.fuse", "TNT fuse duration", 4.0, 0.25, 3600.0, 0.25, "s");
        field("flame_rod.ignitions", "Maximum TNT ignitions per bobber cast", 1.0, 1.0, 16.0, 1.0, "");
        field("flame_rod.tolerance", "Bobber collision tolerance", 0.5, 0.05, 0.7, 0.05, " blocks");
        field("flame_rod.players", "Ignite enemy players", 1.0, 0.0, 1.0, 1.0, " (1=yes)");
        field("resurrection.percent", "Maximum health restored on pop", 100.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("resurrection", "Restore {percent} maximum health; retain beneficial effects if enabled");
        field("resurrection.retain", "Retain beneficial potion effects", 1.0, 0.0, 1.0, 1.0, " (1=yes)");
        field("executioner.percent", "Bonus melee damage", 25.0, 0.0, 200.0, 1.0, "%");
        DESCRIPTIONS.put("executioner", "{percent} additional melee damage below {threshold} target health");
        field("executioner.threshold", "Target health threshold", 50.0, 0.0, 100.0, 1.0, "%");
        field("sunder.duration", "Extra shield stun", 1.0, 0.0, 10.0, 0.25, "s");
        DESCRIPTIONS.put("sunder", "Extend every shield disable by {duration}");
        field("scavenger.percent", "Conservation chance", 15.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("scavenger", "{percent} chance to conserve wind charges, arrows, XP bottles and cobwebs");
        field("rebound.propulsion", "Own TNT propulsion bonus", 35.0, 0.0, 200.0, 1.0, "%");
        DESCRIPTIONS.put("rebound", "{propulsion} stronger knockback from your own TNT; damage unchanged");
        field("disruptor.percent", "Armor toughness ignored", 75.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("disruptor", "Crossbow arrows ignore {percent} of armor toughness and {defense} of armor points");
        field("disruptor.defense", "Armor points ignored", 15.0, 0.0, 100.0, 1.0, "%");
        field("bulwark.percent", "Extra absorption protection", 50.0, 0.0, 200.0, 1.0, "%");
        DESCRIPTIONS.put("bulwark", "Absorption hearts absorb {percent} more damage");
        field("mace_wielder.cap", "Damage cap", 7.0, 0.0, 30.0, 0.5, " hearts");
        DESCRIPTIONS.put("mace_wielder", "Unlock mace combat; damage cap {cap}; smash cooldown {cooldown}");
        field("mace_wielder.cooldown", "Smash cooldown", 60.0, 1.0, 300.0, 0.25, "s");
        field("heavy_impact.percent", "Ordinary mace damage retained", 65.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put("heavy_impact", "Remove mace cap; retain {percent} ordinary mace damage");
        field("rapid_impact.percent", "Smash cooldown reduction", 50.0, 0.0, 95.0, 1.0, "%");
        DESCRIPTIONS.put("rapid_impact", "Reduce mace smash cooldown by {percent}");
        field("tnt_user.cap", "Damage cap", 9.0, 0.0, 30.0, 0.5, " hearts");
        DESCRIPTIONS.put("tnt_user", "Unlock TNT; damage cap {cap}");
        field("unrestrained.falloff", "Damage lost at the blast's edge", 40.0, 0.0, 100.0, 1.0, "%");
        DESCRIPTIONS.put(
            "unrestrained", "Remove TNT damage cap; hits further from the center lose damage, up to {falloff} at the edge"
        );
        field("ricochet.percent", "Bounce speed retained", 75.0, 0.0, 150.0, 1.0, "%");
        DESCRIPTIONS.put(
            "ricochet",
            "Sneak-right-click TNT with flint and steel. It hops on the ground and bounces off walls at {percent} speed until it explodes."
        );
        field("demolitionist.cap", "Starting cart damage cap", 6.0, 0.0, 30.0, 0.5, " hearts");
        DESCRIPTIONS.put("demolitionist", "Unlock explosive minecarts; starting cap {cap}");
        field("overload.percent", "Outer explosion damage bonus", 25.0, 0.0, 200.0, 1.0, "%");
        DESCRIPTIONS.put("overload", "{percent} stronger outer damage; cart cap and cover apply");
        field("spear_mastery.cap", "Default spear cap", 3.0, 0.5, 20.0, 0.25, " hearts");
        field("spear_mastery.wear", "Armor wear per spear hit", 1.0, 1.0, 20.0, 1.0, " durability");
        DESCRIPTIONS.put("spear_mastery", "Remove the default {cap} spear damage cap after armor and other reductions");
        field("ancient_edge.damage", "Extra weapon damage", 0.5, 0.0, 5.0, 0.1, " HP");
        DESCRIPTIONS.put("ancient_edge", "Netherite weapons deal {damage} more attack damage than normal");
        field("heavy_draw.level", "Highest Punch level", 1.0, 1.0, 5.0, 1.0, "");
        DESCRIPTIONS.put("heavy_draw", "Unlock Punch on bows, up to level {level}");
        field("undying.carry", "Base totem carry limit", 1.0, 1.0, 16.0, 1.0, " items");
        DESCRIPTIONS.put("undying", "Use held totems; carry limit {carry}");
        field("forbidden_fruit.carry", "Base enchanted apple allowance", 4.0, 1.0, 64.0, 1.0, " items");
        DESCRIPTIONS.put("forbidden_fruit", "Unlock enchanted apples; carry {carry}; effects last {duration}");
        field("forbidden_fruit.duration", "Apple effect duration", 60.0, 1.0, 300.0, 0.25, "s");
        field("ambrosia.duration", "Apple effect duration", 120.0, 1.0, 300.0, 0.25, "s");
        DESCRIPTIONS.put("ambrosia", "Enchanted apple effects last {duration}");
        field("lancer.cooldown", "Lunge cooldown", 15.0, 1.0, 120.0, 0.25, "s");
        DESCRIPTIONS.put("lancer", "Unlock Lunge; cooldown {cooldown}");
        field("vanguard.cooldown", "Lunge cooldown", 7.5, 1.0, 120.0, 0.25, "s");
        DESCRIPTIONS.put("vanguard", "Lunge cooldown {cooldown}");
        field("toxicologist.duration", "Tipped arrow duration", 5.0, 1.0, 60.0, 0.25, "s");
        field("toxicologist.carry", "Carry limit per tipped arrow type", 16.0, 1.0, 512.0, 1.0, " items");
        DESCRIPTIONS.put("toxicologist", "Unlock tipped arrows; effects last {duration}; carry {carry} of each type");
        field("potency.duration", "Tipped arrow duration", 10.0, 1.0, 60.0, 0.25, "s");
        DESCRIPTIONS.put("potency", "Tipped arrow effects last {duration}");
        field("expanded_reserves.tnt", "Extra TNT", 64.0, 0.0, 512.0, 1.0, " items");
        DESCRIPTIONS.put(
            "expanded_reserves", "Extra TNT {tnt}, webs {webs}, tipped arrows {arrows} of each type, totems {totems} with Undying, enchanted apples {apples}"
        );
        field("expanded_reserves.webs", "Extra cobwebs", 64.0, 0.0, 512.0, 1.0, " items");
        field("expanded_reserves.arrows", "Extra tipped arrows of each type", 16.0, 0.0, 512.0, 1.0, " items");
        field("expanded_reserves.totems", "Extra totems", 1.0, 0.0, 16.0, 1.0, " items");
        field("expanded_reserves.apples", "Extra enchanted apples", 2.0, 0.0, 32.0, 1.0, " items");
        field("tidewalker.cooldown", "Riptide cooldown", 30.0, 1.0, 300.0, 0.25, "s");
        DESCRIPTIONS.put("tidewalker", "Riptide shared cooldown {cooldown}; vanilla water requirements");
        field("fieldcraft.blocks", "Block interaction reach", 0.1, 0.0, 0.5, 0.01, " blocks");
        DESCRIPTIONS.put(
            "fieldcraft", "+{blocks} of block placement and interaction reach per selection; melee reach unchanged"
        );
        field("resilience.percent", "Harmful potion duration reduction", 5.0, 0.0, 30.0, 1.0, "%");
        DESCRIPTIONS.put(
            "resilience", "{percent} shorter harmful potion duration per selection; excludes Weaving and instantaneous effects"
        );
        field("blast_guard.percent", "Explosion damage reduction", 4.0, 0.0, 30.0, 1.0, "%");
        DESCRIPTIONS.put(
            "blast_guard", "{percent} less explosion damage per selection, including self damage; propulsion unchanged"
        );
        field("attrition.percent", "Extra armor and shield wear", 2.0, 0.0, 20.0, 1.0, "%");
        DESCRIPTIONS.put("attrition", "{percent} more durability wear on enemy armor and shields per selection");
        field("quickload.percent", "Bow and crossbow charge time reduction", 4.0, 0.0, 20.0, 1.0, "%");
        DESCRIPTIONS.put("quickload", "{percent} shorter bow draw and crossbow load time per selection");
        field("precision.percent", "Additional ordinary melee critical damage", 4.0, 0.0, 30.0, 1.0, "%");
        DESCRIPTIONS.put("precision", "{percent} more ordinary melee critical-hit damage per selection; excludes mace smashes");
        field("airburst.stun", "Enemy shield disable", 2.0, 0.25, 10.0, 0.25, "s");
        DESCRIPTIONS.put(
            "airburst",
            "When an enemy blocks your TNT blast, disable their shield for {stun}; initial explosion can still be blocked"
        );
        field("webbreaker.launch", "Minimum upward velocity", 0.95, 0.1, 2.0, 0.05, " blocks/tick");
        DESCRIPTIONS.put("webbreaker", "Your own wind charge clears body and overhead cobwebs and launches you upward");
        field("webbreaker.clearance", "Web clearance above player", 1.5, 0.0, 4.0, 0.25, " blocks");
        field("ballistic_demolition.cap", "Flaming projectile minecart damage cap", 8.0, 0.0, 30.0, 0.5, " hearts");
        DESCRIPTIONS.put(
            "ballistic_demolition",
            "Minecarts detonated by your flaming bow or crossbow arrows have a {cap} cap; cover still applies"
        );
        field("shield_bash.distance", "Dash distance", 3.5, 0.5, 8.0, 0.25, " blocks");
        DESCRIPTIONS.put(
            "shield_bash",
            "While sneaking and blocking, left-click or use swap-hand: dash {distance}, deal {damage} to each enemy crossed, reduce movement by {slow} and jump strength by {jump} for {duration}; {cooldown} cooldown"
        );
        field("shield_bash.speed", "Forward speed", 0.9, 0.2, 2.0, 0.05, " blocks/tick");
        field("shield_bash.damage", "Raw damage per enemy", 1.5, 0.0, 10.0, 0.5, " hearts");
        field("shield_bash.slow", "Movement reduction", 50.0, 0.0, 95.0, 1.0, "%");
        field("shield_bash.jump", "Jump strength reduction", 100.0, 0.0, 100.0, 1.0, "%");
        field("shield_bash.duration", "Debuff duration", 3.0, 0.25, 10.0, 0.25, "s");
        field("shield_bash.cooldown", "Ability cooldown", 12.0, 1.0, 300.0, 0.25, "s");
        field("gust_chain.window", "Second throw window", 3.0, 0.25, 10.0, 0.25, "s");
        DESCRIPTIONS.put(
            "gust_chain",
            "Sneak-throw to prime; throw another wind charge within {window} to instantly burst and propel opposite your aim. Strength {strength}; {cooldown} cooldown after second throw; consumes both charges"
        );
        field("gust_chain.strength", "Directed launch impulse", 1.1, 0.1, 3.0, 0.05, " blocks/tick");
        field("gust_chain.max_speed", "Safety speed cap", 3.5, 0.5, 8.0, 0.25, " blocks/tick");
        field("gust_chain.cooldown", "Ability cooldown", 12.0, 1.0, 300.0, 0.25, "s");
        FIELDS.remove("airburst.fuse");
        DESCRIPTIONS.put(
            "grapple",
            "Sneak-reel a free bobber in any direction, air or water, within {range}; maximum pull velocity {speed}; entity and TNT reeling unchanged"
        );
        DESCRIPTIONS.put(
            "resolve", "Gain damage reduction below {start_at} health, scaling up to {percent} at {max_at} health or less"
        );
        DESCRIPTIONS.put(
            "free_spirit",
            "Step up full blocks (extra step height {step}); {control} more airborne steering, keeping your speed"
        );
        DESCRIPTIONS.put("sixth_sense", "Show only the enemy's current health in HP for {duration} after damaging them");
        DESCRIPTIONS.put("scale", "Player size reduced by {percent} per selection (multiplicative); up to {max} copies");
        DESCRIPTIONS.put("swiftness", "{percent} faster sneaking and land-crawling speed per selection; swimming unaffected");
        DESCRIPTIONS.put("rebound", "Your own TNT explosions give {propulsion} stronger propulsion; self damage unchanged");
        DESCRIPTIONS.put(
            "airburst",
            "When an enemy blocks your TNT blast, disable their shield for {stun}; initial explosion can still be blocked"
        );
        DESCRIPTIONS.put(
            "webbreaker",
            "Your own wind charge clears intersecting cobwebs and {clearance} overhead; guaranteed upward velocity {launch}"
        );
        DESCRIPTIONS.put("disruptor", "Crossbow arrows ignore {percent} of armor toughness and {defense} of armor points");
        DESCRIPTIONS.put("tnt_user", "Unlock TNT; damage cap {cap}");
        DESCRIPTIONS.put("demolitionist", "Unlock explosive minecarts; base damage cap {cap}, distance and cover apply");
        DESCRIPTIONS.put("power", "{percent} extra ordinary melee damage per selection");
        DESCRIPTIONS.put("restoration", "{percent} more healing received per selection");
        DESCRIPTIONS.put("alchemy", "{percent} longer beneficial potion duration per selection");
        DESCRIPTIONS.put("preservation", "{percent} less durability loss per selection, including armor");
        DESCRIPTIONS.put(
            "capacity", "{items} extra eligible stack and carry capacity per selection; shift-right-click transfer"
        );
        DESCRIPTIONS.put(
            "explosive_power", "{percent} more explosion damage against other players per selection; damage caps still apply"
        );
        DESCRIPTIONS.put("guard_recovery", "{seconds} shorter shield disables per selection; up to {max} copies");
        DESCRIPTIONS.put("velocity", "{percent} faster projectile launch speed per selection, including bobbers");
        DESCRIPTIONS.put("impact", "{percent} more ordinary melee knockback per selection");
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
    }
}
