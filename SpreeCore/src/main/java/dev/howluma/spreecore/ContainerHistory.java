package dev.howluma.spreecore;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShovelItem;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event.Result;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryInteractEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * Remembers who opened a chest or other container and what they took or put in. Every player can read it by sneaking and
 * right-clicking the container. History belongs to the place, so it is still there after a container was broken and
 * placed again.
 */
final class ContainerHistory implements Listener {
    enum Kind {
        VISIT, BROKE, EXPLODED, PLACED
    }

    record Spot(String world, long block) {
    }

    record Thing(Material type, String name) {
    }

    static final class Visit {
        final long id;
        final Kind kind;
        final UUID player;
        final String name;
        final List<Spot> spots;
        /** Change in the container: below zero was taken. */
        final Map<Thing, Integer> items = new LinkedHashMap<>();
        long time;
        boolean open;

        Visit(long id, Kind kind, UUID player, String name, List<Spot> spots, long time) {
            this.id = id;
            this.kind = kind;
            this.player = player;
            this.name = name;
            this.spots = spots;
            this.time = time;
        }
    }

    /** An open container, with its contents before a click that has not been counted yet. */
    private static final class Session {
        private final Visit visit;
        private final Inventory inventory;
        private ItemStack[] before;
        private Map<Material, Integer> carried;
        private boolean dropping;

        private Session(Visit visit, Inventory inventory) {
            this.visit = visit;
            this.inventory = inventory;
        }
    }

    private static final class Reading {
        private List<Spot> spots;
        private int page;
        /** The newest visit on the first page. The pages start again when somebody opened the container since then. */
        private String newest;
        private long shown;
        private long clicked;
    }

    private static final String PATH = "container-history.";
    private static final int PER_PAGE = 6;
    private static final int SHOWN_ITEMS = 4;
    private static final int PER_CONTAINER = 100;
    private static final int LIMIT = 100_000;
    /** The same player coming back within this time continues the visit, so items that were given back cancel out. */
    private static final long SAME_VISIT = 600_000L;
    private static ContainerHistory active;

    /** Apart from the rest, because these need a running server. */
    private static final class Types {
        private static final Set<Material> CONTAINERS = EnumSet.noneOf(Material.class);
        private static final Set<Class<?>> TOOLS = Set.of(Item.class, AxeItem.class, ShovelItem.class, HoeItem.class, MaceItem.class);
        private static final List<DataComponentType> USES = List.of(
            DataComponentTypes.CONSUMABLE, DataComponentTypes.EQUIPPABLE, DataComponentTypes.KINETIC_WEAPON, DataComponentTypes.BLOCKS_ATTACKS
        );

        static {
            Set<String> others = Set.of("BARREL", "HOPPER", "DISPENSER", "DROPPER", "SMOKER", "BREWING_STAND", "CRAFTER");
            for (Material type : Material.values()) {
                String name = type.name();
                if (!type.isLegacy()
                    && type.isBlock()
                    && type != Material.ENDER_CHEST
                    && (name.endsWith("CHEST") || name.endsWith("SHULKER_BOX") || name.endsWith("FURNACE") || others.contains(name))) {
                    CONTAINERS.add(type);
                }
            }
        }
    }

    private final SpreeCorePlugin plugin;
    private final Path file;
    private final Map<Spot, List<Visit>> places = new HashMap<>();
    /** Every visit, oldest first. */
    private final ArrayDeque<Visit> visits = new ArrayDeque<>();
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, Reading> readings = new HashMap<>();
    private long nextId = 1L;
    private boolean settling;

    private ContainerHistory(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve("container-history.jsonl");
    }

    static void install(SpreeCorePlugin plugin) {
        active = new ContainerHistory(plugin);
        active.load();
        Bukkit.getPluginManager().registerEvents(active, plugin);
    }

    /** The server closes open containers only after plugins have stopped. */
    static void shutdown() {
        if (active != null) {
            for (UUID player : List.copyOf(active.sessions.keySet())) {
                active.finish(player);
            }

            active = null;
        }
    }

    private boolean on() {
        return this.plugin.getConfig().getBoolean(PATH + "enabled") && !Bukkit.getPluginManager().isPluginEnabled("SpreePractice");
    }

    private int days() {
        return Math.max(1, this.plugin.getConfig().getInt(PATH + "days"));
    }

    private long oldest() {
        return System.currentTimeMillis() - this.days() * 86_400_000L;
    }

    // Recording

    /** The one or two blocks of a container, or nothing for menus, ender chests and entities. */
    private static List<Spot> spots(Inventory inventory) {
        InventoryHolder holder = inventory.getHolder(false);
        if (holder instanceof DoubleChest chest) {
            List<Spot> both = new ArrayList<>(2);
            for (InventoryHolder side : new InventoryHolder[]{chest.getLeftSide(false), chest.getRightSide(false)}) {
                if (side instanceof Container half) {
                    both.add(spot(half.getBlock()));
                }
            }

            return both;
        }

        return holder instanceof Container container && container.isPlaced() && Types.CONTAINERS.contains(container.getType())
            ? List.of(spot(container.getBlock()))
            : List.of();
    }

    private static Spot spot(Block block) {
        return new Spot(block.getWorld().getName(), block.getBlockKey());
    }

    /** Staff who check chests unseen. */
    private static boolean unseen(Player player) {
        return player.getGameMode() == GameMode.SPECTATOR || player.getMetadata("vanished").stream().anyMatch(value -> value.asBoolean());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void opened(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player && this.on() && !unseen(player)) {
            List<Spot> spots = spots(event.getInventory());
            if (!spots.isEmpty()) {
                this.finish(player.getUniqueId());
                long now = System.currentTimeMillis();
                Visit visit = this.recent(player.getUniqueId(), spots, now);
                if (visit != null) {
                    visit.time = now;
                } else {
                    visit = new Visit(this.nextId++, Kind.VISIT, player.getUniqueId(), player.getName(), spots, now);
                    this.add(visit);
                }

                visit.open = true;
                this.sessions.put(player.getUniqueId(), new Session(visit, event.getInventory()));
            }
        }
    }

    /** The visit this player continues, unless the container was broken or placed since then. */
    private Visit recent(UUID player, List<Spot> spots, long now) {
        List<Visit> here = this.places.getOrDefault(spots.getFirst(), List.of());
        for (int index = here.size() - 1; index >= 0; index--) {
            Visit visit = here.get(index);
            if (visit.kind != Kind.VISIT) {
                return null;
            }

            if (player.equals(visit.player) && visit.spots.equals(spots)) {
                return now - visit.time < SAME_VISIT ? visit : null;
            }
        }

        return null;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void clicked(InventoryClickEvent event) {
        this.changing(event, event.getAction().name().startsWith("DROP_"));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void dragged(InventoryDragEvent event) {
        this.changing(event, false);
    }

    /**
     * What a click really moved is the difference between the contents before it and afterwards. It is counted before the
     * next click in the same container, when it closes, or in the next tick, so each change belongs to one player.
     */
    private void changing(InventoryInteractEvent event, boolean dropping) {
        Session session = this.sessions.get(event.getWhoClicked().getUniqueId());
        if (session != null) {
            this.settle(session.visit.spots);
            ItemStack[] contents = session.inventory.getContents();
            for (int slot = 0; slot < contents.length; slot++) {
                contents[slot] = contents[slot] == null ? null : contents[slot].clone();
            }

            session.before = contents;
            session.carried = carried((Player)event.getWhoClicked());
            session.dropping = dropping;
            if (!this.settling) {
                this.settling = true;
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    this.settling = false;
                    this.sessions.forEach(this::settle);
                });
            }
        }
    }

    private void settle(List<Spot> spots) {
        this.sessions.forEach((player, session) -> {
            if (session.before != null && !Collections.disjoint(session.visit.spots, spots)) {
                this.settle(player, session);
            }
        });
    }

    private void settle(UUID id, Session session) {
        ItemStack[] before = session.before;
        if (before == null) {
            return;
        }

        session.before = null;
        Map<Thing, Integer> changes = new LinkedHashMap<>();
        ItemStack[] after = session.inventory.getContents();
        for (int slot = 0; slot < Math.min(before.length, after.length); slot++) {
            if (!Objects.equals(before[slot], after[slot])) {
                count(changes, before[slot], -1);
                count(changes, after[slot], 1);
            }
        }

        changes.values().removeIf(amount -> amount == 0);
        if (changes.isEmpty()) {
            return;
        }

        // Hoppers and furnaces move single items in the same tick, so a single item must show up on the player's side.
        Player player = Bukkit.getPlayer(id);
        Map<Material, Integer> carried = player == null ? Map.of() : carried(player);
        changes.forEach((thing, amount) -> {
            int gained = carried.getOrDefault(thing.type, 0) - session.carried.getOrDefault(thing.type, 0);
            if (Math.abs(amount) > 1 || session.dropping && amount < 0 || Integer.signum(gained) == -amount) {
                merge(session.visit.items, thing, amount);
            }
        });
        session.visit.time = System.currentTimeMillis();
    }

    private static void merge(Map<Thing, Integer> items, Thing thing, int amount) {
        items.merge(thing, amount, (old, more) -> old + more == 0 ? null : old + more);
    }

    private static void count(Map<Thing, Integer> items, ItemStack item, int sign) {
        if (item != null && !item.isEmpty()) {
            items.merge(new Thing(item.getType(), name(item)), sign * item.getAmount(), Integer::sum);
        }
    }

    private static Map<Material, Integer> carried(Player player) {
        Map<Material, Integer> carried = new EnumMap<>(Material.class);
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null) {
                carried.merge(item.getType(), item.getAmount(), Integer::sum);
            }
        }

        ItemStack cursor = player.getItemOnCursor();
        carried.merge(cursor.getType(), cursor.getAmount(), Integer::sum);
        return carried;
    }

    /** A renamed item also says what it is, so dirt cannot pass for a diamond. */
    private static String name(ItemStack item) {
        String name = ChatColor.stripColor(PlainTextComponentSerializer.plainText().serialize(item.effectiveName())).strip();
        if (name.length() > 40) {
            name = name.substring(0, 40) + "...";
        }

        return item.hasData(DataComponentTypes.CUSTOM_NAME) ? name + " (" + SeasonSettings.name(item.getType().name().toLowerCase(java.util.Locale.ROOT)) + ")" : name;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void closed(InventoryCloseEvent event) {
        this.finish(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void quit(PlayerQuitEvent event) {
        this.finish(event.getPlayer().getUniqueId());
        this.readings.remove(event.getPlayer().getUniqueId());
    }

    private void finish(UUID player) {
        Session session = this.sessions.get(player);
        if (session != null) {
            this.settle(player, session);
            this.sessions.remove(player);
            session.visit.open = false;
            session.visit.time = System.currentTimeMillis();
            this.save(session.visit);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void broken(BlockBreakEvent event) {
        if (Types.CONTAINERS.contains(event.getBlock().getType()) && this.on()) {
            this.gone(event.getBlock(), Kind.BROKE, event.getPlayer().getUniqueId(), event.getPlayer().getName());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void exploded(EntityExplodeEvent event) {
        this.exploded(event.blockList(), event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void exploded(BlockExplodeEvent event) {
        this.exploded(event.blockList(), null);
    }

    private void exploded(List<Block> blocks, Entity source) {
        if (this.on()) {
            for (Block block : blocks) {
                if (Types.CONTAINERS.contains(block.getType())) {
                    UUID owner = source == null ? null : this.plugin.combat().explosiveOwner(source);
                    String name = owner == null ? null : Bukkit.getOfflinePlayer(owner).getName();
                    this.gone(block, Kind.EXPLODED, owner, name == null ? "Unknown" : name);
                }
            }
        }
    }

    private void gone(Block block, Kind kind, UUID player, String name) {
        if (block.getState(false) instanceof Container container) {
            List<Spot> spots = spots(container.getInventory());
            this.settle(spots);
            Visit visit = new Visit(this.nextId++, kind, player, name, spots.isEmpty() ? List.of(spot(block)) : spots, System.currentTimeMillis());
            Inventory inside = container instanceof Chest chest ? chest.getBlockInventory() : container.getInventory();
            for (ItemStack item : inside.getContents()) {
                count(visit.items, item, -1);
            }

            this.add(visit);
            this.save(visit);
        }
    }

    /** Tells apart what happened to an earlier container in the same place. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void placed(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (Types.CONTAINERS.contains(block.getType()) && this.on() && !this.at(List.of(spot(block))).isEmpty()) {
            Player player = event.getPlayer();
            Visit visit = new Visit(this.nextId++, Kind.PLACED, player.getUniqueId(), player.getName(), List.of(spot(block)), System.currentTimeMillis());
            this.add(visit);
            this.save(visit);
        }
    }

    // Storage

    private Set<Visit> at(List<Spot> spots) {
        Set<Visit> found = new LinkedHashSet<>();
        long oldest = this.oldest();
        for (Spot spot : spots) {
            for (Visit visit : this.places.getOrDefault(spot, List.of())) {
                if (visit.open || visit.time >= oldest) {
                    found.add(visit);
                }
            }
        }

        return found;
    }

    private void add(Visit visit) {
        this.visits.add(visit);
        for (Spot spot : visit.spots) {
            List<Visit> here = this.places.computeIfAbsent(spot, key -> new ArrayList<>(2));
            here.add(visit);
            if (here.size() > PER_CONTAINER) {
                here.removeFirst();
            }
        }

        long oldest = this.oldest();
        while (!this.visits.isEmpty() && !this.visits.peek().open && (this.visits.size() > LIMIT || this.visits.peek().time < oldest)) {
            Visit old = this.visits.remove();
            for (Spot spot : old.spots) {
                List<Visit> here = this.places.get(spot);
                if (here != null) {
                    here.remove(old);
                    if (here.isEmpty()) {
                        this.places.remove(spot);
                    }
                }
            }
        }
    }

    private void failed(Exception reason) {
        this.plugin.getLogger().warning("container-history.jsonl could not be written: " + reason.getMessage());
    }

    private void save(Visit visit) {
        SaveQueue.append(this.file, write(visit) + "\n", this::failed);
    }

    static String write(Visit visit) {
        JsonObject json = new JsonObject();
        json.addProperty("id", visit.id);
        json.addProperty("time", visit.time);
        json.addProperty("kind", visit.kind.name());
        json.addProperty("name", visit.name);
        if (visit.player != null) {
            json.addProperty("player", visit.player.toString());
        }

        json.addProperty("world", visit.spots.getFirst().world);
        JsonArray blocks = new JsonArray();
        visit.spots.forEach(spot -> blocks.add(spot.block));
        json.add("blocks", blocks);
        JsonArray items = new JsonArray();
        visit.items.forEach((thing, amount) -> {
            JsonArray item = new JsonArray();
            item.add(thing.type.name());
            item.add(thing.name);
            item.add(amount);
            items.add(item);
        });
        json.add("items", items);
        return json.toString();
    }

    static Visit read(String line) {
        JsonObject json = JsonParser.parseString(line).getAsJsonObject();
        String world = json.get("world").getAsString();
        List<Spot> spots = new ArrayList<>(2);
        for (JsonElement block : json.getAsJsonArray("blocks")) {
            spots.add(new Spot(world, block.getAsLong()));
        }

        Visit visit = new Visit(
            json.get("id").getAsLong(),
            Kind.valueOf(json.get("kind").getAsString()),
            json.has("player") ? UUID.fromString(json.get("player").getAsString()) : null,
            json.get("name").getAsString(),
            List.copyOf(spots),
            json.get("time").getAsLong()
        );
        for (JsonElement element : json.getAsJsonArray("items")) {
            JsonArray item = element.getAsJsonArray();
            Material type = Material.getMaterial(item.get(0).getAsString());
            visit.items.put(new Thing(type == null ? Material.AIR : type, item.get(1).getAsString()), item.get(2).getAsInt());
        }

        return visit;
    }

    /** A visit that was continued has several lines, and the last one counts. */
    private void load() {
        if (!Files.exists(this.file)) {
            return;
        }

        Map<Long, Visit> saved = new HashMap<>();
        int lines = 0;
        int damaged = 0;
        try (BufferedReader reader = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            for (String line; (line = reader.readLine()) != null; lines++) {
                try {
                    Visit visit = read(line);
                    saved.put(visit.id, visit);
                } catch (RuntimeException broken) {
                    // The server may have stopped in the middle of a line.
                    damaged++;
                }
            }
        } catch (IOException error) {
            this.plugin.getLogger().warning("container-history.jsonl could not be read: " + error.getMessage());
            return;
        }

        if (damaged > 0) {
            this.plugin.getLogger().warning("container-history.jsonl had " + damaged + " damaged lines, which were skipped.");
        }

        saved.values().stream().sorted(Comparator.comparingLong(visit -> visit.id)).forEach(visit -> {
            this.nextId = visit.id + 1L;
            this.add(visit);
        });
        if (this.visits.size() < lines) {
            List<Visit> kept = List.copyOf(this.visits);
            StringBuilder text = new StringBuilder();
            kept.forEach(visit -> text.append(write(visit)).append('\n'));
            byte[] bytes = text.toString().getBytes(StandardCharsets.UTF_8);
            SaveQueue.write(this.file, out -> out.write(bytes), this::failed);
        }
    }

    // Reading

    /** Blocks can still be placed against a container, and items with a use of their own keep it. */
    private static boolean free(ItemStack held) {
        return Types.TOOLS.contains(CraftMagicNumbers.getItem(held.getType()).getClass()) && Types.USES.stream().noneMatch(held::hasData);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void check(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
            || event.getHand() != EquipmentSlot.HAND
            || block == null
            || !player.isSneaking()
            || !Types.CONTAINERS.contains(block.getType())
            || !this.on()) {
            return;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.isEmpty()) {
            if (player.getInventory().getItemInOffHand().isEmpty()) {
                // Only two empty hands open a container while sneaking.
                event.setUseInteractedBlock(Result.DENY);
            }
        } else if (event.useItemInHand() == Result.DENY || !free(held)) {
            // Denied: a weapon ability used this click.
            return;
        }

        if (block.getState(false) instanceof Container container) {
            this.show(player, block, spots(container.getInventory()));
        }
    }

    private void show(Player player, Block block, List<Spot> spots) {
        long now = System.currentTimeMillis();
        Reading reading = this.readings.computeIfAbsent(player.getUniqueId(), key -> new Reading());
        boolean held = now - reading.clicked < 400L;
        reading.clicked = now;
        if (held) {
            return;
        }

        List<Visit> found = new ArrayList<>(this.at(spots));
        found.sort(Comparator.<Visit>comparingLong(visit -> visit.open ? Long.MAX_VALUE : visit.time).thenComparingLong(visit -> visit.id).reversed());
        int pages = Math.max(1, (found.size() + PER_PAGE - 1) / PER_PAGE);
        String newest = found.isEmpty() ? "" : found.getFirst().id + " " + found.getFirst().time;
        reading.page = spots.equals(reading.spots) && newest.equals(reading.newest) && now - reading.shown < 20_000L ? (reading.page + 1) % pages : 0;
        reading.spots = spots;
        reading.newest = newest;
        reading.shown = now;
        String title = SeasonSettings.name(block.getType().name().toLowerCase(java.util.Locale.ROOT));
        TextComponent.Builder text = Component.text()
            .append(legacy("§9§m" + " ".repeat(8) + "§r §b§l" + title.toUpperCase(java.util.Locale.ROOT) + " HISTORY §r§9§m" + " ".repeat(8)));
        if (found.isEmpty()) {
            text.append(legacy("\n§7Nothing recorded here in the last §f" + this.days() + (this.days() == 1 ? " day" : " days") + "§7."));
        }

        for (Visit visit : found.subList(reading.page * PER_PAGE, Math.min(found.size(), (reading.page + 1) * PER_PAGE))) {
            text.append(line(visit, player, now));
        }

        if (pages > 1) {
            text.append(legacy("\n§8Page " + (reading.page + 1) + "/" + pages + ". §7Shift + right-click again for "
                + (reading.page + 1 == pages ? "the newest." : "older ones.")));
        }

        player.sendMessage(text.build());
    }

    private static Component line(Visit visit, Player reader, long now) {
        String who = "\n§f" + visit.name + (reader.getUniqueId().equals(visit.player) ? " §7(you)" : "");
        String when = " §8- §7" + (visit.open ? "§einside now" : ago(now - visit.time));
        if (visit.kind == Kind.PLACED) {
            return legacy(who + " §7placed it" + when);
        }

        if (visit.kind != Kind.VISIT) {
            String did = visit.kind == Kind.BROKE ? who + " §cbroke it" : visit.player == null ? "\n§cAn explosion destroyed it" : who + " §cblew it up";
            return legacy(did + when).append(visit.items.isEmpty() ? legacy("\n  §8it was empty") : items(visit, true, "§cwith "));
        }

        Component line = legacy(who + when + (visit.items.isEmpty() ? " §8- took nothing" : ""));
        return line.append(items(visit, true, "§ctook ")).append(items(visit, false, "§aput in "));
    }

    private static Component items(Visit visit, boolean taken, String label) {
        List<String> all = visit.items.entrySet()
            .stream()
            .filter(entry -> entry.getValue() < 0 == taken)
            .sorted(Comparator.comparingInt(entry -> -Math.abs(entry.getValue())))
            .map(entry -> "§f" + Math.abs(entry.getValue()) + " " + entry.getKey().name)
            .toList();
        if (all.isEmpty()) {
            return Component.empty();
        }

        int hidden = all.size() - SHOWN_ITEMS;
        Component line = legacy("\n  " + label + String.join("§7, ", all.subList(0, Math.min(SHOWN_ITEMS, all.size()))) + (hidden > 0 ? " §7+" + hidden + " more" : ""));
        return hidden > 0 ? line.hoverEvent(HoverEvent.showText(legacy(String.join("\n", all.subList(0, Math.min(40, all.size())))))) : line;
    }

    static String ago(long millis) {
        long minutes = millis / 60_000L;
        long amount = minutes < 60L ? minutes : minutes < 1440L ? minutes / 60L : minutes / 1440L;
        String unit = minutes < 60L ? "minute" : minutes < 1440L ? "hour" : "day";
        return minutes < 1L ? "just now" : amount + " " + unit + (amount == 1L ? "" : "s") + " ago";
    }

    private static Component legacy(String text) {
        return LegacyComponentSerializer.legacySection().deserialize(text);
    }
}
