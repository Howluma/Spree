package dev.howluma.spreecore;

import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

public final class ShulkerTalent206 implements Listener {
    public static final NamespacedKey KEY = new NamespacedKey("spreecore", "shulker_crafter");

    private ShulkerTalent206() {
    }

    public static void register(JavaPlugin plugin) {
        Bukkit.removeRecipe(new NamespacedKey(plugin, "blacksmith_golden_apple"));
        Bukkit.removeRecipe(new NamespacedKey(plugin, "blacksmith_breeze_rod"));
        Bukkit.removeRecipe(KEY);
        ShapedRecipe recipe = new ShapedRecipe(KEY, new ItemStack(Material.SHULKER_BOX));
        recipe.shape(" D ", "DCD", " D ");
        recipe.setIngredient('D', Material.DIAMOND_BLOCK);
        recipe.setIngredient('C', Material.CHEST);
        Bukkit.addRecipe(recipe);
    }

    public static boolean isRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed && KEY.equals(keyed.getKey());
    }

    public static ShulkerTalent206 install(JavaPlugin plugin) {
        ShulkerTalent206 listener = new ShulkerTalent206();
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        return listener;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void automatedCraft(CrafterCraftEvent event) {
        if (isRecipe(event.getRecipe())) {
            event.setCancelled(true);
        }
    }
}
