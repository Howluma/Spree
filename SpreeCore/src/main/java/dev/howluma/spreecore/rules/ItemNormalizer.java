package dev.howluma.spreecore.rules;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.ShulkerBox;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

public final class ItemNormalizer {
    private static final NamespacedKey LOW_SHARPNESS = new NamespacedKey("spreecore", "low_sharpness");
    private static final int LONG_STRENGTH_TICKS = 9600;
    private static final int MAX_DEPTH = 16;
    private static final int MAX_VISITED_ITEMS = 4096;
    private static final int INVISIBILITY_TICKS = 3600;
    private static final Pattern THROWN = Pattern.compile("\\b(?:Splash|Lingering) ");
    private static final Pattern TIME = Pattern.compile("\\b[0-9]{1,2}:[0-9]{2}\\b");
    private final int strengthDurationTicks;
    private final int invisibilityDurationTicks;
    private final int sharpnessMinimumLevel;
    private final int sharpnessTargetLevel;

    /** An invisibilityDurationTicks of 0 leaves Invisibility potions alone. */
    public ItemNormalizer(int strengthDurationTicks, int invisibilityDurationTicks, int sharpnessMinimumLevel, int sharpnessTargetLevel) {
        if (strengthDurationTicks >= 1 && invisibilityDurationTicks >= 0 && sharpnessMinimumLevel >= 1 && sharpnessTargetLevel >= 1) {
            this.strengthDurationTicks = strengthDurationTicks;
            this.invisibilityDurationTicks = invisibilityDurationTicks;
            this.sharpnessMinimumLevel = sharpnessMinimumLevel;
            this.sharpnessTargetLevel = sharpnessTargetLevel;
        } else {
            throw new IllegalArgumentException("Potion duration and enchantment levels must be positive");
        }
    }

    public boolean normalize(ItemStack stack) {
        return this.normalize(stack, 0, new ItemNormalizer.Traversal());
    }

    private boolean normalize(ItemStack stack, int depth, ItemNormalizer.Traversal traversal) {
        if (stack != null
            && !stack.getType().isAir()
            && stack.getAmount() > 0
            && depth <= 16
            && ++traversal.visited <= 4096
            && stack.hasItemMeta()) {
            ItemMeta meta = stack.getItemMeta();
            if (meta == null) {
                return false;
            }

            boolean changed = this.normalizeSharpness(meta);
            boolean convertedPotion = false;
            if (isPotionBottle(stack.getType()) && meta instanceof PotionMeta potion) {
                convertedPotion = this.normalizePotion(potion);
                changed |= convertedPotion;
            }

            if (meta instanceof BundleMeta bundle && bundle.hasItems()) {
                List<ItemStack> contents = new ArrayList<>();
                boolean contentsChanged = false;

                for (ItemStack nested : bundle.getItems()) {
                    ItemStack copy = nested.clone();
                    contentsChanged |= this.normalize(copy, depth + 1, traversal);
                    contents.add(copy);
                }

                if (contentsChanged) {
                    bundle.setItems(contents);
                    changed = true;
                }
            }

            if (meta instanceof BlockStateMeta blockMeta
                && blockMeta.hasBlockState()
                && blockMeta.getBlockState() instanceof ShulkerBox shulker) {
                Inventory contents = shulker.getSnapshotInventory();
                boolean contentsChanged = false;

                for (int slot = 0; slot < contents.getSize(); slot++) {
                    ItemStack nested = contents.getItem(slot);
                    if (nested != null) {
                        ItemStack copy = nested.clone();
                        if (this.normalize(copy, depth + 1, traversal)) {
                            contents.setItem(slot, copy);
                            contentsChanged = true;
                        }
                    }
                }

                if (contentsChanged) {
                    blockMeta.setBlockState(shulker);
                    changed = true;
                }
            }

            if (changed) {
                stack.setItemMeta(meta);
            }

            changed |= this.normalizeInvisibility(stack);

            if (convertedPotion) {
                Float scale = stack.getData(DataComponentTypes.POTION_DURATION_SCALE);
                float vanillaScale = stack.getType() == Material.LINGERING_POTION ? 0.25F : 1.0F;
                if (scale != null && Float.compare(scale, vanillaScale) != 0) {
                    stack.resetData(DataComponentTypes.POTION_DURATION_SCALE);
                }
            }

            return changed;
        } else {
            return false;
        }
    }

    /** Lets an item keep a low Sharpness level that a weak enchanting table gave it. */
    public static void keepSharpness(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(LOW_SHARPNESS, PersistentDataType.BYTE, (byte)1);
        stack.setItemMeta(meta);
    }

    public static boolean keepsSharpness(ItemStack stack) {
        return stack != null && stack.hasItemMeta() && keepsSharpness(stack.getItemMeta());
    }

    private static boolean keepsSharpness(ItemMeta meta) {
        return meta.getPersistentDataContainer().has(LOW_SHARPNESS, PersistentDataType.BYTE);
    }

    private boolean normalizeSharpness(ItemMeta meta) {
        boolean changed = false;
        int level = meta.getEnchantLevel(Enchantment.SHARPNESS);
        if (level < this.sharpnessTargetLevel && keepsSharpness(meta)) {
            return false;
        }

        if (level >= this.sharpnessMinimumLevel && level != this.sharpnessTargetLevel) {
            meta.addEnchant(Enchantment.SHARPNESS, this.sharpnessTargetLevel, true);
            changed = true;
        }

        if (meta instanceof EnchantmentStorageMeta stored) {
            int storedLevel = stored.getStoredEnchantLevel(Enchantment.SHARPNESS);
            if (storedLevel >= this.sharpnessMinimumLevel && storedLevel != this.sharpnessTargetLevel) {
                stored.addStoredEnchant(Enchantment.SHARPNESS, this.sharpnessTargetLevel, true);
                changed = true;
            }
        }

        return changed;
    }

    private boolean normalizePotion(PotionMeta meta) {
        boolean strongBase = meta.getBasePotionType() == PotionType.STRONG_STRENGTH;
        List<PotionEffect> originalEffects = new ArrayList<>(meta.getCustomEffects());
        boolean strongCustom = originalEffects.stream()
            .anyMatch(effect -> effect.getType().equals(PotionEffectType.STRENGTH) && effect.getAmplifier() >= 1);
        if (!strongBase && !strongCustom) {
            return false;
        }

        boolean anyStrengthBase = strongBase
            || meta.getBasePotionType() == PotionType.STRENGTH
            || meta.getBasePotionType() == PotionType.LONG_STRENGTH;
        if (anyStrengthBase && this.strengthDurationTicks != 9600) {
            meta.setBasePotionType(PotionType.WATER);
            if (meta.getCustomPotionName() == null) {
                meta.setCustomPotionName("strength");
            }

            meta.addCustomEffect(new PotionEffect(PotionEffectType.STRENGTH, this.strengthDurationTicks, 0), true);
        } else if (strongBase) {
            meta.setBasePotionType(PotionType.LONG_STRENGTH);
        }

        for (PotionEffect effect : originalEffects) {
            if (effect.getType().equals(PotionEffectType.STRENGTH) && (strongBase || effect.getAmplifier() >= 1)) {
                meta.addCustomEffect(
                    new PotionEffect(
                        PotionEffectType.STRENGTH,
                        this.strengthDurationTicks,
                        0,
                        effect.isAmbient(),
                        effect.hasParticles(),
                        effect.hasIcon()
                    ),
                    true
                );
            }
        }

        if (meta.hasLore()) {
            int seconds = this.strengthDurationTicks / 20;
            String label = "Strength I (" + seconds / 60 + ":" + String.format(Locale.ROOT, "%02d", seconds % 60) + ")";
            meta.lore(
                meta.lore()
                    .stream()
                    .map(
                        line -> line.replaceText(
                            builder -> builder.match("\\bStrength (?:II|III|IV|V|VI|VII|VIII|IX|X) \\([0-9]+:[0-9]{2}\\)")
                                .replacement(label)
                        )
                    )
                    .toList()
            );
        }

        return true;
    }

    /** Every potion with Invisibility becomes a drinkable one with the configured time. Its other effects, name and tags stay. */
    public boolean normalizeInvisibility(ItemStack stack) {
        if (this.invisibilityDurationTicks == 0 || !isPotionBottle(stack.getType()) || !(stack.getItemMeta() instanceof PotionMeta meta)) {
            return false;
        }

        PotionType base = meta.getBasePotionType();
        boolean invisibleBase = base == PotionType.INVISIBILITY || base == PotionType.LONG_INVISIBILITY;
        PotionEffect custom = meta.getCustomEffects()
            .stream()
            .filter(effect -> effect.getType().equals(PotionEffectType.INVISIBILITY))
            .findFirst()
            .orElse(null);
        if (!invisibleBase && custom == null) {
            return false;
        }

        // The plain potion already lasts 3 minutes. Any other time needs a custom effect.
        boolean plain = invisibleBase && this.invisibilityDurationTicks == INVISIBILITY_TICKS;
        Float scale = stack.getData(DataComponentTypes.POTION_DURATION_SCALE);
        if (stack.getType() == Material.POTION
            && (scale == null || scale == 1.0F)
            && (plain ? base == PotionType.INVISIBILITY && custom == null
                : !invisibleBase && custom.getDuration() == this.invisibilityDurationTicks)) {
            return false;
        }

        if (plain) {
            meta.setBasePotionType(PotionType.INVISIBILITY);
            meta.removeCustomEffect(PotionEffectType.INVISIBILITY);
        } else {
            if (invisibleBase) {
                meta.setBasePotionType(PotionType.WATER);
                if (meta.getCustomPotionName() == null) {
                    meta.setCustomPotionName("invisibility");
                }
            }

            meta.addCustomEffect(
                custom == null
                    ? new PotionEffect(PotionEffectType.INVISIBILITY, this.invisibilityDurationTicks, 0)
                    : custom.withDuration(this.invisibilityDurationTicks),
                true
            );
        }

        // A custom name or lore must not keep promising the old potion.
        if (meta.hasDisplayName()) {
            meta.displayName(this.invisibilityText(meta.displayName()));
        }

        if (meta.hasLore()) {
            meta.lore(meta.lore().stream().map(this::invisibilityText).toList());
        }

        stack.setItemMeta(meta);
        stack.setType(Material.POTION);
        stack.resetData(DataComponentTypes.POTION_DURATION_SCALE);
        return true;
    }

    private Component invisibilityText(Component line) {
        int seconds = this.invisibilityDurationTicks / 20;
        String time = seconds / 60 + ":" + String.format(Locale.ROOT, "%02d", seconds % 60);
        return line.replaceText(builder -> builder.match(THROWN).replacement(""))
            .replaceText(builder -> builder.match(TIME).replacement(time));
    }

    private static boolean isPotionBottle(Material material) {
        return material == Material.POTION || material == Material.SPLASH_POTION || material == Material.LINGERING_POTION;
    }

    private static final class Traversal {
        private int visited;
    }
}
