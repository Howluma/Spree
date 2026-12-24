package dev.howluma.spreecore;

import io.papermc.paper.event.entity.EntityInsideBlockEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Vault;
import org.bukkit.block.data.type.Vault.State;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;

public final class SpreeFeatures250 implements Listener, CommandExecutor, TabCompleter {
    private static final String TELE = "teleport-control.";
    private static final String VAULT = "trial-vaults.";
    private static SpreeFeatures250 active;
    private final JavaPlugin plugin;
    private Set<String> spawnLabels = Set.of("spawn");
    private Set<String> homeLabels = Set.of("home", "sethome", "delhome");
    private final Map<UUID, SpreeFeatures250.Phase> phases = new HashMap<>();
    private BukkitTask phaseTask;
    private long lastVaultWarning;

    private SpreeFeatures250(JavaPlugin var1) {
        this.plugin = var1;
    }

    public static void install(JavaPlugin var0) {
        if (active == null) {
            SpreeFeatures250 var1 = new SpreeFeatures250(var0);
            active = var1;
            var1.importTeleportSettings();
            var1.refreshLabels();
            Bukkit.getPluginManager().registerEvents(var1, var0);
            PluginCommand var2 = Objects.requireNonNull(var0.getCommand("spreeteleport"), "spreeteleport registration");
            var2.setExecutor(var1);
            var2.setTabCompleter(var1);
            active = var1;
            var1.refreshClients();
        }
    }

    public static void reload(JavaPlugin var0) {
        if (active != null && active.plugin == var0) {
            active.refreshLabels();
            active.refreshClients();
        }
    }

    public static void shutdown(JavaPlugin var0) {
        if (active != null && active.plugin == var0) {
            SpreeFeatures250 var1 = active;
            HandlerList.unregisterAll(var1);

            for (UUID var3 : new ArrayList<>(var1.phases.keySet())) {
                var1.finish(var3);
            }

            if (var1.phaseTask != null) {
                var1.phaseTask.cancel();
                var1.phaseTask = null;
            }

            active = null;
        }
    }

    private void importTeleportSettings() {
        FileConfiguration var1 = this.plugin.getConfig();
        if (!var1.getBoolean("teleport-control.migration-complete", false)) {
            File var2 = new File(this.plugin.getDataFolder().getParentFile(), "SpreeTeleportControl/config.yml");
            if (var2.isFile()) {
                YamlConfiguration var3 = YamlConfiguration.loadConfiguration(var2);

                for (String var5 : List.of("spawn-enabled", "home-enabled")) {
                    if (var3.contains(var5, true)) {
                        var1.set("teleport-control." + var5, var3.getBoolean(var5, false));
                    }
                }

                for (String var7 : List.of("spawn-aliases", "home-aliases")) {
                    if (var3.contains(var7, true)) {
                        var1.set("teleport-control." + var7, var3.getStringList(var7));
                    }
                }

                this.plugin.getLogger().info("Imported SpreeTeleportControl settings into SpreeCore.");
            }

            var1.set("teleport-control.migration-complete", true);
            this.plugin.saveConfig();
        }
    }

    static String label(String var0) {
        if (var0 == null) {
            return "";
        }

        String var1 = var0.stripLeading();

        while (var1.startsWith("/")) {
            var1 = var1.substring(1);
        }

        int var2 = 0;

        while (var2 < var1.length() && !Character.isWhitespace(var1.charAt(var2))) {
            var2++;
        }

        var1 = var1.substring(0, var2).toLowerCase(Locale.ROOT);
        return var1.substring(var1.lastIndexOf(58) + 1);
    }

    private Set<String> labels(String var1, String... var2) {
        HashSet var3 = new HashSet<>(List.of(var2));

        for (String var5 : this.plugin.getConfig().getStringList("teleport-control." + var1)) {
            String var6 = label(var5);
            if (!var6.isEmpty() && !var6.equals("spreeteleport")) {
                var3.add(var6);
            }
        }

        return Set.copyOf(var3);
    }

    private void refreshLabels() {
        this.spawnLabels = this.labels("spawn-aliases", "spawn");
        this.homeLabels = this.labels("home-aliases", "home", "sethome", "delhome");
    }

    private boolean enabled(String var1) {
        return this.plugin.getConfig().getBoolean("teleport-control." + var1 + "-enabled", false);
    }

    private boolean blocked(String var1) {
        String var2 = label(var1);
        return !this.enabled("spawn") && this.spawnLabels.contains(var2)
            || !this.enabled("home") && this.homeLabels.contains(var2);
    }

    private void enforce(PlayerCommandPreprocessEvent var1) {
        if (this.blocked(var1.getMessage())) {
            var1.setCancelled(true);
            var1.getPlayer().sendMessage("§cThat teleport command is currently disabled.");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void blockEarly(PlayerCommandPreprocessEvent var1) {
        this.enforce(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void blockRewritten(PlayerCommandPreprocessEvent var1) {
        this.enforce(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void hide(PlayerCommandSendEvent var1) {
        var1.getCommands().removeIf(this::blocked);
    }

    private void refreshClients() {
        for (Player var2 : Bukkit.getOnlinePlayers()) {
            var2.updateCommands();
        }
    }

    @Override
    public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
        if (!var1.hasPermission("spreeteleport.admin") && !var1.hasPermission("spree.admin")) {
            var1.sendMessage("§cNo permission.");
            return true;
        }

        if (var4.length != 0 && (var4.length != 1 || !var4[0].equalsIgnoreCase("status"))) {
            if (var4.length == 1 && var4[0].equalsIgnoreCase("reload")) {
                ((SpreeCorePlugin)this.plugin).reloadSpreeConfiguration();
                var1.sendMessage("§aSpreeCore configuration reloaded.");
                return true;
            }

            if (var4.length == 2) {
                String var5 = var4[0].toLowerCase(Locale.ROOT);
                String var6 = var4[1].toLowerCase(Locale.ROOT);
                if (Set.of("spawn", "home", "all", "vaults").contains(var5) && Set.of("on", "off").contains(var6)) {
                    boolean var7 = var6.equals("on");
                    if (var5.equals("spawn") || var5.equals("all")) {
                        this.plugin.getConfig().set("teleport-control.spawn-enabled", var7);
                    }

                    if (var5.equals("home") || var5.equals("all")) {
                        this.plugin.getConfig().set("teleport-control.home-enabled", var7);
                    }

                    if (var5.equals("vaults")) {
                        this.plugin.getConfig().set("trial-vaults.enabled", var7);
                    }

                    this.plugin.saveConfig();
                    this.refreshClients();
                    var1.sendMessage("§a" + var5 + " " + (var7 ? "enabled" : "disabled"));
                    return true;
                }
            }

            var1.sendMessage("§7/spreeteleport <spawn|home|all|vaults> <on|off> | status | reload");
            return true;
        } else {
            var1.sendMessage(
                "§7Spawn: "
                    + (this.enabled("spawn") ? "ON" : "OFF")
                    + " | Home: "
                    + (this.enabled("home") ? "ON" : "OFF")
                    + " | Repeatable vaults: "
                    + (this.vaultEnabled() ? "ON" : "OFF")
            );
            return true;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
        if (!var1.hasPermission("spreeteleport.admin") && !var1.hasPermission("spree.admin")) {
            return List.of();
        }

        List<String> var5 = var4.length == 1
            ? List.of("spawn", "home", "all", "vaults", "status", "reload")
            : (
                var4.length == 2 && Set.of("spawn", "home", "all", "vaults").contains(var4[0].toLowerCase(Locale.ROOT))
                    ? List.of("on", "off")
                    : List.of()
            );
        String prefix = var4.length == 0 ? "" : var4[var4.length - 1].toLowerCase(Locale.ROOT);
        return var5.stream().filter(candidate -> candidate.startsWith(prefix)).toList();
    }

    private boolean vaultEnabled() {
        return this.plugin.getConfig().getBoolean("trial-vaults.enabled", true);
    }

    private static boolean keyCandidate(PlayerInteractEvent var0) {
        ItemStack var1 = var0.getItem();
        Block var2 = var0.getClickedBlock();
        return var0.getAction() == Action.RIGHT_CLICK_BLOCK
            && var2 != null
            && var2.getType() == Material.VAULT
            && var1 != null
            && (var1.getType() == Material.TRIAL_KEY || var1.getType() == Material.OMINOUS_TRIAL_KEY)
            && var0.getPlayer().getGameMode() != GameMode.SPECTATOR;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void resetVault(PlayerInteractEvent var1) {
        if (this.vaultEnabled()
            && keyCandidate(var1)
            && var1.useInteractedBlock() != Result.DENY
            && var1.useItemInHand() != Result.DENY) {
            Block var2 = var1.getClickedBlock();

            try {
                if (!(var2.getBlockData() instanceof Vault var3)) {
                    return;
                }

                State var11 = var3.getVaultState();
                if (var11 == State.UNLOCKING || var11 == State.EJECTING) {
                    return;
                }

                if (!(var2.getState() instanceof org.bukkit.block.Vault var5)) {
                    return;
                }

                ItemStack var12 = var5.getKeyItem();
                ItemStack var7 = var1.getItem();
                if (var12 == null || !var12.isSimilar(var7) || var7.getAmount() < var12.getAmount()) {
                    return;
                }

                UUID var8 = var1.getPlayer().getUniqueId();
                if (!var5.hasRewardedPlayer(var8) || !var5.removeRewardedPlayer(var8)) {
                    return;
                }

                if (var11 == State.INACTIVE) {
                    var5.setNextStateUpdateTime(var2.getWorld().getGameTime());
                }

                if (!var5.update(false, false)) {
                    return;
                }

                if (var11 == State.INACTIVE) {
                    var1.getPlayer().sendMessage("§7Vault refreshed. Try your key again once it activates.");
                }
            } catch (RuntimeException | LinkageError var9) {
                long var4 = System.currentTimeMillis();
                if (var4 - this.lastVaultWarning > 60000L) {
                    this.lastVaultWarning = var4;
                    this.plugin
                        .getLogger()
                        .log(Level.WARNING, "Repeatable vault reset failed; vanilla interaction left unchanged.", var9);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void reportVaultDenial(PlayerInteractEvent var1) {
        if (this.vaultEnabled()
            && this.plugin.getConfig().getBoolean("trial-vaults.debug", false)
            && keyCandidate(var1)
            && (var1.useInteractedBlock() == Result.DENY || var1.useItemInHand() == Result.DENY)) {
            this.plugin
                .getLogger()
                .info(
                    "Vault interaction denied (another listener or vanilla): "
                        + var1.getPlayer().getUniqueId()
                        + " at "
                        + var1.getClickedBlock().getLocation()
                );
        }
    }

    public static boolean phaseWeb(JavaPlugin var0, Player var1) {
        return active != null && active.plugin == var0 && active.begin(var1);
    }

    private static boolean loaded(Location var0) {
        World var1 = var0.getWorld();
        return var1 != null && var1.isChunkLoaded(var0.getBlockX() >> 4, var0.getBlockZ() >> 4);
    }

    private List<Block> lowerWebs(Player var1) {
        BoundingBox var2 = var1.getBoundingBox();
        World var3 = var1.getWorld();
        int var4 = (int)Math.floor(var2.getMinX() + 1.0E-5);
        int var5 = (int)Math.floor(var2.getMaxX() - 1.0E-5);
        int var6 = (int)Math.floor(var2.getMinZ() + 1.0E-5);
        int var7 = (int)Math.floor(var2.getMaxZ() - 1.0E-5);
        int var8 = Math.max(var3.getMinHeight(), (int)Math.floor(var2.getMinY() + 1.0E-5));
        int var9 = Math.min(var3.getMaxHeight() - 1, (int)Math.floor(var2.getMaxY() - 1.0E-5));
        if (var5 - var4 <= 2 && var7 - var6 <= 2 && var9 - var8 <= 3) {
            for (int var10 = var8; var10 <= var9; var10++) {
                ArrayList var11 = new ArrayList();

                for (int var12 = var4; var12 <= var5; var12++) {
                    for (int var13 = var6; var13 <= var7; var13++) {
                        if (var3.isChunkLoaded(var12 >> 4, var13 >> 4)) {
                            Block var14 = var3.getBlockAt(var12, var10, var13);
                            if (var14.getType() == Material.COBWEB) {
                                var11.add(var14);
                            }
                        }
                    }
                }

                if (!var11.isEmpty()) {
                    return var11;
                }
            }

            return List.of();
        } else {
            return List.of();
        }
    }

    private boolean begin(Player var1) {
        if (var1.isOnline()
            && !var1.isDead()
            && var1.getGameMode() != GameMode.SPECTATOR
            && !this.phases.containsKey(var1.getUniqueId())) {
            List<Block> var2 = this.lowerWebs(var1);
            if (var2.isEmpty()) {
                return false;
            }

            int var3 = Math.max(
                1,
                Math.min(
                    200,
                    SeasonTalentBalance.escapeTicks(this.plugin.getConfig().getInt("talents.escape-artist.phase-ticks", 60))
                )
            );
            ArrayList<Cell> var4 = new ArrayList<>();

            try {
                for (Block var10 : var2) {
                    Location var11 = var10.getLocation();
                    BlockDisplay var8 = var10.getWorld().spawn(var11, BlockDisplay.class, var1x -> {
                        var1x.setBlock(var10.getBlockData());
                        var1x.setPersistent(false);
                        var1x.setVisibleByDefault(false);
                    });
                    var4.add(new SpreeFeatures250.Cell(var11, var8));
                    if (!var8.isValid()) {
                        throw new IllegalStateException("Block display spawn cancelled");
                    }

                    var1.showEntity(this.plugin, var8);
                    var1.sendBlockChange(var11, Material.AIR.createBlockData());
                }

                this.phases.put(var1.getUniqueId(), new SpreeFeatures250.Phase(var1, var4, Bukkit.getCurrentTick() + var3));
                if (this.phaseTask == null) {
                    this.phaseTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tickPhases, 1L, 2L);
                }

                return true;
            } catch (RuntimeException | LinkageError var9) {
                this.phases.remove(var1.getUniqueId());

                for (SpreeFeatures250.Cell var7 : var4) {
                    this.restore(var1, var7);
                }

                this.plugin.getLogger().log(Level.WARNING, "Escape Artist visual phase failed; no cooldown consumed.", var9);
                return false;
            }
        } else {
            return false;
        }
    }

    private static boolean sameBlock(Location var0, Block var1) {
        return var0.getWorld().equals(var1.getWorld())
            && var0.getBlockX() == var1.getX()
            && var0.getBlockY() == var1.getY()
            && var0.getBlockZ() == var1.getZ();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void ignorePhasedWeb(EntityInsideBlockEvent var1) {
        if (var1.getEntity() instanceof Player var2 && var1.getBlock().getType() == Material.COBWEB) {
            SpreeFeatures250.Phase var6 = this.phases.get(var2.getUniqueId());
            if (var6 != null && Bukkit.getCurrentTick() - var6.until() < 0) {
                for (SpreeFeatures250.Cell var5 : var6.cells()) {
                    if (sameBlock(var5.location(), var1.getBlock())) {
                        var1.setCancelled(true);
                        return;
                    }
                }
            }
        }
    }

    private void restore(Player var1, SpreeFeatures250.Cell var2) {
        try {
            var2.display().remove();
        } catch (RuntimeException var5) {
        }

        try {
            if (var1.isOnline() && var1.getWorld().equals(var2.location().getWorld()) && loaded(var2.location())) {
                var1.sendBlockChange(var2.location(), var2.location().getBlock().getBlockData());
            }
        } catch (RuntimeException var4) {
        }
    }

    private void finish(UUID var1) {
        SpreeFeatures250.Phase var2 = this.phases.remove(var1);
        if (var2 != null) {
            for (SpreeFeatures250.Cell var4 : var2.cells()) {
                this.restore(var2.player(), var4);
            }
        }
    }

    private void tickPhases() {
        int var1 = Bukkit.getCurrentTick();

        for (UUID var3 : new ArrayList<>(this.phases.keySet())) {
            SpreeFeatures250.Phase var4 = this.phases.get(var3);
            if (var4 != null) {
                Player var5 = var4.player();
                if (var5.isOnline()
                    && !var5.isDead()
                    && var5.getGameMode() != GameMode.SPECTATOR
                    && var1 - var4.until() < 0
                    && var5.getWorld().equals(var4.cells().get(0).location().getWorld())) {
                    Iterator var6 = var4.cells().iterator();

                    while (var6.hasNext()) {
                        SpreeFeatures250.Cell var7 = (SpreeFeatures250.Cell)var6.next();
                        Location var8 = var7.location();
                        Location var9 = var5.getLocation();
                        if (!loaded(var8)
                            || var8.getBlock().getType() != Material.COBWEB
                            || !var7.display().isValid()
                            || Math.abs(var9.getX() - var8.getX()) > 12.0
                            || Math.abs(var9.getY() - var8.getY()) > 12.0
                            || Math.abs(var9.getZ() - var8.getZ()) > 12.0) {
                            this.restore(var5, var7);
                            var6.remove();
                        } else if ((var1 & 3) == 1) {
                            var5.sendBlockChange(var8, Material.AIR.createBlockData());
                        }
                    }

                    if (var4.cells().isEmpty()) {
                        this.phases.remove(var3);
                    }
                } else {
                    this.finish(var3);
                }
            }
        }

        if (this.phases.isEmpty() && this.phaseTask != null) {
            this.phaseTask.cancel();
            this.phaseTask = null;
        }
    }

    public static void clearPlayer(Player var0) {
        if (active != null) {
            active.finish(var0.getUniqueId());
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent var1) {
        clearPlayer(var1.getPlayer());
    }

    @EventHandler
    public void death(PlayerDeathEvent var1) {
        clearPlayer(var1.getEntity());
    }

    @EventHandler
    public void changeWorld(PlayerChangedWorldEvent var1) {
        clearPlayer(var1.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent var1) {
        clearPlayer(var1.getPlayer());
    }

    private record Cell(Location location, BlockDisplay display) {
    }

    private record Phase(Player player, List<SpreeFeatures250.Cell> cells, int until) {
    }
}
