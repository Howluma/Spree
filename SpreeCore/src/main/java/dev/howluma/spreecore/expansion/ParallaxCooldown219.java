package dev.howluma.spreecore.expansion;

import dev.howluma.spreecore.LegendaryRework242;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ParallaxCooldown219 {
    private static final String SHOT = "parallax_shot";
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = new HashSet<>();
    private static Object group;
    private static Object relicKey;
    private static Object stringType;
    private static final ThreadLocal<Boolean> APPLYING = ThreadLocal.withInitial(() -> false);

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    private static Object key(String var0) throws Exception {
        return Class.forName("org.bukkit.NamespacedKey")
            .getConstructor(String.class, String.class)
            .newInstance("spreecore", var0);
    }

    private static Object group() throws Exception {
        if (group == null) {
            group = key("parallax_shot");
        }

        return group;
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.log(Level.WARNING, "[Parallax] " + var0, var1);
        }
    }

    private static boolean prepare0(Object var0) throws Exception {
        return LegendaryRework242.clearBowCooldown(var0);
    }

    public static void prepare(Object var0) {
        try {
            prepare0(var0);
        } catch (Throwable var2) {
            warn("Could not prepare bow cooldown metadata", var2);
        }
    }

    private static void inventory(Object var0) throws Exception {
        Object var1 = call(var0, "getInventory");
        Object[] var2 = (Object[])call(var1, "getStorageContents");

        for (int var3 = 0; var3 < var2.length; var3++) {
            if (prepare0(var2[var3])) {
                call(var1, "setItem", var3, var2[var3]);
            }
        }

        Object var5 = call(var1, "getItemInOffHand");
        if (prepare0(var5)) {
            call(var1, "setItemInOffHand", var5);
        }

        Object var4 = call(var0, "getItemOnCursor");
        if (prepare0(var4)) {
            call(var0, "setItemOnCursor", var4);
        }
    }

    private static long deadline(Map<UUID, Map<String, Long>> var0, Object var1) throws Exception {
        UUID var2 = (UUID)call(var1, "getUniqueId");
        return var0.getOrDefault(var2, Map.of()).getOrDefault("parallax_shot", 0L);
    }

    public static int ticks(long var0, long var2) {
        return (int)Math.max(0L, Math.min(2147483647L, (var0 - var2 + 49L) / 50L));
    }

    private static void set(Object var0, int var1) throws Exception {
        APPLYING.set(true);

        try {
            call(var0, "setCooldown", group(), var1);
        } finally {
            APPLYING.remove();
        }
    }

    private static void sync(Map<UUID, Map<String, Long>> var0, Object var1, boolean var2) throws Exception {
    }

    public static void tick(Map<UUID, Map<String, Long>> var0, Object var1) {
        try {
            inventory(var1);
        } catch (Throwable var4) {
            warn("Could not normalize existing bow", var4);
        }

        try {
            sync(var0, var1, false);
        } catch (Throwable var3) {
            warn("Could not synchronize inventory cooldown", var3);
        }
    }

    public static void changed(Map<UUID, Map<String, Long>> var0, Object var1, String var2) {
        if ("parallax_shot".equals(var2)) {
            try {
                inventory(var1);
            } catch (Throwable var5) {
                warn("Could not normalize fired bow", var5);
            }

            try {
                sync(var0, var1, true);
            } catch (Throwable var4) {
                warn("Could not apply firing cooldown", var4);
            }
        }
    }

    public static void event(Map<UUID, Map<String, Long>> var0, Object var1) {
        try {
            String var2 = var1.getClass().getSimpleName();
            if (!var2.equals("PlayerItemGroupCooldownEvent") && !var2.equals("PlayerItemCooldownEvent")) {
                if (var2.equals("PlayerJoinEvent") || var2.equals("PlayerItemHeldEvent")) {
                    tick(var0, call(var1, "getPlayer"));
                }
            } else {
                if (APPLYING.get() || !Objects.equals(group(), call(var1, "getCooldownGroup"))) {
                    return;
                }

                Object var3 = call(var1, "getPlayer");
                int var4 = ticks(deadline(var0, var3), System.currentTimeMillis());
                if (var4 == 0) {
                    call(var1, "setCancelled", true);
                } else {
                    call(var1, "setCooldown", var4);
                }
            }
        } catch (Throwable var5) {
            warn("Could not handle cooldown event", var5);
        }
    }
}
