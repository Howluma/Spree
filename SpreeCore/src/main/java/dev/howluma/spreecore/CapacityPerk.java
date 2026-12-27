package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class CapacityPerk implements Listener {
    private final SpreeCorePlugin plugin;
    private final NamespacedKey managedKey;
    private final Map<UUID, Set<Inventory>> pending = new HashMap<>();
    private final Map<UUID, Integer> previousInventoryMax = new HashMap<>();

    CapacityPerk(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.managedKey = new NamespacedKey(plugin, "capacity_managed");
    }

    private int bonus(Player player) {
        return CapacityMath.bonus(this.plugin.perks().bonus(player, PerkType.CAPACITY));
    }

    private static boolean isItem(ItemStack item) {
        return item != null && !item.getType().isAir() && item.getAmount() > 0;
    }

    private boolean managed(ItemStack item) {
        return isItem(item)
            && item.hasItemMeta()
            && item.getItemMeta().getPersistentDataContainer().has(this.managedKey, PersistentDataType.BYTE);
    }

    public ItemStack season3Adjusted(ItemStack item, int bonus) {
        if (isItem(item) && item.getType().getMaxStackSize() > 1) {
            boolean ours = this.managed(item);
            ItemMeta meta = item.getItemMeta();
            if (meta != null && (!meta.hasMaxStackSize() || ours)) {
                int desired = CapacityMath.limit(item.getType().getMaxStackSize(), bonus);
                if (!ours && bonus == 0) {
                    return null;
                }

                if (ours && bonus > 0 && meta.getMaxStackSize() == desired) {
                    return null;
                }

                ItemStack result = item.clone();
                ItemMeta updated = result.getItemMeta();
                if (bonus == 0) {
                    updated.setMaxStackSize(null);
                    updated.getPersistentDataContainer().remove(this.managedKey);
                } else {
                    updated.setMaxStackSize(desired);
                    updated.getPersistentDataContainer().set(this.managedKey, PersistentDataType.BYTE, (byte)1);
                }

                result.setItemMeta(updated);
                return result;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private ItemStack original(ItemStack item) {
        ItemStack reverted = this.season3Adjusted(item, 0);
        return reverted == null ? item.clone() : reverted;
    }

    private void giveOrDrop(Player player, ItemStack spare) {
        if (isItem(spare)) {
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(spare);

            for (ItemStack left : leftovers.values()) {
                for (int n : CapacityMath.split(left.getAmount(), left.getMaxStackSize())) {
                    ItemStack one = left.clone();
                    one.setAmount(n);
                    player.getWorld().dropItemNaturally(player.getLocation(), one);
                }
            }
        }
    }

    public void refresh(Player player) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            if (player.isOnline() && !player.isDead()) {
                PlayerInventory inventory = player.getInventory();
                int extra = this.bonus(player);
                int newMax = CapacityMath.limit(64, extra);
                UUID id = player.getUniqueId();
                if (extra > 0) {
                    this.previousInventoryMax.putIfAbsent(id, inventory.getMaxStackSize());
                    if (inventory.getMaxStackSize() != newMax) {
                        inventory.setMaxStackSize(newMax);
                    }
                } else {
                    Integer restore = this.previousInventoryMax.remove(id);
                    if (restore != null && inventory.getMaxStackSize() != restore) {
                        inventory.setMaxStackSize(restore);
                    }
                }

                ItemStack[] contents = inventory.getStorageContents();
                List<ItemStack> overflow = new ArrayList<>();
                boolean changed = false;

                for (int i = 0; i < contents.length; i++) {
                    ItemStack updated = this.season3Adjusted(contents[i], extra);
                    if (updated != null) {
                        int max = updated.getMaxStackSize();
                        if (updated.getAmount() > max) {
                            int remain = updated.getAmount() - max;
                            updated.setAmount(max);
                            ItemStack spare = updated.clone();
                            spare.setAmount(remain);
                            overflow.add(spare);
                        }

                        contents[i] = updated;
                        changed = true;
                    }
                }

                if (changed) {
                    inventory.setStorageContents(contents);
                }

                ItemStack changedOffhand = this.season3Adjusted(inventory.getItemInOffHand(), extra);
                if (changedOffhand != null) {
                    int max = changedOffhand.getMaxStackSize();
                    if (changedOffhand.getAmount() > max) {
                        int extraCount = changedOffhand.getAmount() - max;
                        changedOffhand.setAmount(max);
                        ItemStack spare = changedOffhand.clone();
                        spare.setAmount(extraCount);
                        overflow.add(spare);
                    }

                    inventory.setItemInOffHand(changedOffhand);
                }

                for (ItemStack spare : overflow) {
                    this.giveOrDrop(player, spare);
                }
            }
        }
    }

    private void cleanContainer(Inventory inventory, Player player) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            if (inventory != null && !(inventory instanceof PlayerInventory)) {
                ItemStack[] contents = inventory.getStorageContents();
                List<ItemStack> overflow = new ArrayList<>();
                boolean changed = false;

                for (int i = 0; i < contents.length; i++) {
                    ItemStack stack = contents[i];
                    if (this.managed(stack)) {
                        ItemStack standard = this.original(stack);
                        int max = standard.getMaxStackSize();
                        if (standard.getAmount() > max) {
                            int remaining = standard.getAmount() - max;
                            standard.setAmount(max);
                            ItemStack extra = standard.clone();
                            extra.setAmount(remaining);
                            overflow.add(extra);
                        }

                        contents[i] = standard;
                        changed = true;
                    }
                }

                if (changed) {
                    inventory.setStorageContents(contents);
                }

                for (ItemStack item : overflow) {
                    Map<Integer, ItemStack> left = inventory.addItem(item);

                    for (ItemStack remaining : left.values()) {
                        this.giveOrDrop(player, remaining);
                    }
                }
            }
        }
    }

    private void schedule(Player player, Inventory outside) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            UUID id = player.getUniqueId();
            Set<Inventory> targets = this.pending.get(id);
            if (targets != null) {
                if (outside != null) {
                    targets.add(outside);
                }
            } else {
                targets = Collections.newSetFromMap(new IdentityHashMap<>());
                if (outside != null) {
                    targets.add(outside);
                }

                this.pending.put(id, targets);
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    Set<Inventory> queued = this.pending.remove(id);
                    if (player.isOnline() && !player.isDead()) {
                        if (queued != null) {
                            for (Inventory external : queued) {
                                this.cleanContainer(external, player);
                            }
                        }

                        this.refresh(player);
                    }
                });
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void clicked(InventoryClickEvent event) {
        Season3.capacityClick(this, event);
        if (event.getWhoClicked() instanceof Player player) {
            this.schedule(player, event.getView().getTopInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void dragged(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            this.schedule(player, event.getView().getTopInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void closed(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            this.schedule(player, event.getInventory());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void pickedUp(PlayerAttemptPickupItemEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            Player player = event.getPlayer();
            Item entity = event.getItem();
            ItemStack ground = entity.getItemStack();
            int added = this.bonus(player);
            ItemStack boosted = this.season3Adjusted(ground, added);
            if (boosted != null) {
                int originalAmount = ground.getAmount();
                player.getInventory().setMaxStackSize(CapacityMath.limit(64, added));
                Map<Integer, ItemStack> leftovers = player.getInventory().addItem(boosted);
                int remaining = leftovers.values().stream().mapToInt(ItemStack::getAmount).sum();
                event.setCancelled(true);
                if (remaining < originalAmount) {
                    if (remaining == 0) {
                        entity.remove();
                    } else {
                        ItemStack rest = ground.clone();
                        rest.setAmount(remaining);
                        entity.setItemStack(rest);
                    }

                    this.schedule(player, null);
                }
            }
        }
    }

    private void normalizeDrop(Item entity) {
        ItemStack stack = entity.getItemStack();
        if (this.managed(stack)) {
            ItemStack original = this.original(stack);
            int[] parts = CapacityMath.split(original.getAmount(), original.getMaxStackSize());
            if (parts.length == 0) {
                entity.remove();
            } else {
                original.setAmount(parts[0]);
                entity.setItemStack(original);

                for (int i = 1; i < parts.length; i++) {
                    ItemStack next = original.clone();
                    next.setAmount(parts[i]);
                    entity.getWorld().dropItemNaturally(entity.getLocation(), next);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void dropped(PlayerDropItemEvent event) {
        this.normalizeDrop(event.getItemDrop());
        this.schedule(event.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void died(PlayerDeathEvent event) {
        if (!event.getKeepInventory()) {
            List<ItemStack> normalized = new ArrayList<>();

            for (ItemStack stack : event.getDrops()) {
                if (!this.managed(stack)) {
                    normalized.add(stack);
                } else {
                    ItemStack vanilla = this.original(stack);

                    for (int n : CapacityMath.split(vanilla.getAmount(), vanilla.getMaxStackSize())) {
                        ItemStack part = vanilla.clone();
                        part.setAmount(n);
                        normalized.add(part);
                    }
                }
            }

            event.getDrops().clear();
            event.getDrops().addAll(normalized);
        }
    }

    @EventHandler
    public void joined(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.refresh(event.getPlayer()), 5L);
    }

    @EventHandler
    public void respawned(PlayerRespawnEvent event) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.refresh(event.getPlayer()), 3L);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        this.pending.remove(id);
        Integer previous = this.previousInventoryMax.remove(id);
        if (previous != null) {
            event.getPlayer().getInventory().setMaxStackSize(previous);
        }
    }

    public void shutdown() {
        this.pending.clear();

        for (Player player : Bukkit.getOnlinePlayers()) {
            Integer previous = this.previousInventoryMax.remove(player.getUniqueId());
            if (previous != null) {
                player.getInventory().setMaxStackSize(previous);
            }
        }
    }
}
