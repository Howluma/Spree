package dev.howluma.spreecore;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TundraTierBridge {
    private static final String PREFIX = "legendary.weapons.tundra.";
    private static final Map<UUID, Long> FEEDBACK = new ConcurrentHashMap<>();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private TundraTierBridge() {
    }

    private static Class<?> cls(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    private static Object field(Object var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    private static Object member(String var0, String var1) throws ReflectiveOperationException {
        return cls(var0).getField(var1).get(null);
    }

    private static boolean accepts(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        } else if (!var0.isPrimitive()) {
            return var0.isInstance(var1);
        } else if (var0 == boolean.class) {
            return var1 instanceof Boolean;
        } else if (var0 == byte.class) {
            return var1 instanceof Byte;
        } else if (var0 == short.class) {
            return var1 instanceof Short || var1 instanceof Byte;
        } else if (var0 == int.class) {
            return var1 instanceof Integer || var1 instanceof Short || var1 instanceof Byte;
        } else if (var0 == long.class) {
            return var1 instanceof Long || var1 instanceof Integer || var1 instanceof Short;
        } else if (var0 == float.class) {
            return var1 instanceof Float || var1 instanceof Integer;
        } else {
            return var0 != double.class ? false : var1 instanceof Double || var1 instanceof Float || var1 instanceof Integer;
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (var0 == null) {
            throw new NullPointerException("null owner for " + var1);
        }

        Method var3 = null;
        int var4 = Integer.MIN_VALUE;

        for (Method var8 : MethodCache.named(var0.getClass(), var1)) {
            if (var8.getName().equals(var1) && var8.getParameterCount() == var2.length) {
                Class[] var9 = var8.getParameterTypes();
                boolean var10 = true;
                byte var11 = 0;

                for (int var12 = 0; var12 < var9.length; var12++) {
                    if (!accepts(var9[var12], var2[var12])) {
                        var10 = false;
                        break;
                    }

                    if (var2[var12] != null && var9[var12].equals(var2[var12].getClass())) {
                        var11 += 4;
                    } else if (var2[var12] != null && var9[var12].isInterface()) {
                        var11 += 2;
                    }
                }

                if (var10 && var11 > var4) {
                    var3 = var8;
                    var4 = var11;
                }
            }
        }

        if (var3 == null) {
            throw new NoSuchMethodException(var0.getClass().getName() + "." + var1 + "(" + var2.length + ")");
        } else {
            return SpreeReflectionFix.invoke(var3, var0, var2);
        }
    }

    private static Object privateCall(Object var0, String var1, Class<?>[] var2, Object... var3) throws ReflectiveOperationException {
        Method var4 = var0.getClass().getDeclaredMethod(var1, var2);
        var4.setAccessible(true);
        return SpreeReflectionFix.invoke(var4, var0, var3);
    }

    private static Object plugin(Object var0) throws ReflectiveOperationException {
        return field(var0, "plugin");
    }

    private static Object config(Object var0) throws ReflectiveOperationException {
        return call(plugin(var0), "getConfig");
    }

    private static int settingInt(Object var0, String var1, int var2) {
        int var10000;
        try {
            var10000 = ((Number)call(var0, "getInt", var1, var2)).intValue();
        } catch (Exception var4) {
            return TundraBalance1845.overrideInt(var1, var2);
        }

        return TundraBalance1845.overrideInt(var1, var10000);
    }

    private static double settingDouble(Object var0, String var1, double var2) {
        double var10000;
        try {
            var10000 = ((Number)call(var0, "getDouble", var1, var2)).doubleValue();
        } catch (Exception var5) {
            return TundraBalance1845.overrideDouble(var1, var2);
        }

        return TundraBalance1845.overrideDouble(var1, var10000);
    }

    private static int streak(Object var0, Object var1) throws ReflectiveOperationException {
        Object var2 = call(plugin(var0), "streaks");
        Method var3 = var2.getClass().getMethod("streak", cls("org.bukkit.OfflinePlayer"));
        return Math.max(0, ((Number)SpreeReflectionFix.invoke(var3, var2, new Object[]{var1})).intValue());
    }

    private static Object held(Object var0) throws ReflectiveOperationException {
        return call(call(var0, "getInventory"), "getItemInMainHand");
    }

    private static boolean tundra(Object var0, Object var1) throws ReflectiveOperationException {
        Method var2 = var0.getClass().getMethod("type", cls("org.bukkit.inventory.ItemStack"));
        Object var3 = SpreeReflectionFix.invoke(var2, var0, new Object[]{var1});
        return "TUNDRA".equals(String.valueOf(var3));
    }

    private static Object tundraType() throws ReflectiveOperationException {
        return member("dev.howluma.spreecore.LegendaryType", "TUNDRA");
    }

    private static boolean canUse(Object var0, Object var1, Object var2) throws ReflectiveOperationException {
        Object var3 = tundraType();
        return Boolean.TRUE
            .equals(
                privateCall(
                    var0,
                    "canUse",
                    new Class[]{
                        cls("org.bukkit.entity.Player"),
                        cls("org.bukkit.inventory.ItemStack"),
                        cls("dev.howluma.spreecore.LegendaryType")
                    },
                    var1,
                    var2,
                    var3
                )
            );
    }

    private static boolean enabled(Object var0) throws ReflectiveOperationException {
        return Boolean.TRUE.equals(call(config(var0), "getBoolean", "legendary.enabled", true));
    }

    private static UUID uuid(Object var0) throws ReflectiveOperationException {
        return (UUID)call(var0, "getUniqueId");
    }

    private static void action(Object var0, String var1) {
        try {
            Method var2 = cls("dev.howluma.spreecore.Text").getMethod("action", cls("org.bukkit.entity.Player"), String.class);
            SpreeReflectionFix.invoke(var2, null, new Object[]{var0, var1});
        } catch (Exception var3) {
        }
    }

    private static void warn(Object var0, String var1, Throwable var2) {
        if (WARNED.add(var1 + ":" + var2.getClass().getSimpleName())) {
            try {
                Object var3 = call(plugin(var0), "getLogger");
                call(var3, "warning", "[Tundra] " + var1 + ": " + var2);
            } catch (Exception var4) {
                System.err.println("[SpreeCore/Tundra] " + var1 + ": " + var2);
            }
        }
    }

    public static boolean onSwap(Object var0, Object var1) {
        try {
            if (!enabled(var0)) {
                return false;
            }

            Object var2 = call(var1, "getPlayer");
            Object var3 = held(var2);
            if (!tundra(var0, var3)) {
                return false;
            }

            call(var1, "setCancelled", true);
            int var4 = streak(var0, var2);
            boolean var5 = Boolean.TRUE.equals(call(var2, "isSneaking"));
            if (var5) {
                int var6 = settingInt(config(var0), "legendary.weapons.tundra.glacial-rift-unlock", 15);
                if (var4 < var6) {
                    action(var2, "&b&lGLACIAL RIFT &8| &7Unlocks at &f" + var6 + " &7Spree");
                    return true;
                }

                if (!canUse(var0, var2, var3)) {
                    return true;
                }

                GlacialRiftBridge.cast(var0, var2);
            } else {
                int var9 = settingInt(config(var0), "legendary.weapons.tundra.freeze-unlock", 5);
                if (var4 < var9) {
                    action(var2, "&b&lICE LOCK &8| &7Unlocks at &f" + var9 + " &7Spree");
                    return true;
                }

                if (!canUse(var0, var2, var3)) {
                    return true;
                }

                Object var7 = tundraType();
                privateCall(
                    var0,
                    "arm",
                    new Class[]{cls("org.bukkit.entity.Player"), cls("dev.howluma.spreecore.LegendaryType")},
                    var2,
                    var7
                );
            }

            return true;
        } catch (Throwable var8) {
            warn(var0, "offhand", var8);
            return false;
        }
    }

    public static boolean suppressRightClick(Object var0, Object var1) {
        try {
            Object var2 = call(var1, "getPlayer");
            Object var3 = held(var2);
            return tundra(var0, var3);
        } catch (Throwable var4) {
            warn(var0, "right-click", var4);
            return false;
        }
    }

    private static void onDamageLegacy(Object var0, Object var1) {
        try {
            if (!enabled(var0) || Boolean.TRUE.equals(call(var1, "isCancelled"))) {
                return;
            }

            Object var2 = call(var1, "getDamager");
            if (!cls("org.bukkit.entity.Player").isInstance(var2)) {
                return;
            }

            Object var3 = call(var1, "getEntity");
            if (!cls("org.bukkit.entity.LivingEntity").isInstance(var3)) {
                return;
            }

            if (streak(var0, var2) < settingInt(config(var0), "legendary.weapons.tundra.shatterpoint-unlock", 10)) {
                return;
            }

            if (!tundra(var0, held(var2)) || !canUse(var0, var2, held(var2))) {
                return;
            }

            if (cls("org.bukkit.entity.Player").isInstance(var3) && !canHitPlayer(var2, var3)) {
                return;
            }

            Object var4 = member("org.bukkit.potion.PotionEffectType", "SLOWNESS");
            if (!Boolean.TRUE.equals(call(var3, "hasPotionEffect", var4))
                && !FrostbiteBridge.isAffected(var3)
                && !GlacialRiftBridge.isChilled(var3)) {
                return;
            }

            double var5 = Math.max(
                0.0, Math.min(0.5, settingDouble(config(var0), "legendary.weapons.tundra.shatterpoint-bonus", 0.15))
            );
            double var7 = ((Number)call(var1, "getDamage")).doubleValue();
            if (var7 <= 0.0) {
                return;
            }

            call(var1, "setDamage", var7 * (1.0 + var5));
            long var9 = System.currentTimeMillis();
            UUID var11 = uuid(var2);
            if (var9 - FEEDBACK.getOrDefault(var11, 0L) > 900L) {
                FEEDBACK.put(var11, var9);
                action(var2, "&b&lSHATTERPOINT &8| &f+" + Math.round(var5 * 100.0) + "% &7damage vs chilled targets");
            }
        } catch (Throwable var12) {
            warn(var0, "shatterpoint", var12);
        }
    }

    static boolean canHitPlayerLegacy(Object var0, Object var1) throws ReflectiveOperationException {
        if (var0 != var1 && !uuid(var0).equals(uuid(var1))) {
            Object var2 = call(var0, "getWorld");
            if (!Boolean.TRUE.equals(call(var2, "getPVP"))) {
                return false;
            }

            if (!var2.equals(call(var1, "getWorld"))) {
                return false;
            }

            if ("SPECTATOR".equals(String.valueOf(call(var1, "getGameMode")))) {
                return false;
            }

            if (Boolean.TRUE.equals(call(var1, "isInvulnerable"))) {
                return false;
            }

            Object var3 = call(var0, "getScoreboard");
            String var4 = String.valueOf(call(var0, "getName"));
            String var5 = String.valueOf(call(var1, "getName"));
            Object var6 = call(var3, "getEntryTeam", var4);
            return var6 == null
                || !Boolean.TRUE.equals(call(var6, "hasEntry", var5))
                || Boolean.TRUE.equals(call(var6, "allowFriendlyFire"));
        } else {
            return false;
        }
    }

    static void applyFreezeLegacy(Object var0, Object var1, long var2) throws ReflectiveOperationException {
        if (cls("org.bukkit.entity.Player").isInstance(var1)) {
            Map<UUID, Long> var4 = (Map)field(var0, "frozen");
            UUID var5 = uuid(var1);
            var4.put(var5, Math.max(var4.getOrDefault(var5, 0L), System.currentTimeMillis() + var2));
        }

        Object var10 = member("org.bukkit.potion.PotionEffectType", "SLOWNESS");
        Object var11 = member("org.bukkit.potion.PotionEffectType", "JUMP_BOOST");
        int var6 = Math.max(1, (int)Math.ceil(var2 / 50.0));
        Constructor var7 = cls("org.bukkit.potion.PotionEffect")
            .getConstructor(
                cls("org.bukkit.potion.PotionEffectType"), int.class, int.class, boolean.class, boolean.class, boolean.class
            );
        Object var8 = var7.newInstance(var10, var6, 255, true, false, true);
        Object var9 = var7.newInstance(var11, var6, 250, true, false, true);
        call(var1, "addPotionEffect", var8);
        call(var1, "addPotionEffect", var9);
    }

    public static List<String> loreFor(Object var0, int var1, Object var2) {
        if (!"TUNDRA".equals(String.valueOf(var0))) {
            return SpreeVisualBridge.cleanLore(null);
        }

        int var3 = Math.max(0, var1);
        int var4 = settingInt(var2, "legendary.weapons.tundra.freeze-unlock", 5);
        int var5 = settingInt(var2, "legendary.weapons.tundra.shatterpoint-unlock", 10);
        int var6 = settingInt(var2, "legendary.weapons.tundra.glacial-rift-unlock", 15);
        int var7 = settingInt(var2, "legendary.weapons.tundra.freeze-seconds", 2);
        int var8 = settingInt(var2, "legendary.weapons.tundra.cooldown-seconds", 40);
        int var9 = (int)Math.round(settingDouble(var2, "legendary.weapons.tundra.shatterpoint-bonus", 0.15) * 100.0);
        int var10 = settingInt(var2, "legendary.weapons.tundra.glacial-rift-cooldown-seconds", 65);
        int var11 = (int)settingDouble(var2, "legendary.weapons.tundra.glacial-rift-duration-seconds", 8.0);
        double var12 = settingDouble(var2, "legendary.weapons.tundra.glacial-rift-width-blocks", 3.0);
        int var14 = (int)settingDouble(var2, "legendary.weapons.tundra.glacial-rift-slow-percent", 20.0);
        int var15 = (int)settingDouble(var2, "legendary.weapons.tundra.glacial-rift-self-speed-percent", 10.0);
        double var16 = settingDouble(var2, "legendary.weapons.tundra.glacial-rift-deep-freeze-after-seconds", 2.5);
        ArrayList var18 = new ArrayList();
        var18.add("&b&lLEGENDARY &8| &fTundra Tanto");
        var18.add("&8&m----------------------------");
        var18.add("");
        var18.add("&b&lFROSTBITE &8| &7Passive");
        int var19 = (int)Math.round(settingDouble(var2, "legendary.weapons.tundra.passive-chance", 0.07) * 100.0);
        int var20 = settingInt(var2, "legendary.weapons.tundra.frostbite-slow-percent", 20);
        int var21 = settingInt(var2, "legendary.weapons.tundra.frostbite-cooldown-seconds", 10);
        int var22 = settingInt(var2, "legendary.weapons.tundra.slow-seconds", 2);
        var18.add("&f" + var19 + "% &7hit chance to slow movement &7and attack speed by");
        var18.add("&b" + var20 + "% &7for &f" + var22 + "s &8| &f" + var21 + "s &7cooldown");
        var18.add("");
        if (var3 >= var4) {
            var18.add("&b&lICE LOCK &8| &fOffhand");
            var18.add("&7Prime next strike to freeze for &b" + var7 + "s");
            var18.add("&8Cooldown: &f" + var8 + "s");
        } else {
            var18.add("&8&lLOCKED &8| &7Unlocks at &f" + var4 + " &7Spree");
        }

        var18.add("");
        if (var3 >= var5) {
            var18.add("&b&lSHATTERPOINT &8| &7Passive");
            var18.add("&7Deal &b+" + var9 + "% &7melee damage to slowed targets");
        } else {
            var18.add("&8&lLOCKED &8| &7Unlocks at &f" + var5 + " &7Spree");
        }

        var18.add("");
        if (var3 >= var6) {
            var18.add("&b&lGLACIAL RIFT &8| &fSneak + Offhand");
            var18.add("&7Leave a &b" + var12 + "-block &7frost trail for &f" + var11 + "s");
            var18.add("&7Enemies: &b-" + var14 + "% &7move/attack speed");
            var18.add("&7Deep Freeze after &f" + var16 + "s &7inside frost");
            var18.add("&7You: &b+" + var15 + "% &7speed in your frost");
            var18.add("&8Cooldown: &f" + var10 + "s &8| &7No terrain changes");
        } else {
            var18.add("&8&lLOCKED &8| &7Unlocks at &f" + var6 + " &7Spree");
        }

        var18.add("");
        var18.add("&8No durability loss  &7/  &8No enchant glint");

        for (int var23 = 0; var23 < var18.size(); var23++) {
            var18.set(var23, ((String)var18.get(var23)).replace('&', '§'));
        }

        return SpreeVisualBridge.cleanLore(var18);
    }

    public static void onDamage(Object var0, Object var1) {
        LegendaryCueBridge.beforeShatter(var0, var1);
        onDamageLegacy(var0, var1);
        LegendaryCueBridge.afterShatter(var0, var1);
    }

    static void applyFreeze(Object var0, Object var1, long var2) {
        TundraMotionFix.applyDeepFreeze(var0, var1, var2);
    }

    static boolean canHitPlayer(Object var0, Object var1) {
        return TundraMotionFix.canHit(var0, var1);
    }
}
