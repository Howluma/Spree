package dev.howluma.spreecore;

import java.util.Arrays;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;

/** One paper and one armor trim template craft two of that template. The Netherite Upgrade is not a trim. */
final class TrimCopy {
    private static final String SUFFIX = "_ARMOR_TRIM_SMITHING_TEMPLATE";

    private TrimCopy() {
    }

    static List<Material> trims() {
        return Arrays.stream(Material.values()).filter(m -> !m.isLegacy() && m.name().endsWith(SUFFIX)).toList();
    }

    static NamespacedKey key(Material trim) {
        return new NamespacedKey("spreecore", "copy_" + trim.getKey().getKey());
    }

    static void register() {
        for (Material trim : trims()) {
            if (Bukkit.getRecipe(key(trim)) == null) {
                ShapelessRecipe recipe = new ShapelessRecipe(key(trim), new ItemStack(trim, 2));
                recipe.addIngredient(trim);
                recipe.addIngredient(Material.PAPER);
                recipe.setGroup("spreecore_trim_copy");
                Bukkit.addRecipe(recipe);
            }
        }
    }

    static void unregister() {
        trims().forEach(trim -> Bukkit.removeRecipe(key(trim)));
    }
}
