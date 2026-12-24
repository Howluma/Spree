package dev.howluma.spreecore;

import java.util.EnumMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class SpecialistItems implements Listener {
    private static final Map<Material, Material> PROMOTE = new EnumMap<>(Material.class);
    private static final Map<Material, Material> DEMOTE = new EnumMap<>(Material.class);
    private final SpreeCorePlugin plugin;
    private final NamespacedKey marker;

    private static void map(Material diamond, Material netherite) {
        PROMOTE.put(diamond, netherite);
        DEMOTE.put(netherite, diamond);
    }

    SpecialistItems(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.marker = new NamespacedKey(plugin, "specialist_temporary_netherite");
    }

    static Material promoted(Material type) {
        return PROMOTE.get(type);
    }

    static Material original(Material type) {
        return DEMOTE.get(type);
    }

    public boolean isTemporary(ItemStack stack) {
        return stack != null
            && stack.hasItemMeta()
            && DEMOTE.containsKey(stack.getType())
            && stack.getItemMeta().getPersistentDataContainer().has(this.marker, PersistentDataType.BYTE);
    }

    public boolean matchesLegendary(ItemStack item, LegendaryType legendary) {
        return LegendaryCopperBridge.legacyMatches(item, legendary)
            ? true
            : legendary != null
                && (
                    legendary.material == item.getType()
                        || this.isTemporary(item) && legendary.material == original(item.getType())
                );
    }

    private ItemStack normalize(ItemStack item, boolean privileged) {
        if (item != null && !item.getType().isAir()) {
            Material target = privileged ? promoted(item.getType()) : original(item.getType());
            if (target != null && (privileged || this.isTemporary(item))) {
                ItemStack result = item.clone();
                result.setType(target);
                ItemMeta meta = result.getItemMeta();
                if (meta == null) {
                    return item;
                }

                if (privileged) {
                    meta.getPersistentDataContainer().set(this.marker, PersistentDataType.BYTE, (byte)1);
                } else {
                    meta.getPersistentDataContainer().remove(this.marker);
                }

                result.setItemMeta(meta);
                return result;
            } else {
                return item;
            }
        } else {
            return item;
        }
    }

    private void sync(Player player, boolean eligible) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            if (!player.isDead()) {
                Inventory inventory = player.getInventory();
                ItemStack[] contents = inventory.getContents();
                boolean changed = false;

                for (int slot = 0; slot < contents.length; slot++) {
                    ItemStack updated = this.normalize(contents[slot], eligible);
                    if (updated != contents[slot]) {
                        contents[slot] = updated;
                        changed = true;
                    }
                }

                if (changed) {
                    inventory.setContents(contents);
                }
            }
        }
    }

    public void sync(Player player) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            this.sync(player, this.plugin.progression().hasPrivilege(player, "netherite_specialist"));
        }
    }

    private void revertPlayer(Player player) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            ItemStack[] contents = player.getInventory().getContents();
            boolean changed = false;

            for (int i = 0; i < contents.length; i++) {
                ItemStack next = this.normalize(contents[i], false);
                if (next != contents[i]) {
                    contents[i] = next;
                    changed = true;
                }
            }

            if (changed) {
                player.getInventory().setContents(contents);
            }

            ItemStack cursor = player.getItemOnCursor();
            ItemStack plain = this.normalize(cursor, false);
            if (cursor != plain) {
                player.setItemOnCursor(plain);
            }
        }
    }

    private void revertExternal(Inventory inventory) {
        if (inventory != null && !(inventory instanceof PlayerInventory)) {
            ItemStack[] contents = inventory.getContents();
            boolean changed = false;

            for (int i = 0; i < contents.length; i++) {
                ItemStack next = this.normalize(contents[i], false);
                if (next != contents[i]) {
                    contents[i] = next;
                    changed = true;
                }
            }

            if (changed) {
                inventory.setContents(contents);
            }
        }
    }

    private void afterTransfer(Player player, Inventory external) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (player.getGameMode() != GameMode.CREATIVE) {
                    if (player.isOnline()) {
                        this.revertExternal(external);
                        ItemStack cursor = player.getItemOnCursor();
                        ItemStack plain = this.normalize(cursor, false);
                        if (cursor != plain) {
                            player.setItemOnCursor(plain);
                        }

                        this.sync(player);
                    }
                }
            });
        }
    }

    public void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.sync(player);
        }
    }

    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.revertPlayer(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack stack = event.getItemDrop().getItemStack();
        ItemStack plain = this.normalize(stack, false);
        if (plain != stack) {
            event.getItemDrop().setItemStack(plain);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        for (int i = 0; i < event.getDrops().size(); i++) {
            ItemStack stack = event.getDrops().get(i);
            ItemStack plain = this.normalize(stack, false);
            if (plain != stack) {
                event.getDrops().set(i, plain);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            this.afterTransfer(player, event.getView().getTopInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            this.afterTransfer(player, event.getView().getTopInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            this.revertExternal(event.getInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemFrame(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof ItemFrame frame) {
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (frame.isValid()) {
                    ItemStack displayed = frame.getItem();
                    ItemStack plain = this.normalize(displayed, false);
                    if (plain != displayed) {
                        frame.setItem(plain, false);
                    }

                    if (event.getPlayer().isOnline()) {
                        this.sync(event.getPlayer());
                    }
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            this.revertExternal(event.getInventory());
            this.sync(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (player.isOnline()) {
                    this.sync(player);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHopper(InventoryMoveItemEvent event) {
        if (this.isTemporary(event.getItem())) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(this.plugin, () -> this.revertExternal(event.getSource()));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (event.getPlayer().isOnline()) {
                this.sync(event.getPlayer());
            }
        }, 1L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        this.revertPlayer(event.getPlayer());
    }

    static {
        map(Material.DIAMOND_SWORD, Material.NETHERITE_SWORD);
        map(Material.DIAMOND_AXE, Material.NETHERITE_AXE);
        map(Material.DIAMOND_PICKAXE, Material.NETHERITE_PICKAXE);
        map(Material.DIAMOND_SHOVEL, Material.NETHERITE_SHOVEL);
        map(Material.DIAMOND_HOE, Material.NETHERITE_HOE);
        map(Material.DIAMOND_SPEAR, Material.NETHERITE_SPEAR);
    }
}
