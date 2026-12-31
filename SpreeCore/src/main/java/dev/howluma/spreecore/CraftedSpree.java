package dev.howluma.spreecore;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.RecipeChoice.ExactChoice;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataType;

public final class CraftedSpree {
    public static final int MODEL_SELECTOR = 721052;
    private final SpreeCorePlugin plugin;
    private final NamespacedKey identity;
    private final NamespacedKey recipe;

    public CraftedSpree(SpreeCorePlugin var1) {
        this.plugin = var1;
        this.identity = new NamespacedKey(var1, "crafted_spree");
        this.recipe = new NamespacedKey(var1, "crafted_spree_recipe");
    }

    public boolean isCrafted(ItemStack var1) {
        if (var1 != null && var1.getType() == Material.HEART_OF_THE_SEA && var1.hasItemMeta()) {
            Byte var2 = var1.getItemMeta().getPersistentDataContainer().get(this.identity, PersistentDataType.BYTE);
            return var2 != null && var2 == 1;
        } else {
            return false;
        }
    }

    public ItemStack create(int var1) {
        if (var1 >= 1 && var1 <= 64) {
            ItemStack var2 = new ItemStack(Material.HEART_OF_THE_SEA, var1);
            ItemMeta var3 = var2.getItemMeta();
            var3.setDisplayName(ChatColor.AQUA.toString() + ChatColor.BOLD + "Crafted Spree");
            SpreeItemText.apply(var3, SpreeItemText.crafted(SpreeStorage243.anywhere(this.plugin)));
            var3.getPersistentDataContainer().set(this.identity, PersistentDataType.BYTE, (byte)1);
            if (this.plugin.getConfig().getBoolean("resource-pack.enabled", true)) {
                CustomModelDataComponent var4 = var3.getCustomModelDataComponent();
                var4.setFloats(List.of(721052.0F));
                var3.setCustomModelDataComponent(var4);
            }

            var3.setEnchantmentGlintOverride(false);
            var2.setItemMeta(var3);
            return var2;
        } else {
            throw new IllegalArgumentException("Amount must be 1-64");
        }
    }

    public void registerRecipe() {
        Bukkit.removeRecipe(this.recipe);
        ShapedRecipe var1 = new ShapedRecipe(this.recipe, this.create(1));
        var1.shape("ENE", "NHN", "ENE");
        var1.setIngredient('E', new ExactChoice(new ItemStack(Material.ECHO_SHARD)));
        var1.setIngredient('N', Material.NETHERITE_INGOT);
        var1.setIngredient('H', new ExactChoice(new ItemStack(Material.HEART_OF_THE_SEA)));
        if (!Bukkit.addRecipe(var1)) {
            throw new IllegalStateException("Cannot register Crafted Spree recipe: " + this.recipe);
        }
    }

    public void unregisterRecipe() {
        Bukkit.removeRecipe(this.recipe);
    }

    private ItemStack held(Player var1, EquipmentSlot var2) {
        return var2 == EquipmentSlot.HAND ? var1.getInventory().getItemInMainHand() : var1.getInventory().getItemInOffHand();
    }

    private void hold(Player var1, EquipmentSlot var2, ItemStack var3) {
        if (var2 == EquipmentSlot.HAND) {
            var1.getInventory().setItemInMainHand(var3);
        } else {
            var1.getInventory().setItemInOffHand(var3);
        }
    }

    public void use(Player var1, EquipmentSlot var2) {
        if (!CleanCommands.blockFrozenItem(var1)) {
            if (var2 == EquipmentSlot.HAND || var2 == EquipmentSlot.OFF_HAND) {
                ItemStack var3 = this.held(var1, var2);
                if (this.isCrafted(var3) && !var1.isDead()) {
                    StreakManager var4 = this.plugin.streaks();
                    int var5 = var4.streak(var1);
                    int var6 = CraftedSpreeMath.next(var5, var4.cap());
                    if (var6 == var5) {
                        var1.sendMessage(
                            ChatColor.RED + "Crafted Spree can only raise your spree to " + Math.min(15, var4.cap()) + "."
                        );
                    } else {
                        ItemStack var7 = var3.clone();
                        var7.setAmount(1);
                        ItemStack var8 = var3.clone();
                        if (var8.getAmount() <= 1) {
                            var8 = new ItemStack(Material.AIR);
                        } else {
                            var8.setAmount(var8.getAmount() - 1);
                        }

                        this.hold(var1, var2, var8);

                        try {
                            var4.setStreak(var1.getUniqueId(), var6, false);
                        } finally {
                            if (var4.streak(var1) == var5) {
                                this.restore(var1, var2, var7);
                            }
                        }

                        if (var4.streak(var1) == var6) {
                            var1.sendMessage(ChatColor.AQUA + "+1 Spree " + ChatColor.GRAY + "from Crafted Spree!");
                            var1.playSound(var1.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 1.25F);
                        } else {
                            var1.sendMessage(ChatColor.RED + "Your spree could not be increased normally.");
                        }
                    }
                }
            }
        }
    }

    private void restore(Player var1, EquipmentSlot var2, ItemStack var3) {
        ItemStack var4 = this.held(var1, var2);
        if (var4.getType().isAir()) {
            this.hold(var1, var2, var3);
        } else if (var4.isSimilar(var3) && var4.getAmount() < var4.getMaxStackSize()) {
            ItemStack var7 = var4.clone();
            var7.setAmount(var7.getAmount() + 1);
            this.hold(var1, var2, var7);
        } else {
            for (ItemStack var6 : var1.getInventory().addItem(var3).values()) {
                var1.getWorld().dropItemNaturally(var1.getLocation(), var6);
            }
        }
    }
}
