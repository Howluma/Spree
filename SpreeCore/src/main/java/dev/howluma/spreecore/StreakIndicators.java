package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.SpreeGlowPalette;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public final class StreakIndicators implements Listener {
    private static final String TEAM_PREFIX = "spc_";
    static final String ICON_COLOR = "&9";
    private final SpreeCorePlugin plugin;
    private final Set<Scoreboard> touched = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<UUID, String> previousTabNames = new HashMap<>();
    private final Map<UUID, Integer> shownStreaks = new HashMap<>();

    StreakIndicators(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    static String color(int var0) {
        return SpreeGlowPalette.color(null, var0);
    }

    public String streakColor(int var1) {
        return SpreeUi20.tierColor(this.plugin, var1);
    }

    static String tabLabel(String name, int streak, String symbol, String fracturedSymbol) {
        return tabLabel(name, streak, symbol, fracturedSymbol, color(streak));
    }

    static String tabLabel(String name, int streak, String symbol, String fracturedSymbol, String numberColor) {
        return "&f" + name + " &8| &9" + symbol + " " + numberColor + (streak < 0 ? fracturedSymbol : Integer.toString(streak));
    }

    static String nametagSuffix(int streak, String symbol, String fracturedSymbol) {
        return nametagSuffix(streak, symbol, fracturedSymbol, color(streak));
    }

    static String nametagSuffix(int streak, String symbol, String fracturedSymbol, String numberColor) {
        return " &9" + symbol + " " + numberColor + (streak < 0 ? fracturedSymbol : Integer.toString(streak));
    }

    private String safeSymbol(String key, String fallback) {
        String raw = this.plugin.getConfig().getString(key, fallback);
        if (raw != null && !raw.isBlank()) {
            String plain = ChatColor.stripColor(Text.c(raw.replace('&', ' ')));
            return plain.length() > 5 ? plain.substring(0, 5) : plain;
        } else {
            return fallback;
        }
    }

    private String symbol() {
        return this.safeSymbol("display.streak-indicators.symbol", "⚔");
    }

    private String recoverySymbol() {
        return this.safeSymbol("display.streak-indicators.fractured-symbol", "✕");
    }

    private String recentDeathMark(Player player) {
        return RecentDeath.active(
                this.plugin.data().get(player), RecentDeath.minutes(this.plugin.getConfig()), System.currentTimeMillis()
            )
            ? " &c" + this.safeSymbol(RecentDeath.SYMBOL_PATH, RecentDeath.SYMBOL)
            : "";
    }

    private boolean tabEnabled() {
        return this.plugin.getConfig().getBoolean("display.streak-indicators.tab-enabled", true);
    }

    private boolean tagEnabled() {
        return this.plugin.getConfig().getBoolean("display.streak-indicators.nametag-enabled", true);
    }

    private boolean freezeTabWhileInvisible() {
        return this.plugin.getConfig().getBoolean("display.streak-indicators.freeze-tab-while-invisible", true);
    }

    static boolean mayPublishTab(boolean hasInvisibilityEffect, boolean freezeWhileInvisible) {
        return !freezeWhileInvisible || !hasInvisibilityEffect;
    }

    private boolean glowMilestone(int var1) {
        return false;
    }

    static ChatColor glowColor(String decoratedColor) {
        if (decoratedColor == null) {
            return ChatColor.WHITE;
        }

        if (decoratedColor.length() >= 2 && decoratedColor.charAt(0) == '&') {
            ChatColor named = ChatColor.getByChar(decoratedColor.charAt(1));
            if (named != null && named.isColor()) {
                return named;
            }
        }

        if (decoratedColor.startsWith("<#") && decoratedColor.length() >= 9) {
            try {
                int rgb = Integer.parseInt(decoratedColor.substring(2, 8), 16);
                ChatColor[] palette = new ChatColor[]{
                    ChatColor.BLACK,
                    ChatColor.DARK_BLUE,
                    ChatColor.DARK_GREEN,
                    ChatColor.DARK_AQUA,
                    ChatColor.DARK_RED,
                    ChatColor.DARK_PURPLE,
                    ChatColor.GOLD,
                    ChatColor.GRAY,
                    ChatColor.DARK_GRAY,
                    ChatColor.BLUE,
                    ChatColor.GREEN,
                    ChatColor.AQUA,
                    ChatColor.RED,
                    ChatColor.LIGHT_PURPLE,
                    ChatColor.YELLOW,
                    ChatColor.WHITE
                };
                int[] colors = new int[]{
                    0,
                    170,
                    43520,
                    43690,
                    11141120,
                    11141290,
                    16755200,
                    11184810,
                    5592405,
                    5592575,
                    5635925,
                    5636095,
                    16733525,
                    16733695,
                    16777045,
                    16777215
                };
                ChatColor best = ChatColor.WHITE;
                long bestDistance = Long.MAX_VALUE;

                for (int i = 0; i < colors.length; i++) {
                    int other = colors[i];
                    long dr = (rgb >> 16 & 0xFF) - (other >> 16 & 0xFF);
                    long dg = (rgb >> 8 & 0xFF) - (other >> 8 & 0xFF);
                    long db = (rgb & 0xFF) - (other & 0xFF);
                    long distance = dr * dr + dg * dg + db * db;
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = palette[i];
                    }
                }

                return best;
            } catch (NumberFormatException var17) {
            }
        }

        return ChatColor.WHITE;
    }

    public void refreshPlayer(Player player) {
        SpreeUi20.order(this.plugin, player);
        if (!player.isOnline()) {
            StreakDisplay202.syncGlow(this.plugin, player);
        } else {
            if (this.tabEnabled()) {
                this.previousTabNames.putIfAbsent(player.getUniqueId(), player.getPlayerListName());
                // Invisibility only holds back a changed Spree. The mark of a recent death always comes and goes on time.
                if (mayPublishTab(
                    SpreeUpdate220.invisibleForTab(player, PotionEffectType.INVISIBILITY), this.freezeTabWhileInvisible()
                )) {
                    this.shownStreaks.put(player.getUniqueId(), this.plugin.streaks().streak(player));
                }

                int streak = this.shownStreaks.computeIfAbsent(player.getUniqueId(), id -> this.plugin.streaks().streak(player));
                String display = Text.c(
                    tabLabel(player.getName(), streak, this.symbol(), this.recoverySymbol(), this.streakColor(streak))
                        + this.recentDeathMark(player)
                );
                if (!display.equals(player.getPlayerListName())) {
                    SpreeUi20.setTabName(player, display);
                }
            } else {
                this.restoreTab(player);
            }

            if (!(this.tagEnabled() | this.tabEnabled()) && !this.glowMilestone(this.plugin.streaks().streak(player))) {
                this.clearTags(player.getName());
            } else {
                for (Scoreboard scoreboard : this.visibleScoreboards()) {
                    this.updateTag(scoreboard, player);
                }
            }

            StreakDisplay202.syncGlow(this.plugin, player);
        }
    }

    public void refreshOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.refreshPlayer(player);
        }
    }

    private Collection<Scoreboard> visibleScoreboards() {
        return StreakDisplay202.visibleScoreboards();
    }

    private String teamId(UUID uuid) {
        return "spc_" + uuid.toString().replace("-", "").substring(0, 12);
    }

    private void updateTag(Scoreboard var1, Player var2) {
        StreakDisplay202.team(
            this,
            this.plugin,
            var1,
            var2,
            this.touched,
            this.symbol(),
            this.recoverySymbol(),
            this.tagEnabled(),
            this.tabEnabled()
        );
    }

    private void clearTags(String entry) {
        for (Scoreboard board : List.copyOf(this.touched)) {
            Team current = board.getEntryTeam(entry);
            if (current != null && current.getName().startsWith("spc_")) {
                current.removeEntry(entry);
                if (current.getEntries().isEmpty()) {
                    current.unregister();
                }
            }
        }
    }

    private void removeAllTags() {
        for (Scoreboard board : List.copyOf(this.touched)) {
            for (Team team : List.copyOf(board.getTeams())) {
                if (team.getName().startsWith("spc_")) {
                    team.unregister();
                }
            }
        }

        this.touched.clear();
    }

    private void restoreTab(Player player) {
        SpreeUi20.restoreOrder(player);
        this.shownStreaks.remove(player.getUniqueId());
        String original = this.previousTabNames.remove(player.getUniqueId());
        if (original != null && player.isOnline()) {
            player.setPlayerListName(original);
        }
    }

    public void shutdown() {
        this.removeAllTags();

        for (Player player : Bukkit.getOnlinePlayers()) {
            this.restoreTab(player);
        }

        this.previousTabNames.clear();
        this.shownStreaks.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void invisibilityChanged(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player && event.getModifiedType() == PotionEffectType.INVISIBILITY) {
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (player.isOnline()) {
                    this.refreshPlayer(player);
                }
            });
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this.plugin, this::refreshOnline, 5L);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        this.clearTags(event.getPlayer().getName());
        this.previousTabNames.remove(event.getPlayer().getUniqueId());
        this.shownStreaks.remove(event.getPlayer().getUniqueId());
    }
}
