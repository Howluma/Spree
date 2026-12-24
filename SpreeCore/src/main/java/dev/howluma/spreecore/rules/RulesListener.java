package dev.howluma.spreecore.rules;

import dev.howluma.spreecore.Season3;
import dev.howluma.spreecore.expansion.CreativeInventoryFix;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import io.papermc.paper.event.player.PlayerTradeEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

public final class RulesListener implements Listener {
    private final SpreeRulesModule plugin;
    private final Set<UUID> queuedGroundItems = new HashSet<>();

    public RulesListener(SpreeRulesModule plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent var1) {
        if (var1.getWhoClicked().getGameMode() != GameMode.CREATIVE) {
            if (!CreativeInventoryFix.isCreativeEvent(var1)) {
                if (var1.getWhoClicked() instanceof Player var2) {
                    InventoryController var8 = this.plugin.controller();
                    var8.schedule(var2);
                    if (var1 instanceof InventoryCreativeEvent var9) {
                        this.creative(var9, var2);
                    } else if (var1.getAction() != InventoryAction.NOTHING) {
                        ItemStack var4 = InventoryController.copy(var1.getCurrentItem());
                        ItemStack var5 = InventoryController.copy(var1.getCursor());
                        boolean var6 = this.plugin.normalizer().normalize(var4);
                        boolean var7 = this.plugin.normalizer().normalize(var5);
                        if (var6 || var7) {
                            var1.setCancelled(true);
                            if (var6) {
                                var1.setCurrentItem(var4);
                            }

                            if (var7) {
                                var2.setItemOnCursor(var5);
                            }

                            var8.notify(var2, "Item updated to Spree's rules. Click it again to move it.");
                        }
                    }
                }
            }
        }
    }

    private void creative(InventoryCreativeEvent var1, Player var2) {
    }

    private void collect(InventoryClickEvent event, ItemStack cursor, Map<Material, Long> after) {
        if (!InventoryController.empty(cursor)) {
            int space = Math.max(0, cursor.getMaxStackSize() - cursor.getAmount());
            InventoryView view = event.getView();
            Map<Integer, Integer> consumed = new HashMap<>();

            for (int pass = 0; pass < 2 && space > 0; pass++) {
                for (int slot = 0; slot < view.countSlots() && space > 0; slot++) {
                    if (view.getSlotType(slot) != SlotType.RESULT) {
                        ItemStack item = safeGetItem(view, slot);
                        if (!InventoryController.empty(item)
                            && item.isSimilar(cursor)
                            && (pass != 0 || item.getAmount() < item.getMaxStackSize())) {
                            int available = item.getAmount() - consumed.getOrDefault(slot, 0);
                            int moved = Math.min(space, available);
                            if (moved > 0) {
                                if (!InventoryController.isCarriedSlot(view, slot)) {
                                    this.add(after, item, moved);
                                }

                                consumed.merge(slot, moved, Integer::sum);
                                space -= moved;
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent var1) {
        if (var1.getWhoClicked().getGameMode() != GameMode.CREATIVE) {
            if (!CreativeInventoryFix.isCreativeEvent(var1)) {
                if (var1.getWhoClicked() instanceof Player var2) {
                    this.plugin.controller().schedule(var2);
                    ItemStack var4 = InventoryController.copy(var1.getOldCursor());
                    if (this.plugin.normalizer().normalize(var4)) {
                        var1.setCancelled(true);
                        Bukkit.getScheduler().runTask(this.plugin.host(), () -> {
                            if (var2.isOnline()) {
                                this.plugin.controller().audit(var2);
                            }
                        });
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!CreativeInventoryFix.isCreativeEvent(event)) {
            if (event.getEntity() instanceof Player player) {
                Item entity = event.getItem();
                ItemStack item = entity.getItemStack();
                ItemStack normalized = item.clone();
                if (this.plugin.normalizer().normalize(normalized)) {
                    event.setCancelled(true);
                    if (this.queuedGroundItems.add(entity.getUniqueId())) {
                        Bukkit.getScheduler().runTask(this.plugin.host(), () -> {
                            this.queuedGroundItems.remove(entity.getUniqueId());
                            if (entity.isValid()) {
                                ItemStack fullStack = entity.getItemStack();
                                if (this.plugin.normalizer().normalize(fullStack)) {
                                    entity.setItemStack(fullStack);
                                }
                            }
                        });
                    }
                } else {
                    if (!this.plugin.controller().bypass(player)) {
                        int wouldPickup = Math.min(item.getAmount(), InventoryController.storageRoom(player, item));
                        int allowed = ((CarryPolicy)Season3.policy(this.plugin.policy(), player))
                            .allowedAmount(item, this.plugin.controller().counts(player));
                        if (allowed <= 0
                            && ((CarryPolicy)Season3.policy(this.plugin.policy(), player)).limits().containsKey(item.getType())
                            )
                         {
                            event.setCancelled(true);
                            this.plugin.controller().notifyLimit(player);
                        }
                    }

                    if (!event.isCancelled()) {
                        this.plugin.controller().schedule(player);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMerchantOpen(InventoryOpenEvent var1) {
        MerchantRules208.open(var1, this.plugin.normalizer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            if (event.getPlayer() instanceof Player player) {
                this.plugin.controller().schedule(player);
                Inventory inventory = event.getInventory();
                if (inventory.getType() != InventoryType.MERCHANT) {
                    if (inventory.getLocation() != null || inventory.getType() == InventoryType.ENDER_CHEST) {
                        Bukkit.getScheduler().runTask(this.plugin.host(), () -> this.normalizeInventory(inventory));
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            if (event.getPlayer() instanceof Player player) {
                this.plugin.controller().schedule(player);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSlotChange(PlayerInventorySlotChangeEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            this.plugin.controller().schedule(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        this.plugin.controller().schedule(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        this.plugin.controller().schedule(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        this.plugin.controller().schedule(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        this.plugin.controller().forget(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            if (!CreativeInventoryFix.isCreativeEvent(event)) {
                ItemStack item = event.getPlayer().getInventory().getItem(event.getNewSlot());
                if (this.plugin.normalizer().normalize(item)) {
                    event.getPlayer().getInventory().setItem(event.getNewSlot(), item);
                }

                this.plugin.controller().schedule(event.getPlayer());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            ItemStack main = event.getPlayer().getInventory().getItemInMainHand();
            if (this.plugin.normalizer().normalize(main)) {
                event.getPlayer().getInventory().setItemInMainHand(main);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            ItemStack main = event.getMainHandItem();
            ItemStack off = event.getOffHandItem();
            if (this.plugin.normalizer().normalize(main)) {
                event.setMainHandItem(main);
            }

            if (this.plugin.normalizer().normalize(off)) {
                event.setOffHandItem(off);
            }

            this.plugin.controller().schedule(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            if (event.getHand() != null) {
                ItemStack held = InventoryController.copy(event.getPlayer().getInventory().getItem(event.getHand()));
                if (this.plugin.normalizer().normalize(held)) {
                    event.setCancelled(true);
                    event.getPlayer().getInventory().setItem(event.getHand(), held);
                    this.plugin.controller().notify(event.getPlayer(), "Item updated to Spree's rules. Use it again.");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            ItemStack item = event.getItem();
            if (this.plugin.normalizer().normalize(item)) {
                event.setCancelled(true);
                ItemStack held = event.getPlayer().getInventory().getItem(event.getHand());
                if (this.plugin.normalizer().normalize(held)) {
                    event.getPlayer().getInventory().setItem(event.getHand(), held);
                }

                this.plugin.controller().schedule(event.getPlayer());
                this.plugin
                    .controller()
                    .notify(event.getPlayer(), "Strength potion updated. Drink it again to use Strength I.");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPotionLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof ThrownPotion potion) {
            ItemStack item = potion.getItem();
            if (this.plugin.normalizer().normalize(item)) {
                potion.setItem(item);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        ItemStack item = event.getEntity().getItemStack();
        if (this.plugin.normalizer().normalize(item)) {
            event.getEntity().setItemStack(item);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBrew(BrewEvent event) {
        List<ItemStack> results = event.getResults();

        for (int i = 0; i < results.size(); i++) {
            ItemStack item = InventoryController.copy(results.get(i));
            if (this.plugin.normalizer().normalize(item)) {
                results.set(i, item);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        Integer level = event.getEnchantsToAdd().get(Enchantment.SHARPNESS);
        if (level != null && level >= this.plugin.sharpnessMinimum()) {
            event.getEnchantsToAdd().put(Enchantment.SHARPNESS, this.plugin.sharpnessTarget());
        }

        this.plugin.controller().schedule(event.getEnchanter());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnchantOffer(PrepareItemEnchantEvent event) {
        for (EnchantmentOffer offer : event.getOffers()) {
            if (offer != null
                && offer.getEnchantment().equals(Enchantment.SHARPNESS)
                && offer.getEnchantmentLevel() >= this.plugin.sharpnessMinimum()) {
                offer.setEnchantmentLevel(this.plugin.sharpnessTarget());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAnvil(PrepareAnvilEvent event) {
        ItemStack item = InventoryController.copy(event.getResult());
        // Combining with a low Sharpness item must not turn it into full Sharpness.
        ItemStack added = event.getInventory().getSecondItem();
        ItemStack first = event.getInventory().getFirstItem();
        if (!InventoryController.empty(item)
            && ItemNormalizer.keepsSharpness(added)
            && (first == null || !first.containsEnchantment(Enchantment.SHARPNESS))
            && item.containsEnchantment(Enchantment.SHARPNESS)) {
            ItemNormalizer.keepSharpness(item);
            event.setResult(item);
        }

        if (this.plugin.normalizer().normalize(item)) {
            event.setResult(item);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSmith(PrepareSmithingEvent event) {
        ItemStack item = InventoryController.copy(event.getResult());
        if (this.plugin.normalizer().normalize(item)) {
            event.setResult(item);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCraft(PrepareItemCraftEvent event) {
        ItemStack item = InventoryController.copy(event.getInventory().getResult());
        if (this.plugin.normalizer().normalize(item)) {
            event.getInventory().setResult(item);
        }
    }

    private void normalizeInventory(Inventory inventory) {
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (this.plugin.normalizer().normalize(item)) {
                inventory.setItem(i, item);
            }
        }
    }

    private Map<Material, Long> mutable(Map<Material, Long> original) {
        Map<Material, Long> result = new EnumMap<>(Material.class);
        result.putAll(original);
        return result;
    }

    private void add(Map<Material, Long> counts, ItemStack item, int amount) {
        InventoryController.adjust(counts, this.plugin.policy().count(InventoryController.withAmount(item, amount)), 1);
    }

    private void subtract(Map<Material, Long> counts, ItemStack item) {
        InventoryController.adjust(counts, this.plugin.policy().count(item), -1);
    }

    private static ItemStack safeGetItem(InventoryView var0, int var1) {
        try {
            return var0.getItem(var1);
        } catch (IndexOutOfBoundsException var2) {
            return null;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTradeAcquire(VillagerAcquireTradeEvent var1) {
        MerchantRules208.acquire(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTradePurchase(PlayerTradeEvent var1) {
        MerchantRules208.purchase(var1);
    }
}
