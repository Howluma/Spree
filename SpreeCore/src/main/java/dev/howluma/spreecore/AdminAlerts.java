package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.potion.PotionEffectType;

/** Chat messages only for admins: several players on one victim, and who made a kill while invisible. */
final class AdminAlerts implements Listener {
    static final String PERMISSION = "spree.alerts";
    private static final String PATH = "admin-alerts.";
    private static AdminAlerts active;
    private final SpreeCorePlugin plugin;
    private final TeamFights fights = new TeamFights();
    private final Set<UUID> waiting = new HashSet<>();
    private final Map<UUID, Alert> sent = new HashMap<>();

    /** One fight that admins know about. It stays known until its attackers stop hitting the victim for a while. */
    private static final class Alert {
        private final Set<UUID> attackers = new HashSet<>();
        private long lastHit;
    }

    private AdminAlerts(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    static void install(SpreeCorePlugin plugin) {
        active = new AdminAlerts(plugin);
        Bukkit.getPluginManager().registerEvents(active, plugin);
    }

    private static boolean practice() {
        return Bukkit.getPluginManager().isPluginEnabled("SpreePractice");
    }

    private boolean on(String name) {
        return this.plugin.getConfig().getBoolean(PATH + name) && !practice();
    }

    private long millis(String name, long minimum) {
        return Math.max(minimum, this.plugin.getConfig().getLong(PATH + name)) * 1000L;
    }

    private int minHits() {
        return Math.max(1, this.plugin.getConfig().getInt(PATH + "teaming-min-hits"));
    }

    /** Health and absorption lost. 0 when a shield took the hit. */
    @SuppressWarnings("deprecation")
    private static double damage(EntityDamageEvent event) {
        double absorbed = event.isApplicable(DamageModifier.ABSORPTION) ? event.getDamage(DamageModifier.ABSORPTION) : 0.0;
        return Math.max(0.0, event.getFinalDamage() - absorbed);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void damaged(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player victim && this.on("teaming")) {
            Player attacker = this.plugin.combat().creditedPlayer(event);
            if (attacker != null && !attacker.equals(victim)) {
                long now = System.currentTimeMillis();
                long window = this.millis("teaming-window-seconds", 1L);
                long confirm = this.millis("teaming-confirm-seconds", 0L);
                double damage = damage(event);
                this.fights.hit(attacker.getUniqueId(), victim.getUniqueId(), damage, now, window, 2L * window + confirm + 1000L);
                if (damage > 0.0) {
                    this.check(victim, attacker.getUniqueId(), now, window, confirm);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void died(PlayerDeathEvent event) {
        this.fights.died(event.getEntity().getUniqueId(), System.currentTimeMillis());
    }

    private void check(Player victim, UUID attacker, long now, long window, long confirm) {
        UUID id = victim.getUniqueId();
        Alert known = this.sent.get(id);
        if (known != null && known.attackers.contains(attacker) && now - known.lastHit < this.millis("teaming-repeat-seconds", 0L)) {
            known.lastHit = now;
            return;
        }

        if (this.waiting.contains(id)) {
            return;
        }

        long since = this.fights.since(id, now, window);
        if (!this.fights.teaming(id, since, now, window, this.minHits()).isEmpty()) {
            // A teamfight often starts with two players on one. Give the others time to join before anyone is told.
            this.waiting.add(id);
            String name = victim.getName();
            Location place = victim.getLocation();
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                this.waiting.remove(id);
                this.confirm(id, name, place, since, window);
            }, Math.max(1L, confirm / 50L));
        }
    }

    private void confirm(UUID victim, String name, Location place, long since, long window) {
        long now = System.currentTimeMillis();
        Map<UUID, Integer> attackers = this.on("teaming")
            ? this.fights.teaming(victim, since, now, window, this.minHits())
            : Map.of();
        if (!attackers.isEmpty()) {
            long repeat = this.millis("teaming-repeat-seconds", 0L);
            this.sent.values().removeIf(alert -> now - alert.lastHit >= repeat);
            Alert alert = this.sent.computeIfAbsent(victim, ignored -> new Alert());
            boolean told = attackers.keySet().stream().filter(alert.attackers::contains).count() >= 2L;
            alert.attackers.addAll(attackers.keySet());
            alert.lastHit = now;
            if (told) {
                // Somebody joined a fight that admins already know about.
                return;
            }

            StringJoiner names = new StringJoiner("&7, ");
            attackers.forEach(
                (id, hits) -> names.add("&f" + this.plugin.data().get(id).name + " &7(" + hits + (hits == 1 ? " hit)" : " hits)"))
            );
            this.tell(
                "&c&lTEAMING? &f" + name + " &7was damaged by " + names + " &7in the last " + Math.max(1L, (now - since + 500L) / 1000L) + "s",
                name,
                place
            );
        }
    }

    /** Called for every credited kill, before anything about it is shown. */
    static void kill(Player killer, Player victim) {
        if (active != null
            && (killer.isInvisible() || killer.hasPotionEffect(PotionEffectType.INVISIBILITY))
            && active.on("invisible-kills")) {
            active.tell(
                "&d&lINVISIBLE KILL &f" + victim.getName() + " &7was killed by &f" + killer.getName(),
                killer.getName(),
                victim.getLocation()
            );
        }
    }

    private void tell(String message, String player, Location place) {
        String where = place.getBlockX() + " " + place.getBlockY() + " " + place.getBlockZ() + " in " + place.getWorld().getName();
        Component line = LegacyComponentSerializer.legacySection()
            .deserialize(Text.c(message))
            .hoverEvent(HoverEvent.showText(Component.text("At " + where + "\nClick to write /tp " + player)))
            .clickEvent(ClickEvent.suggestCommand("/tp " + player));

        for (Player admin : Bukkit.getOnlinePlayers()) {
            if (admin.hasPermission(PERMISSION)) {
                admin.sendMessage(line);
            }
        }

        this.plugin.getLogger().info("[Alert] " + message.replaceAll("&.", "") + " at " + where);
    }
}
