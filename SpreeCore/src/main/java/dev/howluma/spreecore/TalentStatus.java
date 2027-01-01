package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

/**
 * Shows players when their Talents are ready and which negative ability effects are on them.
 * Cooldowns are read from the saved timers rather than counted here, so resets and rejoining are always reflected.
 */
public final class TalentStatus implements Listener {
    static final int PERIOD = 4;
    private static final int MAX_BARS = 3;
    private static final int MAX_NAMED = 3;
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final Map<UUID, Map<String, Long>> running = new HashMap<>();
    private static final Map<UUID, String> strips = new HashMap<>();
    private static final Map<UUID, Map<String, Effect>> effects = new HashMap<>();
    private static final Map<UUID, Integer> shieldsDown = new HashMap<>();
    private static SpreeCorePlugin plugin;
    private static BukkitTask task;

    private TalentStatus() {
    }

    static void install(SpreeCorePlugin owner) {
        plugin = owner;
        Bukkit.getPluginManager().registerEvents(new TalentStatus(), owner);
        task = Bukkit.getScheduler().runTaskTimer(owner, TalentStatus::tick, PERIOD, PERIOD);
    }

    static void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            hideAll(player);
        }

        running.clear();
        strips.clear();
        effects.clear();
        shieldsDown.clear();
        plugin = null;
    }

    private static boolean setting(String key) {
        return plugin != null
            && plugin.getConfig().getBoolean("talents.feedback.enabled", true)
            && plugin.getConfig().getBoolean("talents.feedback." + key, true);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        hideAll(event.getPlayer());
        running.remove(id);
        strips.remove(id);
        effects.remove(id);
        shieldsDown.remove(id);
    }

    // ---- Cooldowns ----

    /** Time the cooldown of an ability ends. Aftershock and Escape Artist use the older profile timers. */
    static long until(Player player, String id) {
        return switch (id) {
            case "aftershock", "mace_wielder" -> plugin.data().get(player).talentCooldowns.getOrDefault("mace_smash", 0L);
            case "escape_artist" -> plugin.data().get(player).talentCooldowns.getOrDefault(id, 0L);
            default -> Season3.state(player).cooldowns.getOrDefault(id, 0L);
        };
    }

    static String label(String id) {
        return id.equals("mace_wielder") ? "Mace Slam" : SeasonProgress.OPTIONS.get(id).name();
    }

    /** Status line for the build menu, or an empty string for upgrades without a Talent cooldown. */
    static String menuLine(Object viewer, String id) {
        SeasonProgress.Option option = SeasonProgress.OPTIONS.get(id);
        if (plugin == null || option == null || !option.kind().equals("T") || !(viewer instanceof Player player)) {
            return "";
        }

        long left = TalentFeedback.secondsLeft(until(player, id), System.currentTimeMillis());
        return left == 0L ? "§a✔ Ready" : "§c⌛ On cooldown: §f" + TalentFeedback.format(left);
    }

    /** Action bar text: running cooldowns first, soonest first, then the Talents that are ready. */
    static String strip(Map<String, Long> secondsLeft) {
        List<Map.Entry<String, Long>> waiting = secondsLeft.entrySet()
            .stream()
            .filter(entry -> entry.getValue() > 0L)
            .sorted(Comparator.comparingLong(Map.Entry::getValue))
            .toList();
        List<String> ready = secondsLeft.entrySet().stream().filter(e -> e.getValue() <= 0L).map(Map.Entry::getKey).toList();
        List<String> parts = new ArrayList<>();

        for (int i = 0; i < Math.min(MAX_NAMED, waiting.size()); i++) {
            parts.add("&7" + waiting.get(i).getKey() + " &c" + TalentFeedback.format(waiting.get(i).getValue()));
        }

        if (waiting.size() > MAX_NAMED) {
            parts.add("&7+" + (waiting.size() - MAX_NAMED) + " more");
        }

        if (secondsLeft.size() <= MAX_NAMED) {
            ready.forEach(name -> parts.add("&a✔ " + name));
        } else if (!ready.isEmpty()) {
            parts.add("&a✔ " + ready.size() + " ready");
        }

        return String.join(" &8| ", parts);
    }

    static String strip(Player player) {
        return strips.getOrDefault(player.getUniqueId(), "");
    }

    private static void cooldowns(Player player, long now) {
        UUID uuid = player.getUniqueId();
        Map<String, Long> timers = running.computeIfAbsent(uuid, ignored -> new HashMap<>());
        Map<String, Long> shown = new LinkedHashMap<>();
        List<String> tracked = new ArrayList<>();
        var active = Season3.state(player).active(Season3.levelOf(player));

        for (String id : active) {
            boolean talent = SeasonProgress.OPTIONS.get(id).kind().equals("T");
            if (talent || id.equals("mace_wielder") && !active.contains("aftershock")) {
                tracked.add(id);
                long until = until(player, id);
                if (talent) {
                    shown.put(label(id), TalentFeedback.secondsLeft(until, now));
                }

                if (until > now) {
                    timers.put(id, until);
                } else if (timers.remove(id) != null && setting("ready-notifications")) {
                    plugin.talentFeedback().ready(player, label(id));
                }
            }
        }

        timers.keySet().retainAll(tracked);
        strips.put(uuid, setting("cooldown-display") ? strip(shown) : "");
    }

    // ---- Negative effects ----

    /** Shows a draining bar until the time runs out or {@code active} turns false. */
    private static void begin(
        Player victim, String key, String title, String source, String ended, BossBar.Color color, int ticks, BooleanSupplier active
    ) {
        if (setting("negative-effects") && ticks > 0) {
            int now = Bukkit.getCurrentTick();
            Map<String, Effect> current = effects.computeIfAbsent(victim.getUniqueId(), ignored -> new LinkedHashMap<>());
            Effect previous = current.get(key);
            if (previous != null && previous.end > now + ticks) {
                return;
            }

            if (previous != null) {
                victim.hideBossBar(previous.bar);
            }

            BossBar bar = BossBar.bossBar(LEGACY.deserialize(""), 1.0F, color, BossBar.Overlay.PROGRESS);
            current.put(key, new Effect("&c&l☠ " + title + " &8| &7" + source, ended, bar, now, now + ticks, active));
            warn(victim, noticeKey(key), "&c&l☠ " + title + " &8| &7" + source);
        }
    }

    private static String noticeKey(String key) {
        return "negative-effect:" + key;
    }

    private static void warn(Player victim, String noticeKey, String text) {
        if (setting("actionbar")) {
            SpreeUi20.notice(victim, noticeKey, text, 100);
        }

        if (setting("sounds")) {
            victim.playSound(victim.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.9F, 0.6F);
        }
    }

    /** One-off harm with nothing to count down. */
    static void struck(Object target, String title, String detail) {
        if (target instanceof Player victim && setting("negative-effects")) {
            warn(victim, noticeKey(title), "&c&l⚠ " + title + " &8| &7" + detail);
        }
    }

    static void bleeding(Object attacker, Object target, int ticks, BooleanSupplier active) {
        if (attacker instanceof Player source && target instanceof Player victim) {
            begin(
                victim, "bleed:" + source.getUniqueId(), "BLEEDING", "Laceration", "Bleeding stopped", BossBar.Color.RED, ticks,
                () -> active.getAsBoolean() && SeasonMechanics.valid(source) && SeasonMechanics.enemy(source, victim)
            );
        }
    }

    static void bleedTick(Object attacker, Object target) {
        try (OwnParticles.Scope own = OwnParticles.by(attacker)) {
            if (target instanceof Player victim && setting("negative-effects")) {
                if (setting("particles")) {
                    OwnParticles.spawn(victim.getWorld(), Particle.DAMAGE_INDICATOR, victim.getLocation().add(0.0, 1.0, 0.0), 6, 0.25, 0.35, 0.25, 0.02);
                }

                if (setting("sounds")) {
                    victim.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, 0.8F, 0.8F);
                }
            }
        }
    }

    private static int left(Player player, PotionEffectType type, int limit) {
        PotionEffect effect = player.getPotionEffect(type);
        return effect == null ? 0 : effect.isInfinite() ? limit : Math.min(limit, effect.getDuration());
    }

    static void concussed(Object target, int ticks) {
        if (target instanceof Player victim) {
            // Read what the player really has.
            int real = Math.max(left(victim, PotionEffectType.SLOWNESS, ticks), left(victim, PotionEffectType.WEAKNESS, ticks));
            begin(
                victim, "concussed", "CONCUSSED", "Slowed and weakened", "Concussion wore off", BossBar.Color.PURPLE, real,
                () -> victim.hasPotionEffect(PotionEffectType.SLOWNESS) || victim.hasPotionEffect(PotionEffectType.WEAKNESS)
            );
        }
    }

    static void shieldDown(Object target, String talent) {
        if (target instanceof Player victim) {
            shieldsDown.put(victim.getUniqueId(), Bukkit.getCurrentTick() + victim.getCooldown(Material.SHIELD));
            begin(
                victim, "shield", "SHIELD DISABLED", talent, "Shield ready", BossBar.Color.YELLOW,
                victim.getCooldown(Material.SHIELD), () -> victim.getCooldown(Material.SHIELD) > 0
            );
        }
    }

    /** Ends a shield disable caused by a Talent. An ordinary axe disable is left alone. */
    static void restoreShield(Object target) {
        if (target instanceof Player victim) {
            Integer until = shieldsDown.remove(victim.getUniqueId());
            if (until != null && until > Bukkit.getCurrentTick()) {
                victim.setCooldown(Material.SHIELD, 0);
            }
        }
    }

    /** Tells the attacker what a Talent gave them when nothing on screen shows it. */
    static void gained(Object target, String key, String text) {
        if (target instanceof Player player && setting("actionbar")) {
            SpreeUi20.notice(player, "gained:" + key, "&a✔ " + text, 60);
        }
    }

    static void applesWeakened(Object target, int ticks) {
        if (target instanceof Player victim) {
            begin(
                victim, "apples", "GOLDEN APPLES WEAKENED", "Interruption", "Golden apples are back to full strength", BossBar.Color.WHITE, ticks,
                () -> GoldenAppleWeakness.active(victim.getUniqueId())
            );
        }
    }

    static void crippled(Player victim, int ticks, BooleanSupplier active) {
        begin(victim, "crippled", "CRIPPLED", "Shield Bash slowed you", "You can move freely again", BossBar.Color.BLUE, ticks, active);
    }

    private static void hideAll(Player player) {
        effects.getOrDefault(player.getUniqueId(), Map.of()).values().forEach(effect -> effect.hide(player));
    }

    private static void effects(Player player, int now) {
        Map<String, Effect> current = effects.get(player.getUniqueId());
        if (current != null) {
            int shown = 0;
            Iterator<Map.Entry<String, Effect>> iterator = current.entrySet().iterator();

            while (iterator.hasNext()) {
                Map.Entry<String, Effect> entry = iterator.next();
                Effect effect = entry.getValue();
                if (now >= effect.end || !effect.active.getAsBoolean()) {
                    iterator.remove();
                    effect.hide(player);
                    SpreeUi20.dropNotice(player, noticeKey(entry.getKey()));
                    boolean another = current.values().stream().anyMatch(other -> other.ended.equals(effect.ended));
                    if (!another && setting("actionbar")) {
                        SpreeUi20.notice(player, "negative-effect-end", "&a✔ " + effect.ended, 70);
                    }
                } else if (shown < MAX_BARS) {
                    shown++;
                    effect.show(player, now);
                }
            }

            if (current.isEmpty()) {
                effects.remove(player.getUniqueId());
            }
        }
    }

    private static void tick() {
        long now = System.currentTimeMillis();
        int tick = Bukkit.getCurrentTick();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isDead()) {
                // Keep the timers: a bleed can still be running after an instant respawn.
                hideAll(player);
            } else {
                Season3.guard("talent cooldown status", () -> cooldowns(player, now));
                Season3.guard("negative effect status", () -> effects(player, tick));
            }
        }
    }

    static float progress(int start, int end, int now) {
        return end <= start ? 0.0F : Math.max(0.0F, Math.min(1.0F, (float)(end - now) / (end - start)));
    }

    private static final class Effect {
        final String text;
        final String ended;
        final BossBar bar;
        final int start;
        final int end;
        final BooleanSupplier active;
        boolean visible;
        int seconds = -1;

        Effect(String text, String ended, BossBar bar, int start, int end, BooleanSupplier active) {
            this.text = text;
            this.ended = ended;
            this.bar = bar;
            this.start = start;
            this.end = end;
            this.active = active;
        }

        void show(Player player, int now) {
            int left = (this.end - now + 19) / 20;
            if (left != this.seconds) {
                this.seconds = left;
                this.bar.name(LEGACY.deserialize(Text.c(this.text + " &8| &f" + left + "s")));
            }

            this.bar.progress(progress(this.start, this.end, now));
            if (!this.visible) {
                player.showBossBar(this.bar);
                this.visible = true;
            }
        }

        void hide(Player player) {
            if (this.visible) {
                player.hideBossBar(this.bar);
                this.visible = false;
            }
        }
    }
}
