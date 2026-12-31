package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

public final class SpreeVisualBridge {
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = new HashSet<>();
    private static final String[] LEGENDARY_IDS = new String[]{
        "tundra", "butcherer", "stormbreaker", "aquafier", "darkheart", "hailstorm", "bloodsbane"
    };
    private static final int[] PERK_GUIDE_SLOTS = new int[]{11, 12, 13, 14, 15, 20, 21, 22, 23, 24, 29, 30, 32, 33};
    private static final int[] TALENT_GUIDE_SLOTS = new int[]{
        10, 11, 12, 14, 15, 16, 19, 20, 21, 23, 24, 25, 28, 29, 30, 32, 33, 34, 38, 39, 41, 42
    };
    private static final int[] SMALL_GUIDE_SLOTS = new int[]{11, 13, 15, 29, 31, 33};

    private SpreeVisualBridge() {
    }

    private static Class<?> api(String var0) throws ReflectiveOperationException {
        return Class.forName(var0);
    }

    private static Object invokeOnApi(Object var0, String var1, String var2, Class<?>[] var3, Object... var4) throws ReflectiveOperationException {
        Method var5 = api(var1).getMethod(var2, var3);
        return var5.invoke(var0, var4);
    }

    private static Object invokeOnPublic(Object var0, String var1, Class<?>[] var2, Object... var3) throws ReflectiveOperationException {
        Method var4 = var0.getClass().getMethod(var1, var2);

        try {
            return var4.invoke(var0, var3);
        } catch (IllegalAccessException var6) {
            var4.setAccessible(true);
            return var4.invoke(var0, var3);
        }
    }

    private static void warnOnce(String var0, Throwable var1) {
        synchronized (WARNED) {
            if (WARNED.add(var0)) {
                LOG.warning(
                    "[SpreeVisualBridge] "
                        + var0
                        + " unavailable: "
                        + var1.getClass().getSimpleName()
                        + ": "
                        + var1.getMessage()
                );
            }
        }
    }

    private static Object privateField(Object var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    private static String visible(String var0) {
        return var0 == null ? "" : var0.replaceAll("(?i)[§&][0-9a-fk-or]", "").strip();
    }

    private static boolean hiddenNote(String var0) {
        String var1 = visible(var0).toLowerCase(Locale.ROOT);
        return var1.equals("legendary weapon")
            || var1.startsWith("relic:")
            || var1.contains("no durability loss")
            || var1.contains("no enchant glint")
            || var1.equals("no terrain changes")
            || var1.equals("no terrain destroyed")
            || var1.equals("no block destruction");
    }

    private static String removeUnneededSuffix(String var0) {
        String var1 = visible(var0).toLowerCase(Locale.ROOT);
        if (!var1.contains("no terrain changes")
            && !var1.contains("no terrain destroyed")
            && !var1.contains("no block destruction")) {
            return var0;
        }

        int var2 = var0.toLowerCase(Locale.ROOT).indexOf("no terrain");
        if (var2 < 0) {
            var2 = var0.toLowerCase(Locale.ROOT).indexOf("no block");
        }

        int var3 = var0.lastIndexOf(124, var2);
        if (var3 < 0) {
            return "";
        }

        String var4 = var0.substring(0, var3);
        return var4.replaceFirst("(?i)(?:[§&][0-9a-fk-or])+\\s*$", "").stripTrailing();
    }

    public static List<String> cleanLore(List<String> var0) {
        if (var0 == null) {
            return null;
        }

        ArrayList var1 = new ArrayList(var0.size());

        for (String var3 : var0) {
            if (var3 != null && !hiddenNote(var3)) {
                String var4 = removeUnneededSuffix(var3);
                if (var4 != null && !hiddenNote(var4)) {
                    var1.add(var4);
                }
            }
        }

        while (!var1.isEmpty() && visible((String)var1.get(0)).isBlank()) {
            var1.remove(0);
        }

        while (!var1.isEmpty() && visible((String)var1.get(var1.size() - 1)).isBlank()) {
            var1.remove(var1.size() - 1);
        }

        return var1;
    }

    public static Object polishItem(Object var0) {
        if (var0 == null) {
            return null;
        }

        try {
            Class var1 = api("org.bukkit.inventory.ItemStack");
            Class var2 = api("org.bukkit.inventory.meta.ItemMeta");
            Object var3 = invokeOnApi(var0, "org.bukkit.inventory.ItemStack", "getItemMeta", new Class[0]);
            if (var3 == null) {
                return var0;
            }

            List var4 = (List)invokeOnApi(var3, "org.bukkit.inventory.meta.ItemMeta", "getLore", new Class[0]);
            List var5 = cleanLore(var4);
            if (var4 != null && !var4.equals(var5)) {
                invokeOnApi(var3, "org.bukkit.inventory.meta.ItemMeta", "setLore", new Class[]{List.class}, var5);
                invokeOnApi(var0, "org.bukkit.inventory.ItemStack", "setItemMeta", new Class[]{var2}, var3);
            }
        } catch (ReflectiveOperationException var6) {
            warnOnce("polish legendary item", var6);
        }

        return var0;
    }

    private static Object getItem(Object var0, int var1) throws ReflectiveOperationException {
        return invokeOnApi(var0, "org.bukkit.inventory.Inventory", "getItem", new Class[]{int.class}, var1);
    }

    private static void setItem(Object var0, int var1, Object var2) throws ReflectiveOperationException {
        invokeOnApi(
            var0,
            "org.bukkit.inventory.Inventory",
            "setItem",
            new Class[]{int.class, api("org.bukkit.inventory.ItemStack")},
            var1,
            var2
        );
    }

    private static int configInt(Object var0, String var1, int var2) {
        try {
            Object var3 = privateField(var0, "plugin");
            Object var4 = invokeOnPublic(var3, "getConfig", new Class[0]);
            Object var5 = invokeOnApi(
                var4,
                "org.bukkit.configuration.ConfigurationSection",
                "getInt",
                new Class[]{String.class, int.class},
                "resource-pack.models." + var1,
                var2
            );
            return ((Number)var5).intValue();
        } catch (ReflectiveOperationException var6) {
            warnOnce("read item model configuration", var6);
            return var2;
        }
    }

    private static String colored(String var0) {
        return var0.replace('&', '§');
    }

    private static Object makeIcon(String var0, String var1, String... var2) throws ReflectiveOperationException {
        Class var3 = api("org.bukkit.Material");

        Enum var4;
        try {
            var4 = Enum.valueOf(var3.asSubclass(Enum.class), var0);
        } catch (IllegalArgumentException var12) {
            var4 = Enum.valueOf(var3.asSubclass(Enum.class), "BOOK");
        }

        Object var5 = api("org.bukkit.inventory.ItemStack").getConstructor(var3).newInstance(var4);
        Object var6 = invokeOnApi(var5, "org.bukkit.inventory.ItemStack", "getItemMeta", new Class[0]);
        invokeOnApi(var6, "org.bukkit.inventory.meta.ItemMeta", "setDisplayName", new Class[]{String.class}, colored(var1));
        ArrayList var7 = new ArrayList(var2.length);

        for (String var11 : var2) {
            var7.add(colored(var11));
        }

        invokeOnApi(var6, "org.bukkit.inventory.meta.ItemMeta", "setLore", new Class[]{List.class}, var7);
        invokeOnApi(
            var5, "org.bukkit.inventory.ItemStack", "setItemMeta", new Class[]{api("org.bukkit.inventory.meta.ItemMeta")}, var6
        );
        return var5;
    }

    private static void replace(Object var0, int var1, String var2, String var3, String... var4) throws ReflectiveOperationException {
        setItem(var0, var1, makeIcon(var2, var3, var4));
    }

    private static int size(Object var0) throws ReflectiveOperationException {
        return ((Number)invokeOnApi(var0, "org.bukkit.inventory.Inventory", "getSize", new Class[0])).intValue();
    }

}
