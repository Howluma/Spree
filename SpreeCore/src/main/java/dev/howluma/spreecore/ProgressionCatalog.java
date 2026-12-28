package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;

public final class ProgressionCatalog {
    public static final List<ProgressionCatalog.Option> PRIVILEGES = List.of(
        new ProgressionCatalog.Option(
            "demolitionist", "Demolitionist", Material.TNT_MINECART, "Unlock TNT minecart placement and use"
        ),
        new ProgressionCatalog.Option("mace_wielder", "Mace Wielder", Material.MACE, "Unlock use of the mace in combat"),
        new ProgressionCatalog.Option(
            "netherite_specialist",
            "Netherite Specialist",
            Material.NETHERITE_PICKAXE,
            "Diamond tools and weapons become netherite while carried; unlock all netherite weapons and tools"
        ),
        new ProgressionCatalog.Option("turtle_master", "Turtle Master", Material.POTION, "Unlock Turtle Master potions"),
        new ProgressionCatalog.Option(
            "forbidden_fruit",
            "Forbidden Fruit",
            Material.ENCHANTED_GOLDEN_APPLE,
            "Unlock enchanted golden apples: 60s effects, 30s cooldown, max 4 carried"
        ),
        new ProgressionCatalog.Option("tnt_user", "TNT User", Material.TNT, "Unlock TNT placement and ignition")
    );
    public static final List<ProgressionCatalog.Option> INFUSIONS = List.of(
        new ProgressionCatalog.Option("speed", "Speed I", Material.POTION, "Permanent Speed I"),
        new ProgressionCatalog.Option("haste", "Haste I", Material.POTION, "Permanent Haste I"),
        new ProgressionCatalog.Option("weaving", "Weaving I", Material.POTION, "Permanent Weaving I"),
        new ProgressionCatalog.Option("regeneration", "Regeneration I", Material.POTION, "Permanent Regeneration I"),
        new ProgressionCatalog.Option("luck", "Luck V", Material.POTION, "Permanent Luck V"),
        new ProgressionCatalog.Option("hero", "Hero of the Village X", Material.POTION, "Permanent Hero of the Village X")
    );
    public static final List<ProgressionCatalog.Option> TALENTS = List.of(
        new ProgressionCatalog.Option(
            "mace_mastery",
            "Mace Mastery",
            Material.HEAVY_CORE,
            "Smash cooldown reduced from 60s to 30s; see mace hotbar overlay"
        ),
        new ProgressionCatalog.Option(
            "executioner", "Executioner", Material.WITHER_SKELETON_SKULL, "+10% damage against enemies below half health"
        ),
        new ProgressionCatalog.Option(
            "combo_breaker",
            "Combo Breaker",
            Material.CLOCK,
            "After 3 unreturned hits, +10% damage until counter-hit or 5s gap"
        ),
        new ProgressionCatalog.Option(
            "concussive_blow", "Concussive Blow", Material.ANVIL, "Hit applies Mining Fatigue II for 5s; 45s cooldown"
        ),
        new ProgressionCatalog.Option(
            "sunder", "Sunder", Material.SHIELD, "Axe hits against blocking shields extend disable by 1.5s; 45s cooldown"
        ),
        new ProgressionCatalog.Option(
            "riposte",
            "Riposte",
            Material.IRON_CHESTPLATE,
            "Shield block slows attacker and prevents jumping for 2s; 45s cooldown"
        ),
        new ProgressionCatalog.Option(
            "second_wind", "Second Wind", Material.GHAST_TEAR, "Below 30% health: 2 absorption hearts for 8s; 90s cooldown"
        ),
        new ProgressionCatalog.Option(
            "iron_will",
            "Iron Will",
            Material.CHAINMAIL_CHESTPLATE,
            "Take 3+ hearts in one hit: +20% resistance for 5s; 75s cooldown"
        ),
        new ProgressionCatalog.Option(
            "bloodlust", "Bloodlust", Material.RED_DYE, "Every 5 fully charged melee hits heals 1 heart; 15s cooldown"
        ),
        new ProgressionCatalog.Option("field_medic", "Field Medic", Material.POTION, "PvP kill heals 5 hearts; 60s cooldown"),
        new ProgressionCatalog.Option(
            "golden_aegis", "Golden Aegis", Material.GOLD_BLOCK, "Golden apples grant 2 extra absorption hearts; 45s cooldown"
        ),
        new ProgressionCatalog.Option(
            "windrunner", "Windrunner", Material.FEATHER, "Self-launched wind charges propel you 25% farther"
        ),
        new ProgressionCatalog.Option(
            "escape_artist",
            "Escape Artist",
            Material.SHEARS,
            "Phase the lowest cobweb layer for 3s; on hit cleanse Slowness for 3s; 50s cooldown"
        ),
        new ProgressionCatalog.Option("acrobat", "Acrobat", Material.FEATHER, "-40% fall damage; +10% jump strength"),
        new ProgressionCatalog.Option(
            "trailblazer", "Trailblazer", Material.LEATHER_BOOTS, "Walk up one-block ledges without jumping"
        ),
        new ProgressionCatalog.Option(
            "expanded_reserves",
            "Expanded Reserves",
            Material.EXPERIENCE_BOTTLE,
            "+64 TNT and cobwebs; +1 totem with Undying; +2 enchanted golden apples"
        ),
        new ProgressionCatalog.Option(
            "battle_sense", "Battle Sense", Material.SPYGLASS, "See an enemy's health for 8s after hitting them"
        ),
        new ProgressionCatalog.Option(
            "scavenger", "Scavenger", Material.BUNDLE, "15% hit chance to restore 4 wind charges; 90s cooldown"
        ),
        new ProgressionCatalog.Option(
            "quick_hands", "Quick Hands", Material.RABBIT_FOOT, "Consume food and drink potions in 10% less time"
        ),
        new ProgressionCatalog.Option(
            "flame_rod", "Flame Rod", Material.FISHING_ROD, "All your projectiles are on fire; arrows, tridents, snowballs and eggs burn what they hit"
        ),
        new ProgressionCatalog.Option(
            "streak_insurance",
            "Streak Insurance",
            Material.RECOVERY_COMPASS,
            "Preserve up to 1 lost streak level on death; 30m cooldown"
        ),
        new ProgressionCatalog.Option(
            "blacksmith",
            "Shulker Crafter",
            Material.SHULKER_BOX,
            "Craft a shulker box with 4 diamond blocks surrounding a chest"
        )
    );

    private ProgressionCatalog() {
    }

    public static List<ProgressionCatalog.Option> options(ProgressionCatalog.Kind kind) {
        return switch (kind) {
            case PRIVILEGE -> PRIVILEGES;
            case PERK -> List.of();
            case TALENT -> TALENTS;
            case INFUSION -> INFUSIONS;
        };
    }

    public static ProgressionCatalog.Option find(ProgressionCatalog.Kind kind, String id) {
        return options(kind).stream().filter(o -> o.id().equals(id)).findFirst().orElse(null);
    }

    public static boolean milestone(ProgressionCatalog.Kind kind, int level) {
        if (level <= 0) {
            return false;
        }

        return switch (kind) {
            case PRIVILEGE -> level % 5 == 1;
            case PERK -> PerkMath.isPerkMilestone(level);
            case TALENT -> level % 5 == 3;
            case INFUSION -> level % 5 == 0;
        };
    }

    public static List<Integer> milestones(ProgressionCatalog.Kind kind, int cap) {
        List<Integer> result = new ArrayList<>();

        for (int level = 1; level <= cap; level++) {
            if (milestone(kind, level)) {
                result.add(level);
            }
        }

        return List.copyOf(result);
    }

    public enum Kind {
        PRIVILEGE("Privileges", Material.NETHER_STAR, 1),
        PERK("Perks", Material.ENCHANTED_BOOK, 2),
        TALENT("Talents", Material.NETHERITE_SWORD, 3),
        INFUSION("Infusions", Material.POTION, 5);

        public final String title;
        public final Material icon;
        public final int first;

        Kind(String title, Material icon, int first) {
            this.title = title;
            this.icon = icon;
            this.first = first;
        }
    }

    public record Option(String id, String name, Material icon, String description) {
    }
}
