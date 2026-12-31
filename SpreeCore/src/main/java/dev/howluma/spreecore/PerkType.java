package dev.howluma.spreecore;

import java.util.Locale;
import org.bukkit.Material;

public enum PerkType {
    POWER("power", "Power", 0.02, 4),
    FORTITUDE("fortitude", "Fortitude", 0.02, 4),
    AGILITY("agility", "Agility", 0.03, 3),
    DEXTERITY("dexterity", "Dexterity", 0.02, 4),
    RESTORATION("restoration", "Restoration", 0.03, 4),
    STABILITY("stability", "Stability", 0.04, 4);

    public final String id;
    public final String display;
    public final double defaultPerCopy;
    public final int defaultMaxCopies;

    PerkType(String id, String display, double defaultPerCopy, int defaultMaxCopies) {
        this.id = id;
        this.display = display;
        this.defaultPerCopy = defaultPerCopy;
        this.defaultMaxCopies = defaultMaxCopies;
    }

    public Material icon() {
        return switch (this) {
            case POWER -> Material.BLAZE_ROD;
            case FORTITUDE -> Material.IRON_CHESTPLATE;
            case AGILITY -> Material.RABBIT_FOOT;
            case DEXTERITY -> Material.SHEARS;
            case RESTORATION -> Material.GLISTERING_MELON_SLICE;
            case STABILITY -> Material.OBSIDIAN;
        };
    }

    public static PerkType fromId(String id) {
        if (id == null) {
            return null;
        }

        try {
            return valueOf(id.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
