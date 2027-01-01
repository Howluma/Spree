package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.SpreeGlowPalette;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Team;

public final class SpreeUi20 implements Listener {
    private static SpreeCorePlugin plugin;
    private static BukkitTask task;
    private static final Map<UUID, Integer> previousOrder = new HashMap<>();
    private static final Map<UUID, Boolean> previousGlow = new HashMap<>();
    private static final Set<UUID> migratedGlow = new HashSet<>();
    private static final Map<UUID, SpreeUi20.Hud> huds = new HashMap<>();
    private static final Map<UUID, SpreeUi20.Sense> senses = new HashMap<>();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final String[] NOTICE_KEYS = new String[]{
        "cold frenzy",
        "glacial rail",
        "icebreaker",
        "ricochet",
        "hailstorm",
        "dark attraction",
        "soulbound",
        "abyssal exchange",
        "unrestrained",
        "darkheart",
        "bloodstorm",
        "bloodlust",
        "relentless",
        "crimson thread",
        "threadstep",
        "static momentum",
        "thunderclap",
        "stormbrand",
        "tempest",
        "frostbite",
        "ice lock",
        "shatterpoint",
        "glacial rift",
        "frozen territory",
        "aquafier",
        "blood butcher",
        "blood's bane",
        "tundra tanto",
        "d.e.v.",
        "battle sense",
        "mace",
        "shield",
        "escape artist",
        "second wind",
        "iron will",
        "quick hands"
    };

    private SpreeUi20() {
    }

    public static void install(SpreeCorePlugin var0) {
        plugin = var0;
        Bukkit.getPluginManager().registerEvents(new SpreeUi20(), var0);
        task = Bukkit.getScheduler().runTaskTimer(var0, SpreeUi20::tick, 1L, 2L);
        var0.indicators().refreshOnline();
        StreakDisplay202.start(var0);
    }

    public static void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }

        for (SpreeUi20.Sense var1 : senses.values()) {
            var1.removeDisplay();
        }

        senses.clear();

        for (Player var4 : Bukkit.getOnlinePlayers()) {
            restoreOrder(var4);
            releaseGlow(var4);
            SpreeUi20.Hud var2 = huds.get(var4.getUniqueId());
            if (var2 != null && !var2.last.isEmpty()) {
                var4.sendActionBar(Component.empty());
            }
        }

        previousOrder.clear();
        previousGlow.clear();
        migratedGlow.clear();
        huds.clear();
        plugin = null;
        StreakDisplay202.stop();
    }

    public static int orderForStreak(int var0) {
        return (int)Math.max(1L, Math.min(2147483647L, var0 + 2L));
    }

    public static void order(SpreeCorePlugin var0, Player var1) {
        StreakDisplay202.order(var0, var1, previousOrder);
    }

    public static void restoreOrder(Player var0) {
        StreakDisplay202.forgetOrder(var0);
        Integer var1 = previousOrder.remove(var0.getUniqueId());
        if (var1 != null && var0.isOnline() && var0.getPlayerListOrder() != var1) {
            var0.setPlayerListOrder(var1);
        }
    }

    public static String normalizeColor(String var0, String var1) {
        if (var0 == null) {
            return var1;
        }

        String var2 = var0.strip().replace('§', '&').toLowerCase(Locale.ROOT);
        if (var2.matches("&[0-9a-f](?:&l)?")) {
            return var2.substring(0, 2) + "&l";
        }

        if (var2.matches("#[0-9a-f]{6}")) {
            return "<" + var2 + ">&l";
        }

        if (var2.matches("<#[0-9a-f]{6}>(?:&l)?")) {
            return var2.substring(0, 9) + "&l";
        }

        if (!var2.matches("&x(?:&[0-9a-f]){6}(?:&l)?")) {
            return var1;
        }

        StringBuilder var3 = new StringBuilder("<#");

        for (byte var4 = 3; var4 < 14; var4 += 2) {
            var3.append(var2.charAt(var4));
        }

        return var3 + ">&l";
    }

    public static String tierColor(SpreeCorePlugin var0, int var1) {
        if (var1 < 0) {
            return SpreeGlowPalette.color(StreakIndicators.color(var1), var1);
        }

        int var2 = Math.min(15, var1 / 3 * 3);
        return SpreeGlowPalette.color(
            normalizeColor(
                var0.getConfig().getString("display.streak-indicators.tier-colors." + var2), StreakIndicators.color(var1)
            ),
            var1
        );
    }

    private static Component component(String var0) {
        return LEGACY.deserialize(Text.c(var0));
    }

    public static void setTabName(Player var0, String var1) {
        Component var2 = component(var1);
        if (!Objects.equals(var0.playerListName(), var2)) {
            var0.playerListName(var2);
        }
    }

    public static void setSuffix(Team var0, String var1) {
        Component var2 = component(var1);
        if (!Objects.equals(var0.suffix(), var2)) {
            var0.suffix(var2);
        }
    }

    public static void glow(Object var0, Player var1, PotionEffectType var2, int var3, boolean var4) {
        StreakDisplay202.glow(plugin, var1, var4, previousGlow);
    }

    public static void releaseGlow(Player var0) {
        StreakDisplay202.release(var0, previousGlow);
    }

    public static double cartBonusPoints(int var0, int var1) {
        return Math.max(0, Math.min(var0, Math.max(0, var1))) / 2;
    }

    public static double cartCapMath(double var0, double var2, int var4, int var5, double var6, double var8) {
        return CombatBalance244.cartCapMath(var4, var5, var2, 0.5);
    }

    public static double cartCap(SpreeCorePlugin var0, Player var1) {
        int var10000 = var0.streaks().streak(var1);
        int var10001 = var0.streaks().progressionCap();
        CombatBalance244.cartBaseHearts(var0.getConfig());
        return CombatBalance244.cartCapMath(
            var10000,
            var10001,
            AbilityBalance.v("demolitionist.cap"),
            var0.getConfig().getDouble("combat.tnt-minecart.bonus-hearts-per-two-victim-spree", 0.5)
        );
    }

    public static void markSense(SpreeCorePlugin var0, Player var1, Player var2, long var3, int var5) {
        if (var5 > 0 && !var1.equals(var2)) {
            UUID var6 = var1.getUniqueId();
            UUID var7 = var2.getUniqueId();
            long var8 = var3 + var5 * 1000L;
            SpreeUi20.Sense var10 = senses.get(var6);
            if (var10 != null && var10.target.equals(var7)) {
                var10.expires = var8;
            } else {
                if (var10 != null) {
                    var10.removeDisplay();
                }

                senses.put(var6, new SpreeUi20.Sense(var7, var8));
            }
        }
    }

    private static void updateSenses(long var0) {
        Iterator var2 = senses.entrySet().iterator();

        while (var2.hasNext()) {
            Entry var3 = (Entry)var2.next();
            SpreeUi20.Sense var4 = (SpreeUi20.Sense)var3.getValue();
            Player var5 = Bukkit.getPlayer((UUID)var3.getKey());
            Player var6 = Bukkit.getPlayer(var4.target);
            if (var0 >= var4.expires
                || var5 == null
                || var6 == null
                || var5.isDead()
                || var6.isDead()
                || !plugin.progression().hasTalent(var5, "battle_sense")) {
                var4.removeDisplay();
                var2.remove();
            } else if (var5.getWorld() == var6.getWorld()
                && var5.canSee(var6)
                && !(var5.getLocation().distanceSquared(var6.getLocation()) > 2304.0)) {
                Location var7 = var6.getLocation().add(0.0, var6.getHeight() + 0.65, 0.0);
                FinalLegendaries1868.visibleName(var6);
                double var10001 = Math.round(var6.getHealth() * 10.0) / 10.0;
                String var8 = CombatExtensions.senseText(var6);
                if (var4.display != null && var4.display.isValid() && var4.display.getWorld() == var7.getWorld()) {
                    if (!var8.equals(var4.last)) {
                        var4.display.text(component(var8));
                        var4.last = var8;
                    }

                    if (var4.display.getLocation().distanceSquared(var7) > 1.0E-4) {
                        var4.display.teleport(var7);
                    }
                } else {
                    var4.removeDisplay();
                    var4.display = var7.getWorld().spawn(var7, TextDisplay.class, var1 -> {
                        var1.setVisibleByDefault(false);
                        var1.setPersistent(false);
                        var1.setGravity(false);
                        var1.setBillboard(Billboard.CENTER);
                        var1.setSeeThrough(false);
                        var1.setDefaultBackground(false);
                        var1.setShadowed(true);
                        var1.setViewRange(1.0F);
                        var1.setTeleportDuration(2);
                        var1.text(component(var8));
                    });
                    var4.last = var8;
                    var5.showEntity(plugin, var4.display);
                }
            } else {
                var4.removeDisplay();
            }
        }
    }

    private static void clearSense(UUID var0) {
        SpreeUi20.Sense var1 = senses.remove(var0);
        if (var1 != null) {
            var1.removeDisplay();
        }

        Iterator var2 = senses.entrySet().iterator();

        while (var2.hasNext()) {
            SpreeUi20.Sense var3 = (SpreeUi20.Sense)((Entry)var2.next()).getValue();
            if (var3.target.equals(var0)) {
                var3.removeDisplay();
                var2.remove();
            }
        }
    }

    public static void clearViewer(Player var0) {
        SpreeUi20.Sense var1 = senses.remove(var0.getUniqueId());
        if (var1 != null) {
            var1.removeDisplay();
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent var1) {
        Player var2 = var1.getPlayer();
        restoreOrder(var2);
        releaseGlow(var2);
        migratedGlow.remove(var2.getUniqueId());
        clearSense(var2.getUniqueId());
        huds.remove(var2.getUniqueId());
    }

    @EventHandler
    public void death(PlayerDeathEvent var1) {
        clearSense(var1.getEntity().getUniqueId());
        huds.remove(var1.getEntity().getUniqueId());
        releaseGlow(var1.getEntity());
    }

    @EventHandler
    public void world(PlayerChangedWorldEvent var1) {
        clearSense(var1.getPlayer().getUniqueId());
    }

    @EventHandler
    public void join(PlayerJoinEvent var1) {
        if (plugin != null) {
            plugin.indicators().refreshPlayer(var1.getPlayer());
        }
    }

    public static void route(Object var0, String var1) {
        if (var0 instanceof Player var2 && var1 != null && !var1.isBlank()) {
            if (plugin == null) {
                var2.sendActionBar(component(var1));
            } else if (!Bukkit.isPrimaryThread()) {
                SpreeCorePlugin var11 = plugin;
                if (var11 != null && var11.isEnabled()) {
                    Bukkit.getScheduler().runTask(var11, () -> route(var2, var1));
                }
            } else if (!HudPreference.hidden(plugin, var2)) {
                String var3 = ChatColor.stripColor(Text.c(var1)).strip().toLowerCase(Locale.ROOT);
                if (!var3.isBlank() && (!var3.contains("battle sense") || !var3.contains("health"))) {
                    SpreeUi20.Hud var4 = huds.computeIfAbsent(var2.getUniqueId(), var0x -> new SpreeUi20.Hud());
                    long var5 = System.currentTimeMillis();
                    int var7 = noticePriority(var3);
                    String var8 = noticeKey(var3) + (var7 < 50 ? "-state" : "-event");
                    SpreeUi20.Notice var9 = var4.notices.get(var8);
                    if (var9 != null) {
                        var9.update(var1, var7, var5);
                    } else {
                        var4.notices.put(var8, new SpreeUi20.Notice(var8, var1, var7, var5));
                    }

                    if (var4.notices.size() > 8) {
                        SpreeUi20.Notice var10 = Collections.min(
                            var4.notices.values(),
                            Comparator.<SpreeUi20.Notice>comparingInt(var0x -> var0x.priority)
                                .thenComparingLong(var0x -> var0x.updated)
                        );
                        var4.notices.remove(var10.key);
                    }
                }
            }
        }
    }

    /** Shows a message with a fixed priority instead of one guessed from its wording. */
    static void notice(Player player, String key, String text, int priority) {
        if (plugin != null && !HudPreference.hidden(plugin, player)) {
            long now = System.currentTimeMillis();
            huds.computeIfAbsent(player.getUniqueId(), ignored -> new SpreeUi20.Hud())
                .notices
                .compute(key, (ignored, old) -> {
                    if (old == null) {
                        return new SpreeUi20.Notice(key, text, priority, now);
                    }

                    old.update(text, priority, now);
                    return old;
                });
        }
    }

    /** Removes a message early, for example when the effect it warned about has ended. */
    static void dropNotice(Player player, String key) {
        SpreeUi20.Hud hud = huds.get(player.getUniqueId());
        if (hud != null) {
            hud.notices.remove(key);
        }
    }

    static String noticeKey(String var0) {
        for (String var4 : NOTICE_KEYS) {
            if (var0.contains(var4)) {
                return var4;
            }
        }

        if (var0.contains("new personal best")) {
            return "personal best";
        } else {
            return !var0.contains("killstreak") && !var0.contains("spree")
                ? var0.replaceAll("[0-9]+(?:\\.[0-9]+)?", "#")
                : "streak-event";
        }
    }

    static int noticePriority(String var0) {
        if (!var0.contains("marked")
            && !var0.contains("incoming")
            && !var0.contains("frozen")
            && !var0.contains("hit by")
            && !var0.contains("new personal best")
            && !var0.contains("killed")
            && !var0.contains("lost")
            && !var0.contains("unlocked")) {
            if (!var0.contains("cooldown")
                && !var0.contains("ready in")
                && !var0.contains("charging")
                && !var0.contains("combo")
                && !var0.contains("reloading")
                && !var0.contains("bloodlust")) {
                for (String var4 : NOTICE_KEYS) {
                    if (var0.contains(var4)) {
                        return 80;
                    }
                }

                return 60;
            } else {
                return 30;
            }
        } else {
            return 100;
        }
    }

    private static String base(Player var0) {
        PlayerDataStore.Profile var1 = plugin.streaks().get(var0);
        if (var1.hideHud) {
            return "";
        }

        String var2 = plugin.indicators().streakColor(var1.streak) + plugin.streaks().display(var1.streak);
        return plugin.events() != null && plugin.events().freezeActive()
            ? "&b&lSPREE FROZEN &7(" + plugin.events().freezeRemainingText() + ") &8| " + var2
            : "&9&lSPREE &8| " + var2;
    }

    private static String clip(String var0, int var1) {
        String var2 = Text.c(var0);
        StringBuilder var3 = new StringBuilder();
        int var4 = 0;
        int var5 = 0;

        while (var5 < var2.length()) {
            char var6 = var2.charAt(var5);
            if (var6 == 167 && var5 + 1 < var2.length()) {
                var3.append(var6).append(var2.charAt(var5 + 1));
                var5 += 2;
            } else {
                if (var4 == var1) {
                    var3.append('…');
                    break;
                }

                int var7 = var2.codePointAt(var5);
                var3.appendCodePoint(var7);
                var5 += Character.charCount(var7);
                var4++;
            }
        }

        return var3.toString();
    }

    public static void flushHud() {
        if (plugin != null) {
            long var0 = System.currentTimeMillis();
            long var2 = Math.min(
                1400L, Math.max(500L, plugin.getConfig().getLong("general.actionbar-interval-ticks", 40L) * 50L)
            );

            for (Player var5 : Bukkit.getOnlinePlayers()) {
                if (HudPreference.hidden(plugin, var5)) {
                    clearActionBar(var5);
                } else {
                    SpreeUi20.Hud var6 = huds.computeIfAbsent(var5.getUniqueId(), var0x -> new SpreeUi20.Hud());
                    var6.notices.values().removeIf(var2x -> var2x.expires <= var0);
                    SpreeUi20.Notice var7 = var6.notices
                        .values()
                        .stream()
                        .max(
                            Comparator.<SpreeUi20.Notice>comparingInt(var0x -> var0x.priority)
                                .thenComparingLong(var0x -> var0x.updated)
                        )
                        .orElse(null);
                    SpreeUi20.Notice var8 = var6.notices.get(var6.currentKey);
                    if (var8 != null && var7 != null && var8.priority >= var7.priority && var0 < var6.shownUntil) {
                        var7 = var8;
                    }

                    String var9 = var7 == null ? "" : var7.key;
                    if (!var9.equals(var6.currentKey)) {
                        var6.currentKey = var9;
                        var6.shownUntil = var0 + 1000L;
                    }

                    String var10 = base(var5);
                    String var12 = TalentStatus.strip(var5);
                    String var11 = var12.isEmpty() ? var10 : var10 + " &8| " + var12;
                    if (var7 != null) {
                        var11 = var10.isEmpty() ? clip(var7.text, 75) : var10 + " &8| &r" + clip(var7.text, 55);
                    }

                    if (!var11.equals(var6.last) || !var11.isEmpty() && var0 - var6.sentAt >= var2) {
                        var5.sendActionBar(component(var11));
                        var6.last = var11;
                        var6.sentAt = var0;
                    }
                }
            }
        }
    }

    private static void tick() {
        if (plugin != null) {
            updateSenses(System.currentTimeMillis());
            flushHud();
        }
    }

    private static void clearActionBar(Player var0) {
        SpreeUi20.Hud var1 = huds.remove(var0.getUniqueId());
        if (var1 != null && !var1.last.isEmpty()) {
            var0.sendActionBar(Component.empty());
        }
    }

    private static final class Hud {
        final Map<String, SpreeUi20.Notice> notices = new HashMap<>();
        String last = "";
        String currentKey = "";
        long sentAt;
        long shownUntil;
    }

    private static final class Notice {
        final String key;
        String text;
        int priority;
        long expires;
        long updated;

        Notice(String var1, String var2, int var3, long var4) {
            this.key = var1;
            this.update(var2, var3, var4);
        }

        void update(String var1, int var2, long var3) {
            this.text = var1;
            this.priority = var2;
            this.updated = var3;
            this.expires = var3 + (var2 >= 75 ? 2600 : (var2 >= 50 ? 2100 : 1300));
        }
    }

    private static final class Sense {
        final UUID target;
        long expires;
        TextDisplay display;
        String last = "";

        Sense(UUID var1, long var2) {
            this.target = var1;
            this.expires = var2;
        }

        void removeDisplay() {
            if (this.display != null) {
                this.display.remove();
                this.display = null;
            }

            this.last = "";
        }
    }
}
