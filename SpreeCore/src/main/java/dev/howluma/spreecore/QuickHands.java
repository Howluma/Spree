package dev.howluma.spreecore;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class QuickHands implements Listener {
    private final SpreeCorePlugin plugin;
    private final NamespacedKey originalSeconds;
    private final Map<UUID, Set<Inventory>> pending = new HashMap<>();

    QuickHands(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.originalSeconds = new NamespacedKey(plugin, "quick_hands_original_seconds");
    }

    private boolean marked(ItemStack item) {
        return item != null
            && item.hasItemMeta()
            && item.getItemMeta().getPersistentDataContainer().has(this.originalSeconds, PersistentDataType.FLOAT);
    }

    private boolean eligible(ItemStack item) {
        if (item != null && !item.getType().isAir() && item.hasData(DataComponentTypes.CONSUMABLE)) {
            Material type = item.getType();
            boolean drink = type == Material.POTION || type == Material.HONEY_BOTTLE;
            return !type.isEdible() && !drink
                ? false
                : this.marked(item) || !item.isDataOverridden(DataComponentTypes.CONSUMABLE);
        } else {
            return false;
        }
    }

    private ItemStack modify(ItemStack original, boolean active) {
        if (original != null && !original.getType().isAir()) {
            boolean ours = this.marked(original);
            if (ours || active && this.eligible(original)) {
                Consumable component = original.getData(DataComponentTypes.CONSUMABLE);
                if (component == null) {
                    return null;
                }

                ItemMeta meta = original.getItemMeta();
                if (meta == null) {
                    return null;
                }

                Float stored = meta.getPersistentDataContainer().get(this.originalSeconds, PersistentDataType.FLOAT);
                float originalTime = stored == null ? component.consumeSeconds() : stored;
                if (active
                    && ours
                    && Math.abs(
                            component.consumeSeconds()
                                - Math.max(
                                    0.05F,
                                    originalTime
                                        * (float)this.plugin
                                            .getConfig()
                                            .getDouble("talents.quick-hands.consume-time-multiplier", 0.9)
                                )
                        )
                        < 0.001F) {
                    return null;
                }

                ItemStack changed = original.clone();
                ItemMeta update = changed.getItemMeta();
                if (active) {
                    update.getPersistentDataContainer().set(this.originalSeconds, PersistentDataType.FLOAT, originalTime);
                } else {
                    update.getPersistentDataContainer().remove(this.originalSeconds);
                }

                changed.setItemMeta(update);
                changed.setData(
                    DataComponentTypes.CONSUMABLE,
                    component.toBuilder()
                        .consumeSeconds(
                            active
                                ? Math.max(
                                    0.05F,
                                    originalTime
                                        * (float)this.plugin
                                            .getConfig()
                                            .getDouble("talents.quick-hands.consume-time-multiplier", 0.9)
                                )
                                : originalTime
                        )
                        .build()
                );
                return changed;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private void restoreContainer(Inventory inv) {
        if (inv != null && !(inv instanceof PlayerInventory)) {
            ItemStack[] items = inv.getStorageContents();
            boolean changed = false;

            for (int i = 0; i < items.length; i++) {
                ItemStack revised = this.modify(items[i], false);
                if (revised != null) {
                    items[i] = revised;
                    changed = true;
                }
            }

            if (changed) {
                inv.setStorageContents(items);
            }
        }
    }

    public void refresh(Player player) {
        if (!Season22Consumption.using(player)) {
            if (player.getGameMode() != GameMode.CREATIVE) {
                if (player.isOnline() && !player.isDead()) {
                    boolean active = this.plugin.progression().hasTalent(player, "quick_hands");
                    PlayerInventory inv = player.getInventory();
                    ItemStack[] items = inv.getStorageContents();
                    boolean changed = false;

                    for (int i = 0; i < items.length; i++) {
                        ItemStack revised = this.modify(items[i], active);
                        if (revised != null) {
                            items[i] = revised;
                            changed = true;
                        }
                    }

                    if (changed) {
                        inv.setStorageContents(items);
                    }

                    ItemStack off = this.modify(inv.getItemInOffHand(), active);
                    if (off != null) {
                        inv.setItemInOffHand(off);
                    }
                }
            }
        }
    }

    private void cleanCarried(Player player) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            PlayerInventory inv = player.getInventory();
            ItemStack[] items = inv.getStorageContents();
            boolean changed = false;

            for (int i = 0; i < items.length; i++) {
                ItemStack revised = this.modify(items[i], false);
                if (revised != null) {
                    items[i] = revised;
                    changed = true;
                }
            }

            if (changed) {
                inv.setStorageContents(items);
            }

            ItemStack off = this.modify(inv.getItemInOffHand(), false);
            if (off != null) {
                inv.setItemInOffHand(off);
            }
        }
    }

    private void schedule(Player player, Inventory outside) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            UUID id = player.getUniqueId();
            Set<Inventory> existing = this.pending.get(id);
            if (existing != null) {
                if (outside != null) {
                    existing.add(outside);
                }
            } else {
                Set<Inventory> targets = Collections.newSetFromMap(new IdentityHashMap<>());
                if (outside != null) {
                    targets.add(outside);
                }

                this.pending.put(id, targets);
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    Set<Inventory> queued = this.pending.remove(id);
                    if (queued != null) {
                        for (Inventory inv : queued) {
                            this.restoreContainer(inv);
                        }
                    }

                    if (player.isOnline() && !player.isDead()) {
                        this.refresh(player);
                    }
                });
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void click(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p) {
            this.schedule(p, e.getView().getTopInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void drag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p) {
            this.schedule(p, e.getView().getTopInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void close(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p) {
            this.schedule(p, e.getInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void drop(PlayerDropItemEvent e) {
        ItemStack revised = this.modify(e.getItemDrop().getItemStack(), false);
        if (revised != null) {
            e.getItemDrop().setItemStack(revised);
        }

        this.schedule(e.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void death(PlayerDeathEvent e) {
        if (!e.getKeepInventory()) {
            for (int i = 0; i < e.getDrops().size(); i++) {
                ItemStack revised = this.modify(e.getDrops().get(i), false);
                if (revised != null) {
                    e.getDrops().set(i, revised);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void consumed(PlayerItemConsumeEvent e) {
        if (this.plugin.progression().hasTalent(e.getPlayer(), "quick_hands") && this.marked(e.getItem())) {
            this.plugin.talentFeedback().passive(e.getPlayer(), "quick_hands");
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        this.pending.remove(e.getPlayer().getUniqueId());
        this.cleanCarried(e.getPlayer());
    }

    public void shutdown() {
        this.pending.clear();

        for (Player p : Bukkit.getOnlinePlayers()) {
            this.cleanCarried(p);
        }
    }
}
