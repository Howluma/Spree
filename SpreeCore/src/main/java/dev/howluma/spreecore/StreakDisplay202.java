package dev.howluma.spreecore;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;

public final class StreakDisplay202 {
    private static final Map<UUID, Integer> PUBLISHED = new HashMap<>();
    private static final Set<UUID> warnedForeign = new HashSet<>();
    private static final String PREFIX = "spc_";
    private static BukkitTask refreshTask;
    private static Collection<Scoreboard> batchBoards;
    private static final Map<UUID, Long> lastError = new HashMap<>();
    private static boolean batch;
    private static Method handleMethod;
    private static Method tagMethod;
    private static boolean reflectionTried;
    private static final Map<UUID, StreakDisplay202.Appearance> appearances = new HashMap<>();

    private StreakDisplay202() {
    }

    public static void order(SpreeCorePlugin var0, Player var1, Map<UUID, Integer> var2) {
        if (var1.isOnline()) {
            UUID var3 = var1.getUniqueId();
            if (!var0.getConfig().getBoolean("display.streak-indicators.tab-enabled", true)) {
                PUBLISHED.remove(var3);
                Integer var7 = (Integer)var2.remove(var3);
                if (var7 != null && var1.getPlayerListOrder() != var7) {
                    var1.setPlayerListOrder(var7);
                }
            } else {
                var2.putIfAbsent(var3, var1.getPlayerListOrder());
                int var4 = SpreeUi20.orderForStreak(var0.streaks().streak(var1));
                boolean var5 = var0.getConfig().getBoolean("display.streak-indicators.freeze-tab-while-invisible", true)
                    && SpreeUpdate220.invisibleForTab(var1, PotionEffectType.INVISIBILITY);
                if (var5) {
                    var4 = PUBLISHED.getOrDefault(var3, var4);
                }

                Integer var6 = PUBLISHED.put(var3, var4);
                if (var6 == null || var6 != var4 || var1.getPlayerListOrder() != var4) {
                    var1.setPlayerListOrder(var4);
                }
            }
        }
    }

    public static void forgetOrder(Player var0) {
        PUBLISHED.remove(var0.getUniqueId());
        warnedForeign.remove(var0.getUniqueId());
        lastError.remove(var0.getUniqueId());
    }

    public static String rankPrefix(int var0) {
        String var1 = Integer.toHexString(Integer.MAX_VALUE - Math.max(0, var0));
        return "spc_" + "00000000".substring(var1.length()) + var1;
    }

    private static StreakDisplay202.Appearance appearance(
        StreakIndicators var0, SpreeCorePlugin var1, Player var2, String var3, String var4, boolean var5
    ) {
        int var6 = var1.streaks().streak(var2);
        String var7 = var0.streakColor(var6);
        ChatColor var8 = MilestoneEffects.unlocked(var6, var1.getConfig().getInt("internal.disabled-glow-level", 999))
            ? StreakIndicators.glowColor(var7)
            : ChatColor.WHITE;
        String var9 = var5 ? Text.c(StreakIndicators.nametagSuffix(var6, var3, var4, var7)) : "";
        return new StreakDisplay202.Appearance(var8, var9);
    }

    public static void team(
        StreakIndicators var0,
        SpreeCorePlugin var1,
        Scoreboard var2,
        Player var3,
        Set<Scoreboard> var4,
        String var5,
        String var6,
        boolean var7,
        boolean var8
    ) {
        String var9 = var3.getName();
        Team var10 = var2.getEntryTeam(var9);
        StreakDisplay202.Appearance var11 = batch
            ? appearances.computeIfAbsent(var3.getUniqueId(), var6x -> appearance(var0, var1, var3, var5, var6, var7))
            : appearance(var0, var1, var3, var5, var6, var7);
        if (var10 != null && !var10.getName().startsWith("spc_")) {
            if (var11.color() != ChatColor.WHITE && var10.getColor() != var11.color() && warnedForeign.add(var3.getUniqueId())) {
                var1.getLogger()
                    .warning(
                        "Spree display: "
                            + var9
                            + " belongs to external scoreboard team '"
                            + var10.getName()
                            + "'; its outline may use that team's color."
                    );
            }
        } else {
            Team var12 = null;
            if (var10 != null && var10.getEntries().size() == 1 && var10.hasEntry(var9)) {
                var12 = var10;
            }

            if (var12 == null) {
                String var13 = var3.getUniqueId().toString().replace("-", "");
                String var14 = "spc_" + var13.substring(0, 8);
                int var15 = (int)var3.getUniqueId().getLeastSignificantBits() & 65535;

                for (int var16 = 0; var16 < 65536; var16++) {
                    String var17 = Integer.toHexString(var15 + var16 & 65535);
                    String var18 = var14 + "0000".substring(var17.length()) + var17;
                    Team var19 = var2.getTeam(var18);
                    if (var19 == null) {
                        var12 = var2.registerNewTeam(var18);
                        break;
                    }

                    if (var19.getEntries().isEmpty() || var19.getEntries().size() == 1 && var19.hasEntry(var9)) {
                        var12 = var19;
                        break;
                    }
                }
            }

            if (var12 != null) {
                var4.add(var2);
                if (var12.getColor() != var11.color()) {
                    var12.setColor(var11.color());
                }

                SpreeUi20.setSuffix(var12, var11.suffix());
                if (!var12.hasEntry(var9)) {
                    var12.addEntry(var9);
                }

                if (var10 != null && !var10.getName().equals(var12.getName()) && var10.getEntries().isEmpty()) {
                    var10.unregister();
                }
            }
        }
    }

    static boolean persistentGlow(Player var0) {
        try {
            if (!reflectionTried) {
                reflectionTried = true;
                handleMethod = var0.getClass().getMethod("getHandle");
                Object var1 = handleMethod.invoke(var0);
                tagMethod = var1.getClass().getMethod("hasGlowingTag");
            }

            if (handleMethod != null && tagMethod != null) {
                return (Boolean)tagMethod.invoke(handleMethod.invoke(var0));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError var2) {
            handleMethod = null;
            tagMethod = null;
        }

        return var0.isGlowing() && !var0.hasPotionEffect(PotionEffectType.GLOWING);
    }

    public static void glow(SpreeCorePlugin var0, Player var1, boolean var2, Map<UUID, Boolean> var3) {
        release(var1, var3);
        Season3.clearLegacyGlow(var1);
    }

    public static void release(Player var0, Map<UUID, Boolean> var1) {
        Boolean var2 = (Boolean)var1.remove(var0.getUniqueId());
        if (var2 != null) {
            var0.setGlowing(var2);
        }
    }

    public static void syncGlow(SpreeCorePlugin var0, Player var1) {
        Season3.clearLegacyGlow(var1);
    }

    public static Collection<Scoreboard> visibleScoreboards() {
        if (batch && batchBoards != null) {
            return batchBoards;
        }

        Set var0 = Collections.newSetFromMap(new IdentityHashMap());
        ScoreboardManager var1 = Bukkit.getScoreboardManager();
        if (var1 != null) {
            var0.add(var1.getMainScoreboard());
        }

        for (Player var3 : Bukkit.getOnlinePlayers()) {
            var0.add(var3.getScoreboard());
        }

        if (batch) {
            batchBoards = var0;
        }

        return var0;
    }

    public static void start(SpreeCorePlugin var0) {
        if (refreshTask != null) {
            refreshTask.cancel();
        }

        refreshTask = Bukkit.getScheduler().runTaskTimer(var0, () -> tick(var0), 1L, 10L);
    }

    public static void stop() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }

        PUBLISHED.clear();
        warnedForeign.clear();
        lastError.clear();
        appearances.clear();
        batchBoards = null;
        batch = false;
    }

    public static void tick(SpreeCorePlugin var0) {
        if (var0 != null && var0.indicators() != null) {
            batch = true;
            batchBoards = null;
            appearances.clear();

            try {
                for (Player var2 : Bukkit.getOnlinePlayers()) {
                    try {
                        var0.indicators().refreshPlayer(var2);
                    } catch (RuntimeException | LinkageError var11) {
                        long var4 = System.currentTimeMillis();
                        long var6 = lastError.getOrDefault(var2.getUniqueId(), 0L);
                        if (var4 - var6 >= 30000L) {
                            lastError.put(var2.getUniqueId(), var4);
                            var0.getLogger().log(Level.WARNING, "Spree display refresh failed for " + var2.getName(), var11);
                        }
                    }
                }
            } finally {
                batch = false;
                batchBoards = null;
                appearances.clear();
            }
        }
    }

    private record Appearance(ChatColor color, String suffix) {
    }
}
