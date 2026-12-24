package dev.howluma.spreecore;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;

public enum LegendaryType {
    TUNDRA("tundra", "Tundra Tanto", "Relic: Tundra Tanto", Material.COPPER_SWORD, LegendaryNamePalette.nameForId("tundra")),
    BUTCHERER(
        "butcherer",
        "Blood Butcher",
        "Relic: Blood Butcherer",
        Material.COPPER_AXE,
        LegendaryNamePalette.nameForId("butcherer")
    ),
    STORMBREAKER(
        "stormbreaker",
        "Storm Breaker",
        "Relic: Storm Breaker",
        Material.COPPER_AXE,
        LegendaryNamePalette.nameForId("stormbreaker")
    ),
    AQUAFIER("aquafier", "Aquafier", "Relic: Aquafier", Material.COPPER_SWORD, LegendaryNamePalette.nameForId("aquafier")),
    DARKHEART("darkheart", "Darkheart", "Relic: Darkheart", Material.COPPER_SWORD, LegendaryNamePalette.nameForId("darkheart")),
    HAILSTORM("hailstorm", "Hailstorm", "Relic: Hailstorm", Material.CROSSBOW, LegendaryNamePalette.nameForId("hailstorm")),
    BLOODSBANE(
        "bloodsbane", "Blood's Bane", "Relic: Bloods Bane", Material.COPPER_SWORD, LegendaryNamePalette.nameForId("bloodsbane")
    ),
    DEADPOINT("deadpoint", "Deadpoint", "Relic: Deadpoint", Material.COPPER_SPEAR, "§3§lDeadpoint"),
    FAULTLINE("faultline", "Faultline", "Relic: Faultline", Material.MACE, "§b§lFaultline"),
    PARALLAX("parallax", "Parallax", "Relic: Parallax", Material.BOW, "§6§lParallax"),
    CRESCENDO("crescendo", "Crescendo", "Relic: Crescendo", Material.COPPER_SWORD, "§e§lCrescendo"),
    FLICKER("flicker", "Flicker", "Relic: Flicker", Material.COPPER_SWORD, "§a§lFlicker");

    public final String id;
    public final String display;
    public final String legacyLore;
    public final String coloredName;
    public final Material material;

    LegendaryType(String id, String display, String legacyLore, Material material, String coloredName) {
        this.id = id;
        this.display = display;
        this.legacyLore = legacyLore;
        this.material = material;
        this.coloredName = coloredName;
    }

    public boolean forgeable() {
        return this == TUNDRA || this == BUTCHERER || this == STORMBREAKER || this == AQUAFIER;
    }

    public static LegendaryType byId(String input) {
        if (input == null) {
            return null;
        }

        String cleaned = input.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").replace("'", "").replace(" ", "");
        if (cleaned.equals("bloodbutcher") || cleaned.equals("bloodbutch")) {
            return BUTCHERER;
        }

        if (cleaned.equals("tundratanto")) {
            return TUNDRA;
        }

        if (cleaned.equals("stormbreaker")) {
            return STORMBREAKER;
        }

        if (!cleaned.equals("bloodsbane") && !cleaned.equals("bloodbane")) {
            for (LegendaryType t : values()) {
                if (cleaned.equals(t.id)) {
                    return t;
                }
            }

            return null;
        } else {
            return BLOODSBANE;
        }
    }

    public static List<String> ids() {
        return Arrays.stream(values()).map(t -> t.id).toList();
    }
}
