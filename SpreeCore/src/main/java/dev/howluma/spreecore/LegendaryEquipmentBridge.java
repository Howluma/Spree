package dev.howluma.spreecore;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LegendaryEquipmentBridge {
    private static final Logger LOG = Logger.getLogger("SpreeCore.LegendaryEquipment");
    private static final Set<String> IDS = Set.of(
        "tundra", "butcherer", "stormbreaker", "aquafier", "darkheart", "hailstorm", "bloodsbane"
    );
    private static final Set<String> REPORTED = new HashSet<>();
    private static final String[] HIDE_FLAGS = new String[]{
        "HIDE_ENCHANTS", "HIDE_STORED_ENCHANTS", "HIDE_ATTRIBUTES", "HIDE_ATTRIBUTES", "HIDE_ADDITIONAL_TOOLTIP"
    };
    private static final String[] HIDE_COMPONENTS = new String[]{
        "ENCHANTMENTS", "STORED_ENCHANTMENTS", "ATTRIBUTE_MODIFIERS", "ATTRIBUTE_MODIFIERS"
    };

    private LegendaryEquipmentBridge() {
    }

    private static void warn(String var0, Throwable var1) {
        synchronized (REPORTED) {
            if (REPORTED.add(var0)) {
                LOG.log(Level.WARNING, var0, var1);
            }
        }
    }

    private static Class<?> api(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    private static Object field(String var0, String var1) throws Exception {
        return api(var0).getField(var1).get(null);
    }

    private static Object invoke(Object var0, Class<?> var1, String var2, Class<?>[] var3, Object... var4) throws Exception {
        return var1.getMethod(var2, var3).invoke(var0, var4);
    }

    private static boolean isCompatible(Class<?> var0, Object var1) {
        if (var1 == null) {
            return !var0.isPrimitive();
        } else {
            return !var0.isPrimitive()
                ? var0.isInstance(var1)
                : var0 == int.class && var1 instanceof Integer
                    || var0 == boolean.class && var1 instanceof Boolean
                    || var0 == long.class && var1 instanceof Long
                    || var0 == float.class && var1 instanceof Float
                    || var0 == double.class && var1 instanceof Double;
        }
    }

    private static Object invokeCompatible(Object var0, Class<?> var1, String var2, Object... var3) throws Exception {
        for (Method var7 : MethodCache.named(var1, var2)) {
            if (var7.getName().equals(var2) && var7.getParameterCount() == var3.length) {
                Class[] var8 = var7.getParameterTypes();
                boolean var9 = true;

                for (int var10 = 0; var10 < var8.length; var10++) {
                    if (!isCompatible(var8[var10], var3[var10])) {
                        var9 = false;
                        break;
                    }
                }

                if (var9) {
                    return var7.invoke(var0, var3);
                }
            }
        }

        throw new NoSuchMethodException(var1.getName() + "." + var2);
    }

    public static boolean enforceItem(Object var0, String var1) {
        if (var0 != null && var1 != null) {
            String var2 = var1.toLowerCase(Locale.ROOT);
            if (!IDS.contains(var2)) {
                return false;
            }

            try {
                Class var3 = api("org.bukkit.inventory.ItemStack");
                Class var4 = api("org.bukkit.inventory.meta.ItemMeta");
                Object var5 = invoke(var0, var3, "getType", new Class[0]);
                if (var5 == null) {
                    return false;
                }

                String var6 = String.valueOf(var5);
                boolean var7 = var6.endsWith("_AXE");
                boolean var8 = var6.endsWith("_SWORD");
                Object var9 = invoke(var0, var3, "getItemMeta", new Class[0]);
                if (var9 == null) {
                    return false;
                }

                boolean var10 = false;

                try {
                    if (!Boolean.TRUE.equals(invoke(var9, var4, "isUnbreakable", new Class[0]))) {
                        invoke(var9, var4, "setUnbreakable", new Class[]{boolean.class}, true);
                        var10 = true;
                    }
                } catch (NoSuchMethodException var19) {
                    warn("Unbreakable API unavailable", var19);
                }

                try {
                    var10 |= ensureFlags(var9, var4);
                } catch (Exception var18) {
                    warn("Could not hide legendary tooltip flags", var18);
                }

                if (var7 || var8) {
                    try {
                        var10 |= ensureModifier(var9, var4, "ATTACK_DAMAGE", "legendary_damage", var7 ? 9.0 : 7.0);
                        var10 |= ensureModifier(var9, var4, "ATTACK_SPEED", "legendary_speed", var7 ? -3.0 : -2.4);
                    } catch (Exception var17) {
                        warn("Could not normalize legendary combat attributes", var17);
                    }
                }

                try {
                    if (Boolean.TRUE.equals(invoke(var9, var4, "isHideTooltip", new Class[0]))) {
                        invoke(var9, var4, "setHideTooltip", new Class[]{boolean.class}, false);
                        var10 = true;
                    }
                } catch (NoSuchMethodException var16) {
                }

                if (var10) {
                    Object var11 = invoke(var0, var3, "setItemMeta", new Class[]{var4}, var9);
                    if (Boolean.FALSE.equals(var11)) {
                        warn("Could not apply legendary ItemMeta", new IllegalStateException("setItemMeta returned false"));
                    }
                }

                boolean var21 = var10;

                try {
                    var21 |= ensureEnchant(var0, var3, "LOOTING", 3);
                    if (var7) {
                        var21 |= ensureEnchant(var0, var3, "EFFICIENCY", 7);
                    }
                } catch (Exception var15) {
                    warn("Could not enchant legendary", var15);
                }

                try {
                    var21 |= hidePaperComponents(var0, var3);
                } catch (ClassNotFoundException | NoSuchMethodException var13) {
                } catch (Exception var14) {
                    warn("Could not hide Paper tooltip components", var14);
                }

                return var21;
            } catch (Exception var20) {
                warn("Legendary item normalization failed for " + var2, var20);
                return false;
            }
        } else {
            return false;
        }
    }

    public static void enforcePlayer(Object var0, Object var1) {
        if (var0 != null && var1 != null) {
            try {
                Class var2 = api("org.bukkit.entity.Player");
                Class var3 = api("org.bukkit.inventory.PlayerInventory");
                Class var4 = api("org.bukkit.inventory.ItemStack");
                Class var5 = api("dev.howluma.spreecore.LegendaryManager");
                Object var6 = invoke(var1, var2, "getInventory", new Class[0]);
                Object var7 = invoke(var6, var3, "getContents", new Class[0]);
                Object[] var8 = (Object[])var7;
                boolean var9 = false;

                for (Object var13 : var8) {
                    if (var13 != null) {
                        Object var14 = invoke(var0, var5, "type", new Class[]{var4}, var13);
                        if (var14 != null && var14.getClass().getField("id").get(var14) instanceof String var16) {
                            var9 |= enforceItem(var13, var16);
                        }
                    }
                }

                if (var9) {
                    Class var18 = Array.newInstance(var4, 0).getClass();
                    invoke(var6, var3, "setContents", new Class[]{var18}, var7);
                }
            } catch (Exception var17) {
                warn("Could not normalize previously owned legendaries", var17);
            }
        }
    }

    private static boolean ensureEnchant(Object var0, Class<?> var1, String var2, int var3) throws Exception {
        Class var4 = api("org.bukkit.enchantments.Enchantment");
        Object var5 = field("org.bukkit.enchantments.Enchantment", var2);
        Number var6 = (Number)invoke(var0, var1, "getEnchantmentLevel", new Class[]{var4}, var5);
        if (var6 != null && var6.intValue() == var3) {
            return false;
        }

        invoke(var0, var1, "addUnsafeEnchantment", new Class[]{var4, int.class}, var5, var3);
        return true;
    }

    private static boolean ensureFlags(Object var0, Class<?> var1) throws Exception {
        Class var2 = api("org.bukkit.inventory.ItemFlag");
        Collection var4 = invoke(var0, var1, "getItemFlags", new Class[0]) instanceof Collection var5 ? var5 : List.of();
        ArrayList var12 = new ArrayList();

        for (String var9 : HIDE_FLAGS) {
            try {
                Object var10 = var2.getField(var9).get(null);
                if (!var4.contains(var10)) {
                    var12.add(var10);
                }
            } catch (NoSuchFieldException var11) {
            }
        }

        if (var12.isEmpty()) {
            return false;
        }

        Object var13 = Array.newInstance(var2, var12.size());

        for (int var14 = 0; var14 < var12.size(); var14++) {
            Array.set(var13, var14, var12.get(var14));
        }

        invoke(var0, var1, "addItemFlags", new Class[]{var13.getClass()}, var13);
        return true;
    }

    private static Object key(String var0, String var1) throws Exception {
        Class var2 = api("org.bukkit.NamespacedKey");
        Constructor var3 = var2.getConstructor(String.class, String.class);
        return var3.newInstance(var0, var1);
    }

    private static boolean ensureModifier(Object var0, Class<?> var1, String var2, String var3, double var4) throws Exception {
        Class var6 = api("org.bukkit.attribute.Attribute");
        Class var7 = api("org.bukkit.attribute.AttributeModifier");
        Object var8 = var6.getField(var2).get(null);
        if (invoke(var0, var1, "getAttributeModifiers", new Class[]{var6}, var8) instanceof Collection var10
            && var10.size() == 1) {
            Object var11 = var10.iterator().next();
            Object var12 = var7.getMethod("getKey").invoke(var11);
            double var13 = ((Number)var7.getMethod("getAmount").invoke(var11)).doubleValue();
            Object var15 = var7.getMethod("getOperation").invoke(var11);
            Object var16 = var7.getMethod("getSlotGroup").invoke(var11);
            if (var12.equals(key("spreecore", var3))
                && Math.abs(var13 - var4) < 1.0E-8
                && "ADD_NUMBER".equals(String.valueOf(var15))
                && "MAINHAND".equals(String.valueOf(var16))) {
                return false;
            }
        }

        invoke(var0, var1, "removeAttributeModifier", new Class[]{var6}, var8);
        Class var17 = api("org.bukkit.attribute.AttributeModifier$Operation");
        Class var18 = api("org.bukkit.inventory.EquipmentSlotGroup");
        Object var19 = var17.getField("ADD_NUMBER").get(null);
        Object var20 = var18.getField("MAINHAND").get(null);
        Object var14 = var7.getConstructor(api("org.bukkit.NamespacedKey"), double.class, var17, var18)
            .newInstance(key("spreecore", var3), var4, var19, var20);
        invoke(var0, var1, "addAttributeModifier", new Class[]{var6, var7}, var8, var14);
        return true;
    }

    private static boolean hidePaperComponents(Object var0, Class<?> var1) throws Exception {
        Class var2 = api("io.papermc.paper.datacomponent.DataComponentTypes");
        Object var3 = var2.getField("TOOLTIP_DISPLAY").get(null);
        Object var4 = invokeCompatible(var0, var1, "getData", var3);
        LinkedHashSet var5 = new LinkedHashSet();
        if (var4 != null
            && invokeCompatible(var4, api("io.papermc.paper.datacomponent.item.TooltipDisplay"), "hiddenComponents") instanceof Collection var7
            )
         {
            var5.addAll(var7);
        }

        int var14 = var5.size();

        for (String var10 : HIDE_COMPONENTS) {
            try {
                var5.add(var2.getField(var10).get(null));
            } catch (NoSuchFieldException var13) {
            }
        }

        boolean var16 = var4 != null
            && !Boolean.TRUE
                .equals(invokeCompatible(var4, api("io.papermc.paper.datacomponent.item.TooltipDisplay"), "hideTooltip"));
        if (var5.size() == var14 && var16) {
            return false;
        }

        Class var17 = api("io.papermc.paper.datacomponent.item.TooltipDisplay");
        Object var18 = var17.getMethod("tooltipDisplay").invoke(null);
        if (var18.getClass().getInterfaces().length == 0) {
            var18.getClass();
        }

        Class var11 = api("io.papermc.paper.datacomponent.item.TooltipDisplay$Builder");
        invokeCompatible(var18, var11, "hiddenComponents", var5);
        invokeCompatible(var18, var11, "hideTooltip", false);
        Object var12 = invokeCompatible(var18, var11, "build");
        invokeCompatible(var0, var1, "setData", var3, var12);
        return true;
    }
}
