package dev.howluma.spreecore.expansion;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

public final class InventoryAudit {
    private static final String PREFIX = "[InventoryAudit] ";
    private static final int MAX_TICKS = 2400;
    private static final int MAX_LINES = 500;
    private static final Map<UUID, InventoryAudit.Session> sessions = new HashMap<>();
    private static final IdentityHashMap<Object, String> eventStates = new IdentityHashMap<>();
    private static Object plugin;
    private static Object listener;
    private static Object task;
    private static Logger logger;
    private static int tick;
    private static final List<String> TYPES = List.of(
        "org.bukkit.event.inventory.InventoryClickEvent",
        "org.bukkit.event.inventory.InventoryCreativeEvent",
        "org.bukkit.event.inventory.InventoryDragEvent",
        "org.bukkit.event.inventory.InventoryOpenEvent",
        "org.bukkit.event.inventory.InventoryCloseEvent",
        "io.papermc.paper.event.player.PlayerInventorySlotChangeEvent",
        "org.bukkit.event.player.PlayerGameModeChangeEvent"
    );

    private InventoryAudit() {
    }

    private static Object get(Object var0, String var1, Object... var2) {
        if (var0 == null) {
            return null;
        }

        try {
            return PublicBukkitMethods.call(var0, var1, var2);
        } catch (Exception var4) {
            return null;
        }
    }

    private static Object stat(Class<?> var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.staticCall(var0, var1, var2);
    }

    private static Object player(Object var0) {
        Object var1 = get(var0, "getWhoClicked");
        if (var1 == null) {
            var1 = get(var0, "getPlayer");
        }

        return var1;
    }

    private static String describe(Object var0) {
        if (var0 == null) {
            return "-";
        }

        Object var1 = get(var0, "getType");
        Object var2 = get(var0, "getAmount");
        return var1 != null
                && !Boolean.TRUE.equals(get(var1, "isAir"))
                && !(var2 instanceof Number var3 && var3.intValue() <= 0)
            ? var1 + "x" + var2 + "#" + Integer.toHexString(var0.hashCode())
            : "-";
    }

    private static String view(Object var0) {
        return String.valueOf(get(get(get(var0, "getOpenInventory"), "getTopInventory"), "getType"));
    }

    private static String[] snapshot(Object var0) {
        Object var1 = get(var0, "getInventory");
        if (!(get(var1, "getContents") instanceof Object[] var3)) {
            return null;
        } else {
            String[] var4 = new String[var3.length + 1];

            for (int var5 = 0; var5 < var3.length; var5++) {
                var4[var5] = describe(var3[var5]);
            }

            var4[var3.length] = describe(get(var0, "getItemOnCursor"));
            return var4;
        }
    }

    private static String slot(int var0, int var1) {
        return var0 == var1 - 1 ? "cursor" : Integer.toString(var0);
    }

    private static String diff(String[] var0, String[] var1) {
        if (var0 != null && var1 != null && var0.length == var1.length) {
            ArrayList var2 = new ArrayList();

            for (int var3 = 0; var3 < var0.length; var3++) {
                if (!Objects.equals(var0[var3], var1[var3])) {
                    var2.add(slot(var3, var0.length) + ":" + var0[var3] + " -> " + var1[var3]);
                }
            }

            return String.join(", ", var2);
        } else {
            return "snapshot shape changed";
        }
    }

    private static String full(String[] var0) {
        if (var0 == null) {
            return "unavailable";
        }

        ArrayList var1 = new ArrayList();

        for (int var2 = 0; var2 < var0.length; var2++) {
            if (!"-".equals(var0[var2])) {
                var1.add(slot(var2, var0.length) + ":" + var0[var2]);
            }
        }

        return var1.isEmpty() ? "empty" : String.join(", ", var1);
    }

    private static void log(InventoryAudit.Session var0, String var1) {
        if (logger != null) {
            if (var0.lines++ < 500) {
                logger.info("[InventoryAudit] tick=" + tick + " player=" + var0.id + " " + var1);
            } else if (var0.lines == 501) {
                logger.warning("[InventoryAudit] Output cap reached; stop and restart the audit for another short test.");
            }
        }
    }

    private static String state(Object var0) {
        Object var1 = get(var0, "getView");
        Object var2 = get(var1, "getTopInventory");
        return "view="
            + get(var2, "getType")
            + " raw="
            + get(var0, "getRawSlot")
            + " action="
            + get(var0, "getAction")
            + " click="
            + get(var0, "getClick")
            + " cursor="
            + describe(get(var0, "getCursor"))
            + " current="
            + describe(get(var0, "getCurrentItem"))
            + " cancelled="
            + get(var0, "isCancelled")
            + " result="
            + get(var0, "getResult");
    }

    public static void install(Object var0) throws Exception {
        plugin = var0;
        logger = (Logger)get(var0, "getLogger");
        Class var1 = Class.forName("org.bukkit.Bukkit");
        Class var2 = Class.forName("org.bukkit.event.Listener");
        Class var3 = Class.forName("org.bukkit.plugin.EventExecutor");
        Class var4 = Class.forName("org.bukkit.event.EventPriority");
        listener = Proxy.newProxyInstance(
            var2.getClassLoader(),
            new Class[]{var2},
            (proxy, method, args) -> switch (method.getName()) {
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                case "toString" -> "SpreeInventoryAudit";
                default -> null;
            }
        );
        Object var5 = stat(var1, "getPluginManager");
        Set var6 = Collections.newSetFromMap(new IdentityHashMap());

        for (String var8 : TYPES) {
            try {
                Class var9 = Class.forName(var8);
                Object var10 = stat(var9, "getHandlerList");
                if (var6.add(var10)) {
                    for (String var13 : var8.endsWith("SlotChangeEvent")
                        ? List.of("MONITOR")
                        : List.of("LOWEST", "LOW", "NORMAL", "HIGH", "HIGHEST", "MONITOR")) {
                        Object var14 = Proxy.newProxyInstance(
                            var3.getClassLoader(), new Class[]{var3}, (var1x, var2x, var3x) -> {
                                if ("execute".equals(var2x.getName()) && var3x != null && var3x.length == 2) {
                                    observe(var3x[1], var13);
                                }

                                return null;
                            }
                        );
                        PublicBukkitMethods.call(
                            var5,
                            "registerEvent",
                            var9,
                            listener,
                            Enum.valueOf(var4.asSubclass(Enum.class), var13),
                            var14,
                            var0,
                            false
                        );
                    }
                }
            } catch (Throwable var15) {
                logger.warning("[InventoryAudit] Registration failed for " + var8 + ": " + var15);
            }
        }

        Object var16 = stat(var1, "getScheduler");
        task = PublicBukkitMethods.call(var16, "runTaskTimer", var0, (Runnable) InventoryAudit::pulse, 1L, 1L);
        logger.info(
            "[InventoryAudit] Diagnostic ready: "
                + var6.size()
                + " distinct handler lists; passive server-side sampling enabled on request."
        );
    }

    private static void observe(Object var0, String var1) {
        if (!sessions.isEmpty()) {
            try {
                Object var2 = player(var0);
                if (!(get(var2, "getUniqueId") instanceof UUID var4)) {
                    return;
                }

                InventoryAudit.Session var5 = sessions.get(var4);
                if (var5 == null) {
                    return;
                }

                String var6 = var0.getClass().getSimpleName();
                if (var6.endsWith("SlotChangeEvent")) {
                    var5.events++;
                    log(
                        var5,
                        var6
                            + " slot="
                            + get(var0, "getSlot")
                            + " old="
                            + describe(get(var0, "getOldItemStack"))
                            + " new="
                            + describe(get(var0, "getNewItemStack"))
                    );
                    return;
                }

                String var7 = state(var0);
                String var8 = eventStates.get(var0);
                if ("LOWEST".equals(var1) || var8 == null) {
                    var5.events++;
                    log(var5, var6 + " " + var1 + " mode=" + get(var2, "getGameMode") + " " + var7);
                } else if (!Objects.equals(var8, var7) || "MONITOR".equals(var1)) {
                    log(var5, var6 + " " + var1 + " " + var7);
                }

                if ("MONITOR".equals(var1)) {
                    eventStates.remove(var0);
                } else {
                    eventStates.put(var0, var7);
                }
            } catch (Throwable var9) {
                if (logger != null) {
                    logger.warning("[InventoryAudit] Observation failed: " + var9);
                }
            }
        }
    }

    private static void pulse() {
        tick++;
        if (!sessions.isEmpty()) {
            try {
                Class var0 = Class.forName("org.bukkit.Bukkit");

                for (InventoryAudit.Session var2 : new ArrayList<>(sessions.values())) {
                    Object var3 = stat(var0, "getPlayer", var2.id);
                    if (var3 != null && Boolean.TRUE.equals(get(var3, "isOnline")) && tick - var2.start < 2400) {
                        var2.samples++;
                        String var4 = String.valueOf(get(var3, "getGameMode"));
                        String var5 = view(var3);
                        String[] var6 = snapshot(var3);
                        if (!Objects.equals(var4, var2.mode) || !Objects.equals(var5, var2.view)) {
                            log(var2, "CONTEXT mode=" + var4 + " view=" + var5);
                            var2.mode = var4;
                            var2.view = var5;
                        }

                        if (var6 == null) {
                            if (var2.samples == 1 || var2.samples % 100 == 0) {
                                log(var2, "SNAPSHOT FAILED");
                            }
                        } else {
                            if (var2.last != null && !Arrays.equals(var2.last, var6)) {
                                var2.changes++;
                                log(var2, "SERVER CHANGE " + diff(var2.last, var6));
                            }

                            var2.last = var6;
                        }
                    } else {
                        finish(var2, "expired/offline");
                    }
                }

                if (!eventStates.isEmpty()) {
                    eventStates.clear();
                }
            } catch (Throwable var7) {
                if (logger != null) {
                    logger.warning("[InventoryAudit] Snapshot failed: " + var7);
                }
            }
        }
    }

    private static void finish(InventoryAudit.Session var0, String var1) {
        log(var0, "END " + var1 + " samples=" + var0.samples + " events=" + var0.events + " serverChanges=" + var0.changes);
        if (logger != null) {
            logger.info("[InventoryAudit] FINAL " + var0.id + " " + full(var0.last));
        }

        sessions.remove(var0.id);
        if (sessions.isEmpty()) {
            eventStates.clear();
        }
    }

    public static boolean command(Object var0, Object var1, String[] var2) {
        if (!Boolean.TRUE.equals(get(var1, "hasPermission", "spree.admin"))) {
            get(var1, "sendMessage", "Admin only.");
            return true;
        }

        if (get(var1, "getUniqueId") instanceof UUID var4) {
            String var5 = var2.length > 1 ? var2[1].toLowerCase(Locale.ROOT) : "status";
            if ("on".equals(var5)) {
                InventoryAudit.Session var6 = sessions.get(var4);
                if (var6 != null) {
                    finish(var6, "restarted");
                }

                InventoryAudit.Session var7 = new InventoryAudit.Session(var4, tick);
                sessions.put(var4, var7);
                var7.last = snapshot(var1);
                var7.mode = String.valueOf(get(var1, "getGameMode"));
                var7.view = view(var1);
                log(
                    var7,
                    "START name="
                        + get(var1, "getName")
                        + " mode="
                        + var7.mode
                        + " view="
                        + var7.view
                        + " contents="
                        + full(var7.last)
                );
                get(
                    var1,
                    "sendMessage",
                    "Inventory audit on (2-minute maximum). Move one test item, then /legendary inventoryaudit off."
                );
            } else if ("off".equals(var5)) {
                InventoryAudit.Session var8 = sessions.get(var4);
                if (var8 != null) {
                    String[] var11 = snapshot(var1);
                    if (var11 != null && !Arrays.equals(var8.last, var11)) {
                        var8.changes++;
                        log(var8, "FINAL CHANGE " + diff(var8.last, var11));
                        var8.last = var11;
                    }

                    finish(var8, "manual stop");
                }

                get(
                    var1,
                    "sendMessage",
                    "Inventory audit off. See console [InventoryAudit] START / SERVER CHANGE / END / FINAL."
                );
            } else if ("mark".equals(var5)) {
                InventoryAudit.Session var9 = sessions.get(var4);
                if (var9 != null) {
                    log(var9, "MARK contents=" + full(snapshot(var1)));
                    get(var1, "sendMessage", "Server inventory snapshot recorded.");
                } else {
                    get(var1, "sendMessage", "Enable the audit first.");
                }
            } else {
                InventoryAudit.Session var10 = sessions.get(var4);
                get(
                    var1,
                    "sendMessage",
                    var10 == null
                        ? "Inventory audit OFF. Use on|off|mark."
                        : "Inventory audit ON: samples="
                            + var10.samples
                            + ", events="
                            + var10.events
                            + ", changes="
                            + var10.changes
                );
            }

            return true;
        } else {
            get(var1, "sendMessage", "Run as the affected player.");
            return true;
        }
    }

    public static void shutdown() {
        sessions.clear();
        eventStates.clear();
        get(task, "cancel");
        task = null;
        listener = null;
        plugin = null;
        logger = null;
    }

    private static final class Session {
        final UUID id;
        final int start;
        int samples;
        int events;
        int changes;
        int lines;
        String[] last;
        String mode;
        String view;

        Session(UUID var1, int var2) {
            this.id = var1;
            this.start = var2;
        }
    }
}
