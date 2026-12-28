package dev.howluma.spreecore;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public final class BloodsBaneTierBridge {
    private static final String ROOT = "legendary.weapons.bloodsbane.";
    private static final String SPEED_MODIFIER = "bloodsbane_relentless";
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, BloodsBaneTierBridge.Speed> SPEED = new HashMap<>();
    private static final Map<UUID, BloodsBaneTierBridge.Storm> STORMS = new HashMap<>();
    private static final Map<UUID, Long> NEXT_STORM = new HashMap<>();
    private static final ThreadLocal<Boolean> ECHOING = ThreadLocal.withInitial(() -> false);

    private BloodsBaneTierBridge() {
    }

    private static void warn(String var0, Throwable var1) {
        String var2 = var0 + ":" + var1.getClass().getSimpleName();
        if (WARNED.add(var2)) {
            LOG.warning("[Blood's Bane] " + var0 + ": " + var1);
        }
    }

    private static Class<?> clazz(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    private static Object invoke(Object var0, Method var1, Object... var2) throws ReflectiveOperationException {
        return SpreeReflectionFix.invoke(var1, var0, var2);
    }

    private static boolean accepts(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        } else {
            return !var0.isPrimitive()
                ? var0.isInstance(var1)
                : var0 == boolean.class && var1 instanceof Boolean
                    || var0 == int.class && var1 instanceof Integer
                    || var0 == long.class && var1 instanceof Long
                    || var0 == double.class && var1 instanceof Double
                    || var0 == float.class && var1 instanceof Float;
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (var0 == null) {
            throw new IllegalArgumentException("Null target for " + var1);
        }

        Method var3 = null;
        int var4 = -1;

        for (Method var8 : MethodCache.named(var0.getClass(), var1)) {
            if (var8.getName().equals(var1) && var8.getParameterCount() == var2.length) {
                Class[] var9 = var8.getParameterTypes();
                boolean var10 = true;
                int var11 = 0;

                for (int var12 = 0; var12 < var9.length; var12++) {
                    if (!accepts(var9[var12], var2[var12])) {
                        var10 = false;
                        break;
                    }

                    if (var2[var12] != null && var9[var12] == var2[var12].getClass()) {
                        var11 += 3;
                    } else if (var2[var12] != null && var9[var12].isInterface()) {
                        var11++;
                    }
                }

                if (var10 && var11 > var4) {
                    var3 = var8;
                    var4 = var11;
                }
            }
        }

        if (var3 == null) {
            throw new NoSuchMethodException(var1 + " (" + var2.length + ") on " + var0.getClass().getName());
        } else {
            return invoke(var0, var3, var2);
        }
    }

    private static Object field(Object var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    private static Object plugin(Object var0) throws ReflectiveOperationException {
        return field(var0, "plugin");
    }

    private static Object config(Object var0) throws ReflectiveOperationException {
        return call(plugin(var0), "getConfig");
    }

    private static int intVal(Object var0, String var1, int var2, int var3, int var4) {
        try {
            return Math.clamp(
                ((Number)call(config(var0), "getInt", "legendary.weapons.bloodsbane." + var1, var2)).intValue(), var3, var4
            );
        } catch (Throwable var6) {
            return var2;
        }
    }

    private static double doubleVal(Object var0, String var1, double var2, double var4, double var6) {
        try {
            return Math.max(
                var4,
                Math.min(
                    var6, ((Number)call(config(var0), "getDouble", "legendary.weapons.bloodsbane." + var1, var2)).doubleValue()
                )
            );
        } catch (Throwable var9) {
            return var2;
        }
    }

    private static UUID id(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "getUniqueId");
    }

    private static boolean isPlayer(Object var0) throws ReflectiveOperationException {
        return clazz("org.bukkit.entity.Player").isInstance(var0);
    }

    private static int streak(Object var0, Object var1) throws ReflectiveOperationException {
        Object var2 = call(plugin(var0), "streaks");
        return ((Number)call(var2, "streak", var1)).intValue();
    }

    private static Object type(Object var0, Object var1) throws ReflectiveOperationException {
        return call(var0, "type", var1);
    }

    private static boolean isBane(Object var0, Object var1) throws ReflectiveOperationException {
        return "BLOODSBANE".equals(String.valueOf(type(var0, var1)));
    }

    private static Object held(Object var0) throws ReflectiveOperationException {
        return call(call(var0, "getInventory"), "getItemInMainHand");
    }

    private static boolean enabled(Object var0) throws ReflectiveOperationException {
        return Boolean.TRUE.equals(call(config(var0), "getBoolean", "legendary.enabled", Boolean.TRUE));
    }

    private static boolean canUse(Object var0, Object var1, Object var2) throws ReflectiveOperationException {
        return BaneEligibility1846.canUse(var0, var1, var2);
    }

    private static void action(Object var0, String var1) {
        try {
            Method var2 = clazz("dev.howluma.spreecore.Text")
                .getMethod("action", clazz("org.bukkit.entity.Player"), String.class);
            invoke(null, var2, var0, var1);
        } catch (Throwable var3) {
            warn("action bar", var3);
        }
    }

    private static Object attribute(Object var0) throws ReflectiveOperationException {
        Object var1 = clazz("org.bukkit.attribute.Attribute").getField("MOVEMENT_SPEED").get(null);
        return call(var0, "getAttribute", var1);
    }

    private static Object key() throws ReflectiveOperationException {
        return clazz("org.bukkit.NamespacedKey")
            .getConstructor(String.class, String.class)
            .newInstance("spreecore", "bloodsbane_relentless");
    }

    private static void removeSpeed(Object var0) throws ReflectiveOperationException {
        Object var1 = attribute(var0);
        if (var1 != null) {
            String var2 = "spreecore:bloodsbane_relentless";
            Collection var3 = (Collection)call(var1, "getModifiers");

            for (Object var5 : new ArrayList(var3)) {
                if (var2.equals(String.valueOf(call(var5, "getKey")))) {
                    Method var6 = clazz("org.bukkit.attribute.AttributeInstance")
                        .getMethod("removeModifier", clazz("org.bukkit.attribute.AttributeModifier"));
                    invoke(var1, var6, var5);
                }
            }
        }
    }

    private static void addSpeed(Object var0, double var1) throws ReflectiveOperationException {
        Object var3 = attribute(var0);
        if (var3 != null) {
            removeSpeed(var0);
            Object var4 = clazz("org.bukkit.attribute.AttributeModifier$Operation").getField("MULTIPLY_SCALAR_1").get(null);
            Object var5 = clazz("org.bukkit.attribute.AttributeModifier")
                .getConstructor(
                    clazz("org.bukkit.NamespacedKey"), double.class, clazz("org.bukkit.attribute.AttributeModifier$Operation")
                )
                .newInstance(key(), var1, var4);
            Method var6 = clazz("org.bukkit.attribute.AttributeInstance")
                .getMethod("addTransientModifier", clazz("org.bukkit.attribute.AttributeModifier"));
            invoke(var3, var6, var5);
        }
    }

    private static void stopSpeed(UUID var0) {
        BloodsBaneTierBridge.Speed var1 = SPEED.remove(var0);
        if (var1 != null) {
            try {
                removeSpeed(var1.player);
            } catch (Throwable var3) {
                warn("remove Relentless speed", var3);
            }
        }
    }

    private static void clearCombo(Object var0, UUID var1) throws ReflectiveOperationException {
        Map var2 = (Map)field(var0, "baneCombos");
        var2.remove(var1);
    }

    private static Object getCombo(Object var0, UUID var1) throws ReflectiveOperationException {
        Map var2 = (Map)field(var0, "baneCombos");
        return var2.get(var1);
    }

    private static Object newCombo(UUID var0, int var1, long var2) throws ReflectiveOperationException {
        Class var4 = clazz("dev.howluma.spreecore.LegendaryManager$Combo");
        Constructor var5 = var4.getDeclaredConstructor(UUID.class, int.class, long.class);
        var5.setAccessible(true);
        return var5.newInstance(var0, var1, var2);
    }

    private static void setCombo(Object var0, UUID var1, UUID var2, int var3, long var4) throws ReflectiveOperationException {
        Map var6 = (Map)field(var0, "baneCombos");
        var6.put(var1, newCombo(var2, var3, var4));
    }

    private static UUID comboTarget(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "target");
    }

    private static int comboCount(Object var0) throws ReflectiveOperationException {
        return ((Number)call(var0, "count")).intValue();
    }

    private static long comboAt(Object var0) throws ReflectiveOperationException {
        return ((Number)call(var0, "at")).longValue();
    }

    private static boolean affectPlayer(Object var0, Object var1) throws ReflectiveOperationException {
        if (!isPlayer(var1)) {
            return true;
        }

        if (var0 != var1 && !id(var0).equals(id(var1))) {
            Object var2 = call(var0, "getWorld");
            if (!var2.equals(call(var1, "getWorld")) || !Boolean.TRUE.equals(call(var2, "getPVP"))) {
                return false;
            } else if (!"SPECTATOR".equals(String.valueOf(call(var1, "getGameMode")))
                && !Boolean.TRUE.equals(call(var1, "isInvulnerable"))) {
                Object var3 = call(var0, "getScoreboard");
                Object var4 = call(var3, "getEntryTeam", String.valueOf(call(var0, "getName")));
                return var4 == null
                    || !Boolean.TRUE.equals(call(var4, "hasEntry", String.valueOf(call(var1, "getName"))))
                    || Boolean.TRUE.equals(call(var4, "allowFriendlyFire"));
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static void sound(Object var0, Object var1, String var2, float var3) {
        try {
            Object var4 = clazz("org.bukkit.Sound").getField(var2).get(null);
            Method var5 = clazz("org.bukkit.World")
                .getMethod("playSound", clazz("org.bukkit.Location"), clazz("org.bukkit.Sound"), float.class, float.class);
            invoke(var0, var5, var1, var4, 0.65F, var3);
        } catch (Throwable var6) {
            warn("play sound", var6);
        }
    }

    private static void particle(Object var0, Object var1) {
        try {
            Object var2 = clazz("org.bukkit.Color")
                .getMethod("fromRGB", int.class, int.class, int.class)
                .invoke(null, 196, 35, 65);
            Object var8 = clazz("org.bukkit.Particle$DustOptions")
                .getConstructor(clazz("org.bukkit.Color"), float.class)
                .newInstance(var2, 1.1F);
            Object var9 = clazz("org.bukkit.Particle").getField("DUST").get(null);
            Method var5 = clazz("org.bukkit.World")
                .getMethod("spawnParticle", clazz("org.bukkit.Particle"), clazz("org.bukkit.Location"), int.class, Object.class);
            invoke(var0, var5, var9, var1, 3, var8);
        } catch (Throwable var7) {
            try {
                Object var3 = clazz("org.bukkit.Particle").getField("SWEEP_ATTACK").get(null);
                Method var4 = clazz("org.bukkit.World")
                    .getMethod("spawnParticle", clazz("org.bukkit.Particle"), clazz("org.bukkit.Location"), int.class);
                invoke(var0, var4, var3, var1, 1);
            } catch (Throwable var6) {
                warn("spectral particles", var6);
            }
        }
    }

    private static boolean stormLive(BloodsBaneTierBridge.Storm var0, long var1) {
        return var0 != null && var0.expires > var1;
    }

    public static boolean isEchoDamage(Object var0) {
        return Boolean.TRUE.equals(ECHOING.get());
    }

    public static void beforeHit(Object var0, Object var1, Object var2, Object var3) {
        try {
            if (!isPlayer(var2) || !BaneEligibility1846.confirmedHit(var1, var2, var3)) {
                return;
            }

            UUID var4 = id(var1);
            UUID var5 = id(var2);
            Object var6 = getCombo(var0, var4);
            if (var6 == null) {
                BloodsBaneTierBridge.Storm var21 = STORMS.get(var4);
                if (stormLive(var21, System.currentTimeMillis()) && var5.equals(var21.targetId) && var21.comboCount > 0) {
                    setCombo(var0, var4, var5, var21.comboCount, System.currentTimeMillis());
                }

                return;
            }

            if (!var5.equals(comboTarget(var6))) {
                clearCombo(var0, var4);
                stopSpeed(var4);
                return;
            }

            long var7 = System.currentTimeMillis();
            long var9 = var7 - comboAt(var6);
            int var11 = comboCount(var6);
            BloodsBaneTierBridge.Storm var12 = STORMS.get(var4);
            boolean var13 = stormLive(var12, var7);
            int var14 = intVal(var0, "relentless-unlock", 10, 0, 100);
            boolean var15 = streak(var0, var1) >= var14 && var11 >= 3;
            int var16 = intVal(var0, "combo-reset-seconds", 7, 1, 30);
            int var17 = intVal(var0, "relentless-combo-window-seconds", 10, var16, 60);
            long var18 = (var15 ? var17 : var16) * 1000L;
            if (!var13 && var9 >= var18) {
                clearCombo(var0, var4);
                stopSpeed(var4);
                return;
            }

            if (var13 || var9 >= var16 * 1000L) {
                setCombo(var0, var4, var5, var11, var7);
            }
        } catch (Throwable var20) {
            warn("before hit", var20);
        }
    }

    private static void afterHitLegacy(Object var0, Object var1, Object var2, Object var3) {
        try {
            if (!isPlayer(var2)
                || !BaneEligibility1846.confirmedHit(var1, var2, var3)
                || Boolean.TRUE.equals(call(var3, "isCancelled"))) {
                return;
            }

            UUID var4 = id(var1);
            UUID var5 = id(var2);
            Object var6 = getCombo(var0, var4);
            if (var6 == null || !var5.equals(comboTarget(var6))) {
                return;
            }

            int var7 = comboCount(var6);
            long var8 = System.currentTimeMillis();
            int var10 = streak(var0, var1);
            if (var10 >= intVal(var0, "relentless-unlock", 10, 0, 100) && var7 >= 3) {
                long var11 = var8 + 1000L * intVal(var0, "relentless-combo-window-seconds", 10, 7, 30);
                BloodsBaneTierBridge.Speed var13 = SPEED.get(var4);
                if (var13 == null) {
                    addSpeed(var1, doubleVal(var0, "relentless-speed-percent", 20.0, 0.0, 50.0) / 100.0);
                    SPEED.put(var4, new BloodsBaneTierBridge.Speed(var1, var11));
                    action(var1, "&c&lRELENTLESS &8| &7Speed boosted while combo lasts");
                } else {
                    var13.until = var11;
                }
            } else {
                stopSpeed(var4);
            }

            BloodsBaneTierBridge.Storm var16 = STORMS.get(var4);
            if (stormLive(var16, var8)) {
                var16.targetId = var5;
                var16.comboCount = var7;
                var16.lastHit = var8;
                if (var16.echoes < Math.clamp(intVal(var0, "bloodstorm-max-echoes", 5, 1, 20), 1, 20)) {
                    double var12 = ((Number)call(var3, "getDamage")).doubleValue();
                    if (var12 > 0.0 && Double.isFinite(var12)) {
                        var16.echoes++;
                        int var14 = intVal(var0, "bloodstorm-echo-delay-ticks", 10, 1, 60);
                        scheduleEcho(var0, var1, var2, var3, var16, var14);
                    }
                }
            }
        } catch (Throwable var15) {
            warn("on hit", var15);
        }
    }

    private static void scheduleEcho(
        Object var0, Object var1, Object var2, Object var3, BloodsBaneTierBridge.Storm var4, int var5
    ) throws ReflectiveOperationException {
        BloodstormEcho1847.schedule(var0, var1, var2, var3, var4, var5);
    }

    private static void applyEcho(Object var0, Object var1, Object var2, Object var3, BloodsBaneTierBridge.Storm var4) {
        BloodstormEcho1847.apply(var0, var1, var2, var3, var4);
    }

    private static void onSwapLegacy(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            Object var3 = held(var2);
            if (!isBane(var0, var3)) {
                return;
            }

            if (!enabled(var0) || !canUse(var0, var2, var3)) {
                return;
            }

            call(var1, "setCancelled", true);
            int var4 = streak(var0, var2);
            boolean var5 = Boolean.TRUE.equals(call(var2, "isSneaking"));
            if (var5) {
                int var6 = intVal(var0, "bloodstorm-unlock", 15, 0, 100);
                if (var4 < var6) {
                    action(var2, "&cBloodstorm unlocks at Spree " + var6);
                    return;
                }

                activateStorm(var0, var2);
            } else {
                int var9 = intVal(var0, "life-drain-unlock", 5, 0, 100);
                if (var4 < var9) {
                    action(var2, "&cLife Drain unlocks at Spree " + var9);
                    return;
                }

                Method var7 = var0.getClass()
                    .getDeclaredMethod("arm", clazz("org.bukkit.entity.Player"), clazz("dev.howluma.spreecore.LegendaryType"));
                var7.setAccessible(true);
                invoke(var0, var7, var2, type(var0, var3));
            }
        } catch (Throwable var8) {
            warn("ability activation", var8);
        }
    }

    private static void activateStorm(Object var0, Object var1) throws ReflectiveOperationException {
        UUID var2 = id(var1);
        long var3 = System.currentTimeMillis();
        if (NEXT_STORM.getOrDefault(var2, 0L) > var3) {
            action(var1, "&cBloodstorm: " + (NEXT_STORM.get(var2) - var3 + 999L) / 1000L + "s cooldown");
        } else {
            BloodsBaneTierBridge.Storm var5 = STORMS.get(var2);
            if (stormLive(var5, var3)) {
                action(var1, "&cBloodstorm is already active");
            } else {
                int var6 = intVal(var0, "bloodstorm-duration-seconds", 8, 1, 30);
                int var7 = intVal(var0, "bloodstorm-cooldown-seconds", 75, 1, 3600);
                Object var8 = getCombo(var0, var2);
                if (var8 != null) {
                    long var9 = var3 - comboAt(var8);
                    int var11 = streak(var0, var1) >= intVal(var0, "relentless-unlock", 10, 0, 100) && comboCount(var8) >= 3
                        ? intVal(var0, "relentless-combo-window-seconds", 10, 7, 30)
                        : 7;
                    if (var9 >= var11 * 1000L) {
                        clearCombo(var0, var2);
                        stopSpeed(var2);
                        var8 = null;
                    }
                }

                BloodsBaneTierBridge.Storm var14 = new BloodsBaneTierBridge.Storm(var2, var3 + var6 * 1000L);
                if (var8 != null) {
                    var14.targetId = comboTarget(var8);
                    var14.comboCount = comboCount(var8);
                    var14.lastHit = comboAt(var8);
                }

                STORMS.put(var2, var14);
                double var10 = 1.0;

                try {
                    var10 = ((Number)call(call(plugin(var0), "events"), "cooldownMultiplier", var1)).doubleValue();
                } catch (Throwable var13) {
                }

                NEXT_STORM.put(var2, var3 + (long)(var7 * 1000.0 * Math.max(0.05, var10)));
                Object var12 = call(var1, "getLocation");
                sound(call(var1, "getWorld"), var12, "ENTITY_WITHER_AMBIENT", 1.5F);
                particle(call(var1, "getWorld"), var12);
                action(
                    var1,
                    "&4&lBLOODSTORM &8| &7" + var6 + "s • " + intVal(var0, "bloodstorm-max-echoes", 5, 1, 20) + " echo strikes"
                );
            }
        }
    }

    public static boolean suppressRightClick(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            return isBane(var0, held(var2));
        } catch (Throwable var3) {
            warn("right click routing", var3);
            return false;
        }
    }

    private static void onTickLegacy(Object var0) {
        long var1 = System.currentTimeMillis();

        for (Entry var4 : new ArrayList<>(SPEED.entrySet())) {
            try {
                Object var5 = ((BloodsBaneTierBridge.Speed)var4.getValue()).player;
                if (((BloodsBaneTierBridge.Speed)var4.getValue()).until <= var1
                    || !Boolean.TRUE.equals(call(var5, "isOnline"))
                    || !isBane(var0, held(var5))
                    || streak(var0, var5) < intVal(var0, "relentless-unlock", 10, 0, 100)) {
                    stopSpeed((UUID)var4.getKey());
                }
            } catch (Throwable var6) {
                warn("Relentless cleanup", var6);
                stopSpeed((UUID)var4.getKey());
            }
        }

        STORMS.entrySet().removeIf(var2 -> var2.getValue().expires <= var1);
        NEXT_STORM.entrySet().removeIf(var2 -> var2.getValue() <= var1);
    }

    public static void onHeld(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            UUID var3 = id(var2);
            stopSpeed(var3);
            STORMS.remove(var3);
            clearCombo(var0, var3);
        } catch (Throwable var4) {
            warn("weapon switch cleanup", var4);
        }
    }

    private static void onDeathLegacy(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getEntity");
            UUID var3 = id(var2);
            stopSpeed(var3);
            STORMS.remove(var3);
            clearCombo(var0, var3);
        } catch (Throwable var4) {
            warn("death cleanup", var4);
        }
    }

    private static void onQuitLegacy(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            UUID var3 = id(var2);
            stopSpeed(var3);
            STORMS.remove(var3);
        } catch (Throwable var4) {
            warn("quit cleanup", var4);
        }
    }

    private static void clearAllLegacy() {
        for (UUID var1 : new ArrayList<>(SPEED.keySet())) {
            stopSpeed(var1);
        }

        SPEED.clear();
        STORMS.clear();
        NEXT_STORM.clear();
        ECHOING.remove();
    }

    private static List<String> updateLoreLegacy(List<String> var0, Object var1, boolean var2) {
        if (!"BLOODSBANE".equals(String.valueOf(var1))) {
            return var0;
        }

        ArrayList var3 = new ArrayList();
        var3.add(color("&8&lBLOOD'S BANE &7• &cCombos & Echoes"));
        var3.add(color("&8------------------------"));
        var3.add(color("&c0 &7Bloodlust &8• &7+4% damage per combo (max 40%)"));
        var3.add(color("&c3 &7Life Drain &8• &7F: timed 4.5-heart attack"));
        var3.add(color("&c5 &7Relentless &8• &7At 5 hits: +10% speed"));
        var3.add(color("&c7 &7Bloodstorm &8• &7Sneak+F: 8s, 5 echo hits"));
        var3.add(color("&8Each echo: 25% of hit damage &7| &875s cooldown"));
        if (var2) {
            var3.add(color("&8Test Copy"));
        }

        return var3;
    }

    private static String color(String var0) {
        return var0.replace('&', '§');
    }

    public static void onSwap(Object var0, Object var1) {
        BaneRuntime1848.onSwap(var0, var1);
        BloodVisual1854.afterSwap(var0, var1);
    }

    public static void afterHit(Object var0, Object var1, Object var2, Object var3) {
        afterHitLegacy(var0, var1, var2, var3);
        CrimsonThreadBridge.onHit(var0, var1, var2, var3);
        BaneFeedback1845.afterHit(var0, var1, var2, var3);
        BloodVisual1854.afterHit(var0, var1, var2, var3);
    }

    public static void onTick(Object var0) {
        onTickLegacy(var0);
        CrimsonThreadBridge.onTick(var0);
        BaneFeedback1845.tick(var0);
        BloodVisual1854.tick();
    }

    public static void onDeath(Object var0, Object var1) {
        onDeathLegacy(var0, var1);
        CrimsonThreadBridge.onDeath(var0, var1);
    }

    public static void onQuit(Object var0, Object var1) {
        onQuitLegacy(var0, var1);
        CrimsonThreadBridge.onQuit(var0, var1);
    }

    public static void clearAll() {
        clearAllLegacy();
        CrimsonThreadBridge.clearAll();
        BaneFeedback1845.clearAll();
        BloodVisual1854.clear();
    }

    public static List updateLore(List var0, Object var1, boolean var2) {
        return CrimsonThreadBridge.updateLore(updateLoreLegacy(var0, var1, var2));
    }

    private static boolean allowPlayerHit(Object var0, Object var1) {
        return BaneEligibility1846.canPursue(var0, var1);
    }

    private static final class Speed {
        final Object player;
        long until;

        Speed(Object var1, long var2) {
            this.player = var1;
            this.until = var2;
        }
    }

    private static final class Storm {
        final UUID ownerId;
        final long expires;
        int echoes;
        UUID targetId;
        int comboCount;
        long lastHit;

        Storm(UUID var1, long var2) {
            this.ownerId = var1;
            this.expires = var2;
        }
    }
}
