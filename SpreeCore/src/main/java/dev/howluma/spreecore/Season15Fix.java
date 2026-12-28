package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class Season15Fix {
    private static final Map<UUID, Season15Fix.Pending> pending = new HashMap<>();
    private static final Map<Class<?>, Season15Fix.Timers> timers = new HashMap<>();

    private static Object call(Object var0, String var1, Object... var2) {
        return Season3.call(var0, var1, var2);
    }

    private static boolean active(Object var0, String var1) {
        return SeasonMechanics.combatPlayer(var0) && SeasonMechanics.valid(var0) && Season3.has(var0, var1);
    }

    private static Object inventory(Object var0) {
        return SeasonMechanics.inventory(var0);
    }

    private static Object item(Object var0, int var1) {
        return call(inventory(var0), "getItem", var1);
    }

    private static int slot(Object var0) {
        return Season3.integer(call(inventory(var0), "getHeldItemSlot"));
    }

    private static boolean empty(Object var0) {
        return var0 == null || Season3.material(var0).equals("AIR") || Season3.integer(call(var0, "getAmount")) <= 0;
    }

    /**
     * Matches a switched weapon by type, as the server's own recharge reset does. Other held-item listeners may edit the
     * item during the switch (Aftershock adds Wind Burst to the mace), so its full data cannot be compared.
     */
    private static boolean sameWeapon(Object var0, String var1, Object var2) {
        return weapon(var0, var2) && var1.equals(Season3.material(var2));
    }

    private static boolean weapon(Object var0, Object var1) {
        if (empty(var1)) {
            return false;
        } else {
            String var2 = Season3.material(var1);
            if (Season3.ordinary(var0, var1)) {
                return true;
            } else {
                return !var2.endsWith("_SPEAR") && !var2.equals("MACE") && !var2.equals("TRIDENT")
                    ? false
                    : Season3.maybe(call(Season3.plugin, "legendaries"), "type", var1) == null;
            }
        }
    }

    private static double clamp(double var0) {
        return Double.isFinite(var0) ? Math.max(0.0, Math.min(1.0, var0)) : 0.0;
    }

    private static double fraction(Object var0, Object var1) {
        Object var2 = call(var0, "getAttackCooldown");
        double var3 = clamp(Season3.num(var2));
        if (Season3.maybe(var1, "getItemSwapScale", 0.0F) instanceof Number var6) {
            var3 = Math.min(var3, clamp(var6.doubleValue()));
        }

        return var3;
    }

    static int chargeTicks(double var0, double var2) {
        if (Double.isFinite(var2) && !(var2 <= 0.0)) {
            double var4 = clamp(var0) * Math.min(var2, 2000.0);
            return var0 >= 1.0 ? (int)Math.ceil(var4) : (int)Math.floor(var4 + 1.0E-7);
        } else {
            return 0;
        }
    }

    private static Field field(Class<?> var0, String... var1) throws NoSuchFieldException {
        for (String var5 : var1) {
            try {
                Field var6 = SeasonMechanics.findField(var0, var5);
                if (var6.getType() == int.class) {
                    var6.setAccessible(true);
                    return var6;
                }
            } catch (NoSuchFieldException var7) {
            }
        }

        throw new NoSuchFieldException(Arrays.toString(var1));
    }

    private static Season15Fix.Timers timers(Object var0) throws ReflectiveOperationException {
        Class var1 = var0.getClass();
        Season15Fix.Timers var2 = timers.get(var1);
        if (var2 == null) {
            var2 = new Season15Fix.Timers(
                field(var1, "attackStrengthTicker", "ticksSinceLastAttack", "field_6273"),
                field(var1, "itemSwapTicker", "ticksSinceHandEquipping", "field_63291")
            );
            timers.put(var1, var2);
        }

        return var2;
    }

    static void swap(Object var0) {
        Object var1 = call(var0, "getPlayer");
        UUID var2 = Season3.uuid(var1);
        if (!Season3.yes(call(var0, "isCancelled")) && active(var1, "versatility")) {
            int var3 = Season3.integer(call(var0, "getPreviousSlot"));
            int var4 = Season3.integer(call(var0, "getNewSlot"));
            if (var3 != var4) {
                Object var5 = item(var1, var3);
                Object var6 = item(var1, var4);
                carry(var1, var3, var5, var4, var6);
            }
        } else {
            pending.remove(var2);
        }
    }

    /** Remembers the current recharge so that apply can restore it after the server resets it for the new weapon. */
    private static void carry(Object var0, int var1, Object var2, int var3, Object var4) {
        UUID var5 = Season3.uuid(var0);
        Season15Fix.Pending var6 = pending.remove(var5);
        if (weapon(var0, var2) && weapon(var0, var4)) {
            Object var7 = Season3.maybe(var0, "getHandle");
            if (var7 != null) {
                boolean var8 = var6 != null && var6.slot == var1 && sameWeapon(var0, var6.material, var2);
                pending.put(
                    var5,
                    new Season15Fix.Pending(
                        var0,
                        var3,
                        Season3.material(var4),
                        var8 ? var6.charge : fraction(var0, var7),
                        var8 ? var6.tick : SeasonMechanics.tick
                    )
                );
            }
        }
    }

    /** Handles the swap-hands key, which moves the off-hand weapon into the same held slot. */
    static void swapHands(Object var0) {
        Object var1 = call(var0, "getPlayer");
        if (active(var1, "versatility")) {
            int var2 = slot(var1);
            carry(var1, var2, item(var1, var2), var2, call(var0, "getMainHandItem"));
        } else {
            invalidate(var0);
        }
    }

    private static void apply(Season15Fix.Pending var0) {
        Object var1 = var0.p;
        if (active(var1, "versatility") && slot(var1) == var0.slot && sameWeapon(var1, var0.material, item(var1, var0.slot))) {
            Object var2 = Season3.maybe(var1, "getHandle");
            if (var2 != null) {
                try {
                    Season15Fix.Timers var3 = timers(var2);
                    double var5 = Season3.maybe(var2, "getCurrentItemAttackStrengthDelay") instanceof Number var7
                        ? var7.doubleValue()
                        : 20.0 / Season3.attribute(var1, "ATTACK_SPEED");
                    if (!Double.isFinite(var5) || var5 <= 0.0) {
                        return;
                    }

                    int var9 = chargeTicks(var0.charge, var5);
                    if (var0.charge < 1.0 && SeasonMechanics.tick > var0.tick) {
                        var9 = Math.min((int)Math.ceil(Math.min(var5, 2000.0)), var9 + 1);
                    }

                    var3.attack.setInt(var2, var9);
                    var3.swap.setInt(var2, var9);
                } catch (ReflectiveOperationException | RuntimeException var8) {
                    Season3.warn("Versatility native recharge", var8);
                }
            }
        }
    }

    static void tickEnd(Object var0) {
        if (!pending.isEmpty()) {
            ArrayList<Pending> var1 = new ArrayList<>(pending.values());
            pending.clear();

            for (Season15Fix.Pending var3 : var1) {
                apply(var3);
            }
        }
    }

    static void preAttack(Object var0) {
        Object var1 = call(var0, "getPlayer");
        Season15Fix.Pending var2 = pending.remove(Season3.uuid(var1));
        if (var2 != null && !Season3.yes(call(var0, "isCancelled"))) {
            apply(var2);
        }
    }

    static void invalidate(Object var0) {
        Object var1 = call(var0, "getPlayer");
        pending.remove(Season3.uuid(var1));
    }

    static void interact(Object var0) {
        if (Season3.str(call(var0, "getAction")).startsWith("RIGHT_CLICK")) {
            invalidate(var0);
        }
    }

    static void clear(Object var0) {
        if (Season3.player(var0)) {
            pending.remove(Season3.uuid(var0));
        }
    }

    static void install() {
        Season3.reg("com.destroystokyo.paper.event.server.ServerTickEndEvent", "MONITOR", false, Season15Fix::tickEnd);
        Season3.reg("io.papermc.paper.event.player.PrePlayerAttackEntityEvent", "LOWEST", false, Season15Fix::preAttack);
        Season3.reg(
            "com.destroystokyo.paper.event.player.PlayerAttackEntityCooldownResetEvent",
            "MONITOR",
            false,
            Season15Fix::invalidate
        );
        Season3.reg("player.PlayerInteractEvent", "MONITOR", true, Season15Fix::interact);
        Season3.reg("player.PlayerSwapHandItemsEvent", "MONITOR", true, Season15Fix::swapHands);
    }

    private record Pending(Object p, int slot, String material, double charge, int tick) {
    }

    private record Timers(Field attack, Field swap) {
    }
}
