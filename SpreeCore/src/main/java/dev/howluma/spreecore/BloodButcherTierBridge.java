package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.UnifiedLegendaryLore;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BloodButcherTierBridge {
    private static final String PREFIX = "legendary.weapons.butcherer.";
    private static final Map<UUID, Long> CLEAVE_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> RUSH_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, BloodButcherTierBridge.Rush> ACTIVE_RUSH = new ConcurrentHashMap<>();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<Boolean> IN_CLEAVE = ThreadLocal.withInitial(() -> false);

    private BloodButcherTierBridge() {
    }

    private static Class<?> klass(String var0) throws ReflectiveOperationException {
        return Class.forName(var0);
    }

    private static Object staticValue(String var0, String var1) throws ReflectiveOperationException {
        return klass(var0).getField(var1).get(null);
    }

    private static Object invokeExact(Object var0, String var1, Class<?>[] var2, Object... var3) throws ReflectiveOperationException {
        try {
            return SpreeReflectionFix.invoke(var0.getClass().getMethod(var1, var2), var0, var3);
        } catch (InvocationTargetException var5) {
            throw new ReflectiveOperationException(var1, var5.getCause());
        }
    }

    private static Object call0(Object var0, String var1) throws ReflectiveOperationException {
        return invokeExact(var0, var1, new Class[0]);
    }

    private static Object invoke(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        Method var3 = null;

        for (Method var7 : MethodCache.named(var0.getClass(), var1)) {
            if (var7.getName().equals(var1) && var7.getParameterCount() == var2.length) {
                Class[] var8 = var7.getParameterTypes();
                boolean var9 = true;

                for (int var10 = 0; var10 < var8.length; var10++) {
                    if (var2[var10] == null) {
                        if (var8[var10].isPrimitive()) {
                            var9 = false;
                        }
                    } else {
                        Class var11 = var8[var10];
                        if (var11.isPrimitive()) {
                            var11 = box(var11);
                        }

                        if (!var11.isAssignableFrom(var2[var10].getClass())) {
                            var9 = false;
                            break;
                        }
                    }
                }

                if (var9) {
                    var3 = var7;
                    break;
                }
            }
        }

        if (var3 == null) {
            throw new NoSuchMethodException(var0.getClass().getName() + "." + var1 + "(" + var2.length + ")");
        }

        try {
            return SpreeReflectionFix.invoke(var3, var0, var2);
        } catch (InvocationTargetException var12) {
            throw new ReflectiveOperationException(var1, var12.getCause());
        }
    }

    private static Class<?> box(Class<?> var0) {
        if (var0 == int.class) {
            return Integer.class;
        } else if (var0 == double.class) {
            return Double.class;
        } else if (var0 == boolean.class) {
            return Boolean.class;
        } else if (var0 == float.class) {
            return Float.class;
        } else if (var0 == long.class) {
            return Long.class;
        } else if (var0 == byte.class) {
            return Byte.class;
        } else if (var0 == short.class) {
            return Short.class;
        } else {
            return var0 == char.class ? Character.class : var0;
        }
    }

    private static Object plugin(Object var0) throws ReflectiveOperationException {
        Field var1 = var0.getClass().getDeclaredField("plugin");
        var1.setAccessible(true);
        return var1.get(var0);
    }

    private static Object config(Object var0) throws ReflectiveOperationException {
        return call0(plugin(var0), "getConfig");
    }

    private static boolean bool(Object var0, String var1, boolean var2) throws ReflectiveOperationException {
        return (Boolean)invoke(var0, "getBoolean", var1, var2);
    }

    private static int integer(Object var0, String var1, int var2) throws ReflectiveOperationException {
        return ((Number)invoke(var0, "getInt", var1, var2)).intValue();
    }

    private static double number(Object var0, String var1, double var2) throws ReflectiveOperationException {
        return ((Number)invoke(var0, "getDouble", var1, var2)).doubleValue();
    }

    private static UUID uuid(Object var0) throws ReflectiveOperationException {
        return (UUID)call0(var0, "getUniqueId");
    }

    private static boolean butcher(Object var0, Object var1) throws ReflectiveOperationException {
        if (var1 == null) {
            return false;
        }

        Object var2 = invokeExact(var0, "type", new Class[]{klass("org.bukkit.inventory.ItemStack")}, var1);
        return var2 != null && "BUTCHERER".equals(var2.toString());
    }

    private static boolean enabled(Object var0) throws ReflectiveOperationException {
        return bool(config(var0), "legendary.enabled", true);
    }

    private static int streak(Object var0, Object var1) throws ReflectiveOperationException {
        Object var2 = plugin(var0);
        Object var3 = call0(var2, "streaks");
        return Math.max(
            0, ((Number)invokeExact(var3, "streak", new Class[]{klass("org.bukkit.OfflinePlayer")}, var1)).intValue()
        );
    }

    private static void action(Object var0, String var1) {
        try {
            SpreeReflectionFix.invoke(
                klass("dev.howluma.spreecore.Text").getMethod("action", klass("org.bukkit.entity.Player"), String.class),
                null,
                new Object[]{var0, var1}
            );
        } catch (Exception var3) {
            warn("action", var3);
        }
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            System.err.println("[SpreeCore/BloodButcher] " + var0 + ": " + var1);
        }
    }

    private static Object relicType(Object var0, Object var1) throws ReflectiveOperationException {
        return var1 == null ? null : invokeExact(var0, "type", new Class[]{klass("org.bukkit.inventory.ItemStack")}, var1);
    }

    public static boolean suppressRightClick(Object var0, Object var1) {
        try {
            Object var2 = call0(var1, "getPlayer");
            Object var3 = call0(var2, "getInventory");
            Object var4 = call0(var1, "getHand");
            if ("HAND".equals(String.valueOf(var4))) {
                return relicType(var0, call0(var3, "getItemInMainHand")) != null;
            } else {
                return "OFF_HAND".equals(String.valueOf(var4))
                    ? relicType(var0, call0(var3, "getItemInOffHand")) != null
                    : false;
            }
        } catch (ReflectiveOperationException var5) {
            warn("right click suppression", var5);
            return false;
        }
    }

    private static void activateRegularRelic(Object var0, Object var1, Object var2, Object var3) throws ReflectiveOperationException {
        Class var4 = klass("org.bukkit.entity.Player");
        Class var5 = klass("dev.howluma.spreecore.LegendaryType");
        Method var6 = var0.getClass().getDeclaredMethod("canUse", var4, klass("org.bukkit.inventory.ItemStack"), var5);
        var6.setAccessible(true);
        if ((Boolean)SpreeReflectionFix.invoke(var6, var0, new Object[]{var1, var2, var3})) {
            String var7 = String.valueOf(var3);

            String var8 = switch (var7) {
                case "TUNDRA", "HAILSTORM", "BLOODSBANE" -> "arm";
                case "STORMBREAKER" -> "activateStormbreaker";
                case "AQUAFIER" -> "activateAquafier";
                case "DARKHEART" -> "activateDarkheart";
                default -> null;
            };
            if (var8 != null) {
                Method var11 = var0.getClass().getDeclaredMethod(var8, var4, var5);
                var11.setAccessible(true);
                SpreeReflectionFix.invoke(var11, var0, new Object[]{var1, var3});
            }
        }
    }

    public static void onSwap(Object var0, Object var1) {
        try {
            if (!enabled(var0)) {
                return;
            }

            Object var2 = call0(var1, "getPlayer");
            Object var3 = call0(var2, "getInventory");
            Object var4 = call0(var3, "getItemInMainHand");
            Object var5 = call0(var3, "getItemInOffHand");
            Object var6 = relicType(var0, var4);
            Object var7 = var4;
            if (var6 == null) {
                var6 = relicType(var0, var5);
                var7 = var5;
            }

            if (var6 == null) {
                return;
            }

            invoke(var1, "setCancelled", true);
            boolean var8 = (Boolean)call0(var2, "isSneaking");
            if (!"BUTCHERER".equals(String.valueOf(var6))) {
                if (!var8) {
                    action(var2, "&7Activate this legendary with &bSneak + Offhand&7.");
                    return;
                }

                int var14 = integer(config(var0), "legendary.active-unlock-killstreak", 5);
                if (streak(var0, var2) < var14) {
                    action(var2, "&7Requires &e" + var14 + " &7Spree to unlock this action.");
                    return;
                }

                activateRegularRelic(var0, var2, var7, var6);
                return;
            }

            Object var9 = config(var0);
            int var10 = streak(var0, var2);
            if (var8) {
                int var11 = integer(var9, "legendary.weapons.butcherer.crimson-cleave-unlock", 15);
                if (var10 < var11) {
                    action(var2, "&cCrimson Cleave unlocks at &e" + var11 + " &cSpree.");
                    return;
                }

                crimsonCleave(var0, var2, var9);
            } else {
                int var15 = integer(var9, "legendary.weapons.butcherer.blood-rush-unlock", 5);
                if (var10 < var15) {
                    action(var2, "&cBlood Rush unlocks at &e" + var15 + " &cSpree.");
                    return;
                }

                activateBloodRush(var0, var2, var9);
            }
        } catch (InvocationTargetException var12) {
            warn("swap ability", var12.getCause());
        } catch (ReflectiveOperationException var13) {
            warn("swap ability", var13);
        }
    }

    private static Object healthAttribute(Object var0) throws ReflectiveOperationException {
        return invoke(var0, "getAttribute", staticValue("org.bukkit.attribute.Attribute", "MAX_HEALTH"));
    }

    private static Object healthModifier(double var0) throws ReflectiveOperationException {
        Class var2 = klass("org.bukkit.NamespacedKey");
        Object var3 = SpreeReflectionFix.invoke(
            var2.getMethod("fromString", String.class), null, new Object[]{"spreecore:blood_rush_health"}
        );
        Class var4 = klass("org.bukkit.attribute.AttributeModifier$Operation");
        Object var5 = var4.getField("ADD_NUMBER").get(null);
        return klass("org.bukkit.attribute.AttributeModifier")
            .getConstructor(var2, double.class, var4)
            .newInstance(var3, -2.0 * var0, var5);
    }

    private static Object getOwnedModifier(Object var0) throws ReflectiveOperationException {
        if (var0 == null) {
            return null;
        }

        for (Object var3 : (Collection)call0(var0, "getModifiers")) {
            Object var4 = call0(var3, "getKey");
            if ("spreecore:blood_rush_health".equals(String.valueOf(var4))) {
                return var3;
            }
        }

        return null;
    }

    private static void removeOwnedModifier(Object var0) throws ReflectiveOperationException {
        Object var1 = getOwnedModifier(var0);
        if (var1 != null) {
            invoke(var0, "removeModifier", var1);
        }
    }

    private static boolean restoreRush(Object var0, boolean var1) {
        try {
            BloodButcherTierBridge.Rush var2 = ACTIVE_RUSH.remove(uuid(var0));
            Object var3 = healthAttribute(var0);
            removeOwnedModifier(var3);
            if (var2 != null && var1 && !Boolean.TRUE.equals(call0(var0, "isDead"))) {
                double var4 = ((Number)call0(var0, "getHealth")).doubleValue();
                double var6 = ((Number)call0(var3, "getValue")).doubleValue();
                double var8 = Math.min(var6, var4 + var2.clampedHealth());
                if (var8 > var4) {
                    invoke(var0, "setHealth", var8);
                }
            }

            return var2 != null;
        } catch (ReflectiveOperationException var10) {
            warn("restore blood rush", var10);
            return false;
        }
    }

    private static double cooldownMultiplier(Object var0, Object var1) {
        try {
            return Math.max(0.1, ((Number)invoke(call0(plugin(var0), "events"), "cooldownMultiplier", var1)).doubleValue());
        } catch (ReflectiveOperationException var3) {
            return 1.0;
        }
    }

    public static int bloodRushCooldown(Object var0) {
        try {
            if (var0 != null) {
                return Math.max(1, integer(var0, "legendary.weapons.butcherer.blood-rush-cooldown-seconds", 50));
            }
        } catch (ReflectiveOperationException var2) {
        }

        return 50;
    }

    private static void activateBloodRush(Object var0, Object var1, Object var2) throws ReflectiveOperationException {
        long var3 = System.currentTimeMillis();
        UUID var5 = uuid(var1);
        long var6 = RUSH_COOLDOWNS.getOrDefault(var5, 0L);
        if (var6 > var3) {
            action(var1, "&cBlood Rush &7recharges in &e" + (var6 - var3 + 999L) / 1000L + "s");
        } else if (ACTIVE_RUSH.containsKey(var5)) {
            action(var1, "&cBlood Rush &7is already active.");
        } else {
            int var8 = Math.max(1, integer(var2, "legendary.weapons.butcherer.strength-seconds", 10));
            Object var9 = healthAttribute(var1);
            if (var9 == null) {
                action(var1, "&cCannot use Blood Rush: maximum health unavailable.");
            } else {
                double var10 = ((Number)call0(var9, "getValue")).doubleValue();
                double var12 = ((Number)call0(var1, "getHealth")).doubleValue();
                double var14 = Math.max(0.5, number(var2, "legendary.weapons.butcherer.sacrifice-hearts", 5.0));
                if (var10 <= 2.0 * var14 + 2.0) {
                    action(var1, "&cNot enough maximum hearts to use Blood Rush.");
                } else {
                    removeOwnedModifier(var9);
                    Object var16 = healthModifier(var14);
                    invoke(var9, "addTransientModifier", var16);
                    boolean var17 = false;

                    try {
                        double var18 = ((Number)call0(var9, "getValue")).doubleValue();
                        double var20 = Math.min(var18, var12);
                        if (var20 < var12) {
                            invoke(var1, "setHealth", var20);
                        }

                        double var22 = ((Number)call0(var1, "getHealth")).doubleValue();
                        double var24 = Math.max(0.0, var12 - var22);
                        Class var26 = klass("org.bukkit.potion.PotionEffectType");
                        Object var27 = var26.getField("STRENGTH").get(null);
                        Method var28 = var0.getClass()
                            .getDeclaredMethod("effect", klass("org.bukkit.entity.LivingEntity"), var26, int.class, int.class);
                        var28.setAccessible(true);
                        SpreeReflectionFix.invoke(
                            var28,
                            var0,
                            new Object[]{
                                var1, var27, var8, Math.max(1, integer(var2, "legendary.weapons.butcherer.strength-level", 3))
                            }
                        );
                        long var29 = var8 * 20L;
                        BloodButcherTierBridge.Rush var31 = new BloodButcherTierBridge.Rush(
                            var1, var16, var24, var3 + var8 * 1000L
                        );
                        ACTIVE_RUSH.put(var5, var31);
                        Object var32 = SpreeReflectionFix.invoke(
                            klass("org.bukkit.Bukkit").getMethod("getScheduler"), null, new Object[0]
                        );
                        Runnable var33 = () -> {
                            if (ACTIVE_RUSH.get(var5) == var31) {
                                restoreRush(var31.player(), true);
                            }
                        };
                        invokeExact(
                            var32,
                            "runTaskLater",
                            new Class[]{klass("org.bukkit.plugin.Plugin"), Runnable.class, long.class},
                            plugin(var0),
                            var33,
                            var29
                        );
                        long var34 = (long)(bloodRushCooldown(var2) * 1000 * cooldownMultiplier(var0, var1));
                        RUSH_COOLDOWNS.put(var5, var3 + Math.max(200L, var34));
                        BloodButcherFeedback.bloodRush(
                            var1, Math.max(0.0, number(var2, "legendary.weapons.butcherer.feedback-alert-radius-blocks", 14.0))
                        );
                        action(var1, "&4&lBLOOD RUSH! &7Max health &c-" + formatAmount(var14) + " hearts &7for &f" + var8 + "s");
                        var17 = true;
                    } finally {
                        if (!var17) {
                            ACTIVE_RUSH.remove(var5);
                            removeOwnedModifier(var9);
                            double var37 = ((Number)call0(var9, "getValue")).doubleValue();
                            double var39 = ((Number)call0(var1, "getHealth")).doubleValue();
                            if (var39 < var12) {
                                invoke(var1, "setHealth", Math.min(var12, var37));
                            }
                        }
                    }
                }
            }
        }
    }

    public static void clearActiveHealth(Object var0) {
        for (BloodButcherTierBridge.Rush var2 : List.copyOf(ACTIVE_RUSH.values())) {
            restoreRush(var2.player(), true);
        }

        ACTIVE_RUSH.clear();
        RUSH_COOLDOWNS.clear();
    }

    public static void onQuit(Object var0, Object var1) {
        try {
            restoreRush(call0(var1, "getPlayer"), true);
        } catch (ReflectiveOperationException var3) {
            warn("quit", var3);
        }
    }

    public static void onDeath(Object var0, Object var1) {
        try {
            restoreRush(call0(var1, "getEntity"), false);
        } catch (ReflectiveOperationException var3) {
            warn("death", var3);
        }
    }

    public static void refreshOnlineTooltips(Object var0) {
        LegendaryItemFixes.refreshOnline(var0);
    }

    private static void refreshPlayer(Object var0, Object var1) throws ReflectiveOperationException {
        UnifiedLegendaryLore.refreshPlayer(var1, plugin(var0), false);
    }

    public static double lifesteal(double var0, double var2, double var4, double var6, double var8) {
        if (!Double.isFinite(var0) || !Double.isFinite(var2) || !Double.isFinite(var4) || !Double.isFinite(var6)) {
            return 0.0;
        } else {
            return !(var0 <= 0.0) && !(var2 <= 0.0) && !(var4 <= var2) && !(var6 <= 0.0) && !(var8 <= 0.0)
                ? Math.max(0.0, Math.min(Math.min(var0 * var6, 2.0 * var8), var4 - var2))
                : 0.0;
        }
    }

    public static boolean inSlashArc(
        double var0, double var2, double var4, double var6, double var8, double var10, double var12, double var14
    ) {
        double var16 = Math.hypot(var6, var8);
        if (!(var16 < 1.0E-5) && !(Math.abs(var2) > var14)) {
            var6 /= var16;
            var8 /= var16;
            double var18 = var0 * var6 + var4 * var8;
            double var20 = Math.abs(var0 * var8 - var4 * var6);
            return var18 > 0.0 && var18 <= var10 && var20 <= var12 && Math.hypot(var0, var4) <= var10;
        } else {
            return false;
        }
    }

    private static double maxHealth(Object var0) throws ReflectiveOperationException {
        try {
            Object var1 = staticValue("org.bukkit.attribute.Attribute", "MAX_HEALTH");
            Object var2 = invoke(var0, "getAttribute", var1);
            if (var2 != null) {
                return ((Number)call0(var2, "getValue")).doubleValue();
            }
        } catch (ReflectiveOperationException var3) {
        }

        return ((Number)call0(var0, "getMaxHealth")).doubleValue();
    }

    public static boolean skipOrdinaryOnHit(Object var0) {
        return Boolean.TRUE.equals(IN_CLEAVE.get());
    }

    public static void onFinalMeleeDamage(Object var0, Object var1) {
        if (!Boolean.TRUE.equals(IN_CLEAVE.get())) {
            try {
                if ((Boolean)call0(var1, "isCancelled") || !enabled(var0)) {
                    return;
                }

                String var2 = String.valueOf(call0(var1, "getCause"));
                if (!var2.equals("ENTITY_ATTACK") && !var2.equals("ENTITY_SWEEP_ATTACK")) {
                    return;
                }

                Object var3 = call0(var1, "getDamager");
                if (!klass("org.bukkit.entity.Player").isInstance(var3)) {
                    return;
                }

                Object var4 = call0(var1, "getEntity");
                if (var3.equals(var4) || !klass("org.bukkit.entity.LivingEntity").isInstance(var4)) {
                    return;
                }

                Object var5 = call0(var3, "getInventory");
                if (!butcher(var0, call0(var5, "getItemInMainHand"))) {
                    return;
                }

                BloodButcherFeedback.confirmBleed(var3, var4);
                Object var6 = config(var0);
                if (streak(var0, var3) < integer(var6, "legendary.weapons.butcherer.bloodthirst-unlock", 10)) {
                    return;
                }

                double var7 = ((Number)call0(var1, "getFinalDamage")).doubleValue();
                double var9 = ((Number)call0(var4, "getHealth")).doubleValue();
                double var11 = ((Number)call0(var3, "getHealth")).doubleValue();
                double var13 = lifesteal(
                    Math.min(Math.max(0.0, var7), var9),
                    var11,
                    maxHealth(var3),
                    number(var6, "legendary.weapons.butcherer.bloodthirst-fraction", 0.05),
                    number(var6, "legendary.weapons.butcherer.bloodthirst-max-hearts-per-hit", 1.0)
                );
                var13 = Math.min(var13 * Season3.healingFactor(var3), maxHealth(var3) - var11);
                if (var13 > 1.0E-5) {
                    invoke(var3, "setHealth", var11 + var13);
                    BloodButcherFeedback.bloodthirst(
                        var3, var4, var13, integer(var6, "legendary.weapons.butcherer.bloodthirst-feedback-interval-ms", 850)
                    );
                }
            } catch (ReflectiveOperationException var15) {
                warn("bloodthirst", var15);
            }
        }
    }

    private static boolean allowedTarget(Object var0, Object var1) {
        try {
            if (var1 == var0 || Boolean.TRUE.equals(call0(var1, "isDead")) || !Boolean.TRUE.equals(call0(var1, "isValid"))) {
                return false;
            } else if (klass("org.bukkit.entity.ArmorStand").isInstance(var1)) {
                return false;
            } else if (!klass("org.bukkit.entity.Player").isInstance(var1)) {
                return true;
            } else {
                Object var2 = call0(var0, "getWorld");
                if (!Boolean.TRUE.equals(call0(var2, "getPVP"))) {
                    return false;
                } else {
                    String var3 = String.valueOf(call0(var1, "getGameMode"));
                    if (!var3.equals("SPECTATOR") && !var3.equals("CREATIVE")) {
                        Object var4 = call0(var0, "getScoreboard");
                        Object var5 = invoke(var4, "getEntryTeam", call0(var1, "getName"));
                        return var5 == null
                            || !Boolean.FALSE.equals(call0(var5, "allowFriendlyFire"))
                            || !Boolean.TRUE.equals(invoke(var5, "hasEntry", call0(var0, "getName")));
                    } else {
                        return false;
                    }
                }
            }
        } catch (ReflectiveOperationException var6) {
            warn("team/PVP check", var6);
            return false;
        }
    }

    private static boolean applyTrueDamage(Object var0, Object var1, double var2) throws ReflectiveOperationException {
        return LegendaryCombat216.deal(var0, var1, var2);
    }

    private static void crimsonCleave(Object var0, Object var1, Object var2) throws ReflectiveOperationException {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            int var3 = Math.max(1, integer(var2, "legendary.weapons.butcherer.crimson-cleave-cooldown-seconds", 60));
            UUID var4 = uuid(var1);
            long var5 = System.currentTimeMillis();
            Object var7 = plugin(var0);
            double var8 = 1.0;

            try {
                var8 = ((Number)invoke(call0(var7, "events"), "cooldownMultiplier", var1)).doubleValue();
            } catch (ReflectiveOperationException var55) {
            }

            long var10 = (long)(Math.max(0.1, var8) * var3 * 1000.0);
            long var12 = CLEAVE_COOLDOWNS.getOrDefault(var4, 0L);
            if (var12 > var5) {
                action(var1, "&cCrimson Cleave &7recharges in &e" + (var12 - var5 + 999L) / 1000L + "s");
            } else {
                double var14 = Math.max(1.0, number(var2, "legendary.weapons.butcherer.crimson-cleave-reach-blocks", 6.0));
                double var16 = Math.max(0.25, number(var2, "legendary.weapons.butcherer.crimson-cleave-half-width-blocks", 3.0));
                double var18 = Math.max(1.0, number(var2, "legendary.weapons.butcherer.crimson-cleave-height-blocks", 2.5));
                double var20 = Math.max(0.0, number(var2, "legendary.weapons.butcherer.crimson-cleave-damage-hearts", 4.0) * 2.0);
                if (!(var20 <= 0.0)) {
                    Object var22 = call0(var1, "getLocation");
                    Object var23 = call0(var1, "getEyeLocation");
                    double var24 = ((Number)call0(var22, "getX")).doubleValue();
                    double var26 = ((Number)call0(var22, "getY")).doubleValue();
                    double var28 = ((Number)call0(var22, "getZ")).doubleValue();
                    Object var30 = call0(var23, "getDirection");
                    double var31 = ((Number)call0(var30, "getX")).doubleValue();
                    double var33 = ((Number)call0(var30, "getZ")).doubleValue();
                    Object var35 = call0(var1, "getWorld");
                    Collection var36 = (Collection)invoke(
                        var35, "getNearbyEntities", var22, var14 + var16, var18 + 2.0, var14 + var16
                    );
                    int var37 = 0;
                    IN_CLEAVE.set(true);

                    try {
                        for (Object var39 : var36) {
                            if (klass("org.bukkit.entity.LivingEntity").isInstance(var39) && allowedTarget(var1, var39)) {
                                Object var40 = call0(var39, "getLocation");
                                double var41 = ((Number)call0(var40, "getX")).doubleValue() - var24;
                                double var43 = ((Number)call0(var40, "getY")).doubleValue() - var26;
                                double var45 = ((Number)call0(var40, "getZ")).doubleValue() - var28;
                                if (inSlashArc(var41, var43, var45, var31, var33, var14, var16, var18)
                                    && Boolean.TRUE.equals(invoke(var1, "hasLineOfSight", var39))) {
                                    try {
                                        if (applyTrueDamage(var1, var39, var20)) {
                                            var37++;
                                            BloodHitFeedback1866.cleaveHit(var39, var1);
                                        }
                                    } catch (ReflectiveOperationException var54) {
                                        warn("crimson cleave damage", var54);
                                    }
                                }
                            }
                        }
                    } finally {
                        IN_CLEAVE.set(false);
                    }

                    CLEAVE_COOLDOWNS.put(var4, var5 + var10);
                    BloodButcherFeedback.crimsonCast(
                        var1, Math.max(0.0, number(var2, "legendary.weapons.butcherer.feedback-alert-radius-blocks", 14.0))
                    );

                    try {
                        crimsonParticles(var1, var22, var24, var26, var28, var31, var33, var14, var16);
                    } catch (ReflectiveOperationException var53) {
                        warn("cleave particles", var53);
                    }

                    action(var1, "&4&lCRIMSON CLEAVE &8| &f" + var37 + " &7confirmed hits");
                }
            }
        }
    }

    private static void sound(Object var0, String var1, float var2, float var3) throws ReflectiveOperationException {
        Object var4 = call0(var0, "getLocation");
        Object var5 = staticValue("org.bukkit.Sound", var1);
        invoke(var0, "playSound", var4, var5, var2, var3);
    }

    private static void crimsonParticles(
        Object var0, Object var1, double var2, double var4, double var6, double var8, double var10, double var12, double var14
    ) throws ReflectiveOperationException {
        double var16 = Math.hypot(var8, var10);
        if (!(var16 < 1.0E-4)) {
            var8 /= var16;
            var10 /= var16;
            Object var18 = call0(var0, "getWorld");
            Object var19 = staticValue("org.bukkit.Particle", "DUST");
            Object var20 = SpreeReflectionFix.invoke(
                klass("org.bukkit.Color").getMethod("fromRGB", int.class, int.class, int.class),
                null,
                new Object[]{200, 19, 54}
            );
            Object var21 = klass("org.bukkit.Particle$DustOptions")
                .getConstructor(klass("org.bukkit.Color"), float.class)
                .newInstance(var20, 1.4F);
            Class var22 = klass("org.bukkit.Location");

            for (byte var23 = -55; var23 <= 55; var23 += 10) {
                double var24 = Math.toRadians(var23);
                double var26 = var8 * Math.cos(var24) - var10 * Math.sin(var24);
                double var28 = var8 * Math.sin(var24) + var10 * Math.cos(var24);

                for (double var30 = 1.4; var30 <= var12; var30 += 0.75) {
                    double var32 = Math.abs(var30 * Math.sin(var24));
                    if (!(var32 > var14)) {
                        Object var34 = var22.getConstructor(klass("org.bukkit.World"), double.class, double.class, double.class)
                            .newInstance(
                                var18, var2 + var26 * var30, var4 + 1.2 + 0.2 * Math.sin(var24 * 2.0), var6 + var28 * var30
                            );
                        SpreeReflectionFix.spawnParticle(
                            var18, "spawnParticle", new Object[]{var19, var34, 1, 0.03, 0.04, 0.03, 0.0, var21}
                        );
                    }
                }
            }
        }
    }

    public static void onJoin(Object var0, Object var1) {
        try {
            Object var2 = call0(var1, "getPlayer");
            LegendaryCopperBridge.migrateInventory(var2);
            if (!ACTIVE_RUSH.containsKey(uuid(var2))) {
                removeOwnedModifier(healthAttribute(var2));
            }

            refreshPlayer(var0, var2);
        } catch (ReflectiveOperationException var3) {
            warn("legendary join refresh", var3);
        }
    }

    private static boolean refreshLore(Object var0, Object var1, int var2, Object var3) throws ReflectiveOperationException {
        if (var1 == null) {
            return false;
        }

        Object var4 = relicType(var0, var1);
        if (var4 == null) {
            return false;
        }

        Object var5 = call0(var1, "getItemMeta");
        if (var5 == null) {
            return false;
        }

        List var6 = loreFor(var4, var2, var3);
        Object var7 = call0(var5, "getLore");
        String var8 = (String)call0(var5, "getDisplayName");
        String var9 = LegendaryCopperBridge.boldName(var4);
        if (var6.equals(var7) && var9.equals(var8) && !LegendaryCopperBridge.needsRepair(var5, var4)) {
            return false;
        }

        invoke(var5, "setLore", var6);
        LegendaryCopperBridge.appearance(var5, var4);
        invoke(var1, "setItemMeta", var5);
        return true;
    }

    public static List<String> updateLore(List<String> var0, Object var1) {
        return SpreeVisualBridge.cleanLore(var0);
    }

    private static String color(String var0) {
        return var0.replace('&', '§');
    }

    private static void line(List<String> var0, String var1) {
        var0.add(color(var1));
    }

    private static void lock(List<String> var0, int var1) {
        line(var0, "&8&lLOCKED &8| &e&l" + var1 + " SPREE &7required");
    }

    public static List<String> loreFor(Object var0, int var1, Object var2) {
        List var10000 = TundraTierBridge.loreFor(var0, var1, var2);
        if (var10000 != null) {
            return SpreeVisualBridge.cleanLore(var10000);
        }

        if (var0 == null) {
            return SpreeVisualBridge.cleanLore(List.of());
        }

        String var3 = String.valueOf(var0);
        ArrayList var4 = new ArrayList();
        int var5 = Math.max(0, var1);
        boolean var6 = "BUTCHERER".equals(var3);
        String var7 = var6 ? "&c" : "&b";
        line(var4, "&8&lLEGENDARY &8&l| &7Ability Progression");
        line(var4, "&8&m----------------------------");
        line(var4, "");
        if (var6) {
            line(var4, "&c&lBLEEDING &8| &7Passive");
            line(var4, "&7Hits have a &c&l5% &7chance to cause bleeding");
            line(var4, "&7Deals &c&l1 heart &7every &f2 seconds");
            line(var4, "");
            int var8 = required(var2, "legendary.weapons.butcherer.blood-rush-unlock", 5);
            if (var5 >= var8) {
                line(var4, "&c&lBLOOD RUSH &8| &fOffhand");
                line(
                    var4,
                    "&7Lose &c&l"
                        + formatAmount(decimal(var2, "legendary.weapons.butcherer.sacrifice-hearts", 5.0))
                        + " max hearts &7for &f"
                        + required(var2, "legendary.weapons.butcherer.strength-seconds", 10)
                        + "s"
                );
                line(var4, "&7Gain &c&lStrength III &7while active");
                line(var4, "&8Cooldown &7" + bloodRushCooldown(var2) + "s");
            } else {
                lock(var4, var8);
            }

            line(var4, "");
            int var9 = required(var2, "legendary.weapons.butcherer.bloodthirst-unlock", 10);
            if (var5 >= var9) {
                line(var4, "&c&lBLOODTHIRST &8| &7Passive");
                line(var4, "&7Restore &c&l5% &7of melee damage dealt");
            } else {
                lock(var4, var9);
            }

            line(var4, "");
            int var10 = required(var2, "legendary.weapons.butcherer.crimson-cleave-unlock", 15);
            if (var5 >= var10) {
                line(var4, "&c&lCRIMSON CLEAVE &8| &fSneak + Offhand");
                line(
                    var4,
                    "&7Slash enemies ahead for &c&l"
                        + formatAmount(decimal(var2, "legendary.weapons.butcherer.crimson-cleave-damage-hearts", 4.0))
                        + " hearts"
                );
                line(
                    var4,
                    "&8Range &f"
                        + formatAmount(decimal(var2, "legendary.weapons.butcherer.crimson-cleave-reach-blocks", 6.0))
                        + " blocks &8| &7Cooldown &f"
                        + required(var2, "legendary.weapons.butcherer.crimson-cleave-cooldown-seconds", 60)
                        + "s"
                );
            } else {
                lock(var4, var10);
            }
        } else {
            line(var4, var7 + "&lPASSIVE &8| &7Always active");
            switch (var3) {
                case "TUNDRA":
                    line(var4, "&7Hits may slow enemies (&b7% chance&7)");
                    break;
                case "STORMBREAKER":
                    line(var4, "&7Chance to add &b1.5 hearts &7on hit");
                    break;
                case "AQUAFIER":
                    line(var4, "&7Four-hit combo deals &b3.5 hearts");
                    break;
                case "DARKHEART":
                    line(var4, "&7Every four hits restores &c2 hearts");
                    break;
                case "HAILSTORM":
                    line(var4, "&7Every third arrow slows its target");
                    break;
                case "BLOODSBANE":
                    line(var4, "&7Combo damage increases up to &c40%");
            }

            line(var4, "");
            int var12 = required(var2, "legendary.active-unlock-killstreak", 5);
            if (var5 >= var12) {
                line(var4, var7 + "&lACTIVE &8| &fSneak + Offhand");
                switch (var3) {
                    case "TUNDRA":
                        line(var4, "&7Prime a strike to &bfreeze &7your target");
                        break;
                    case "STORMBREAKER":
                        line(var4, "&7Call down a &bshockwave &7around you");
                        break;
                    case "AQUAFIER":
                        line(var4, "&7Absorb water for Speed III and more damage");
                        break;
                    case "DARKHEART":
                        line(var4, "&7Dash through enemies for &b3.5 hearts");
                        break;
                    case "HAILSTORM":
                        line(var4, "&7Prime the next arrow for a &b10-shot volley");
                        break;
                    case "BLOODSBANE":
                        line(var4, "&7Prime a strike to launch and strike your foe");
                }
            } else {
                lock(var4, var12);
            }
        }

        line(var4, "");
        line(var4, "&8&m----------------------------");
        return SpreeVisualBridge.cleanLore(var4);
    }

    private static double decimal(Object var0, String var1, double var2) {
        try {
            return var0 == null ? var2 : number(var0, var1, var2);
        } catch (ReflectiveOperationException var5) {
            return var2;
        }
    }

    private static String formatAmount(double var0) {
        return Math.abs(var0 - Math.rint(var0)) < 1.0E-6
            ? Long.toString(Math.round(var0))
            : String.format(Locale.ROOT, "%.1f", var0);
    }

    private static int required(Object var0, String var1, int var2) {
        try {
            return var0 == null ? var2 : Math.max(0, integer(var0, var1, var2));
        } catch (ReflectiveOperationException var4) {
            return var2;
        }
    }

    private record Rush(Object player, Object modifier, double clampedHealth, long endsAtMillis) {
    }
}
