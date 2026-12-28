package dev.howluma.spreecore;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class MenuManager implements Listener {
    private final SpreeCorePlugin plugin;

    MenuManager(SpreeCorePlugin var1) {
        this.plugin = var1;
    }

    private MenuManager.Holder holder(MenuManager.Screen screen) {
        return new MenuManager.Holder(screen, null, 0, null);
    }

    private Inventory create(MenuManager.Holder h, int rows, String title) {
        h.inv = Bukkit.createInventory(h, rows * 9, Text.c(title));

        for (int slot = 0; slot < h.inv.getSize(); slot++) {
            if (rows != 6 || slot >= 45) {
                h.inv
                    .setItem(
                        slot,
                        this.icon(
                            slot % 9 != 0 && slot % 9 != 8
                                ? Material.BLACK_STAINED_GLASS_PANE
                                : Material.BLUE_STAINED_GLASS_PANE,
                            "&8"
                        )
                    );
            }
        }

        return h.inv;
    }

    private ItemStack icon(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(Text.c(name));
        meta.setLore(Arrays.stream(lore).map(Text::c).toList());
        if (material == Material.ECHO_SHARD) {
            this.plugin.models().sigil(meta);
        }

        if (material == Material.HEART_OF_THE_SEA) {
            this.plugin.models().token(meta);
        }

        item.setItemMeta(meta);
        return item;
    }

    private void foot(Inventory inv, int page, int maximum, String back) {
        inv.setItem(45, this.icon(Material.ARROW, "&9Previous Page", "&7Page " + (page + 1) + " of " + (maximum + 1)));
        inv.setItem(
            48,
            this.icon(
                Material.BOOK,
                "&fHelp",
                "&7Left click: increase number / toggle",
                "&7Right click: decrease number",
                "&7Shift + Left: enter exact value in chat",
                "&7Shift + Right: restore default",
                "&7Text settings: click to edit in chat"
            )
        );
        inv.setItem(49, this.icon(Material.ARROW, back));
        inv.setItem(50, this.icon(Material.CLOCK, "&9Page " + (page + 1) + " / " + (maximum + 1)));
        inv.setItem(53, this.icon(Material.ARROW, "&9Next Page"));
    }

    public void openMain(Player var1) {
        Season3.open(var1);
    }

    public void openAdmin(Player var1) {
        CleanCommands.adminMenu(var1);
    }

    public void openLegendary(Player var1) {
        PublicLegendaryCatalog.openMenu(this, var1);
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (top.getHolder() instanceof MenuManager.Holder h) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player p) {
                int slot = event.getRawSlot();
                if (slot >= 0 && slot < top.getSize()) {
                    ClickType click = event.getClick();
                    Bukkit.getScheduler().runTask(this.plugin, () -> {
                        if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() == h) {
                            this.handleClick(p, h, slot, click);
                        }
                    });
                }
            }
        }
    }

    private void handleClick(Player var1, MenuManager.Holder var2, int var3, ClickType var4) {
        PublicLegendaryCatalog.click(this, var1, var2, var3, var4);
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuManager.Holder) {
            event.setCancelled(true);
        }
    }

    private static final class Holder implements InventoryHolder {
        final MenuManager.Screen screen;
        final UUID target;
        final int page;
        final String category;
        final Map<Integer, UUID> players = new HashMap<>();
        final Map<Integer, String> entries = new HashMap<>();
        Inventory inv;

        Holder(MenuManager.Screen screen, UUID target, int page, String category) {
            this.screen = screen;
            this.target = target;
            this.page = page;
            this.category = category;
        }

        @Override
        public Inventory getInventory() {
            return this.inv;
        }
    }

    private enum Screen {
        MAIN,
        ADMIN,
        PLAYERS,
        PLAYER,
        EVENTS,
        FREEZE,
        LEGENDARY,
        SETTINGS,
        SETTINGS_CATEGORY;
    }
}
