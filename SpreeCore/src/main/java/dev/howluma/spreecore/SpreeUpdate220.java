package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

public final class SpreeUpdate220 implements Listener {
    static final String TNT_PRIVILEGE = "tnt_user";
    static final String LEGACY_TOTEM = "last_stand";
    private static SpreeUpdate220 live;
    private static final Set<UUID> deathPublish = new HashSet<>();
    private final SpreeCorePlugin plugin;
    private final CombatZoneRules zones;
    private final CraftedSpree crafted;
    private final Map<UUID, Integer> lastTntWarning = new HashMap<>();

    private SpreeUpdate220(SpreeCorePlugin var1) {
        this.plugin = var1;
        this.zones = new CombatZoneRules(var1);
        this.crafted = new CraftedSpree(var1);
    }

    public static void install(SpreeCorePlugin var0) {
        if (live != null) {
            throw new IllegalStateException("SpreeCore 2.1.20 already installed");
        }

        migrate(var0);
        SpreeUpdate220 var1 = new SpreeUpdate220(var0);
        live = var1;
        var1.zones.start();
        var1.crafted.registerRecipe();
        Bukkit.getPluginManager().registerEvents(var1, var0);
        var0.getLogger().info("SpreeCore: combat regions and Crafted Spree ready.");
    }

    private static void migrate(SpreeCorePlugin var0) {
    }

    public static void reload(SpreeCorePlugin var0) {
        migrate(var0);
        if (live != null) {
            live.crafted.registerRecipe();
        }
    }

    public static void stop(SpreeCorePlugin var0) {
        SpreeUpdate220 var1 = live;
        live = null;
        deathPublish.clear();
        if (var1 != null) {
            HandlerList.unregisterAll(var1);
            var1.crafted.unregisterRecipe();
            var1.zones.stop();
        }
    }

    public static String migrateChoice(ProgressionCatalog.Kind var0, String var1) {
        return var0 == ProgressionCatalog.Kind.PRIVILEGE && "last_stand".equals(var1) ? "tnt_user" : var1;
    }

    public static boolean isTnt(ItemStack var0) {
        return var0 != null && var0.getType() == Material.TNT && var0.getAmount() > 0;
    }

    public static boolean totemAllowed(PlayerDataStore.Profile var0) {
        return Season3.profileTotem(var0);
    }

    public static boolean isCrafted(ItemStack var0) {
        return live != null && live.crafted.isCrafted(var0);
    }

    public static boolean handleCrafted(PlayerInteractEvent var0, Map<UUID, Integer> var1) {
        if (live == null) {
            return false;
        }

        if (var0.getAction() != Action.RIGHT_CLICK_AIR && var0.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return false;
        }

        EquipmentSlot var2 = var0.getHand();
        if (var2 == null) {
            return false;
        }

        Player var3 = var0.getPlayer();
        ItemStack var4 = var2 == EquipmentSlot.HAND
            ? var3.getInventory().getItemInMainHand()
            : var3.getInventory().getItemInOffHand();
        if (!live.crafted.isCrafted(var4)) {
            return false;
        }

        var0.setCancelled(true);
        if (var3.isDead()) {
            return true;
        }

        int var5 = var3.getTicksLived();
        UUID var6 = var3.getUniqueId();
        if (var1.getOrDefault(var6, -1) == var5) {
            return true;
        }

        var1.put(var6, var5);
        live.crafted.use(var3, var2);
        return true;
    }

    public static void markDeath(Player var0) {
        deathPublish.add(var0.getUniqueId());
        StreakDisplay202.forgetOrder(var0);
    }

    public static boolean invisibleForTab(Player var0, PotionEffectType var1) {
        return !var0.isDead() && !deathPublish.contains(var0.getUniqueId()) && var0.hasPotionEffect(var1);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void respawn(PlayerRespawnEvent var1) {
        Player var2 = var1.getPlayer();
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            try {
                if (var2.isOnline() && !var2.isDead()) {
                    this.plugin.streaks().tabName(var2);
                }
            } finally {
                deathPublish.remove(var2.getUniqueId());
            }
        }, 3L);
    }

    @EventHandler
    public void quit(PlayerQuitEvent var1) {
        deathPublish.remove(var1.getPlayer().getUniqueId());
        this.lastTntWarning.remove(var1.getPlayer().getUniqueId());
    }

    private boolean allowed(Player var1) {
        return Season3.canUseTnt(var1);
    }

    private void warn(Player var1) {
    }

    public void placeTnt(BlockPlaceEvent var1) {
    }

    public void primeTnt(TNTPrimeEvent var1) {
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void deathFallback(PlayerDeathEvent var1) {
        DeathFallback220.process(this.plugin.streaks(), var1);
    }
}
