package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Descriptions and tooltip background of Spree, Crafted Spree and Fate Sigils, and the story line on the Dragon Egg.
 * Items made by an older version are updated when a player joins, picks them up or opens the inventory they are in,
 * because items with different text do not stack.
 */
final class SpreeItemText implements Listener {
    /** All three items share this background from the resource pack. */
    static final NamespacedKey BACKGROUND = new NamespacedKey("howluma", "spree");
    static final List<String> SPREE = spree(SpreeLore.SPREE, "&9&l+1 Spree", false);
    private static final List<String> CRAFTED = spree(SpreeLore.CRAFTED, "&b+1 Spree", false);
    private static final List<String> CRAFTED_ANYWHERE = spree(SpreeLore.CRAFTED, "&b+1 Spree", true);
    static final List<String> SIGIL = with(
        SpreeLore.SIGIL,
        "&7Right-click to reroll one of these:",
        "&b• &7Up to &b3 Perks",
        "&d• &71 &dPrivilege&7, &dTalent &7or &dInfusion",
        "&7A major can switch to another category.",
        "&8One Sigil is used when you confirm"
    );
    private final SpreeCorePlugin plugin;

    private SpreeItemText(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    private static List<String> spree(List<String> story, String gain, boolean anywhere) {
        return with(
            story,
            "&7Right-click to gain " + gain + " &8(max 15)",
            anywhere ? "&7Can be stored in any container." : "&7Can only be stored in your ender chest.",
            anywhere ? "&7Drops from your ender chest when you die." : "&7Stored Spree drops when you die.",
            "&8Does not work during a Spree Freeze"
        );
    }

    /** The story comes first, under the name. */
    private static List<String> with(List<String> story, String... rules) {
        List<String> lines = new ArrayList<>(story);
        lines.addAll(List.of(rules));
        return List.copyOf(lines);
    }

    static List<String> crafted(boolean anywhere) {
        return anywhere ? CRAFTED_ANYWHERE : CRAFTED;
    }

    /** Applies a changed Crafted Spree storage rule to the recipe and to items players can see. */
    static void changed(SpreeCorePlugin plugin) {
        SpreeUpdate220.reload(plugin);
        SpreeItemText text = new SpreeItemText(plugin);
        for (Player player : Bukkit.getOnlinePlayers()) {
            text.refresh(player.getInventory());
            text.refresh(player.getOpenInventory().getTopInventory());
        }
    }

    static void install(SpreeCorePlugin plugin) {
        SpreeItemText text = new SpreeItemText(plugin);
        Bukkit.getPluginManager().registerEvents(text, plugin);
        for (Player player : Bukkit.getOnlinePlayers()) {
            text.refresh(player.getInventory());
        }
    }

    static void apply(ItemMeta meta, List<String> lines) {
        meta.setLore(lines.stream().map(Text::c).toList());
        meta.setTooltipStyle(BACKGROUND);
    }

    private List<String> lines(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        } else if (this.plugin.fate().isSigil(item)) {
            return SIGIL;
        } else if (this.plugin.streaks().isSpreeItem(item)) {
            return SPREE;
        } else {
            return SpreeUpdate220.isCrafted(item) ? crafted(SpreeStorage243.anywhere(this.plugin)) : null;
        }
    }

    /** Changes only the description and background, so a custom name or stack size stays. */
    boolean refresh(ItemStack item) {
        if (item != null && item.getType() == Material.DRAGON_EGG) {
            ItemMeta egg = item.getItemMeta();
            if (egg.hasLore()) {
                return false;
            }

            egg.setLore(SpreeLore.DRAGON_EGG);
            item.setItemMeta(egg);
            return true;
        }

        List<String> lines = this.lines(item);
        if (lines == null) {
            return false;
        }

        ItemMeta before = item.getItemMeta();
        ItemMeta after = before.clone();
        apply(after, lines);
        if (Objects.equals(before, after)) {
            return false;
        }

        item.setItemMeta(after);
        return true;
    }

    void refresh(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (this.refresh(item)) {
                inventory.setItem(slot, item);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void open(InventoryOpenEvent event) {
        this.refresh(event.getInventory());
        this.refresh(event.getPlayer().getInventory());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void close(InventoryCloseEvent event) {
        this.refresh(event.getPlayer().getInventory());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void pickup(EntityPickupItemEvent event) {
        ItemStack item = event.getItem().getItemStack();
        if (event.getEntity() instanceof Player && this.refresh(item)) {
            event.getItem().setItemStack(item);
        }
    }

    /** Called shortly after a player joins. */
    static void joined(SpreeCorePlugin plugin, Player player) {
        new SpreeItemText(plugin).refresh(player.getInventory());
    }
}
