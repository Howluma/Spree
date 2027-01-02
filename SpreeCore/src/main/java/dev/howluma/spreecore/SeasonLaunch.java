package dev.howluma.spreecore;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.RemoteServerCommandEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitTask;

/**
 * Season opening: a protected spawn square around 0, 0, then /start opens the border and begins the grace period.
 * Nothing here is active until an admin runs /spreelaunch setup, so Practice and running worlds are unaffected.
 */
public final class SeasonLaunch implements Listener, TabExecutor {
    enum Phase {
        OFF,
        WAITING,
        GRACE
    }

    private static final String ADMIN = "spree.admin";
    private static final int EFFECT_TICKS = 300;
    private static final long SAVE_MILLIS = 10000L;
    private static final long SKIP_MILLIS = 15000L;
    private static final long LONGEST_TICK = 5000L;
    private static final int[] WARNINGS = {600, 300, 60, 10};
    private static SeasonLaunch instance;

    private final SpreeCorePlugin plugin;
    private final File file;
    private Phase phase = Phase.OFF;
    private String worldName = "";
    private long remaining;
    private long total;
    private double oldSize;
    private double oldX;
    private double oldZ;
    private boolean oldTime = true;
    private boolean oldWeather = true;
    private boolean oldPatrols = true;
    private boolean oldPhantoms = true;
    /** From setup until a reset, also after grace. */
    private boolean launched;
    private boolean skipped;
    private long lastTick;
    private long lastSave;
    private BukkitTask timer;
    private BossBar bar;
    private Command ownStart;
    /** Players who already got their eggs from this launch. */
    private final Set<UUID> eggsGiven = new HashSet<>();

    private SeasonLaunch(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "launch.yml");
    }

    static void install(SpreeCorePlugin plugin) {
        SeasonLaunch launch = new SeasonLaunch(plugin);
        launch.load();
        instance = launch;
        PluginCommand command = plugin.getCommand("spreelaunch");
        command.setExecutor(launch);
        command.setTabCompleter(launch);
        Bukkit.getPluginManager().registerEvents(launch, plugin);
        launch.lastTick = System.currentTimeMillis();
        launch.timer = Bukkit.getScheduler().runTaskTimer(plugin, launch::tick, 20L, 20L);
        // SMPCore downloads its real plugin during startup, so give it time to claim /start first.
        Bukkit.getScheduler().runTaskLater(plugin, launch::registerStart, 100L);
        if (launch.phase == Phase.GRACE) {
            launch.showBar();
        }
    }

    static void shutdown() {
        SeasonLaunch launch = instance;
        instance = null;
        if (launch != null) {
            launch.timer.cancel();
            launch.hideBar();
            launch.removeStart();

            if (launch.phase != Phase.OFF) {
                launch.save();
            }
        }
    }

    // ---- Rules other classes ask about ----

    /** The first major, offered at 0 Spree, stays locked until the season has started. */
    static boolean majorLocked(int spree) {
        return spree == 0
            && instance != null
            && (instance.phase == Phase.WAITING || instance.phase == Phase.GRACE && instance.flag("major-waits-for-grace-end"));
    }

    static String majorLockedText() {
        return instance != null && instance.phase == Phase.GRACE
            ? "Your first major unlocks when the grace period ends."
            : "Your first major unlocks when the SMP starts.";
    }

    /** True while a player cannot be hurt: anywhere during grace, or inside the protected spawn. */
    static boolean shielded(Player player) {
        return instance != null && (instance.phase == Phase.GRACE || instance.inSpawn(player.getLocation()));
    }

    /** A square of the given width centered on 0, 0. Width 20 covers blocks -10 to 9. */
    static boolean inside(double x, double z, double width) {
        double half = width / 2.0;
        return x >= -half && x < half && z >= -half && z < half;
    }

    static String clock(long millis) {
        long seconds = Math.max(0L, (millis + 999L) / 1000L);
        return seconds / 60L + ":" + String.format(Locale.ROOT, "%02d", seconds % 60L);
    }

    /** The warning, in seconds, that was passed between two readings of the timer, or 0. */
    static int warningPassed(long before, long after) {
        for (int seconds : WARNINGS) {
            if (before > seconds * 1000L && after <= seconds * 1000L) {
                return seconds;
            }
        }

        return 0;
    }

    private boolean inSpawn(Location at) {
        return this.phase != Phase.OFF
            && at.getWorld() != null
            && at.getWorld().getName().equals(this.worldName)
            && inside(at.getX(), at.getZ(), this.number("spawn-size"));
    }

    private boolean inSpawn(Block block) {
        return this.inSpawn(block.getLocation());
    }

    private boolean flag(String key) {
        return this.plugin.getConfig().getBoolean("launch." + key);
    }

    private double number(String key) {
        return this.plugin.getConfig().getDouble("launch." + key);
    }

    private World world() {
        return Bukkit.getWorld(this.worldName);
    }

    // ---- Phases ----

    private void setup(CommandSender sender) {
        if (this.phase != Phase.OFF) {
            Text.send(sender, "&cThe launch is already " + (this.phase == Phase.WAITING ? "set up. Use /start." : "running."));
            return;
        }

        if (this.launched) {
            Text.send(sender, "&cThe SMP was already launched. To launch it again from the start, run &f/spreelaunch reset &cfirst.");
            return;
        }

        World world = Bukkit.getWorlds().getFirst();
        WorldBorder border = world.getWorldBorder();
        this.worldName = world.getName();
        this.oldSize = border.getSize();
        this.oldX = border.getCenter().getX();
        this.oldZ = border.getCenter().getZ();
        this.oldTime = world.getGameRuleValue(GameRules.ADVANCE_TIME);
        this.oldWeather = world.getGameRuleValue(GameRules.ADVANCE_WEATHER);
        this.oldPatrols = world.getGameRuleValue(GameRules.SPAWN_PATROLS);
        this.oldPhantoms = world.getGameRuleValue(GameRules.SPAWN_PHANTOMS);
        this.launched = true;
        this.phase = Phase.WAITING;
        // These two stay off for the season.
        world.setGameRule(GameRules.SPAWN_PATROLS, false);
        world.setGameRule(GameRules.SPAWN_PHANTOMS, false);
        this.enforce(world);
        this.save();
        this.returnPlayers();
        // Wild hostile mobs that are already inside would stay for as long as players are near them.
        world.getEntitiesByClass(Mob.class)
            .stream()
            .filter(mob -> mob instanceof Enemy && mob.getRemoveWhenFarAway() && mob.customName() == null && this.inSpawn(mob.getLocation()))
            .forEach(Entity::remove);
        if (!this.oldTime || !this.oldWeather) {
            Text.send(sender, "&eTime or weather was already stopped before setup, so it will still be stopped after /start.");
        }

        Text.send(sender, "&aSpawn is protected and closed. Run &f/start &awhen the SMP opens, or &f/spreelaunch reset &ato undo.");
    }

    private void start(CommandSender sender) {
        if (this.phase != Phase.WAITING) {
            Text.send(
                sender,
                this.phase == Phase.GRACE
                    ? "&cThe grace period is already running."
                    : "&cSpree launch is not set up. Run &f/spreelaunch setup &cfirst, then /start."
            );
            return;
        }

        World world = this.world();
        if (world == null) {
            Text.send(sender, "&cWorld " + this.worldName + " is not loaded.");
            return;
        }

        this.total = Math.max(1L, Math.round(this.number("grace-minutes") * 60000.0));
        this.remaining = this.total;
        this.lastTick = System.currentTimeMillis();
        this.phase = Phase.GRACE;
        this.skipped = false;
        this.eggsGiven.clear();
        SpreeLore.newSeason();
        this.enforce(world);
        this.restoreRules(world);
        this.save();
        this.showBar();

        for (Player player : Bukkit.getOnlinePlayers()) {
            this.feed(player);
            this.giveEggs(List.of(player));
            player.sendTitle("§b§lSPREE SMP", "§fGrace period: §a" + clock(this.total), 10, 70, 20);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6F, 1.0F);
        }

        SpreeLore.announce(SpreeLore.START);
        this.announce("&aThe SMP has started! You cannot take damage or lose hunger for &f" + clock(this.total) + "&a.");
        if (!majorLocked(0)) {
            this.announce("&eYour first major is unlocked. Open &f/spree &eto choose it.");
        }
    }

    private void endGrace() {
        boolean majorWaited = majorLocked(0);
        this.phase = Phase.OFF;
        this.clearGrace();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendTitle("§c§lGRACE HAS ENDED", "§fPvP is on", 10, 70, 20);
            player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.5F, 1.0F);
        }

        this.save();
        SpreeLore.announce(SpreeLore.GRACE_END);
        this.announce("&cThe grace period has ended. Damage, hunger and PvP are on, and spawn is no longer protected.");
        if (majorWaited) {
            this.announce("&eYour first major is unlocked. Open &f/spree &eto choose it.");
        }
    }

    private void clearGrace() {
        this.hideBar();

        for (Player player : Bukkit.getOnlinePlayers()) {
            PotionEffect saturation = player.getPotionEffect(PotionEffectType.SATURATION);
            if (saturation != null && saturation.getDuration() <= EFFECT_TICKS) {
                player.removePotionEffect(PotionEffectType.SATURATION);
            }
        }
    }

    /** Undoes the launch in any phase, also after grace, so it can be run again from the start. */
    private void reset(CommandSender sender) {
        if (!this.launched) {
            Text.send(sender, "&cNothing is set up.");
            return;
        }

        World world = this.world();
        if (world == null) {
            Text.send(sender, "&cWorld " + this.worldName + " is not loaded.");
            return;
        }

        if (this.phase == Phase.GRACE) {
            stopOtherGrace(sender);
            this.clearGrace();
        }

        this.phase = Phase.OFF;
        this.launched = false;
        this.eggsGiven.clear();
        SpreeLore.newSeason();
        world.getWorldBorder().setCenter(this.oldX, this.oldZ);
        world.getWorldBorder().setSize(this.oldSize);
        this.restoreRules(world);
        world.setGameRule(GameRules.SPAWN_PATROLS, this.oldPatrols);
        world.setGameRule(GameRules.SPAWN_PHANTOMS, this.oldPhantoms);
        this.save();
        Text.send(sender, "&aLaunch reset. The border and game rules are as they were before setup. Run &f/spreelaunch setup &ato start over.");
    }

    /** Leaves a few seconds of grace, so the countdown and the ending play as they normally would. */
    private void skip(CommandSender sender) {
        if (this.phase != Phase.GRACE) {
            Text.send(sender, "&cNo grace period is running.");
            return;
        }

        this.remaining = Math.min(this.remaining, SKIP_MILLIS);
        this.skipped = true;
        this.save();
        this.updateBar();
        Text.send(sender, "&aGrace ends in " + clock(this.remaining) + ".");
    }

    /** SMPCore runs a grace period of its own from the same /start. */
    private static void stopOtherGrace(CommandSender sender) {
        if (Bukkit.getCommandMap().getCommand("stopgrace") != null) {
            Bukkit.dispatchCommand(sender, "stopgrace");
        }
    }

    /** Sets the border for the current phase, and the clock and weather before /start. Repeated in case another plugin changes them. */
    private void enforce(World world) {
        WorldBorder border = world.getWorldBorder();
        double size = this.number(this.phase == Phase.WAITING ? "spawn-size" : "border-size");
        if (border.getCenter().getX() != 0.0 || border.getCenter().getZ() != 0.0) {
            border.setCenter(0.0, 0.0);
        }

        if (border.getSize() != size) {
            border.setSize(size);
        }

        if (this.phase == Phase.WAITING) {
            world.setGameRule(GameRules.ADVANCE_TIME, false);
            world.setGameRule(GameRules.ADVANCE_WEATHER, false);
            if (world.hasStorm() || world.isThundering()) {
                world.setStorm(false);
                world.setThundering(false);
            }
        }
    }

    /** Time and weather go back to how they were before setup. Mob spawning needs nothing: see {@link #spawn}. */
    private void restoreRules(World world) {
        world.setGameRule(GameRules.ADVANCE_TIME, this.oldTime);
        world.setGameRule(GameRules.ADVANCE_WEATHER, this.oldWeather);
    }

    private void announce(String message) {
        Bukkit.broadcastMessage(Text.c("&9&lSPREE &8| " + message));
    }

    private void tick() {
        long now = System.currentTimeMillis();
        // Downtime and long freezes do not use up the grace period.
        long elapsed = Math.max(0L, Math.min(LONGEST_TICK, now - this.lastTick));
        this.lastTick = now;
        this.yieldStart();
        World world = this.world();
        if (this.phase != Phase.OFF && world != null) {
            this.enforce(world);
        }

        if (this.phase == Phase.WAITING) {
            this.returnPlayers();
        } else if (this.phase == Phase.GRACE) {
            long before = this.remaining;
            this.remaining -= elapsed;
            if (this.remaining <= 0L) {
                if (this.skipped) {
                    stopOtherGrace(Bukkit.getConsoleSender());
                }

                this.endGrace();
                return;
            }

            int warning = warningPassed(before, this.remaining);
            if (warning > 0) {
                this.announce("&eGrace period ends in &f" + (warning >= 60 ? warning / 60 + " min" : warning + " seconds") + "&e.");
            }

            Bukkit.getOnlinePlayers().forEach(this::feed);
            this.giveEggs(Bukkit.getOnlinePlayers());
            this.updateBar();
            if (now - this.lastSave >= SAVE_MILLIS) {
                this.save();
            }
        }
    }

    /** Kept short and renewed, because an effect on a player who logs off would outlast the grace period. */
    private void feed(Player player) {
        PotionEffect current = player.getPotionEffect(PotionEffectType.SATURATION);
        if (current == null || current.getDuration() < EFFECT_TICKS / 2 && !current.isInfinite()) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, EFFECT_TICKS, 0, true, false, true));
        }
    }

    /** Once per player and launch. Players who join during grace get theirs then. */
    private void giveEggs(Collection<? extends Player> online) {
        int amount = this.plugin.getConfig().getInt("launch.villager-eggs");
        if (amount <= 0) {
            return;
        }

        List<Player> players = new ArrayList<>();
        for (Player player : online) {
            if (!player.isDead() && this.eggsGiven.add(player.getUniqueId())) {
                players.add(player);
            }
        }

        if (!players.isEmpty()) {
            this.save();
        }

        for (Player player : players) {
            ItemStack eggs = new ItemStack(Material.VILLAGER_SPAWN_EGG, amount);
            boolean dropped = false;
            for (ItemStack left : player.getInventory().addItem(eggs).values()) {
                player.getWorld().dropItem(player.getLocation(), left).setOwner(player.getUniqueId());
                dropped = true;
            }

            Text.send(
                player,
                "&aYou received &f" + amount + " villager spawn " + (amount == 1 ? "egg" : "eggs") + (dropped ? "&a. Your inventory is full, so check the ground." : "&a.")
            );
        }
    }

    private void returnPlayers() {
        Bukkit.getOnlinePlayers().forEach(this::returnToSpawn);
    }

    private void returnToSpawn(Player player) {
        if (player.isDead()
            || player.getGameMode() == GameMode.CREATIVE
            || player.getGameMode() == GameMode.SPECTATOR
            || this.inSpawn(player.getLocation())) {
            return;
        }

        World world = this.world();
        if (world != null) {
            Location spawn = world.getSpawnLocation();
            if (!this.inSpawn(spawn)) {
                spawn = world.getHighestBlockAt(0, 0).getLocation().add(0.0, 1.0, 0.0);
            }

            player.leaveVehicle();
            player.setFallDistance(0.0F);
            player.teleport(spawn.toBlockLocation().add(0.5, 0.0, 0.5));
        }
    }

    private void showBar() {
        this.bar = BossBar.bossBar(net.kyori.adventure.text.Component.empty(), 1.0F, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
        this.updateBar();
        Bukkit.getOnlinePlayers().forEach(player -> player.showBossBar(this.bar));
    }

    private void updateBar() {
        this.bar.name(LegacyComponentSerializer.legacySection().deserialize("§a§lGRACE PERIOD §f" + clock(this.remaining)));
        this.bar.progress(Math.max(0.0F, Math.min(1.0F, (float)this.remaining / (float)this.total)));
    }

    private void hideBar() {
        if (this.bar != null) {
            Bukkit.getOnlinePlayers().forEach(player -> player.hideBossBar(this.bar));
            this.bar = null;
        }
    }

    // ---- Saved state ----

    private void load() {
        if (this.file.exists()) {
            YamlConfiguration data = YamlConfiguration.loadConfiguration(this.file);

            try {
                this.phase = Phase.valueOf(data.getString("phase", "OFF"));
            } catch (IllegalArgumentException ex) {
                this.plugin.getLogger().warning("Unknown phase in launch.yml; the launch is off.");
            }

            this.worldName = data.getString("world", "");
            this.remaining = data.getLong("remaining-ms");
            this.total = Math.max(1L, data.getLong("total-ms"));
            data.getStringList("eggs-given").forEach(id -> this.eggsGiven.add(UUID.fromString(id)));
            this.oldSize = data.getDouble("old-border.size", 5.9999968E7);
            this.oldX = data.getDouble("old-border.x");
            this.oldZ = data.getDouble("old-border.z");
            this.oldPatrols = data.getBoolean("old-rules.spawn-patrols", true);
            this.oldPhantoms = data.getBoolean("old-rules.spawn-phantoms", true);
            this.launched = data.getBoolean("launched", this.phase != Phase.OFF);
            this.skipped = data.getBoolean("skipped");
            this.oldTime = data.getBoolean("old-rules.advance-time", true);
            this.oldWeather = data.getBoolean("old-rules.advance-weather", true);
        }
    }

    private void save() {
        this.lastSave = System.currentTimeMillis();
        YamlConfiguration data = new YamlConfiguration();
        data.set("phase", this.phase.name());
        data.set("world", this.worldName);
        data.set("remaining-ms", this.remaining);
        data.set("total-ms", this.total);
        data.set("eggs-given", this.eggsGiven.stream().map(UUID::toString).toList());
        data.set("old-border.size", this.oldSize);
        data.set("old-border.x", this.oldX);
        data.set("old-border.z", this.oldZ);
        data.set("old-rules.spawn-patrols", this.oldPatrols);
        data.set("old-rules.spawn-phantoms", this.oldPhantoms);
        data.set("launched", this.launched);
        data.set("skipped", this.skipped);
        data.set("old-rules.advance-time", this.oldTime);
        data.set("old-rules.advance-weather", this.oldWeather);

        try {
            File temporary = new File(this.file.getPath() + ".tmp");
            data.save(temporary);
            Files.move(temporary.toPath(), this.file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            this.plugin.getLogger().warning("Cannot save launch.yml: " + ex.getMessage());
        }
    }

    // ---- Commands ----

    private void registerStart() {
        if (Bukkit.getCommandMap().getCommand("start") == null) {
            this.ownStart = new Command("start", "Open the Spree SMP and begin the grace period.", "/start", List.of()) {
                @Override
                public boolean execute(CommandSender sender, String label, String[] args) {
                    if (this.testPermission(sender)) {
                        SeasonLaunch.this.start(sender);
                    }

                    return true;
                }
            };
            this.ownStart.setPermission(ADMIN);
            Bukkit.getCommandMap().register("spreecore", this.ownStart);
            Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
        }
    }

    private void removeStart() {
        if (this.ownStart != null) {
            this.ownStart.unregister(Bukkit.getCommandMap());
            Bukkit.getCommandMap().getKnownCommands().values().removeIf(command -> command == this.ownStart);
            this.ownStart = null;
        }
    }

    /** SMPCore can add its /start much later, after /recheck fixes a failed license check. Give the name back to it. */
    private void yieldStart() {
        if (this.ownStart != null) {
            Map<String, Command> known = Bukkit.getCommandMap().getKnownCommands();
            Command other = known.entrySet()
                .stream()
                .filter(entry -> entry.getKey().endsWith(":start") && entry.getValue() != this.ownStart)
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
            if (other != null) {
                this.removeStart();
                known.put("start", other);
                Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
            }
        }
    }

    /** When SMPCore or another plugin owns /start, let it run and then open the season as well. Its /stopgrace ends both. */
    private void otherStart(CommandSender sender, String line) {
        String label = line.trim().split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        if ((label.equals("stopgrace") || label.endsWith(":stopgrace")) && this.phase == Phase.GRACE && sender.hasPermission(ADMIN)) {
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                if (this.phase == Phase.GRACE) {
                    this.endGrace();
                }
            }, 1L);
            return;
        }

        if ((label.equals("start") || label.endsWith(":start")) && sender.hasPermission(ADMIN)) {
            Command command = Bukkit.getCommandMap().getCommand(label);
            if (command != null && command != this.ownStart && command.testPermissionSilent(sender)) {
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.start(sender), 1L);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void playerCommand(PlayerCommandPreprocessEvent event) {
        this.otherStart(event.getPlayer(), event.getMessage().substring(1));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void consoleCommand(ServerCommandEvent event) {
        this.otherStart(event.getSender(), event.getCommand());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void remoteCommand(RemoteServerCommandEvent event) {
        this.otherStart(event.getSender(), event.getCommand());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT)) {
            case "setup" -> this.setup(sender);
            case "start" -> this.start(sender);
            case "reset", "cancel" -> this.reset(sender);
            case "skip" -> this.skip(sender);
            case "end" -> {
                if (this.phase == Phase.GRACE) {
                    stopOtherGrace(sender);
                    this.endGrace();
                } else {
                    Text.send(sender, "&cNo grace period is running.");
                }
            }
            case "status" -> {
                String state = switch (this.phase) {
                    case OFF -> this.launched ? "&7finished. Use /spreelaunch reset to test it again." : "&7off. Use /spreelaunch setup before opening day.";
                    case WAITING -> "&eset up, waiting for /start";
                    case GRACE -> "&agrace period, " + clock(this.remaining) + " left";
                };
                Command start = Bukkit.getCommandMap().getCommand("start");
                Text.send(sender, "&bSpree launch: " + state);
                Text.send(sender, "&7/start is handled by: &f" + owner(start) + (start == this.ownStart ? "" : " &7and SpreeCore"));
            }
            default -> Text.send(sender, "&7/spreelaunch <setup|start|skip|end|reset|status>");
        }

        return true;
    }

    private static String owner(Command command) {
        return command == null
            ? "nothing yet"
            : (command instanceof PluginCommand owned ? owned.getPlugin().getName() : command.getClass().getName().startsWith("dev.howluma.") ? "SpreeCore" : "another plugin");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return args.length != 1
            ? List.of()
            : List.of("setup", "start", "skip", "end", "reset", "status").stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
    }

    // ---- Players ----

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (this.phase == Phase.GRACE) {
            player.showBossBar(this.bar);
            this.feed(player);
        } else if (this.phase == Phase.WAITING) {
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (this.phase == Phase.WAITING && player.isOnline()) {
                    this.returnToSpawn(player);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        // Falling out of the world and /kill still work, as they do for vanilla invulnerability.
        if (event.getCause() == DamageCause.VOID || event.getCause() == DamageCause.KILL) {
            return;
        }

        if (event.getEntity() instanceof Player victim && shielded(victim)) {
            event.setCancelled(true);
        } else if (event instanceof EntityDamageByEntityEvent hit) {
            Player attacker = attacker(hit);
            if (attacker != null
                && !this.builder(attacker)
                && (this.inSpawn(attacker.getLocation()) || this.inSpawn(event.getEntity().getLocation()))) {
                event.setCancelled(true);
            }
        }
    }

    private static Player attacker(EntityDamageByEntityEvent event) {
        return event.getDamageSource().getCausingEntity() instanceof Player player
            ? player
            : (event.getDamager() instanceof Player direct ? direct : null);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void burn(EntityCombustEvent event) {
        if (event.getEntity() instanceof Player player && shielded(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void knockback(EntityKnockbackEvent event) {
        if (this.inSpawn(event.getEntity().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void projectile(ProjectileHitEvent event) {
        ProjectileSource shooter = event.getEntity().getShooter();
        if (event.getHitEntity() instanceof Player hit && shooter != hit && shielded(hit)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void harmfulEffect(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player
            && event.getNewEffect() != null
            && event.getNewEffect().getType().getCategory() == PotionEffectTypeCategory.HARMFUL
            && event.getCause() != EntityPotionEffectEvent.Cause.COMMAND
            && shielded(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void hunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && event.getFoodLevel() < player.getFoodLevel() && shielded(player)) {
            event.setCancelled(true);
        }
    }

    // ---- Mobs ----

    /**
     * No mobs appear before /start. The spawn-mobs game rule is left alone, because it would also leave every chunk
     * generated during setup without animals for good. Mobs placed by commands, spawn eggs and plugins still work.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void spawn(CreatureSpawnEvent event) {
        if (this.phase == Phase.WAITING && event.getEntity().getWorld().getName().equals(this.worldName)) {
            switch (event.getSpawnReason()) {
                case CUSTOM, COMMAND, SPAWNER_EGG, DEFAULT -> {
                }
                case CHUNK_GEN -> event.setCancelled(this.inSpawn(event.getLocation()));
                default -> event.setCancelled(true);
            }
        }
    }

    // ---- Spawn blocks ----

    /** Admins in creative can still build the spawn. */
    private boolean builder(Entity entity) {
        return entity instanceof Player player && player.getGameMode() == GameMode.CREATIVE && player.hasPermission(ADMIN);
    }

    private <E extends Event & Cancellable> void protect(E event, Location at, Entity who) {
        if (this.inSpawn(at) && !this.builder(who)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void breakBlock(BlockBreakEvent event) {
        this.protect(event, event.getBlock().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void placeBlock(BlockPlaceEvent event) {
        this.protect(event, event.getBlock().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void emptyBucket(PlayerBucketEmptyEvent event) {
        this.protect(event, event.getBlock().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void fillBucket(PlayerBucketFillEvent event) {
        this.protect(event, event.getBlock().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void placeEntity(EntityPlaceEvent event) {
        this.protect(event, event.getEntity().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void placeHanging(HangingPlaceEvent event) {
        this.protect(event, event.getEntity().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void breakHanging(HangingBreakEvent event) {
        this.protect(event, event.getEntity().getLocation(), event instanceof HangingBreakByEntityEvent by ? by.getRemover() : null);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void armorStand(PlayerArmorStandManipulateEvent event) {
        this.protect(event, event.getRightClicked().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void itemFrame(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof org.bukkit.entity.Hanging) {
            this.protect(event, event.getRightClicked().getLocation(), event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void trample(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() == Action.PHYSICAL
            && block != null
            && (block.getType() == Material.FARMLAND || block.getType() == Material.TURTLE_EGG)
            && this.inSpawn(block)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void changeBlock(EntityChangeBlockEvent event) {
        this.protect(event, event.getBlock().getLocation(), event.getEntity());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void sign(SignChangeEvent event) {
        this.protect(event, event.getBlock().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void fertilize(BlockFertilizeEvent event) {
        this.protect(event, event.getBlock().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void tnt(TNTPrimeEvent event) {
        this.protect(event, event.getBlock().getLocation(), null);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void ignite(BlockIgniteEvent event) {
        this.protect(event, event.getBlock().getLocation(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void burnBlock(BlockBurnEvent event) {
        this.protect(event, event.getBlock().getLocation(), null);
    }

    /** Runs last because TNT chain ignition adds blocks to the list. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void explode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::inSpawn);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void explode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::inSpawn);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void flow(BlockFromToEvent event) {
        if (this.inSpawn(event.getToBlock()) && !this.inSpawn(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void extend(BlockPistonExtendEvent event) {
        if (!this.inSpawn(event.getBlock())
            && (this.inSpawn(event.getBlock().getRelative(event.getDirection()))
                || event.getBlocks().stream().anyMatch(b -> this.inSpawn(b) || this.inSpawn(b.getRelative(event.getDirection()))))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void retract(BlockPistonRetractEvent event) {
        if (!this.inSpawn(event.getBlock()) && event.getBlocks().stream().anyMatch(this::inSpawn)) {
            event.setCancelled(true);
        }
    }
}
