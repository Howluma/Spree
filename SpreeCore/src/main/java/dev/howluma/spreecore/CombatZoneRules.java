package dev.howluma.spreecore;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockIgniteEvent.IgniteCause;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class CombatZoneRules implements Listener, TabExecutor {
    private final JavaPlugin plugin;
    private final File file;
    private final Map<String, CombatZoneRules.Region> regions = new TreeMap<>();
    private final Map<UUID, CombatZoneRules.Pos> first = new HashMap<>();
    private final Map<UUID, CombatZoneRules.Pos> second = new HashMap<>();
    private final Map<CombatZoneRules.Pos, CombatZoneRules.Track> tracked = new HashMap<>();
    private BukkitTask timer;
    private volatile boolean dirty;
    private CombatZoneRules.Villagers villagers;
    private int villagersTick;
    private int cycles;

    public CombatZoneRules(JavaPlugin var1) {
        this.plugin = var1;
        this.file = new File(var1.getDataFolder(), "combat-zones.yml");
    }

    public void start() {
        if (this.timer != null) {
            throw new IllegalStateException("CombatZoneRules already started");
        }

        this.load();
        PluginCommand var1 = Objects.requireNonNull(this.plugin.getCommand("spreezone"), "spreezone missing from plugin.yml");
        var1.setExecutor(this);
        var1.setTabCompleter(this);
        Bukkit.getPluginManager().registerEvents(this, this.plugin);
        this.timer = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (this.timer != null) {
            this.timer.cancel();
            this.timer = null;
        }

        HandlerList.unregisterAll(this);
        this.save();
    }

    private static boolean disposable(Material var0) {
        return var0 == Material.COBWEB || var0 == Material.PACKED_ICE;
    }

    /** Blocks that explosions still break near villagers, near 0, 0 and in combat zones. Only the disposable ones also disappear over time. */
    private static boolean breakable(Material type) {
        return disposable(type) || type == Material.NETHERRACK || type == Material.STONE || Tag.WOOL.isTagged(type);
    }

    private boolean protectedAt(Location var1, CombatZoneRules.Villagers var2) {
        CombatZoneRules.Pos var3 = CombatZoneRules.Pos.of(var1);

        for (CombatZoneRules.Region var5 : this.regions.values()) {
            if (var5.contains(var3)) {
                return true;
            }
        }

        return var2.nearSpawn(var1) || var2.nearby(var1);
    }

    /** Where the villagers are, looked up once per tick at most. A chain of explosions asks many times. */
    private CombatZoneRules.Villagers villagers() {
        int tick = Bukkit.getCurrentTick();
        if (this.villagers == null || this.villagersTick != tick) {
            this.villagers = new CombatZoneRules.Villagers(this.spawnRadius());
            this.villagersTick = tick;
        }

        return this.villagers;
    }

    /** The area around 0, 0 that always follows the villager rules. A practice server has arenas there, so it has none. */
    private int spawnRadius() {
        return Bukkit.getPluginManager().isPluginEnabled("SpreePractice") ? 0 : this.plugin.getConfig().getInt("spawn-zone.radius", 200);
    }

    private static Location center(Block var0) {
        return var0.getLocation().add(0.5, 0.5, 0.5);
    }

    private void filterExplosion(Location var1, List<Block> var2) {
        if (!var2.isEmpty()) {
            CombatZoneRules.Villagers var3 = this.villagers();
            boolean var4 = this.protectedAt(var1, var3);
            var2.removeIf(var3x -> !breakable(var3x.getType()) && (var4 || this.protectedAt(center(var3x), var3)));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void blockExplosion(BlockExplodeEvent var1) {
        this.filterExplosion(center(var1.getBlock()), var1.blockList());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void explosionFire(BlockIgniteEvent var1) {
        if (var1.getCause() == IgniteCause.EXPLOSION
            && this.protectedAt(center(var1.getBlock()), this.villagers())) {
            var1.setCancelled(true);
        }
    }

    public void trackPlaced(Block var1) {
        if (disposable(var1.getType())) {
            this.register(CombatZoneRules.Pos.of(var1), var1.getType());
        }
    }

    private void register(CombatZoneRules.Pos var1, Material var2) {
        World var3 = Bukkit.getWorld(var1.world);
        long var4 = -1L;
        if (var1.loaded(var3)) {
            Location var6 = new Location(var3, var1.x + 0.5, var1.y + 0.5, var1.z + 0.5);
            if (this.protectedAt(var6, this.villagers())) {
                var4 = System.currentTimeMillis();
            }
        }

        this.tracked.put(var1, new CombatZoneRules.Track(var2, var4));
        this.dirty = true;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void placed(BlockPlaceEvent var1) {
        this.trackPlaced(var1.getBlockPlaced());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void changed(EntityChangeBlockEvent var1) {
        if (disposable(var1.getTo())) {
            this.register(CombatZoneRules.Pos.of(var1.getBlock()), var1.getTo());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void broken(BlockBreakEvent var1) {
        if (this.tracked.remove(CombatZoneRules.Pos.of(var1.getBlock())) != null) {
            this.dirty = true;
        }
    }

    private void pistonMoved(List<Block> var1, BlockFace var2) {
        HashMap var3 = new HashMap();

        for (Block var5 : var1) {
            CombatZoneRules.Pos var6 = CombatZoneRules.Pos.of(var5);
            CombatZoneRules.Track var7 = this.tracked.remove(var6);
            if (var7 != null) {
                var3.put(CombatZoneRules.Pos.of(var5.getRelative(var2)), var7);
                this.dirty = true;
            }
        }

        this.tracked.putAll(var3);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void extended(BlockPistonExtendEvent var1) {
        this.pistonMoved(var1.getBlocks(), var1.getDirection());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void retracted(BlockPistonRetractEvent var1) {
        this.pistonMoved(var1.getBlocks(), var1.getDirection());
    }

    private void tick() {
        long var1 = System.currentTimeMillis();
        CombatZoneRules.Villagers var3 = this.villagers();
        Iterator var4 = this.tracked.entrySet().iterator();

        while (var4.hasNext()) {
            Entry var5 = (Entry)var4.next();
            CombatZoneRules.Pos var6 = (CombatZoneRules.Pos)var5.getKey();
            CombatZoneRules.Track var7 = (CombatZoneRules.Track)var5.getValue();
            World var8 = Bukkit.getWorld(var6.world);
            if (var6.loaded(var8)) {
                if (var6.y >= var8.getMinHeight() && var6.y < var8.getMaxHeight()) {
                    Block var9 = var6.block(var8);
                    if (var9.getType() != var7.type) {
                        var4.remove();
                        this.dirty = true;
                    } else {
                        long var10 = ZoneMath.activeSince(this.protectedAt(center(var9), var3), var7.since, var1);
                        if (ZoneMath.expired(var10, var1)) {
                            var9.setType(Material.AIR, false);
                            var4.remove();
                            this.dirty = true;
                        } else if (var10 != var7.since) {
                            var5.setValue(new CombatZoneRules.Track(var7.type, var10));
                            this.dirty = true;
                        }
                    }
                } else {
                    var4.remove();
                    this.dirty = true;
                }
            }
        }

        if (++this.cycles % 30 == 0 && this.dirty) {
            this.save();
        }
    }

    private static void put(YamlConfiguration var0, String var1, CombatZoneRules.Pos var2) {
        var0.set(var1 + ".world", var2.world.toString());
        var0.set(var1 + ".x", var2.x);
        var0.set(var1 + ".y", var2.y);
        var0.set(var1 + ".z", var2.z);
    }

    private static CombatZoneRules.Pos get(ConfigurationSection var0, String var1) {
        return new CombatZoneRules.Pos(
            UUID.fromString(Objects.requireNonNull(var0.getString(var1 + ".world"))),
            var0.getInt(var1 + ".x"),
            var0.getInt(var1 + ".y"),
            var0.getInt(var1 + ".z")
        );
    }

    private void load() {
        if (this.file.exists()) {
            YamlConfiguration var1 = new YamlConfiguration();

            try {
                var1.load(this.file);
            } catch (Exception var8) {
                throw new IllegalStateException("Cannot read combat-zones.yml; refusing to overwrite", var8);
            }

            ConfigurationSection var2 = var1.getConfigurationSection("regions");
            if (var2 != null) {
                for (String var4 : var2.getKeys(false)) {
                    CombatZoneRules.Pos var5 = get(var2, var4 + ".a");
                    CombatZoneRules.Pos var6 = get(var2, var4 + ".b");
                    if (!var5.world.equals(var6.world)) {
                        throw new IllegalStateException("Invalid cross-world region: " + var4);
                    }

                    this.regions.put(var4, new CombatZoneRules.Region(var5, var6));
                }
            }

            ConfigurationSection var9 = var1.getConfigurationSection("tracked");
            if (var9 != null) {
                for (String var11 : var9.getKeys(false)) {
                    CombatZoneRules.Pos var12 = get(var9, var11);
                    Material var7 = Material.matchMaterial(Objects.requireNonNull(var9.getString(var11 + ".type")));
                    if (var7 != null && disposable(var7)) {
                        this.tracked.put(var12, new CombatZoneRules.Track(var7, var9.getLong(var11 + ".since", -1L)));
                    }
                }
            }
        }
    }

    private void save() {
        YamlConfiguration var1 = new YamlConfiguration();

        for (Entry var3 : this.regions.entrySet()) {
            put(var1, "regions." + (String)var3.getKey() + ".a", ((CombatZoneRules.Region)var3.getValue()).a);
            put(var1, "regions." + (String)var3.getKey() + ".b", ((CombatZoneRules.Region)var3.getValue()).b);
        }

        int var8 = 0;

        for (Entry var4 : this.tracked.entrySet()) {
            String var5 = "tracked." + var8++;
            put(var1, var5, (CombatZoneRules.Pos)var4.getKey());
            var1.set(var5 + ".type", ((CombatZoneRules.Track)var4.getValue()).type.name());
            var1.set(var5 + ".since", ((CombatZoneRules.Track)var4.getValue()).since);
        }

        this.dirty = false;
        SaveQueue.write(this.file.toPath(), out -> out.write(var1.saveToString().getBytes(StandardCharsets.UTF_8)), reason -> {
            this.dirty = true;
            this.plugin.getLogger().warning("Failed to save combat zones: " + reason.getMessage());
        });
    }

    @Override
    public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
        if (!var1.hasPermission("spree.admin")) {
            var1.sendMessage("You do not have permission.");
            return true;
        }

        if (var4.length == 0) {
            var1.sendMessage("/spreezone pos1 | pos2 | create <name> | remove <name> | list | check");
            return true;
        }

        String var5 = var4[0].toLowerCase(Locale.ROOT);
        if (var5.equals("list")) {
            var1.sendMessage("Combat zones: " + (this.regions.isEmpty() ? "none" : String.join(", ", this.regions.keySet())));
            return true;
        }

        if (var5.equals("remove") && var4.length == 2) {
            if (this.regions.remove(var4[1].toLowerCase(Locale.ROOT)) != null) {
                this.dirty = true;
                this.save();
                var1.sendMessage("Removed zone " + var4[1]);
            } else {
                var1.sendMessage("Unknown zone.");
            }

            return true;
        } else if (var1 instanceof Player var6) {
            if (var5.equals("pos1") || var5.equals("pos2")) {
                CombatZoneRules.Pos var10 = CombatZoneRules.Pos.of(var6.getLocation());
                (var5.equals("pos1") ? this.first : this.second).put(var6.getUniqueId(), var10);
                var1.sendMessage(var5 + ": " + var10.x + ", " + var10.y + ", " + var10.z + " in " + var6.getWorld().getName());
                return true;
            }

            if (var5.equals("check")) {
                var1.sendMessage(
                    "Combat zone protection: "
                        + (this.protectedAt(var6.getLocation(), this.villagers()) ? "ACTIVE" : "inactive")
                );
                return true;
            }

            if (var5.equals("create") && var4.length == 2) {
                String var7 = var4[1].toLowerCase(Locale.ROOT);
                if (!var7.matches("[a-z0-9_-]{1,40}")) {
                    var1.sendMessage("Use 1-40 letters, numbers, underscores or hyphens.");
                    return true;
                } else if (this.regions.containsKey(var7)) {
                    var1.sendMessage("Zone exists; remove it before replacing it.");
                    return true;
                } else {
                    CombatZoneRules.Pos var8 = this.first.get(var6.getUniqueId());
                    CombatZoneRules.Pos var9 = this.second.get(var6.getUniqueId());
                    if (var8 != null && var9 != null && var8.world.equals(var9.world)) {
                        this.regions.put(var7, new CombatZoneRules.Region(var8, var9));
                        this.dirty = true;
                        this.save();
                        var1.sendMessage("Created combat zone " + var7);
                        return true;
                    } else {
                        var1.sendMessage("Set both corners in the same world first.");
                        return true;
                    }
                }
            } else {
                var1.sendMessage("/spreezone pos1 | pos2 | create <name> | remove <name> | list | check");
                return true;
            }
        } else {
            var1.sendMessage("This subcommand requires an in-game player.");
            return true;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
        if (var1.hasPermission("spree.admin") && var4.length != 0) {
            List<String> var5 = var4.length == 1
                ? List.of("pos1", "pos2", "create", "remove", "list", "check")
                : (var4.length == 2 && var4[0].equalsIgnoreCase("remove") ? new ArrayList<>(this.regions.keySet()) : List.of());
            String prefix = var4[var4.length - 1].toLowerCase(Locale.ROOT);
            return var5.stream().filter(candidate -> candidate.startsWith(prefix)).toList();
        } else {
            return List.of();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void expandTntExplosion(EntityExplodeEvent var1) {
        if (!SpreeAudit239.windCharge(var1.getEntity().getType().name())) {
            TntChainIgnition.expand(this.plugin, var1);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void entityExplosion(EntityExplodeEvent var1) {
        if (!SpreeAudit239.windCharge(var1.getEntity().getType().name())) {
            List var2 = TntChainIgnition.retainedTnt(var1);
            this.filterExplosion(var1.getLocation(), var1.blockList());
            TntChainIgnition.restoreTnt(var1, var2);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void captureTntPrimePower(ExplosionPrimeEvent var1) {
        TntChainIgnition.rememberPower(var1);
    }

    private record Cell(int x, int y, int z) {
        static CombatZoneRules.Cell of(Location var0) {
            return new CombatZoneRules.Cell(
                Math.floorDiv(var0.getBlockX(), 100),
                Math.floorDiv(var0.getBlockY(), 100),
                Math.floorDiv(var0.getBlockZ(), 100)
            );
        }
    }

    private record Pos(UUID world, int x, int y, int z) {
        static CombatZoneRules.Pos of(Block var0) {
            return new CombatZoneRules.Pos(var0.getWorld().getUID(), var0.getX(), var0.getY(), var0.getZ());
        }

        static CombatZoneRules.Pos of(Location var0) {
            return new CombatZoneRules.Pos(var0.getWorld().getUID(), var0.getBlockX(), var0.getBlockY(), var0.getBlockZ());
        }

        boolean loaded(World var1) {
            return var1 != null && var1.isChunkLoaded(this.x >> 4, this.z >> 4);
        }

        Block block(World var1) {
            return var1.getBlockAt(this.x, this.y, this.z);
        }
    }

    private record Region(CombatZoneRules.Pos a, CombatZoneRules.Pos b) {
        boolean contains(CombatZoneRules.Pos var1) {
            return this.a.world.equals(var1.world)
                && ZoneMath.inBox(var1.x, var1.y, var1.z, this.a.x, this.a.y, this.a.z, this.b.x, this.b.y, this.b.z);
        }
    }

    private record Track(Material type, long since) {
    }

    private static final class Villagers {
        private final Map<UUID, Map<CombatZoneRules.Cell, List<Location>>> byWorld = new HashMap<>();
        private final World spawn = Bukkit.getWorlds().getFirst();
        private final int spawnRadius;

        Villagers(int spawnRadius) {
            this.spawnRadius = spawnRadius;
        }

        boolean nearSpawn(Location at) {
            return this.spawn.equals(at.getWorld()) && ZoneMath.nearSpawn(at.getX(), at.getZ(), this.spawnRadius);
        }

        boolean nearby(Location var1) {
            World var2 = var1.getWorld();
            Map<Cell, List<Location>> var3 = this.byWorld.computeIfAbsent(var2.getUID(), var1x -> {
                HashMap<Cell, List<Location>> var2x = new HashMap<>();

                for (Villager var4x : var2.getEntitiesByClass(Villager.class)) {
                    if (var4x.isValid() && !var4x.isDead()) {
                        Location var5x = var4x.getLocation();
                        var2x.computeIfAbsent(CombatZoneRules.Cell.of(var5x), var0x -> new ArrayList<>()).add(var5x);
                    }
                }

                return var2x;
            });
            if (var3.isEmpty()) {
                return false;
            }

            CombatZoneRules.Cell var4 = CombatZoneRules.Cell.of(var1);

            for (int var5 = -1; var5 <= 1; var5++) {
                for (int var6 = -1; var6 <= 1; var6++) {
                    for (int var7 = -1; var7 <= 1; var7++) {
                        for (Location var9 : var3.getOrDefault(
                            new CombatZoneRules.Cell(var4.x + var5, var4.y + var6, var4.z + var7), List.of()
                        )) {
                            if (ZoneMath.nearby(var9.getX() - var1.getX(), var9.getY() - var1.getY(), var9.getZ() - var1.getZ())
                                )
                             {
                                return true;
                            }
                        }
                    }
                }
            }

            return false;
        }
    }
}
