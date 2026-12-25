package dev.howluma.spreecore;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LegendaryCopperBridge {
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> BLEED_EPOCH = new ConcurrentHashMap<>();
    private static long nextEpoch = 0L;
    private static final Map<UUID, Long> BLEED_COOLDOWN_UNTIL = new ConcurrentHashMap<>();
    private static final Set<String> LEGENDARIES = Set.of(
        "tundra", "butcherer", "stormbreaker", "aquafier", "darkheart", "hailstorm", "bloodsbane"
    );
    private static final Map<String, String> BASES = Map.of(
        "tundra",
        "COPPER_SWORD",
        "butcherer",
        "COPPER_AXE",
        "stormbreaker",
        "COPPER_AXE",
        "aquafier",
        "COPPER_SWORD",
        "darkheart",
        "COPPER_SWORD",
        "bloodsbane",
        "COPPER_SWORD"
    );
    private static final Map<String, String> LEGACY_NAMES = Map.of(
        "Relic: Tundra Tanto",
        "tundra",
        "Relic: Blood Butcherer",
        "butcherer",
        "Relic: Storm Breaker",
        "stormbreaker",
        "Relic: Aquafier",
        "aquafier",
        "Relic: Darkheart",
        "darkheart",
        "Relic: Hailstorm",
        "hailstorm",
        "Relic: Bloods Bane",
        "bloodsbane"
    );

    private LegendaryCopperBridge() {
    }

    private static void suppressLegendaryGlint(Object var0, String var1) {
        if (var0 != null && LEGENDARIES.contains(var1)) {
            try {
                call(var0, "setEnchantmentGlintOverride", new Class[]{Boolean.class}, Boolean.FALSE);
            } catch (ReflectiveOperationException var3) {
                warn("legendary glint override", var3);
            }
        }
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            System.err.println("[SpreeCore] LegendaryCopperBridge " + var0 + ": " + var1);
        }
    }

    private static Class<?> cls(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    private static Object getField(String var0, String var1) throws ReflectiveOperationException {
        return cls(var0).getField(var1).get(null);
    }

    private static Object call(Object var0, String var1, Class<?>[] var2, Object... var3) throws ReflectiveOperationException {
        return SpreeReflectionFix.invoke(var0.getClass().getMethod(var1, var2), var0, var3);
    }

    private static Object call0(Object var0, String var1) throws ReflectiveOperationException {
        return call(var0, var1, new Class[0]);
    }

    private static Object key(String var0) throws ReflectiveOperationException {
        return SpreeReflectionFix.invoke(
            cls("org.bukkit.NamespacedKey").getMethod("fromString", String.class), null, new Object[]{var0}
        );
    }

    private static String pdcId(Object var0) {
        try {
            if (var0 == null || !(Boolean)call0(var0, "hasItemMeta")) {
                return null;
            }

            Object var1 = call0(var0, "getItemMeta");
            Object var2 = call0(var1, "getPersistentDataContainer");
            Class var3 = cls("org.bukkit.NamespacedKey");
            Class var4 = cls("org.bukkit.persistence.PersistentDataType");
            Object var5 = getField("org.bukkit.persistence.PersistentDataType", "STRING");
            if (call(var2, "get", new Class[]{var3, var4}, key("spreecore:relic"), var5) instanceof String var7
                && (BASES.containsKey(var7) || "hailstorm".equals(var7))) {
                return var7;
            }
        } catch (ReflectiveOperationException var8) {
            warn("read item tag", var8);
        }

        return null;
    }

    private static String legacyLoreId(Object var0) {
        return null;
    }

    private static boolean legacyMaterialMatches(Object var0, String var1) {
        return LegendaryIdentity.canonical(var0, var1);
    }

    public static boolean legacyMatches(Object var0, Object var1) {
        if (var0 != null && var1 != null) {
            String var2 = String.valueOf(var1).toLowerCase(Locale.ROOT);
            String var3 = pdcId(var0);
            return var2.equals(var3) && legacyMaterialMatches(var0, var2);
        } else {
            return false;
        }
    }

    public static void decorateMeta(Object var0, String var1) {
        if (var0 != null && var1 != null) {
            suppressLegendaryGlint(var0, var1);
            if (LEGENDARIES.contains(var1)) {
                try {
                    call(var0, "setDisplayName", new Class[]{String.class}, boldName(var1.toUpperCase(Locale.ROOT)));
                    if (Boolean.TRUE.equals(call0(var0, "hasItemName"))) {
                        call(var0, "setItemName", new Class[]{String.class}, (Object) null);
                    }

                    configureLegendaryTooltip(var0);
                } catch (ReflectiveOperationException var18) {
                    warn("configure legendary tooltip", var18);
                }
            }

            try {
                String var2 = switch (var1) {
                    case "token", "fate-sigil" -> "howluma:spree";
                    default -> LegendaryFrameStyles.keyFor(var1);
                };
                Class var20 = cls("org.bukkit.NamespacedKey");
                call(var0, "setTooltipStyle", new Class[]{var20}, key(var2));
            } catch (ReflectiveOperationException var17) {
                warn("apply tooltip style", var17);
            }

            if (!BASES.containsKey(var1)) {
                LegendaryItemFixes.decorate(var0, var1);
            } else {
                boolean var19 = BASES.get(var1).endsWith("_AXE");

                try {
                    Class var21 = cls("org.bukkit.attribute.Attribute");
                    Object var23 = getField("org.bukkit.attribute.Attribute", "ATTACK_DAMAGE");
                    Object var5 = getField("org.bukkit.attribute.Attribute", "ATTACK_SPEED");
                    call(var0, "removeAttributeModifier", new Class[]{var21}, var23);
                    call(var0, "removeAttributeModifier", new Class[]{var21}, var5);
                    Class var6 = cls("org.bukkit.attribute.AttributeModifier");
                    Class var7 = cls("org.bukkit.attribute.AttributeModifier$Operation");
                    Class var8 = cls("org.bukkit.NamespacedKey");
                    Class var9 = cls("org.bukkit.inventory.EquipmentSlotGroup");
                    Object var10 = getField(var7.getName(), "ADD_NUMBER");
                    Object var11 = getField(var9.getName(), "MAINHAND");
                    Constructor var12 = var6.getConstructor(var8, double.class, var7, var9);
                    Object var13 = var12.newInstance(key("spreecore:legendary_damage"), var19 ? 9.0 : 7.0, var10, var11);
                    Object var14 = var12.newInstance(key("spreecore:legendary_speed"), var19 ? -3.0 : -2.4, var10, var11);
                    call(var0, "addAttributeModifier", new Class[]{var21, var6}, var23, var13);
                    call(var0, "addAttributeModifier", new Class[]{var21, var6}, var5, var14);
                } catch (ReflectiveOperationException var16) {
                    warn("apply netherite-equivalent attributes", var16);
                }

                try {
                    Class var22 = cls("org.bukkit.inventory.meta.Damageable");
                    if (var22.isInstance(var0)) {
                        call(var0, "setMaxDamage", new Class[]{Integer.class}, 2031);
                    }

                    call(var0, "setEnchantable", new Class[]{Integer.class}, 15);
                } catch (ReflectiveOperationException var15) {
                    warn("netherite durability and enchantability", var15);
                }

                LegendaryItemFixes.decorate(var0, var1);
            }
        } else {
            LegendaryItemFixes.decorate(var0, var1);
        }
    }

    private static void configureLegendaryTooltip(Object var0) throws ReflectiveOperationException {
        Class var1 = cls("org.bukkit.inventory.ItemFlag");
        Class var2 = Array.newInstance(var1, 0).getClass();
        if (call0(var0, "getItemFlags") instanceof Set var4) {
            Object var5 = getField("org.bukkit.inventory.ItemFlag", "HIDE_ENCHANTS");
            if (!var4.contains(var5)) {
                Object var6 = Array.newInstance(var1, 1);
                Array.set(var6, 0, var5);
                call(var0, "addItemFlags", new Class[]{var2}, var6);
            }

            for (String var7 : List.of("HIDE_ATTRIBUTES", "HIDE_ADDITIONAL_TOOLTIP")) {
                try {
                    Object var8 = getField("org.bukkit.inventory.ItemFlag", var7);
                    if (var4.contains(var8)) {
                        Object var9 = Array.newInstance(var1, 1);
                        Array.set(var9, 0, var8);
                        call(var0, "removeItemFlags", new Class[]{var2}, var9);
                    }
                } catch (NoSuchFieldException var11) {
                }
            }
        }

        try {
            call(var0, "setHideTooltip", new Class[]{boolean.class}, false);
        } catch (NoSuchMethodException var10) {
        }
    }

    private static boolean attributeMatches(Object var0, Object var1, String var2, double var3) throws ReflectiveOperationException {
        if (call(var0, "getAttributeModifiers", new Class[]{cls("org.bukkit.attribute.Attribute")}, var1) instanceof Collection var6
            )
         {
            if (var6.size() != 1) {
                return false;
            }

            Object var7 = var6.iterator().next();
            Object var8 = call0(var7, "getKey");
            double var9 = ((Number)call0(var7, "getAmount")).doubleValue();
            if (key(var2).equals(var8) && !(Math.abs(var9 - var3) > 1.0E-6)) {
                try {
                    Object var11 = call0(var7, "getSlotGroup");
                    return String.valueOf(var11).equals("MAINHAND") || String.valueOf(var11).equals("mainhand");
                } catch (NoSuchMethodException var12) {
                    return true;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public static boolean needsRepair(Object var0, Object var1) {
        if (var0 != null && var1 != null) {
            String var2 = String.valueOf(var1).toLowerCase(Locale.ROOT);
            if (!LEGENDARIES.contains(var2)) {
                return false;
            }

            try {
                if (call0(var0, "getItemFlags") instanceof Set var4) {
                    for (String var6 : List.of("HIDE_ATTRIBUTES", "HIDE_ADDITIONAL_TOOLTIP")) {
                        try {
                            if (var4.contains(getField("org.bukkit.inventory.ItemFlag", var6))) {
                                return true;
                            }
                        } catch (NoSuchFieldException var9) {
                        }
                    }

                    if (Boolean.TRUE.equals(call0(var0, "hasEnchants"))
                        && !var4.contains(getField("org.bukkit.inventory.ItemFlag", "HIDE_ENCHANTS"))) {
                        return true;
                    }
                }

                if (Boolean.TRUE.equals(call0(var0, "hasItemName"))) {
                    return true;
                }

                try {
                    if (Boolean.TRUE.equals(call0(var0, "isHideTooltip"))) {
                        return true;
                    }
                } catch (NoSuchMethodException var8) {
                }

                if (!Boolean.FALSE.equals(call0(var0, "getEnchantmentGlintOverride"))) {
                    return true;
                }

                if (!key(LegendaryFrameStyles.keyFor(var1)).equals(call0(var0, "getTooltipStyle"))) {
                    return true;
                }

                if (!BASES.containsKey(var2)) {
                    return false;
                }

                boolean var11 = BASES.get(var2).endsWith("_AXE");
                Object var12 = getField("org.bukkit.attribute.Attribute", "ATTACK_DAMAGE");
                Object var13 = getField("org.bukkit.attribute.Attribute", "ATTACK_SPEED");
                if (!attributeMatches(var0, var12, "spreecore:legendary_damage", var11 ? 9.0 : 7.0)) {
                    return true;
                }

                if (!attributeMatches(var0, var13, "spreecore:legendary_speed", var11 ? -3.0 : -2.4)) {
                    return true;
                }

                if (cls("org.bukkit.inventory.meta.Damageable").isInstance(var0)) {
                    if (!Boolean.TRUE.equals(call0(var0, "hasMaxDamage"))) {
                        return true;
                    }

                    if (((Number)call0(var0, "getMaxDamage")).intValue() != 2031) {
                        return true;
                    }
                }

                return !Boolean.TRUE.equals(call0(var0, "hasEnchantable"))
                    ? true
                    : ((Number)call0(var0, "getEnchantable")).intValue() != 15;
            } catch (ReflectiveOperationException var10) {
                warn("inspect legendary item components", var10);
                return false;
            }
        } else {
            return false;
        }
    }

    public static void migrateInventory(Object var0) {
        try {
            Object var1 = call0(var0, "getInventory");
            Object var2 = call0(var1, "getContents");
            if (!(var2 instanceof Object[] var3)) {
                return;
            }

            boolean var4 = false;

            for (int var5 = 0; var5 < var3.length; var5++) {
                Object var6 = var3[var5];
                if (var6 != null) {
                    String var7 = pdcId(var6);
                    if (var7 == null) {
                        var7 = legacyLoreId(var6);
                    }

                    if (var7 != null && LEGENDARIES.contains(var7) && legacyMaterialMatches(var6, var7)) {
                        Object var8 = call0(var6, "getType");
                        String var9 = BASES.get(var7);
                        if (var9 != null && !var9.equals(String.valueOf(var8))) {
                            Object var10 = getField("org.bukkit.Material", var9);
                            call(var6, "setType", new Class[]{cls("org.bukkit.Material")}, var10);
                        }

                        Object var16 = call0(var6, "getItemMeta");
                        if (var16 != null) {
                            Object var11 = call0(var16, "getPersistentDataContainer");
                            Class var12 = cls("org.bukkit.NamespacedKey");
                            Class var13 = cls("org.bukkit.persistence.PersistentDataType");
                            Object var14 = getField("org.bukkit.persistence.PersistentDataType", "STRING");
                            call(var11, "set", new Class[]{var12, var13, Object.class}, key("spreecore:relic"), var14, var7);
                            call(var11, "remove", new Class[]{var12}, key("spreecore:specialist_temporary_netherite"));
                            decorateMeta(var16, var7);
                            call(var6, "setItemMeta", new Class[]{cls("org.bukkit.inventory.meta.ItemMeta")}, var16);
                            var4 = true;
                        }
                    }
                }
            }

            if (var4) {
                call(var1, "setContents", new Class[]{cls("[Lorg.bukkit.inventory.ItemStack;")}, var2);
            }
        } catch (ReflectiveOperationException var15) {
            warn("migrate player relics", var15);
        }
    }

    public static synchronized boolean claimBleed(UUID var0, long var1, long var3) {
        if (var3 <= 0L) {
            return true;
        }

        Long var5 = BLEED_COOLDOWN_UNTIL.get(var0);
        if (var5 != null && var1 < var5) {
            return false;
        }

        BLEED_COOLDOWN_UNTIL.put(var0, var1 + var3);
        if (BLEED_COOLDOWN_UNTIL.size() > 2048) {
            BLEED_COOLDOWN_UNTIL.entrySet().removeIf(var2 -> var2.getValue() < var1);
        }

        return true;
    }

    public static boolean replaceWither(Object var0, Object var1, Object var2) {
        try {
            if (var2 != getField("org.bukkit.potion.PotionEffectType", "WITHER")) {
                return false;
            }

            Field var3 = var0.getClass().getDeclaredField("plugin");
            var3.setAccessible(true);
            Object var4 = var3.get(var0);
            Object var5 = call0(var4, "getConfig");
            Class var6 = cls("org.bukkit.scheduler.BukkitScheduler");
            Object var7 = SpreeReflectionFix.invoke(cls("org.bukkit.Bukkit").getMethod("getScheduler"), null, new Object[0]);
            UUID var8 = (UUID)call0(var1, "getUniqueId");
            double var9 = (Double)call(
                var5,
                "getDouble",
                new Class[]{String.class, double.class},
                "legendary.weapons.butcherer.bleed-damage-hearts",
                1.0
            );
            int var11 = (Integer)call(
                var5, "getInt", new Class[]{String.class, int.class}, "legendary.weapons.butcherer.bleed-interval-seconds", 2
            );
            int var12 = (Integer)call(
                var5, "getInt", new Class[]{String.class, int.class}, "legendary.weapons.butcherer.bleed-duration-seconds", 4
            );
            if (!(var9 <= 0.0) && var11 > 0 && var12 >= var11) {
                int var13 = (Integer)call(
                    var5,
                    "getInt",
                    new Class[]{String.class, int.class},
                    "legendary.weapons.butcherer.bleed-proc-cooldown-seconds",
                    10
                );
                if (!claimBleed(var8, System.currentTimeMillis(), Math.max(0, var13) * 1000L)) {
                    return true;
                }

                int var14 = Math.min(12, var12 / var11);
                long var15;
                synchronized (BLEED_EPOCH) {
                    var15 = ++nextEpoch;
                    BLEED_EPOCH.put(var8, var15);
                    LegendaryCombat216.markBleed(var8, var15);
                }

                for (int var24 = 1; var24 <= var14; var24++) {
                    boolean var18 = var24 == var14;
                    Runnable var19 = () -> {
                        try {
                            if (!Objects.equals(BLEED_EPOCH.get(var8), var15)) {
                                return;
                            }

                            if ((Boolean)call0(var1, "isDead") || !(Boolean)call0(var1, "isValid")) {
                                BLEED_EPOCH.remove(var8, var15);
                                return;
                            }

                            double var7x = (Double)call0(var1, "getHealth");
                            LegendaryCombat216.bleedTick(var8, var15, var1, var9, var18);
                            if (var18) {
                                BLEED_EPOCH.remove(var8, var15);
                            }
                        } catch (ReflectiveOperationException var9x) {
                            warn("bleed tick", var9x);
                            BLEED_EPOCH.remove(var8, var15);
                        }
                    };
                    long var20 = var11 * 20L * var24;
                    SpreeReflectionFix.invoke(
                        var6.getMethod("runTaskLater", cls("org.bukkit.plugin.Plugin"), Runnable.class, long.class),
                        var7,
                        new Object[]{var4, var19, var20}
                    );
                }

                BloodButcherFeedback.bleedStart(var1);
                return true;
            } else {
                return true;
            }
        } catch (ReflectiveOperationException var23) {
            warn("replace wither", var23);
            return true;
        }
    }

    public static boolean handleOffhand(Object var0, Object var1) {
        try {
            Object var2 = call0(var1, "getHand");
            if (!"OFF_HAND".equals(String.valueOf(var2))) {
                return false;
            }

            Object var3 = call0(var1, "getAction");
            if (!"RIGHT_CLICK_AIR".equals(String.valueOf(var3)) && !"RIGHT_CLICK_BLOCK".equals(String.valueOf(var3))) {
                return false;
            }

            Object var4 = call0(var1, "getPlayer");
            if (!(Boolean)call0(var4, "isSneaking")) {
                return false;
            }

            Field var5 = var0.getClass().getDeclaredField("plugin");
            var5.setAccessible(true);
            Object var6 = call0(var5.get(var0), "getConfig");
            if (!(Boolean)call(var6, "getBoolean", new Class[]{String.class, boolean.class}, "legendary.enabled", true)) {
                return false;
            }

            Object var7 = call0(call0(var4, "getInventory"), "getItemInOffHand");
            if (!"butcherer".equals(pdcId(var7))) {
                return false;
            }

            call(var1, "setCancelled", new Class[]{boolean.class}, true);
            Class var8 = cls("dev.howluma.spreecore.LegendaryType");
            Object var9 = var8.getField("BUTCHERER").get(null);
            Method var10 = var0.getClass().getDeclaredMethod("activateButcherer", cls("org.bukkit.entity.Player"), var8);
            var10.setAccessible(true);
            SpreeReflectionFix.invoke(var10, var0, new Object[]{var4, var9});
            return true;
        } catch (ReflectiveOperationException var11) {
            warn("offhand Blood Butcher active", var11);
            return false;
        }
    }

    public static List<?> updateLore(List<?> var0, Object var1) {
        return var0 != null && var1 != null
            ? SpreeVisualBridge.cleanLore(BloodButcherTierBridge.loreFor(var1, 0, null))
            : SpreeVisualBridge.cleanLore((List<String>) var0);
    }

    public static String boldName(Object var0) {
        return LegendaryNamePalette.boldName(var0);
    }

    public static void appearance(Object var0, Object var1) {
        if (var0 != null && var1 != null) {
            decorateMeta(var0, String.valueOf(var1).toLowerCase(Locale.ROOT));
        }
    }
}
