package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.LegendaryVisualParity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

public final class LegendaryDropGlow1845 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.LegendaryDropGlow");
    private static final Map<UUID, LegendaryDropGlow1845.Tracked> TRACKED = new HashMap<>();
    private static final Map<String, String> COLORS = new LinkedHashMap<>();
    private static final Map<String, String> TEAM_NAMES = new HashMap<>();
    private static final Set<String> WARNED;
    private static Object plugin;
    private static Object manager;
    private static Object timer;
    private static Object listener;

    private LegendaryDropGlow1845() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.warning("[LegendaryGlow] " + var0 + ": " + var1);
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static Object bukkit(String var0) throws ReflectiveOperationException {
        return Class.forName("org.bukkit.Bukkit").getMethod(var0).invoke(null);
    }

    private static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    private static Object targetType(Object var0) {
        try {
            Object var1 = call(var0, "getItemStack");
            Object var2 = call(manager, "type", var1);
            if (var2 == null) {
                return null;
            }

            Field var3 = var2.getClass().getField("id");
            String var4 = String.valueOf(var3.get(var2)).replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
            if (COLORS.containsKey(var4)) {
                return var4;
            }
        } catch (Throwable var5) {
            warn("lookup", var5);
        }

        return null;
    }

    private static void track(Object var0) {
        try {
            if (var0 == null || !yes(call(var0, "isValid"))) {
                return;
            }

            Object var1 = targetType(var0);
            if (var1 == null) {
                return;
            }

            UUID var2 = (UUID)call(var0, "getUniqueId");
            TRACKED.put(var2, new LegendaryDropGlow1845.Tracked(var0, var2, String.valueOf(var1)));
            applyGlow(var0, true);
        } catch (Throwable var3) {
            warn("tracking dropped item", var3);
        }
    }

    private static void applyGlow(Object var0, boolean var1) {
        try {
            call(var0, "setGlowing", var1);
        } catch (Throwable var3) {
            warn("glowing", var3);
        }
    }

    private static Object boardTeam(Object var0, String var1) throws ReflectiveOperationException {
        String var2 = TEAM_NAMES.get(var1);
        Object var3 = call(var0, "getTeam", var2);
        if (var3 == null) {
            var3 = call(var0, "registerNewTeam", var2);
        }

        Class var4 = Class.forName("org.bukkit.ChatColor");
        Enum var5 = Enum.valueOf(var4.asSubclass(Enum.class), COLORS.get(var1));
        call(var3, "setColor", var5);
        return var3;
    }

    private static Collection<?> players() {
        try {
            return (Collection<?>)bukkit("getOnlinePlayers");
        } catch (Throwable var1) {
            warn("player list", var1);
            return List.of();
        }
    }

    private static void refresh() {
        try {
            Set var0 = Collections.newSetFromMap(new IdentityHashMap());

            try {
                var0.add(call(bukkit("getScoreboardManager"), "getMainScoreboard"));
            } catch (Throwable var10) {
                warn("main scoreboard", var10);
            }

            for (Object var2 : players()) {
                try {
                    Object var3 = call(var2, "getScoreboard");
                    if (var3 != null) {
                        var0.add(var3);
                    }
                } catch (Throwable var9) {
                    warn("viewer scoreboard", var9);
                }
            }

            for (LegendaryDropGlow1845.Tracked var13 : new ArrayList<>(TRACKED.values())) {
                if (!yes(call(var13.item, "isValid"))) {
                    untrack(var13);
                } else {
                    Object var14 = targetType(var13.item);
                    if (var14 == null) {
                        untrack(var13);
                    } else {
                        if (!var13.type.equals(var14)) {
                            removeEntryFromBoards(var0, var13);
                            var13.type = String.valueOf(var14);
                        }

                        applyGlow(var13.item, true);
                        String var4 = var13.id.toString();

                        for (Object var6 : var0) {
                            try {
                                Object var7 = boardTeam(var6, var13.type);
                                if (!yes(call(var7, "hasEntry", var4))) {
                                    call(var7, "addEntry", var4);
                                }
                            } catch (Throwable var8) {
                                warn("team color for " + var13.type, var8);
                            }
                        }
                    }
                }
            }
        } catch (Throwable var11) {
            warn("refresh", var11);
        }
    }

    private static void removeEntryFromBoards(Set<Object> var0, LegendaryDropGlow1845.Tracked var1) {
        String var2 = var1.id.toString();
        String var3 = TEAM_NAMES.get(var1.type);

        for (Object var5 : var0) {
            try {
                Object var6 = call(var5, "getTeam", var3);
                if (var6 != null && yes(call(var6, "hasEntry", var2))) {
                    call(var6, "removeEntry", var2);
                }
            } catch (Throwable var7) {
                warn("remove team membership", var7);
            }
        }
    }

    private static void untrack(LegendaryDropGlow1845.Tracked var0) {
        TRACKED.remove(var0.id);

        try {
            Set var1 = Collections.newSetFromMap(new IdentityHashMap());

            try {
                var1.add(call(bukkit("getScoreboardManager"), "getMainScoreboard"));
            } catch (Throwable var6) {
            }

            for (Object var3 : players()) {
                try {
                    var1.add(call(var3, "getScoreboard"));
                } catch (Throwable var5) {
                }
            }

            removeEntryFromBoards(var1, var0);
        } catch (Throwable var7) {
            warn("untrack", var7);
        }
    }

    private static void scanNearby() {
        try {
            Class var0 = Class.forName("org.bukkit.entity.Item");

            for (Object var2 : players()) {
                for (Object var5 : (Collection)call(var2, "getNearbyEntities", 24.0, 12.0, 24.0)) {
                    if (var0.isInstance(var5)) {
                        track(var5);
                    }
                }
            }
        } catch (Throwable var6) {
            warn("scan near viewers", var6);
        }
    }

    private static void scanExisting() {
        try {
            Class var0 = Class.forName("org.bukkit.entity.Item");

            for (Object var3 : (Collection)bukkit("getWorlds")) {
                for (Object var6 : (Collection)call(var3, "getEntities")) {
                    if (var0.isInstance(var6)) {
                        track(var6);
                    }
                }
            }
        } catch (Throwable var7) {
            warn("startup scan", var7);
        }
    }

    private static void registerEvent(String var0, boolean var1) {
        try {
            Class var2 = Class.forName(var0);
            Class var3 = Class.forName("org.bukkit.event.Listener");
            Class var4 = Class.forName("org.bukkit.plugin.EventExecutor");
            Class var5 = Class.forName("org.bukkit.event.EventPriority");
            Class var6 = Class.forName("org.bukkit.event.Event");
            Class var7 = Class.forName("org.bukkit.plugin.Plugin");
            if (listener == null) {
                listener = Proxy.newProxyInstance(var3.getClassLoader(), new Class[]{var3}, (var0x, var1x, var2x) -> {
                    if (var1x.getName().equals("toString")) {
                        return "SpreeCore/LegendaryGlow";
                    } else if (var1x.getName().equals("hashCode")) {
                        return System.identityHashCode(var0x);
                    } else {
                        return var1x.getName().equals("equals") ? var0x == var2x[0] : null;
                    }
                });
            }

            Object var8 = Proxy.newProxyInstance(var4.getClassLoader(), new Class[]{var4}, (var1x, var2x, var3x) -> {
                if (var2x.getName().equals("execute") && var3x != null && var3x.length >= 2) {
                    try {
                        Object var4x = call(var3x[1], var1 ? "getItemDrop" : "getEntity");
                        track(var4x);
                    } catch (Throwable var5x) {
                        warn("spawn handler", var5x);
                    }
                }

                return null;
            });
            Enum var9 = Enum.valueOf(var5.asSubclass(Enum.class), "MONITOR");
            Object var10 = bukkit("getPluginManager");
            Class var11 = Class.forName("org.bukkit.plugin.PluginManager");
            Method var12 = var11.getMethod("registerEvent", Class.class, var3, var5, var4, var7);
            var12.invoke(var10, var2, listener, var9, var8, plugin);
        } catch (Throwable var13) {
            warn("register " + var0, var13);
        }
    }

    public static void start(Object var0) {
        try {
            if (timer != null) {
                stop();
            }

            plugin = var0;
            manager = call(var0, "legendaries");
            registerEvent("org.bukkit.event.entity.ItemSpawnEvent", false);
            registerEvent("org.bukkit.event.player.PlayerDropItemEvent", true);
            scanExisting();
            refresh();
            Object var1 = bukkit("getScheduler");
            timer = call(var1, "runTaskTimer", var0, (Runnable) LegendaryDropGlow1845::tick, 20L, 20L);
            LOG.info("Colored dropped-legendary glow active (7 unique name-frame hues)");
        } catch (Throwable var2) {
            warn("start", var2);
        }
    }

    public static void tick() {
        try {
            if (TRACKED.size() < 1000) {
                scanNearby();
                refresh();
            } else {
                warn("more than 1000 tracked ground items", new IllegalStateException("scan paused"));
                refresh();
            }
        } catch (Throwable var1) {
            warn("tick", var1);
        }
    }

    public static void stop() {
        try {
            if (timer != null) {
                call(timer, "cancel");
            }
        } catch (Throwable var4) {
            warn("cancel task", var4);
        }

        timer = null;

        for (LegendaryDropGlow1845.Tracked var1 : new ArrayList<>(TRACKED.values())) {
            try {
                if (yes(call(var1.item, "isValid"))) {
                    applyGlow(var1.item, false);
                }

                untrack(var1);
            } catch (Throwable var3) {
                warn("cleanup", var3);
            }
        }

        TRACKED.clear();
        listener = null;
        plugin = null;
        manager = null;
    }

    static {
        COLORS.put("tundra", "AQUA");
        COLORS.put("butcherer", "RED");
        COLORS.put("stormbreaker", "GOLD");
        COLORS.put("aquafier", "DARK_AQUA");
        COLORS.put("darkheart", "DARK_BLUE");
        COLORS.put("hailstorm", "BLUE");
        COLORS.put("bloodsbane", "DARK_PURPLE");

        for (String var1 : COLORS.keySet()) {
            TEAM_NAMES.put(var1, "scgl_" + var1.substring(0, Math.min(var1.length(), 9)));
        }

        WARNED = new HashSet<>();
        LegendaryVisualParity.extendDropGlowColors(COLORS, TEAM_NAMES);
    }

    private static final class Tracked {
        final Object item;
        final UUID id;
        String type;

        Tracked(Object var1, UUID var2, String var3) {
            this.item = var1;
            this.id = var2;
            this.type = var3;
        }
    }
}
