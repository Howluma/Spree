package dev.howluma.spreecore;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

final class Season27Netherite {
    static final String MOD = "spreecore:netherite_specialist_damage";
    static final String MARK = "spreecore:netherite_specialist_base";
    static final String BASE = "minecraft:base_attack_damage";
    static final String IAM = "io.papermc.paper.datacomponent.item.ItemAttributeModifiers";
    static final String DISPLAY = "io.papermc.paper.datacomponent.item.attribute.AttributeModifierDisplay";
    static final Set<String> TOOLS = Set.of("SWORD", "AXE", "PICKAXE", "SHOVEL", "HOE", "SPEAR");
    static final Set<UUID> busy = new HashSet<>();

    static Object call(Object var0, String var1, Object... var2) {
        return Season3.call(var0, var1, var2);
    }

    static Object constant(String var0, String var1) {
        return Season3.constant(var0, var1);
    }

    static boolean tool(String var0) {
        int var1 = var0.indexOf(95);
        return var1 >= 0 && TOOLS.contains(var0.substring(var1 + 1));
    }

    static boolean netherite(String var0) {
        return var0.startsWith("NETHERITE_") && tool(var0);
    }

    static boolean relevant(String var0) {
        return netherite(var0) || var0.startsWith("DIAMOND_") && tool(var0);
    }

    /** Netherite is unchanged by the unlock itself; Ancient Edge adds damage. */
    static boolean sharpened(Object var0) {
        return Season3.has(var0, "ancient_edge");
    }

    static boolean legendary(Object var0) {
        return Season3.maybe(call(Season3.plugin, "legendaries"), "type", var0) != null;
    }

    static List<?> entries(Object var0) {
        return var0 == null ? List.of() : (List)call(var0, "modifiers");
    }

    static Object mod(Object var0) {
        return call(var0, "modifier");
    }

    static String key(Object var0) {
        return String.valueOf(call(mod(var0), "getKey"));
    }

    static boolean own(Object var0) {
        String var1 = key(var0);
        return "spreecore:netherite_specialist_damage".equals(var1) || "spreecore:netherite_specialist_base".equals(var1);
    }

    static Object componentType() {
        return SeasonMechanics.dc("ATTRIBUTE_MODIFIERS");
    }

    static Object attribute() {
        return constant("org.bukkit.attribute.Attribute", "ATTACK_DAMAGE");
    }

    static Object group() {
        return constant("org.bukkit.inventory.EquipmentSlotGroup", "MAINHAND");
    }

    static Object op() {
        return constant("org.bukkit.attribute.AttributeModifier$Operation", "ADD_NUMBER");
    }

    static Object modifier(Object var0, double var1, Object var3, Object var4) {
        return Season3.newObj(
            "org.bukkit.attribute.AttributeModifier",
            new Class[]{
                Season3.type("org.bukkit.NamespacedKey"),
                double.class,
                Season3.type("org.bukkit.attribute.AttributeModifier$Operation"),
                Season3.type("org.bukkit.inventory.EquipmentSlotGroup")
            },
            var0,
            var1,
            var3,
            var4
        );
    }

    static Object namespaced(String var0) {
        String[] var1 = var0.split(":", 2);
        return Season3.newObj("org.bukkit.NamespacedKey", new Class[]{String.class, String.class}, var1[0], var1[1]);
    }

    static boolean base(Object var0) {
        return "minecraft:base_attack_damage".equals(key(var0))
            && Objects.equals(attribute(), call(var0, "attribute"))
            && Objects.equals(op(), call(mod(var0), "getOperation"))
            && Objects.equals(group(), call(var0, "getGroup"));
    }

    static void add(Object var0, Object var1, Object var2) {
        call(var0, "addModifier", call(var1, "attribute"), var2, call(var1, "getGroup"), call(var1, "display"));
    }

    static Object adjust(Object var0, double var1) {
        Object var3 = mod(var0);
        return modifier(
            call(var3, "getKey"),
            Season3.num(call(var3, "getAmount")) + var1,
            call(var3, "getOperation"),
            call(var0, "getGroup")
        );
    }

    static List<?> defaults(Object var0) {
        return entries(call(var0, "getDefaultData", componentType()));
    }

    static Object rebuild(Object var0, boolean var1) {
        return AbilityBalance.rebuildNetherite(var0, var1);
    }

    static void slot(Object var0, int var1, boolean var2) {
        Object var3 = call(var0, "getInventory");
        Object var4 = call(var3, "getItem", var1);
        Object var5 = rebuild(var4, var2);
        if (var4 != var5) {
            call(var3, "setItem", var1, var5);
        }
    }

    static void sync(Object var0) {
        if (Season3.player(var0) && !Season3.yes(call(var0, "isDead"))) {
            UUID var1 = Season3.uuid(var0);
            if (busy.add(var1)) {
                try {
                    boolean var2 = sharpened(var0);
                    Object var3 = call(var0, "getInventory");
                    Object[] var4 = (Object[])call(var3, "getContents");

                    for (int var5 = 0; var5 < var4.length; var5++) {
                        if (var4[var5] != null && relevant(Season3.material(var4[var5]))) {
                            Object var6 = rebuild(var4[var5], var2);
                            if (var6 != var4[var5]) {
                                call(var3, "setItem", var5, var6);
                            }
                        }
                    }
                } finally {
                    busy.remove(var1);
                }
            }
        }
    }

    static void safeSync(Object var0) {
        Season3.guard("netherite item attributes", () -> sync(var0));
    }

    static void heldTick(Object var0) {
        if (Season3.player(var0) && !Season3.yes(call(var0, "isDead"))) {
            Object var1 = Season3.held(var0);
            if (var1 != null && relevant(Season3.material(var1))) {
                Season3.guard(
                    "netherite held item",
                    () -> slot(var0, Season3.integer(call(call(var0, "getInventory"), "getHeldItemSlot")), sharpened(var0))
                );
            }
        }
    }

    static void clear(Object var0) {
        if (Season3.player(var0)) {
            Season3.guard("netherite cleanup", () -> stripInventory(call(var0, "getInventory")));
        }
    }

    static void stripInventory(Object var0) {
        if (var0 != null) {
            Object[] var1 = (Object[])call(var0, "getContents");

            for (int var2 = 0; var2 < var1.length; var2++) {
                Object var3 = rebuild(var1[var2], false);
                if (var3 != var1[var2]) {
                    call(var0, "setItem", var2, var3);
                }
            }
        }
    }

    static void stripContainer(Object var0) {
        if (var0 != null) {
            String var1 = String.valueOf(call(var0, "getType"));
            if (!Set.of("CRAFTING", "PLAYER", "CREATIVE").contains(var1)) {
                stripInventory(var0);
            }
        }
    }

    static void heldEvent(Object var0) {
        Object var1 = call(var0, "getPlayer");
        slot(var1, Season3.integer(call(var0, "getNewSlot")), sharpened(var1));
    }

    static void slotEvent(Object var0) {
        Object var1 = call(var0, "getPlayer");
        Object var2 = call(var0, "getNewItemStack");
        if (var2 != null && relevant(Season3.material(var2))) {
            Season3.next(() -> safeSync(var1));
        }
    }

    static void afterClick(Object var0) {
        Object var1 = call(var0, "getWhoClicked");
        Object var2 = call(call(var0, "getView"), "getTopInventory");
        Season3.next(() -> Season3.guard("netherite inventory transfer", () -> {
            stripContainer(var2);
            sync(var1);
        }));
    }

    static void open(Object var0) {
        stripContainer(call(call(var0, "getView"), "getTopInventory"));
    }

    static void drop(Object var0) {
        Object var1 = call(var0, "getItemDrop");
        Object var2 = call(var1, "getItemStack");
        Object var3 = rebuild(var2, false);
        if (var2 != var3) {
            call(var1, "setItemStack", var3);
        }
    }

    static void death(Object var0) {
        List var1 = (List)call(var0, "getDrops");

        for (int var2 = 0; var2 < var1.size(); var2++) {
            Object var3 = var1.get(var2);
            Object var4 = rebuild(var3, false);
            if (var3 != var4) {
                var1.set(var2, var4);
            }
        }
    }

    static void install() {
        Season3.reg("player.PlayerItemHeldEvent", "MONITOR", true, Season27Netherite::heldEvent);
        Season3.reg(
            "io.papermc.paper.event.player.PlayerInventorySlotChangeEvent", "MONITOR", false, Season27Netherite::slotEvent
        );
        Season3.reg("inventory.InventoryClickEvent", "MONITOR", true, Season27Netherite::afterClick);
        Season3.reg("inventory.InventoryDragEvent", "MONITOR", true, Season27Netherite::afterClick);
        Season3.reg("inventory.InventoryOpenEvent", "MONITOR", true, Season27Netherite::open);
        Season3.reg("player.PlayerDropItemEvent", "MONITOR", true, Season27Netherite::drop);
        Season3.reg("entity.PlayerDeathEvent", "MONITOR", true, Season27Netherite::death);
        Season3.reg("player.PlayerJoinEvent", "MONITOR", false, var0 -> {
            Object var1 = call(var0, "getPlayer");
            Season3.next(() -> safeSync(var1));
        });
        Season3.reg("player.PlayerRespawnEvent", "MONITOR", false, var0 -> {
            Object var1 = call(var0, "getPlayer");
            Season3.next(() -> safeSync(var1));
        });
    }
}
