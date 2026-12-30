package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.RecipeChoice.ExactChoice;
import org.bukkit.inventory.RecipeChoice.MaterialChoice;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class FateSigil implements Listener {
    private final SpreeCorePlugin plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey recipeKey;
    private final Map<UUID, Integer> usedTick = new HashMap<>();
    static final List<String> LEGACY_RECIPE = List.of(
        "AMETHYST_SHARD",
        "DIAMOND",
        "AMETHYST_SHARD",
        "DIAMOND",
        "NETHERITE_SCRAP",
        "DIAMOND",
        "AMETHYST_SHARD",
        "DIAMOND",
        "AMETHYST_SHARD"
    );
    static final List<String> PREVIOUS_RECIPE = List.of(
        "OMINOUS_TRIAL_KEY",
        "NETHERITE_INGOT",
        "OMINOUS_TRIAL_KEY",
        "NETHERITE_INGOT",
        "HEART_OF_THE_SEA",
        "NETHERITE_INGOT",
        "OMINOUS_TRIAL_KEY",
        "NETHERITE_INGOT",
        "OMINOUS_TRIAL_KEY"
    );
    static final String SPREE_ITEM = "SPREE_ITEM";
    static final List<String> DEFAULT_RECIPE = List.of(
        "OMINOUS_TRIAL_KEY",
        "NETHERITE_SCRAP",
        "OMINOUS_TRIAL_KEY",
        "NETHERITE_SCRAP",
        "DIAMOND_BLOCK",
        "NETHERITE_SCRAP",
        "OMINOUS_TRIAL_KEY",
        "NETHERITE_SCRAP",
        "OMINOUS_TRIAL_KEY"
    );
    static final List<String> DEBRIS_RECIPE = List.of(
        "OMINOUS_TRIAL_KEY",
        "ANCIENT_DEBRIS",
        "OMINOUS_TRIAL_KEY",
        "ANCIENT_DEBRIS",
        "DIAMOND_BLOCK",
        "ANCIENT_DEBRIS",
        "OMINOUS_TRIAL_KEY",
        "ANCIENT_DEBRIS",
        "OMINOUS_TRIAL_KEY"
    );

    FateSigil(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "fate_sigil");
        this.recipeKey = new NamespacedKey(plugin, "fate_sigil_recipe");
    }

    public ItemStack item() {
        ItemStack item = new ItemStack(
            Material.ECHO_SHARD,
            Math.max(1, Math.min(16, this.plugin.getConfig().getInt("fate-sigil.recipe.result-amount", 1)))
        );
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(Text.c(this.plugin.getConfig().getString("fate-sigil.display-name", "&9&lFate Sigil")));
        this.plugin.models().sigil(meta);
        SpreeItemText.apply(meta, SpreeItemText.SIGIL);
        meta.getPersistentDataContainer().set(this.itemKey, PersistentDataType.BYTE, (byte)1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isSigil(ItemStack item) {
        return item != null
            && item.getType() == Material.ECHO_SHARD
            && item.hasItemMeta()
            && item.getItemMeta().getPersistentDataContainer().has(this.itemKey, PersistentDataType.BYTE);
    }

    static boolean migrateOldRecipe(FileConfiguration config) {
        boolean legacy = recipeMatches(config, LEGACY_RECIPE);
        boolean previous = recipeMatches(config, PREVIOUS_RECIPE) | recipeMatches(config, DEBRIS_RECIPE);
        if (!legacy && !previous) {
            return false;
        }

        for (int i = 0; i < 9; i++) {
            config.set("fate-sigil.recipe.slot-" + (i + 1), DEFAULT_RECIPE.get(i));
        }

        return true;
    }

    private static boolean recipeMatches(FileConfiguration config, List<String> recipe) {
        for (int i = 0; i < 9; i++) {
            if (!recipe.get(i).equalsIgnoreCase(config.getString("fate-sigil.recipe.slot-" + (i + 1), ""))) {
                return false;
            }
        }

        return true;
    }

    public boolean spreeIngredient(int index) {
        return "SPREE_ITEM".equalsIgnoreCase(this.ingredientName(index));
    }

    public String ingredientName(int index) {
        if (index >= 1 && index <= 9) {
            return this.plugin.getConfig().getString("fate-sigil.recipe.slot-" + index, DEFAULT_RECIPE.get(index - 1));
        } else {
            throw new IllegalArgumentException("Cell must be 1..9");
        }
    }

    public Material ingredient(int index) {
        String raw = this.ingredientName(index);
        if ("SPREE_ITEM".equalsIgnoreCase(raw)) {
            return Material.HEART_OF_THE_SEA;
        }

        Material result = raw == null ? null : Material.matchMaterial(raw);
        return result != null && !result.isAir() && result.isItem() ? result : Material.AIR;
    }

    public void registerRecipe() {
        Bukkit.removeRecipe(this.recipeKey);
        if (this.plugin.getConfig().getBoolean("fate-sigil.recipe.enabled", true)) {
            char[] grid = new char[9];
            Map<Character, RecipeChoice> ingredients = new LinkedHashMap<>();

            for (int i = 0; i < 9; i++) {
                Material material = this.ingredient(i + 1);
                if (material.isAir()) {
                    grid[i] = ' ';
                } else {
                    char letter = (char)(65 + i);
                    grid[i] = letter;
                    if (this.spreeIngredient(i + 1)) {
                        ingredients.put(letter, new ExactChoice(this.plugin.streaks().createSpreeItem(1)));
                    } else {
                        ingredients.put(letter, new MaterialChoice(material));
                    }
                }
            }

            if (ingredients.isEmpty()) {
                this.plugin.getLogger().warning("Empty Fate Sigil recipe; no crafting recipe registered.");
            } else {
                ShapedRecipe recipe = new ShapedRecipe(this.recipeKey, this.item());
                recipe.shape(new String(grid, 0, 3), new String(grid, 3, 3), new String(grid, 6, 3));
                ingredients.forEach(recipe::setIngredient);
                if (!Bukkit.addRecipe(recipe)) {
                    this.plugin.getLogger().warning("Fate Sigil recipe registration failed.");
                }
            }
        }
    }

    public int give(Player player, int count) {
        if (count >= 1 && count <= 64) {
            ItemStack item = this.item();
            item.setAmount(count);
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
            int dropped = 0;

            for (ItemStack extra : leftovers.values()) {
                dropped += extra.getAmount();
                player.getWorld().dropItemNaturally(player.getLocation(), extra);
            }

            return dropped;
        } else {
            throw new IllegalArgumentException("Give between 1 and 64 Sigils.");
        }
    }

    public boolean has(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (this.isSigil(item)) {
                return true;
            }
        }

        return false;
    }

    public boolean consume(Player player) {
        ItemStack[] contents = player.getInventory().getContents();

        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (this.isSigil(item)) {
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                } else {
                    contents[i] = null;
                }

                player.getInventory().setContents(contents);
                SpreeAchievements.spent(player);
                return true;
            }
        }

        return false;
    }

    @EventHandler
    public void interact(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            if (event.getHand() != null) {
                Player player = event.getPlayer();
                ItemStack held = event.getHand() == EquipmentSlot.HAND
                    ? player.getInventory().getItemInMainHand()
                    : player.getInventory().getItemInOffHand();
                if (this.isSigil(held)) {
                    event.setCancelled(true);
                    int tick = player.getTicksLived();
                    if (this.usedTick.getOrDefault(player.getUniqueId(), -1) != tick) {
                        this.usedTick.put(player.getUniqueId(), tick);
                        Season3.sigil(player);
                    }
                }
            }
        }
    }
}
