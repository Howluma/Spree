package dev.howluma.spreecore.rules;

import dev.howluma.spreecore.Season3;
import dev.howluma.spreecore.TntBurst247;
import dev.howluma.spreecore.expansion.CreativeInventoryFix;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class InventoryController {
    private final SpreeRulesModule plugin;
    private final ItemNormalizer normalizer;
    private final CarryPolicy policy;
    private final OverflowStore overflow;
    private final long noticeCooldownMillis;
    private final Set<UUID> queued = new HashSet<>();
    private final Set<UUID> auditing = new HashSet<>();
    private final Map<UUID, Long> lastNotice = new HashMap<>();
    private boolean closed;

    InventoryController(
        SpreeRulesModule plugin,
        ItemNormalizer normalizer,
        CarryPolicy policy,
        OverflowStore overflow,
        long noticeCooldownMillis
    ) {
        this.plugin = plugin;
        this.normalizer = normalizer;
        this.policy = policy;
        this.overflow = overflow;
        this.noticeCooldownMillis = noticeCooldownMillis;
    }

    public boolean bypass(Player player) {
        return player.getGameMode() == GameMode.CREATIVE
            ? true
            : CreativeInventoryFix.bypass(player.hasPermission("spree.rules.bypass"), player);
    }

    public void schedule(Player player) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            UUID id = player.getUniqueId();
            if (!this.closed && !this.auditing.contains(id) && this.queued.add(id)) {
                Bukkit.getScheduler().runTask(this.plugin.host(), () -> {
                    this.queued.remove(id);
                    if (!this.closed && player.isOnline()) {
                        this.audit(player);
                    }
                });
            }
        }
    }

    public void close() {
        this.closed = true;
        this.queued.clear();
        this.lastNotice.clear();
    }

    public void forget(Player player) {
        this.lastNotice.remove(player.getUniqueId());
    }

    public Map<CarryPolicy.Kind, Long> counts(Player player) {
        return ((CarryPolicy)Season3.policy(this.policy, player))
            .count(this.slots(player).stream().map(slot -> slot.read().get()).toList());
    }

    public Map<CarryPolicy.Kind, Long> countsWithCursor(Player player, ItemStack cursor) {
        List<ItemStack> items = new ArrayList<>(Arrays.asList(player.getInventory().getContents()));
        items.add(cursor);
        Inventory top = player.getOpenInventory().getTopInventory();
        if (top != null && top.getType() == InventoryType.CRAFTING) {
            for (int slot = 1; slot < top.getSize(); slot++) {
                items.add(top.getItem(slot));
            }
        }

        return ((CarryPolicy)Season3.policy(this.policy, player)).count(items);
    }

    public static boolean isCarriedSlot(InventoryView view, int rawSlot) {
        if (rawSlot < 0) {
            return false;
        }

        Inventory inventory = view.getInventory(rawSlot);
        return inventory instanceof PlayerInventory
            ? true
            : inventory != null
                && inventory == view.getTopInventory()
                && inventory.getType() == InventoryType.CRAFTING
                && rawSlot > 0;
    }

    public boolean audit(Player player) {
        if (player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }

        if (CreativeInventoryFix.isCreative(player)) {
            return true;
        }

        if (this.closed) {
            return false;
        }

        UUID id = player.getUniqueId();
        if (!this.auditing.add(id)) {
            return true;
        }

        try {
            List<InventoryController.Slot> slots = this.slots(player);
            List<InventoryController.Change> changes = new ArrayList<>();
            List<ItemStack> extras = new ArrayList<>();
            Map<CarryPolicy.Kind, Long> remaining = new HashMap<>();
            boolean skipLimits = this.bypass(player);
            CarryPolicy limits = skipLimits ? null : (CarryPolicy)Season3.policy(this.policy, player);

            for (InventoryController.Slot slot : slots) {
                ItemStack before = copy(slot.read().get());
                ItemStack updated = copy(before);
                this.normalizer.normalize(updated);
                if (!skipLimits) {
                    CarryPolicy.TrimResult trimmed = limits.trim(updated, remaining);
                    updated = trimmed.kept();
                    extras.addAll(trimmed.overflow());
                }

                if (!Objects.equals(before, updated)) {
                    changes.add(new InventoryController.Change(slot, before, updated));
                }
            }

            ExcessItemDrops drops = new ExcessItemDrops();
            boolean inventoryWritesStarted = false;

            try {
                drops.stage(player, extras);

                for (InventoryController.Change change : changes) {
                    if (!Objects.equals(change.before(), copy(change.slot().read().get()))) {
                        throw new ExcessItemDrops.Rejected("Inventory changed while excess drops were staged");
                    }
                }

                inventoryWritesStarted = true;

                for (InventoryController.Change change : changes) {
                    change.slot().write().accept(copy(change.after()));
                }

                drops.commit();
            } catch (RuntimeException var24) {
                RuntimeException failure = var24;
                boolean restored = true;
                if (inventoryWritesStarted) {
                    for (InventoryController.Change change : changes) {
                        try {
                            change.slot().write().accept(copy(change.before()));
                        } catch (RuntimeException rollbackFailure) {
                            failure.addSuppressed(rollbackFailure);
                            restored = false;
                        }
                    }

                    for (InventoryController.Change change : changes) {
                        try {
                            if (!Objects.equals(change.before(), copy(change.slot().read().get()))) {
                                throw new IllegalStateException("An inventory slot did not restore its original stack");
                            }
                        } catch (RuntimeException rollbackFailure) {
                            failure.addSuppressed(rollbackFailure);
                            restored = false;
                        }
                    }
                }

                boolean cleaned = true;

                try {
                    if (restored) {
                        drops.discard();
                    } else {
                        drops.freeze();
                    }
                } catch (RuntimeException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                    cleaned = false;
                }

                if (!restored || !cleaned) {
                    this.plugin
                        .getLogger()
                        .severe(
                            "Excess-item rollback failed. Disabling SpreeCore; an admin must inspect "
                                + player.getName()
                                + "'s inventory and any frozen drops at "
                                + player.getLocation()
                                + "."
                        );
                    Bukkit.getPluginManager().disablePlugin(this.plugin.host());
                    this.storageError(player, failure);
                } else if (!extras.isEmpty()) {
                    if (!(failure instanceof ExcessItemDrops.Rejected)) {
                        this.plugin
                            .getLogger()
                            .log(Level.SEVERE, "Could not safely drop excess items for " + player.getName(), failure);
                    }

                    this.notify(player, "Extra items could not be dropped here; your inventory was kept.");
                } else {
                    this.storageError(player, failure);
                }

                return false;
            }

            if (!changes.isEmpty()) {
                player.updateInventory();
            }

            if (!extras.isEmpty()) {
                this.notify(player, "Extra items were dropped beside you.");
            }

            return true;
        } finally {
            this.auditing.remove(id);
        }
    }

    public void claim(Player player) {
        if (this.audit(player)) {
            UUID id = player.getUniqueId();

            try {
                List<ItemStack> stored = this.overflow.load(id);
                if (stored.isEmpty()) {
                    send(player, "You have no saved excess items.");
                    return;
                }

                ItemStack[] original = cloneContents(player.getInventory().getStorageContents());
                ItemStack[] planned = cloneContents(original);
                Map<CarryPolicy.Kind, Long> held = new HashMap<>();
                held.putAll(this.counts(player));
                List<ItemStack> pending = new ArrayList<>();
                long claimed = 0L;

                for (ItemStack saved : stored) {
                    ItemStack item = saved.clone();
                    this.normalizer.normalize(item);
                    int allowed = this.bypass(player)
                        ? item.getAmount()
                        : ((CarryPolicy)Season3.policy(this.policy, player)).allowedAmount(item, held);
                    int taken = insert(planned, withAmount(item, allowed), player.getInventory().getMaxStackSize());
                    if (taken > 0) {
                        adjust(held, ((CarryPolicy)Season3.policy(this.policy, player)).count(withAmount(item, taken)), 1);
                        claimed += taken;
                    }

                    if (taken < item.getAmount()) {
                        pending.add(withAmount(item, item.getAmount() - taken));
                    }
                }

                if (claimed == 0L) {
                    send(player, "Your saved items cannot fit yet. Free inventory space or use/store some limited items first.");
                    return;
                }

                this.overflow.save(id, pending);
                this.auditing.add(id);

                try {
                    player.getInventory().setStorageContents(planned);
                } catch (RuntimeException failure) {
                    boolean restored = true;

                    try {
                        player.getInventory().setStorageContents(original);
                    } catch (RuntimeException restoreFailure) {
                        failure.addSuppressed(restoreFailure);
                        restored = false;
                    }

                    try {
                        this.overflow.save(id, stored);
                    } catch (IOException restoreFailure) {
                        failure.addSuppressed(restoreFailure);
                        restored = false;
                    }

                    if (!restored) {
                        this.plugin
                            .getLogger()
                            .severe(
                                "Claim rollback failed. Disabling SpreeCore; an admin must inspect the player's inventory and overflow file."
                            );
                        Bukkit.getPluginManager().disablePlugin(this.plugin.host());
                    }

                    throw failure;
                } finally {
                    this.auditing.remove(id);
                }

                player.updateInventory();
                send(player, "Returned " + claimed + " item(s). " + pending.size() + " stack(s) remain saved.");
            } catch (IOException | RuntimeException failure) {
                this.storageError(player, failure);
            }
        }
    }

    public void notifyLimit(Player player) {
        this.notify(player, "Carry limit: " + limitsText((CarryPolicy)Season3.policy(this.policy, player)) + ". Split a stack if only part will fit.");
    }

    public void notify(Player player, String message) {
        long now = System.currentTimeMillis();
        Long previous = this.lastNotice.get(player.getUniqueId());
        if (previous == null || now - previous >= this.noticeCooldownMillis) {
            this.lastNotice.put(player.getUniqueId(), now);
            send(player, message);
        }
    }

    public String limitsText(CommandSender reader) {
        return limitsText(reader instanceof Player player ? (CarryPolicy)Season3.policy(this.policy, player) : this.policy);
    }

    private static String limitsText(CarryPolicy policy) {
        Map<Material, Integer> limits = policy.limits();
        int totems = limits.getOrDefault(Material.TOTEM_OF_UNDYING, 0);
        return TntBurst247.appendLimitText(
            totems
                + (totems == 1 ? " totem, " : " totems, ")
                + limits.getOrDefault(Material.COBWEB, 0)
                + " cobwebs, "
                + limits.getOrDefault(Material.EXPERIENCE_BOTTLE, 0)
                + " XP bottles, "
                + limits.getOrDefault(Material.TIPPED_ARROW, 0)
                + " of each tipped arrow type, no wind charge limit",
            limits
        );
    }

    static void send(Player player, String message) {
        player.sendMessage(Component.text("[Spree] ", NamedTextColor.BLUE).append(Component.text(message, NamedTextColor.GRAY)));
    }

    private void storageError(Player player, Exception failure) {
        this.plugin.getLogger().log(Level.SEVERE, "Cannot safely move overflow items for " + player.getName(), failure);
        this.notify(player, "Could not complete the item transfer. Please contact an admin before retrying.");
    }

    private List<InventoryController.Slot> slots(Player player) {
        List<InventoryController.Slot> slots = new ArrayList<>();
        PlayerInventory inventory = player.getInventory();
        slots.add(new InventoryController.Slot(inventory::getItemInOffHand, inventory::setItemInOffHand));
        int held = inventory.getHeldItemSlot();
        slots.add(this.inventorySlot(inventory, held));

        for (int i = 0; i < inventory.getSize(); i++) {
            if (i != 40 && i != held) {
                slots.add(this.inventorySlot(inventory, i));
            }
        }

        slots.add(new InventoryController.Slot(player::getItemOnCursor, player::setItemOnCursor));
        Inventory top = player.getOpenInventory().getTopInventory();
        if (top != null && top.getType() == InventoryType.CRAFTING) {
            for (int i = 1; i < top.getSize(); i++) {
                slots.add(this.inventorySlot(top, i));
            }
        }

        return slots;
    }

    private InventoryController.Slot inventorySlot(Inventory inventory, int index) {
        return new InventoryController.Slot(() -> inventory.getItem(index), item -> inventory.setItem(index, item));
    }

    public static ItemStack copy(ItemStack item) {
        return empty(item) ? null : item.clone();
    }

    public static boolean empty(ItemStack item) {
        return item == null || item.getType().isAir() || item.getAmount() <= 0;
    }

    public static ItemStack withAmount(ItemStack item, int amount) {
        if (!empty(item) && amount > 0) {
            ItemStack clone = item.clone();
            clone.setAmount(amount);
            return clone;
        } else {
            return null;
        }
    }

    public static void adjust(Map<CarryPolicy.Kind, Long> target, Map<CarryPolicy.Kind, Long> delta, int sign) {
        delta.forEach(
            (material, quantity) -> {
                long existing = target.getOrDefault(material, 0L);
                long next = sign < 0
                    ? Math.max(0L, existing - quantity)
                    : (Long.MAX_VALUE - existing < quantity ? Long.MAX_VALUE : existing + quantity);
                target.put(material, next);
            }
        );
    }

    public static int storageRoom(Player player, ItemStack item) {
        if (empty(item)) {
            return 0;
        }

        int maximum = Math.min(item.getMaxStackSize(), player.getInventory().getMaxStackSize());
        int room = 0;

        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (empty(slot)) {
                room += maximum;
            } else if (slot.isSimilar(item)) {
                room += Math.max(0, maximum - slot.getAmount());
            }
        }

        return room;
    }

    private static int insert(ItemStack[] slots, ItemStack item, int inventoryMax) {
        if (empty(item)) {
            return 0;
        }

        int remaining = item.getAmount();
        int maximum = Math.min(item.getMaxStackSize(), inventoryMax);

        for (ItemStack slot : slots) {
            if (!empty(slot) && slot.isSimilar(item)) {
                int take = Math.min(remaining, Math.max(0, maximum - slot.getAmount()));
                slot.setAmount(slot.getAmount() + take);
                remaining -= take;
            }
        }

        for (int i = 0; i < slots.length && remaining > 0; i++) {
            if (empty(slots[i])) {
                int take = Math.min(remaining, maximum);
                slots[i] = withAmount(item, take);
                remaining -= take;
            }
        }

        return item.getAmount() - remaining;
    }

    private static ItemStack[] cloneContents(ItemStack[] contents) {
        return Arrays.stream(contents).map(InventoryController::copy).toArray(ItemStack[]::new);
    }

    private record Change(InventoryController.Slot slot, ItemStack before, ItemStack after) {
    }

    private record Slot(Supplier<ItemStack> read, Consumer<ItemStack> write) {
    }
}
