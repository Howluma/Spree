package dev.howluma.spreecore.expansion;

import dev.howluma.spreecore.OwnParticles;
import dev.howluma.spreecore.LegendaryFx216;
import dev.howluma.spreecore.LegendaryIdentity;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DeadpointLunge218 {
    private static final String HANDLER = "spreecore_deadpoint_stab";
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, DeadpointLunge218.Hook> HOOKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> DISPLAY = new HashMap<>();
    private static volatile boolean active = true;
    private static Object group;
    private static Object relicKey;
    private static Object stringType;
    private static Object enchant;
    private static final Class<?>[] PLAYER = new Class[]{Object.class};
    private static final Class<?>[] READY = new Class[]{Object.class, String.class};
    private static final Class<?>[] CD = new Class[]{Object.class, String.class, double.class};
    private static final Class<?>[] UNLOCK = new Class[]{Object.class, int.class};

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    private static Object field(String var0, String var1) throws Exception {
        return Class.forName(var0).getField(var1).get(null);
    }

    private static Object key(String var0) throws Exception {
        return Class.forName("org.bukkit.NamespacedKey")
            .getConstructor(String.class, String.class)
            .newInstance("spreecore", var0);
    }

    private static Object group() throws Exception {
        if (group == null) {
            group = key("deadpoint_lunge");
        }

        return group;
    }

    private static Field findField(Class<?> var0, String var1) throws Exception {
        for (Class var2 = var0; var2 != null; var2 = var2.getSuperclass()) {
            try {
                Field var3 = var2.getDeclaredField(var1);
                var3.setAccessible(true);
                return var3;
            } catch (NoSuchFieldException var4) {
            }
        }

        throw new NoSuchFieldException(var0.getName() + "." + var1);
    }

    private static Object get(Object var0, String var1) throws Exception {
        return findField(var0.getClass(), var1).get(var0);
    }

    private static Object exp(Object var0, String var1, Class<?>[] var2, Object... var3) throws Exception {
        Method var4 = var0.getClass().getDeclaredMethod(var1, var2);
        var4.setAccessible(true);
        return var4.invoke(var0, var3);
    }

    private static boolean yes(Object var0, String var1) throws Exception {
        return Boolean.TRUE.equals(call(var0, var1));
    }

    private static UUID id(Object var0) throws Exception {
        return (UUID)call(var0, "getUniqueId");
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[Deadpoint] " + var0, var1);
        }
    }

    private static boolean deadpoint(Object var0) throws Exception {
        return LegendaryIdentity.canonical(var0, "deadpoint");
    }

    private static boolean prepare0(Object var0) throws Exception {
        if (!deadpoint(var0)) {
            return false;
        }

        boolean var1 = false;
        if (enchant == null) {
            try {
                enchant = field("org.bukkit.enchantments.Enchantment", "LUNGE");
            } catch (Exception var4) {
                Object var3 = Class.forName("org.bukkit.NamespacedKey")
                    .getConstructor(String.class, String.class)
                    .newInstance("minecraft", "lunge");
                enchant = PublicBukkitMethods.staticCall(Class.forName("org.bukkit.enchantments.Enchantment"), "getByKey", var3);
            }
        }

        if (enchant != null && ((Number)call(var0, "getEnchantmentLevel", enchant)).intValue() > 0) {
            call(var0, "removeEnchantment", enchant);
            var1 = true;
        }

        Object var2 = call(var0, "getItemMeta");
        Object var5 = call(var2, "getUseCooldown");
        if (!Objects.equals(group(), call(var5, "getCooldownGroup"))
            || Math.abs(((Number)call(var5, "getCooldownSeconds")).floatValue() - 0.05F) > 1.0E-4F) {
            call(var5, "setCooldownSeconds", 0.05F);
            call(var5, "setCooldownGroup", group());
            call(var2, "setUseCooldown", var5);
            call(var0, "setItemMeta", var2);
            var1 = true;
        }

        return var1;
    }

    public static void prepare(Object var0) {
        try {
            prepare0(var0);
        } catch (Throwable var2) {
            warn("Could not normalize spear", var2);
        }
    }

    private static Object normalizeMain(Object var0) throws Exception {
        Object var1 = call(var0, "getInventory");
        Object var2 = call(var1, "getItemInMainHand");
        if (prepare0(var2)) {
            call(var1, "setItemInMainHand", var2);
        }

        return var2;
    }

    private static void normalizeHotbar(Object var0) throws Exception {
        Object var1 = call(var0, "getInventory");

        for (int var2 = 0; var2 < 9; var2++) {
            Object var3 = call(var1, "getItem", var2);
            if (prepare0(var3)) {
                call(var1, "setItem", var2, var3);
            }
        }

        Object var4 = call(var1, "getItemInOffHand");
        if (prepare0(var4)) {
            call(var1, "setItemInOffHand", var4);
        }
    }

    private static long deadline(Object var0, Object var1) throws Exception {
        Map<UUID, Map<String, Long>> var2 = (Map)get(var0, "timeouts");
        return var2.getOrDefault(id(var1), Map.of()).getOrDefault("lunge", 0L);
    }

    public static int remainingTicks(long var0, long var2) {
        return (int)Math.max(0L, Math.min(200L, (var0 - var2 + 49L) / 50L));
    }

    private static void sendOverlay(Object var0, int var1) throws Exception {
        Object var2 = PublicBukkitMethods.staticCall(
            Class.forName("org.bukkit.craftbukkit.util.CraftNamespacedKey"), "toMinecraft", group()
        );
        Class var3 = Class.forName("net.minecraft.network.protocol.game.ClientboundCooldownPacket");
        Object var4 = var3.getConstructor(var2.getClass(), int.class).newInstance(var2, var1);
        Object var5 = get(call(var0, "getHandle"), "connection");
        call(var5, "send", var4);
    }

    public static void overlay(Object var0, Object var1) {
        try {
            UUID var2 = id(var1);
            long var3 = deadline(var0, var1);
            long var5 = System.currentTimeMillis();
            Long var7 = DISPLAY.get(var2);
            if (var3 > var5) {
                if (!Objects.equals(var7, var3)) {
                    sendOverlay(var1, remainingTicks(var3, var5));
                    DISPLAY.put(var2, var3);
                }
            } else if (var7 != null) {
                sendOverlay(var1, 0);
                DISPLAY.remove(var2);
            }
        } catch (Throwable var8) {
            warn("Could not send hotbar cooldown", var8);
        }
    }

    public static boolean eligible(
        boolean var0,
        boolean var1,
        boolean var2,
        boolean var3,
        boolean var4,
        boolean var5,
        boolean var6,
        boolean var7,
        boolean var8,
        boolean var9,
        int var10
    ) {
        return var0 && var1 && var2 && var3 && !var4 && !var5 && !var6 && !var7 && !var8 && !var9 && var10 >= 6;
    }

    public static void stab(Object var0, Object var1) {
        try {
            if (!active || !yes(var1, "isOnline") || yes(var1, "isDead")) {
                return;
            }

            Object var2 = normalizeMain(var1);
            if (!deadpoint(var2)) {
                return;
            }

            String var3 = String.valueOf(call(var1, "getGameMode"));
            boolean var4 = Boolean.TRUE.equals(exp(var0, "ready", READY, var1, "lunge"));
            boolean var5 = Boolean.TRUE.equals(exp(var0, "unlocked", UNLOCK, var1, 0));
            boolean var6 = "CREATIVE".equals(var3);
            if (!eligible(
                yes(var1, "isSneaking"),
                var4,
                var5,
                true,
                false,
                "SPECTATOR".equals(var3) || yes(var1, "isFlying"),
                yes(var1, "isInWater"),
                yes(var1, "isGliding"),
                yes(var1, "isInsideVehicle"),
                yes(var1, "isHandRaised"),
                var6 ? 20 : ((Number)call(var1, "getFoodLevel")).intValue()
            )) {
                return;
            }

            Object var7 = call(var1, "getLocation");
            Object var8 = call(var7, "getDirection");
            Object var9 = call(var1, "getVelocity");
            double var10 = ((Number)call(var8, "getX")).doubleValue() * 1.374;
            double var12 = ((Number)call(var8, "getZ")).doubleValue() * 1.374;
            if (Math.hypot(var10, var12) < 0.015) {
                return;
            }

            call(var9, "setX", ((Number)call(var9, "getX")).doubleValue() + var10);
            call(var9, "setZ", ((Number)call(var9, "getZ")).doubleValue() + var12);
            call(var1, "setVelocity", var9);
            exp(var0, "cooldown", CD, var1, "lunge", 10.0);
            overlay(var0, var1);
            if (!var6) {
                try {
                    call(var1, "setExhaustion", Math.min(40.0F, ((Number)call(var1, "getExhaustion")).floatValue() + 12.0F));
                } catch (Throwable var16) {
                    warn("Lunge hunger cost", var16);
                }

                try {
                    call(var1, "damageItemStack", field("org.bukkit.inventory.EquipmentSlot", "HAND"), 1);
                } catch (Throwable var15) {
                    warn("Lunge durability cost", var15);
                }
            }

            try (OwnParticles.Scope own = OwnParticles.by(var1)) {
                LegendaryFx216.entity(var1, "deadpoint_dash");
            }
            LegendaryFx216.sound(var1, "minecraft:entity.player.attack.sweep", 1.1F, 1.45F);
        } catch (Throwable var17) {
            warn("Could not process jab", var17);
        }
    }

    private static Object objectMethod(Object object, Method method, Object[] objectArray) {
        return switch (method.getName()) {
            case "toString" -> HANDLER;
            case "hashCode" -> System.identityHashCode(object);
            case "equals" -> object == objectArray[0];
            default -> null;
        };
    }

    private static void scheduleStab(Object var0, Object var1, Object var2, Object var3, Object var4) throws Exception {
        Class var5 = Class.forName("net.minecraft.network.protocol.Packet");
        Object var6 = Proxy.newProxyInstance(var5.getClassLoader(), new Class[]{var5}, (var3x, var4x, var5x) -> {
            if (var4x.getDeclaringClass() == Object.class) {
                return objectMethod(var3x, var4x, var5x);
            }

            if (var4x.getName().equals("handle")) {
                stab(var3, var4);
                return null;
            }

            try {
                return var4x.invoke(var2, var5x);
            } catch (InvocationTargetException var7) {
                throw var7.getCause();
            }
        });
        call(var0, "scheduleIfPossible", var1, var6);
    }

    private static void attach(Object var0, Object var1) throws Exception {
        UUID var2 = id(var1);
        if (!HOOKS.containsKey(var2)) {
            Object var3 = get(call(var1, "getHandle"), "connection");
            Object var4 = get(var3, "connection");
            Object var5 = get(var4, "channel");
            Object var6 = call(var5, "pipeline");
            Object var7 = get(var3, "server");
            Object var8 = call(var7, "packetProcessor");
            Class var9 = Class.forName("io.netty.channel.ChannelInboundHandler");
            Class var10 = Class.forName("net.minecraft.network.protocol.game.ServerboundPlayerActionPacket");
            Method var11 = var10.getMethod("getAction");
            Object var12 = Proxy.newProxyInstance(var9.getClassLoader(), new Class[]{var9}, (var6x, var7x, var8x) -> {
                String var9x = var7x.getName();
                if (var7x.getDeclaringClass() == Object.class) {
                    return objectMethod(var6x, var7x, var8x);
                }

                if (!var9x.equals("handlerAdded") && !var9x.equals("handlerRemoved")) {
                    Object var10x = var8x[0];
                    if (var9x.equals("channelRead")) {
                        Object var14x = var8x[1];

                        try {
                            if (active && var10.isInstance(var14x) && "STAB".equals(String.valueOf(var11.invoke(var14x)))) {
                                scheduleStab(var8, var3, var14x, var0, var1);
                            }
                        } catch (Throwable var13x) {
                            warn("STAB packet routing", var13x);
                        }

                        call(var10x, "fireChannelRead", var14x);
                        return null;
                    } else {
                        String var11x = "fire" + Character.toUpperCase(var9x.charAt(0)) + var9x.substring(1);
                        call(var10x, var11x, Arrays.copyOfRange(var8x, 1, var8x.length));
                        return null;
                    }
                } else {
                    return null;
                }
            });
            DeadpointLunge218.Hook var13 = new DeadpointLunge218.Hook(var5, var6);
            if (HOOKS.putIfAbsent(var2, var13) == null) {
                try {
                    Object var14 = call(var5, "eventLoop");
                    call(var14, "execute", (Runnable)() -> {
                        try {
                            if (!active || HOOKS.get(var2) != var13) {
                                return;
                            }

                            if (call(var6, "get", "spreecore_deadpoint_stab") == null) {
                                call(var6, "addBefore", "packet_handler", "spreecore_deadpoint_stab", var12);
                            }
                        } catch (Throwable var5x) {
                            HOOKS.remove(var2, var13);
                            warn("Could not install spear input hook", var5x);
                        }
                    });
                } catch (Throwable var15) {
                    HOOKS.remove(var2, var13);
                    throw var15;
                }
            }
        }
    }

    private static void detach(UUID var0) {
        DeadpointLunge218.Hook var1 = HOOKS.remove(var0);
        if (var1 != null) {
            try {
                Object var2 = call(var1.channel(), "eventLoop");
                call(var2, "execute", (Runnable)() -> {
                    try {
                        if (call(var1.pipeline(), "get", "spreecore_deadpoint_stab") != null) {
                            call(var1.pipeline(), "remove", "spreecore_deadpoint_stab");
                        }
                    } catch (Throwable var2x) {
                    }
                });
            } catch (Throwable var3) {
            }
        }
    }

    public static void sync(Object var0, Object var1) {
        try {
            normalizeMain(var1);
            overlay(var0, var1);
        } catch (Throwable var3) {
            warn("Could not synchronize held spear", var3);
        }
    }

    public static void tick(Object var0, Object var1) {
        try {
            attach(var0, var1);
        } catch (Throwable var4) {
            warn("Spear input unavailable on this server", var4);
        }

        try {
            normalizeHotbar(var1);
            overlay(var0, var1);
        } catch (Throwable var3) {
            warn("Could not update spear hotbar", var3);
        }
    }

    public static void event(Object var0, Object var1) {
        try {
            String var2 = var1.getClass().getSimpleName();
            if (var2.equals("PlayerItemGroupCooldownEvent") || var2.equals("PlayerItemCooldownEvent")) {
                if (Objects.equals(group(), call(var1, "getCooldownGroup"))) {
                    call(var1, "setCancelled", true);
                    Object var10 = call(var1, "getPlayer");
                    if (deadline(var0, var10) > System.currentTimeMillis()) {
                        exp(var0, "runLater", new Class[]{long.class, Runnable.class}, 1L, (Runnable)() -> {
                            try {
                                DISPLAY.remove(id(var10));
                                overlay(var0, var10);
                            } catch (Throwable var3x) {
                                warn("Could not restore spear cooldown display", var3x);
                            }
                        });
                    }
                }

                return;
            }

            if (var2.equals("PlayerJoinEvent")) {
                Object var3 = call(var1, "getPlayer");
                DISPLAY.remove(id(var3));
                tick(var0, var3);
            } else if (var2.equals("PlayerQuitEvent")) {
                Object var8 = call(var1, "getPlayer");
                UUID var4 = id(var8);
                detach(var4);
                DISPLAY.remove(var4);
            } else if (var2.equals("PlayerItemHeldEvent")) {
                Object var9 = call(var1, "getPlayer");
                Object var11 = call(var9, "getInventory");
                int var5 = ((Number)call(var1, "getNewSlot")).intValue();
                Object var6 = call(var11, "getItem", var5);
                if (prepare0(var6)) {
                    call(var11, "setItem", var5, var6);
                }

                overlay(var0, var9);
            }
        } catch (Throwable var7) {
            warn("Spear inventory event", var7);
        }
    }

    public static void start() {
        active = true;
    }

    public static void stop() {
        active = false;

        for (UUID var1 : new ArrayList<>(HOOKS.keySet())) {
            detach(var1);
        }

        DISPLAY.clear();
    }

    private record Hook(Object channel, Object pipeline) {
    }
}
