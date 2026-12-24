package dev.howluma.spreecore.expansion;

import dev.howluma.spreecore.LegendaryIdentity;
import dev.howluma.spreecore.LegendaryRework242;
import dev.howluma.spreecore.Recovery251;
import dev.howluma.spreecore.SpreeLore;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class UnifiedLegendaryLore {
    private static final Map<String, UnifiedLegendaryLore.Tone> THEMES = Map.ofEntries(
        Map.entry("tundra", new UnifiedLegendaryLore.Tone(9693951, 2583717)),
        Map.entry("butcherer", new UnifiedLegendaryLore.Tone(15960988, 9713743)),
        Map.entry("stormbreaker", new UnifiedLegendaryLore.Tone(16767609, 10774303)),
        Map.entry("aquafier", new UnifiedLegendaryLore.Tone(7006168, 2518929)),
        Map.entry("darkheart", new UnifiedLegendaryLore.Tone(12357097, 5846407)),
        Map.entry("hailstorm", new UnifiedLegendaryLore.Tone(9762296, 3574950)),
        Map.entry("bloodsbane", new UnifiedLegendaryLore.Tone(16026786, 8398920)),
        Map.entry("deadpoint", new UnifiedLegendaryLore.Tone(15758441, 6826553)),
        Map.entry("faultline", new UnifiedLegendaryLore.Tone(15049066, 7094065)),
        Map.entry("parallax", new UnifiedLegendaryLore.Tone(16110463, 8871980)),
        Map.entry("crescendo", new UnifiedLegendaryLore.Tone(16103850, 9858660)),
        Map.entry("flicker", new UnifiedLegendaryLore.Tone(11857870, 3568728))
    );
    private static final String[] SLOTS = new String[]{"Passive", "Offhand", "Passive", "Sneak + Offhand"};
    private static final int[] DEFAULT_UNLOCK = new int[]{0, 5, 10, 15};
    private static final Map<String, UnifiedLegendaryLore.Weapon> CATALOG = new LinkedHashMap<>();
    private static final String ROOT = "legendary.weapons.";

    private UnifiedLegendaryLore() {
    }

    private static String hex(int var0) {
        StringBuilder var1 = new StringBuilder("§x");

        for (char var5 : String.format(Locale.ROOT, "%06x", var0).toCharArray()) {
            var1.append('§').append(var5);
        }

        return var1.toString();
    }

    private static String tint(UnifiedLegendaryLore.Weapon var0, boolean var1) {
        UnifiedLegendaryLore.Tone var2 = THEMES.get(var0.id);
        return hex(var2 == null ? 11056062 : (var1 ? var2.bright : var2.dark));
    }

    private static String gradient(UnifiedLegendaryLore.Weapon var0, String var1) {
        UnifiedLegendaryLore.Tone var2 = THEMES.get(var0.id);
        if (var2 == null) {
            return "§7" + var1;
        }

        StringBuilder var3 = new StringBuilder();
        int var4 = Math.max(1, var1.length() - 1);
        int var5 = 0;

        for (char var9 : var1.toCharArray()) {
            double var10 = (double)(var5++) / var4;
            int var12 = var2.bright;
            int var13 = var2.dark;
            int var14 = (int)Math.round((var12 >> 16 & 0xFF) * (1.0 - var10) + (var13 >> 16 & 0xFF) * var10);
            int var15 = (int)Math.round((var12 >> 8 & 0xFF) * (1.0 - var10) + (var13 >> 8 & 0xFF) * var10);
            int var16 = (int)Math.round((var12 & 0xFF) * (1.0 - var10) + (var13 & 0xFF) * var10);
            var3.append(hex(var14 << 16 | var15 << 8 | var16)).append(var9);
        }

        return var3.toString();
    }

    private static String divider(UnifiedLegendaryLore.Weapon var0) {
        return gradient(var0, "━━━━━━━━━━━━━━━━━━━━");
    }

    private static UnifiedLegendaryLore.Skill s(String var0, String var1, String var2) {
        return new UnifiedLegendaryLore.Skill(var0, new String[]{var1, var2}, null, null, null, 0);
    }

    private static UnifiedLegendaryLore.Skill s(String var0, String var1, String var2, String var3) {
        return new UnifiedLegendaryLore.Skill(var0, new String[]{var1, var2}, var3, null, null, 0);
    }

    private static UnifiedLegendaryLore.Skill act(String var0, String var1, String var2, String var3) {
        return new UnifiedLegendaryLore.Skill(var0, new String[]{var1, var2}, null, var3, null, 0);
    }

    private static UnifiedLegendaryLore.Skill cd(UnifiedLegendaryLore.Skill var0, String var1, int var2) {
        return new UnifiedLegendaryLore.Skill(var0.name, var0.detail, var0.unlockKey, var0.activationOverride, var1, var2);
    }

    private static void add(String var0, String var1, String var2, String var3, String var4, UnifiedLegendaryLore.Skill... var5) {
        if (var5.length != 4) {
            throw new IllegalArgumentException("Exactly 4 skills per weapon: " + var0);
        }

        CATALOG.put(var0, new UnifiedLegendaryLore.Weapon(var0, var1, var2, var3, var4, var5));
    }

    public static Set<String> ids() {
        return Collections.unmodifiableSet(CATALOG.keySet());
    }

    /** The weapon's name in its own colors. */
    public static String name(String id) {
        UnifiedLegendaryLore.Weapon weapon = CATALOG.get(canonicalId(id));
        return weapon == null ? "§f" + id : gradient(weapon, weapon.title);
    }

    public static String idOf(Object var0) {
        if (var0 == null) {
            return "";
        } else if (var0 instanceof String var3) {
            return canonicalId(var3);
        } else {
            try {
                Field var1 = var0.getClass().getField("id");
                return canonicalId(String.valueOf(var1.get(var0)));
            } catch (Throwable var2) {
                return canonicalId(String.valueOf(var0));
            }
        }
    }

    public static String canonicalId(String var0) {
        if (var0 == null) {
            return "";
        } else {
            String var1 = var0.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").replace("'", "").replace(" ", "");
            if ("bloodbutcher".equals(var1) || "bloodbutcherer".equals(var1)) {
                return "butcherer";
            } else if ("aquifer".equals(var1)) {
                return "aquafier";
            } else {
                return "bloodsbane".equals(var1) ? "bloodsbane" : var1;
            }
        }
    }

    private static String color(String var0) {
        return var0.replace('&', '§');
    }

    private static String plainColor(String var0) {
        return var0.replaceAll("(?i)§[0-9a-fk-or]", "");
    }

    private static String tabulate(String var0) {
        return color(var0);
    }

    private static int unlock(UnifiedLegendaryLore.Weapon var0, int var1, Object var2) {
        // All weapons unlock at 5, 10 and 15. Those with an unlock key read it from the config.
        String var3 = var0.abilities[var1].unlockKey;
        if (var3 == null) {
            return var1 * 5;
        }

        Object var4 = invokeQuiet(config(var2), "getInt", "legendary.weapons." + var0.id + "." + var3, DEFAULT_UNLOCK[var1]);
        return var4 instanceof Number var5 ? var5.intValue() : DEFAULT_UNLOCK[var1];
    }

    private static Object config(Object var0) {
        Object var1 = invokeQuiet(var0, "getConfig");
        if (var1 != null) {
            return var1;
        }

        if (var0 != null) {
            try {
                Field var2 = var0.getClass().getDeclaredField("plugin");
                var2.setAccessible(true);
                var1 = invokeQuiet(var2.get(var0), "getConfig");
                if (var1 != null) {
                    return var1;
                }
            } catch (Throwable var3) {
            }
        }

        return null;
    }

    private static int cooldown(UnifiedLegendaryLore.Weapon var0, UnifiedLegendaryLore.Skill var1, Object var2) {
        if (var1.defaultCooldown <= 0) {
            return 0;
        }

        if (var1.cooldownKey == null) {
            return var1.defaultCooldown;
        }

        try {
            Object var3 = config(var2);
            if (invoke(var3, "getDouble", "legendary.weapons." + var0.id + "." + var1.cooldownKey, (double)var1.defaultCooldown) instanceof Number var5
                )
             {
                return Math.max(0, (int)Math.round(var5.doubleValue()));
            }
        } catch (Throwable var6) {
        }

        return var1.defaultCooldown;
    }

    public static List<String> render(Object var0, int var1, boolean var2, Object var3) {
        UnifiedLegendaryLore.Weapon var4 = CATALOG.get(idOf(var0));
        if (var4 == null) {
            return null;
        }

        int var5 = Math.max(0, var1);
        ArrayList var6 = new ArrayList(39);
        var6.addAll(SpreeLore.legendary(var4.id));
        var6.add(tabulate("&8&lLEGENDARY &8• ") + gradient(var4, var4.title.toUpperCase(Locale.ROOT)));
        var6.add(tabulate("&7" + var4.kind + " &8• &7Spree SMP"));
        var6.add(divider(var4));
        var6.add(tint(var4, true) + "§lABILITIES §8• §7Spree §f" + var5);

        for (int var7 = 0; var7 < 4; var7++) {
            UnifiedLegendaryLore.Skill var8 = var4.abilities[var7];
            int var9 = unlock(var4, var7, var3);
            boolean var10 = var2 || var5 >= var9;
            var6.add("");
            if (!var10) {
                var6.add("§8◇ §lUNDISCOVERED ABILITY §8[§7" + var9 + "§8]");
                var6.add("§8LOCKED §8• §7Unlock at Spree " + var9);
            } else {
                var6.add(tint(var4, true) + "◆ §l" + var8.name.toUpperCase(Locale.ROOT) + " §8[§7" + var9 + "§8]");
                var6.add(
                    "§8"
                        + (var8.activationOverride == null ? SLOTS[var7] : var8.activationOverride)
                        + " §8• "
                        + tint(var4, true)
                        + "UNLOCKED"
                );

                for (String var14 : var8.detail) {
                    var6.add("§7" + var14);
                }

                int var15 = cooldown(var4, var8, var3);
                if (var15 > 0) {
                    var6.add("§8Cooldown §8• §f" + var15 + "s");
                }
            }
        }

        var6.add("");
        var6.add(divider(var4));
        if (var2) {
            var6.add("§b§lTEST COPY §8• §7All abilities unlocked");
        } else {
            var6.add("§8Current Spree §8• §f" + var5);
        }

        return Collections.unmodifiableList(var6);
    }

    public static List<String> menuPreview(Object var0, int var1, Object var2, List<String> var3) {
        UnifiedLegendaryLore.Weapon var4 = CATALOG.get(idOf(var0));
        if (var4 == null) {
            return var3;
        }

        int var5 = Math.max(0, var1);
        ArrayList var6 = new ArrayList();
        var6.addAll(SpreeLore.legendary(var4.id));
        var6.add("§8LEGENDARY §8• " + gradient(var4, var4.title.toUpperCase(Locale.ROOT)));
        var6.add("§7" + var4.kind + " §8• §7Spree SMP");
        var6.add(divider(var4));
        var6.add(tint(var4, true) + "§lABILITY PROGRESSION §8• §7Spree §f" + var5);

        for (int var7 = 0; var7 < 4; var7++) {
            int var8 = unlock(var4, var7, var2);
            if (var5 < var8) {
                var6.add("§8◇ §lUNDISCOVERED ABILITY §8[§7" + var8 + "§8]");
                var6.add("§8  Unlock at Spree " + var8);
            } else {
                UnifiedLegendaryLore.Skill var9 = var4.abilities[var7];
                var6.add(tint(var4, true) + "◆ §l" + var9.name.toUpperCase(Locale.ROOT) + " §8[§7" + var8 + "§8]");
                var6.add("§7  " + var9.detail[0]);
                var6.add("§7  " + var9.detail[1]);
            }
        }

        var6.add(divider(var4));
        return var6;
    }

    public static List<String> renderOrOriginal(List<String> var0, Object var1, int var2, boolean var3, Object var4) {
        List var5 = render(var1, var2, var3, var4);
        return var5 == null ? var0 : var5;
    }

    public static List<String> fromLegacy(List<String> var0) {
        if (var0 == null) {
            return null;
        }

        String var1 = "";

        for (String var3 : var0) {
            if (var3 != null && var3.toUpperCase(Locale.ROOT).contains("LEGENDARY")) {
                var1 = plainColor(var3).toLowerCase(Locale.ROOT);
                break;
            }
        }

        for (UnifiedLegendaryLore.Weapon var5 : CATALOG.values()) {
            if (var1.contains(var5.title.toLowerCase(Locale.ROOT))) {
                return render(var5.id, 0, false, null);
            }
        }

        return var0;
    }

    public static boolean refreshItem(Object var0, int var1, Object var2) {
        if (!LegendaryIdentity.valid(var0)) {
            return false;
        }

        if (var0 == null) {
            return false;
        }

        try {
            Object var3 = invoke(var0, "getItemMeta");
            if (var3 == null) {
                return false;
            }

            Object var4 = invoke(var3, "getPersistentDataContainer");
            if (var4 == null) {
                return false;
            }

            Object var5 = Class.forName("org.bukkit.persistence.PersistentDataType").getField("STRING").get(null);
            String var7 = invoke(var4, "get", namespacedKey("spreecore", "relic", var2), var5) instanceof String var8
                ? canonicalId(var8)
                : "";
            if (!CATALOG.containsKey(var7)) {
                Object var18 = invokeQuiet(var2, "legendaries");
                var7 = idOf(invokeQuiet(var18, "type", var0));
                if (!CATALOG.containsKey(var7)) {
                    return false;
                }
            }

            Object var19 = Class.forName("org.bukkit.persistence.PersistentDataType").getField("BYTE").get(null);
            Object var9 = invokeQuiet(var4, "get", namespacedKey("spreecore", "test_copy", var2), var19);
            boolean var10 = var9 instanceof Number && ((Number)var9).intValue() != 0;
            List var11 = render(var7, var1, var10, var2);
            Object var12 = invokeQuiet(var3, "getLore");
            boolean var13 = !var11.equals(var12);
            boolean var14 = ensureVisualMetadata(var3, canonicalId(var7)) | ensureCombatAttributes(var3, canonicalId(var7));
            if (Set.of(
                    "__legacy_name_unused_deadpoint",
                    "__legacy_name_unused_faultline",
                    "__legacy_name_unused_parallax",
                    "__legacy_name_unused_crescendo",
                    "__legacy_name_unused_flicker"
                )
                .contains(var7)) {
                String var15 = LegendaryVisualParity.gradientName(var7);
                Object var16 = invokeQuiet(var3, "getDisplayName");
                if (var15 != null && !var15.equals(var16)) {
                    invoke(var3, "setDisplayName", var15);
                    var14 = true;
                }
            }

            boolean var20 = upgradeCopperBase(var0, var7);
            if (!var13 && !var14 && !var20) {
                return false;
            }

            if (var13) {
                invoke(var3, "setLore", var11);
            }

            invoke(var0, "setItemMeta", var3);
            return true;
        } catch (Throwable var17) {
            return false;
        }
    }

    public static void decorateNativeModel(Object var0, String var1) {
        String var2 = canonicalId(var1);
        if (CATALOG.containsKey(var2)) {
            ensureVisualMetadata(var0, var2);
        }
    }

    private static String modelId(String var0) {
        return switch (var0) {
            case "tundra" -> "tundra_tanto";
            case "butcherer" -> "blood_butcher";
            case "aquafier" -> "aquafier";
            case "bloodsbane" -> "bloods_bane";
            default -> var0;
        };
    }

    private static boolean ensureVisualMetadata(Object var0, String var1) {
        boolean var2 = false;

        try {
            Object var3 = namespacedKey("howluma", modelId(var1), null);
            Object var4 = invokeQuiet(var0, "getItemModel");
            if (!var3.equals(var4)) {
                invoke(var0, "setItemModel", var3);
                var2 = true;
            }
        } catch (Throwable var12) {
        }

        try {
            Object var16 = invokeQuiet(var0, "getEnchantmentGlintOverride");
            if (!Boolean.FALSE.equals(var16)) {
                invoke(var0, "setEnchantmentGlintOverride", Boolean.FALSE);
                var2 = true;
            }
        } catch (Throwable var11) {
        }

        try {
            Class var17 = Class.forName("org.bukkit.inventory.ItemFlag");
            Object var19 = invokeQuiet(var0, "getItemFlags");

            for (String var8 : new String[]{
                "HIDE_ENCHANTS", "HIDE_ATTRIBUTES", "HIDE_STORED_ENCHANTS", "HIDE_ADDITIONAL_TOOLTIP"
            }) {
                Enum var9;
                try {
                    var9 = Enum.valueOf(var17.asSubclass(Enum.class), var8);
                } catch (IllegalArgumentException var14) {
                    continue;
                }

                if (!(var19 instanceof Set var10 && var10.contains(var9))) {
                    Object var22 = Array.newInstance(var17, 1);
                    Array.set(var22, 0, var9);
                    invoke(var0, "addItemFlags", var22);
                    var2 = true;
                }
            }
        } catch (Throwable var15) {
        }

        if ("deadpoint".equals(var1) || "flicker".equals(var1)) {
            try {
                Class var18 = Class.forName("org.bukkit.enchantments.Enchantment");
                Object var20 = invokestaticField(var18, "SHARPNESS");
                if (var20 == null) {
                    var20 = invokeStatic(var18, "getByKey", namespacedKey("minecraft", "sharpness", null));
                }

                if (var20 != null) {
                    Object var21 = invokeQuiet(var0, "getEnchantLevel", var20);
                    if (!(var21 instanceof Number) || ((Number)var21).intValue() != 5) {
                        invoke(var0, "addEnchant", var20, 5, true);
                        var2 = true;
                    }
                }
            } catch (Throwable var13) {
            }
        }

        return var2 | LegendaryRework242.applyName(var0, var1) | Recovery251.legendary_normalizeMeta(var0, var1);
    }

    private static boolean ensureCombatAttributes(Object var0, String var1) {
        double var2;
        double var4;
        switch (var1) {
            case "deadpoint":
                var2 = 10.0;
                var4 = 1.0;
                break;
            case "flicker":
                var2 = 6.0;
                var4 = 2.0;
                break;
            case "crescendo":
                var2 = 8.0;
                var4 = 1.6;
                break;
            default:
                return false | LegendaryRework242.upgradeDamage(var0, var1);
        }

        boolean var10000;
        try {
            Class var28 = Class.forName("org.bukkit.attribute.Attribute");
            Object var29 = invokestaticField(var28, "ATTACK_DAMAGE");
            Object var8 = invokestaticField(var28, "ATTACK_SPEED");
            if (var29 == null) {
                var29 = invokestaticField(var28, "GENERIC_ATTACK_DAMAGE");
            }

            if (var8 == null) {
                var8 = invokestaticField(var28, "GENERIC_ATTACK_SPEED");
            }

            if (var29 == null || var8 == null) {
                return false | LegendaryRework242.upgradeDamage(var0, var1);
            }

            Class var9 = Class.forName("org.bukkit.attribute.AttributeModifier");
            Class var10 = Class.forName("org.bukkit.attribute.AttributeModifier$Operation");
            Class var11 = Class.forName("org.bukkit.inventory.EquipmentSlotGroup");
            Enum var12 = Enum.valueOf(var10.asSubclass(Enum.class), "ADD_NUMBER");
            Object var13 = invokestaticField(var11, "MAINHAND");
            if (var13 == null) {
                var13 = invokestaticField(var11, "HAND");
            }

            Constructor var14 = var9.getConstructor(Class.forName("org.bukkit.NamespacedKey"), double.class, var10, var11);
            Object[] var15 = new Object[]{var29, var8};
            String[] var16 = new String[]{"expansion_damage", "expansion_speed"};
            double[] var17 = new double[]{var2 - 1.0, var4 - 4.0};
            boolean var18 = false;

            for (int var19 = 0; var19 < 2; var19++) {
                Object var20 = namespacedKey("spreecore", var16[var19], null);
                Object var21 = invokeQuiet(var0, "getAttributeModifiers", var15[var19]);
                boolean var22 = false;
                if (var21 instanceof Iterable) {
                    for (Object var25 : (Iterable)var21) {
                        Object var26 = invokeQuiet(var25, "getKey");
                        if (var20.equals(var26)) {
                            var22 = true;
                            break;
                        }
                    }
                }

                if (!var22) {
                    Object var30 = var14.newInstance(var20, var17[var19], var12, var13);
                    invoke(var0, "addAttributeModifier", var15[var19], var30);
                    var18 = true;
                }
            }

            var10000 = var18;
        } catch (Throwable var27) {
            return false | LegendaryRework242.upgradeDamage(var0, var1);
        }

        return var10000 | LegendaryRework242.upgradeDamage(var0, var1);
    }

    private static boolean upgradeCopperBase(Object var0, String var1) {
        String var2 = switch (var1) {
            case "deadpoint" -> "COPPER_SPEAR";
            case "crescendo", "flicker" -> "COPPER_SWORD";
            default -> null;
        };
        if (var2 == null) {
            return false;
        }

        try {
            Object var7 = invoke(var0, "getType");
            if (var2.equals(String.valueOf(var7))) {
                return false;
            }

            Class var8 = Class.forName("org.bukkit.Material");
            Enum var5 = Enum.valueOf(var8.asSubclass(Enum.class), var2);
            invoke(var0, "setType", var5);
            return true;
        } catch (Throwable var6) {
            return false;
        }
    }

    private static Object invokestaticField(Class<?> var0, String var1) {
        try {
            return var0.getField(var1).get(null);
        } catch (Throwable var3) {
            return null;
        }
    }

    private static Object invokeStatic(Class<?> var0, String var1, Object... var2) throws Exception {
        for (Method var6 : var0.getMethods()) {
            if (Modifier.isStatic(var6.getModifiers())
                && var6.getName().equals(var1)
                && var6.getParameterCount() == var2.length) {
                Class[] var7 = var6.getParameterTypes();
                boolean var8 = true;

                for (int var9 = 0; var9 < var2.length; var9++) {
                    if (var2[var9] != null && !var7[var9].isInstance(var2[var9])) {
                        var8 = false;
                    }
                }

                if (var8) {
                    return var6.invoke(null, var2);
                }
            }
        }

        return null;
    }

    public static int refreshPlayer(Object var0, Object var1, boolean var2) {
        if (var0 == null) {
            return 0;
        }

        int var3 = 0;

        try {
            Object var4 = invokeQuiet(var1, "streaks");
            if (invokeQuiet(var4, "streak", var0) instanceof Number var6) {
                var3 = var6.intValue();
            }
        } catch (Throwable var7) {
        }

        byte var8 = 0;
        Object var9 = invokeQuiet(var0, "getInventory");
        return var8 + refreshInventory(var9, var3, var1);
    }

    private static int refreshInventory(Object var0, int var1, Object var2) {
        if (var0 == null) {
            return 0;
        }

        if (invokeQuiet(var0, "getContents") instanceof Object[] var4) {
            int var5 = 0;

            for (int var6 = 0; var6 < var4.length; var6++) {
                if (refreshItem(var4[var6], var1, var2)) {
                    try {
                        invoke(var0, "setItem", var6, var4[var6]);
                        var5++;
                    } catch (Throwable var8) {
                    }
                }
            }

            return var5;
        } else {
            return 0;
        }
    }

    private static Object namespacedKey(String var0, String var1, Object var2) throws Exception {
        Class var3 = Class.forName("org.bukkit.NamespacedKey");

        for (Constructor var7 : var3.getConstructors()) {
            Class[] var8 = var7.getParameterTypes();
            if (var8.length == 2) {
                if (var8[0] == String.class && var8[1] == String.class) {
                    return var7.newInstance(var0, var1);
                }

                if (var2 != null && var8[0].isInstance(var2) && var8[1] == String.class && var0.equals("spreecore")) {
                    return var7.newInstance(var2, var1);
                }
            }
        }

        throw new IllegalStateException("No NamespacedKey constructor");
    }

    private static Object invokeQuiet(Object var0, String var1, Object... var2) {
        try {
            return invoke(var0, var1, var2);
        } catch (Throwable var4) {
            return null;
        }
    }

    private static Object invoke(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    static {
        add(
            "tundra",
            "Tundra Tanto",
            "&b",
            "Dagger",
            "Frost / control",
            cd(
                s("Frostbite", "Hits may slow movement and attack speed.", "Debuff creates time for follow-up strikes."),
                "frostbite-cooldown-seconds",
                10
            ),
            cd(
                s("Ice Lock", "Prime your next hit to freeze an enemy.", "Briefly prevents their movement.", "freeze-unlock"),
                "cooldown-seconds",
                40
            ),
            s("Shatterpoint", "Deal bonus damage to slowed enemies.", "Requires precise follow-up hits.", "shatterpoint-unlock"),
            cd(
                s(
                    "Glacial Rift",
                    "Leave a wide freezing trail for 10 seconds.",
                    "Chill, then freeze enemies; gain movement speed.",
                    "glacial-rift-unlock"
                ),
                "glacial-rift-cooldown-seconds",
                55
            )
        );
        add(
            "butcherer",
            "Blood Butcher",
            "&c",
            "Axe",
            "Bleeding / lifesteal",
            cd(
                s("Bleeding", "Melee hits can cause true-damage bleed.", "Bleeding deals damage over time."),
                "bleed-proc-cooldown-seconds",
                10
            ),
            cd(
                s(
                    "Blood Rush",
                    "Trade maximum health for Strength III.",
                    "Power fades when the buff expires.",
                    "blood-rush-unlock"
                ),
                "blood-rush-cooldown-seconds",
                50
            ),
            s(
                "Bloodthirst",
                "Recover health when dealing melee damage.",
                "Healing rewards aggressive combat.",
                "bloodthirst-unlock"
            ),
            cd(
                s(
                    "Crimson Cleave",
                    "Release a damaging crimson cleave.",
                    "Catch multiple targets in its path.",
                    "crimson-cleave-unlock"
                ),
                "crimson-cleave-cooldown-seconds",
                60
            )
        );
        add(
            "stormbreaker",
            "Stormbreaker",
            "&6",
            "Axe",
            "Lightning / area pressure",
            cd(
                s("Static Momentum", "Sprinting charges your next melee blow.", "Release the stored power on impact."),
                "static-momentum-cooldown-seconds",
                4
            ),
            cd(
                s("Thunderclap", "Release a heavy lightning shockwave.", "Damages enemies around you.", "thunderclap-unlock"),
                "thunderclap-cooldown-seconds",
                35
            ),
            cd(
                s("Stormbrand", "Charged hits mark an enemy.", "Their retaliation triggers lightning.", "stormbrand-unlock"),
                "stormbrand-per-target-cooldown-seconds",
                7
            ),
            cd(
                s("Tempest", "Summon a visible storm overhead.", "Repeated lightning strikes hit enemies.", "tempest-unlock"),
                "tempest-cooldown-seconds",
                75
            )
        );
        add(
            "aquafier",
            "Aquifer",
            "&3",
            "Blade",
            "Water / momentum",
            s("Hydrokinetic", "Melee damage scales with your speed.", "Keep moving to maximize each strike."),
            cd(
                s("Riptide", "Dash quickly toward your crosshair.", "Damage enemies along your path.", "riptide-unlock"),
                "riptide-cooldown-seconds",
                15
            ),
            s("Slipstream", "Qualifying hits grant a bonus dash.", "Use it while Riptide is recharging.", "slipstream-unlock"),
            cd(
                s("Maelstrom", "Gather nearby water into a vortex.", "Pull enemies, then release a wave.", "maelstrom-unlock"),
                "maelstrom-cooldown-seconds",
                45
            )
        );
        add(
            "darkheart",
            "Darkheart",
            "&5",
            "Scythe",
            "Sweeping / soul binding",
            s("Dark Attraction", "Wide sweeps hit several enemies.", "The scythe draws targets inward."),
            cd(s("Soulbound", "Bind an enemy in a visible 6s chain.", "Bound enemies have Weakness I."), null, 35),
            s("Unrestrained", "Sweeping attacks strike a wider arc.", "Critical blows retain their damage."),
            cd(s("Abyssal Exchange", "Swap positions with a visible enemy.", "Target: Blindness + Wither V (5s)."), null, 60)
        );
        add(
            "hailstorm",
            "Hailstorm",
            "&b",
            "Ice Blaster",
            "Rapid ranged ice attacks",
            cd(act("Icebreaker", "Fire a rapid volley of icy bullets.", "Each hit deals true damage.", "Right Click"), null, 10),
            cd(s("Cold Frenzy", "Unleash rapid one-tick shots during frenzy.", "Only 0.5s between bursts."), null, 90),
            s("Ricochet", "Ice bullets can ricochet once.", "Land shots from unexpected angles."),
            cd(s("Glacial Rail", "Launch a giant piercing ice sphere.", "Deals heavy true damage in a line."), null, 45)
        );
        add(
            "bloodsbane",
            "Blood's Bane",
            "&d",
            "Sword",
            "Combos / blood echoes",
            s("Bloodlust", "Consecutive hits build bonus damage.", "The combo fades without attacks."),
            cd(
                s(
                    "Crimson Thread",
                    "Mark an enemy with a crimson thread.",
                    "Dash toward them; walls block travel.",
                    "crimson-thread-unlock"
                ),
                "crimson-thread-cooldown-seconds",
                45
            ),
            s(
                "Relentless",
                "Sustained attacks grant a speed boost.",
                "Keep the combo active to retain it.",
                "relentless-unlock"
            ),
            cd(
                s(
                    "Bloodstorm",
                    "Create up to seven powerful combat echoes.",
                    "Echoes repeat 40% of your damage.",
                    "bloodstorm-unlock"
                ),
                "bloodstorm-cooldown-seconds",
                60
            )
        );
        add(
            "deadpoint",
            "Deadpoint",
            "&3",
            "Spear",
            "Spear mastery / momentum",
            cd(
                s(
                    "Vanguard",
                    "Sneak + left-click to lunge forward. 10s cooldown.",
                    "Jabs and charges still work while recharging."
                ),
                null,
                10
            ),
            cd(
                s("Phantom Thrust", "Arm your next jab for 8 seconds.", "Piercing push: 3 true hearts, up to 9.5 blocks."),
                null,
                22
            ),
            s("Sweet Spot", "Maximum-range jabs gain bonus damage.", "Accurate jabs shorten Lunge cooldown."),
            cd(
                s("Breakneck", "Dash in any movement direction with a spear charge.", "Maximum 7 actual hearts per charge."),
                null,
                45
            )
        );
        add(
            "faultline",
            "Faultline",
            "&b",
            "Mace",
            "Seismic impacts / aerial combat",
            s("Unrelenting Impact", "No special mace cooldown between smashes.", "Direct hits cap at 5 actual hearts."),
            cd(
                s("Upheaval", "Launch nearby enemies and yourself upward.", "Enemies gain Slow Falling for 3 seconds."),
                null,
                22
            ),
            s("Second Wind", "Smashes burst you into the air again.", "Chain aerial hits with precise timing."),
            cd(
                s(
                    "Earthsplitter",
                    "Send three stronger, widening seismic waves.",
                    "2.5 true hearts, launch, Slowness II and Weakness."
                ),
                null,
                60
            )
        );
        add(
            "parallax",
            "Parallax",
            "&6",
            "Bow",
            "Long-range precision / impact control",
            cd(
                s("Piercing Focus", "Fully drawn arrows gain 1.5 damage.", "Normal bow cooldown; requires real arrows."),
                null,
                0
            ),
            cd(s("Singularity", "Arm your next arrow for 10 seconds.", "Impact pulls and slows nearby enemies."), null, 24),
            s(
                "Far Sight",
                "Fully drawn hits from 15+ blocks gain 2.5 damage.",
                "Long-range hits reduce Singularity cooldown by 3s."
            ),
            cd(
                s(
                    "Crossfire",
                    "Arm a devastating lightning-like arrow for 12s.",
                    "+4 damage; nearby enemies take 2 true hearts."
                ),
                null,
                55
            )
        );
        add(
            "crescendo",
            "Crescendo",
            "&e",
            "Staff",
            "Spellcraft / precision",
            s("Spellweave", "Every third melee hit sends a slash.", "Slash travels five blocks forward."),
            cd(s("Runebreak", "Release a piercing magical crescent.", "Aimed spell, no prior charges needed."), null, 16),
            cd(s("Harmonic Guard", "Two quick hits create a short barrier.", "Absorbs up to 1.5 hearts of damage."), null, 20),
            cd(s("Grand Finale", "Summon three separately aimed blades.", "Their combined hit damage is capped."), null, 55)
        );
        add(
            "flicker",
            "Flicker",
            "&a",
            "Dagger",
            "Feints / fast precision",
            cd(s("Blindside", "Strike from a side or rear angle.", "Flanking hits gain 3.5 damage; 3s per target."), null, 5),
            cd(s("Feintstep", "Dash four blocks along your movement.", "Leave a short-lived spectral decoy."), null, 18),
            cd(
                s(
                    "Quickdraw",
                    "Switch from a different weapon to prime.",
                    "Recover 45% of damage lost to mitigation as true damage."
                ),
                null,
                10
            ),
            cd(s("Blade Waltz", "Empower three rapid dagger strikes.", "Escalating +2 / +3 / +4 damage and speed."), null, 50)
        );
    }

    private record Skill(
        String name, String[] detail, String unlockKey, String activationOverride, String cooldownKey, int defaultCooldown
    ) {
    }

    private record Tone(int bright, int dark) {
    }

    private record Weapon(
        String id, String title, String tint, String kind, String base, UnifiedLegendaryLore.Skill[] abilities
    ) {
    }
}
