package dev.howluma.spreecore.trades;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.entity.CraftVillager;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.entity.VillagerCareerChangeEvent;
import org.bukkit.event.entity.VillagerReplenishTradeEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class TradeManagerSync207 implements Listener, CommandExecutor, TabCompleter, AutoCloseable {
    private static final int BATCH_SIZE = 8;
    private final JavaPlugin host;
    private final Map<UUID, Villager> pending = new LinkedHashMap<>();
    private final Map<UUID, Villager> deferred = new LinkedHashMap<>();
    /** The offers each player with an open villager menu was last sent. */
    private final Map<UUID, TradeManagerSync207.OpenMenu> menus = new LinkedHashMap<>();
    private final BukkitTask worker;
    private final BukkitTask poller;
    private TradeManagerBridge207 bridge;
    private TradeMigrationPlan207 plan;
    private String lastWarning;
    private String configurationWarning = "";
    private String status = "Waiting for TradeManager";
    private boolean closed;
    private long changedVillagers;
    private long replacedOffers;
    private long addedOffers;
    private long loggedVillagers;
    private long loggedReplacements;
    private long loggedAdditions;

    public static TradeManagerSync207 install(JavaPlugin host) {
        return new TradeManagerSync207(host);
    }

    private TradeManagerSync207(JavaPlugin host) {
        this.host = host;
        PluginCommand command = host.getCommand("spreetrades");
        if (command == null) {
            throw new IllegalStateException("Missing spreetrades command in plugin.yml");
        }

        command.setExecutor(this);
        command.setTabCompleter(this);
        Bukkit.getPluginManager().registerEvents(this, host);
        this.poller = Bukkit.getScheduler().runTaskTimer(host, this::pollConfiguration, 1L, 200L);
        this.worker = Bukkit.getScheduler().runTaskTimer(host, this::drain, 2L, 1L);
    }

    public boolean refresh() {
        if (!this.pollConfiguration()) {
            return false;
        }

        this.queueLoaded();
        return true;
    }

    private boolean pollConfiguration() {
        if (this.closed) {
            return false;
        }

        Plugin installed = Bukkit.getPluginManager().getPlugin("TradeManager");
        if (installed != null && installed.isEnabled()) {
            try {
                if (this.bridge == null || !this.bridge.isEnabled()) {
                    this.bridge = new TradeManagerBridge207(installed);
                }

                TradeMigrationPlan207 candidate = TradeMigrationPlan207.load(this.bridge, this.plan);
                boolean changed = this.plan == null || !this.plan.sameConfiguration(candidate);
                this.plan = candidate;
                this.status = "Automatic existing-villager migration is active";
                String warning = String.join("; ", candidate.problems());
                if (!warning.isEmpty()) {
                    this.status = this.status + "; " + warning;
                }

                if (!warning.equals(this.configurationWarning)) {
                    if (!warning.isEmpty()) {
                        this.host.getLogger().warning("TradeManager migration: " + warning);
                    }

                    this.configurationWarning = warning;
                }

                this.lastWarning = null;
                if (changed) {
                    int queued = this.queueLoaded();
                    this.host
                        .getLogger()
                        .info(
                            "TradeManager migration: loaded the current Spree trade definitions; queued "
                                + queued
                                + " existing villagers. Unloaded villagers will update when their entities load."
                        );
                }

                for (Villager villager : new ArrayList<>(this.deferred.values())) {
                    this.enqueue(villager);
                }

                this.deferred.clear();
                return true;
            } catch (ReflectiveOperationException | RuntimeException failure) {
                this.plan = null;
                this.pending.clear();
                this.deferred.clear();
                this.status = "Paused: " + failure.getMessage();
                this.warnOnce("TradeManager migration paused without changing villagers: " + failure.getMessage(), failure);
                return false;
            }
        } else {
            this.bridge = null;
            this.plan = null;
            this.pending.clear();
            this.deferred.clear();
            this.status = "TradeManager is not enabled";
            return false;
        }
    }

    private int queueLoaded() {
        int count = 0;

        for (World world : Bukkit.getWorlds()) {
            for (Villager villager : world.getEntitiesByClass(Villager.class)) {
                if (this.plan != null && this.plan.handles(villager.getProfession())) {
                    this.enqueue(villager);
                    count++;
                }
            }
        }

        return count;
    }

    private void enqueue(Villager villager) {
        if (!this.closed && this.plan != null && villager != null && this.plan.handles(villager.getProfession())) {
            this.pending.put(villager.getUniqueId(), villager);
        }
    }

    private void later(Villager villager) {
        if (!this.closed) {
            Bukkit.getScheduler().runTask(this.host, () -> this.enqueue(villager));
        }
    }

    /**
     * Rerolling in the trade menu gives a villager new offers while the menu stays open. Adds the custom trades to them right
     * away and shows them to the player, who would otherwise see only the vanilla ones until the menu is opened again.
     */
    private void refreshMenus() {
        if (this.closed || this.plan == null || this.menus.isEmpty()) {
            return;
        }

        for (Entry<UUID, TradeManagerSync207.OpenMenu> entry : new ArrayList<>(this.menus.entrySet())) {
            Villager villager = entry.getValue().villager();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !villager.isValid() || !villager.equals(holder(player.getOpenInventory().getTopInventory()))) {
                this.menus.remove(entry.getKey());
            } else if (!entry.getValue().current()) {
                this.migrate(villager, player);
                this.menus.put(entry.getKey(), TradeManagerSync207.OpenMenu.of(villager));
                var trader = ((CraftVillager)villager).getHandle();
                var viewer = ((CraftPlayer)player).getHandle();
                viewer.sendMerchantOffers(
                    viewer.containerMenu.containerId,
                    trader.getOffers(),
                    trader.getVillagerData().level(),
                    trader.getVillagerXp(),
                    trader.showProgressBar(),
                    trader.canRestock()
                );
            }
        }
    }

    private void drain() {
        this.refreshMenus();
        if (!this.closed && this.plan != null && this.bridge != null) {
            for (int i = 0; i < 8 && !this.pending.isEmpty(); i++) {
                Iterator<Entry<UUID, Villager>> iterator = this.pending.entrySet().iterator();
                Villager villager = iterator.next().getValue();
                iterator.remove();
                this.migrateIdle(villager);
            }

            if (this.pending.isEmpty() && this.changedVillagers != this.loggedVillagers) {
                this.host
                    .getLogger()
                    .info(
                        "TradeManager migration: updated "
                            + (this.changedVillagers - this.loggedVillagers)
                            + " existing villagers, repaired "
                            + (this.replacedOffers - this.loggedReplacements)
                            + " offers, added "
                            + (this.addedOffers - this.loggedAdditions)
                            + " missing offers; villager identities, levels, XP and existing trade stock retained."
                    );
                this.loggedVillagers = this.changedVillagers;
                this.loggedReplacements = this.replacedOffers;
                this.loggedAdditions = this.addedOffers;
            }
        }
    }

    public TradeManagerSync207.Result migrateIdle(Villager villager) {
        return this.migrate(villager, null);
    }

    private TradeManagerSync207.Result migrate(Villager villager, HumanEntity openingTrader) {
        if (!this.closed && this.plan != null && this.bridge != null) {
            try {
                if (this.plan.handles(villager.getProfession()) && !this.bridge.shouldSkip(villager)) {
                    if (!villager.isTrading() || openingTrader != null && openingTrader.equals(villager.getTrader())) {
                        TradeMigrationPlan207.Change change = this.plan.reconcile(villager);
                        if (!change.changed()) {
                            this.deferred.remove(villager.getUniqueId());
                            return TradeManagerSync207.Result.skipped("Already current");
                        } else {
                            this.apply(villager, change);
                            this.deferred.remove(villager.getUniqueId());
                            this.changedVillagers++;
                            this.replacedOffers = this.replacedOffers + change.replaced();
                            this.addedOffers = this.addedOffers + change.added();
                            return new TradeManagerSync207.Result(
                                true, false, change.replaced(), change.added(), "Updated existing villager"
                            );
                        }
                    } else {
                        this.deferred.put(villager.getUniqueId(), villager);
                        return new TradeManagerSync207.Result(
                            false, true, 0, 0, "Waiting for the current trading session to close"
                        );
                    }
                } else {
                    this.deferred.remove(villager.getUniqueId());
                    return TradeManagerSync207.Result.skipped("Villager is excluded or has another profession");
                }
            } catch (RuntimeException failure) {
                this.warnOnce("Could not migrate villager " + villager.getUniqueId() + ": " + failure.getMessage(), failure);
                return TradeManagerSync207.Result.skipped("Migration failed; see the server log");
            }
        } else {
            return TradeManagerSync207.Result.skipped("Migration is not ready");
        }
    }

    private void apply(Villager villager, TradeMigrationPlan207.Change change) {
        PersistentDataContainer data = villager.getPersistentDataContainer();
        List<MerchantRecipe> oldRecipes = List.copyOf(villager.getRecipes());
        Map<NamespacedKey, String> oldSelections = new LinkedHashMap<>();
        Map<NamespacedKey, Long> oldCooldowns = new LinkedHashMap<>();
        change.selections().keySet().forEach(key -> oldSelections.put(key, data.get(key, PersistentDataType.STRING)));
        change.cooldowns().keySet().forEach(key -> oldCooldowns.put(key, data.get(key, PersistentDataType.LONG)));
        boolean recipesChanged = change.replaced() > 0 || change.added() > 0;

        try {
            if (recipesChanged) {
                villager.setRecipes(change.recipes());
            }

            change.selections().forEach((key, value) -> data.set(key, PersistentDataType.STRING, value));
            change.cooldowns().forEach((key, value) -> data.set(key, PersistentDataType.LONG, value));
        } catch (RuntimeException failure) {
            try {
                if (recipesChanged) {
                    villager.setRecipes(oldRecipes);
                }

                oldSelections.forEach((key, value) -> {
                    if (value == null) {
                        data.remove(key);
                    } else {
                        data.set(key, PersistentDataType.STRING, value);
                    }
                });
                oldCooldowns.forEach((key, value) -> {
                    if (value == null) {
                        data.remove(key);
                    } else {
                        data.set(key, PersistentDataType.LONG, value);
                    }
                });
            } catch (RuntimeException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }

            throw failure;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        Villager villager = holder(event.getInventory());
        if (villager != null) {
            this.migrate(villager, event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpened(InventoryOpenEvent event) {
        Villager villager = holder(event.getInventory());
        if (villager != null) {
            this.menus.put(event.getPlayer().getUniqueId(), TradeManagerSync207.OpenMenu.of(villager));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        Villager villager = holder(event.getInventory());
        if (villager != null) {
            this.menus.remove(event.getPlayer().getUniqueId());
            this.later(villager);
        }
    }

    private static Villager holder(Inventory inventory) {
        return inventory instanceof MerchantInventory && inventory.getHolder() instanceof Villager villager ? villager : null;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Villager villager) {
                this.later(villager);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        for (Entity entity : event.getEntities()) {
            this.pending.remove(entity.getUniqueId());
            this.deferred.remove(entity.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldLoad(WorldLoadEvent event) {
        for (Villager villager : event.getWorld().getEntitiesByClass(Villager.class)) {
            this.later(villager);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getEntity() instanceof Villager villager) {
            this.later(villager);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCareer(VillagerCareerChangeEvent event) {
        this.later(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAcquire(VillagerAcquireTradeEvent event) {
        if (event.getEntity() instanceof Villager villager) {
            this.later(villager);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onReplenish(VillagerReplenishTradeEvent event) {
        if (event.getEntity() instanceof Villager villager) {
            this.later(villager);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPluginEnable(PluginEnableEvent event) {
        if (event.getPlugin().getName().equals("TradeManager")) {
            Bukkit.getScheduler().runTask(this.host, this::refresh);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin().getName().equals("TradeManager")) {
            this.bridge = null;
            this.plan = null;
            this.pending.clear();
            this.deferred.clear();
            this.status = "TradeManager is disabled";
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("spree.trades.admin")) {
            sender.sendMessage("You do not have permission to manage villager migration.");
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("refresh")) {
            if (this.refresh()) {
                sender.sendMessage(
                    "Queued "
                        + this.pending.size()
                        + " loaded villagers for a safe trade refresh. Active sessions will finish first; unloaded villagers update when loaded."
                );
            } else {
                sender.sendMessage("Villager refresh " + this.status + ". Check the server log and TradeManager files.");
            }
        } else if ((args.length == 1 || args.length == 2) && args[0].equalsIgnoreCase("inspect")) {
            this.inspect(sender, args);
        } else if (args.length == 0 || args.length == 1 && args[0].equalsIgnoreCase("status")) {
            Plugin installed = Bukkit.getPluginManager().getPlugin("TradeManager");
            sender.sendMessage(
                "SpreeCore "
                    + this.host.getDescription().getVersion()
                    + "; TradeManager "
                    + (
                        installed == null
                            ? "not installed"
                            : installed.getDescription().getVersion() + (installed.isEnabled() ? " enabled" : " disabled")
                    )
                    + "."
            );
            sender.sendMessage(
                this.status
                    + ". Updated this session: "
                    + this.changedVillagers
                    + " villagers, "
                    + this.replacedOffers
                    + " offers repaired, "
                    + this.addedOffers
                    + " added. Queued: "
                    + this.pending.size()
                    + "; waiting for a trade to close: "
                    + this.deferred.size()
                    + "."
            );
        } else {
            sender.sendMessage("Usage: /" + label + " [status|refresh|inspect [villager-uuid]]");
        }

        return true;
    }

    private void inspect(CommandSender sender, String[] args) {
        Entity target = null;
        if (args.length == 2) {
            try {
                target = Bukkit.getEntity(UUID.fromString(args[1]));
            } catch (IllegalArgumentException invalid) {
                sender.sendMessage("Use a valid villager UUID, or look at a villager and run /spreetrades inspect.");
                return;
            }
        } else if (sender instanceof Player player) {
            target = player.getTargetEntity(12);
        }

        if (!(target instanceof Villager villager)) {
            sender.sendMessage("Look at a nearby villager and run /spreetrades inspect, or specify a loaded villager UUID.");
        } else {
            sender.sendMessage(
                "Villager "
                    + villager.getUniqueId()
                    + ": "
                    + villager.getProfession().getKey().getKey()
                    + ", level "
                    + villager.getVillagerLevel()
                    + ", XP "
                    + villager.getVillagerExperience()
                    + "."
            );
            List recipes = villager.getRecipes();

            for (Material material : List.of(Material.DIAMOND_SWORD, Material.DIAMOND_SPEAR, Material.DIAMOND_AXE)) {
                boolean found = false;

                for (int index = 0; index < recipes.size(); index++) {
                    MerchantRecipe recipe = (MerchantRecipe)recipes.get(index);
                    if (recipe.getResult().getType() == material) {
                        found = true;
                        String costs = recipe.getIngredients()
                            .stream()
                            .map(
                                item -> item.getAmount()
                                    + " "
                                    + item.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ')
                            )
                            .collect(Collectors.joining(" + "));
                        sender.sendMessage(
                            "Offer "
                                + (index + 1)
                                + ": "
                                + material.name().toLowerCase(Locale.ROOT).replace('_', ' ')
                                + ", Sharpness "
                                + recipe.getResult().getEnchantmentLevel(Enchantment.SHARPNESS)
                                + "; uses "
                                + recipe.getUses()
                                + "/"
                                + recipe.getMaxUses()
                                + (recipe.getUses() >= recipe.getMaxUses() ? " (sold out)" : " (in stock)")
                                + "; base cost: "
                                + costs
                                + "."
                        );
                    }
                }

                if (!found) {
                    sender.sendMessage(
                        material.name().toLowerCase(Locale.ROOT).replace('_', ' ') + ": no offer is currently present."
                    );
                }
            }

            sender.sendMessage(this.status + ".");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (sender.hasPermission("spree.trades.admin") && args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("status", "refresh", "inspect").stream().filter(value -> value.startsWith(prefix)).toList();
        } else {
            return List.of();
        }
    }

    private void warnOnce(String message, Throwable cause) {
        if (!message.equals(this.lastWarning)) {
            this.lastWarning = message;
            this.host.getLogger().log(Level.WARNING, message, cause);
        }
    }

    /** Whether this offer is a configured Spree trade that must keep its configured price and result. */
    public boolean manages(Villager villager, MerchantRecipe offer) {
        return !this.closed
            && this.plan != null
            && this.bridge != null
            && this.plan.manages(villager, offer)
            && !this.bridge.shouldSkip(villager);
    }

    public String status() {
        return this.status;
    }

    @Override
    public void close() {
        this.closed = true;
        this.poller.cancel();
        this.worker.cancel();
        HandlerList.unregisterAll(this);
        this.pending.clear();
        this.deferred.clear();
        this.menus.clear();
        this.plan = null;
        this.bridge = null;
    }

    private record OpenMenu(Villager villager, Object[] offers) {
        static TradeManagerSync207.OpenMenu of(Villager villager) {
            return new TradeManagerSync207.OpenMenu(villager, ((CraftVillager)villager).getHandle().getOffers().toArray());
        }

        /** New offers are new objects. Buying changes the existing ones, and the game shows that by itself. */
        boolean current() {
            var now = ((CraftVillager)this.villager).getHandle().getOffers();
            if (now.size() != this.offers.length) {
                return false;
            }

            for (int index = 0; index < this.offers.length; index++) {
                if (now.get(index) != this.offers[index]) {
                    return false;
                }
            }

            return true;
        }
    }

    public record Result(boolean changed, boolean deferred, int replaced, int added, String reason) {
        static TradeManagerSync207.Result skipped(String reason) {
            return new TradeManagerSync207.Result(false, false, 0, 0, reason);
        }
    }
}
