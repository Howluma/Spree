package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.LegendaryExpansion;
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

    private static Object topInventory(Object var0, String var1) throws ReflectiveOperationException {
        Object var2 = invokeOnApi(var0, "org.bukkit.entity.Player", "getOpenInventory", new Class[0]);
        if (var2 == null) {
            return null;
        }

        String var3 = (String)invokeOnApi(var2, "org.bukkit.inventory.InventoryView", "getTitle", new Class[0]);
        return var3 != null && visible(var3).toLowerCase(Locale.ROOT).contains(var1.toLowerCase(Locale.ROOT))
            ? invokeOnApi(var2, "org.bukkit.inventory.InventoryView", "getTopInventory", new Class[0])
            : null;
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

    private static boolean packEnabled(Object var0) {
        try {
            Object var1 = privateField(var0, "plugin");
            Object var2 = invokeOnPublic(var1, "getConfig", new Class[0]);
            return (Boolean)invokeOnApi(
                var2,
                "org.bukkit.configuration.ConfigurationSection",
                "getBoolean",
                new Class[]{String.class, boolean.class},
                "resource-pack.enabled",
                true
            );
        } catch (ReflectiveOperationException var3) {
            warnOnce("check resource pack settings", var3);
            return true;
        }
    }

    public static void finishLegendaryMenu(Object var0, Object var1) {
        label45: {
            label44: {
                try {
                    if (!(Boolean)invokeOnApi(
                        var1, "org.bukkit.entity.Player", "hasPermission", new Class[]{String.class}, "spree.admin"
                    )) {
                        break label45;
                    }

                    Object var2 = topInventory(var1, "Legendaries");
                    if (var2 == null || !packEnabled(var0)) {
                        break label44;
                    }

                    Class var3 = api("org.bukkit.inventory.meta.ItemMeta");
                    Class var4 = api("org.bukkit.inventory.meta.components.CustomModelDataComponent");

                    for (int var5 = 0; var5 < LEGENDARY_IDS.length; var5++) {
                        Object var6 = getItem(var2, 10 + var5);
                        if (var6 != null) {
                            Object var7 = invokeOnApi(var6, "org.bukkit.inventory.ItemStack", "getItemMeta", new Class[0]);
                            if (var7 != null) {
                                Object var8 = invokeOnApi(
                                    var7, "org.bukkit.inventory.meta.ItemMeta", "getCustomModelDataComponent", new Class[0]
                                );
                                if (var8 != null) {
                                    int var9 = configInt(var0, LEGENDARY_IDS[var5], 721001 + var5);
                                    invokeOnApi(
                                        var8,
                                        "org.bukkit.inventory.meta.components.CustomModelDataComponent",
                                        "setFloats",
                                        new Class[]{List.class},
                                        List.of((float)var9)
                                    );
                                    invokeOnApi(
                                        var7,
                                        "org.bukkit.inventory.meta.ItemMeta",
                                        "setCustomModelDataComponent",
                                        new Class[]{var4},
                                        var8
                                    );
                                    invokeOnApi(var6, "org.bukkit.inventory.ItemStack", "setItemMeta", new Class[]{var3}, var7);
                                    setItem(var2, 10 + var5, var6);
                                }
                            }
                        }
                    }
                } catch (ReflectiveOperationException var10) {
                    warnOnce("legendary menu custom textures", var10);
                }

                LegendaryExpansion.refreshLegendaryMenu(var0, var1);
                return;
            }

            LegendaryExpansion.refreshLegendaryMenu(var0, var1);
            return;
        }

        LegendaryExpansion.refreshLegendaryMenu(var0, var1);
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

    private static void setTooltip(Object var0, int var1, String var2, String... var3) throws ReflectiveOperationException {
        Object var4 = getItem(var0, var1);
        if (var4 != null) {
            Object var5 = invokeOnApi(var4, "org.bukkit.inventory.ItemStack", "getItemMeta", new Class[0]);
            if (var5 != null) {
                invokeOnApi(
                    var5, "org.bukkit.inventory.meta.ItemMeta", "setDisplayName", new Class[]{String.class}, colored(var2)
                );
                ArrayList var6 = new ArrayList(var3.length);

                for (String var10 : var3) {
                    var6.add(colored(var10));
                }

                invokeOnApi(var5, "org.bukkit.inventory.meta.ItemMeta", "setLore", new Class[]{List.class}, var6);
                invokeOnApi(
                    var4,
                    "org.bukkit.inventory.ItemStack",
                    "setItemMeta",
                    new Class[]{api("org.bukkit.inventory.meta.ItemMeta")},
                    var5
                );
                setItem(var0, var1, var4);
            }
        }
    }

    public static void finishGuide(Object var0) {
    }

    public static void finishDashboard(Object var0) {
    }

    public static void finishProgressionHome(Object var0) {
    }

    public static void finishMilestones(Object var0, Object var1, boolean var2) {
    }

    public static void finishChoiceScreen(Object var0, Object var1, int var2, boolean var3) {
    }

    public static void finishPerks(Object var0) {
    }

    private static void addWrapped(List<String> var0, String var1, String var2, int var3) {
        if (var1 != null && !var1.isBlank()) {
            StringBuilder var4 = new StringBuilder();

            for (String var8 : visible(var1).trim().split("\\s+")) {
                if (var4.length() > 0 && var4.length() + var8.length() + 1 > var3) {
                    var0.add(var2 + var4);
                    var4.setLength(0);
                }

                if (var4.length() > 0) {
                    var4.append(' ');
                }

                var4.append(var8);
            }

            if (var4.length() > 0) {
                var0.add(var2 + var4);
            }
        }
    }

    private static void renderCatalog(Object var0, Object var1, String var2) throws ReflectiveOperationException {
        Object var3 = getItem(var0, 0);
        Object var4 = getItem(var0, 1);
        if (var3 == null) {
            var3 = makeIcon("BLUE_STAINED_GLASS_PANE", "&8");
        }

        if (var4 == null) {
            var4 = makeIcon("BLACK_STAINED_GLASS_PANE", "&8");
        }

        for (int var5 = 9; var5 < 45; var5++) {
            setItem(var0, var5, var5 % 9 != 0 && var5 % 9 != 8 ? var4 : var3);
        }

        if ("PERK".equals(var2)) {
            Object var16 = invokeOnApi(null, "dev.howluma.spreecore.PerkType", "values", new Class[0]);
            Object[] var17 = (Object[])var16;
            if (var17.length > PERK_GUIDE_SLOTS.length) {
                throw new IllegalStateException("Perk guide needs more slots: " + var17.length);
            }

            replace(
                var0,
                4,
                "ENCHANTED_BOOK",
                "&a&lALL " + var17.length + " PERKS",
                "&7Random rewards given automatically.",
                "&8No claim required."
            );

            for (int var18 = 0; var18 < var17.length; var18++) {
                Object var19 = var17[var18];
                String var20 = (String)var19.getClass().getField("display").get(var19);
                String var21 = String.valueOf(invokeOnApi(var19, "dev.howluma.spreecore.PerkType", "icon", new Class[0]));
                String var22 = (String)invokeOnApi(var19, "dev.howluma.spreecore.PerkType", "effectDescription", new Class[0]);
                String var23 = (String)invokeOnApi(var19, "dev.howluma.spreecore.PerkType", "effectNote", new Class[0]);
                ArrayList<String> var24 = new ArrayList<>();
                addWrapped(var24, var22, "&7", 35);
                addWrapped(var24, var23, "&8", 35);
                replace(var0, PERK_GUIDE_SLOTS[var18], var21, "&b" + var20, var24.toArray(String[]::new));
            }
        } else {
            Class var15 = api("dev.howluma.spreecore.ProgressionCatalog$Kind");
            Object var6 = invokeOnApi(null, "dev.howluma.spreecore.ProgressionCatalog", "options", new Class[]{var15}, var1);
            List var7 = (List)var6;
            int[] var8 = "TALENT".equals(var2) ? TALENT_GUIDE_SLOTS : SMALL_GUIDE_SLOTS;
            if (var7.size() > var8.length) {
                throw new IllegalStateException(var2 + " guide needs more slots: " + var7.size());
            }

            if ("TALENT".equals(var2)) {
                replace(
                    var0,
                    4,
                    "BLAZE_POWDER",
                    "&b&lALL " + var7.size() + " TALENTS",
                    "&7Each tier offers 3 choices.",
                    "&7Pick one in Progression."
                );
            } else if ("PRIVILEGE".equals(var2)) {
                replace(
                    var0,
                    4,
                    "SHIELD",
                    "&b&lALL " + var7.size() + " PRIVILEGES",
                    "&7Pick one at each earned tier.",
                    "&8Claim in Progression."
                );
            } else {
                if (!"INFUSION".equals(var2)) {
                    return;
                }

                replace(
                    var0,
                    4,
                    "BEACON",
                    "&b&lALL " + var7.size() + " INFUSIONS",
                    "&7Pick a lasting bonus per tier.",
                    "&8Claim in Progression."
                );
            }

            for (int var9 = 0; var9 < var7.size(); var9++) {
                Object var10 = var7.get(var9);
                String var11 = (String)invokeOnApi(
                    var10, "dev.howluma.spreecore.ProgressionCatalog$Option", "name", new Class[0]
                );
                String var12 = (String)invokeOnApi(
                    var10, "dev.howluma.spreecore.ProgressionCatalog$Option", "description", new Class[0]
                );
                String var13 = String.valueOf(
                    invokeOnApi(var10, "dev.howluma.spreecore.ProgressionCatalog$Option", "icon", new Class[0])
                );
                ArrayList<String> var14 = new ArrayList<>();
                addWrapped(var14, var12, "&7", 35);
                replace(var0, var8[var9], var13, "&b" + var11, var14.toArray(String[]::new));
            }
        }
    }

    public static void finishGuideKind(Object var0) {
    }

    public static boolean interceptGuideClick(Object var0, Object var1, Object var2, int var3) {
        return false;
    }

    public static String enhanceMilestoneStatus(String var0, boolean var1, boolean var2, int var3, int var4, boolean var5) {
        if (!var1) {
            return var0;
        } else if (var3 < var4 && !var2 && !var5) {
            return "&e&lUNCLAIMED - CLICK TO CLAIM";
        } else {
            return var3 < var4 && var2 && !var5 ? "&b&lCLAIMED - NEEDS SPREE" : var0;
        }
    }

    private static int size(Object var0) throws ReflectiveOperationException {
        return ((Number)invokeOnApi(var0, "org.bukkit.inventory.Inventory", "getSize", new Class[0])).intValue();
    }

    private static void appendLore(Object var0, int var1, String... var2) throws ReflectiveOperationException {
        Object var3 = getItem(var0, var1);
        if (var3 != null) {
            Object var4 = invokeOnApi(var3, "org.bukkit.inventory.ItemStack", "getItemMeta", new Class[0]);
            if (var4 != null) {
                List var5 = (List)invokeOnApi(var4, "org.bukkit.inventory.meta.ItemMeta", "getLore", new Class[0]);
                ArrayList var6 = var5 == null ? new ArrayList() : new ArrayList(var5);

                for (String var10 : var2) {
                    var6.add(colored(var10));
                }

                invokeOnApi(var4, "org.bukkit.inventory.meta.ItemMeta", "setLore", new Class[]{List.class}, var6);
                invokeOnApi(
                    var3,
                    "org.bukkit.inventory.ItemStack",
                    "setItemMeta",
                    new Class[]{api("org.bukkit.inventory.meta.ItemMeta")},
                    var4
                );
                setItem(var0, var1, var3);
            }
        }
    }
}
