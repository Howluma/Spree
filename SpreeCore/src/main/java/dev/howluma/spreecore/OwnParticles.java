package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.projectiles.ProjectileSource;

/**
 * Lets players turn off the particles of their own abilities with /spree particles. Everybody else still sees them.
 * Code that shows ability particles says whose they are with by(...), and every ability particle goes through spawn(...).
 */
public final class OwnParticles {
    private static final Set<String> WORDS = Set.of("on", "off", "toggle", "status");
    /** The player whose ability runs right now. Only the server thread uses it. */
    private static UUID owner;
    private static int tick = -1;
    private static UUID listedOwner;
    private static World listedWorld;
    private static List<Player> listed = List.of();

    private OwnParticles() {
    }

    /** Goes back to the owner from before. */
    public record Scope(UUID before) implements AutoCloseable {
        @Override
        public void close() {
            owner = this.before;
        }
    }

    /**
     * Until the scope closes, ability particles belong to this player, the shooter of this projectile, or the one who
     * caused this event. If that is nobody, the owner stays the same.
     */
    public static Scope by(Object source) {
        Scope scope = new Scope(owner);
        UUID id = owner(source);
        if (id != null) {
            owner = id;
        }

        return scope;
    }

    private static UUID owner(Object source) {
        return switch (source) {
            case UUID id -> id;
            case Player player -> player.getUniqueId();
            case Projectile projectile -> {
                ProjectileSource shooter = projectile.getShooter();
                yield shooter instanceof Player player ? player.getUniqueId() : null;
            }
            case EntityDamageByEntityEvent event -> owner(event.getDamager());
            case EntityEvent event -> owner(event.getEntity());
            case PlayerEvent event -> event.getPlayer().getUniqueId();
            case null, default -> null;
        };
    }

    /** A task for later that keeps the current owner. */
    public static Runnable carry(Runnable task) {
        return carry(owner, task);
    }

    /** A task for later whose ability particles belong to this player. */
    public static Runnable carry(Player player, Runnable task) {
        return carry(player.getUniqueId(), task);
    }

    private static Runnable carry(UUID id, Runnable task) {
        return id == null ? task : () -> {
            try (Scope own = by(id)) {
                task.run();
            }
        };
    }

    public static boolean hidden(Player player) {
        return Season3.plugin instanceof SpreeCorePlugin core && core.data() != null && core.data().get(player.getUniqueId()).hideOwnParticles;
    }

    public static void spawn(World world, Particle particle, Location at, int count) {
        spawn(world, particle, at, count, 0.0, 0.0, 0.0, 1.0, null, false);
    }

    public static <T> void spawn(World world, Particle particle, Location at, int count, T data) {
        spawn(world, particle, at, count, 0.0, 0.0, 0.0, 1.0, data, false);
    }

    public static void spawn(World world, Particle particle, Location at, int count, double x, double y, double z) {
        spawn(world, particle, at, count, x, y, z, 1.0, null, false);
    }

    public static <T> void spawn(World world, Particle particle, Location at, int count, double x, double y, double z, T data) {
        spawn(world, particle, at, count, x, y, z, 1.0, data, false);
    }

    public static void spawn(World world, Particle particle, Location at, int count, double x, double y, double z, double extra) {
        spawn(world, particle, at, count, x, y, z, extra, null, false);
    }

    public static <T> void spawn(World world, Particle particle, Location at, int count, double x, double y, double z, double extra, T data) {
        spawn(world, particle, at, count, x, y, z, extra, data, false);
    }

    public static <T> void spawn(World world, Particle particle, Location at, int count, double x, double y, double z, double extra, T data, boolean force) {
        Player player = owner == null ? null : Bukkit.getPlayer(owner);
        if (player == null || player.getWorld() != world || !hidden(player)) {
            world.spawnParticle(particle, at, count, x, y, z, extra, data, force);
            return;
        }

        List<Player> others = others(world, player);
        if (!others.isEmpty()) {
            world.spawnParticle(particle, others, null, at.getX(), at.getY(), at.getZ(), count, x, y, z, extra, data, force);
        }
    }

    /** One effect can spawn many particles, so the list is kept for the rest of the tick. */
    private static List<Player> others(World world, Player player) {
        int now = Bukkit.getCurrentTick();
        if (tick != now || listedWorld != world || !player.getUniqueId().equals(listedOwner)) {
            tick = now;
            listedWorld = world;
            listedOwner = player.getUniqueId();
            listed = new ArrayList<>(world.getPlayers());
            listed.remove(player);
        }

        return listed;
    }

    private static boolean matches(Command command, String[] args) {
        return command.getName().equalsIgnoreCase("spree") && args.length > 0 && args[0].equalsIgnoreCase("particles");
    }

    static boolean command(SpreeCorePlugin plugin, CommandSender sender, Command command, String[] args) {
        if (!matches(command, args)) {
            return false;
        }

        if (!(sender instanceof Player player)) {
            Text.send(sender, "&cThis is a personal player setting.");
            return true;
        }

        String word = args.length == 1 ? "toggle" : args[1].toLowerCase(Locale.ROOT);
        if (args.length > 2 || !WORDS.contains(word)) {
            Text.send(player, "&7Usage: &f/spree particles [on|off|toggle|status]");
            return true;
        }

        PlayerDataStore.Profile profile = plugin.data().get(player.getUniqueId());
        boolean hide = switch (word) {
            case "on" -> false;
            case "off" -> true;
            case "status" -> profile.hideOwnParticles;
            default -> !profile.hideOwnParticles;
        };
        if (profile.hideOwnParticles != hide) {
            profile.hideOwnParticles = hide;
            plugin.data().dirty();
            plugin.data().save();
        }

        Text.send(
            player,
            hide
                ? "&9Your ability particles: &cOFF&7. Others still see them. &f/spree particles on"
                : "&9Your ability particles: &aON&7. &f/spree particles off"
        );
        return true;
    }

    static List<String> complete(CommandSender sender, Command command, String[] args, List<String> found) {
        if (!(sender instanceof Player) || !command.getName().equalsIgnoreCase("spree")) {
            return found;
        }

        if (args.length == 1 && "particles".startsWith(args[0].toLowerCase(Locale.ROOT))) {
            List<String> all = new ArrayList<>(found == null ? List.of() : found);
            if (!all.contains("particles")) {
                all.add("particles");
            }

            return all;
        }

        if (args.length == 2 && matches(command, args)) {
            return WORDS.stream().filter(word -> word.startsWith(args[1].toLowerCase(Locale.ROOT))).sorted().toList();
        }

        return found;
    }
}
