package dev.howluma.spreecore;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class LegendaryIdentity implements Listener {
    private static final NamespacedKey ID = new NamespacedKey("spreecore", "relic");
    private static final NamespacedKey SERIAL = new NamespacedKey("spreecore", "legendary_serial");
    private static final Set<String> TRANSFORM = Set.of(
        "ANVIL",
        "SMITHING",
        "GRINDSTONE",
        "WORKBENCH",
        "CRAFTING",
        "STONECUTTER",
        "MERCHANT",
        "LOOM",
        "CARTOGRAPHY",
        "ENCHANTING",
        "CRAFTER"
    );
    private final JavaPlugin plugin;
    private final Map<UUID, Item> ground = new HashMap<>();

    private LegendaryIdentity(JavaPlugin var1) {
        this.plugin = var1;
    }

    public static LegendaryType strict(Object var0) {
        if (var0 instanceof ItemStack var1 && !var1.getType().isAir() && var1.hasItemMeta() && var1.getAmount() == 1) {
            String var2 = var1.getItemMeta().getPersistentDataContainer().get(ID, PersistentDataType.STRING);
            if (var2 == null) {
                return null;
            }

            LegendaryType var3 = LegendaryType.byId(var2);
            return var3 != null && var3.id.equals(var2) && var1.getType() == var3.material ? var3 : null;
        } else {
            return null;
        }
    }

    public static String id(Object var0) {
        LegendaryType var1 = strict(var0);
        return var1 == null ? "" : var1.id;
    }

    public static boolean valid(Object var0) {
        return strict(var0) != null;
    }

    public static boolean canonical(Object var0, String var1) {
        LegendaryType var2 = strict(var0);
        return var2 != null && var2.id.equals(var1);
    }

    private static boolean tagged(ItemStack var0) {
        return var0 != null && var0.hasItemMeta() && var0.getItemMeta().getPersistentDataContainer().has(ID);
    }

    public static Object stamp(Object var0) {
        if (var0 instanceof ItemStack var1 && strict(var1) != null && serial(var1) == null) {
            ItemMeta var2 = var1.getItemMeta();
            var2.getPersistentDataContainer().set(SERIAL, PersistentDataType.STRING, UUID.randomUUID().toString());
            var1.setItemMeta(var2);
        }

        return var0;
    }

    private static String serial(ItemStack var0) {
        return var0.getItemMeta().getPersistentDataContainer().get(SERIAL, PersistentDataType.STRING);
    }

    public static void install(JavaPlugin var0) {
        LegendaryIdentity var1 = new LegendaryIdentity(var0);
        var0.getServer().getPluginManager().registerEvents(var1, var0);

        for (World var2 : Bukkit.getWorlds()) {
            for (Item var4 : var2.getEntitiesByClass(Item.class)) {
                var1.track(var4);
            }
        }

        Bukkit.getScheduler().runTaskTimer(var0, var1::audit, 20L, 40L);
        var0.getConfig().set("legendary.accept-legacy-lore-items", false);
        var0.saveConfig();
    }

    private void track(Item var1) {
        if (tagged(var1.getItemStack())) {
            this.ground.put(var1.getUniqueId(), var1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void spawn(ItemSpawnEvent var1) {
        this.track(var1.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void load(EntitiesLoadEvent var1) {
        for (Entity var2 : var1.getEntities()) {
            if (var2 instanceof Item var4) {
                this.track(var4);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void merge(ItemMergeEvent var1) {
        if (tagged(var1.getEntity().getItemStack()) || tagged(var1.getTarget().getItemStack())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void creative(InventoryCreativeEvent var1) {
        if (tagged(var1.getCursor()) || tagged(var1.getCurrentItem())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void clone(InventoryClickEvent var1) {
        if (var1.getAction() == InventoryAction.CLONE_STACK && tagged(var1.getCurrentItem())) {
            var1.setCancelled(true);
        }

        if (var1.getSlotType() == SlotType.RESULT && TRANSFORM.contains(var1.getView().getTopInventory().getType().name())) {
            Inventory var2 = var1.getView().getTopInventory();
            ItemStack[] var6;
            int var5 = (var6 = var2.getContents()).length;

            for (int var4 = 0; var4 < var5; var4++) {
                ItemStack var3 = var6[var4];
                if (tagged(var3)) {
                    var1.setCancelled(true);
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void craft(PrepareItemCraftEvent var1) {
        ItemStack[] var5;
        int var4 = (var5 = var1.getInventory().getMatrix()).length;

        for (int var3 = 0; var3 < var4; var3++) {
            ItemStack var2 = var5[var3];
            if (tagged(var2)) {
                var1.getInventory().setResult(null);
                return;
            }
        }

        if (tagged(var1.getInventory().getResult())) {
            var1.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void anvil(PrepareAnvilEvent var1) {
        ItemStack[] var5;
        int var4 = (var5 = var1.getInventory().getStorageContents()).length;

        for (int var3 = 0; var3 < var4; var3++) {
            ItemStack var2 = var5[var3];
            if (tagged(var2)) {
                var1.setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void smith(PrepareSmithingEvent var1) {
        ItemStack[] var5;
        int var4 = (var5 = var1.getInventory().getStorageContents()).length;

        for (int var3 = 0; var3 < var4; var3++) {
            ItemStack var2 = var5[var3];
            if (tagged(var2)) {
                var1.setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void grind(PrepareGrindstoneEvent var1) {
        ItemStack[] var5;
        int var4 = (var5 = var1.getInventory().getStorageContents()).length;

        for (int var3 = 0; var3 < var4; var3++) {
            ItemStack var2 = var5[var3];
            if (tagged(var2)) {
                var1.setResult(null);
                return;
            }
        }
    }

    private boolean quarantine(ItemStack var1, String var2, String var3) {
        try {
            Path var4 = this.plugin.getDataFolder().toPath().resolve("legendary-duplicates.log");
            Files.createDirectories(var4.getParent());
            String var5 = Instant.now()
                + "\t"
                + var2
                + "\t"
                + var3
                + "\t"
                + Base64.getEncoder().encodeToString(var1.serializeAsBytes())
                + "\n";
            Files.writeString(var4, var5, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            this.plugin
                .getLogger()
                .warning(
                    "Quarantined legendary duplicate at "
                        + var2
                        + " ("
                        + var3
                        + "). Recoverable backup in legendary-duplicates.log."
                );
            return true;
        } catch (Exception var6) {
            this.plugin.getLogger().severe("Unable to back up duplicate; left unchanged: " + var6.getMessage());
            return false;
        }
    }

    private ItemStack auditItem(ItemStack var1, Map<String, String> var2, String var3) {
        if (!tagged(var1)) {
            return var1;
        }

        int var4 = var1.getAmount();
        if (var4 > 1) {
            ItemStack var5 = var1.clone();
            var5.setAmount(1);
            if (!valid(var5)) {
                return var1;
            }

            ItemStack var6 = var1.clone();
            var6.setAmount(var4 - 1);
            if (!this.quarantine(var6, var3, "illegal stack size")) {
                return var1;
            }

            var1 = var5;
        }

        if (!valid(var1)) {
            return var1;
        }

        String var7 = serial(var1);
        if (var7 == null) {
            stamp(var1);
            var7 = serial(var1);
        }

        String var8 = var2.putIfAbsent(var7, var3);
        return var8 != null && this.quarantine(var1, var3, "serial " + var7 + " also at " + var8) ? null : var1;
    }

    private void audit() {
        HashMap var1 = new HashMap();
        ArrayList<Player> var2 = new ArrayList<>(Bukkit.getOnlinePlayers());
        var2.sort(Comparator.comparing(OfflinePlayer::getUniqueId));

        for (Player var3 : var2) {
            PlayerInventory var5 = var3.getInventory();
            ItemStack[] var6 = var5.getContents();

            for (int var7 = 0; var7 < var6.length; var7++) {
                ItemStack var8 = var6[var7];
                if (tagged(var8)) {
                    boolean var9 = serial(var8) == null;
                    ItemStack var10 = this.auditItem(var8, var1, var3.getUniqueId() + "/slot " + var7);
                    if (var9 || var10 != var8) {
                        var5.setItem(var7, var10);
                    }
                }
            }

            ItemStack var15 = var3.getItemOnCursor();
            if (tagged(var15)) {
                boolean var17 = serial(var15) == null;
                ItemStack var18 = this.auditItem(var15, var1, var3.getUniqueId() + "/cursor");
                if (var17 || var18 != var15) {
                    var3.setItemOnCursor(var18);
                }
            }
        }

        Iterator var11 = this.ground.values().iterator();

        while (var11.hasNext()) {
            Item var12 = (Item)var11.next();
            if (var12.isValid() && !var12.isDead()) {
                ItemStack var13 = var12.getItemStack();
                if (!tagged(var13)) {
                    var11.remove();
                } else {
                    boolean var14 = serial(var13) == null;
                    ItemStack var16 = this.auditItem(var13, var1, var12.getUniqueId() + "/ground " + var12.getWorld().getName());
                    if (var16 == null) {
                        var12.remove();
                        var11.remove();
                    } else if (var14 || var16 != var13) {
                        var12.setItemStack(var16);
                    }
                }
            } else {
                var11.remove();
            }
        }
    }
}
