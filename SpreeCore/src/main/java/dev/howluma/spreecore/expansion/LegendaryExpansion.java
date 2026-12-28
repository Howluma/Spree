package dev.howluma.spreecore.expansion;

import dev.howluma.spreecore.TickSpread;
import dev.howluma.spreecore.LegendaryCombat216;
import dev.howluma.spreecore.LegendaryFx216;
import dev.howluma.spreecore.LegendaryIdentity;
import dev.howluma.spreecore.LegendaryRepair217;
import dev.howluma.spreecore.LegendaryRework242;
import dev.howluma.spreecore.Recovery251;
import dev.howluma.spreecore.Season3;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LegendaryExpansion {
    private static LegendaryExpansion instance;
    private final Object plugin;
    private final Logger log;
    private final Map<UUID, Map<String, Long>> timeouts = new HashMap<>();
    private final Map<UUID, LegendaryExpansion.Shot> arrows = new HashMap<>();
    private final Map<UUID, UUID> controlledArrow = new HashMap<>();
    private final Map<UUID, Long> counterUntil = new HashMap<>();
    private final Map<UUID, Long> thrustUntil = new HashMap<>();
    private final Map<UUID, Long> breakneckUntil = new HashMap<>();
    private final Map<UUID, Long> waltzUntil = new HashMap<>();
    private final Map<UUID, Integer> waltzHits = new HashMap<>();
    private final Map<UUID, Long> quickdrawUntil = new HashMap<>();
    private final Map<UUID, Long> lastOtherHeld = new HashMap<>();
    private final Map<UUID, String> lastHeld = new HashMap<>();
    private final Map<UUID, ArrayDeque<Long>> staffHits = new HashMap<>();
    private final Map<UUID, Long> staffShield = new HashMap<>();
    private final Map<UUID, Double> staffShieldHealth = new HashMap<>();
    private final Map<UUID, Long> arcshiftArmed = new HashMap<>();
    private final Map<UUID, Long> crossfireArmed = new HashMap<>();
    private final Map<UUID, Long> lungeDisabledUntil = new HashMap<>();
    private final Map<UUID, Integer> dummyArrowSlots = new HashMap<>();
    private final Map<UUID, Long> lastSweetSpot = new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> blindside = new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> bladeVictims = new HashMap<>();
    private final Map<UUID, Integer> bladesLeft = new HashMap<>();
    private final Map<UUID, Map<UUID, Double>> finaleDamage = new HashMap<>();
    private final Map<UUID, Long> bladesUntil = new HashMap<>();
    private final Set<UUID> crossfireAlreadyChained = new HashSet<>();
    private Object listener;
    private Object executor;
    private final Set<Object> routedEvents = Collections.newSetFromMap(new WeakHashMap<>());
    private final Set<String> loggedEventFailures = new HashSet<>();
    private static final String[] IDS = new String[]{"deadpoint", "faultline", "parallax", "crescendo", "flicker"};
    private static final String[] OLD_IDS = new String[]{
        "tundra", "butcherer", "stormbreaker", "aquafier", "darkheart", "hailstorm", "bloodsbane"
    };
    private static final Map<String, String> TITLES = Map.of(
        "deadpoint",
        "Deadpoint",
        "faultline",
        "Faultline",
        "parallax",
        "Parallax",
        "crescendo",
        "Crescendo",
        "flicker",
        "Flicker"
    );
    private static final Map<String, String> COLORS = Map.of(
        "deadpoint", "&3", "faultline", "&b", "parallax", "&6", "crescendo", "&e", "flicker", "&a"
    );
    private int heartbeats;
    private final Set<UUID> pendingLore = new HashSet<>();
    private final Map<UUID, Boolean> generatedAttack = new HashMap<>();

    private LegendaryExpansion(Object var1) {
        this.plugin = var1;
        Object var2 = maybe(var1, "getLogger");
        this.log = var2 instanceof Logger ? (Logger)var2 : Logger.getLogger("SpreeCore-LegendaryExpansion");
    }

    public static void install(Object var0) {
        DeadpointLunge218.start();
        if (instance == null) {
            LegendaryExpansion var1 = new LegendaryExpansion(var0);
            instance = var1;

            try {
                var1.register();
            } catch (Throwable var8) {
                var1.log.log(Level.SEVERE, "[Legendary Expansion] Event registration failed", var8);
            }

            try {
                InventoryAudit.install(var0);
            } catch (Throwable var7) {
                var1.log.warning("[InventoryAudit] unavailable: " + var7);
            }

            try {
                var1.wrapCommand();
            } catch (Throwable var6) {
                var1.log.log(Level.WARNING, "[Legendary Expansion] Commands unavailable", var6);
            }

            try {
                var1.runTimer(10L, 1L, var1::heartbeat);
            } catch (Throwable var5) {
                var1.log.log(Level.WARNING, "[Legendary Expansion] Heartbeat unavailable", var5);
            }

            try {
                DarkheartEffects.install(var0);
            } catch (Throwable var4) {
                var1.log.warning("[Darkheart] Visual bridge unavailable: " + var4);
            }

            try {
                HailstormVisuals.install(var0);
            } catch (Throwable var3) {
                var1.log.warning("[Hailstorm] Visual bridge unavailable: " + var3);
            }

            var1.log.info("[SpreeCore] Native-routed legendary abilities enabled (five new, seven existing).");
        }
    }

    public static int menuSlot(int var0) {
        return var0 < 7 ? 10 + var0 : 19 + var0 - 7;
    }

    public static int menuIndex(int var0) {
        if (var0 >= 10 && var0 <= 16) {
            return var0 - 10;
        } else {
            return var0 >= 19 && var0 <= 23 ? 7 + var0 - 19 : -1;
        }
    }

    public static Object createForType(Object var0, boolean var1) {
        if (instance != null && var0 != null) {
            try {
                Object var2 = var0.getClass().getField("id").get(var0);
                String var3 = String.valueOf(var2);
                return instance.known(var3) ? instance.create(var3, var1) : null;
            } catch (Throwable var4) {
                instance.log.warning("Native legendary creation failed: " + var4);
                return null;
            }
        } else {
            return null;
        }
    }

    public static boolean nativeSwap(Object var0) {
        LegendaryExpansion var1 = instance;
        if (var1 != null && var0 != null) {
            try {
                Object var2 = maybe(var0, "getPlayer");
                if (var2 != null && var1.known(var1.relic(var1.main(var2)))) {
                    if (var1.routedEvents.add(var0)) {
                        var1.swap(var0);
                    }

                    return true;
                } else {
                    return false;
                }
            } catch (Throwable var3) {
                var1.eventFailure("native swap", var3);
                return false;
            }
        } else {
            return false;
        }
    }

    public static boolean nativeInteract(Object var0) {
        LegendaryExpansion var1 = instance;
        if (var1 != null && var0 != null) {
            try {
                Object var2 = maybe(var0, "getPlayer");
                if (var2 != null && var1.known(var1.relic(var1.main(var2)))) {
                    if (var1.routedEvents.add(var0)) {
                        var1.interact(var0);
                    }

                    return true;
                } else {
                    return false;
                }
            } catch (Throwable var3) {
                var1.eventFailure("native interact", var3);
                return false;
            }
        } else {
            return false;
        }
    }

    public static boolean nativeDamage(Object var0) {
        LegendaryExpansion var1 = instance;
        if (var1 != null && var0 != null) {
            try {
                Object var2 = maybe(var0, "getDamager");
                Object var3 = maybe(var0, "getEntity");
                boolean var4 = var1.player(var2) && var1.known(var1.relic(var1.main(var2)));
                boolean var5 = var2 != null && var1.arrows.containsKey(var1.id(var2));
                boolean var6 = var1.player(var3) && var1.staffShield.getOrDefault(var1.id(var3), 0L) > now();
                if (!var4 && !var5 && !var6) {
                    return false;
                }

                if (var1.routedEvents.add(var0)) {
                    var1.damage(var0);
                }

                return var4 || var5;
            } catch (Throwable var7) {
                var1.eventFailure("native damage", var7);
                return false;
            }
        } else {
            return false;
        }
    }

    public static boolean nativeShoot(Object var0) {
        LegendaryExpansion var1 = instance;
        if (var1 != null && var0 != null) {
            try {
                if (!"parallax".equals(var1.relic(maybe(var0, "getBow")))) {
                    return false;
                }

                if (var1.routedEvents.add(var0)) {
                    var1.shoot(var0);
                }

                return true;
            } catch (Throwable var3) {
                var1.eventFailure("native bow shot", var3);
                return false;
            }
        } else {
            return false;
        }
    }

    private void eventFailure(String var1, Throwable var2) {
        String var3 = var1 + ":" + var2.getClass().getName() + ":" + var2.getMessage();
        if (this.loggedEventFailures.add(var3)) {
            this.log.log(Level.WARNING, "[Legendary Expansion] " + var1 + " failed", var2);
        }
    }

    public static Object loreForType(Object var0, boolean var1) {
        if (instance != null && var0 != null) {
            try {
                String var2 = String.valueOf(var0.getClass().getField("id").get(var0));
                return instance.known(var2) ? UnifiedLegendaryLore.render(var2, 0, var1, instance.plugin) : null;
            } catch (Throwable var3) {
                instance.log.warning("Native legendary lore failed: " + var3);
                return null;
            }
        } else {
            return null;
        }
    }

    public static void legacyActivated(Object var0, Object var1) {
        if (instance != null && var1 != null && var0 != null) {
            try {
                String var2 = String.valueOf(var1.getClass().getField("id").get(var1));
                instance.legacyCast(var0, var2);
            } catch (Throwable var3) {
                instance.log.warning("Legacy active visual skipped: " + var3);
            }
        }
    }

    private void legacyCast(Object var1, String var2) {
        String var3 = switch (var2) {
            case "tundra" -> "tundra_freeze";
            case "butcherer" -> "blood_butcher_cleave";
            case "stormbreaker" -> "stormbreaker_cloud";
            case "aquafier" -> "aquifer_wave";
            case "darkheart" -> "darkheart_sweep";
            case "hailstorm" -> "hailstorm_frenzy";
            default -> null;
        };
        if (var3 != null) {
            String var7 = switch (var2) {
                case "tundra" -> "minecraft:block.glass.break";
                case "butcherer" -> "minecraft:entity.ravager.roar";
                case "stormbreaker" -> "minecraft:entity.lightning_bolt.impact";
                case "aquafier" -> "minecraft:item.trident.riptide_2";
                case "darkheart" -> "minecraft:block.respawn_anchor.deplete";
                case "hailstorm" -> "minecraft:item.crossbow.shoot";
                default -> "ENTITY_EXPERIENCE_ORB_PICKUP";
            };
            this.visual(var1, var3, 16);
            this.particle(var1, "ENCHANT", 18, 0.7, 0.6, 0.7);
            this.sound(var1, var7, 1.0F, 1.0F);
        }
    }

    public static void hailstormFired(Object var0) {
    }

    public static boolean bypassMace(Object var0) {
        return Recovery251.legendary_bypassAttempt(var0);
    }

    public static boolean maceOverlayAllowed(Object var0) {
        return Recovery251.legendary_overlayAllowed(var0);
    }

    public static void afterSmash(Object var0) {
        Recovery251.legendary_clearIfHolding(var0);
    }

    public static void refreshLegendaryMenu(Object var0, Object var1) {
        LegendaryExpansion var2 = instance;
        if (var2 != null && var1 != null) {
            try {
                Object var3 = maybe(var1, "getOpenInventory");
                String var4 = String.valueOf(maybe(var3, "getTitle"));
                if (!var4.toLowerCase(Locale.ROOT).contains("legendaries")) {
                    return;
                }

                Object var5 = maybe(var3, "getTopInventory");
                if (var5 == null || number(maybe(var5, "getSize")) < 22.0) {
                    return;
                }

                if (!(invokeStatic("dev.howluma.spreecore.LegendaryType", "values") instanceof Object[] var7)) {
                    return;
                }

                Object var8 = call(var2.plugin, "models");

                for (int var9 = 0; var9 < var7.length; var9++) {
                    int var10 = 10 + var9;
                    Object var11 = maybe(var5, "getItem", var10);
                    if (var11 != null) {
                        String var12 = UnifiedLegendaryLore.idOf(var7[var9]);
                        if (UnifiedLegendaryLore.ids().contains(var12)) {
                            Object var13 = call(var11, "getItemMeta");
                            if (var13 != null) {
                                call(var8, "legendary", var13, var7[var9]);

                                String var14 = switch (var12) {
                                    case "tundra" -> "tundra_tanto";
                                    case "butcherer" -> "blood_butcher";
                                    case "bloodsbane" -> "bloods_bane";
                                    default -> var12;
                                };
                                call(var13, "setItemModel", var2.key("howluma", var14));
                                UnifiedLegendaryLore.decorateNativeModel(var13, var12);
                                Object var21 = call(var2.plugin, "streaks");
                                Object var22 = call(var21, "streak", var1);
                                int var17 = var22 instanceof Number ? ((Number)var22).intValue() : 0;
                                Object var18 = maybe(var13, "getLore");
                                List var19 = UnifiedLegendaryLore.menuPreview(
                                    var12,
                                    var17,
                                    var2.plugin,
                                    var18 instanceof List ? ((List)var18).stream().map(String::valueOf).toList() : null
                                );
                                call(var13, "setLore", var19);
                                call(var11, "setItemMeta", var13);
                                call(var5, "setItem", var10, var11);
                            }
                        }
                    }
                }
            } catch (Throwable var20) {
                var2.log.warning("[Legendary Expansion] Menu model setup failed: " + var20);
            }
        }
    }

    public static void shutdown(Object var0) {
        DeadpointLunge218.stop();
        if (instance != null) {
            InventoryAudit.shutdown();
            DarkheartEffects.shutdown();
            HailstormVisuals.shutdown();
            instance.arrows.clear();
            instance.timeouts.clear();
            instance = null;
        }
    }

    private void register() throws Exception {
        Class var1 = Class.forName("org.bukkit.event.Listener");
        Class var2 = Class.forName("org.bukkit.plugin.EventExecutor");
        this.listener = Proxy.newProxyInstance(
            var1.getClassLoader(), new Class[]{var1}, (var1x, var2x, var3x) -> this.objectMethod(var1x, var2x, var3x)
        );
        this.executor = Proxy.newProxyInstance(var2.getClassLoader(), new Class[]{var2}, (var1x, var2x, var3x) -> {
            if (var2x.getName().equals("execute") && var3x != null && var3x.length == 2) {
                try {
                    this.handle(var3x[1]);
                } catch (Throwable var5x) {
                    this.eventFailure(var3x[1].getClass().getSimpleName(), var5x);
                }
            }

            return null;
        });
        Object var3 = invokeStatic("org.bukkit.Bukkit", "getPluginManager");
        Class var4 = Class.forName("org.bukkit.event.EventPriority");
        Enum var5 = Enum.valueOf(var4.asSubclass(Enum.class), "HIGHEST");
        String[] var6 = new String[]{
            "org.bukkit.event.player.PlayerSwapHandItemsEvent",
            "org.bukkit.event.player.PlayerInteractEvent",
            "org.bukkit.event.player.PlayerItemHeldEvent",
            "org.bukkit.event.entity.EntityDamageByEntityEvent",
            "org.bukkit.event.entity.EntityShootBowEvent",
            "org.bukkit.event.entity.ProjectileHitEvent",
            "org.bukkit.event.entity.ProjectileLaunchEvent",
            "org.bukkit.event.inventory.InventoryClickEvent",
            "org.bukkit.event.inventory.InventoryDragEvent",
            "org.bukkit.event.player.PlayerDropItemEvent",
            "org.bukkit.event.entity.PlayerDeathEvent",
            "org.bukkit.event.player.PlayerJoinEvent",
            "org.bukkit.event.player.PlayerQuitEvent",
            "org.bukkit.event.inventory.InventoryOpenEvent",
            "org.bukkit.event.entity.EntityPickupItemEvent",
            "org.bukkit.event.inventory.InventoryMoveItemEvent",
            "org.bukkit.event.inventory.InventoryPickupItemEvent",
            "org.bukkit.event.player.PlayerInteractEntityEvent",
            "org.bukkit.event.player.PlayerInteractAtEntityEvent",
            "org.bukkit.event.player.PlayerArmorStandManipulateEvent",
            "io.papermc.paper.event.player.PlayerItemGroupCooldownEvent"
        };

        for (String var10 : var6) {
            try {
                Class var11 = Class.forName(var10);
                call(var3, "registerEvent", var11, this.listener, var5, this.executor, this.plugin, false);
            } catch (ClassNotFoundException var12) {
                this.log.info("[Legendary Expansion] Optional event unavailable: " + var10);
            } catch (Throwable var13) {
                this.eventFailure("register " + var10, var13);
            }
        }
    }

    private Object objectMethod(Object object, Method method, Object[] objectArray) {
        return switch (method.getName()) {
            case "hashCode" -> System.identityHashCode(object);
            case "equals" -> object == objectArray[0];
            case "toString" -> "SpreeLegendaryListener";
            default -> null;
        };
    }

    private void wrapCommand() {
        try {
            Object var1 = call(this.plugin, "getCommand", "legendary");
            if (var1 == null) {
                return;
            }

            Object var2 = call(var1, "getExecutor");
            Class var3 = Class.forName("org.bukkit.command.CommandExecutor");
            Object var4 = Proxy.newProxyInstance(
                var3.getClassLoader(),
                new Class[]{var3},
                (var2x, var3x, var4x) -> {
                    if (var3x.getName().equals("onCommand") && var4x != null && var4x.length == 4) {
                        String[] var5x = (String[])var4x[3];
                        if (var5x.length > 0 && "inventoryaudit".equalsIgnoreCase(var5x[0])) {
                            return InventoryAudit.command(this.plugin, var4x[0], var5x);
                        }

                        if (var5x.length >= 2 && "previewfx".equalsIgnoreCase(var5x[0])) {
                            Object var14 = var4x[0];
                            if (!Boolean.TRUE.equals(maybe(var14, "hasPermission", "spree.admin"))) {
                                this.send(var14, "&cAdmin only.");
                                return true;
                            }

                            String var15 = var5x[1].toLowerCase(Locale.ROOT);
                            if (var15.equals("list")) {
                                this.send(
                                    var14,
                                    "&bAbility effects: &f" + String.join(", ", new TreeSet<>(AbilityModelRenderer.EFFECTS))
                                );
                                return true;
                            }

                            if (!AbilityModelRenderer.EFFECTS.contains(var15)) {
                                this.send(var14, "&cUnknown effect. Run /legendary previewfx list.");
                                return true;
                            }

                            if (!this.player(var14)) {
                                return true;
                            }

                            Object var16 = call(var14, "getEyeLocation");
                            Object var18 = call(var16, "getDirection");
                            call(var18, "multiply", 3.0);
                            Object var19 = call(call(var16, "clone"), "add", var18);
                            boolean var20 = AbilityModelRenderer.spawn(
                                this.plugin, this.atLocation(call(var14, "getWorld"), var19), var15, 45
                            );
                            this.send(
                                var14, var20 ? "&aFX preview: &f" + var15 : "&cFX failed. Check console for [Legendary FX]."
                            );
                            return true;
                        } else {
                            if (var5x.length >= 2 && ("give".equalsIgnoreCase(var5x[0]) || "test".equalsIgnoreCase(var5x[0]))) {
                                String var6 = var5x[1].toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
                                if (TITLES.containsKey(var6)) {
                                    Object var7 = var4x[0];
                                    if (!Boolean.TRUE.equals(call(var7, "hasPermission", "spree.legendary.give"))) {
                                        this.send(var7, "&cYou cannot give legendaries.");
                                        return true;
                                    }

                                    Object var8 = this.player(var7) ? var7 : null;
                                    if (var5x.length > 2) {
                                        Object var9 = call(this.plugin, "getServer");
                                        var8 = maybe(var9, "getPlayer", var5x[2]);
                                    }

                                    if (var8 == null) {
                                        this.send(var7, "&cSpecify an online player: /legendary give " + var6 + " <player>");
                                        return true;
                                    }

                                    Object var17 = this.create(var6, "test".equalsIgnoreCase(var5x[0]));
                                    Object var10 = Array.newInstance(Class.forName("org.bukkit.inventory.ItemStack"), 1);
                                    Array.set(var10, 0, var17);
                                    Map var11 = (Map)call(call(var8, "getInventory"), "addItem", var10);
                                    if (var11 != null && !var11.isEmpty()) {
                                        for (Object var13 : var11.values()) {
                                            call(call(var8, "getWorld"), "dropItemNaturally", call(var8, "getLocation"), var13);
                                        }
                                    }

                                    this.send(var7, "&aGiven " + TITLES.get(var6) + " to " + call(var8, "getName") + ".");
                                    return true;
                                }
                            }

                            return call(var2, "onCommand", var4x[0], var4x[1], var4x[2], var4x[3]);
                        }
                    } else {
                        return null;
                    }
                }
            );
            call(var1, "setExecutor", var4);
        } catch (Throwable var5) {
            this.log.warning("[Legendary Expansion] /legendary command extension disabled: " + var5);
        }
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    private UUID id(Object var1) {
        return (UUID)call(var1, "getUniqueId");
    }

    private Object main(Object var1) {
        return call(call(var1, "getInventory"), "getItemInMainHand");
    }

    private Object meta(Object var1) {
        return var1 == null ? null : maybe(var1, "getItemMeta");
    }

    private String relic(Object var1) {
        return LegendaryIdentity.id(var1);
    }

    private boolean known(String var1) {
        return TITLES.containsKey(var1);
    }

    private boolean player(Object var1) {
        try {
            return Class.forName("org.bukkit.entity.Player").isInstance(var1);
        } catch (Exception var3) {
            return false;
        }
    }

    private boolean unlocked(Object var1, int var2) {
        if (this.testCopy(this.main(var1))) {
            return true;
        } else {
            Object var3 = call(this.plugin, "streaks");
            Object var4 = call(var3, "streak", var1);
            if (!(var4 instanceof Number)) {
                throw new IllegalStateException("Native SpreeCore streak unavailable");
            } else {
                return ((Number)var4).intValue() >= Season3.threshold(var2);
            }
        }
    }

    private boolean testCopy(Object var1) {
        Object var2 = this.meta(var1);
        if (var2 == null) {
            return false;
        }

        Object var3 = maybe(
            call(var2, "getPersistentDataContainer"), "get", this.key("spreecore", "test_copy"), this.pdcType("BYTE")
        );
        return var3 instanceof Number && ((Number)var3).byteValue() != 0;
    }

    private boolean ready(Object var1, String var2) {
        return this.timeouts.getOrDefault(this.id(var1), Map.of()).getOrDefault(var2, 0L) <= now();
    }

    private void cooldown(Object var1, String var2, double var3) {
        this.timeouts.computeIfAbsent(this.id(var1), var0 -> new HashMap<>()).put(var2, now() + (long)(var3 * 1000.0));
        ParallaxCooldown219.changed(this.timeouts, var1, var2);
    }

    private void reduceCooldown(Object var1, String var2, long var3) {
        Map<String, Long> var5 = this.timeouts.get(this.id(var1));
        if (var5 != null) {
            var5.put(var2, Math.max(now(), var5.getOrDefault(var2, now()) - var3));
        }

        DeadpointLunge218.overlay(this, var1);
        ParallaxCooldown219.changed(this.timeouts, var1, var2);
    }

    private void handle(Object var1) {
        ParallaxCooldown219.event(this.timeouts, var1);
        DeadpointLunge218.event(this, var1);

        try {
            LegendaryStorageGuard.handle(var1, this.plugin);
        } catch (Throwable var7) {
            this.eventFailure("storage " + var1.getClass().getSimpleName(), var7);
        }

        String var2 = var1.getClass().getSimpleName();
        switch (var2) {
            case "PlayerSwapHandItemsEvent":
                if (this.routedEvents.add(var1)) {
                    this.swap(var1);
                }
                break;
            case "PlayerInteractEvent":
                if (this.routedEvents.add(var1)) {
                    this.interact(var1);
                }
                break;
            case "PlayerItemHeldEvent":
                this.held(var1);
                break;
            case "EntityDamageByEntityEvent":
                if (this.routedEvents.add(var1)) {
                    this.damage(var1);
                }
                break;
            case "EntityShootBowEvent":
                if (this.routedEvents.add(var1)) {
                    this.shoot(var1);
                }
                break;
            case "ProjectileHitEvent":
                this.impact(var1);
                break;
            case "ProjectileLaunchEvent":
                this.projectileLaunch(var1);
                break;
            case "InventoryClickEvent":
            case "InventoryCreativeEvent":
                this.virtualAmmoClick(var1);
                this.scheduleLoreFromEvent(var1);
                break;
            case "InventoryDragEvent":
                this.virtualAmmoDrag(var1);
                this.scheduleLoreFromEvent(var1);
                break;
            case "PlayerDropItemEvent":
                this.virtualAmmoDrop(var1);
                break;
            case "PlayerDeathEvent":
                this.virtualAmmoDeath(var1);
                break;
            case "PlayerJoinEvent":
                this.runLater(3L, () -> {
                    Object var2x = maybe(var1, "getPlayer");
                    if (var2x != null) {
                        this.purgeVirtualAmmo(var2x);
                        this.sync(var2x);
                        UnifiedLegendaryLore.refreshPlayer(var2x, this.plugin, true);
                    }
                });
                break;
            case "InventoryOpenEvent":
                this.scheduleLoreFromEvent(var1);
                break;
            case "EntityPickupItemEvent":
                this.scheduleLoreFromEvent(var1);
                break;
            case "PlayerQuitEvent":
                Object var5 = call(var1, "getPlayer");
                UUID var6 = this.id(var5);
                this.removeAmmo(var5);
                this.controlledArrow.remove(var6);
        }
    }

    private void scheduleLoreFromEvent(Object var1) {
        Object var2 = maybe(var1, "getWhoClicked");
        if (var2 == null) {
            var2 = maybe(var1, "getPlayer");
        }

        if (var2 == null) {
            var2 = maybe(var1, "getEntity");
        }

        if (var2 != null && this.player(var2)) {
            if (!CreativeInventoryFix.isCreative(var2)) {
                Object var3 = var2;
                UUID var4 = this.id(var3);
                if (this.pendingLore.add(var4)) {
                    this.runLater(2L, () -> {
                        this.pendingLore.remove(var4);
                        if (Boolean.TRUE.equals(maybe(var3, "isOnline"))) {
                            UnifiedLegendaryLore.refreshPlayer(var3, this.plugin, false);
                        }
                    });
                }
            }
        }
    }

    private void send(Object var1, String var2) {
        if (this.player(var1)) {
            try {
                invokeStatic("dev.howluma.spreecore.Text", "action", var1, var2);
                return;
            } catch (Throwable var4) {
            }
        }

        maybe(var1, "sendMessage", colors(var2));
    }

    private static String colors(String var0) {
        return var0.replace('&', '§');
    }

    private static String loreLine(String var0) {
        try {
            return (String)invokeStatic("dev.howluma.spreecore.LegendaryNamePalette", "loreLine", var0);
        } catch (Throwable var2) {
            return colors(var0);
        }
    }

    private void sound(Object var1, String var2, float var3, float var4) {
        LegendaryFx216.sound(var1, var2, var3, var4);
    }

    private void particle(Object var1, String var2, int var3, double var4, double var6, double var8) {
        try {
            Enum var10 = Enum.valueOf(Class.forName("org.bukkit.Particle").asSubclass(Enum.class), var2);
            call(call(var1, "getWorld"), "spawnParticle", var10, call(var1, "getLocation"), var3, var4, var6, var8);
        } catch (Throwable var11) {
        }
    }

    private void visual(Object var1, String var2, int var3) {
        LegendaryFx216.entity(var1, var2);
    }

    private Object vector(Object var1) {
        return call(call(var1, "getLocation"), "getDirection");
    }

    private Object normalize(Object var1) {
        return call(var1, "normalize");
    }

    private Object vec(Object var1, double var2) {
        return call(this.normalize(this.vector(var1)), "multiply", var2);
    }

    private Object add(Object var1, double var2, double var4, double var6) {
        Object var8 = call(call(var1, "getLocation"), "clone");
        return call(var8, "add", var2, var4, var6);
    }

    private Object atLocation(Object var1, Object var2) {
        return new LegendaryExpansion.At(var1, var2);
    }

    private void display(Object var1, Object var2, String var3, int var4) {
        LegendaryFx216.timed(this.plugin, var1, var2, var3, var4);
    }

    private double distance(Object var1, Object var2) {
        if (var1 != null && var2 != null) {
            Object var3 = maybe(var1, "getWorld");
            Object var4 = maybe(var2, "getWorld");
            if (var3 != null && var4 != null && !var3.equals(var4)) {
                return 1000000.0;
            } else {
                Object var5 = maybe(var1, "getLocation");
                Object var6 = maybe(var2, "getLocation");
                if (var5 != null && var6 != null) {
                    Object var7 = maybe(var5, "distance", var6);
                    return var7 instanceof Number ? ((Number)var7).doubleValue() : 1000000.0;
                } else {
                    return 1000000.0;
                }
            }
        } else {
            return 1000000.0;
        }
    }

    private double distanceLocation(Object var1, Object var2) {
        Object var3 = call(var2, "getLocation");
        Object var4 = maybe(var1, "distance", var3);
        return var4 instanceof Number ? ((Number)var4).doubleValue() : 1000000.0;
    }

    private Collection<?> players(Object var1) {
        return maybe(var1, "getPlayers") instanceof Collection var3 ? var3 : List.of();
    }

    private void timer(long var1, Runnable var3) {
        this.runLater(var1, var3);
    }

    private void runLater(long var1, Runnable var3) {
        Object var4 = call(call(this.plugin, "getServer"), "getScheduler");
        call(var4, "runTaskLater", this.plugin, var3, var1);
    }

    private void runTimer(long var1, long var3, Runnable var5) {
        Object var6 = call(call(this.plugin, "getServer"), "getScheduler");
        call(var6, "runTaskTimer", this.plugin, var5, var1, var3);
    }

    /** Each player is checked every 10 ticks and their lore every 20, spread over the ticks. */
    private void heartbeat() {
        int tick = ++this.heartbeats;
        boolean shots = tick % 10 == 0;
        if (shots) {
            LegendaryRework242.hud(this);
            LegendaryRepair217.cleanupShots(this.arrows, this.controlledArrow, this.crossfireAlreadyChained);
        }

        try {
            Object var2 = call(call(this.plugin, "getServer"), "getOnlinePlayers");
            if (!(var2 instanceof Collection)) {
                return;
            }

            for (Object var5 : (Collection)var2) {
                UUID player = this.id(var5);
                if (!TickSpread.due(player, tick, 10)) {
                    continue;
                }

                DeadpointLunge218.tick(this, var5);
                ParallaxCooldown219.tick(this.timeouts, var5);
                LegendaryRepair217.bladeOrbit(var5, this.bladesLeft, this.bladesUntil);

                try {
                    String var6 = this.relic(this.main(var5));
                    if ("parallax".equals(var6)) {
                        this.maintainAmmo(var5);
                    } else {
                        this.removeAmmo(var5);
                    }

                    if (!"flicker".equals(var6)) {
                        this.lastOtherHeld.putIfAbsent(this.id(var5), now());
                    }

                    if ("deadpoint".equals(var6)) {
                        this.syncLunge(var5);
                    }

                    if ("faultline".equals(var6)) {
                        this.syncWindBurst(var5);
                        afterSmash(var5);
                    }

                    if ("flicker".equals(var6)) {
                        this.syncWaltz(var5);
                    }

                    if (now() > this.bladesUntil.getOrDefault(this.id(var5), 0L)) {
                        this.bladesLeft.remove(this.id(var5));
                    }

                    if (TickSpread.due(player, tick, 20)) {
                        UnifiedLegendaryLore.refreshPlayer(var5, this.plugin, false);
                    }
                } catch (Throwable var7) {
                    this.eventFailure("heartbeat player", var7);
                }
            }

            if (!shots) {
                return;
            }

            for (LegendaryExpansion.Shot var10 : new ArrayList<>(this.arrows.values())) {
                if (now() - var10.start > 9000L) {
                    this.arrows.remove(var10.arrow);
                } else {
                    Object var11 = this.entityById(var10.owner, var10.arrow);
                    if (var11 != null) {
                        LegendaryRepair217.trail(var11, var10.crossfire);
                        if (var10.crossfire) {
                            this.visual(var11, "parallax_beam", 2);
                        } else {
                            this.particle(var11, "CRIT", 2, 0.08, 0.08, 0.08);
                        }
                    }
                }
            }
        } catch (Throwable var8) {
            this.log.warning("[Legendary Expansion] Heartbeat: " + var8);
        }
    }

    private void sync(Object var1) {
        Recovery251.legendary_clearIfHolding(var1);
        String var2 = this.relic(this.main(var1));
        if ("deadpoint".equals(var2)) {
            this.syncLunge(var1);
        }

        if ("faultline".equals(var2)) {
            this.syncWindBurst(var1);
        }

        if ("parallax".equals(var2)) {
            this.maintainAmmo(var1);
        }
    }

    private Object entityById(Object var1, UUID var2) {
        Object var3 = call(var1, "getWorld");
        return maybe(var3, "getEntity", var2);
    }

    private Object pdcType(String var1) {
        return staticField("org.bukkit.persistence.PersistentDataType", var1);
    }

    private Object key(String var1, String var2) {
        try {
            Class var3 = Class.forName("org.bukkit.NamespacedKey");

            for (Constructor var7 : var3.getConstructors()) {
                Class[] var8 = var7.getParameterTypes();
                if (var8.length == 2 && var8[0] == String.class && var8[1] == String.class) {
                    return var7.newInstance(var1, var2);
                }

                if (var8.length == 2
                    && var8[1] == String.class
                    && var8[0].isInstance(this.plugin)
                    && var1.equalsIgnoreCase("spreecore")) {
                    return var7.newInstance(this.plugin, var2);
                }
            }
        } catch (Throwable var9) {
            throw new IllegalStateException("Cannot create NamespacedKey " + var2, var9);
        }

        throw new IllegalStateException("No NamespacedKey constructor");
    }

    private static Object staticField(String var0, String var1) {
        try {
            return Class.forName(var0).getField(var1).get(null);
        } catch (Throwable var3) {
            return null;
        }
    }

    private static Object invokeStatic(String var0, String var1, Object... var2) {
        try {
            return reflect(Class.forName(var0), null, var1, var2);
        } catch (Exception var4) {
            throw new IllegalStateException(var0 + "." + var1, var4);
        }
    }

    private static Object call(Object var0, String var1, Object... var2) {
        if (var0 == null) {
            throw new IllegalStateException("Null target calling " + var1);
        }

        try {
            return reflect(var0.getClass(), var0, var1, var2);
        } catch (Exception var4) {
            throw new IllegalStateException(var0.getClass().getName() + "." + var1, var4);
        }
    }

    private static Object maybe(Object var0, String var1, Object... var2) {
        try {
            return var0 == null ? null : reflect(var0.getClass(), var0, var1, var2);
        } catch (Throwable var4) {
            return null;
        }
    }

    private static Object reflect(Class<?> var0, Object var1, String var2, Object... var3) throws Exception {
        return var1 == null ? PublicBukkitMethods.staticCall(var0, var2, var3) : PublicBukkitMethods.call(var1, var2, var3);
    }

    private static Object newItem(String var0) {
        try {
            Enum var1 = Enum.valueOf(Class.forName("org.bukkit.Material").asSubclass(Enum.class), var0);
            Class var2 = Class.forName("org.bukkit.inventory.ItemStack");
            return var2.getConstructor(Class.forName("org.bukkit.Material")).newInstance(var1);
        } catch (Exception var3) {
            throw new IllegalStateException("ItemStack " + var0, var3);
        }
    }

    private Object material(String var1) {
        try {
            return Enum.valueOf(Class.forName("org.bukkit.Material").asSubclass(Enum.class), var1);
        } catch (Throwable var3) {
            return null;
        }
    }

    private Object enchant(String var1) {
        Object var2 = staticField("org.bukkit.enchantments.Enchantment", var1);
        return var2 != null
            ? var2
            : invokeStatic(
                "org.bukkit.enchantments.Enchantment", "getByKey", this.key("minecraft", var1.toLowerCase(Locale.ROOT))
            );
    }

    private void addEnchant(Object var1, String var2, int var3) {
        Object var4 = this.enchant(var2);
        if (var4 != null) {
            call(var1, "addUnsafeEnchantment", var4, var3);
        }
    }

    private void removeEnchant(Object var1, String var2) {
        Object var3 = this.enchant(var2);
        if (var3 != null) {
            maybe(var1, "removeEnchantment", var3);
        }
    }

    private void putPdc(Object var1, String var2, String var3) {
        call(call(var1, "getPersistentDataContainer"), "set", this.key("spreecore", var2), this.pdcType("STRING"), var3);
    }

    private void attributes(Object var1, double var2, double var4) {
        try {
            Class var6 = Class.forName("org.bukkit.attribute.Attribute");
            Object var7 = staticField(var6.getName(), "ATTACK_DAMAGE");
            Object var8 = staticField(var6.getName(), "ATTACK_SPEED");
            if (var7 == null) {
                var7 = staticField(var6.getName(), "GENERIC_ATTACK_DAMAGE");
            }

            if (var8 == null) {
                var8 = staticField(var6.getName(), "GENERIC_ATTACK_SPEED");
            }

            if (var7 == null || var8 == null) {
                throw new IllegalStateException("Missing attack attributes");
            }

            Class var9 = Class.forName("org.bukkit.attribute.AttributeModifier");
            Class var10 = Class.forName("org.bukkit.attribute.AttributeModifier$Operation");
            Class var11 = Class.forName("org.bukkit.inventory.EquipmentSlotGroup");
            Enum var12 = Enum.valueOf(var10.asSubclass(Enum.class), "ADD_NUMBER");
            Object var13 = staticField(var11.getName(), "MAINHAND");
            if (var13 == null) {
                var13 = staticField(var11.getName(), "HAND");
            }

            Constructor var14 = var9.getConstructor(Class.forName("org.bukkit.NamespacedKey"), double.class, var10, var11);
            Object var15 = var14.newInstance(this.key("spreecore", "expansion_damage"), var2 - 1.0, var12, var13);
            Object var16 = var14.newInstance(this.key("spreecore", "expansion_speed"), var4 - 4.0, var12, var13);
            call(var1, "addAttributeModifier", var7, var15);
            call(var1, "addAttributeModifier", var8, var16);
        } catch (Throwable var17) {
            this.log.warning("[Legendary Expansion] Attribute setup failed: " + var17);
        }
    }

    private Object create(String var1, boolean var2) {
        String var3 = switch (var1) {
            case "deadpoint" -> "COPPER_SPEAR";
            case "faultline" -> "MACE";
            case "parallax" -> "BOW";
            case "crescendo", "flicker" -> "COPPER_SWORD";
            default -> "STICK";
        };
        Object var8 = newItem(var3);
        if (!var1.equals("parallax")) {
            this.addEnchant(var8, "UNBREAKING", 3);
            this.addEnchant(var8, "MENDING", 1);
        }

        if (var1.equals("crescendo")) {
            this.addEnchant(var8, "SHARPNESS", 4);
        }

        if (var1.equals("deadpoint") || var1.equals("flicker")) {
            this.addEnchant(var8, "SHARPNESS", 5);
        }

        if (var1.equals("faultline")) {
            this.addEnchant(var8, "DENSITY", 2);
        }

        if (var1.equals("deadpoint")) {
            String var10002 = "LUNGE";
            byte var10003 = 3;
        }

        Object var9 = call(var8, "getItemMeta");
        Object var6 = invokeStatic("dev.howluma.spreecore.LegendaryNamePalette", "nameForId", var1);
        call(var9, "setDisplayName", var6 instanceof String ? var6 : colors(COLORS.get(var1) + "&l" + TITLES.get(var1)));
        call(var9, "setLore", this.lore(var1, var2));
        Object var7 = invokeStatic("dev.howluma.spreecore.LegendaryType", "byId", var1);
        if (var7 == null) {
            throw new IllegalStateException("Missing native LegendaryType: " + var1);
        }

        call(call(this.plugin, "models"), "legendary", var9, var7);
        call(var9, "setItemModel", this.key("howluma", var1));
        this.putPdc(var9, "relic", var1);
        if (var2) {
            call(
                call(var9, "getPersistentDataContainer"),
                "set",
                this.key("spreecore", "test_copy"),
                this.pdcType("BYTE"),
                (byte)1
            );
        }

        if (var1.equals("deadpoint")) {
            this.attributes(var9, 10.0, 1.0);
        }

        if (var1.equals("flicker")) {
            this.attributes(var9, 6.0, 2.0);
        }

        if (var1.equals("crescendo")) {
            this.attributes(var9, 8.0, 1.6);
        }

        call(var8, "setItemMeta", var9);
        UnifiedLegendaryLore.refreshItem(var8, 0, this.plugin);
        DeadpointLunge218.prepare(var8);
        ParallaxCooldown219.prepare(var8);
        return LegendaryIdentity.stamp(var8);
    }

    private List<String> lore(String var1, boolean var2) {
        return this.lore(var1, var2, 0);
    }

    private List<String> lore(String var1, boolean var2, int var3) {
        return UnifiedLegendaryLore.render(var1, var3, var2, this.plugin);
    }

    private void refreshLore(Object var1, String var2) {
        UnifiedLegendaryLore.refreshPlayer(var1, this.plugin, false);
    }

    public static List<String> normalizeLegacyLore(List<String> var0) {
        return UnifiedLegendaryLore.fromLegacy(var0);
    }

    private boolean cancelled(Object var1) {
        return Boolean.TRUE.equals(maybe(var1, "isCancelled"));
    }

    private void cancel(Object var1) {
        maybe(var1, "setCancelled", true);
    }

    private static double number(Object var0) {
        return var0 instanceof Number ? ((Number)var0).doubleValue() : 0.0;
    }

    private void damageTo(Object var1, double var2) {
        if (!(var2 < 0.0)) {
            double var4 = Math.max(0.01, number(maybe(var1, "getDamage")));
            double var6 = number(maybe(var1, "getFinalDamage"));
            if (!(var6 <= 0.0) || !(var2 > 0.0)) {
                double var8 = 0.0;
                double var10 = var4;
                if (var6 < var2) {
                    for (int var12 = 0; var12 < 9 && var10 < 512.0; var12++) {
                        var10 = Math.min(512.0, var10 * 1.7 + 1.0);
                        call(var1, "setDamage", var10);
                        if (number(maybe(var1, "getFinalDamage")) >= var2) {
                            break;
                        }
                    }
                }

                for (int var15 = 0; var15 < 16; var15++) {
                    double var13 = (var8 + var10) / 2.0;
                    call(var1, "setDamage", var13);
                    if (number(maybe(var1, "getFinalDamage")) > var2) {
                        var10 = var13;
                    } else {
                        var8 = var13;
                    }
                }

                call(var1, "setDamage", var8);
            }
        }
    }

    private void capFinal(Object var1, double var2) {
        double var4 = number(maybe(var1, "getFinalDamage"));
        if (var4 > var2) {
            this.damageTo(var1, var2);
        }
    }

    private void meleeBonus(Object var1, double var2) {
        double var4 = number(call(var1, "getDamage"));
        call(var1, "setDamage", var4 + var2);
    }

    private void swap(Object var1) {
        Object var2 = call(var1, "getPlayer");
        String var3 = this.relic(this.main(var2));
        if (this.known(var3)) {
            this.cancel(var1);
            if (Boolean.TRUE.equals(call(var2, "isSneaking"))) {
                this.ultimate(var2, var3);
            } else {
                this.active(var2, var3);
            }
        }
    }

    private void active(Object var1, String var2) {
        if (!LegendaryRework242.active(this, var1, var2)) {
            switch (var2) {
                case "deadpoint":
                    if (!this.unlocked(var1, 3)) {
                        this.send(var1, "&7Riposte unlocks at Spree 5.");
                        return;
                    }

                    if (!this.ready(var1, "riposte")) {
                        this.send(var1, "&7Riposte is recharging.");
                        return;
                    }

                    this.cooldown(var1, "riposte", 22.0);
                    this.counterUntil.put(this.id(var1), now() + 1250L);
                    this.sound(var1, "minecraft:item.shield.block", 1.2F, 0.9F);
                    this.particle(var1, "ENCHANT", 14, 0.35, 0.7, 0.35);
                    this.visual(var1, "phantom_thrust", 8);
                    this.send(var1, "&3Riposte armed! &7Parry the next hit.");
                    break;
                case "faultline":
                    if (!this.unlocked(var1, 3)) {
                        this.send(var1, "&7Upheaval unlocks at Spree 5.");
                        return;
                    }

                    if (!this.ready(var1, "upheaval")) {
                        this.send(var1, "&7Upheaval is recharging.");
                        return;
                    }

                    this.cooldown(var1, "upheaval", 22.0);
                    this.faultlineUpheaval(var1);
                    break;
                case "parallax":
                    if (!this.unlocked(var1, 3)) {
                        this.send(var1, "&7Arcshift unlocks at Spree 5.");
                        return;
                    }

                    UUID var5 = this.controlledArrow.get(this.id(var1));
                    if (var5 != null) {
                        LegendaryExpansion.Shot var6 = this.arrows.get(var5);
                        Object var7 = this.entityById(var1, var5);
                        if (var6 != null && var7 != null && !var6.redirected) {
                            Object var8 = call(var7, "getVelocity");
                            double var9 = number(call(var8, "length"));
                            call(var7, "setVelocity", this.vec(var1, Math.max(1.4, var9)));
                            var6.redirected = true;
                            this.sound(var1, "ENTITY_ILLUSIONER_CAST_SPELL", 0.8F, 1.6F);
                            this.visual(var7, "parallax_ricochet", 6);
                            this.controlledArrow.remove(this.id(var1));
                        }
                    } else if (this.ready(var1, "arcshift")) {
                        this.arcshiftArmed.put(this.id(var1), now() + 15000L);
                        this.send(var1, "&6Arcshift armed &7- redirect with F after the shot.");
                        this.sound(var1, "BLOCK_AMETHYST_BLOCK_CHIME", 0.8F, 1.5F);
                    } else {
                        this.send(var1, "&7Arcshift is recharging.");
                    }
                    break;
                case "crescendo":
                    if (this.bladesLeft.getOrDefault(this.id(var1), 0) > 0
                        && now() < this.bladesUntil.getOrDefault(this.id(var1), 0L)) {
                        this.fireBlade(var1);
                        return;
                    }

                    if (!this.unlocked(var1, 3)) {
                        this.send(var1, "&7Runebreak unlocks at Spree 5.");
                        return;
                    }

                    if (!this.ready(var1, "runebreak")) {
                        this.send(var1, "&7Runebreak is recharging.");
                        return;
                    }

                    this.cooldown(var1, "runebreak", 16.0);
                    this.sweep(var1, 12.0, 1.55, 4.0, "crescendo_slash", "minecraft:block.amethyst_block.resonate");
                    break;
                case "flicker":
                    if (!this.unlocked(var1, 3)) {
                        this.send(var1, "&7Feintstep unlocks at Spree 5.");
                        return;
                    }

                    if (!this.ready(var1, "feintstep")) {
                        this.send(var1, "&7Feintstep is recharging.");
                        return;
                    }

                    this.cooldown(var1, "feintstep", 18.0);
                    this.feintstep(var1);
            }
        }
    }

    private void ultimate(Object var1, String var2) {
        if (!LegendaryRework242.ultimate(this, var1, var2)) {
            if (!this.unlocked(var1, 7)) {
                this.send(var1, "&7This signature ability unlocks at Spree 15.");
            } else {
                switch (var2) {
                    case "deadpoint":
                        if (!this.ready(var1, "breakneck")) {
                            return;
                        }

                        this.cooldown(var1, "breakneck", 45.0);
                        this.breakneckUntil.put(this.id(var1), now() + 850L);
                        Object var8 = this.vec(var1, 2.45);
                        maybe(var8, "setY", 0.11);
                        call(var1, "setVelocity", var8);
                        this.sound(var1, "minecraft:entity.player.attack.sweep", 1.4F, 1.0F);
                        this.visual(var1, "deadpoint_dash", 10);
                        this.particle(var1, "CLOUD", 25, 0.6, 0.2, 0.6);

                        for (int var9 = 1; var9 <= 5; var9++) {
                            this.runLater(var9 * 2, () -> {
                                if (this.breakneckUntil.getOrDefault(this.id(var1), 0L) > now()) {
                                    this.visual(var1, "deadpoint_dash", 6);
                                }
                            });
                        }
                        break;
                    case "faultline":
                        if (!this.ready(var1, "earthsplitter")) {
                            return;
                        }

                        this.cooldown(var1, "earthsplitter", 60.0);
                        HashSet var5 = new HashSet();
                        this.sound(var1, "minecraft:block.anvil.land", 1.7F, 1.0F);

                        for (int var6 = 1; var6 <= 3; var6++) {
                            int var7 = var6;
                            this.runLater(
                                var6 * 8,
                                () -> {
                                    if (LegendaryRepair217.readyPlayer(var1)) {
                                        Object var4 = call(var1, "getWorld");
                                        Object var5x = this.vector(var1);
                                        Object var6x = call(var1, "getLocation");
                                        double var7x = number(call(var5x, "getX"));
                                        double var9x = number(call(var5x, "getZ"));
                                        double var11 = Math.max(0.001, Math.hypot(var7x, var9x));
                                        Object var13 = call(
                                            call(var6x, "clone"),
                                            "add",
                                            var7x / var11 * var7 * 3.0,
                                            0.25,
                                            var9x / var11 * var7 * 3.0
                                        );
                                        this.display(var4, var13, "faultline_wave", 12);
                                        LegendaryRepair217.wave(var1, var13, var7);

                                        for (Object var15 : this.players(var4)) {
                                            if (LegendaryRepair217.canTarget(var1, var15)
                                                && !this.id(var15).equals(this.id(var1))
                                                && this.distanceLocation(var13, var15) < 2.6 + var7 * 0.55
                                                && var5.add(this.id(var15))) {
                                                LegendaryRework242.earthHit(this, var1, var15, 4.0);
                                                LegendaryRework242.skipEarthLaunch(this, var15, 0.0, 0.8, 0.0);
                                            }
                                        }
                                    }
                                }
                            );
                        }
                        break;
                    case "parallax":
                        if (!this.ready(var1, "crossfire")) {
                            return;
                        }

                        this.cooldown(var1, "crossfire", 60.0);
                        this.crossfireArmed.put(this.id(var1), now() + 15000L);
                        this.sound(var1, "minecraft:entity.arrow.shoot", 1.0F, 1.0F);
                        this.send(var1, "&6Crossfire armed! &7Your next arrow merges with two spectral archers.");
                        this.conjureArchers(var1);
                        break;
                    case "crescendo":
                        if (!this.ready(var1, "grandfinale")) {
                            return;
                        }

                        this.cooldown(var1, "grandfinale", 55.0);
                        this.bladesLeft.put(this.id(var1), 3);
                        this.bladesUntil.put(this.id(var1), now() + 6000L);
                        this.finaleDamage.remove(this.id(var1));
                        this.send(var1, "&eGrand Finale! &7Press F to fire each summoned blade.");
                        this.sound(var1, "minecraft:block.amethyst_block.resonate", 1.5F, 0.85F);
                        this.conjureBlades(var1);
                        break;
                    case "flicker":
                        if (!this.ready(var1, "bladewaltz")) {
                            return;
                        }

                        this.cooldown(var1, "bladewaltz", 50.0);
                        this.waltzUntil.put(this.id(var1), now() + 6000L);
                        this.waltzHits.put(this.id(var1), 0);
                        this.waltzBoost(var1, true);
                        this.sound(var1, "minecraft:entity.enderman.teleport", 1.2F, 1.0F);
                        this.visual(var1, "flicker_cut", 12);
                        this.send(var1, "&aBlade Waltz! &7Three empowered strikes for 6 seconds.");
                        this.runLater(121L, () -> {
                            this.waltzBoost(var1, false);
                            this.waltzUntil.remove(this.id(var1));
                            this.waltzHits.remove(this.id(var1));
                        });
                }
            }
        }
    }

    private void damage(Object var1) {
        LegendaryRework242.bowDamage(this, var1);
        if (!LegendaryCombat216.isInternal(var1)) {
            if (!this.cancelled(var1)) {
                Object var2 = call(var1, "getEntity");
                Object var3 = call(var1, "getDamager");
                if (this.player(var2)) {
                    UUID var4 = this.id(var2);
                    if (this.counterUntil.getOrDefault(var4, 0L) > now() && this.player(var3)) {
                        call(var1, "setDamage", number(call(var1, "getDamage")) * 0.5);
                        this.counterUntil.remove(var4);
                        this.thrustUntil.put(var4, now() + 5000L);
                        this.sound(var2, "ITEM_SHIELD_BLOCK", 1.2F, 0.85F);
                        this.visual(var2, "phantom_thrust", 10);
                        this.send(var2, "&3Phantom Thrust ready &7- jab within 5 seconds.");
                    }

                    if (this.staffShield.getOrDefault(var4, 0L) > now() && this.staffShieldHealth.getOrDefault(var4, 0.0) > 0.0
                        )
                     {
                        double var5 = number(call(var1, "getFinalDamage"));
                        double var7 = this.staffShieldHealth.getOrDefault(var4, 0.0);
                        double var9 = Math.min(var5, var7);
                        this.staffShieldHealth.put(var4, var7 - var9);
                        if (var5 > 0.0) {
                            this.damageTo(var1, var5 - var9);
                        }

                        this.sound(var2, "BLOCK_AMETHYST_BLOCK_BREAK", 0.9F, 1.2F);
                        if (var7 <= var9) {
                            this.staffShield.remove(var4);
                        }
                    }
                }

                if (this.player(var3)) {
                    String var12 = this.relic(this.main(var3));
                    if (!this.known(var12)) {
                        this.legacyImpact(var3, var2, var12);
                    } else {
                        if ("faultline".equals(var12)) {
                            this.capFinal(var1, 10.0);
                        }

                        if ("deadpoint".equals(var12)) {
                            UUID var14 = this.id(var3);
                            if (this.thrustUntil.getOrDefault(var14, 0L) > now()) {
                                this.thrustUntil.remove(var14);
                                this.phantomThrust(var3);
                            }

                            if (this.breakneckUntil.getOrDefault(this.id(var3), 0L) > now()) {
                                this.capFinal(var1, 14.0);
                            }

                            if (this.unlocked(var3, 5)
                                && !Boolean.TRUE.equals(maybe(var3, "isHandRaised"))
                                && this.distance(var3, var2) > 3.55) {
                                this.meleeBonus(var1, number(call(var1, "getDamage")) * 0.2);
                                if (now() - this.lastSweetSpot.getOrDefault(this.id(var3), 0L) > 3000L) {
                                    this.reduceCooldown(var3, "lunge", 2000L);
                                    this.lastSweetSpot.put(this.id(var3), now());
                                }

                                this.sound(var3, "ENTITY_PLAYER_ATTACK_CRIT", 0.8F, 1.7F);
                            }
                        } else if ("crescendo".equals(var12)) {
                            if (Boolean.TRUE.equals(this.generatedAttack.get(this.id(var3)))) {
                                return;
                            }

                            this.staffStrike(var3, var2);
                        } else if ("flicker".equals(var12)) {
                            this.flickerStrike(var3, var2, var1);
                        }
                    }
                } else {
                    LegendaryExpansion.Shot var11 = this.arrows.get(this.id(var3));
                    if (var11 != null && this.player(var2)) {
                        double var13 = 6.0 * Math.max(0.2, var11.force);
                        if (var11.crossfire) {
                            var13 = 8.0;
                        }

                        if ((var11.bounced || var11.redirected) && this.unlocked(var11.owner, 5)) {
                            var13 += 2.0;
                            this.reduceCooldown(var11.owner, "arcshift", 5000L);
                            this.sound(var11.owner, "BLOCK_AMETHYST_BLOCK_CHIME", 1.0F, 1.5F);
                        }

                        this.damageTo(var1, var13);
                        LegendaryRepair217.bowImpact(var3, var2);
                        if (var11.crossfire && !this.crossfireAlreadyChained.contains(var11.arrow)) {
                            this.crossfireAlreadyChained.add(var11.arrow);
                            Object var15 = var11.owner;
                            this.runLater(1L, () -> this.chain(var15, var2, 3));
                        }
                    }
                }
            }
        }
    }

    private void legacyImpact(Object var1, Object var2, String var3) {
        String var4 = switch (var3) {
            case "tundra" -> "tundra_freeze";
            case "butcherer" -> "blood_butcher_cleave";
            case "stormbreaker" -> "stormbreaker_cloud";
            case "aquafier" -> "aquifer_wave";
            case "darkheart" -> "darkheart_sweep";
            case "bloodsbane" -> "bloodsbane_echo";
            default -> null;
        };
        if (var4 != null && this.ready(var1, "legacy_hit_" + var3)) {
            this.cooldown(var1, "legacy_hit_" + var3, 1.8);
            this.visual(var2, var4, 9);
            if (var3.equals("bloodsbane")) {
                this.sound(var2, "minecraft:entity.warden.heartbeat", 0.55F, 1.2F);
            }
        }
    }

    private void projectileLaunch(Object var1) {
        try {
            Object var2 = call(var1, "getEntity");
            Object var3 = maybe(var2, "getShooter");
            if (var3 != null && this.player(var3) && "hailstorm".equals(this.relic(this.main(var3)))) {
                this.visual(var2, "hailstorm_bullet", 6);
            }
        } catch (Throwable var4) {
        }
    }

    private void hurt(Object var1, Object var2, double var3) {
        if (LegendaryRepair217.canTarget(var1, var2)) {
            if (this.player(var2) && this.player(var1)) {
                if (!this.generatedAttack.getOrDefault(this.id(var1), false)) {
                    this.generatedAttack.put(this.id(var1), true);

                    try {
                        call(var2, "damage", var3, var1);
                    } finally {
                        this.generatedAttack.remove(this.id(var1));
                    }
                }
            }
        }
    }

    private void launch(Object var1, double var2, double var4, double var6) {
        Object var8 = call(var1, "getVelocity");
        call(var8, "setX", number(call(var8, "getX")) + var2);
        call(var8, "setY", Math.max(number(call(var8, "getY")), var4));
        call(var8, "setZ", number(call(var8, "getZ")) + var6);
        call(var1, "setVelocity", var8);
    }

    private void knock(Object var1, Object var2, double var3, double var5) {
        Object var7 = call(var2, "getLocation");
        Object var8 = call(var1, "getLocation");
        Object var9 = call(var8, "toVector");
        call(var9, "subtract", call(var7, "toVector"));
        call(var9, "setY", 0.0);
        if (number(call(var9, "length")) < 0.1) {
            var9 = this.vec(var2, 1.0);
        }

        this.normalize(var9);
        call(var9, "multiply", var3);
        call(var9, "setY", var5);
        call(var1, "setVelocity", var9);
    }

    private void interact(Object var1) {
        if (!LegendaryRework242.bowInteract(var1)) {
            Object var2 = call(var1, "getPlayer");
            String var3 = this.relic(this.main(var2));
            if (this.known(var3)) {
                Object var4 = maybe(var1, "getHand");
                if (var4 == null || String.valueOf(var4).equals("HAND")) {
                    String var5 = String.valueOf(call(var1, "getAction"));
                    if ("deadpoint".equals(var3) && var5.startsWith("LEFT_CLICK")) {
                        UUID var6 = this.id(var2);
                        if (this.thrustUntil.getOrDefault(var6, 0L) > now()) {
                            this.thrustUntil.remove(var6);
                            this.phantomThrust(var2);
                        }
                    }

                    if ("parallax".equals(var3) && var5.startsWith("RIGHT_CLICK")) {
                        if (!this.ready(var2, "parallax_shot")) {
                            this.cancel(var1);
                            this.send(var2, "&7Parallax is reloading.");
                            return;
                        }

                        this.maintainAmmo(var2);
                        LegendaryRepair217.bowDraw(var1, var2, this.dummyArrowSlots);
                        if (this.dummyArrowSlots.getOrDefault(this.id(var2), -2) == -1) {
                            this.cancel(var1);
                            LegendaryRepair217.fullInventoryCue(var2);
                            this.runLater(14L, () -> {
                                if (LegendaryRepair217.readyPlayer(var2)) {
                                    if ("parallax".equals(this.relic(this.main(var2))) && this.ready(var2, "parallax_shot")) {
                                        this.launchArrow(var2, 1.0);
                                    }
                                }
                            });
                        }
                    }
                }
            }
        }
    }

    private void phantomThrust(Object var1) {
        LegendaryRework242.phantom(this, var1);
    }

    private void faultlineUpheaval(Object var1) {
        LegendaryRework242.upheaval(this, var1);
    }

    private void breakneck(Object var1) {
    }

    private void held(Object var1) {
        Recovery251.legendary_onHeld(var1);
        Object var2 = call(var1, "getPlayer");
        Object var3 = call(var2, "getInventory");
        int var4 = ((Number)call(var1, "getNewSlot")).intValue();
        Object var5 = call(var3, "getItem", var4);
        String var6 = this.relic(var5);
        String var7 = this.lastHeld.getOrDefault(this.id(var2), this.relic(this.main(var2)));
        if (!"flicker".equals(var6) && "flicker".equals(var7)) {
            this.lastOtherHeld.put(this.id(var2), now());
        }

        if (!"flicker".equals(var6)) {
            this.lastOtherHeld.putIfAbsent(this.id(var2), now());
        }

        if ("flicker".equals(var6)
            && !"flicker".equals(var7)
            && this.unlocked(var2, 5)
            && now() - this.lastOtherHeld.getOrDefault(this.id(var2), now()) >= 2000L) {
            this.quickdrawUntil.put(this.id(var2), now() + 2500L);
            this.sound(var2, "ITEM_ARMOR_EQUIP_CHAIN", 0.65F, 1.7F);
            this.send(var2, "&aQuickdraw primed!");
        }

        this.lastHeld.put(this.id(var2), var6);
        if (!"parallax".equals(var6)) {
            this.removeAmmo(var2);
        }

        if ("parallax".equals(var6)) {
            this.runLater(1L, () -> this.maintainAmmo(var2));
        }

        if ("deadpoint".equals(var6)) {
            this.runLater(1L, () -> this.syncLunge(var2));
        }

        if ("faultline".equals(var6)) {
            this.runLater(1L, () -> this.syncWindBurst(var2));
        }
    }

    private void staffStrike(Object var1, Object var2) {
        UUID var3 = this.id(var1);
        long var4 = now();
        ArrayDeque<Long> var6 = this.staffHits.computeIfAbsent(var3, var0 -> new ArrayDeque<>());
        var6.addLast(var4);

        while (!var6.isEmpty() && var4 - var6.peekFirst() > 7000L) {
            var6.removeFirst();
        }

        if (var6.size() >= 3) {
            var6.clear();
            this.runLater(1L, () -> this.sweep(var1, 5.0, 0.65, 2.0, "crescendo_slash", "ENTITY_EVOKER_CAST_SPELL"));
        }

        if (this.unlocked(var1, 5)) {
            Map<String, Long> var7 = this.timeouts().computeIfAbsent(var3, var0 -> new HashMap<>());
            String var8 = "staff_guard_hits";
            long var9 = var7.getOrDefault(var8, 0L);
            if (var4 - var9 < 4000L && this.ready(var1, "harmonic_guard")) {
                this.cooldown(var1, "harmonic_guard", 20.0);
                this.staffShield.put(var3, now() + 3000L);
                this.staffShieldHealth.put(var3, 3.0);
                var7.remove(var8);
                this.sound(var1, "BLOCK_AMETHYST_CLUSTER_HIT", 0.95F, 0.8F);
                this.visual(var1, "crescendo_rune", 14);
                this.send(var1, "&eHarmonic Guard &7absorbs 1.5 hearts for 3s.");
            } else {
                var7.put(var8, var4);
            }
        }
    }

    private Map<UUID, Map<String, Long>> timeouts() {
        return this.timeouts;
    }

    private void sweep(Object var1, double var2, double var4, double var6, String var8, String var9) {
        Object var10 = call(var1, "getWorld");
        Object var11 = call(var1, "getEyeLocation");
        Object var12 = this.normalize(this.vector(var1));
        double var13 = number(call(var12, "getX"));
        double var15 = number(call(var12, "getY"));
        double var17 = number(call(var12, "getZ"));
        HashSet var19 = new HashSet();

        for (double var20 = 1.0; var20 <= var2; var20++) {
            Object var22 = call(call(var11, "clone"), "add", var13 * var20, var15 * var20, var17 * var20);
            Object var23 = maybe(maybe(var22, "getBlock"), "getType");
            if (Boolean.TRUE.equals(maybe(var23, "isSolid"))) {
                break;
            }

            this.display(var10, var22, var8, 7);

            for (Object var25 : this.players(var10)) {
                if (LegendaryRepair217.canTarget(var1, var25) && !var25.equals(var1) && var19.add(this.id(var25))) {
                    if (this.distanceLocation(var22, var25) <= var4 + 1.0) {
                        double var26 = var6;
                        if ("crescendo_blade".equals(var8)) {
                            Map<UUID, Double> var28 = this.finaleDamage.computeIfAbsent(this.id(var1), var0 -> new HashMap<>());
                            var26 = Math.max(0.0, Math.min(var6, 8.0 - var28.getOrDefault(this.id(var25), 0.0)));
                            if (var26 > 0.0) {
                                var28.put(this.id(var25), var28.getOrDefault(this.id(var25), 0.0) + var26);
                            }
                        }

                        if (var26 > 0.0) {
                            this.hurt(var1, var25, var26);
                        }
                    } else {
                        var19.remove(this.id(var25));
                    }
                }
            }
        }

        this.sound(var1, var9, 1.2F, 0.85F);
    }

    private void conjureBlades(Object var1) {
        LegendaryRepair217.bladeOrbit(var1, this.bladesLeft, this.bladesUntil);
    }

    private void fireBlade(Object var1) {
        int var2 = this.bladesLeft.getOrDefault(this.id(var1), 0);
        if (var2 > 0) {
            this.bladesLeft.put(this.id(var1), var2 - 1);
            this.sweep(var1, 13.0, 0.75, 3.0, "crescendo_blade", "ENTITY_EVOKER_CAST_SPELL");
            this.send(var1, "&eGrand Finale: &f" + (var2 - 1) + " &7blades remaining.");
        }
    }

    private void flickerStrike(Object var1, Object var2, Object var3) {
        LegendaryRework242.flickerFX(var1, var2, var3);
        if (this.unlocked(var1, 0)) {
            Object var4 = call(var2, "getLocation");
            Object var5 = call(var1, "getLocation");
            Object var6 = call(call(var5, "toVector"), "subtract", call(var4, "toVector"));
            call(var6, "setY", 0.0);
            if (number(call(var6, "length")) > 0.05) {
                this.normalize(var6);
                Object var7 = this.vector(var2);
                call(var7, "setY", 0.0);
                this.normalize(var7);
                double var8 = number(call(var7, "dot", var6));
                UUID var10 = this.id(var1);
                UUID var11 = this.id(var2);
                long var12 = this.blindside.computeIfAbsent(var10, var0 -> new HashMap<>()).getOrDefault(var11, 0L);
                if (var8 < 0.5 && now() - var12 > 3000L) {
                    this.blindside.get(var10).put(var11, now());
                    this.meleeBonus(var3, 3.5);
                    this.sound(var1, "ENTITY_PLAYER_ATTACK_CRIT", 1.0F, 1.5F);
                    this.visual(var2, "flicker_cut", 8);
                }
            }
        }

        if (this.unlocked(var1, 5) && this.quickdrawUntil.getOrDefault(this.id(var1), 0L) > now()) {
            double var14 = number(call(var3, "getDamage"));
            double var17 = number(call(var3, "getFinalDamage"));
            LegendaryRework242.quickdraw(this, var3, Math.max(0.0, (var14 - var17) * 0.45));
            this.quickdrawUntil.remove(this.id(var1));
            this.sound(var1, "ENTITY_PLAYER_ATTACK_SWEEP", 1.0F, 1.4F);
        }

        if (this.unlocked(var1, 7) && this.waltzUntil.getOrDefault(this.id(var1), 0L) > now()) {
            int var15 = this.waltzHits.getOrDefault(this.id(var1), 0);
            if (var15 < 3) {
                int var16 = var15 + 1;

                this.meleeBonus(var3, switch (var16) {
                    case 1 -> 2.0;
                    case 2 -> 3.0;
                    default -> 4.0;
                });
                this.waltzHits.put(this.id(var1), var16);
                this.visual(var2, "flicker_cut", 12);
                this.sound(var1, "ENTITY_PLAYER_ATTACK_SWEEP", 0.8F, 1.05F + var16 * 0.16F);
            }
        }
    }

    private void feintstep(Object var1) {
        Object var2 = call(var1, "getLocation");
        this.afterimage(var1, var2);
        Object var3 = call(var1, "getVelocity");
        double var4 = number(call(var3, "getX"));
        double var6 = number(call(var3, "getZ"));
        double var8 = Math.hypot(var4, var6);
        Object var10;
        if (var8 < 0.08) {
            var10 = this.vec(var1, -1.65);
        } else {
            var10 = call(var3, "clone");
            call(var10, "setY", 0.0);
            this.normalize(var10);
            call(var10, "multiply", 1.65);
        }

        call(var10, "setY", 0.11);
        call(var1, "setVelocity", var10);
        this.sound(var1, "minecraft:entity.enderman.teleport", 0.9F, 1.2F);
        this.particle(var1, "CLOUD", 21, 0.3, 0.45, 0.3);
        this.visual(this.atLocation(call(var1, "getWorld"), var2), "flicker_afterimage", 28);
        LegendaryRework242.flickerDash(var1);
    }

    private void afterimage(Object var1, Object var2) {
        try {
            Object var3 = call(var1, "getWorld");
            Class var4 = Class.forName("org.bukkit.entity.ArmorStand");
            Object var5 = call(var3, "spawn", var2, var4);
            call(var5, "setGravity", false);
            call(var5, "setInvulnerable", true);
            maybe(var5, "setSilent", true);
            maybe(var5, "setArms", true);
            maybe(var5, "setBasePlate", false);
            Object var6 = call(var5, "getEquipment");
            Object var7 = call(var1, "getInventory");

            for (String var11 : new String[]{"Helmet", "Chestplate", "Leggings", "Boots"}) {
                Object var12 = maybe(var7, "get" + var11);
                if (var12 != null) {
                    maybe(var6, "set" + var11, var12);
                }
            }

            Object var14 = newItem("PLAYER_HEAD");
            Object var15 = call(var14, "getItemMeta");
            maybe(var15, "setOwningPlayer", var1);
            call(var14, "setItemMeta", var15);
            call(var6, "setHelmet", var14);
            Object var16 = this.main(var1);
            maybe(var6, "setItemInMainHand", var16);
            this.runLater(40L, () -> maybe(var5, "remove"));
        } catch (Throwable var13) {
        }
    }

    private void syncWindBurst(Object var1) {
        Object var2 = this.main(var1);
        if ("faultline".equals(this.relic(var2))) {
            Object var3 = this.enchant("WIND_BURST");
            if (var3 != null) {
                boolean var4 = number(maybe(var2, "getEnchantmentLevel", var3)) > 0.0;
                if (this.unlocked(var1, 5) && !var4) {
                    this.addEnchant(var2, "WIND_BURST", 1);
                    call(call(var1, "getInventory"), "setItemInMainHand", var2);
                }

                if (!this.unlocked(var1, 5) && var4) {
                    this.removeEnchant(var2, "WIND_BURST");
                    call(call(var1, "getInventory"), "setItemInMainHand", var2);
                }
            }
        }
    }

    private void syncLunge(Object var1) {
        DeadpointLunge218.sync(this, var1);
    }

    private void syncWaltz(Object var1) {
        if (this.waltzUntil.getOrDefault(this.id(var1), 0L) <= now()) {
            this.waltzBoost(var1, false);
        }
    }

    private void waltzBoost(Object var1, boolean var2) {
        try {
            Object var3 = staticField("org.bukkit.attribute.Attribute", "ATTACK_SPEED");
            if (var3 == null) {
                var3 = staticField("org.bukkit.attribute.Attribute", "GENERIC_ATTACK_SPEED");
            }

            Object var4 = call(var1, "getAttribute", var3);
            if (var4 == null) {
                return;
            }

            String var5 = "spreecore:bladewaltz_speed";
            Collection var6 = (Collection)call(var4, "getModifiers");

            for (Object var8 : new ArrayList(var6)) {
                if (String.valueOf(maybe(var8, "getKey")).equals(var5)) {
                    call(var4, "removeModifier", var8);
                }
            }

            if (!var2) {
                return;
            }

            Class var12 = Class.forName("org.bukkit.attribute.AttributeModifier");
            Class var13 = Class.forName("org.bukkit.attribute.AttributeModifier$Operation");
            Enum var9 = Enum.valueOf(var13.asSubclass(Enum.class), "ADD_NUMBER");
            Object var10 = var12.getConstructor(Class.forName("org.bukkit.NamespacedKey"), double.class, var13)
                .newInstance(this.key("spreecore", "bladewaltz_speed"), 0.5, var9);
            call(var4, "addModifier", var10);
        } catch (Throwable var11) {
        }
    }

    private void purgeVirtualAmmo(Object var1) {
        Object var2 = call(var1, "getInventory");
        if (call(var2, "getContents") instanceof Object[] var4) {
            for (int var5 = 0; var5 < var4.length; var5++) {
                if ("parallax_ammo".equals(this.relicAmmo(var4[var5]))) {
                    call(var2, "setItem", var5, null);
                }
            }

            this.dummyArrowSlots.remove(this.id(var1));
        }
    }

    private void virtualAmmoClick(Object var1) {
        if (!CreativeInventoryFix.isCreativeEvent(var1)) {
            if ("parallax_ammo".equals(this.relicAmmo(maybe(var1, "getCurrentItem")))
                || "parallax_ammo".equals(this.relicAmmo(maybe(var1, "getCursor")))) {
                this.cancel(var1);
            }
        }
    }

    private void virtualAmmoDrag(Object var1) {
        if (!CreativeInventoryFix.isCreativeEvent(var1)) {
            if ("parallax_ammo".equals(this.relicAmmo(maybe(var1, "getOldCursor")))) {
                this.cancel(var1);
            }
        }
    }

    private void virtualAmmoDrop(Object var1) {
        Object var2 = maybe(maybe(var1, "getItemDrop"), "getItemStack");
        if ("parallax_ammo".equals(this.relicAmmo(var2))) {
            this.cancel(var1);
        }
    }

    private void virtualAmmoDeath(Object var1) {
        if (maybe(var1, "getDrops") instanceof Collection var3) {
            var3.removeIf(var1x -> "parallax_ammo".equals(this.relicAmmo(var1x)));
        }

        Object var4 = maybe(var1, "getEntity");
        if (var4 != null) {
            this.dummyArrowSlots.remove(this.id(var4));
        }
    }

    private void maintainAmmo(Object var1) {
        LegendaryRepair217.maintainAmmo(var1, this.dummyArrowSlots);
    }

    private String relicAmmo(Object var1) {
        Object var2 = this.meta(var1);
        if (var2 == null) {
            return "";
        }

        Object var3 = maybe(
            call(var2, "getPersistentDataContainer"), "get", this.key("spreecore", "virtual_ammo"), this.pdcType("STRING")
        );
        return var3 instanceof String ? (String)var3 : "";
    }

    private void removeAmmo(Object var1) {
        LegendaryRepair217.removeAmmo(var1, this.dummyArrowSlots);
    }

    private void shoot(Object var1) {
        LegendaryRework242.shoot(this, var1);
    }

    private void launchArrow(Object var1, double var2) {
        if (this.ready(var1, "parallax_shot")) {
            try {
                Class var4 = Class.forName("org.bukkit.entity.Arrow");
                Object var5 = call(var1, "launchProjectile", var4);
                double var6 = 1.0 + 2.1 * var2;
                call(var5, "setVelocity", this.vec(var1, var6));
                maybe(var5, "setCritical", var2 > 0.92);
                Enum var8 = Enum.valueOf(
                    Class.forName("org.bukkit.entity.AbstractArrow$PickupStatus").asSubclass(Enum.class), "DISALLOWED"
                );
                call(var5, "setPickupStatus", var8);
                LegendaryExpansion.Shot var9 = new LegendaryExpansion.Shot(this.id(var5), var1, var2);
                var9.crossfire = this.crossfireArmed.getOrDefault(this.id(var1), 0L) > now();
                if (var9.crossfire) {
                    this.crossfireArmed.remove(this.id(var1));
                    this.conjureArchers(var1);
                    LegendaryRepair217.crossfireLaunch(var1, var5);
                    this.visual(var5, "parallax_beam", 10);
                }

                if (this.arcshiftArmed.getOrDefault(this.id(var1), 0L) > now()) {
                    this.arcshiftArmed.remove(this.id(var1));
                    this.controlledArrow.put(this.id(var1), var9.arrow);
                    this.cooldown(var1, "arcshift", 20.0);
                }

                this.arrows.put(var9.arrow, var9);
                this.cooldown(var1, "parallax_shot", 10.0);
                this.sound(
                    var1,
                    var9.crossfire ? "minecraft:entity.arrow.shoot" : "ENTITY_ARROW_SHOOT",
                    1.35F,
                    var9.crossfire ? 1.0F : 0.8F
                );
                this.particle(var1, "CRIT", 12, 0.15, 0.12, 0.15);
            } catch (Throwable var10) {
                this.log.warning("Parallax shot failed: " + var10);
            }
        }
    }

    private void impact(Object var1) {
        LegendaryRework242.bowTrail(this, var1);
    }

    private void conjureArchers(Object var1) {
        Object var2 = call(var1, "getWorld");
        Object var3 = call(var1, "getLocation");
        Object var4 = this.vector(var1);
        double var5 = number(call(var4, "getZ"));
        double var7 = -number(call(var4, "getX"));
        double var9 = Math.max(0.01, Math.hypot(var5, var7));

        for (int var14 : new int[]{-1, 1}) {
            Object var15 = call(call(var3, "clone"), "add", var14 * var5 / var9 * 1.45, 1.0, var14 * var7 / var9 * 1.45);
            this.display(var2, var15, "parallax_archer", 40);
        }
    }

    private void chain(Object var1, Object var2, int var3) {
        if (var3 > 0 && this.player(var2)) {
            Object var4 = call(var2, "getWorld");
            Object var5 = null;
            double var6 = 5.75;
            UUID var8 = this.id(var1);
            Map<UUID, Long> var9 = this.bladeVictims.computeIfAbsent(var8, var0 -> new HashMap<>());
            var9.put(this.id(var2), now() + 2500L);

            for (Object var11 : this.players(var4)) {
                if (LegendaryRepair217.canTarget(var1, var11)
                    && !this.id(var11).equals(this.id(var2))
                    && !this.id(var11).equals(var8)
                    && var9.getOrDefault(this.id(var11), 0L) < now()) {
                    double var12 = this.distance(var2, var11);
                    if (var12 < var6) {
                        var6 = var12;
                        var5 = var11;
                    }
                }
            }

            if (var5 != null) {
                var9.put(this.id(var5), now() + 2500L);
                Object var14 = var5;
                this.sound(var14, "BLOCK_AMETHYST_BLOCK_RESONATE", 1.2F, 0.85F + var3 * 0.14F);
                this.visual(var14, "parallax_beam", 12);
                this.particle(var14, "END_ROD", 16, 0.25, 0.35, 0.25);
                double var10003 = Math.max(2.0, var3 * 2.0);
                LegendaryRepair217.chainBeam(var2, var14);
                this.hurt(var1, var14, var10003);
                this.runLater(4L, () -> this.chain(var1, var14, var3 - 1));
            }
        }
    }

    private record At(Object world, Object location) {
        public Object getWorld() {
            return this.world;
        }

        public Object getLocation() {
            return this.location;
        }
    }

    private static final class Shot {
        final UUID arrow;
        final Object owner;
        final long start;
        final double force;
        boolean bounced;
        boolean redirected;
        boolean crossfire;

        Shot(UUID var1, Object var2, double var3) {
            this.arrow = var1;
            this.owner = var2;
            this.force = var3;
            this.start = LegendaryExpansion.now();
        }
    }
}
