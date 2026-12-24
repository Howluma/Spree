package dev.howluma.spreecore;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.ChannelPromise;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent.Cause;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import net.minecraft.network.PacketProcessor;
import net.minecraft.network.protocol.PacketType;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerGamePacketListener;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class SpearTntAssist implements Listener {
    private static final String HANDLER = "spreecore_spear_tnt_2130";
    private static SpearTntAssist live;
    private final JavaPlugin plugin;
    private final SpearTntAssist.Bridge bridge;
    private final Map<UUID, Channel> channels = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> clientViewMasks = new ConcurrentHashMap<>();
    private final Set<UUID> resyncNeeded = ConcurrentHashMap.newKeySet();
    private volatile boolean clientInput = true;
    private final Map<UUID, SpearTntAssist.Window> windows = new HashMap<>();
    private final Map<UUID, SpearTntAssist.ChargeUse> chargeUses = new HashMap<>();
    private final Map<UUID, Integer> lastBoost = new HashMap<>();
    private final Set<UUID> failedChannels = new HashSet<>();
    private final Map<UUID, SpearTntAssist.Pending> pending = new HashMap<>();
    private final Map<UUID, Deque<SpearTntAssist.Aim>> recentAim = new HashMap<>();
    private final Map<UUID, Integer> lastStab = new HashMap<>();
    private final Map<UUID, Integer> lastManual = new HashMap<>();
    private final Map<UUID, SpearTntAssist.ArmAttempt> armAttempts = new HashMap<>();
    private final Map<UUID, Integer> standaloneNative = new HashMap<>();
    private final Map<SpearTntAssist.HitKey, SpearTntAssist.Hit> tntHits = new HashMap<>();
    private SpearTntAssist.StabContext active;
    private boolean manualEvent;
    private BukkitTask task;
    private volatile boolean running = true;
    private volatile boolean enabled = true;
    private boolean warned;

    private SpearTntAssist(JavaPlugin var1) throws ReflectiveOperationException {
        this.plugin = var1;
        SpearTntAssist.Bridge var2 = null;

        try {
            var2 = new SpearTntAssist.Bridge();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError var4) {
            var1.getLogger()
                .log(Level.WARNING, "SpreeCore: native spear bridge unavailable; TNT arm-swing fallback remains active.", var4);
        }

        this.bridge = var2;
    }

    public static void install(JavaPlugin var0) {
        try {
            if (live != null) {
                shutdown();
            }

            SpearTntAssist var1 = new SpearTntAssist(var0);
            live = var1;
            Bukkit.getPluginManager().registerEvents(var1, var0);
            var1.tick();
            var1.task = Bukkit.getScheduler().runTaskTimer(var0, var1::tick, 1L, 1L);
            var0.getLogger()
                .info(
                    "SpreeCore: spear-only TNT hit assistance, flicks, displacement, and sword/wind-charge-to-spear swap support loaded (Paper 1.21.11)."
                );
        } catch (ReflectiveOperationException | RuntimeException | LinkageError var2) {
            shutdown();
            var0.getLogger()
                .log(Level.WARNING, "SpreeCore: spear TNT assist unavailable; vanilla spear behavior retained.", var2);
        }
    }

    public static void shutdown() {
        SpearTntAssist var0 = live;
        live = null;
        if (var0 != null) {
            var0.running = false;
            if (var0.task != null) {
                var0.task.cancel();
            }

            for (SpearTntAssist.Window var2 : new ArrayList<>(var0.windows.values())) {
                var0.clear(var2.player());
            }

            for (Channel var4 : var0.channels.values()) {
                var0.detach(var4);
            }

            var0.channels.clear();
            var0.clientViewMasks.clear();
            var0.resyncNeeded.clear();
            var0.chargeUses.clear();
            var0.lastBoost.clear();
            var0.pending.clear();
            var0.recentAim.clear();
            var0.lastStab.clear();
            var0.lastManual.clear();
            var0.armAttempts.clear();
            var0.standaloneNative.clear();
            var0.tntHits.clear();
        }
    }

    private void warn(Throwable var1) {
        if (!this.warned) {
            this.warned = true;
            this.plugin
                .getLogger()
                .log(Level.WARNING, "SpreeCore spear assist: failed safely; check Paper version and packet plugins.", var1);
        }
    }

    private boolean bool(String var1, boolean var2) {
        return this.plugin.getConfig().getBoolean("spear-tnt-assist." + var1, var2);
    }

    private int integer(String var1, int var2, int var3, int var4) {
        return Math.max(var3, Math.min(var4, this.plugin.getConfig().getInt("spear-tnt-assist." + var1, var2)));
    }

    private double margin() {
        return SpearAssistMath.clamp(
            this.plugin.getConfig().getDouble("spear-tnt-assist.extra-hitbox-margin", 0.65), 0.0, 0.85, 0.65
        );
    }

    private double groundMargin(double var1) {
        return Math.max(
            var1,
            SpearAssistMath.clamp(
                this.plugin.getConfig().getDouble("spear-tnt-assist.ground-hitbox-margin", 0.9), 0.0, 1.1, 0.9
            )
        );
    }

    private double groundLift() {
        return SpearAssistMath.clamp(this.plugin.getConfig().getDouble("spear-tnt-assist.ground-lift", 0.16), 0.0, 0.25, 0.16);
    }

    private int groundGrace() {
        return this.integer("ground-flick-grace-ticks", 3, 0, 4);
    }

    private int lookback() {
        return this.integer("ground-flick-lookback-ticks", 3, 0, 4);
    }

    private void debug(String var1) {
        if (this.bool("debug", false)) {
            this.plugin.getLogger().info("[SpearTntAssist] " + var1);
        }
    }

    private static boolean sword(ItemStack var0) {
        return var0 != null && var0.getType().name().endsWith("_SWORD");
    }

    private boolean swordSwapEnabled() {
        return this.bool("sword-to-spear-swap-assist", true);
    }

    private boolean windSwapEnabled() {
        return this.bool("wind-charge-to-spear-swap-assist", true);
    }

    private static boolean windCharge(ItemStack var0) {
        return var0 != null && var0.getType() == Material.WIND_CHARGE;
    }

    private boolean eligibleOrigin(SpearTntAssist.Window var1, ItemStack var2) {
        if (spear(var2)) {
            switch (var1.origin()) {
                case SWORD:
                    if (this.swordSwapEnabled()) {
                        return true;
                    }
                    break;
                case WIND_CHARGE:
                    if (this.windSwapEnabled()) {
                        return true;
                    }
                    break;
                case OTHER:
                    if (wood(var2) && this.bool("wooden-spear-swap-assist", true)) {
                        return true;
                    }
                    break;
                default:
                    throw new MatchException(null, null);
            }
        }

        return false;
    }

    private boolean manualReady(Player var1, int var2) {
        return var2 - this.lastManual.getOrDefault(var1.getUniqueId(), var2 - 1000)
            >= this.integer("min-assisted-jab-interval-ticks", 10, 5, 40);
    }

    private void markManual(Player var1) {
        this.lastManual.put(var1.getUniqueId(), Bukkit.getCurrentTick());
    }

    private void clearHistory(Player var1) {
        WoodenSpearPvP.clear(var1);
        UUID var2 = var1.getUniqueId();
        this.recentAim.remove(var2);
        this.chargeUses.remove(var2);
        this.armAttempts.remove(var2);
        this.lastStab.remove(var2);
        this.lastManual.remove(var2);
        this.standaloneNative.remove(var2);
    }

    private void remember(Player var1, Location var2) {
        if (this.running && this.enabled && this.lookback() != 0 && playable(var1)) {
            int var3 = Bukkit.getCurrentTick();
            Deque var4 = this.recentAim.computeIfAbsent(var1.getUniqueId(), var0 -> new ArrayDeque<>());

            while (!var4.isEmpty() && var3 - ((SpearTntAssist.Aim)var4.peekFirst()).tick() > this.lookback()) {
                var4.removeFirst();
            }

            SpearTntAssist.Aim var5 = (SpearTntAssist.Aim)var4.peekLast();
            if (var5 == null
                || var5.world() != var1.getWorld()
                || var5.tick() != var3
                || SpearAssistMath.aimChanged(xyz(var5.eye().getDirection()), xyz(var2.getDirection()))) {
                var4.addLast(new SpearTntAssist.Aim(var1.getWorld(), var2, var3));

                while (var4.size() > 8) {
                    var4.removeFirst();
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void movedLook(PlayerMoveEvent var1) {
        Player var2 = var1.getPlayer();
        Location var3 = var1.getFrom();
        if (var3.getWorld() == var2.getWorld()) {
            this.remember(var2, var3.clone().add(0.0, var2.getEyeHeight(), 0.0));
        }
    }

    static boolean anySpear(ItemStack var0) {
        return var0 != null && var0.getType().name().endsWith("_SPEAR");
    }

    private static boolean wood(ItemStack var0) {
        return var0 != null && CombatTuning241.assistedSpear(var0.getType());
    }

    private static boolean playable(Player var0) {
        return var0.isOnline() && !var0.isDead() && var0.getGameMode() != GameMode.SPECTATOR;
    }

    private double strength(int var1) {
        double var2 = SpearAssistMath.clamp(
            this.plugin.getConfig().getDouble("spear-tnt-assist.base-knockback", 0.5), 0.05, 1.5, 0.5
        );
        double var4 = SpearAssistMath.clamp(
            this.plugin.getConfig().getDouble("spear-tnt-assist.knockback-per-level", 0.35), 0.0, 0.75, 0.35
        );
        return Math.min(2.5, var2 + Math.max(0, Math.min(var1, 5)) * var4);
    }

    private static int knockback(ItemStack var0) {
        return var0.getEnchantmentLevel(Enchantment.KNOCKBACK);
    }

    private void cancelPending(Player var1) {
        this.pending.remove(var1.getUniqueId());
    }

    private int desiredClientMask(Player var1, int var2) {
        if (this.running
            && this.enabled
            && this.clientInput
            && playable(var1)
            && var1.getGameMode() != GameMode.CREATIVE
            && var2 >= 0
            && var2 <= 8) {
            UUID var3 = var1.getUniqueId();
            int var4 = Bukkit.getCurrentTick();
            ItemStack var5 = var1.getInventory().getItem(var2);
            if (spear(var5)) {
                SpearTntAssist.Window var13 = this.windows.get(var3);
                return var13 != null && var13.slot() == var2 && var4 - var13.until() < 0 && this.eligibleOrigin(var13, var5)
                    ? 1 << var2
                    : 0;
            }

            SpearTntAssist.ChargeUse var6 = this.chargeUses.get(var3);
            boolean var7 = sword(var5) && this.swordSwapEnabled();
            boolean var8 = this.windSwapEnabled()
                && (
                    windCharge(var5)
                        || (var5 == null || var5.getType() == Material.AIR)
                            && var6 != null
                            && var6.world() == var1.getWorld()
                            && var6.slot() == var2
                            && var4 - var6.until() < 0
                );
            boolean var9 = false;
            if (!var7 && !var8 && !sword(var5) && !anySpear(var5) && this.bool("wooden-spear-swap-assist", true)) {
                AttributeInstance var10 = var1.getAttribute(Attribute.ATTACK_SPEED);
                var9 = var10 != null
                    && SpearAssistMath.ready(
                        var10.getValue(),
                        var1.getAttackCooldown(),
                        var4 - this.lastBoost.getOrDefault(var3, var4 - 1000),
                        this.integer("min-assisted-jab-interval-ticks", 10, 5, 40)
                    );
            }

            int var14 = 0;
            if (var7 || var8 || var9) {
                for (int var11 = 0; var11 < 9; var11++) {
                    if (var11 != var2) {
                        ItemStack var12 = var1.getInventory().getItem(var11);
                        if (!var7 && !var8 ? wood(var12) : spear(var12)) {
                            var14 |= 1 << var11;
                        }
                    }
                }
            }

            return var14;
        } else {
            return 0;
        }
    }

    private void refreshClientView(Player var1, int var2) {
        UUID var3 = var1.getUniqueId();
        int var4 = this.desiredClientMask(var1, var2);
        int var5 = this.clientViewMasks.getOrDefault(var3, 0);
        if (var4 == 0) {
            this.clientViewMasks.remove(var3);
        } else {
            this.clientViewMasks.put(var3, var4);
        }

        boolean var6 = this.resyncNeeded.remove(var3);
        if (this.channels.containsKey(var3) && (var5 != var4 || var6)) {
            var1.updateInventory();
        }
    }

    private void tick() {
        if (this.running) {
            this.enabled = this.bool("enabled", true);
            this.clientInput = this.enabled && this.bool("client-spear-input-assist", true);
            int var1 = Bukkit.getCurrentTick();
            this.tntHits.values().removeIf(var1x -> var1 - var1x.tick() >= 40);
            this.chargeUses.entrySet().removeIf(var2 -> !this.enabled || var1 - var2.getValue().until() >= 0);

            for (Player var3 : Bukkit.getOnlinePlayers()) {
                this.remember(var3, var3.getEyeLocation());
                this.refreshClientView(var3, var3.getInventory().getHeldItemSlot());
            }

            for (SpearTntAssist.ArmAttempt var11 : new ArrayList<>(this.armAttempts.values())) {
                if (var1 - var11.tick() > 0) {
                    this.armAttempts.remove(var11.player().getUniqueId());
                    this.finishArm(var11);
                }
            }

            for (SpearTntAssist.Pending var12 : new ArrayList<>(this.pending.values())) {
                this.retry(var12.player());
            }

            for (SpearTntAssist.Window var13 : new ArrayList<>(this.windows.values())) {
                Player var4 = var13.player();
                ItemStack var5 = var4.getInventory().getItemInMainHand();
                boolean var6 = this.eligibleOrigin(var13, var5);
                if (!this.enabled
                    || !var6
                    || var1 - var13.until() >= 0
                    || !playable(var4)
                    || var4.getInventory().getHeldItemSlot() != var13.slot()) {
                    this.clear(var4);
                }
            }

            if (var1 % 20 == 0 || this.channels.isEmpty()) {
                for (Player var14 : Bukkit.getOnlinePlayers()) {
                    if (!this.channels.containsKey(var14.getUniqueId()) && !this.failedChannels.contains(var14.getUniqueId())) {
                        this.attach(var14);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent var1) {
        this.attach(var1.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void quit(PlayerQuitEvent var1) {
        Player var2 = var1.getPlayer();
        this.cancelPending(var2);
        this.clear(var2);
        this.lastBoost.remove(var2.getUniqueId());
        this.clearHistory(var2);
        this.failedChannels.remove(var2.getUniqueId());
        Channel var3 = this.channels.remove(var2.getUniqueId());
        if (var3 != null) {
            this.detach(var3);
        }

        this.clientViewMasks.remove(var2.getUniqueId());
        this.resyncNeeded.remove(var2.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void death(PlayerDeathEvent var1) {
        this.cancelPending(var1.getEntity());
        this.clear(var1.getEntity());
        this.clearHistory(var1.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void world(PlayerChangedWorldEvent var1) {
        this.cancelPending(var1.getPlayer());
        this.clear(var1.getPlayer());
        this.clearHistory(var1.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent var1) {
        this.cancelPending(var1.getPlayer());
        this.clear(var1.getPlayer());
        this.clearHistory(var1.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void hands(PlayerSwapHandItemsEvent var1) {
        this.cancelPending(var1.getPlayer());
        this.clear(var1.getPlayer());
        this.chargeUses.remove(var1.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void drop(PlayerDropItemEvent var1) {
        this.cancelPending(var1.getPlayer());
        this.clear(var1.getPlayer());
        this.chargeUses.remove(var1.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void inventoryClick(InventoryClickEvent var1) {
        if (var1.getWhoClicked() instanceof Player var2) {
            this.cancelPending(var2);
            this.clear(var2);
            this.chargeUses.remove(var2.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void inventoryDrag(InventoryDragEvent var1) {
        if (var1.getWhoClicked() instanceof Player var2) {
            this.cancelPending(var2);
            this.clear(var2);
            this.chargeUses.remove(var2.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void chargeLaunch(ProjectileLaunchEvent var1) {
        if (this.running
            && this.enabled
            && this.windSwapEnabled()
            && var1.getEntity() instanceof WindCharge var2
            && var2.getShooter() instanceof Player var3
            && playable(var3)) {
            if (windCharge(var3.getInventory().getItemInMainHand())) {
                this.chargeUses
                    .put(
                        var3.getUniqueId(),
                        new SpearTntAssist.ChargeUse(
                            var3.getWorld(),
                            var3.getInventory().getHeldItemSlot(),
                            Bukkit.getCurrentTick() + this.integer("swap-window-ticks", 8, 2, 16)
                        )
                    );
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void held(PlayerItemHeldEvent var1) {
        Player var2 = var1.getPlayer();

        try {
            SpearTntAssist.ArmAttempt var3 = this.armAttempts.remove(var2.getUniqueId());
            if (var3 != null && var3.slot() == var1.getPreviousSlot() && var1.getPreviousSlot() != var1.getNewSlot()) {
                this.finishArm(var3);
            }

            this.cancelPending(var2);
            this.clear(var2);
            SpearTntAssist.ChargeUse var4 = this.chargeUses.remove(var2.getUniqueId());
            if (!this.running || !this.enabled || !playable(var2) || var1.getPreviousSlot() == var1.getNewSlot()) {
                return;
            }

            ItemStack var5 = var2.getInventory().getItem(var1.getPreviousSlot());
            ItemStack var6 = var2.getInventory().getItem(var1.getNewSlot());
            UUID var7 = var2.getUniqueId();
            boolean var8 = sword(var5) && spear(var6) && this.swordSwapEnabled();
            boolean var9 = (var5 == null || var5.getType() == Material.AIR)
                && var4 != null
                && var4.world() == var2.getWorld()
                && var4.slot() == var1.getPreviousSlot()
                && Bukkit.getCurrentTick() - var4.until() < 0;
            boolean var10 = (windCharge(var5) || var9) && spear(var6) && this.windSwapEnabled();
            boolean var11 = !var10
                && !anySpear(var5)
                && !sword(var5)
                && wood(var6)
                && this.bool("wooden-spear-swap-assist", true);
            if (var8 || var10 || var11) {
                SpearTntAssist.SwapOrigin var12 = var8
                    ? SpearTntAssist.SwapOrigin.SWORD
                    : (var10 ? SpearTntAssist.SwapOrigin.WIND_CHARGE : SpearTntAssist.SwapOrigin.OTHER);
                int var13 = Bukkit.getCurrentTick();
                if (var11) {
                    AttributeInstance var14 = var2.getAttribute(Attribute.ATTACK_SPEED);
                    if (var14 == null
                        || !SpearAssistMath.ready(
                            var14.getValue(),
                            var2.getAttackCooldown(),
                            var13 - this.lastBoost.getOrDefault(var7, var13 - 1000),
                            this.integer("min-assisted-jab-interval-ticks", 10, 5, 40)
                        )) {
                        return;
                    }
                }

                this.lastStab.remove(var7);
                this.standaloneNative.remove(var7);
                this.windows
                    .put(
                        var7,
                        new SpearTntAssist.Window(
                            var2, var1.getNewSlot(), var13 + this.integer("swap-window-ticks", 8, 2, 16), var12
                        )
                    );
                this.debug("spear swap armed origin=" + var12 + " charge=" + var2.getAttackCooldown() + " " + var7);
                return;
            }
        } finally {
            this.refreshClientView(var2, var1.getNewSlot());
        }
    }

    private SpearTntAssist.Window clear(Player var1) {
        return this.windows.remove(var1.getUniqueId());
    }

    private boolean validSwap(Player var1, ItemStack var2, SpearTntAssist.Window var3, int var4) {
        return var3 != null
            && this.eligibleOrigin(var3, var2)
            && var1.getInventory().getHeldItemSlot() == var3.slot()
            && var4 - var3.until() < 0;
    }

    private void resetAssistedCooldown(Player var1) {
        if (this.bridge != null) {
            try {
                Object var2 = this.bridge.playerHandle.invoke(var1);
                this.bridge.attackTicker.setInt(var2, 0);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError var3) {
                this.warn(var3);
            }
        }
    }

    private void attach(Player var1) {
        if (this.running && this.bridge != null && !this.channels.containsKey(var1.getUniqueId())) {
            try {
                Object var2 = this.bridge.playerHandle.invoke(var1);
                Object var3 = this.bridge.playerConnection.get(var2);
                Object var4 = this.bridge.connection.get(var3);
                Channel var5 = (Channel)this.bridge.channel.get(var4);
                PacketProcessor var6 = (PacketProcessor)this.bridge.processor.invoke(this.bridge.server.get(var3));
                if (var5 == null || var6 == null) {
                    throw new IllegalStateException("Missing player connection/packet processor");
                }

                UUID var7 = var1.getUniqueId();
                this.channels.put(var7, var5);
                var5.eventLoop()
                    .execute(
                        () -> {
                            try {
                                if (!this.running || !var5.isOpen() || this.channels.get(var7) != var5) {
                                    return;
                                }

                                ChannelPipeline var6x = var5.pipeline();
                                if (var6x.get("spreecore_spear_tnt_2130") != null) {
                                    var6x.remove("spreecore_spear_tnt_2130");
                                }

                                var6x.addBefore(
                                    Season11Fix.packetAnchor(var6x),
                                    "spreecore_spear_tnt_2130",
                                    new ChannelDuplexHandler() {
                                        private boolean viewFailed;
                                        private long watchLookUntil;

                                        @Override
                                        public void write(ChannelHandlerContext var1x, Object var2x, ChannelPromise var3x) throws Exception {
                                            int var4x = SpearTntAssist.this.clientViewMasks.getOrDefault(var7, 0);
                                            if (SpearTntAssist.this.running
                                                && SpearTntAssist.this.clientInput
                                                && var4x != 0
                                                && !this.viewFailed) {
                                                try {
                                                    var2x = SpearClientInput.rewrite(var2x, var4x);
                                                } catch (RuntimeException | LinkageError var6xx) {
                                                    this.viewFailed = true;
                                                    SpearTntAssist.this.plugin
                                                        .getLogger()
                                                        .log(
                                                            Level.WARNING,
                                                            "SpreeCore: client spear input view unavailable for "
                                                                + var7
                                                                + "; retaining normal server-side swap assistance.",
                                                            var6xx
                                                        );
                                                }
                                            }

                                            var1x.write(var2x, var3x);
                                        }

                                        @Override
                                        public void channelRead(ChannelHandlerContext var1x, Object var2x) throws Exception {
                                            // Jabs are always wrapped: the Lancer rule must hold when spear TNT assistance is off.
                                            if (SpearTntAssist.this.running
                                                && var2x != null
                                                && (SpearTntAssist.this.enabled || var2x.getClass() == ServerboundPlayerActionPacket.class)) {
                                                if (var2x.getClass() == ServerboundPlayerActionPacket.class) {
                                                    ServerboundPlayerActionPacket var4x = (ServerboundPlayerActionPacket)var2x;
                                                    if (var4x.getAction() == Action.STAB) {
                                                        try {
                                                            var2x = new SpearTntAssist.AssistedStab(
                                                                var4x, SpearTntAssist.this, var1, var6, var3
                                                            );
                                                            this.watchLookUntil = System.nanoTime() + 300000000L;
                                                        } catch (RuntimeException | LinkageError var7x) {
                                                        }
                                                    }
                                                } else if (var2x.getClass().getSimpleName().equals("ServerboundSwingPacket")) {
                                                    this.watchLookUntil = System.nanoTime() + 300000000L;
                                                } else if (var2x instanceof ServerboundMovePlayerPacket var3x
                                                    && var3x.hasRotation()
                                                    && this.watchLookUntil != 0L
                                                    && this.watchLookUntil - System.nanoTime() > 0L) {
                                                    try {
                                                        var2x = new SpearTntAssist.AssistedLook(
                                                            var3x, SpearTntAssist.this, var1, var6, var3
                                                        );
                                                    } catch (RuntimeException | LinkageError var6xx) {
                                                    }
                                                }
                                            }

                                            var1x.fireChannelRead(var2x);
                                        }
                                    }
                                );
                                this.resyncNeeded.add(var7);
                            } catch (RuntimeException | LinkageError var7x) {
                                this.channels.remove(var7, var5);
                                this.plugin
                                    .getLogger()
                                    .log(Level.WARNING, "Could not install spear TNT packet handler for " + var7, var7x);
                            }
                        }
                    );
            } catch (ReflectiveOperationException | RuntimeException | LinkageError var8) {
                this.failedChannels.add(var1.getUniqueId());
                this.warn(var8);
            }
        }
    }

    private void detach(Channel var1) {
        try {
            var1.eventLoop().execute(() -> {
                try {
                    if (var1.pipeline().get("spreecore_spear_tnt_2130") != null) {
                        var1.pipeline().remove("spreecore_spear_tnt_2130");
                    }
                } catch (RuntimeException var2) {
                }
            });
        } catch (RuntimeException var3) {
        }
    }

    private static double[] xyz(Vector var0) {
        return new double[]{var0.getX(), var0.getY(), var0.getZ()};
    }

    private static double[] lo(BoundingBox var0) {
        return new double[]{var0.getMinX(), var0.getMinY(), var0.getMinZ()};
    }

    private static double[] hi(BoundingBox var0) {
        return new double[]{var0.getMaxX(), var0.getMaxY(), var0.getMaxZ()};
    }

    private static boolean grounded(Entity var0) {
        if (var0.isOnGround()) {
            return true;
        }

        if (var0.getVelocity().getY() > 0.08) {
            return false;
        }

        BoundingBox var1 = var0.getBoundingBox();
        double var2 = (var1.getMinX() + var1.getMaxX()) * 0.5;
        double var4 = (var1.getMinZ() + var1.getMaxZ()) * 0.5;
        double var6 = var1.getMinY() + 0.06;

        for (double[] var11 : new double[][]{
            {var2, var4},
            {var1.getMinX() + 0.08, var4},
            {var1.getMaxX() - 0.08, var4},
            {var2, var1.getMinZ() + 0.08},
            {var2, var1.getMaxZ() - 0.08}
        }) {
            Location var12 = new Location(var0.getWorld(), var11[0], var6, var11[1]);
            if (var0.getWorld().rayTraceBlocks(var12, new Vector(0.0, -1.0, 0.0), 0.16, FluidCollisionMode.NEVER, true) != null
                )
             {
                return true;
            }
        }

        return false;
    }

    private static boolean visibleGround(
        Player var0, Location var1, double[] var2, double[] var3, double var4, double[] var6, double[] var7
    ) {
        double[] var8 = SpearAssistMath.visiblePoint(var2, var3, var4, var6, var7);
        double var9 = (var6[0] + var7[0]) * 0.5;
        double var11 = (var6[2] + var7[2]) * 0.5;

        for (double[] var16 : new double[][]{var8, {var9, var7[1] - 0.05, var11}, {var9, (var6[1] + var7[1]) * 0.5, var11}}) {
            double var17 = var16[0] - var2[0];
            double var19 = var16[1] - var2[1];
            double var21 = var16[2] - var2[2];
            double var23 = Math.sqrt(var17 * var17 + var19 * var19 + var21 * var21);
            if (var23 < 1.0E-6) {
                return true;
            }

            RayTraceResult var25 = var0.getWorld()
                .rayTraceBlocks(
                    var1, new Vector(var17 / var23, var19 / var23, var21 / var23), var23, FluidCollisionMode.NEVER, true
                );
            if (var25 == null || var25.getHitPosition().distance(var1.toVector()) >= var23 - 1.0E-5) {
                return true;
            }
        }

        return false;
    }

    private SpearTntAssist.Scan scan(Player var1, double var2) {
        return this.scanAt(var1, var2, var1.getEyeLocation());
    }

    private SpearTntAssist.Scan scanAt(Player var1, double var2, Location var4) {
        Vector var5 = var4.getDirection();
        double[] var6 = xyz(var4.toVector());
        double[] var7 = xyz(var5);
        double var8 = var1.getGameMode() == GameMode.CREATIVE ? 6.5 : 4.5;
        double var10 = this.bool("allow-close-range", true) ? 0.0 : 2.0;
        RayTraceResult var12 = var1.getWorld().rayTraceBlocks(var4, var5, var8, FluidCollisionMode.NEVER, true);
        double var13 = RodCombat333.livingMargin(var1.getInventory().getItemInMainHand());
        double var15 = var12 == null ? var8 : Math.min(var8, var12.getHitPosition().distance(var4.toVector()));
        SpearTntAssist.Target var17 = null;
        boolean var18 = false;
        boolean var19 = false;
        HashMap var20 = new HashMap();
        HashSet var21 = new HashSet();

        for (Entity var23 : var1.getNearbyEntities(var8 + 1.0, var8 + 1.0, var8 + 1.0)) {
            if (var23 != var1 && var23.isValid() && !var23.isDead()) {
                BoundingBox var24 = var23.getBoundingBox();
                double[] var25 = lo(var24);
                double[] var26 = hi(var24);
                if (!(var23 instanceof TNTPrimed)) {
                    if (var23 instanceof LivingEntity
                        && Double.isFinite(SpearAssistMath.hit(var6, var7, var25, var26, var13, 0.0, var15))) {
                        var19 = true;
                        var18 = true;
                    }
                } else if (!var23.isInvulnerable()
                    && !(SpearAssistMath.nearestSquared(var6, var25, var26) > var8 * var8)
                    && !(SpearAssistMath.farthestSquared(var6, var25, var26) < var10 * var10)) {
                    boolean var27 = grounded(var23);
                    double var28 = var27 ? this.groundMargin(var2) : var2;
                    boolean var30 = var27
                        ? visibleGround(
                            var1,
                            var4,
                            var6,
                            var7,
                            Math.min(var8, Math.sqrt(SpearAssistMath.nearestSquared(var6, var25, var26))),
                            var25,
                            var26
                        )
                        : var1.hasLineOfSight(var23);
                    if (var30) {
                        var20.put(var23.getUniqueId(), var23.getVelocity());
                        if (var27) {
                            var21.add(var23.getUniqueId());
                        }
                    }

                    double var31 = SpearAssistMath.hit(var6, var7, var25, var26, 0.125 + var28, var10, var15);
                    if (Double.isFinite(var31)
                        && SpearAssistMath.inFront(var6, var7, var25, var26)
                        && (var30 || var27 && visibleGround(var1, var4, var6, var7, var31, var25, var26))) {
                        var20.put(var23.getUniqueId(), var23.getVelocity());
                        if (var27) {
                            var21.add(var23.getUniqueId());
                        }

                        double var33 = SpearAssistMath.hit(var6, var7, var25, var26, 0.125, var10, var15);
                        double var35 = Double.isFinite(var33) ? var33 : var31 + var8;
                        if (var17 == null || var35 < var17.distance()) {
                            var17 = new SpearTntAssist.Target(var23, var35, var28, var27);
                        }
                    }
                }
            }
        }

        return new SpearTntAssist.Scan(var17, var18, var19, var20, var21);
    }

    private boolean currentGroundTarget(Player var1, Entity var2) {
        return grounded(var2) && this.currentVisibleTarget(var1, var2);
    }

    private boolean currentVisibleTarget(Player var1, Entity var2) {
        if (var2 instanceof TNTPrimed
            && var2.isValid()
            && !var2.isDead()
            && !var2.isInvulnerable()
            && var2.getWorld() == var1.getWorld()) {
            Location var3 = var1.getEyeLocation();
            double[] var4 = xyz(var3.toVector());
            double[] var5 = xyz(var3.getDirection());
            double[] var6 = lo(var2.getBoundingBox());
            double[] var7 = hi(var2.getBoundingBox());
            double var8 = var1.getGameMode() == GameMode.CREATIVE ? 6.5 : 4.5;
            double var10 = SpearAssistMath.nearestSquared(var4, var6, var7);
            return var10 <= var8 * var8
                && (
                    grounded(var2)
                        ? visibleGround(var1, var3, var4, var5, Math.sqrt(var10), var6, var7)
                        : var1.hasLineOfSight(var2)
                );
        } else {
            return false;
        }
    }

    private SpearTntAssist.Target recentGround(Player var1, SpearTntAssist.Scan var2, Location var3) {
        if (this.lookback() != 0 && !var2.otherOnRay()) {
            Deque var4 = this.recentAim.get(var1.getUniqueId());
            if (var4 == null) {
                return null;
            }

            int var5 = Bukkit.getCurrentTick();
            Iterator var6 = var4.descendingIterator();

            while (var6.hasNext()) {
                SpearTntAssist.Aim var7 = (SpearTntAssist.Aim)var6.next();
                if (var5 - var7.tick() <= this.lookback()
                    && var7.world() == var1.getWorld()
                    && !(SpearAssistMath.distanceSquared(xyz(var7.eye().toVector()), xyz(var3.toVector())) > 1.5625)
                    && SpearAssistMath.aimChanged(xyz(var7.eye().getDirection()), xyz(var3.getDirection()))) {
                    SpearTntAssist.Scan var8 = this.scanAt(var1, this.margin(), var7.eye());
                    SpearTntAssist.Target var9 = var8.target();
                    if (var9 != null && var9.ground() && !var8.otherOnRay() && this.currentGroundTarget(var1, var9.entity())) {
                        return var9;
                    }
                }
            }

            return null;
        } else {
            return null;
        }
    }

    private Vector delta(Entity var1, float var2, int var3, double var4, boolean var6, boolean var7) {
        Vector var8 = var1.getVelocity();
        double var9 = SpearAssistMath.groundVerticalDelta(var8.getY(), var4, var7, this.groundLift());
        double[] var11 = SpearAssistMath.displacement(var2, this.strength(var3), xyz(var8), var9, var6);
        return new Vector(var11[0], var11[1], var11[2]);
    }

    /**
     * One player cannot hit the same TNT again within 0.5 seconds. Swapping to a spear opens a new assisted jab that skips
     * the normal jab interval, so without this two quick swaps push one TNT twice. Other players are not affected.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void limitRepeatHit(EntityPushedByEntityAttackEvent var1) {
        if (this.running && tntHit(var1)) {
            SpearTntAssist.Hit last = this.tntHits.get(SpearTntAssist.HitKey.of(var1));
            if (last != null
                && Bukkit.getCurrentTick() - last.tick() < this.integer("same-tnt-hit-interval-ticks", 10, 0, 40)
                && (last.stab() == null || last.stab() != this.active)) {
                var1.setCancelled(true);
                this.debug("repeat hit on the same TNT blocked " + var1.getPushedBy().getUniqueId());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordHit(EntityPushedByEntityAttackEvent var1) {
        if (this.running && tntHit(var1)) {
            this.tntHits.put(SpearTntAssist.HitKey.of(var1), new SpearTntAssist.Hit(Bukkit.getCurrentTick(), this.active));
        }
    }

    private static boolean tntHit(EntityPushedByEntityAttackEvent var0) {
        return var0.getEntity() instanceof TNTPrimed && var0.getPushedBy() instanceof Player && var0.getCause() == Cause.ENTITY_ATTACK;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void nativeKnockback(EntityPushedByEntityAttackEvent var1) {
        if (!this.manualEvent
            && this.running
            && this.enabled
            && this.bool("knockback-displacement", true)
            && var1.getEntity() instanceof TNTPrimed
            && var1.getPushedBy() instanceof Player var2
            && var1.getCause() == Cause.ENTITY_ATTACK) {
            SpearTntAssist.StabContext var4 = this.active;
            if (var4 != null
                && var4.player.getUniqueId().equals(var2.getUniqueId())
                && spear(var2.getInventory().getItemInMainHand())) {
                var1.setKnockback(
                    this.delta(
                        var1.getEntity(), var4.yaw, var4.kb, var1.getKnockback().getY(), true, grounded(var1.getEntity())
                    )
                );
            } else {
                if (var4 == null && spear(var2.getInventory().getItemInMainHand())) {
                    var1.setKnockback(
                        this.delta(
                            var1.getEntity(),
                            var2.getEyeLocation().getYaw(),
                            knockback(var2.getInventory().getItemInMainHand()),
                            var1.getKnockback().getY(),
                            true,
                            grounded(var1.getEntity())
                        )
                    );
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void observeKnockback(EntityPushedByEntityAttackEvent var1) {
        if (!this.manualEvent
            && this.running
            && this.enabled
            && var1.getEntity() instanceof TNTPrimed
            && var1.getPushedBy() instanceof Player var2
            && var1.getCause() == Cause.ENTITY_ATTACK) {
            SpearTntAssist.StabContext var7 = this.active;
            if (var7 == null) {
                if (spear(var2.getInventory().getItemInMainHand())) {
                    this.standaloneNative.put(var2.getUniqueId(), Bukkit.getCurrentTick());
                    this.armAttempts.remove(var2.getUniqueId());
                    this.clear(var2);
                    this.cancelPending(var2);
                    this.markManual(var2);
                    this.debug("standalone native spear push cancelled=" + var1.isCancelled() + " " + var2.getUniqueId());
                }
            } else if (var7.player.getUniqueId().equals(var2.getUniqueId())) {
                var7.nativePush = true;
                UUID var4 = var1.getEntity().getUniqueId();
                if (var1.isCancelled()) {
                    var7.cancelled.add(var4);
                    var7.approved.remove(var4);
                } else {
                    if (!var7.cancelled.contains(var4) && this.bool("knockback-displacement", true)) {
                        Vector var5 = var1.getEntity().getVelocity();
                        Vector var6 = var1.getKnockback();
                        var7.pushed.put(var4, var1.getEntity());
                        var7.approved
                            .put(
                                var4,
                                new Vector(var5.getX() + var6.getX(), var5.getY() + var6.getY(), var5.getZ() + var6.getZ())
                            );
                    }
                }
            }
        }
    }

    private boolean push(Player var1, Entity var2, int var3, float var4) {
        return this.push(var1, var2, var3, var4, true);
    }

    private boolean push(Player var1, Entity var2, int var3, float var4, boolean var5) {
        if (var2.isValid() && !var2.isDead() && !var2.isInvulnerable()) {
            EntityPushedByEntityAttackEvent var6 = new EntityPushedByEntityAttackEvent(
                var2,
                Cause.ENTITY_ATTACK,
                var1,
                this.delta(var2, var4, var3, 0.0, this.bool("knockback-displacement", true), grounded(var2))
            );
            boolean var7 = this.manualEvent;
            this.manualEvent = true;

            try {
                Bukkit.getPluginManager().callEvent(var6);
            } finally {
                this.manualEvent = var7;
            }

            if (!var6.isCancelled() && var2.isValid() && !var2.isDead()) {
                Vector var8 = var2.getVelocity();
                Vector var9 = var6.getKnockback();
                double var10 = var8.getX() + var9.getX();
                double var12 = var8.getY() + var9.getY();
                double var14 = var8.getZ() + var9.getZ();
                if (Double.isFinite(var10) && Double.isFinite(var12) && Double.isFinite(var14)) {
                    var2.setVelocity(new Vector(var10, var12, var14));
                    if (var5 && this.bool("assisted-hit-sound", true)) {
                        try {
                            var1.getWorld()
                                .playSound(
                                    var1.getLocation(),
                                    wood(var1.getInventory().getItemInMainHand())
                                        ? "minecraft:item.spear_wood.hit"
                                        : "minecraft:item.spear.hit",
                                    SoundCategory.PLAYERS,
                                    1.0F,
                                    1.0F
                                );
                        } catch (RuntimeException | LinkageError var19) {
                            this.warn(var19);
                        }
                    }

                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void arm(PlayerArmSwingEvent var1) {
        Player var2 = var1.getPlayer();
        int var3 = Bukkit.getCurrentTick();
        UUID var4 = var2.getUniqueId();
        if (this.running && this.enabled && var1.getHand() == EquipmentSlot.HAND && playable(var2)) {
            ItemStack var5 = var2.getInventory().getItemInMainHand();
            if (this.bool("arm-swing-fallback", true)
                && spear(var5)
                && (this.active == null || this.active.player != var2)
                && var3 - this.standaloneNative.getOrDefault(var4, var3 - 1000) > 1) {
                SpearTntAssist.Window var6 = this.windows.get(var4);
                boolean var7 = this.validSwap(var2, var5, var6, var3);
                if (var7
                    || var3 - this.lastStab.getOrDefault(var4, var3 - 1000) > 1
                        && this.manualReady(var2, var3)
                        && !(var2.getAttackCooldown() < 0.95F)) {
                    SpearTntAssist.Scan var8 = this.scan(var2, this.margin());
                    if (var7 || !var8.otherOnRay() && !var8.nearby().isEmpty()) {
                        Location var9 = var2.getEyeLocation();
                        SpearTntAssist.Target var10 = var8.otherOnRay() ? null : var8.target();
                        if (var10 == null && !var8.otherOnRay()) {
                            var10 = this.recentGround(var2, var8, var9);
                        }

                        if (!this.armAttempts.containsKey(var4)) {
                            this.armAttempts
                                .put(
                                    var4,
                                    new SpearTntAssist.ArmAttempt(
                                        var2,
                                        var2.getWorld(),
                                        var9,
                                        var10,
                                        var8.otherOnRay() ? Set.of() : Set.copyOf(var8.nearby().keySet()),
                                        knockback(var5),
                                        var3,
                                        var2.getInventory().getHeldItemSlot(),
                                        var5.getType(),
                                        var7,
                                        !var8.grounded().isEmpty()
                                    )
                                );
                            this.debug("arm fallback queued swap=" + var7 + " target=" + (var10 != null) + " " + var4);
                        }
                    }
                } else {
                    this.debug("arm rejected charge=" + var2.getAttackCooldown() + " " + var4);
                }
            }
        }
    }

    private void finishArm(SpearTntAssist.ArmAttempt var1) {
        Player var2 = var1.player();
        UUID var3 = var2.getUniqueId();
        int var4 = Bukkit.getCurrentTick();
        ItemStack var5 = var2.getInventory().getItemInMainHand();
        if (this.running
            && this.enabled
            && spear(var5)
            && var5.getType() == var1.material()
            && var2.getInventory().getHeldItemSlot() == var1.slot()
            && var4 - var1.tick() <= 2
            && this.lastStab.getOrDefault(var3, var4 - 1000) < var1.tick()
            && this.standaloneNative.getOrDefault(var3, var4 - 1000) < var1.tick()
            && (var1.swapped() || this.manualReady(var2, var4))
            && playable(var2)
            && var2.getWorld() == var1.world()
            && !(SpearAssistMath.distanceSquared(xyz(var2.getEyeLocation().toVector()), xyz(var1.eye().toVector())) > 1.5625)) {
            if (!var1.swapped() || this.validSwap(var2, var5, this.windows.get(var3), var1.tick())) {
                this.clear(var2);
                this.refreshClientView(var2, var2.getInventory().getHeldItemSlot());
                if (!var1.candidates().isEmpty()) {
                    SpearTntAssist.Scan var6 = this.scan(var2, this.margin());
                    if (!var6.otherOnRay()) {
                        SpearTntAssist.Target var7 = var1.target();
                        float var8 = var1.eye().getYaw();
                        if (var7 == null
                            && var6.target() != null
                            && var1.candidates().contains(var6.target().entity().getUniqueId())) {
                            var7 = var6.target();
                            var8 = var2.getEyeLocation().getYaw();
                        }

                        if (var7 != null
                            && var1.candidates().contains(var7.entity().getUniqueId())
                            && this.currentVisibleTarget(var2, var7.entity())) {
                            this.markManual(var2);
                            if (this.push(var2, var7.entity(), var1.kb(), var8)) {
                                this.resetAssistedCooldown(var2);
                                this.lastBoost.put(var3, var4);
                                this.debug("arm fallback applied " + var3);
                            } else {
                                this.debug("arm push vetoed " + var3);
                            }
                        } else {
                            int var9 = this.integer("flick-grace-ticks", 2, 0, 2);
                            int var10 = var1.ground() ? Math.max(var9, this.groundGrace()) : var9;
                            if (var10 > 0 && var4 - var1.tick() <= var10) {
                                this.pending
                                    .put(
                                        var3,
                                        new SpearTntAssist.Pending(
                                            var2,
                                            var1.world(),
                                            var1.slot(),
                                            var1.material(),
                                            var1.kb(),
                                            var1.tick(),
                                            var1.tick() + var10,
                                            xyz(var1.eye().toVector()),
                                            xyz(var1.eye().getDirection()),
                                            var1.candidates(),
                                            var1.ground()
                                        )
                                    );
                                this.markManual(var2);
                                this.resetAssistedCooldown(var2);
                                this.retry(var2);
                            }
                        }
                    }
                }
            }
        }
    }

    private void retry(Player var1) {
        SpearTntAssist.Pending var2 = this.pending.get(var1.getUniqueId());
        if (var2 != null) {
            int var3 = Bukkit.getCurrentTick();
            ItemStack var4 = var1.getInventory().getItemInMainHand();
            if (this.running
                && this.enabled
                && spear(var4)
                && var3 - var2.end() <= 0
                && playable(var1)
                && var1.getWorld() == var2.world()
                && var1.getInventory().getHeldItemSlot() == var2.slot()
                && var4 != null
                && var4.getType() == var2.material()
                && knockback(var4) == var2.kb()) {
                try {
                    Location var5 = var1.getEyeLocation();
                    double var6 = var2.ground() ? 1.25 : 0.75;
                    if (SpearAssistMath.distanceSquared(xyz(var5.toVector()), var2.eye()) > var6 * var6) {
                        this.cancelPending(var1);
                        return;
                    }

                    if (!SpearAssistMath.aimChanged(var2.aim(), xyz(var5.getDirection()))) {
                        return;
                    }

                    SpearTntAssist.Scan var8 = this.scan(var1, this.margin());
                    if (var8.livingOnRay()) {
                        this.cancelPending(var1);
                        return;
                    }

                    if (var8.target() == null || !var2.candidates().contains(var8.target().entity().getUniqueId())) {
                        return;
                    }

                    if (var3 - var2.start() > this.integer("flick-grace-ticks", 2, 0, 2) && !var8.target().ground()) {
                        return;
                    }

                    this.cancelPending(var1);
                    this.markManual(var1);
                    boolean var9 = this.push(var1, var8.target().entity(), var2.kb(), var5.getYaw());
                    if (var9) {
                        this.debug("post-look flick applied " + var1.getUniqueId());
                    } else {
                        this.debug("post-look push vetoed " + var1.getUniqueId());
                    }
                } catch (RuntimeException | LinkageError var10) {
                    this.cancelPending(var1);
                    this.warn(var10);
                }
            } else {
                this.cancelPending(var1);
            }
        }
    }

    private void stab(Player var1, Runnable var2) {
        UUID var3 = var1.getUniqueId();
        int var4 = Bukkit.getCurrentTick();
        this.cancelPending(var1);
        this.lastStab.put(var3, var4);
        this.armAttempts.remove(var3);
        SpearTntAssist.Window var5 = this.clear(var1);
        ItemStack var6 = var1.getInventory().getItemInMainHand();
        this.refreshClientView(var1, var1.getInventory().getHeldItemSlot());
        if (playable(var1) && spear(var6)) {
            RodCombat333.Jab var7 = RodCombat333.beginJab(var1);
            var6 = var1.getInventory().getItemInMainHand();
            boolean var8 = this.validSwap(var1, var6, var5, var4);
            boolean var9 = var1.getAttackCooldown() >= 0.95F;
            SpearTntAssist.Scan var10 = null;
            SpearTntAssist.Target var11 = null;
            Location var12 = null;
            SpearTntAssist.StabContext var13 = null;
            SpearTntAssist.StabContext var14 = this.active;
            Object var15 = null;
            int var16 = -1;
            boolean var17 = false;

            try {
                var12 = var1.getEyeLocation();
                var10 = this.scan(var1, this.margin());
                if (var10.target() == null) {
                    var11 = this.recentGround(var1, var10, var12);
                }

                var13 = new SpearTntAssist.StabContext(var1, knockback(var6), var12.getYaw(), var10.nearby(), var10.grounded());
                this.active = var13;
                if (this.bridge != null) {
                    var15 = this.bridge.playerHandle.invoke(var1);
                    var16 = this.bridge.attackTicker.getInt(var15);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError var30) {
                this.warn(var30);
            }

            try {
                WoodenSpearPvP.runNative(SeasonMechanics.wrapLunge(var2, var1), var1, var10, var11, this.recentAim);
            } finally {
                this.active = var14;
                RodCombat333.endJab(var7);
            }

            if (var15 != null) {
                try {
                    var17 = SpearAssistMath.accepted(var16, this.bridge.attackTicker.getInt(var15));
                } catch (ReflectiveOperationException | RuntimeException | LinkageError var28) {
                    this.warn(var28);
                }
            }

            if (var10 != null && var13 != null && var12 != null) {
                this.debug(
                    "stab "
                        + var3
                        + " ticker="
                        + var16
                        + " accepted="
                        + var17
                        + " ready="
                        + var9
                        + " swap="
                        + var8
                        + " target="
                        + (var10.target() != null)
                        + " history="
                        + (var11 != null)
                        + " nativePush="
                        + var13.nativePush
                        + " blocked="
                        + var10.otherOnRay()
                );
                if (var13.nativePush) {
                    for (Entry var34 : var13.approved.entrySet()) {
                        Entity var35 = var13.pushed.get(var34.getKey());
                        Vector var37 = (Vector)var34.getValue();
                        if (var35 != null
                            && var35.isValid()
                            && !var35.isDead()
                            && !var13.cancelled.contains(var34.getKey())
                            && Double.isFinite(var37.getX())
                            && Double.isFinite(var37.getY())
                            && Double.isFinite(var37.getZ())
                            && SpearAssistMath.distanceSquared(xyz(var35.getVelocity()), xyz(var37)) > 1.0E-8) {
                            var35.setVelocity(var37);
                        }
                    }

                    this.markManual(var1);
                    if (var8) {
                        this.lastBoost.put(var3, var4);
                    }
                } else {
                    try {
                        if (var10.livingOnRay() || var7 != null && var7.livingContact) {
                            this.debug("rejected: native living contact or living target on ray " + var3);
                            return;
                        }

                        SpearTntAssist.Target var18 = var10.target() != null ? var10.target() : var11;
                        boolean var19 = !var10.grounded().isEmpty();
                        boolean var20 = var17
                            || var8
                            || var9 && this.manualReady(var1, var4) && this.bool("ground-ready-stab-fallback", true);
                        if (!var20) {
                            this.debug("rejected: charge/interval " + var3);
                            return;
                        }

                        if (var18 != null) {
                            Entity var36 = var18.entity();
                            Vector var38 = var10.nearby().get(var36.getUniqueId());
                            boolean var39 = var38 != null
                                && SpearAssistMath.distanceSquared(xyz(var38), xyz(var36.getVelocity())) > 1.0E-8;
                            if (var39 && !this.bool("knockback-displacement", true)) {
                                this.markManual(var1);
                                return;
                            }

                            if (!this.currentVisibleTarget(var1, var36)) {
                                this.debug("rejected: target no longer visible " + var3);
                                return;
                            }

                            this.markManual(var1);
                            if (var8) {
                                this.lastBoost.put(var3, var4);
                            }

                            if (this.push(var1, var36, var13.kb, var12.getYaw(), !var39)) {
                                if (!var17) {
                                    this.resetAssistedCooldown(var1);
                                }

                                this.debug(
                                    (var11 != null ? "pre-look flick" : "direct fallback")
                                        + " applied target="
                                        + var36.getUniqueId()
                                        + " swap="
                                        + var8
                                        + " "
                                        + var3
                                );
                            } else {
                                this.debug("push vetoed " + var3);
                            }

                            return;
                        }

                        int var21 = this.integer("flick-grace-ticks", 2, 0, 2);
                        int var22 = var19 ? Math.max(var21, this.groundGrace()) : var21;
                        int var23 = Bukkit.getCurrentTick();
                        if (var22 > 0
                            && !var10.nearby().isEmpty()
                            && playable(var1)
                            && spear(var1.getInventory().getItemInMainHand())) {
                            this.pending
                                .put(
                                    var3,
                                    new SpearTntAssist.Pending(
                                        var1,
                                        var1.getWorld(),
                                        var1.getInventory().getHeldItemSlot(),
                                        var6.getType(),
                                        var13.kb,
                                        var23,
                                        var23 + var22,
                                        xyz(var12.toVector()),
                                        xyz(var12.getDirection()),
                                        Set.copyOf(var10.nearby().keySet()),
                                        var19
                                    )
                                );
                            this.markManual(var1);
                            if (!var17) {
                                this.resetAssistedCooldown(var1);
                            }

                            if (var8) {
                                this.lastBoost.put(var3, var4);
                            }

                            this.debug("flick pending " + var3);
                        } else {
                            this.debug("rejected: no eligible TNT in range " + var3);
                        }
                    } catch (RuntimeException | LinkageError var31) {
                        this.warn(var31);
                    }
                }
            }
        } else {
            unassistedStab(var2, var1);
        }
    }

    private static boolean spear(ItemStack var0) {
        return wood(var0);
    }

    private static void unassistedStab(Runnable var0, Player var1) {
        if (playable(var1) && anySpear(var1.getInventory().getItemInMainHand())) {
            RodCombat333.endJab(RodCombat333.beginJab(var1));
            SeasonMechanics.wrapLunge(var0, var1).run();
        } else {
            var0.run();
        }
    }

    private record Aim(World world, Location eye, int tick) {
    }

    private record ArmAttempt(
        Player player,
        World world,
        Location eye,
        SpearTntAssist.Target target,
        Set<UUID> candidates,
        int kb,
        int tick,
        int slot,
        Material material,
        boolean swapped,
        boolean ground
    ) {
    }

    private static final class AssistedLook extends ServerboundMovePlayerPacket {
        private final ServerboundMovePlayerPacket raw;
        private final SpearTntAssist assist;
        private final Player player;
        private final PacketProcessor processor;
        private final Object expected;

        AssistedLook(ServerboundMovePlayerPacket var1, SpearTntAssist var2, Player var3, PacketProcessor var4, Object var5) {
            super(
                var1.getX(0.0),
                var1.getY(0.0),
                var1.getZ(0.0),
                var1.getYRot(0.0F),
                var1.getXRot(0.0F),
                var1.isOnGround(),
                var1.horizontalCollision(),
                var1.hasPosition(),
                var1.hasRotation()
            );
            this.raw = var1;
            this.assist = var2;
            this.player = var3;
            this.processor = var4;
            this.expected = var5;
        }

        @Override
        public PacketType<? extends ServerboundMovePlayerPacket> type() {
            return this.raw.type();
        }

        @Override
        public void handle(ServerGamePacketListener var1) {
            PacketUtils.ensureRunningOnSameThread(this, var1, this.processor);
            boolean var2 = var1 == this.expected && this.assist.running && this.assist.enabled && Bukkit.isPrimaryThread();
            if (var2) {
                this.assist.remember(this.player, this.player.getEyeLocation());
            }

            this.raw.handle(var1);
            if (var2) {
                this.assist.retry(this.player);
            }
        }
    }

    private static final class AssistedStab extends ServerboundPlayerActionPacket {
        private final SpearTntAssist assist;
        private final Player player;
        private final PacketProcessor processor;
        private final Object expected;

        AssistedStab(ServerboundPlayerActionPacket var1, SpearTntAssist var2, Player var3, PacketProcessor var4, Object var5) {
            super(var1.getAction(), var1.getPos(), var1.getDirection(), var1.getSequence());
            this.assist = var2;
            this.player = var3;
            this.processor = var4;
            this.expected = var5;
        }

        @Override
        public void handle(ServerGamePacketListener var1) {
            PacketUtils.ensureRunningOnSameThread(this, var1, this.processor);
            if (var1 == this.expected && this.assist.running && this.assist.enabled && Bukkit.isPrimaryThread()) {
                this.assist.stab(this.player, () -> super.handle(var1));
            } else if (var1 == this.expected && Bukkit.isPrimaryThread()) {
                SeasonMechanics.wrapLunge(() -> super.handle(var1), this.player).run();
            } else {
                super.handle(var1);
            }
        }
    }

    private static final class Bridge {
        final Method playerHandle;
        final Method processor;
        final Field playerConnection;
        final Field connection;
        final Field channel;
        final Field server;
        final Field attackTicker;

        Bridge() throws ReflectiveOperationException {
            Class var1 = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer");
            Class var2 = Class.forName("net.minecraft.server.level.ServerPlayer");
            Class var3 = Class.forName("net.minecraft.server.network.ServerCommonPacketListenerImpl");
            Class var4 = Class.forName("net.minecraft.network.Connection");
            Class var5 = Class.forName("net.minecraft.server.MinecraftServer");
            Class var6 = Class.forName("net.minecraft.world.entity.LivingEntity");
            this.playerHandle = var1.getMethod("getHandle");
            this.playerConnection = field(var2, "connection");
            this.connection = field(var3, "connection");
            this.channel = field(var4, "channel");
            this.server = field(var3, "server");
            this.processor = var5.getMethod("packetProcessor");
            this.attackTicker = field(var6, "attackStrengthTicker");
            PacketUtils.class
                .getMethod(
                    "ensureRunningOnSameThread",
                    Class.forName("net.minecraft.network.protocol.Packet"),
                    Class.forName("net.minecraft.network.PacketListener"),
                    PacketProcessor.class
                );
            Action.valueOf("STAB");
        }

        private static Field field(Class<?> var0, String var1) throws ReflectiveOperationException {
            Field var2 = var0.getDeclaredField(var1);
            var2.setAccessible(true);
            return var2;
        }
    }

    private record HitKey(UUID player, UUID tnt) {
        static SpearTntAssist.HitKey of(EntityPushedByEntityAttackEvent var0) {
            return new SpearTntAssist.HitKey(var0.getPushedBy().getUniqueId(), var0.getEntity().getUniqueId());
        }
    }

    /** The jab that made a hit, so that a jab which pushes twice is not blocked by itself. */
    private record Hit(int tick, SpearTntAssist.StabContext stab) {
    }

    private record ChargeUse(World world, int slot, int until) {
    }

    private record Pending(
        Player player,
        World world,
        int slot,
        Material material,
        int kb,
        int start,
        int end,
        double[] eye,
        double[] aim,
        Set<UUID> candidates,
        boolean ground
    ) {
    }

    private record Scan(
        SpearTntAssist.Target target, boolean livingOnRay, boolean otherOnRay, Map<UUID, Vector> nearby, Set<UUID> grounded
    ) {
    }

    private static final class StabContext {
        final Player player;
        final int kb;
        final float yaw;
        final Map<UUID, Vector> velocities;
        final Set<UUID> grounded;
        boolean nativePush;
        final Map<UUID, Entity> pushed = new HashMap<>();
        final Map<UUID, Vector> approved = new HashMap<>();
        final Set<UUID> cancelled = new HashSet<>();

        StabContext(Player var1, int var2, float var3, Map<UUID, Vector> var4, Set<UUID> var5) {
            this.player = var1;
            this.kb = var2;
            this.yaw = var3;
            this.velocities = var4;
            this.grounded = var5;
        }
    }

    private enum SwapOrigin {
        SWORD,
        WIND_CHARGE,
        OTHER;
    }

    private record Target(Entity entity, double distance, double extra, boolean ground) {
    }

    private record Window(Player player, int slot, int until, SpearTntAssist.SwapOrigin origin) {
    }
}
