package dev.howluma.spreecore;

import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.scheduler.BukkitTask;

public final class PrivilegeLock206 implements Listener, AutoCloseable {
    private static final String NAMESPACE = "spreecore";
    private static final String GROUP_PREFIX = "privilege_lock206/";
    private static final int LOCK_TICKS = 72000;
    private static final int REPAIR_INTERVAL = 10;
    private static final ItemStack EMPTY = new ItemStack(Material.AIR);
    private final SpreeCorePlugin plugin;
    private final PrivilegeLock206.Packets packets;
    private final Map<UUID, PrivilegeLock206.ViewState> viewers = new HashMap<>();
    private BukkitTask task;
    private boolean closed;
    private long ticks;

    private PrivilegeLock206(SpreeCorePlugin plugin, PrivilegeLock206.Packets packets) {
        this.plugin = plugin;
        this.packets = packets;
    }

    public static PrivilegeLock206 install(SpreeCorePlugin plugin) {
        PrivilegeLock206.Packets packets;
        try {
            packets = new PrivilegeLock206.Packets();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            plugin.getLogger()
                .log(
                    Level.SEVERE,
                    "Privilege lock visuals could not initialize. Paper 1.21.11 packet bindings are required; native privilege restrictions remain active.",
                    error
                );
            return new PrivilegeLock206(plugin, null);
        }

        PrivilegeLock206 result = new PrivilegeLock206(plugin, packets);
        Bukkit.getPluginManager().registerEvents(result, plugin);
        result.task = Bukkit.getScheduler().runTaskTimer(plugin, result::tick, 1L, 1L);
        plugin.getLogger().info("Privilege lock visuals enabled (client-only cooldown groups).");
        return result;
    }

    private void tick() {
        if (!this.closed && this.packets != null) {
            this.ticks++;

            for (Player player : Bukkit.getOnlinePlayers()) {
                try {
                    this.refresh(player);
                } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
                    this.plugin
                        .getLogger()
                        .log(
                            Level.SEVERE,
                            "Privilege lock visuals stopped after a packet error; restoring real inventories and cooldowns. Native privilege restrictions remain active.",
                            error
                        );
                    this.close();
                    return;
                }
            }

            this.viewers.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        }
    }

    private void refresh(Player player) throws ReflectiveOperationException {
        if (player.getGameMode() == GameMode.CREATIVE) {
            this.spree219$clearCreativeProjection(player);
        } else {
            PrivilegeLock206.ViewState state = this.viewers
                .computeIfAbsent(player.getUniqueId(), unused -> new PrivilegeLock206.ViewState());
            int privileges = 0;

            for (PrivilegeLock206.Privilege privilege : PrivilegeLock206.Privilege.values()) {
                if (this.plugin.progression().hasPrivilege(player, privilege.id)) {
                    privileges |= 1 << privilege.ordinal();
                }
            }

            PrivilegeLock206.Packets.View connection = this.packets.view(player);
            state.pendingMenuId = connection.menuId;
            boolean newMenu = state.menuId != connection.menuId;
            boolean var20 = state.dirty
                || state.privileges != privileges
                || newMenu
                || this.spreePerf$phase(player) % 10L == 0L;
            if (var20 || this.spreePerf$phase(player) % 5L == 0L) {
                Set<NamespacedKey> groups = new LinkedHashSet<>();
                Set<NamespacedKey> actualGroups = new LinkedHashSet<>();
                Map<Integer, PrivilegeLock206.Projection> inventory = new LinkedHashMap<>();
                ItemStack[] contents = player.getInventory().getContents();

                for (int slot = 0; slot < contents.length; slot++) {
                    PrivilegeLock206.Projection old = state.inventory.get(slot);
                    PrivilegeLock206.Projection next = projection(contents[slot], privileges, old);
                    if (next != null) {
                        inventory.put(slot, next);
                        groups.add(next.visualGroup);
                        actualGroups.add(next.actualGroup);
                        if (var20 || next != old) {
                            state.pendingInventory.add(slot);
                            state.pendingActualGroups.add(next.actualGroup);
                            this.packets.inventory(connection, slot, next.visible);
                        }
                    } else if (old != null) {
                        this.packets.inventory(connection, slot, contents[slot]);
                    }
                }

                InventoryView view = player.getOpenInventory();
                Map<Integer, PrivilegeLock206.Projection> top = new LinkedHashMap<>();
                int topSize = Math.min(view.getTopInventory().getSize(), view.countSlots());

                for (int slot = 0; slot < topSize; slot++) {
                    ItemStack actual = view.getItem(slot);
                    PrivilegeLock206.Projection old = newMenu ? null : state.top.get(slot);
                    PrivilegeLock206.Projection next = projection(actual, privileges, old);
                    if (next != null) {
                        top.put(slot, next);
                        groups.add(next.visualGroup);
                        actualGroups.add(next.actualGroup);
                        if (var20 || next != old) {
                            state.pendingTop.add(slot);
                            state.pendingActualGroups.add(next.actualGroup);
                            this.packets.container(connection, slot, next.visible);
                        }
                    } else if (old != null) {
                        this.packets.container(connection, slot, actual);
                    }
                }

                PrivilegeLock206.Projection cursor = projection(view.getCursor(), privileges, state.cursor);
                if (cursor != null) {
                    groups.add(cursor.visualGroup);
                    actualGroups.add(cursor.actualGroup);
                    if (var20 || cursor != state.cursor) {
                        state.pendingCursor = true;
                        state.pendingActualGroups.add(cursor.actualGroup);
                        this.packets.cursor(connection, cursor.visible);
                    }
                } else if (state.cursor != null) {
                    this.packets.cursor(connection, view.getCursor());
                }

                for (NamespacedKey group : state.actualGroups) {
                    if (!actualGroups.contains(group)) {
                        this.packets.cooldown(connection, group, player.getCooldown(group));
                    }
                }

                for (NamespacedKey group : state.groups) {
                    if (!groups.contains(group)) {
                        this.packets.cooldown(connection, group, 0);
                    }
                }

                for (NamespacedKey group : groups) {
                    if (var20 || !state.groups.contains(group)) {
                        state.pendingGroups.add(group);
                        this.packets.cooldown(connection, group, 72000);
                    }
                }

                state.inventory = inventory;
                state.top = top;
                state.cursor = cursor;
                state.groups = groups;
                state.actualGroups = actualGroups;
                state.privileges = privileges;
                state.menuId = connection.menuId;
                state.dirty = false;
                state.pendingInventory.clear();
                state.pendingTop.clear();
                state.pendingCursor = false;
                state.pendingGroups.clear();
                state.pendingActualGroups.clear();
            }
        }
    }

    static PrivilegeLock206.Projection projection(ItemStack item, int privileges, PrivilegeLock206.Projection previous) {
        PrivilegeLock206.Privilege required = requiredPrivilege(item);
        if (required == null || (privileges & 1 << required.ordinal()) != 0) {
            return null;
        }

        if (previous != null && previous.privilege == required && previous.original.equals(item)) {
            return previous;
        }

        ItemStack original = removeProjection(item);
        ItemStack visible = original.clone();
        ItemMeta meta = visible.getItemMeta();
        PrivilegeLock206.Cooldown originalCooldown = PrivilegeLock206.Cooldown.capture(meta);
        NamespacedKey actualGroup = originalCooldown.group == null ? original.getType().getKey() : originalCooldown.group;
        NamespacedKey visualGroup = projectionGroup(required, originalCooldown);
        UseCooldownComponent component = meta.getUseCooldown();
        component.setCooldownSeconds(originalCooldown.present ? originalCooldown.seconds : 1.0F);
        component.setCooldownGroup(visualGroup);
        meta.setUseCooldown(component);
        visible.setItemMeta(meta);
        return new PrivilegeLock206.Projection(required, original.clone(), visible, actualGroup, visualGroup);
    }

    static PrivilegeLock206.Privilege requiredPrivilege(ItemStack item) {
        if (SpreeUpdate220.isTnt(item)) {
            return PrivilegeLock206.Privilege.TNT_USER;
        }

        if (spreePerf$isFaultline(item)) {
            return null;
        }

        if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
            return switch (item.getType()) {
                case TNT_MINECART -> PrivilegeLock206.Privilege.DEMOLITIONIST;
                case MACE -> PrivilegeLock206.Privilege.MACE_WIELDER;
                case NETHERITE_SWORD, NETHERITE_AXE, NETHERITE_PICKAXE, NETHERITE_HOE, NETHERITE_SHOVEL, NETHERITE_SPEAR -> PrivilegeLock206.Privilege.NETHERITE_SPECIALIST;
                case TOTEM_OF_UNDYING -> PrivilegeLock206.Privilege.LAST_STAND;
                case ENCHANTED_GOLDEN_APPLE -> PrivilegeLock206.Privilege.FORBIDDEN_FRUIT;
                case POTION, SPLASH_POTION, LINGERING_POTION -> isTurtleMaster(item)
                    ? PrivilegeLock206.Privilege.TURTLE_MASTER
                    : null;
                default -> null;
            };
        } else {
            return null;
        }
    }

    public static boolean isTurtleMaster(ItemStack item) {
        if (item != null
            && (
                item.getType() == Material.POTION
                    || item.getType() == Material.SPLASH_POTION
                    || item.getType() == Material.LINGERING_POTION
            )
            && item.getItemMeta() instanceof PotionMeta meta) {
            PotionType type = meta.getBasePotionType();
            if (type != PotionType.TURTLE_MASTER
                && type != PotionType.LONG_TURTLE_MASTER
                && type != PotionType.STRONG_TURTLE_MASTER) {
                boolean resistance = false;
                boolean slowness = false;

                for (PotionEffect effect : meta.getCustomEffects()) {
                    resistance |= effect.getType().equals(PotionEffectType.RESISTANCE);
                    slowness |= effect.getType().equals(PotionEffectType.SLOWNESS);
                }

                return resistance && slowness;
            } else {
                return true;
            }
        } else {
            return false;
        }
    }

    static NamespacedKey projectionGroup(PrivilegeLock206.Privilege privilege, PrivilegeLock206.Cooldown cooldown) {
        String suffix = !cooldown.present
            ? "n"
            : "c/"
                + Integer.toHexString(Float.floatToIntBits(cooldown.seconds))
                + "/"
                + (cooldown.group == null ? "n" : "g/" + cooldown.group.getNamespace() + "/" + cooldown.group.getKey());
        return new NamespacedKey("spreecore", "privilege_lock206/" + privilege.id + "/" + suffix);
    }

    static PrivilegeLock206.Cooldown decodeProjection(NamespacedKey group) {
        if (group != null && "spreecore".equals(group.getNamespace()) && group.getKey().startsWith("privilege_lock206/")) {
            String[] parts = group.getKey().substring("privilege_lock206/".length()).split("/", 7);
            boolean known = false;

            for (PrivilegeLock206.Privilege privilege : PrivilegeLock206.Privilege.values()) {
                known |= privilege.id.equals(parts[0]);
            }

            if (!known || parts.length < 2) {
                return null;
            }

            if (parts.length == 2 && parts[1].equals("n")) {
                return new PrivilegeLock206.Cooldown(false, 0.0F, null);
            }

            if (parts.length >= 4 && parts[1].equals("c")) {
                try {
                    float seconds = Float.intBitsToFloat(Integer.parseUnsignedInt(parts[2], 16));
                    if (!Float.isFinite(seconds) || seconds <= 0.0F) {
                        return null;
                    }

                    if (parts.length == 4 && parts[3].equals("n")) {
                        return new PrivilegeLock206.Cooldown(true, seconds, null);
                    }

                    if (parts.length >= 6 && parts[3].equals("g")) {
                        String path = parts[5] + (parts.length == 7 ? "/" + parts[6] : "");
                        return new PrivilegeLock206.Cooldown(true, seconds, new NamespacedKey(parts[4], path));
                    }
                } catch (IllegalArgumentException var7) {
                }

                return null;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    static ItemStack removeProjection(ItemStack item) {
        if (item != null && !item.getType().isAir() && item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (!meta.hasUseCooldown()) {
                return item;
            }

            PrivilegeLock206.Cooldown original = decodeProjection(meta.getUseCooldown().getCooldownGroup());
            if (original == null) {
                return item;
            }

            ItemStack clean = item.clone();
            if (!original.present) {
                meta.setUseCooldown(null);
            } else {
                UseCooldownComponent component = meta.getUseCooldown();
                component.setCooldownSeconds(original.seconds);
                component.setCooldownGroup(original.group);
                meta.setUseCooldown(component);
            }

            clean.setItemMeta(meta);
            return clean;
        } else {
            return item;
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void creative(InventoryCreativeEvent event) {
        ItemStack requested = event.getCursor();
        ItemStack restored = removeProjection(requested);
        if (restored != requested) {
            event.setCursor(restored);
        }

        this.dirty(event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void click(InventoryClickEvent event) {
        this.dirty(event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void drag(InventoryDragEvent event) {
        this.dirty(event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void open(InventoryOpenEvent event) {
        this.dirty(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void inventoryClose(InventoryCloseEvent event) {
        this.dirty(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void slot(PlayerInventorySlotChangeEvent event) {
        this.dirty(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        this.dirty(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void respawn(PlayerRespawnEvent event) {
        this.dirty(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void world(PlayerChangedWorldEvent event) {
        this.dirty(event.getPlayer());
    }

    private void dirty(HumanEntity player) {
        PrivilegeLock206.ViewState state = this.viewers.get(player.getUniqueId());
        if (state != null) {
            state.dirty = true;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void quit(PlayerQuitEvent event) {
        PrivilegeLock206.ViewState state = this.viewers.remove(event.getPlayer().getUniqueId());
        if (state != null) {
            this.restore(event.getPlayer(), state);
        }
    }

    private void restore(Player player, PrivilegeLock206.ViewState state) {
        if (this.packets != null) {
            try {
                PrivilegeLock206.Packets.View connection = this.packets.view(player);
                Set<NamespacedKey> groups = new LinkedHashSet<>(state.groups);
                groups.addAll(state.pendingGroups);

                for (NamespacedKey group : groups) {
                    this.packets.cooldown(connection, group, 0);
                }

                Set<NamespacedKey> actualGroups = new LinkedHashSet<>(state.actualGroups);
                actualGroups.addAll(state.pendingActualGroups);

                for (NamespacedKey group : actualGroups) {
                    this.packets.cooldown(connection, group, player.getCooldown(group));
                }

                Set<Integer> inventory = new LinkedHashSet<>(state.inventory.keySet());
                inventory.addAll(state.pendingInventory);

                for (int slot : inventory) {
                    this.packets.inventory(connection, slot, player.getInventory().getItem(slot));
                }

                InventoryView view = player.getOpenInventory();
                Set<Integer> top = new LinkedHashSet<>();
                if (state.menuId == connection.menuId) {
                    top.addAll(state.top.keySet());
                }

                if (state.pendingMenuId == connection.menuId) {
                    top.addAll(state.pendingTop);
                }

                for (int slot : top) {
                    if (slot < view.countSlots()) {
                        this.packets.container(connection, slot, view.getItem(slot));
                    }
                }

                if (state.cursor != null || state.pendingCursor) {
                    this.packets.cursor(connection, view.getCursor());
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
                this.plugin
                    .getLogger()
                    .log(
                        Level.WARNING,
                        "Could not restore privilege lock client state for "
                            + player.getName()
                            + "; reconnecting clears the presentation. Server item data is unchanged.",
                        error
                    );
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

            for (Entry<UUID, PrivilegeLock206.ViewState> entry : this.viewers.entrySet()) {
                Player player = Bukkit.getPlayer(entry.getKey());
                if (player != null) {
                    this.restore(player, entry.getValue());
                }
            }

            this.viewers.clear();
        }
    }

    private void spree219$clearCreativeProjection(Player var1) {
        PrivilegeLock206.ViewState var2 = this.viewers.remove(var1.getUniqueId());
        if (var2 != null) {
            this.restore(var1, var2);
        }
    }

    private long spreePerf$phase(Player var1) {
        return this.ticks + (var1.getUniqueId().hashCode() & 2147483647);
    }

    private static boolean spreePerf$isFaultline(ItemStack var0) {
        return var0 != null && var0.getType() == Material.MACE ? LegendaryRepair217.faultline(var0) : false;
    }

    record Cooldown(boolean present, float seconds, NamespacedKey group) {
        static PrivilegeLock206.Cooldown capture(ItemMeta meta) {
            if (!meta.hasUseCooldown()) {
                return new PrivilegeLock206.Cooldown(false, 0.0F, null);
            }

            UseCooldownComponent component = meta.getUseCooldown();
            return new PrivilegeLock206.Cooldown(true, component.getCooldownSeconds(), component.getCooldownGroup());
        }
    }

    private static final class Packets {
        final Method playerHandle;
        final Field connection;
        final Method send;
        final Method nativeKey;
        final Method nativeItem;
        final Field containerMenu;
        final Field containerId;
        final Method stateId;
        final Constructor<?> cooldown;
        final Constructor<?> inventory;
        final Constructor<?> container;
        final Constructor<?> cursor;

        Packets() throws ReflectiveOperationException {
            Class<?> craftPlayer = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer");
            Class<?> serverPlayer = Class.forName("net.minecraft.server.level.ServerPlayer");
            Class<?> menu = Class.forName("net.minecraft.world.inventory.AbstractContainerMenu");
            Class<?> nativeStack = Class.forName("net.minecraft.world.item.ItemStack");
            Class<?> packet = Class.forName("net.minecraft.network.protocol.Packet");
            this.playerHandle = craftPlayer.getMethod("getHandle");
            this.connection = serverPlayer.getField("connection");
            this.send = Class.forName("net.minecraft.server.network.ServerCommonPacketListenerImpl").getMethod("send", packet);
            this.nativeKey = Class.forName("org.bukkit.craftbukkit.util.CraftNamespacedKey")
                .getMethod("toMinecraft", NamespacedKey.class);
            this.nativeItem = Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack")
                .getMethod("asNMSCopy", ItemStack.class);
            this.containerMenu = serverPlayer.getField("containerMenu");
            this.containerId = menu.getField("containerId");
            this.stateId = menu.getMethod("getStateId");
            this.cooldown = Class.forName("net.minecraft.network.protocol.game.ClientboundCooldownPacket")
                .getConstructor(this.nativeKey.getReturnType(), int.class);
            this.inventory = Class.forName("net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket")
                .getConstructor(int.class, nativeStack);
            this.container = Class.forName("net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket")
                .getConstructor(int.class, int.class, int.class, nativeStack);
            this.cursor = Class.forName("net.minecraft.network.protocol.game.ClientboundSetCursorItemPacket")
                .getConstructor(nativeStack);
            Object empty = this.nativeItem.invoke(null, PrivilegeLock206.EMPTY);
            this.cooldown.newInstance(this.nativeKey.invoke(null, NamespacedKey.minecraft("air")), 0);
            this.inventory.newInstance(0, empty);
            this.container.newInstance(0, 0, 0, empty);
            this.cursor.newInstance(empty);
        }

        PrivilegeLock206.Packets.View view(Player player) throws ReflectiveOperationException {
            Object handle = this.playerHandle.invoke(player);
            Object menu = this.containerMenu.get(handle);
            return new PrivilegeLock206.Packets.View(
                this.connection.get(handle), this.containerId.getInt(menu), ((Number)this.stateId.invoke(menu)).intValue()
            );
        }

        void cooldown(PrivilegeLock206.Packets.View view, NamespacedKey group, int ticks) throws ReflectiveOperationException {
            this.send
                .invoke(view.connection, this.cooldown.newInstance(this.nativeKey.invoke(null, group), Math.max(0, ticks)));
        }

        void inventory(PrivilegeLock206.Packets.View view, int slot, ItemStack item) throws ReflectiveOperationException {
            this.send
                .invoke(
                    view.connection,
                    this.inventory
                        .newInstance(slot, this.nativeItem.invoke(null, item == null ? PrivilegeLock206.EMPTY : item))
                );
        }

        void container(PrivilegeLock206.Packets.View view, int slot, ItemStack item) throws ReflectiveOperationException {
            this.send
                .invoke(
                    view.connection,
                    this.container
                        .newInstance(
                            view.menuId,
                            view.stateId,
                            slot,
                            this.nativeItem.invoke(null, item == null ? PrivilegeLock206.EMPTY : item)
                        )
                );
        }

        void cursor(PrivilegeLock206.Packets.View view, ItemStack item) throws ReflectiveOperationException {
            this.send
                .invoke(
                    view.connection,
                    this.cursor.newInstance(this.nativeItem.invoke(null, item == null ? PrivilegeLock206.EMPTY : item))
                );
        }

        private record View(Object connection, int menuId, int stateId) {
        }
    }

    enum Privilege {
        DEMOLITIONIST("demolitionist"),
        MACE_WIELDER("mace_wielder"),
        NETHERITE_SPECIALIST("netherite_specialist"),
        TURTLE_MASTER("turtle_master"),
        FORBIDDEN_FRUIT("forbidden_fruit"),
        LAST_STAND("last_stand"),
        TNT_USER("tnt_user");

        final String id;

        Privilege(String id) {
            this.id = id;
        }
    }

    record Projection(
        PrivilegeLock206.Privilege privilege,
        ItemStack original,
        ItemStack visible,
        NamespacedKey actualGroup,
        NamespacedKey visualGroup
    ) {
    }

    private static final class ViewState {
        Map<Integer, PrivilegeLock206.Projection> inventory = Map.of();
        Map<Integer, PrivilegeLock206.Projection> top = Map.of();
        PrivilegeLock206.Projection cursor;
        Set<NamespacedKey> groups = Set.of();
        Set<NamespacedKey> actualGroups = Set.of();
        int privileges = -1;
        int menuId = -1;
        boolean dirty = true;
        final Set<Integer> pendingInventory = new LinkedHashSet<>();
        final Set<Integer> pendingTop = new LinkedHashSet<>();
        final Set<NamespacedKey> pendingGroups = new LinkedHashSet<>();
        final Set<NamespacedKey> pendingActualGroups = new LinkedHashSet<>();
        int pendingMenuId = -1;
        boolean pendingCursor;
    }
}
