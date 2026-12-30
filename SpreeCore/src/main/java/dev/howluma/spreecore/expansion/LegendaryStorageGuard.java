package dev.howluma.spreecore.expansion;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

public final class LegendaryStorageGuard {
    private static final Map<UUID, Long> lastNotice = new HashMap<>();
    private static final Set<String> DIRECT_STORAGE = Set.of(
        "SHELF",
        "CHISELED_BOOKSHELF",
        "DECORATED_POT",
        "LECTERN",
        "JUKEBOX",
        "FLOWER_POT",
        "CAMPFIRE",
        "SOUL_CAMPFIRE",
        "COMPOSTER"
    );
    private static final Set<String> ENTITY_STORAGE = Set.of("ITEM_FRAME", "GLOW_ITEM_FRAME", "ARMOR_STAND");
    private static final Set<String> WARNED = new HashSet<>();

    private LegendaryStorageGuard() {
    }

    public static boolean isLegendaryItem(Object var0, Object var1) {
        if (var0 == null) {
            return false;
        }

        try {
            Object var2 = quiet(var0, "getItemMeta");
            Object var3 = quiet(var2, "getPersistentDataContainer");
            if (var3 != null
                && quiet(var3, "get", key("spreecore", "relic"), dataType("STRING")) instanceof String var5
                && UnifiedLegendaryLore.ids().contains(UnifiedLegendaryLore.canonicalId(var5))) {
                return true;
            }

            Object var7 = quiet(var1, "legendaries");
            return var7 != null && quiet(var7, "type", var0) != null;
        } catch (Throwable var6) {
            warn(var1, "recognition", var6);
            return false;
        }
    }

    public static void handle(Object var0, Object var1) {
        if (var0 != null && var1 != null) {
            try {
                switch (var0.getClass().getSimpleName()) {
                    case "InventoryClickEvent":
                    case "InventoryCreativeEvent":
                        onClick(var0, var1);
                        break;
                    case "InventoryDragEvent":
                        onDrag(var0, var1);
                        break;
                    case "InventoryMoveItemEvent":
                        onTransfer(var0, var1);
                        break;
                    case "InventoryPickupItemEvent":
                        onHopperPickup(var0, var1);
                        break;
                    case "PlayerInteractEvent":
                        onBlockInteract(var0, var1);
                        break;
                    case "PlayerInteractEntityEvent":
                    case "PlayerInteractAtEntityEvent":
                        onEntityInteract(var0, var1);
                        break;
                    case "PlayerArmorStandManipulateEvent":
                        onArmorStand(var0, var1);
                        break;
                    case "EntityPickupItemEvent":
                        onEntityPickup(var0, var1);
                }
            } catch (Throwable var4) {
                warn(var1, var0.getClass().getSimpleName(), var4);
            }
        }
    }

    private static void onClick(Object var0, Object var1) {
        Object var2 = quiet(var0, "getView");
        Object var3 = quiet(var2, "getTopInventory");
        Object var4 = quiet(var0, "getWhoClicked");
        if (var3 != null && var4 != null) {
            int var5 = number(quiet(var3, "getSize"), 0);
            int var6 = number(quiet(var0, "getRawSlot"), -999);
            Object var7 = quiet(var0, "getCursor");
            Object var8 = quiet(var0, "getCurrentItem");
            if ((!isLegendaryItem(var7, var1) || !isBundle(var8)) && (!isLegendaryItem(var8, var1) || !isBundle(var7))) {
                if (!CreativeInventoryFix.isPersonalCreativeView(var0)) {
                    if (var5 > 0) {
                        if (var6 >= 0 && var6 < var5) {
                            if (isLegendaryItem(var7, var1)) {
                                deny(var0, var4);
                                return;
                            }

                            int var9 = number(quiet(var0, "getHotbarButton"), -1);
                            if (var9 >= 0 && var9 <= 8) {
                                Object var10 = quiet(var4, "getInventory");
                                if (isLegendaryItem(quiet(var10, "getItem", var9), var1)) {
                                    deny(var0, var4);
                                    return;
                                }
                            }

                            Object var12 = quiet(var0, "getClick");
                            if (var12 != null && "SWAP_OFFHAND".equals(String.valueOf(var12))) {
                                Object var11 = quiet(var4, "getInventory");
                                if (isLegendaryItem(quiet(var11, "getItemInOffHand"), var1)) {
                                    deny(var0, var4);
                                    return;
                                }
                            }
                        } else if (var6 >= var5
                            && !"CRAFTING".equals(String.valueOf(quiet(var3, "getType")))
                            && Boolean.TRUE.equals(quiet(var0, "isShiftClick"))
                            && isLegendaryItem(var8, var1)) {
                            deny(var0, var4);
                        }
                    }
                }
            } else {
                deny(var0, var4);
            }
        }
    }

    private static void onDrag(Object var0, Object var1) {
        if (!CreativeInventoryFix.isPersonalCreativeView(var0)) {
            if (isLegendaryItem(quiet(var0, "getOldCursor"), var1)) {
                Object var2 = quiet(quiet(var0, "getView"), "getTopInventory");
                int var3 = number(quiet(var2, "getSize"), 0);
                Object var4 = quiet(var0, "getRawSlots");
                if (var3 > 0 && var4 instanceof Iterable) {
                    for (Object var7 : (Iterable)var4) {
                        if (var7 instanceof Number var8 && var8.intValue() >= 0 && var8.intValue() < var3) {
                            deny(var0, quiet(var0, "getWhoClicked"));
                            return;
                        }
                    }
                }
            }
        }
    }

    private static void onTransfer(Object var0, Object var1) {
        if (isLegendaryItem(quiet(var0, "getItem"), var1)) {
            deny(var0, null);
        }
    }

    private static void onHopperPickup(Object var0, Object var1) {
        Object var2 = quiet(var0, "getItem");
        if (isLegendaryItem(quiet(var2, "getItemStack"), var1)) {
            deny(var0, null);
        }
    }

    private static void onBlockInteract(Object var0, Object var1) {
        Object var2 = quiet(var0, "getAction");
        if (var2 != null && String.valueOf(var2).startsWith("RIGHT_CLICK")) {
            Object var3 = quiet(var0, "getClickedBlock");
            Object var4 = quiet(var3, "getType");
            if (var4 != null) {
                String var5 = String.valueOf(var4);
                boolean var6 = "SHELF".equals(var5) || var5.endsWith("_SHELF");
                if (DIRECT_STORAGE.contains(var5) || var6) {
                    Object var7 = quiet(var0, "getPlayer");
                    if (isLegendaryItem(quiet(var0, "getItem"), var1)) {
                        deny(var0, var7);
                    } else {
                        if (var6 && Boolean.TRUE.equals(quiet(quiet(var3, "getBlockData"), "isPowered"))) {
                            Object var8 = quiet(var7, "getInventory");

                            for (int var9 = 0; var9 < 9; var9++) {
                                if (isLegendaryItem(quiet(var8, "getItem", var9), var1)) {
                                    deny(var0, var7);
                                    return;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static void onEntityInteract(Object var0, Object var1) {
        Object var2 = quiet(var0, "getRightClicked");
        Object var3 = quiet(var2, "getType");
        if (var3 != null && ENTITY_STORAGE.contains(String.valueOf(var3))) {
            Object var4 = quiet(var0, "getPlayer");
            Object var5 = quiet(var4, "getInventory");
            Object var6 = quiet(var0, "getHand");
            Object var7 = "OFF_HAND".equals(String.valueOf(var6))
                ? quiet(var5, "getItemInOffHand")
                : quiet(var5, "getItemInMainHand");
            if (isLegendaryItem(var7, var1)) {
                deny(var0, var4);
            }
        }
    }

    private static void onArmorStand(Object var0, Object var1) {
        if (isLegendaryItem(quiet(var0, "getPlayerItem"), var1)) {
            deny(var0, quiet(var0, "getPlayer"));
        }
    }

    private static void onEntityPickup(Object var0, Object var1) {
        Object var2 = quiet(var0, "getEntity");
        if (var2 != null && !"PLAYER".equals(String.valueOf(quiet(var2, "getType")))) {
            if (isLegendaryItem(quiet(quiet(var0, "getItem"), "getItemStack"), var1)) {
                deny(var0, null);
            }
        }
    }

    private static boolean isBundle(Object var0) {
        Object var1 = quiet(var0, "getType");
        return var1 != null && ("BUNDLE".equals(String.valueOf(var1)) || String.valueOf(var1).endsWith("_BUNDLE"));
    }

    private static void deny(Object var0, Object var1) {
        quiet(var0, "setCancelled", true);
        if (var1 != null) {
            if (quiet(var1, "getUniqueId") instanceof UUID var3) {
                long var4 = System.currentTimeMillis();
                if (var4 - lastNotice.getOrDefault(var3, 0L) >= 1600L) {
                    lastNotice.put(var3, var4);
                    quiet(var1, "sendMessage", "§cLegendary weapons cannot be stored in containers or displays.");
                }
            }
        }
    }

    private static int number(Object var0, int var1) {
        return var0 instanceof Number ? ((Number)var0).intValue() : var1;
    }

    private static Object dataType(String var0) throws Exception {
        return Class.forName("org.bukkit.persistence.PersistentDataType").getField(var0).get(null);
    }

    private static Object key(String var0, String var1) throws Exception {
        return Class.forName("org.bukkit.NamespacedKey").getConstructor(String.class, String.class).newInstance(var0, var1);
    }

    private static Object quiet(Object var0, String var1, Object... var2) {
        try {
            return call(var0, var1, var2);
        } catch (Throwable var4) {
            return null;
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    private static void warn(Object var0, String var1, Throwable var2) {
        if (WARNED.add(var1)) {
            if (quiet(var0, "getLogger") instanceof Logger var4) {
                var4.warning("[Spree Legendary Storage] " + var1 + ": " + var2);
            }
        }
    }
}
