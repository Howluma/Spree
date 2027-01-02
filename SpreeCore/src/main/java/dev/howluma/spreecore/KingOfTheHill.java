package dev.howluma.spreecore;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * King of the Hill: an admin sets the hill, then starts the event. The player with the most total time on the hill when
 * the timer ends is announced. The reward is handed out by the admins. Times survive leaving, dying and a restart.
 */
final class KingOfTheHill implements Listener, TabExecutor {
    private static final String PATH = "king-of-the-hill.";
    private static final int PERIOD = 5;
    private static final int RING_POINTS = 48;
    private static final long[] REMINDERS = {15 * 60_000L, 5 * 60_000L, 60_000L, 10_000L};
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(255, 190, 40), 1.6F);
    private static KingOfTheHill active;

    private final JavaPlugin plugin;
    private final File file;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    /** In the order in which the players first stood on the hill. */
    private final Map<UUID, Score> scores = new LinkedHashMap<>();
    private Hill hill;
    private boolean running;
    private long length;
    private long remaining;
    private long last;
    private int cycle;
    private String winner;

    record Hill(UUID world, int x, int y, int z, int radius) {
        /** A cylinder around the middle of the block, so tunnels and platforms far from the top do not count. */
        boolean contains(double px, double py, double pz, int above, int below) {
            double dx = px - this.x - 0.5;
            double dz = pz - this.z - 0.5;
            return dx * dx + dz * dz <= (double)this.radius * this.radius && py >= this.y - below && py <= this.y + above;
        }

        String text() {
            return this.x + ", " + this.y + ", " + this.z;
        }
    }

    static final class Score {
        final String name;
        long millis;

        Score(String name, long millis) {
            this.name = name;
            this.millis = millis;
        }
    }

    private KingOfTheHill(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "king-of-the-hill.yml");
    }

    static void install(JavaPlugin plugin) {
        KingOfTheHill event = new KingOfTheHill(plugin);
        event.load();
        event.last = System.nanoTime();
        PluginCommand command = Objects.requireNonNull(plugin.getCommand("koth"), "koth missing from plugin.yml");
        command.setExecutor(event);
        command.setTabCompleter(event);
        Bukkit.getPluginManager().registerEvents(event, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, event::tick, PERIOD, PERIOD);
        active = event;
    }

    static void shutdown() {
        if (active != null) {
            active.hideBars();
            active.save();
            active = null;
        }
    }

    /** Most time first. With equal times, whoever stood on the hill first stays ahead. */
    static List<Score> ranking(Map<UUID, Score> scores) {
        List<Score> sorted = new ArrayList<>(scores.values());
        sorted.sort(Comparator.comparingLong((Score score) -> score.millis).reversed());
        return sorted;
    }

    /** Hours are not split off: an event of 90 minutes starts at 90:00. */
    static String clock(long millis) {
        long seconds = Math.max(0L, millis) / 1000L;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
    }

    private int setting(String key, int fallback) {
        return this.plugin.getConfig().getInt(PATH + key, fallback);
    }

    private static boolean counts(Player player) {
        return !player.isDead()
            && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)
            && player.getMetadata("vanished").stream().noneMatch(value -> value.asBoolean());
    }

    private List<Player> onHill() {
        World world = Bukkit.getWorld(this.hill.world());
        if (world == null) {
            return List.of();
        }

        int above = this.setting("height-above", 10);
        int below = this.setting("height-below", 3);
        List<Player> found = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            if (this.hill.contains(player.getX(), player.getY(), player.getZ(), above, below) && counts(player)) {
                found.add(player);
            }
        }

        return found;
    }

    private void tick() {
        long now = System.nanoTime();
        long passed = (now - this.last) / 1_000_000L;
        this.last += passed * 1_000_000L;
        if (!this.running) {
            return;
        }

        long before = this.remaining;
        passed = Math.min(passed, this.remaining);
        this.remaining -= passed;
        List<Player> present = this.onHill();
        boolean paused = present.size() > 1 && this.plugin.getConfig().getBoolean(PATH + "pause-when-contested", false);
        if (!paused) {
            for (Player player : present) {
                this.scores.computeIfAbsent(player.getUniqueId(), id -> new Score(player.getName(), 0L)).millis += passed;
            }
        }

        if (this.remaining <= 0L) {
            this.finish();
            return;
        }

        for (long reminder : REMINDERS) {
            if (before > reminder && this.remaining <= reminder && this.length > reminder) {
                this.remind(reminder);
            }
        }

        this.cycle++;
        if (this.cycle % (20 / PERIOD) == 0) {
            this.showBars(present, paused);
            this.ring(Bukkit.getOnlinePlayers());
        }

        if (this.cycle % (30 * 20 / PERIOD) == 0) {
            this.save();
        }
    }

    private static void broadcast(String message) {
        Bukkit.broadcastMessage(Text.c("&6&lKING OF THE HILL &8| " + message));
    }

    private static void tell(CommandSender sender, String message) {
        sender.sendMessage(Text.c("&6&lKING OF THE HILL &8| &7" + message));
    }

    private static void sound(Sound sound, float pitch) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player, sound, 0.7F, pitch);
        }
    }

    private String place() {
        World world = Bukkit.getWorld(this.hill.world());
        String dimension = world == null ? "a world that is not loaded" : switch (world.getEnvironment()) {
            case NETHER -> "the Nether";
            case THE_END -> "the End";
            default -> "the Overworld";
        };
        return "&f" + this.hill.text() + " &7in " + dimension;
    }

    private void remind(long left) {
        List<Score> ranking = ranking(this.scores);
        String time = left >= 60_000L ? left / 60_000L + (left == 60_000L ? " minute" : " minutes") : left / 1000L + " seconds";
        broadcast("&f" + time + " &7left. " + (ranking.isEmpty()
            ? "Nobody has been on the hill yet."
            : "&e" + ranking.getFirst().name + " &7leads with &f" + clock(ranking.getFirst().millis) + "&7."));
        sound(Sound.BLOCK_NOTE_BLOCK_PLING, 1.4F);
    }

    private void start(long millis) {
        this.scores.clear();
        this.length = millis;
        this.remaining = millis;
        this.last = System.nanoTime();
        this.cycle = 0;
        this.running = true;
        this.save();
        broadcast("&fThe hill is at " + this.place() + "&7. It lasts &f" + clock(millis) + "&7.");
        broadcast("&7The player with the &fmost total time &7on the hill wins. See &e/koth");
        this.title("&6&lKing of the Hill", "&7The hill is at &f" + this.hill.text());
        sound(Sound.EVENT_RAID_HORN, 1.0F);
        this.showBars(List.of(), false);
    }

    private void title(String title, String subtitle) {
        Title shown = Title.title(
            LEGACY.deserialize(Text.c(title)),
            LEGACY.deserialize(Text.c(subtitle)),
            Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(5), Duration.ofSeconds(1))
        );
        Bukkit.getOnlinePlayers().forEach(player -> player.showTitle(shown));
    }

    private void end() {
        this.running = false;
        this.hideBars();
    }

    private void finish() {
        this.end();
        List<Score> ranking = ranking(this.scores);
        if (ranking.isEmpty()) {
            this.winner = null;
            broadcast("&7Time is up. Nobody stood on the hill, so there is no winner.");
        } else {
            Score first = ranking.getFirst();
            this.winner = first.name;
            broadcast("&e&l" + first.name + " &fwins with &e" + clock(first.millis) + " &fon the hill!");
            for (int place = 1; place < Math.min(3, ranking.size()); place++) {
                Score score = ranking.get(place);
                broadcast("&7#" + (place + 1) + " &f" + score.name + " &7" + clock(score.millis));
            }

            this.title("&6&l" + first.name, "&fis the King of the Hill");
            sound(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0F);
        }

        this.save();
    }

    private void showBars(List<Player> present, boolean paused) {
        List<Score> ranking = ranking(this.scores);
        String time = Text.c("&6&lKING OF THE HILL &8| &f" + clock(this.remaining));
        String leader = ranking.isEmpty() ? "" : Text.c(" &8| &e" + ranking.getFirst().name + " " + clock(ranking.getFirst().millis));
        float progress = Math.clamp((float)this.remaining / this.length, 0.0F, 1.0F);
        for (Player player : Bukkit.getOnlinePlayers()) {
            Score own = this.scores.get(player.getUniqueId());
            boolean standing = present.contains(player);
            String you = own == null && !standing
                ? ""
                : Text.c(" &8| " + (standing ? paused ? "&c" : "&a" : "&7") + "You " + clock(own == null ? 0L : own.millis)
                    + (standing && paused ? " (contested)" : ""));
            Component name = LEGACY.deserialize(time + leader + you);
            BossBar bar = this.bars.get(player.getUniqueId());
            if (bar == null) {
                bar = BossBar.bossBar(name, progress, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
                this.bars.put(player.getUniqueId(), bar);
                player.showBossBar(bar);
            }

            bar.name(name);
            bar.progress(progress);
            bar.color(standing && !paused ? BossBar.Color.GREEN : BossBar.Color.YELLOW);
        }
    }

    private void hideBars() {
        this.bars.forEach((id, bar) -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.hideBossBar(bar);
            }
        });
        this.bars.clear();
    }

    /** Shows the edge of the hill on the ground, only to players close enough to see it. */
    private void ring(Iterable<? extends Player> viewers) {
        World world = Bukkit.getWorld(this.hill.world());
        if (world == null) {
            return;
        }

        double range = this.hill.radius() + 64.0;
        List<Player> near = new ArrayList<>();
        for (Player player : viewers) {
            double dx = player.getX() - this.hill.x();
            double dz = player.getZ() - this.hill.z();
            if (player.getWorld().equals(world) && dx * dx + dz * dz <= range * range) {
                near.add(player);
            }
        }

        if (near.isEmpty()) {
            return;
        }

        int above = this.setting("height-above", 10);
        int below = this.setting("height-below", 3);
        for (int point = 0; point < RING_POINTS; point++) {
            double angle = Math.PI * 2.0 * point / RING_POINTS;
            double x = this.hill.x() + 0.5 + Math.cos(angle) * this.hill.radius();
            double z = this.hill.z() + 0.5 + Math.sin(angle) * this.hill.radius();
            int blockX = (int)Math.floor(x);
            int blockZ = (int)Math.floor(z);
            if (!world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
                continue;
            }

            int ground = world.getHighestBlockYAt(blockX, blockZ) + 1;
            // Under a roof, or next to a cliff, the edge is shown at the height of the hill.
            double y = ground >= this.hill.y() - below && ground <= this.hill.y() + above ? ground : this.hill.y();
            Location at = new Location(world, x, y + 0.3, z);
            for (Player player : near) {
                player.spawnParticle(Particle.DUST, at, 1, 0.0, 0.0, 0.0, 0.0, GOLD, true);
            }
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        this.bars.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        if (this.running) {
            tell(event.getPlayer(), "The hill is at " + this.place() + "&7. &f" + clock(this.remaining) + " &7left.");
        }
    }

    private void load() {
        if (!this.file.exists()) {
            return;
        }

        YamlConfiguration saved = new YamlConfiguration();
        try {
            saved.load(this.file);
            if (saved.contains("hill.world")) {
                this.hill = new Hill(
                    UUID.fromString(saved.getString("hill.world")), saved.getInt("hill.x"), saved.getInt("hill.y"), saved.getInt("hill.z"),
                    saved.getInt("hill.radius")
                );
            }

            this.winner = saved.getString("winner");
            ConfigurationSection times = saved.getConfigurationSection("times");
            if (times != null) {
                for (String id : times.getKeys(false)) {
                    this.scores.put(UUID.fromString(id), new Score(times.getString(id + ".name"), times.getLong(id + ".millis")));
                }
            }

            this.length = saved.getLong("length");
            this.remaining = saved.getLong("remaining");
            this.running = this.hill != null && this.remaining > 0L && this.length > 0L && saved.getBoolean("running");
        } catch (Exception broken) {
            this.plugin.getLogger().warning("Cannot read king-of-the-hill.yml, set the hill again: " + broken.getMessage());
        }
    }

    private void save() {
        YamlConfiguration saved = new YamlConfiguration();
        if (this.hill != null) {
            saved.set("hill.world", this.hill.world().toString());
            saved.set("hill.x", this.hill.x());
            saved.set("hill.y", this.hill.y());
            saved.set("hill.z", this.hill.z());
            saved.set("hill.radius", this.hill.radius());
        }

        saved.set("running", this.running);
        saved.set("length", this.length);
        saved.set("remaining", this.remaining);
        saved.set("winner", this.winner);
        this.scores.forEach((id, score) -> {
            saved.set("times." + id + ".name", score.name);
            saved.set("times." + id + ".millis", score.millis);
        });
        String text = saved.saveToString();
        SaveQueue.write(
            this.file.toPath(),
            out -> out.write(text.getBytes(StandardCharsets.UTF_8)),
            reason -> this.plugin.getLogger().warning("Failed to save king-of-the-hill.yml: " + reason.getMessage())
        );
    }

    private static Integer number(String text, int minimum, int maximum) {
        try {
            int value = Integer.parseInt(text);
            return value >= minimum && value <= maximum ? value : null;
        } catch (NumberFormatException invalid) {
            return null;
        }
    }

    private void status(CommandSender sender) {
        if (this.running) {
            tell(sender, "The hill is at " + this.place() + "&7. &f" + clock(this.remaining) + " &7left.");
        } else {
            tell(sender, "No event is running." + (this.winner == null ? "" : " Last winner: &e" + this.winner));
        }

        List<Score> ranking = ranking(this.scores);
        for (int place = 0; place < Math.min(5, ranking.size()); place++) {
            Score score = ranking.get(place);
            sender.sendMessage(Text.c("&7#" + (place + 1) + " &f" + score.name + " &7" + clock(score.millis)));
        }

        Score own = sender instanceof Player player ? this.scores.get(player.getUniqueId()) : null;
        if (own != null && ranking.indexOf(own) >= 5) {
            sender.sendMessage(Text.c("&7#" + (ranking.indexOf(own) + 1) + " &aYou &7" + clock(own.millis)));
        }

        if (sender.hasPermission("spree.admin")) {
            if (!this.running && this.hill != null) {
                sender.sendMessage(Text.c("&7Hill: " + this.place() + "&7, radius &f" + this.hill.radius()));
            }

            sender.sendMessage(Text.c("&7Admin: &e/koth set [radius] &8| &estart [minutes] &8| &efinish &8| &ecancel"));
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("status") || !sender.hasPermission("spree.admin")) {
            this.status(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "set" -> this.set(sender, args);
            case "start" -> {
                Integer minutes = args.length > 1 ? number(args[1], 1, 600) : Integer.valueOf(Math.clamp(this.setting("minutes", 30), 1, 600));
                if (this.running) {
                    tell(sender, "An event is already running. Use &e/koth cancel &7or &e/koth finish &7first.");
                } else if (this.hill == null || Bukkit.getWorld(this.hill.world()) == null) {
                    tell(sender, "Stand on the hill and use &e/koth set &7first.");
                } else if (minutes == null) {
                    tell(sender, "Choose 1 to 600 minutes.");
                } else {
                    this.start(minutes * 60_000L);
                }
            }
            case "finish" -> {
                if (this.running) {
                    this.finish();
                } else {
                    tell(sender, "No event is running.");
                }
            }
            case "cancel" -> {
                if (this.running) {
                    this.end();
                    this.scores.clear();
                    this.save();
                    broadcast("&7The event was canceled. There is no winner.");
                } else {
                    tell(sender, "No event is running.");
                }
            }
            default -> this.status(sender);
        }

        return true;
    }

    private void set(CommandSender sender, String[] args) {
        Integer radius = args.length > 1 ? number(args[1], 2, 64) : Integer.valueOf(Math.clamp(this.setting("radius", 8), 2, 64));
        if (!(sender instanceof Player player)) {
            tell(sender, "Use this in the game, standing on the hill.");
        } else if (this.running) {
            tell(sender, "The hill cannot move during an event.");
        } else if (radius == null) {
            tell(sender, "Choose a radius of 2 to 64 blocks.");
        } else {
            Location at = player.getLocation();
            Hill chosen = new Hill(player.getWorld().getUID(), at.getBlockX(), at.getBlockY(), at.getBlockZ(), radius);
            this.hill = chosen;
            this.save();
            tell(sender, "Hill set at " + this.place() + "&7, radius &f" + radius + "&7. Begin with &e/koth start");
            // Shows the edge to this admin for 10 seconds. During an event the event shows it.
            for (int second = 0; second < 10; second++) {
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (this.hill == chosen && !this.running && player.isOnline()) {
                        this.ring(List.of(player));
                    }
                }, 1L + second * 20L);
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        boolean admin = sender.hasPermission("spree.admin");
        List<String> options = args.length == 1
            ? admin ? List.of("status", "set", "start", "finish", "cancel") : List.of("status")
            : args.length == 2 && admin && args[0].equalsIgnoreCase("set") ? List.of("5", "8", "15")
            : args.length == 2 && admin && args[0].equalsIgnoreCase("start") ? List.of("15", "30", "60") : List.of();
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.startsWith(typed)).toList();
    }
}
