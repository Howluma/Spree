package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LegendaryParityPatch {
    private static final Logger LOG = Logger.getLogger("SpreeCore-LegendaryParity");
    private static final Set<String> MELEE = Set.of(
        "tundra", "butcherer", "stormbreaker", "aquafier", "darkheart", "bloodsbane"
    );
    private static boolean warned;

    private LegendaryParityPatch() {
    }

    public static boolean enforceItem(Object var0, String var1) {
        boolean var2 = LegendaryEquipmentBridge.enforceItem(var0, var1);
        return (normalizeSharpness(var0, var1) || var2) | Recovery251.legendary_normalizeStack(var0, var1);
    }

    public static void enforcePlayer(Object var0, Object var1) {
        LegendaryEquipmentBridge.enforcePlayer(var0, var1);
        if (var0 != null && var1 != null) {
            try {
                Object var2 = var1.getClass().getMethod("getInventory").invoke(var1);
                Object[] var3 = (Object[])var2.getClass().getMethod("getContents").invoke(var2);
                boolean var4 = false;
                Class var5 = Class.forName("org.bukkit.inventory.ItemStack", false, var0.getClass().getClassLoader());
                Method var6 = var0.getClass().getMethod("type", var5);

                for (Object var10 : var3) {
                    if (var10 != null) {
                        Object var11 = var6.invoke(var0, var10);
                        if (var11 != null) {
                            Field var12 = var11.getClass().getField("id");
                            Object var13 = var12.get(var11);
                            if (var13 != null && normalizeSharpness(var10, var13.toString())) {
                                var4 = true;
                            }
                        }
                    }
                }

                if (var4) {
                    Method var15 = var2.getClass().getMethod("setContents", var3.getClass());
                    var15.invoke(var2, (Object)var3);
                }
            } catch (ReflectiveOperationException | ClassCastException var14) {
                warnOnce("Unable to normalize existing legendary weapons", var14);
            }
        }
    }

    private static boolean normalizeSharpness(Object var0, String var1) {
        if (var0 != null && var1 != null && MELEE.contains(var1.toLowerCase(Locale.ROOT))) {
            try {
                ClassLoader var2 = var0.getClass().getClassLoader();
                Class var3 = Class.forName("org.bukkit.enchantments.Enchantment", false, var2);
                Object var4 = var3.getField("SHARPNESS").get(null);
                Method var5 = var0.getClass().getMethod("getEnchantmentLevel", var3);
                int var6 = ((Number)var5.invoke(var0, var4)).intValue();
                if (var6 == 5) {
                    return false;
                }

                var0.getClass().getMethod("addUnsafeEnchantment", var3, int.class).invoke(var0, var4, 5);
                return true;
            } catch (ReflectiveOperationException | ClassCastException var7) {
                warnOnce("Unable to apply Sharpness V to a legendary weapon", var7);
                return false;
            }
        } else {
            return false;
        }
    }

    private static void warnOnce(String var0, Exception var1) {
        if (!warned) {
            warned = true;
            LOG.log(Level.WARNING, var0, var1);
        }
    }
}
