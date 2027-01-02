package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

public final class CustomItemProtection206 implements Listener, AutoCloseable {
    private static final NamespacedKey SPREE = key("spree_consumable");
    private static final NamespacedKey OWNER = key("token_owner");
    private static final NamespacedKey VALUE = key("token_value");
    private static final NamespacedKey FATE = key("fate_sigil");
    private static final NamespacedKey RELIC = key("relic");
    private static final NamespacedKey DEV = key("dev_weapon");
    private static final NamespacedKey COMPASS = key("event_compass");
    private static final NamespacedKey SAFE_WORLD = key("protected_drop_safe_world");
    private static final NamespacedKey SAFE_POSITION = key("protected_drop_safe_position");
    private static final NamespacedKey FLOATING = key("protected_drop_floating");
    private static final Component TEAM_MARKER = Component.text("SpreeCore protected drops 2.0.6");
    private static final String TEAM_NAME = "sc206_drop_blue";
    private final JavaPlugin plugin;
    private final Predicate<ItemStack> taggedRelicValidator;
    private final Map<UUID, CustomItemProtection206.Drop> drops = new HashMap<>();
    private final Map<Scoreboard, CustomItemProtection206.BoardTeam> boards = new IdentityHashMap<>();
    private BukkitTask task;
    private long ticks;
    private boolean closed;

    public static CustomItemProtection206 install(SpreeCorePlugin plugin) {
        CustomItemProtection206 protection = new CustomItemProtection206(
            plugin, stack -> plugin.legendaries().type(stack) != null
        );
        protection.start();
        return protection;
    }

    CustomItemProtection206(JavaPlugin plugin, Predicate<ItemStack> taggedRelicValidator) {
        this.plugin = plugin;
        this.taggedRelicValidator = taggedRelicValidator;
    }

    void start() {
        Bukkit.getPluginManager().registerEvents(this, this.plugin);

        for (World world : Bukkit.getWorlds()) {
            this.scan(world);
        }

        this.refreshBoards();
        this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 1L, 1L);
    }

    private static NamespacedKey key(String key) {
        return new NamespacedKey("spreecore", key);
    }

    CustomItemProtection206.Kind classify(ItemStack stack) {
        if (SpreeUpdate220.isCrafted(stack)) {
            return CustomItemProtection206.Kind.BLUE;
        }

        if (stack != null && !stack.getType().isAir() && stack.hasItemMeta()) {
            PersistentDataContainer data = stack.getItemMeta().getPersistentDataContainer();
            Material material = stack.getType();
            if (material == Material.HEART_OF_THE_SEA && data.has(SPREE, PersistentDataType.BYTE)) {
                return CustomItemProtection206.Kind.BLUE;
            }

            if ((material == Material.HEART_OF_THE_SEA || material == Material.NETHERITE_SCRAP)
                && data.has(OWNER, PersistentDataType.STRING)
                && data.has(VALUE, PersistentDataType.INTEGER)) {
                Integer value = data.get(VALUE, PersistentDataType.INTEGER);
                if (value != null && value > 0 && isUuid(data.get(OWNER, PersistentDataType.STRING))) {
                    return CustomItemProtection206.Kind.BLUE;
                }
            }

            if (material == Material.ECHO_SHARD && data.has(FATE, PersistentDataType.BYTE)) {
                return CustomItemProtection206.Kind.BLUE;
            }

            if (data.has(RELIC, PersistentDataType.STRING) && this.taggedRelicValidator.test(stack)) {
                return CustomItemProtection206.Kind.CUSTOM;
            }

            if (material == Material.CROSSBOW && "1".equals(stringValue(data, DEV))) {
                return CustomItemProtection206.Kind.CUSTOM;
            }

            if (material == Material.COMPASS) {
                String kind = stringValue(data, COMPASS);
                if ("hunt".equals(kind) || "juggernaut".equals(kind)) {
                    return CustomItemProtection206.Kind.CUSTOM;
                }
            }

            return CustomItemProtection206.Kind.NONE;
        } else {
            return CustomItemProtection206.Kind.NONE;
        }
    }

    private static String stringValue(PersistentDataContainer data, NamespacedKey key) {
        return data.has(key, PersistentDataType.STRING) ? data.get(key, PersistentDataType.STRING) : null;
    }

    private static boolean isUuid(String value) {
        if (value != null && value.length() == 36) {
            try {
                return UUID.fromString(value).toString().equalsIgnoreCase(value);
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        } else {
            return false;
        }
    }

    private void scan(World world) {
        for (Item item : world.getEntitiesByClass(Item.class)) {
            this.track(item);
        }
    }

    private CustomItemProtection206.Drop track(Item item) {
        CustomItemProtection206.Kind kind = this.classify(item.getItemStack());
        if (!this.closed && kind != CustomItemProtection206.Kind.NONE && !item.isDead()) {
            CustomItemProtection206.Drop drop = this.drops.get(item.getUniqueId());
            if (drop == null || drop.item != item) {
                drop = new CustomItemProtection206.Drop(item, kind);
                this.drops.put(item.getUniqueId(), drop);
                drop.lastSafe = readSafePosition(item);
                this.rememberSafePosition(drop);
            }

            drop.kind = kind;
            protect(item);
            if (kind == CustomItemProtection206.Kind.BLUE) {
                item.setGlowing(true);
            }

            return drop;
        } else {
            return null;
        }
    }

    private static void protect(Item item) {
        item.setInvulnerable(true);
        item.setPersistent(true);
        if (item.getFireTicks() > 0) {
            item.setFireTicks(0);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawn(ItemSpawnEvent event) {
        Item spawning = event.getEntity();
        if (belowWorld(spawning.getLocation()) && this.classify(spawning.getItemStack()) == CustomItemProtection206.Kind.BLUE) {
            // The server deletes an item this far down before it can be recovered, so it lands on safe ground instead.
            event.setCancelled(true);
            spawning.getWorld().dropItem(dropPoint(spawning.getLocation()), spawning.getItemStack());
            return;
        }

        CustomItemProtection206.Drop drop = this.track(event.getEntity());
        if (drop != null && drop.kind == CustomItemProtection206.Kind.BLUE) {
            this.refreshBoards();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Item item) {
                this.track(item);
            }
        }

        this.refreshBoards();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldLoad(WorldLoadEvent event) {
        this.scan(event.getWorld());
        this.refreshBoards();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMerge(ItemMergeEvent event) {
        this.track(event.getTarget());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent event) {
        ExplosionItemGuard262.protect(event);
        if (event.getEntity() instanceof Item item && this.classify(item.getItemStack()) != CustomItemProtection206.Kind.NONE) {
            event.setCancelled(true);
            CustomItemProtection206.Drop drop = this.track(item);
            if (drop != null && event.getCause() == DamageCause.VOID) {
                this.recover(drop);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCombust(EntityCombustEvent event) {
        if (event.getEntity() instanceof Item item && this.classify(item.getItemStack()) != CustomItemProtection206.Kind.NONE) {
            event.setCancelled(true);
            item.setFireTicks(0);
            this.track(item);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDespawn(ItemDespawnEvent event) {
        if (this.classify(event.getEntity().getItemStack()) != CustomItemProtection206.Kind.NONE) {
            event.setCancelled(true);
            this.track(event.getEntity());
        }
    }

    void tick() {
        if (!this.closed) {
            this.ticks++;

            for (CustomItemProtection206.Drop drop : new ArrayList<>(this.drops.values())) {
                Item item = drop.item;
                if (item.isValid() && !item.isDead()) {
                    if (this.ticks % 20L == 0L) {
                        CustomItemProtection206.Kind current = this.classify(item.getItemStack());
                        if (current == CustomItemProtection206.Kind.NONE) {
                            restore(drop);
                            this.removeBlueEntry(item.getUniqueId().toString());
                            this.drops.remove(item.getUniqueId(), drop);
                            continue;
                        }

                        if (drop.kind == CustomItemProtection206.Kind.BLUE && current != CustomItemProtection206.Kind.BLUE) {
                            this.removeBlueEntry(item.getUniqueId().toString());
                        }

                        drop.kind = current;
                        protect(item);
                        if (current == CustomItemProtection206.Kind.BLUE) {
                            item.setGlowing(true);
                        }
                    }

                    Location location = item.getLocation();
                    if (!(location.getY() < item.getWorld().getMinHeight() + 1.0)
                        && (!drop.pendingRecovery || this.ticks % 20L != 0L)) {
                        if (this.ticks % 20L == 0L) {
                            this.rememberSafePosition(drop);
                        }
                    } else {
                        this.recover(drop);
                    }
                } else if (item.isDead()) {
                    this.removeBlueEntry(item.getUniqueId().toString());
                    this.drops.remove(item.getUniqueId(), drop);
                }
            }

            if (this.ticks % 20L == 0L) {
                this.refreshBoards();
            }
        }
    }

    private void rememberSafePosition(CustomItemProtection206.Drop drop) {
        Location safe = safeBelow(drop.item.getLocation(), 4);
        if (safe != null) {
            if (drop.lastSafe == null || !sameBlock(safe, drop.lastSafe)) {
                drop.lastSafe = safe;
                PersistentDataContainer data = drop.item.getPersistentDataContainer();
                data.set(SAFE_WORLD, PersistentDataType.STRING, safe.getWorld().getUID().toString());
                data.set(
                    SAFE_POSITION,
                    PersistentDataType.LONG_ARRAY,
                    new long[]{
                        Double.doubleToLongBits(safe.getX()),
                        Double.doubleToLongBits(safe.getY()),
                        Double.doubleToLongBits(safe.getZ())
                    }
                );
            }

            PersistentDataContainer entityData = drop.item.getPersistentDataContainer();
            Byte originalGravity = entityData.has(FLOATING, PersistentDataType.BYTE)
                ? entityData.get(FLOATING, PersistentDataType.BYTE)
                : null;
            if (originalGravity != null) {
                drop.item.setGravity(originalGravity != 0);
                drop.item.getPersistentDataContainer().remove(FLOATING);
            }
        }
    }

    private static boolean sameBlock(Location a, Location b) {
        return a.getWorld().equals(b.getWorld())
            && a.getBlockX() == b.getBlockX()
            && a.getBlockY() == b.getBlockY()
            && a.getBlockZ() == b.getBlockZ();
    }

    private static Location readSafePosition(Item item) {
        PersistentDataContainer data = item.getPersistentDataContainer();
        String worldId = stringValue(data, SAFE_WORLD);
        long[] bits = data.has(SAFE_POSITION, PersistentDataType.LONG_ARRAY)
            ? data.get(SAFE_POSITION, PersistentDataType.LONG_ARRAY)
            : null;
        if (isUuid(worldId) && bits != null && bits.length == 3) {
            double[] xyz = new double[]{
                Double.longBitsToDouble(bits[0]), Double.longBitsToDouble(bits[1]), Double.longBitsToDouble(bits[2])
            };
            if (Double.isFinite(xyz[0]) && Double.isFinite(xyz[1]) && Double.isFinite(xyz[2])) {
                World world = Bukkit.getWorld(UUID.fromString(worldId));
                return world == null ? null : new Location(world, xyz[0], xyz[1], xyz[2]);
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private static boolean belowWorld(Location location) {
        return location.getY() < location.getWorld().getMinHeight() + 1.0;
    }

    /** The given place, or safe ground when it is in the void, where dropped items are deleted. */
    static Location dropPoint(Location location) {
        if (!belowWorld(location)) {
            return location;
        }

        Location ground = solidGround(location);
        return ground == null ? floatingSpawn(location.getWorld()) : ground;
    }

    /** The surface at this place, otherwise ground close to it, otherwise ground near the world spawn. */
    private static Location solidGround(Location location) {
        World world = location.getWorld();
        Location target = surfaceAt(location);
        // The nearest ground in the loaded chunks around, such as the End island the player fell from.
        for (int radius = 4; target == null && radius <= 64; radius += 4) {
            for (int dx = -radius; target == null && dx <= radius; dx += 4) {
                for (int dz = -radius; target == null && dz <= radius; dz += Math.abs(dx) == radius ? 4 : 2 * radius) {
                    target = surfaceAt(location.clone().add(dx, 0.0, dz));
                }
            }
        }

        if (target == null) {
            Location spawn = world.getSpawnLocation();
            world.getChunkAt(spawn.getBlockX() >> 4, spawn.getBlockZ() >> 4);
            target = safeBelow(spawn, 4);
            if (target == null) {
                target = surfaceAt(spawn);
            }

            for (int radius = 1; target == null && radius <= 8; radius *= 2) {
                for (int dx = -radius; target == null && dx <= radius; dx += radius) {
                    for (int dz = -radius; target == null && dz <= radius; dz += radius) {
                        target = surfaceAt(spawn.clone().add(dx, 0.0, dz));
                    }
                }
            }
        }

        return target;
    }

    private void recover(CustomItemProtection206.Drop drop) {
        Item item = drop.item;
        if (item.isValid() && !item.isDead()) {
            World world = item.getWorld();
            Location target = null;
            if (drop.lastSafe != null && world.equals(drop.lastSafe.getWorld())) {
                world.getChunkAt(drop.lastSafe.getBlockX() >> 4, drop.lastSafe.getBlockZ() >> 4);
                target = safeBelow(drop.lastSafe, 2);
            }

            if (target == null) {
                target = solidGround(item.getLocation());
            }

            boolean floating = target == null;
            if (floating) {
                target = floatingSpawn(world);
            }

            item.setVelocity(new Vector());
            if (item.teleport(target)) {
                drop.pendingRecovery = false;
                item.setFallDistance(0.0F);
                if (floating) {
                    freeze(drop);
                } else {
                    this.rememberSafePosition(drop);
                }
            } else {
                freeze(drop);
                drop.pendingRecovery = true;
                item.setVelocity(new Vector(0, 1, 0));
            }

            protect(item);
        }
    }

    private static void freeze(CustomItemProtection206.Drop drop) {
        PersistentDataContainer data = drop.item.getPersistentDataContainer();
        if (!data.has(FLOATING, PersistentDataType.BYTE)) {
            data.set(FLOATING, PersistentDataType.BYTE, (byte)(drop.item.hasGravity() ? 1 : 0));
        }

        drop.item.setGravity(false);
    }

    private static Location floatingSpawn(World world) {
        Location spawn = world.getSpawnLocation();
        int y = Math.max(world.getMinHeight() + 8, Math.min(spawn.getBlockY(), world.getMaxHeight() - 2));

        while (y < world.getMaxHeight() && !clear(world.getBlockAt(spawn.getBlockX(), y, spawn.getBlockZ()))) {
            y++;
        }

        return new Location(world, spawn.getBlockX() + 0.5, y + 0.2, spawn.getBlockZ() + 0.5);
    }

    private static Location safeBelow(Location origin, int depth) {
        World world = origin.getWorld();
        int x = origin.getBlockX();
        int z = origin.getBlockZ();
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }

        int top = Math.min(origin.getBlockY(), world.getMaxHeight() - 2);

        for (int y = top; y >= Math.max(world.getMinHeight(), top - depth); y--) {
            Location safe = aboveFloor(world, x, y, z);
            if (safe != null) {
                return safe;
            }
        }

        return null;
    }

    private static Location surfaceAt(Location origin) {
        World world = origin.getWorld();
        int x = origin.getBlockX();
        int z = origin.getBlockZ();
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }

        int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        return aboveFloor(world, x, y, z);
    }

    private static Location aboveFloor(World world, int x, int y, int z) {
        if (y >= world.getMinHeight() && y + 2 < world.getMaxHeight()) {
            Block floor = world.getBlockAt(x, y, z);
            if (!floor.getType().isSolid() || hazardous(floor.getType())) {
                return null;
            } else {
                return clear(world.getBlockAt(x, y + 1, z)) && clear(world.getBlockAt(x, y + 2, z))
                    ? new Location(world, x + 0.5, y + 1.05, z + 0.5)
                    : null;
            }
        } else {
            return null;
        }
    }

    private static boolean clear(Block block) {
        return block.isPassable() && !block.isLiquid() && !hazardous(block.getType());
    }

    private static boolean hazardous(Material material) {
        return switch (material) {
            case LAVA, FIRE, SOUL_FIRE, CACTUS, MAGMA_BLOCK, CAMPFIRE, SOUL_CAMPFIRE, POWDER_SNOW, SWEET_BERRY_BUSH, POINTED_DRIPSTONE, END_PORTAL, NETHER_PORTAL -> true;
            default -> false;
        };
    }

    void refreshBoards() {
        Set<Scoreboard> active = Collections.newSetFromMap(new IdentityHashMap<>());
        if (Bukkit.getScoreboardManager() != null) {
            active.add(Bukkit.getScoreboardManager().getMainScoreboard());
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            active.add(player.getScoreboard());
        }

        Set<String> blue = new HashSet<>();

        for (CustomItemProtection206.Drop drop : this.drops.values()) {
            if (drop.kind == CustomItemProtection206.Kind.BLUE && !drop.item.isDead()) {
                blue.add(drop.item.getUniqueId().toString());
            }
        }

        Iterator<Entry<Scoreboard, CustomItemProtection206.BoardTeam>> iterator = this.boards.entrySet().iterator();

        while (iterator.hasNext()) {
            Entry<Scoreboard, CustomItemProtection206.BoardTeam> entry = iterator.next();
            if (!active.contains(entry.getKey()) || blue.isEmpty()) {
                release(entry.getValue());
                iterator.remove();
            }
        }

        if (!blue.isEmpty()) {
            for (Scoreboard scoreboard : active) {
                CustomItemProtection206.BoardTeam managed = this.boards.get(scoreboard);

                try {
                    if (managed == null || managed.team.getScoreboard() == null) {
                        managed = createBlueTeam(scoreboard);
                        this.boards.put(scoreboard, managed);
                    }

                    managed.team.color(NamedTextColor.BLUE);

                    for (String old : new ArrayList<>(managed.entries)) {
                        if (!blue.contains(old)) {
                            managed.team.removeEntry(old);
                            managed.entries.remove(old);
                        }
                    }

                    for (String uuid : blue) {
                        managed.team.addEntry(uuid);
                        managed.entries.add(uuid);
                    }
                } catch (IllegalStateException ignored) {
                    this.boards.remove(scoreboard);
                }
            }
        }
    }

    private static CustomItemProtection206.BoardTeam createBlueTeam(Scoreboard scoreboard) {
        for (int suffix = 0; suffix < 10000; suffix++) {
            String tail = suffix == 0 ? "" : "_" + Integer.toString(suffix, 36);
            String name = "sc206_drop_blue".substring(0, Math.min("sc206_drop_blue".length(), 16 - tail.length())) + tail;
            Team existing = scoreboard.getTeam(name);
            if (existing == null) {
                Team team = scoreboard.registerNewTeam(name);
                team.displayName(TEAM_MARKER);
                team.color(NamedTextColor.BLUE);
                return new CustomItemProtection206.BoardTeam(team, new HashSet<>());
            }

            if (TEAM_MARKER.equals(existing.displayName())
                && existing.getEntries().stream().allMatch(CustomItemProtection206::isUuid)) {
                return new CustomItemProtection206.BoardTeam(existing, new HashSet<>(existing.getEntries()));
            }
        }

        throw new IllegalStateException("No free team name for SpreeCore dropped items");
    }

    private void removeBlueEntry(String uuid) {
        for (CustomItemProtection206.BoardTeam board : this.boards.values()) {
            if (board.entries.remove(uuid)) {
                try {
                    board.team.removeEntry(uuid);
                } catch (IllegalStateException var5) {
                }
            }
        }
    }

    private static void release(CustomItemProtection206.BoardTeam board) {
        try {
            for (String uuid : board.entries) {
                board.team.removeEntry(uuid);
            }

            if (board.team.getEntries().isEmpty() && TEAM_MARKER.equals(board.team.displayName())) {
                board.team.unregister();
            }
        } catch (IllegalStateException var3) {
        }

        board.entries.clear();
    }

    private static void restore(CustomItemProtection206.Drop drop) {
        if (drop.item.isValid() && !drop.item.isDead()) {
            drop.item.setInvulnerable(drop.originalInvulnerable);
            drop.item.setPersistent(drop.originalPersistent);
            if (drop.kind == CustomItemProtection206.Kind.BLUE) {
                drop.item.setGlowing(drop.originalGlow);
            }
        }
    }

    @Override
    public void close() {
        if (!this.closed) {
            this.closed = true;
            if (this.task != null) {
                this.task.cancel();
            }

            HandlerList.unregisterAll(this);

            for (CustomItemProtection206.BoardTeam board : this.boards.values()) {
                release(board);
            }

            this.boards.clear();

            for (CustomItemProtection206.Drop drop : this.drops.values()) {
                restore(drop);
            }

            this.drops.clear();
        }
    }

    private record BoardTeam(Team team, Set<String> entries) {
    }

    private static final class Drop {
        final Item item;
        final boolean originalInvulnerable;
        final boolean originalPersistent;
        final boolean originalGlow;
        CustomItemProtection206.Kind kind;
        Location lastSafe;
        boolean pendingRecovery;

        Drop(Item item, CustomItemProtection206.Kind kind) {
            this.item = item;
            this.kind = kind;
            this.originalInvulnerable = item.isInvulnerable();
            this.originalPersistent = item.isPersistent();
            this.originalGlow = item.isGlowing();
        }
    }

    enum Kind {
        NONE,
        CUSTOM,
        BLUE;
    }
}
