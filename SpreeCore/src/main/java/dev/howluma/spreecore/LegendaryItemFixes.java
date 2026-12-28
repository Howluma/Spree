package dev.howluma.spreecore;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public final class LegendaryItemFixes {
    private static final Set<String> IDS = Set.of(
        "tundra", "butcherer", "stormbreaker", "aquafier", "darkheart", "hailstorm", "bloodsbane"
    );
    private static final Set<String> REPORTED = new HashSet<>();

    private LegendaryItemFixes() {
    }

    public static boolean isLegendary(String var0) {
        return var0 != null && IDS.contains(var0.toLowerCase(Locale.ROOT));
    }

    private static void warnOnce(String var0, Throwable var1) {
        if (REPORTED.add(var0)) {
            System.err.println("[SpreeCore] Legendary 1.8.27 " + var0 + ": " + var1);
        }
    }

    private static Class<?> cls(String var0) throws ReflectiveOperationException {
        return Class.forName(var0);
    }

    private static Object constant(String var0, String var1) throws ReflectiveOperationException {
        return cls(var0).getField(var1).get(null);
    }

    private static boolean matches(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        }

        if (var0.isPrimitive()) {
            if (var0 == int.class) {
                return var1 instanceof Integer;
            }

            if (var0 == boolean.class) {
                return var1 instanceof Boolean;
            }

            if (var0 == double.class) {
                return var1 instanceof Double;
            }

            if (var0 == float.class) {
                return var1 instanceof Float;
            }

            if (var0 == long.class) {
                return var1 instanceof Long;
            }

            if (var0 == byte.class) {
                return var1 instanceof Byte;
            }
        }

        return var0.isInstance(var1);
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        if (var0 == null) {
            throw new NoSuchMethodException("null target for " + var1);
        }

        Method var3 = null;

        for (Method var7 : MethodCache.named(var0.getClass(), var1)) {
            if (var7.getName().equals(var1) && var7.getParameterCount() == var2.length) {
                Class[] var8 = var7.getParameterTypes();
                boolean var9 = true;

                for (int var10 = 0; var10 < var2.length; var10++) {
                    if (!matches(var8[var10], var2[var10])) {
                        var9 = false;
                        break;
                    }
                }

                if (var9) {
                    var3 = var7;
                    break;
                }
            }
        }

        if (var3 == null) {
            throw new NoSuchMethodException(var0.getClass().getName() + "." + var1 + "/" + var2.length);
        }

        try {
            return SpreeReflectionFix.invoke(var3, var0, var2);
        } catch (InvocationTargetException var11) {
            throw new ReflectiveOperationException(var1, var11.getCause());
        }
    }

    private static Object staticCall(String var0, String var1, Object... var2) throws ReflectiveOperationException {
        for (Method var6 : MethodCache.named(cls(var0), var1)) {
            if (Modifier.isStatic(var6.getModifiers())
                && var6.getName().equals(var1)
                && var6.getParameterCount() == var2.length) {
                Class[] var7 = var6.getParameterTypes();
                boolean var8 = true;

                for (int var9 = 0; var9 < var7.length; var9++) {
                    if (!matches(var7[var9], var2[var9])) {
                        var8 = false;
                        break;
                    }
                }

                if (var8) {
                    try {
                        return SpreeReflectionFix.invoke(var6, null, var2);
                    } catch (InvocationTargetException var10) {
                        throw new ReflectiveOperationException(var1, var10.getCause());
                    }
                }
            }
        }

        throw new NoSuchMethodException(var0 + "." + var1);
    }

    private static Object newKey(String var0, String var1) throws ReflectiveOperationException {
        return cls("org.bukkit.NamespacedKey").getConstructor(String.class, String.class).newInstance(var0, var1);
    }

    private static String enumId(Object var0) throws ReflectiveOperationException {
        return (String)var0.getClass().getField("id").get(var0);
    }

    private static String color(String var0) {
        return "butcherer".equals(var0) ? "§c" : ("darkheart".equals(var0) ? "§5" : "§b");
    }

    public static String titleFor(String var0) {
        return LegendaryNamePalette.nameForId(var0);
    }

    private static int configInt(Object var0, String var1, int var2) {
        try {
            return ((Number)call(var0, "getInt", var1, var2)).intValue();
        } catch (Exception var4) {
            return var2;
        }
    }

    private static double configDouble(Object var0, String var1, double var2) {
        try {
            return ((Number)call(var0, "getDouble", var1, var2)).doubleValue();
        } catch (Exception var5) {
            return var2;
        }
    }

    private static String fmt(double var0) {
        return Math.abs(var0 - Math.rint(var0)) < 1.0E-5
            ? Long.toString(Math.round(var0))
            : String.format(Locale.ROOT, "%.1f", var0);
    }

    private static String lock(int var0) {
        return "§8§lLOCKED §8• §e§l" + var0 + " Spree §7to unlock";
    }

    public static List<String> butcherLore(int var0, Object var1) {
        ArrayList var2 = new ArrayList();
        var2.add("§8✦ §c§lLEGENDARY §8• §7Blood Weapon");
        var2.add("§8§m---------------------------");
        var2.add("");
        var2.add("§c§lBLEEDING §8• §7Passive");
        var2.add("§7Hits have a §c§l5% §7chance to inflict bleeding");
        var2.add("§7Deals §c§l1 heart §7every §f2 seconds");
        int var3 = configInt(var1, "legendary.weapons.butcherer.blood-rush-unlock", 5);
        int var4 = configInt(var1, "legendary.weapons.butcherer.bloodthirst-unlock", 10);
        int var5 = configInt(var1, "legendary.weapons.butcherer.crimson-cleave-unlock", 15);
        var2.add("");
        if (var0 >= var3) {
            var2.add("§c§lBLOOD RUSH §8• §fOffhand");
            var2.add(
                "§7Lose §c§l"
                    + fmt(configDouble(var1, "legendary.weapons.butcherer.sacrifice-hearts", 5.0))
                    + " max hearts §7temporarily"
            );
            var2.add(
                "§7Gain §c§lStrength III §7for §f" + configInt(var1, "legendary.weapons.butcherer.strength-seconds", 10) + "s"
            );
            var2.add("§8Cooldown §f" + configInt(var1, "legendary.weapons.butcherer.blood-rush-cooldown-seconds", 50) + "s");
        } else {
            var2.add(lock(var3));
        }

        var2.add("");
        if (var0 >= var4) {
            var2.add("§c§lBLOODTHIRST §8• §7Passive");
            var2.add("§7Heal for §c§l5% §7of melee damage dealt");
        } else {
            var2.add(lock(var4));
        }

        var2.add("");
        if (var0 >= var5) {
            var2.add("§c§lCRIMSON CLEAVE §8• §fSneak + Offhand");
            var2.add("§7Slash nearby enemies for §c§l4 hearts");
            var2.add("§8Cooldown §f" + configInt(var1, "legendary.weapons.butcherer.crimson-cleave-cooldown-seconds", 60) + "s");
        } else {
            var2.add(lock(var5));
        }

        return SpreeVisualBridge.cleanLore(var2);
    }

    private static List<String> lore(Object var0, int var1, Object var2) throws ReflectiveOperationException {
        List var10000 = TundraTierBridge.loreFor(var0, var1, var2);
        if (var10000 != null) {
            return LegendaryLore1841.replaceMigratedLore(SpreeVisualBridge.cleanLore(var10000), var0, var1, var2);
        }

        String var3 = enumId(var0);
        if ("butcherer".equals(var3)) {
            return LegendaryLore1841.replaceMigratedLore(SpreeVisualBridge.cleanLore(butcherLore(var1, var2)), var0, var1, var2);
        }

        List var4 = (List)staticCall("dev.howluma.spreecore.BloodButcherTierBridge", "loreFor", var0, Math.max(0, var1), var2);
        if (var4 == null) {
            return LegendaryLore1841.replaceMigratedLore(SpreeVisualBridge.cleanLore(List.of()), var0, var1, var2);
        }

        ArrayList var5 = new ArrayList(var4);
        if (!var5.isEmpty() && ((String)var5.get(0)).contains("LEGENDARY")) {
            var5.set(0, "§8✦ " + color(var3) + "§lLEGENDARY §8• §7Abilities");
        }

        return LegendaryLore1841.replaceMigratedLore(SpreeVisualBridge.cleanLore(var5), var0, var1, var2);
    }

    private static boolean flag(Object var0, String var1) throws ReflectiveOperationException {
        Object var2 = constant("org.bukkit.inventory.ItemFlag", var1);
        return Boolean.TRUE.equals(call(var0, "hasItemFlag", var2));
    }

    private static boolean addFlag(Object var0, String var1) throws ReflectiveOperationException {
        Object var2 = constant("org.bukkit.inventory.ItemFlag", var1);
        if (Boolean.TRUE.equals(call(var0, "hasItemFlag", var2))) {
            return false;
        }

        Object var3 = Array.newInstance(cls("org.bukkit.inventory.ItemFlag"), 1);
        Array.set(var3, 0, var2);
        call(var0, "addItemFlags", var3);
        return true;
    }

    private static boolean repairAttribute(Object var0, Object var1, String var2, double var3) throws ReflectiveOperationException {
        if (call(var0, "getAttributeModifiers", var1) instanceof Collection var6 && var6.size() == 1) {
            Object var7 = var6.iterator().next();
            if (newKey("spreecore", var2).equals(call(var7, "getKey"))
                && Math.abs(((Number)call(var7, "getAmount")).doubleValue() - var3) < 1.0E-5) {
                return false;
            }
        }

        call(var0, "removeAttributeModifier", var1);
        Class var10 = cls("org.bukkit.attribute.AttributeModifier");
        Class var11 = cls("org.bukkit.attribute.AttributeModifier$Operation");
        Class var8 = cls("org.bukkit.inventory.EquipmentSlotGroup");
        Object var9 = var10.getConstructor(cls("org.bukkit.NamespacedKey"), double.class, var11, var8)
            .newInstance(
                newKey("spreecore", var2),
                var3,
                constant("org.bukkit.attribute.AttributeModifier$Operation", "ADD_NUMBER"),
                constant("org.bukkit.inventory.EquipmentSlotGroup", "MAINHAND")
            );
        call(var0, "addAttributeModifier", var1, var9);
        return true;
    }

    private static boolean repairMeta(Object var0, String var1, List<String> var2, boolean var3, boolean var4) throws ReflectiveOperationException {
        boolean var5 = Recovery251.legendary_normalizeMeta(var0, var1);
        String var6 = titleFor(var1);
        if (!Objects.equals(call(var0, "getDisplayName"), var6)) {
            call(var0, "setDisplayName", var6);
            var5 = true;
        }

        try {
            if (Boolean.TRUE.equals(call(var0, "hasItemName"))) {
                call(var0, "setItemName", (Object) null);
                var5 = true;
            }
        } catch (NoSuchMethodException var13) {
        }

        if (var2 != null && !Objects.equals(call(var0, "getLore"), var2)) {
            call(var0, "setLore", var2);
            var5 = true;
        }

        for (String var8 : List.of("HIDE_ENCHANTS", "HIDE_STORED_ENCHANTS", "HIDE_ATTRIBUTES", "HIDE_ATTRIBUTES")) {
            if (addFlag(var0, var8)) {
                var5 = true;
            }
        }

        try {
            if (Boolean.TRUE.equals(call(var0, "isHideTooltip"))) {
                call(var0, "setHideTooltip", false);
                var5 = true;
            }
        } catch (NoSuchMethodException var12) {
        }

        if (!Boolean.FALSE.equals(call(var0, "getEnchantmentGlintOverride"))) {
            call(var0, "setEnchantmentGlintOverride", Boolean.FALSE);
            var5 = true;
        }

        Object var17 = newKey("howluma", LegendaryFrameStyles.idFor(var1));
        if (!var17.equals(call(var0, "getTooltipStyle"))) {
            call(var0, "setTooltipStyle", var17);
            var5 = true;
        }

        if (!Boolean.TRUE.equals(call(var0, "isUnbreakable"))) {
            call(var0, "setUnbreakable", true);
            var5 = true;
        }

        if (var4) {
            Object var18 = constant("org.bukkit.attribute.Attribute", "ATTACK_DAMAGE");
            Object var9 = constant("org.bukkit.attribute.Attribute", "ATTACK_SPEED");
            var5 |= repairAttribute(var0, var18, "legendary_damage", var3 ? 9.0 : 7.0);
            var5 |= repairAttribute(var0, var9, "legendary_speed", var3 ? -3.0 : -2.4);

            try {
                if (!Boolean.TRUE.equals(call(var0, "hasMaxDamage")) || ((Number)call(var0, "getMaxDamage")).intValue() != 2031
                    )
                 {
                    call(var0, "setMaxDamage", 2031);
                    var5 = true;
                }
            } catch (NoSuchMethodException var15) {
            }

            try {
                if (!Boolean.TRUE.equals(call(var0, "hasEnchantable"))
                    || ((Number)call(var0, "getEnchantable")).intValue() != 15) {
                    call(var0, "setEnchantable", 15);
                    var5 = true;
                }
            } catch (NoSuchMethodException var14) {
            }
        }

        try {
            if (Boolean.TRUE.equals(call(var0, "hasDamage")) && ((Number)call(var0, "getDamage")).intValue() > 0) {
                call(var0, "setDamage", 0);
                var5 = true;
            }
        } catch (NoSuchMethodException var11) {
        }

        return var5;
    }

    private static boolean repairDisplayComponents(Object var0) throws ReflectiveOperationException {
        Class var1 = cls("io.papermc.paper.datacomponent.DataComponentTypes");
        Object var2 = var1.getField("TOOLTIP_DISPLAY").get(null);
        Object var3 = call(var0, "getData", var2);
        LinkedHashSet var4 = new LinkedHashSet();
        boolean var5 = false;
        if (var3 != null) {
            if (call(var3, "hiddenComponents") instanceof Set var7) {
                var4.addAll(var7);
            }

            var5 = Boolean.TRUE.equals(call(var3, "hideTooltip"));
        }

        boolean var10 = var5;

        for (String var8 : List.of("ENCHANTMENTS", "STORED_ENCHANTMENTS", "ATTRIBUTE_MODIFIERS", "ATTRIBUTE_MODIFIERS")) {
            Object var9 = var1.getField(var8).get(null);
            if (var4.add(var9)) {
                var10 = true;
            }
        }

        if (!var10) {
            return false;
        }

        Object var12 = staticCall("io.papermc.paper.datacomponent.item.TooltipDisplay", "tooltipDisplay");
        call(var12, "hiddenComponents", var4);
        call(var12, "hideTooltip", false);
        Object var13 = call(var12, "build");
        call(var0, "setData", var2, var13);
        return true;
    }

    private static boolean forceDataGlint(Object var0) throws ReflectiveOperationException {
        Class var1 = cls("io.papermc.paper.datacomponent.DataComponentTypes");
        Object var2 = var1.getField("ENCHANTMENT_GLINT_OVERRIDE").get(null);
        Object var3 = call(var0, "getData", var2);
        if (Boolean.FALSE.equals(var3)) {
            return false;
        }

        call(var0, "setData", var2, Boolean.FALSE);
        return true;
    }

    private static boolean repairItem(Object var0, String var1, List<String> var2) throws ReflectiveOperationException {
        if (!isLegendary(var1)) {
            return false | LegendaryParityPatch.enforceItem(var0, var1);
        }

        Object var3 = call(var0, "getItemMeta");
        if (var3 == null) {
            return false | LegendaryParityPatch.enforceItem(var0, var1);
        }

        String var4 = String.valueOf(call(var0, "getType"));
        boolean var5 = var4.endsWith("_AXE");
        boolean var6 = var5 || var4.endsWith("_SWORD");
        boolean var7 = repairMeta(var3, var1, var2, var5, var6);
        if (var7) {
            call(var0, "setItemMeta", var3);
        }

        try {
            var7 |= repairDisplayComponents(var0);
        } catch (ReflectiveOperationException var10) {
            warnOnce("Paper tooltip display component", var10);
        }

        try {
            var7 |= forceDataGlint(var0);
        } catch (ReflectiveOperationException var9) {
            warnOnce("Paper glint component", var9);
        }

        return var7 | LegendaryParityPatch.enforceItem(var0, var1);
    }

    public static void decorate(Object var0, String var1) {
        if (var0 != null && isLegendary(var1)) {
            try {
                repairMeta(var0, var1, null, var1.equals("butcherer") || var1.equals("stormbreaker"), !var1.equals("hailstorm"));
            } catch (Throwable var3) {
                warnOnce("create " + var1, var3);
            }
        }
    }

    private static Object plugin(Object var0) throws ReflectiveOperationException {
        Field var1 = var0.getClass().getDeclaredField("plugin");
        var1.setAccessible(true);
        return var1.get(var0);
    }

    private static Object realType(Object var0, Object var1) throws ReflectiveOperationException {
        return call(var0, "type", var1);
    }

    private static int streak(Object var0, Object var1) throws ReflectiveOperationException {
        Object var2 = call(var0, "streak", var1);
        int var3 = var2 instanceof Number ? ((Number)var2).intValue() : 0;

        try {
            Object var4 = call(var0, "get", var1);
            int var5 = var4.getClass().getField("streak").getInt(var4);
            if (var5 != var3) {
                var3 = var5;
            }
        } catch (ReflectiveOperationException var6) {
        }

        return Math.max(0, var3);
    }

    public static void refreshOnline(Object var0) {
    }

    private static void refreshPlayer(Object var0, Object var1, int var2, Object var3) throws ReflectiveOperationException {
        Object var4 = call(var1, "getInventory");
        Object[] var5 = (Object[])call(var4, "getContents");
        boolean var6 = false;

        for (Object var10 : var5) {
            if (var10 != null) {
                Object var11 = realType(var0, var10);
                if (var11 != null) {
                    String var12 = enumId(var11);
                    if (isLegendary(var12)) {
                        try {
                            var6 |= repairItem(var10, var12, lore(var11, var2, var3));
                        } catch (Throwable var15) {
                            warnOnce("repair " + var12, var15);
                        }
                    }
                }
            }
        }

        if (var6) {
            call(var4, "setContents", (Object)var5);

            try {
                call(var1, "updateInventory");
            } catch (NoSuchMethodException var14) {
            }
        }
    }
}
