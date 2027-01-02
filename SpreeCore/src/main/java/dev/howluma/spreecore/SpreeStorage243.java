package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.data.Powerable;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;

public final class SpreeStorage243 implements Listener {
    /** When true, Crafted Spree may be kept in any container. Regular Spree always follows the ender chest rule. */
    static final String ANYWHERE = "spree.crafted-spree-any-container";
    private static final String ENDER_ONLY_DONE = "spree.crafted-spree-ender-only-migrated";
    private final SpreeCorePlugin plugin;
    private final CraftedSpree crafted;
    private final Map<UUID, Long> notices = new HashMap<>();

    public SpreeStorage243(SpreeCorePlugin var1) {
        this.plugin = var1;
        this.crafted = new CraftedSpree(var1);
    }

    public static void install(SpreeCorePlugin var0) {
        Bukkit.getPluginManager().registerEvents(new SpreeStorage243(var0), var0);
    }

    /** Josh asked on 2026-12-30 for ender chests only. Turns off a saved "any container" setting, once. */
    static boolean migrate(FileConfiguration config) {
        if (config.getBoolean(ENDER_ONLY_DONE, false)) {
            return false;
        }

        config.set(ANYWHERE, false);
        config.set(ENDER_ONLY_DONE, true);
        return true;
    }

    private boolean spree(ItemStack var1) {
        return var1 != null
            && var1.getType() == Material.HEART_OF_THE_SEA
            && (this.plugin.streaks().isSpreeItem(var1) || this.crafted.isCrafted(var1));
    }

    static boolean anywhere(SpreeCorePlugin plugin) {
        return plugin.getConfig().getBoolean(ANYWHERE, false);
    }

    /** Spree items that may only be kept in an ender chest or a player's inventory. */
    private boolean restricted(ItemStack item) {
        return this.spree(item) && !(anywhere(this.plugin) && this.crafted.isCrafted(item));
    }

    /** Any Spree item, also inside a bundle or shulker box. For mobs, item frames and armor stands, which are not containers. */
    private boolean carriesSpree(ItemStack item) {
        return this.spree(item) || !this.extract(item, 0, this::spree).removed().isEmpty();
    }

    private static boolean bundle(ItemStack var0) {
        return var0 != null && (var0.getType().name().equals("BUNDLE") || var0.getType().name().endsWith("_BUNDLE"));
    }

    private static boolean crafting(Inventory var0) {
        String var1 = var0.getType().name();
        return var1.equals("CRAFTING") || var1.equals("WORKBENCH") || var1.equals("CREATIVE");
    }

    private void deny(Cancellable var1, HumanEntity var2) {
        var1.setCancelled(true);
        if (var2 instanceof Player var3) {
            long var4 = System.currentTimeMillis();
            if (var4 - this.notices.getOrDefault(var3.getUniqueId(), 0L) > 1500L) {
                this.notices.put(var3.getUniqueId(), var4);
                var3.sendMessage(
                    anywhere(this.plugin)
                        ? "§cYou can't store Spree there. Use your ender chest."
                        : "§cSpree and Crafted Spree may only be stored in your ender chest."
                );
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void click(InventoryClickEvent var1) {
        EnderSpreeBank.click(this, var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void drag(InventoryDragEvent var1) {
        Inventory var2 = var1.getView().getTopInventory();
        if (!EnderSpreeBank.allowed(var2) && this.bankContains(var1.getOldCursor())) {
            for (int var4 : var1.getRawSlots()) {
                if (var4 >= 0 && var4 < var2.getSize()) {
                    this.deny(var1, var1.getWhoClicked());
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void move(InventoryMoveItemEvent var1) {
        if (this.bankContains(var1.getItem())) {
            this.deny(var1, null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void hopper(InventoryPickupItemEvent var1) {
        if (this.bankContains(var1.getItem().getItemStack())) {
            this.deny(var1, null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void mob(EntityPickupItemEvent var1) {
        if (!(var1.getEntity() instanceof Player) && this.carriesSpree(var1.getItem().getItemStack())) {
            this.deny(var1, null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void direct(PlayerInteractEvent var1) {
        if (var1.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block var2 = var1.getClickedBlock();
            if (var2 != null) {
                String var3 = var2.getType().name();
                if ((var3.equals("DECORATED_POT") || var3.endsWith("_SHELF") || var3.equals("SHELF"))
                    && this.bankContains(var1.getItem())) {
                    this.deny(var1, var1.getPlayer());
                }

                if ((var3.endsWith("_SHELF") || var3.equals("SHELF"))
                    && var2.getBlockData() instanceof Powerable var4
                    && var4.isPowered()) {
                    for (int var6 = 0; var6 < 9; var6++) {
                        if (this.bankContains(var1.getPlayer().getInventory().getItem(var6))) {
                            this.deny(var1, var1.getPlayer());
                            break;
                        }
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void entity(PlayerInteractEntityEvent var1) {
        String var2 = var1.getRightClicked().getType().name();
        if (Set.of("ITEM_FRAME", "GLOW_ITEM_FRAME", "ARMOR_STAND", "ALLAY").contains(var2)) {
            Player var3 = var1.getPlayer();
            ItemStack var4 = var1.getHand() == EquipmentSlot.OFF_HAND
                ? var3.getInventory().getItemInOffHand()
                : var3.getInventory().getItemInMainHand();
            if (this.carriesSpree(var4)) {
                this.deny(var1, var3);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void entityAt(PlayerInteractAtEntityEvent var1) {
        this.entity(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void stand(PlayerArmorStandManipulateEvent var1) {
        if (this.carriesSpree(var1.getPlayerItem())) {
            this.deny(var1, var1.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void open(InventoryOpenEvent var1) {
        if (var1.getPlayer() instanceof Player var2) {
            Inventory var5 = var1.getView().getTopInventory();
            if (!crafting(var5)) {
                if (var5.getType().name().equals("ENDER_CHEST")) {
                    this.recover(var5, var2, true);
                } else {
                    InventoryHolder var4 = var5.getHolder();
                    if (var4 instanceof BlockState
                        || var4 instanceof DoubleChest
                        || var4 instanceof Entity && !(var4 instanceof Player)) {
                        this.recover(var5, var2, false);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void join(PlayerJoinEvent var1) {
        Player var2 = var1.getPlayer();
        this.recover(var2.getEnderChest(), var2, true);
        this.recoverCarried(var2);
        this.notices.remove(var2.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void close(InventoryCloseEvent var1) {
        if (var1.getPlayer() instanceof Player var2) {
            this.recoverCarried(var2);
            EnderSpreeBank.cursor(this, var2);
        }
    }

    /** A bundle or shulker box thrown out of an ender chest does not take Spree with it. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void thrown(PlayerDropItemEvent event) {
        Item item = event.getItemDrop();
        SpreeStorage243.Clean clean = this.extract(item.getItemStack(), 0, this::restricted);
        if (!clean.removed().isEmpty()) {
            item.setItemStack(clean.item());
            for (ItemStack loose : clean.removed()) {
                item.getWorld().dropItem(item.getLocation(), loose, drop -> {
                    drop.setVelocity(item.getVelocity());
                    drop.setPickupDelay(item.getPickupDelay());
                });
            }
        }
    }

    private SpreeStorage243.Clean extract(ItemStack var1, int var2, Predicate<ItemStack> spree) {
        if (var1 != null && var2 <= 64 && var1.getAmount() > 0) {
            String var3 = var1.getType().name();
            if (!bundle(var1) && !var3.endsWith("SHULKER_BOX")) {
                return new SpreeStorage243.Clean(var1, List.of());
            }

            ItemStack var4 = var1.clone();
            ItemMeta var5 = var4.getItemMeta();
            ArrayList var6 = new ArrayList();
            if (var5 instanceof BundleMeta var9) {
                ArrayList var10 = new ArrayList();

                for (ItemStack var12 : var9.getItems()) {
                    if (spree.test(var12)) {
                        var6.add(var12.clone());
                    } else {
                        SpreeStorage243.Clean var13 = this.extract(var12, var2 + 1, spree);
                        var10.add(var13.item());
                        var6.addAll(var13.removed());
                    }
                }

                if (var6.isEmpty()) {
                    return new SpreeStorage243.Clean(var1, List.of());
                }

                var9.setItems(var10);
            } else {
                if (!(var5 instanceof BlockStateMeta var7)
                    || !var7.hasBlockState()
                    || !(var7.getBlockState() instanceof Container var8)) {
                    return new SpreeStorage243.Clean(var1, List.of());
                }

                Inventory var15 = var8.getSnapshotInventory();

                for (int var16 = 0; var16 < var15.getSize(); var16++) {
                    ItemStack var17 = var15.getItem(var16);
                    if (spree.test(var17)) {
                        var6.add(var17.clone());
                        var15.setItem(var16, null);
                    } else {
                        SpreeStorage243.Clean var18 = this.extract(var17, var2 + 1, spree);
                        if (!var18.removed().isEmpty()) {
                            var15.setItem(var16, var18.item());
                            var6.addAll(var18.removed());
                        }
                    }
                }

                if (var6.isEmpty()) {
                    return new SpreeStorage243.Clean(var1, List.of());
                }

                var7.setBlockState(var8);
            }

            return var4.setItemMeta(var5)
                ? new SpreeStorage243.Clean(var4, (List<ItemStack>)EnderSpreeBank.scale(var6, var1.getAmount()))
                : new SpreeStorage243.Clean(var1, List.of());
        } else {
            return new SpreeStorage243.Clean(var1, List.of());
        }
    }

    private void recoverCarried(Player var1) {
        ArrayList<ItemStack> var2 = new ArrayList<>();
        PlayerInventory var3 = var1.getInventory();

        for (int var4 = 0; var4 < var3.getSize(); var4++) {
            SpreeStorage243.Clean var5 = this.extract(var3.getItem(var4), 0, this::restricted);
            if (!var5.removed().isEmpty()) {
                var3.setItem(var4, var5.item());
                var2.addAll(var5.removed());
            }
        }

        if (!var2.isEmpty()) {
            for (ItemStack var7 : var1.getInventory().addItem(var2.toArray(new ItemStack[0])).values()) {
                var1.getWorld().dropItemNaturally(var1.getLocation(), var7);
            }

            var1.sendMessage("§eSpree removed from a carried bundle or shulker box.");
        }
    }

    private void recover(Inventory var1, Player var2, boolean var3) {
        if (!var3) {
            ArrayList<ItemStack> var4 = new ArrayList<>();

            for (int var5 = 0; var5 < var1.getSize(); var5++) {
                ItemStack var6 = var1.getItem(var5);
                if (this.restricted(var6)) {
                    var1.setItem(var5, null);
                    var4.add(var6);
                } else {
                    SpreeStorage243.Clean var7 = this.extract(var6, 0, this::restricted);
                    if (!var7.removed().isEmpty()) {
                        var1.setItem(var5, var7.item());
                        var4.addAll(var7.removed());
                    }
                }
            }

            if (!var4.isEmpty()) {
                if (var3) {
                    for (ItemStack var10 : var2.getInventory().addItem(var4.toArray(new ItemStack[0])).values()) {
                        var2.getWorld().dropItemNaturally(var2.getLocation(), var10);
                    }
                } else {
                    Location var9 = var1.getLocation();
                    if (var9 == null || var9.getWorld() == null) {
                        var9 = var2.getLocation();
                    }

                    for (ItemStack var12 : var4) {
                        var9.getWorld().dropItemNaturally(var9, var12);
                    }
                }

                var2.sendMessage("§ePreviously stored Spree items were removed from storage and returned or dropped safely.");
            }
        }
    }

    public boolean bankDirect(ItemStack var1) {
        return this.restricted(var1);
    }

    /** Every Spree item, for the ender chest drop on death. */
    public boolean bankDirectAll(ItemStack item) {
        return this.spree(item);
    }

    public Object[] bankExtractAll(ItemStack item) {
        SpreeStorage243.Clean clean = this.extract(item, 0, this::spree);
        return new Object[]{clean.item(), clean.removed()};
    }

    public Object[] bankExtract(ItemStack var1) {
        SpreeStorage243.Clean var2 = this.extract(var1, 0, this::restricted);
        return new Object[]{var2.item(), var2.removed()};
    }

    public boolean bankContains(ItemStack var1) {
        return EnderSpreeBank.contains(this, var1);
    }

    public void bankDeny(Cancellable var1, HumanEntity var2) {
        this.deny(var1, var2);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void enderSpreeDeath(PlayerDeathEvent var1) {
        EnderSpreeBank.death(this, var1);
        // The server deletes whatever a player was moving with the mouse when they died.
        ItemStack held = var1.getEntity().getItemOnCursor();
        if (!var1.getKeepInventory() && this.carriesSpree(held)) {
            var1.getDrops().add(held.clone());
            var1.getEntity().setItemOnCursor(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void spreeContainerPlace(BlockPlaceEvent var1) {
        EnderSpreeBank.blockPlace(this, var1);
    }

    private record Clean(ItemStack item, List<ItemStack> removed) {
    }
}
