package dev.howluma.spreecore;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

/** Everyone can craft shulker boxes, from shulker shells or from diamond blocks. Both recipes are in the recipe book from the start. */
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
        Bukkit.getOnlinePlayers().forEach(ShulkerTalent206::unlock);
        return listener;
    }

    /** Also needed on worlds with the limited crafting rule, where nobody can craft what is not in their recipe book. */
    private static void unlock(Player player) {
        player.discoverRecipes(List.of(KEY, NamespacedKey.minecraft("shulker_box")));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        unlock(event.getPlayer());
    }
}
