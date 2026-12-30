package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.PublicBukkitMethods;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DragonEgg261 {
    private static DragonEgg261 instance;
    private final Object plugin;
    private final Object listener;
    private final Logger log;
    private final Class<?> itemClass;
    private final Class<?> fallingClass;
    private final Class<?> playerClass;
    private final Map<UUID, Object> drops = new HashMap<>();
    private final Map<String, Long> warnings = new HashMap<>();
    private Object task;

    static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    static Object quiet(Object var0, String var1, Object... var2) {
        try {
            return var0 == null ? null : call(var0, var1, var2);
        } catch (Exception | LinkageError var4) {
            return null;
        }
    }

    static Class<?> cls(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    static Object b(String var0, Object... var1) throws Exception {
        return PublicBukkitMethods.staticCall(cls("org.bukkit.Bukkit"), var0, var1);
    }

    static Object field(String var0, String var1) throws Exception {
        return cls(var0).getField(var1).get(null);
    }

    static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    static String str(Object var0) {
        return String.valueOf(var0);
    }

    static int num(Object var0, int var1) {
        return var0 instanceof Number var2 ? var2.intValue() : var1;
    }

    static boolean egg(Object var0) {
        return var0 != null && "DRAGON_EGG".equals(str(quiet(var0, "getType"))) && num(quiet(var0, "getAmount"), 1) > 0;
    }

    static boolean blockEgg(Object var0) {
        return "DRAGON_EGG".equals(str(quiet(var0, "getType")));
    }

    static boolean bundle(Object var0) {
        String var1 = str(quiet(var0, "getType"));
        return var1.equals("BUNDLE") || var1.endsWith("_BUNDLE");
    }

    static boolean hasEgg(Object var0) {
        Object var1 = quiet(var0, "getInventory");
        if (quiet(var1, "getContents") instanceof Object[] var3) {
            for (Object var7 : var3) {
                if (egg(var7)) {
                    return true;
                }
            }
        }

        return egg(quiet(var1, "getItemInOffHand"));
    }

    static int doubled(int var0, boolean var1) {
        return var0 > 0 && var1 ? (int)Math.min(2147483647L, 2L * var0) : var0;
    }

    public static int reward(Object var0, int var1) {
        return doubled(var1, instance != null && hasEgg(var0));
    }

    private DragonEgg261(Object var1) throws Exception {
        this.plugin = var1;
        this.log = (Logger)call(var1, "getLogger");
        this.itemClass = cls("org.bukkit.entity.Item");
        this.fallingClass = cls("org.bukkit.entity.FallingBlock");
        this.playerClass = cls("org.bukkit.entity.Player");
        Class var2 = cls("org.bukkit.event.Listener");
        this.listener = Proxy.newProxyInstance(var2.getClassLoader(), new Class[]{var2}, DragonEgg261::objectMethod);
    }

    static Object objectMethod(Object object, Method method, Object[] objectArray) {
        return switch (method.getName()) {
            case "hashCode" -> System.identityHashCode(object);
            case "equals" -> object == objectArray[0];
            case "toString" -> "SpreeDragonEgg";
            default -> null;
        };
    }

    public static void install(Object var0) {
        if (instance == null) {
            DragonEgg261 var1 = null;

            try {
                var1 = new DragonEgg261(var0);
                var1.bind();
                instance = var1;
                var1.log.info("[DragonEgg] 2x eligible kill rewards; storage and item protection enabled.");
            } catch (Throwable var5) {
                Throwable var2 = var5;
                if (var1 != null) {
                    var1.close();
                }

                try {
                    ((Logger)call(var0, "getLogger"))
                        .log(Level.SEVERE, "[DragonEgg] Not installed; multiplier disabled; core unaffected.", var2);
                } catch (Throwable var4) {
                }
            }
        }
    }

    public static void shutdown(Object var0) {
        DragonEgg261 var1 = instance;
        instance = null;
        if (var1 != null) {
            var1.close();
        }
    }

    void close() {
        quiet(this.task, "cancel");

        try {
            PublicBukkitMethods.staticCall(cls("org.bukkit.event.HandlerList"), "unregisterAll", this.listener);
        } catch (Exception | LinkageError var2) {
        }

        this.drops.clear();
    }

    void warn(String var1, Throwable var2) {
        long var3 = System.currentTimeMillis();
        if (var3 - this.warnings.getOrDefault(var1, 0L) > 60000L) {
            this.warnings.put(var1, var3);
            this.log.log(Level.WARNING, "[DragonEgg] " + var1, var2);
        }
    }

    void reg(String var1, String var2, boolean var3, DragonEgg261.Action var4) throws Exception {
        Class var5 = cls(var1);
        Class var6 = cls("org.bukkit.plugin.EventExecutor");
        Object var7 = Proxy.newProxyInstance(var6.getClassLoader(), new Class[]{var6}, (var4x, var5x, var6x) -> {
            if (var5x.getDeclaringClass() == Object.class) {
                return objectMethod(var4x, var5x, var6x);
            }

            if (var6x != null && var6x.length >= 2 && var5.isInstance(var6x[1])) {
                try {
                    var4.run(var6x[1]);
                } catch (Throwable var8) {
                    this.warn(var1, var8);
                }

                return null;
            } else {
                return null;
            }
        });
        call(
            b("getPluginManager"),
            "registerEvent",
            var5,
            this.listener,
            field("org.bukkit.event.EventPriority", var2),
            var7,
            this.plugin,
            var3
        );
    }

    void bind() throws Exception {
        this.reg("org.bukkit.event.inventory.InventoryClickEvent", "HIGHEST", true, this::click);
        this.reg("org.bukkit.event.inventory.InventoryDragEvent", "HIGHEST", true, this::drag);
        this.reg("org.bukkit.event.inventory.InventoryMoveItemEvent", "HIGHEST", true, var0 -> {
            if (egg(call(var0, "getItem"))) {
                cancel(var0);
            }
        });
        this.reg("org.bukkit.event.inventory.InventoryPickupItemEvent", "HIGHEST", true, var1 -> {
            if (this.eggEntity(call(var1, "getItem"))) {
                cancel(var1);
            }
        });
        this.reg("org.bukkit.event.entity.EntityPickupItemEvent", "HIGHEST", true, var1 -> {
            if (this.eggEntity(call(var1, "getItem")) && !"PLAYER".equals(str(call(call(var1, "getEntity"), "getType")))) {
                cancel(var1);
            }
        });
        this.reg("org.bukkit.event.block.BlockPlaceEvent", "HIGHEST", true, var0 -> {
            if (egg(call(var0, "getItemInHand"))) {
                cancel(var0);
                notice(call(var0, "getPlayer"));
            }
        });
        this.reg("org.bukkit.event.block.BlockDispenseEvent", "HIGHEST", true, var0 -> {
            if (egg(call(var0, "getItem"))) {
                cancel(var0);
            }
        });
        this.reg("org.bukkit.event.player.PlayerInteractEvent", "HIGHEST", false, this::interact);
        this.reg("org.bukkit.event.player.PlayerInteractEntityEvent", "HIGHEST", true, this::interactEntity);
        this.reg("org.bukkit.event.player.PlayerInteractAtEntityEvent", "HIGHEST", true, this::interactEntity);
        this.reg("org.bukkit.event.player.PlayerArmorStandManipulateEvent", "HIGHEST", true, var0 -> {
            if (egg(call(var0, "getPlayerItem"))) {
                cancel(var0);
                notice(call(var0, "getPlayer"));
            }
        });
        this.reg("org.bukkit.event.entity.EntityExplodeEvent", "HIGHEST", true, this::explosion);
        this.reg("org.bukkit.event.block.BlockExplodeEvent", "HIGHEST", true, this::explosion);
        this.reg("org.bukkit.event.entity.EntityDamageEvent", "HIGHEST", false, var1 -> {
            Object var2x = call(var1, "getEntity");
            if (this.eggEntity(var2x) || this.fallingEgg(var2x)) {
                cancel(var1);
                if ("VOID".equals(str(call(var1, "getCause")))) {
                    this.rescue(var2x);
                }
            }
        });
        this.reg("org.bukkit.event.entity.ItemDespawnEvent", "HIGHEST", false, var1 -> {
            Object var2x = call(var1, "getEntity");
            if (this.eggEntity(var2x)) {
                cancel(var1);
                this.track(var2x);
            }
        });
        this.reg("org.bukkit.event.entity.ItemSpawnEvent", "MONITOR", true, var1 -> {
            Object var2x = call(var1, "getEntity");
            if (this.eggEntity(var2x)) {
                this.track(var2x);
            }
        });
        this.reg("org.bukkit.event.entity.EntitySpawnEvent", "MONITOR", true, var1 -> {
            Object var2x = call(var1, "getEntity");
            if (this.fallingEgg(var2x)) {
                this.track(var2x);
            }
        });
        this.reg("org.bukkit.event.world.EntitiesLoadEvent", "MONITOR", false, var1 -> {
            for (Object var3 : (Iterable)call(var1, "getEntities")) {
                if (this.eggEntity(var3) || this.fallingEgg(var3)) {
                    this.track(var3);
                }
            }
        });
        this.reg("org.bukkit.event.world.EntitiesUnloadEvent", "MONITOR", false, var1 -> {
            for (Object var3 : (Iterable)call(var1, "getEntities")) {
                if (this.eggEntity(var3) || this.fallingEgg(var3)) {
                    this.drops.remove(call(var3, "getUniqueId"));
                }
            }
        });
        this.reg("org.bukkit.event.entity.PlayerDeathEvent", "HIGHEST", true, this::death);

        for (Object var2 : (Iterable)b("getWorlds")) {
            for (Object var4 : (Iterable)call(var2, "getEntitiesByClass", this.itemClass)) {
                if (this.eggEntity(var4)) {
                    this.track(var4);
                }
            }

            for (Object var6 : (Iterable)call(var2, "getEntitiesByClass", this.fallingClass)) {
                if (this.fallingEgg(var6)) {
                    this.track(var6);
                }
            }
        }

        this.task = call(b("getScheduler"), "runTaskTimer", this.plugin, (Runnable) this::tick, 1L, 5L);
    }

    static void cancel(Object var0) throws Exception {
        call(var0, "setCancelled", true);
    }

    static void notice(Object var0) {
        quiet(var0, "sendMessage", "§5Dragon Egg §7- carry it in your inventory; it cannot be stored or placed.");
    }

    static void deny(Object var0, Object var1) throws Exception {
        cancel(var0);
        notice(var1);
    }

    static boolean topSlot(int var0, int var1) {
        return var0 >= 0 && var0 < var1;
    }

    void click(Object var1) throws Exception {
        Object var2 = call(var1, "getWhoClicked");
        Object var3 = call(call(var1, "getView"), "getTopInventory");
        Object var4 = call(var2, "getInventory");
        Object var5 = call(var1, "getCursor");
        Object var6 = call(var1, "getCurrentItem");
        if ((!egg(var5) || !bundle(var6)) && (!egg(var6) || !bundle(var5))) {
            int var7 = num(call(var1, "getRawSlot"), -999);
            int var8 = num(call(var3, "getSize"), 0);
            if (topSlot(var7, var8)) {
                if (egg(var5)) {
                    deny(var1, var2);
                    return;
                }

                int var9 = num(call(var1, "getHotbarButton"), -1);
                if (var9 >= 0 && var9 <= 8 && egg(call(var4, "getItem", var9))
                    || "SWAP_OFFHAND".equals(str(call(var1, "getClick"))) && egg(call(var4, "getItemInOffHand"))) {
                    deny(var1, var2);
                }
            } else if (var7 >= var8
                && yes(call(var1, "isShiftClick"))
                && egg(var6)
                && !Set.of("CRAFTING", "CREATIVE").contains(str(call(var3, "getType")))) {
                deny(var1, var2);
            }
        } else {
            deny(var1, var2);
        }
    }

    void drag(Object var1) throws Exception {
        if (egg(call(var1, "getOldCursor"))) {
            Object var2 = call(call(var1, "getView"), "getTopInventory");
            int var3 = num(call(var2, "getSize"), 0);

            for (Object var5 : (Iterable)call(var1, "getRawSlots")) {
                if (topSlot(num(var5, -1), var3)) {
                    deny(var1, call(var1, "getWhoClicked"));
                    return;
                }
            }
        }
    }

    void interact(Object var1) throws Exception {
        if (str(call(var1, "getAction")).startsWith("RIGHT_CLICK")) {
            Object var2 = call(var1, "getPlayer");
            Object var3 = call(var1, "getClickedBlock");
            Object var4 = call(var1, "getItem");
            String var5 = str(quiet(var3, "getType"));
            if (egg(var4)
                && Set.of("DECORATED_POT", "CHISELED_BOOKSHELF", "JUKEBOX", "COMPOSTER", "FLOWER_POT", "CRAFTER")
                    .contains(var5)) {
                deny(var1, var2);
            } else {
                if (var5.equals("SHELF") || var5.endsWith("_SHELF")) {
                    if (egg(var4)) {
                        deny(var1, var2);
                        return;
                    }

                    if (yes(quiet(quiet(var3, "getBlockData"), "isPowered"))) {
                        Object var6 = call(var2, "getInventory");

                        for (int var7 = 0; var7 < 9; var7++) {
                            if (egg(call(var6, "getItem", var7))) {
                                deny(var1, var2);
                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    void interactEntity(Object var1) throws Exception {
        Object var2 = call(var1, "getPlayer");
        Object var3 = call(var2, "getInventory");
        Object var4 = call(var1, "getHand");
        Object var5 = call(var3, "OFF_HAND".equals(str(var4)) ? "getItemInOffHand" : "getItemInMainHand");
        if (egg(var5)
            && Set.of("ITEM_FRAME", "GLOW_ITEM_FRAME", "ARMOR_STAND", "ALLAY", "HAPPY_GHAST")
                .contains(str(call(call(var1, "getRightClicked"), "getType")))) {
            deny(var1, var2);
        }
    }

    void explosion(Object var1) throws Exception {
        ((List)call(var1, "blockList")).removeIf(DragonEgg261::blockEgg);
    }

    boolean eggEntity(Object var1) {
        return this.itemClass.isInstance(var1) && egg(quiet(var1, "getItemStack"));
    }

    boolean fallingEgg(Object var1) {
        return this.fallingClass.isInstance(var1)
            && "DRAGON_EGG".equals(str(quiet(quiet(var1, "getBlockData"), "getMaterial")));
    }

    void track(Object var1) throws Exception {
        if (this.eggEntity(var1)) {
            call(var1, "setUnlimitedLifetime", true);
            call(var1, "setInvulnerable", true);
            call(var1, "setPersistent", true);
        }

        this.drops.put((UUID)call(var1, "getUniqueId"), var1);
    }

    void death(Object var1) throws Exception {
        Object var2 = call(var1, "getEntity");
        if (this.playerClass.isInstance(var2)) {
            Object var3 = call(var2, "getInventory");
            List var4 = (List)call(var1, "getDrops");
            List var5 = (List)call(var1, "getItemsToKeep");
            if (yes(call(var1, "getKeepInventory"))) {
                Object[] var6 = (Object[])call(var3, "getContents");
                ArrayList var7 = new ArrayList();

                for (int var8 = 0; var8 < var6.length; var8++) {
                    if (egg(var6[var8])) {
                        var7.add(call(var6[var8], "clone"));
                        call(var3, "setItem", var8, null);
                    }
                }

                if (!var7.isEmpty()) {
                    var4.removeIf(DragonEgg261::egg);
                    var5.removeIf(DragonEgg261::egg);
                    var4.addAll(var7);
                }
            } else {
                Iterator var13 = var5.iterator();

                while (var13.hasNext()) {
                    Object var15 = var13.next();
                    if (egg(var15)) {
                        var13.remove();
                        if (var4.stream().noneMatch(var1x -> egg(var1x) && Objects.equals(var1x, var15))) {
                            var4.add(var15);
                        }
                    }
                }
            }

            if (!var4.stream().noneMatch(DragonEgg261::egg)) {
                Object var14 = call(var2, "getLocation");
                Object var16 = call(var2, "getWorld");
                if (((Number)call(var14, "getY")).doubleValue() < num(call(var16, "getMinHeight"), -64) + 8) {
                    Object var17 = this.recoveryLocation();
                    Object var9 = call(var17, "getWorld");
                    Iterator var10 = var4.iterator();

                    while (var10.hasNext()) {
                        Object var11 = var10.next();
                        if (egg(var11)) {
                            Object var12 = call(var9, "dropItem", var17, var11);
                            if (this.eggEntity(var12) && yes(call(var12, "isValid"))) {
                                var10.remove();
                                this.track(var12);
                            }
                        }
                    }
                }
            }
        }
    }

    void tick() {
        for (Object var2 : new ArrayList<>(this.drops.values())) {
            try {
                UUID var3 = (UUID)call(var2, "getUniqueId");
                if (yes(call(var2, "isValid")) && (this.eggEntity(var2) || this.fallingEgg(var2))) {
                    Object var4 = call(var2, "getLocation");
                    Object var5 = call(var2, "getWorld");
                    double var6 = ((Number)call(var4, "getY")).doubleValue();
                    int var8 = num(call(var5, "getMinHeight"), -64);
                    if (var6 < var8 + 8) {
                        this.rescue(var2);
                    }
                } else {
                    this.drops.remove(var3);
                }
            } catch (Throwable var9) {
                this.warn("Tracked egg", var9);
            }
        }
    }

    Object recoveryLocation() throws Exception {
        Object var1 = null;

        for (Object var3 : (Iterable)b("getWorlds")) {
            if ("NORMAL".equals(str(call(var3, "getEnvironment")))) {
                var1 = var3;
                break;
            }
        }

        if (var1 == null) {
            throw new IllegalStateException("No normal world available for egg recovery");
        }

        Object var4 = call(var1, "getSpawnLocation");
        int var5 = num(call(var1, "getHighestBlockYAt", var4), num(call(var4, "getBlockY"), 64));
        call(var4, "setY", (double)Math.max(var5 + 2, num(call(var4, "getBlockY"), 64)));
        return var4;
    }

    void rescue(Object var1) throws Exception {
        Object var2 = this.recoveryLocation();
        Object var3 = call(var2, "getWorld");
        if (this.fallingEgg(var1)) {
            Object var4 = field("org.bukkit.Material", "DRAGON_EGG");
            Object var5 = cls("org.bukkit.inventory.ItemStack")
                .getConstructor(cls("org.bukkit.Material"), int.class)
                .newInstance(var4, 1);
            Object var6 = call(var3, "dropItem", var2, var5);
            if (!this.eggEntity(var6) || !yes(call(var6, "isValid"))) {
                return;
            }

            call(var1, "remove");
            this.drops.remove(call(var1, "getUniqueId"));
            this.track(var6);
        } else {
            if (!yes(call(var1, "teleport", var2))) {
                return;
            }

            Object var7 = cls("org.bukkit.util.Vector")
                .getConstructor(double.class, double.class, double.class)
                .newInstance(0.0, 0.0, 0.0);
            call(var1, "setVelocity", var7);
            this.track(var1);
        }

        this.log.info("[DragonEgg] Recovered a falling egg at " + str(call(var3, "getName")) + " spawn.");
    }

    @FunctionalInterface
    interface Action {
        void run(Object var1) throws Exception;
    }
}
