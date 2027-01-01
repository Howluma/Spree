package dev.howluma.spreecore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * The rotating pool of Infusions and Talents. Each cycle a fixed number of both is in use. Nobody can choose the others,
 * and their owners choose something else. Most upgrades stay when a cycle ends: only some leave, the ones that were in use
 * the longest without a break, and those that were out the longest take their places.
 */
public final class UpgradePool implements Listener {
    static final String PATH = "season3.rotation";
    private static final List<String> KINDS = List.of("I", "T");
    private static final long WARNING = TimeUnit.DAYS.toMillis(1L);
    private static JavaPlugin plugin;
    private static Path file;
    /** 1 is the first cycle, with the upgrades from the config. 0 when the rotation is off. */
    private static int cycle;
    private static long endsAt;
    private static boolean warned;
    private static boolean running;
    /** What the config said about the first cycle when it was made. */
    private static String first = "";
    private static Set<String> active = Set.of();
    private static Set<String> next = Set.of();
    /** The last cycle in which each upgrade was in use. */
    private static final Map<String, Integer> lastUsed = new TreeMap<>();
    /** The cycle in which each upgrade that is in use now went in. */
    private static final Map<String, Integer> since = new TreeMap<>();
    /** The settings that the next cycle was chosen with. */
    private static String rule = "";
    /** Read for every ability check, so it is kept ready. */
    private static Set<String> resting = Set.of();

    private UpgradePool() {
    }

    static void install(JavaPlugin owner) {
        plugin = owner;
        file = owner.getDataFolder().toPath().resolve("rotation.properties");
        read();
        configure();
        Bukkit.getPluginManager().registerEvents(new UpgradePool(), owner);
    }

    /** Reads the settings again. Called at startup, after a reload and after a change in the menu. */
    static void configure() {
        if (plugin == null) {
            return;
        }

        // Players on a practice server can try every upgrade at any time.
        running = plugin.getConfig().getBoolean(PATH + ".enabled", true)
            && Bukkit.getPluginManager().getPlugin("SpreePractice") == null;
        if (!running) {
            // Turning it on again starts with the first cycle and a full period.
            if (cycle != 0) {
                clear();
                write();
            }

            rest(Set.of());
            refresh();
            return;
        }

        List<String> listed = plugin.getConfig().getStringList(PATH + ".first-cycle");
        String wanted = counts() + " " + String.join(",", listed);
        if (cycle == 0) {
            begin(listed, wanted, System.currentTimeMillis() + period());
        } else if (cycle == 1 && !first.equals(wanted)) {
            // A change to the first cycle applies while that cycle runs, and does not move its end.
            begin(listed, wanted, endsAt);
        } else {
            if (!SeasonProgress.OPTIONS.keySet().containsAll(active)) {
                // A new version removed an upgrade that is in use now. Another one takes its place.
                active = pick(active, lastUsed);
                lastUsed.keySet().retainAll(SeasonProgress.OPTIONS.keySet());
                since.keySet().retainAll(active);
                for (String id : active) {
                    lastUsed.put(id, cycle);
                    since.putIfAbsent(id, cycle);
                }

                write();
            }

            Set<String> again = rule.equals(rule()) ? pick(next, lastUsed) : following();
            rule = rule();
            if (!again.equals(next)) {
                next = again;
                write();
            }
        }

        rest(others(active));
        refresh();
        tick();
    }

    /** Starts again with the first cycle and a full period. */
    static void restart() {
        clear();
        configure();
        announce();
    }

    private static void clear() {
        cycle = 0;
        endsAt = 0L;
        warned = false;
        first = "";
        active = Set.of();
        next = Set.of();
        lastUsed.clear();
        since.clear();
        rule = "";
    }

    private static void begin(List<String> listed, String wanted, long until) {
        for (String id : listed) {
            SeasonProgress.Option option = SeasonProgress.OPTIONS.get(id);
            if (option == null || !KINDS.contains(option.kind())) {
                plugin.getLogger().warning(PATH + ".first-cycle: skipped " + id + ". It is not an upgrade that rotates.");
            }
        }

        clear();
        cycle = 1;
        first = wanted;
        endsAt = until;
        active = pick(listed, Map.of());
        use();
        write();
    }

    /** Notes what is in use now and chooses the next cycle. */
    private static void use() {
        for (String id : active) {
            lastUsed.put(id, cycle);
            since.putIfAbsent(id, cycle);
        }

        since.keySet().retainAll(active);
        next = following();
        rule = rule();
        rest(others(active));
    }

    private static Map<String, Integer> counts() {
        FileConfiguration config = plugin.getConfig();
        return new TreeMap<>(Map.of(
            "I", Math.max(1, config.getInt(PATH + ".infusions", 15)),
            "T", Math.max(1, config.getInt(PATH + ".talents", 15))
        ));
    }

    /** How many upgrades of each kind change with a cycle. */
    private static Map<String, Integer> changes() {
        int all = Math.max(0, plugin.getConfig().getInt(PATH + ".changes", 10));
        return Map.of("I", all / 2, "T", all - all / 2);
    }

    private static String rule() {
        return changes().get("I") + "," + changes().get("T") + "," + counts();
    }

    private static Set<String> following() {
        Set<String> result = new LinkedHashSet<>();
        counts().forEach((kind, count) -> result.addAll(following(kind, count, changes().get(kind), active, since, lastUsed, ThreadLocalRandom.current())));
        return Collections.unmodifiableSet(result);
    }

    /** The cycle after this one. The upgrades that went in last stay, and those that were out the longest join. Ties are random. */
    static Set<String> following(String kind, int count, int changes, Set<String> active, Map<String, Integer> since, Map<String, Integer> used, RandomGenerator random) {
        List<String> stay = new ArrayList<>(active.stream()
            .filter(id -> SeasonProgress.OPTIONS.containsKey(id) && SeasonProgress.OPTIONS.get(id).kind().equals(kind) && SeasonProgress.enabled(SeasonProgress.OPTIONS.get(id)))
            .toList());
        Collections.shuffle(stay, random);
        stay.sort(Comparator.comparingInt((String id) -> since.getOrDefault(id, 0)).reversed());
        return pick(kind, count, stay.stream().limit(Math.max(0, count - changes)).toList(), used, random);
    }

    private static Set<String> pick(Collection<String> wanted, Map<String, Integer> used) {
        Set<String> result = new LinkedHashSet<>();
        counts().forEach((kind, count) -> result.addAll(pick(kind, count, wanted, used, ThreadLocalRandom.current())));
        return Collections.unmodifiableSet(result);
    }

    /** The wanted upgrades first, then those that were out the longest. Ties are random. Disabled upgrades are skipped. */
    static Set<String> pick(String kind, int count, Collection<String> wanted, Map<String, Integer> used, RandomGenerator random) {
        List<String> all = new ArrayList<>(SeasonProgress.OPTIONS.values().stream()
            .filter(option -> option.kind().equals(kind) && SeasonProgress.enabled(option))
            .map(SeasonProgress.Option::id)
            .toList());
        Set<String> result = new LinkedHashSet<>(wanted);
        result.retainAll(all);
        Collections.shuffle(all, random);
        all.sort(Comparator.comparingInt(id -> used.getOrDefault(id, 0)));
        result.addAll(all);
        return new LinkedHashSet<>(result.stream().limit(count).toList());
    }

    /** Every Infusion and Talent that is not in this set. */
    static Set<String> others(Set<String> ids) {
        return SeasonProgress.OPTIONS.values().stream()
            .filter(option -> KINDS.contains(option.kind()) && !ids.contains(option.id()))
            .map(SeasonProgress.Option::id)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static void refresh() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            tell(player, settle(player));
            Season3.refresh(player);
        }
    }

    private static Map<Integer, String> settle(Player player) {
        if (PracticeBuilds.locked()) {
            return Map.of();
        }

        Map<Integer, String> left = settle(Season3.state(player), !plugin.getConfig().getString(PATH + ".replacement", "permanent").equals("none"));
        if (!left.isEmpty()) {
            Season3.saveNow(player);
        }

        return left;
    }

    /**
     * Opens the slot of every upgrade that left the cycle, so that the player chooses a new one there. Returns what left,
     * by slot. The old one is gone. Without replacing it only turns off.
     */
    static Map<Integer, String> settle(SeasonProgress.State state, boolean replace) {
        Map<Integer, String> left = new TreeMap<>();
        if (replace) {
            for (int slot : List.copyOf(state.majors.keySet())) {
                String id = state.majors.get(slot);
                if (!offered(id)) {
                    left.put(slot, id);
                    state.majors.remove(slot);
                    state.kinds.remove(slot);
                    state.offers.remove("m" + slot);
                    state.offers.remove("rm" + slot);
                }
            }
        }

        Season105.dropEmptyRerolls(state);
        return left;
    }

    private static long period() {
        return TimeUnit.DAYS.toMillis(Math.max(1, plugin.getConfig().getInt(PATH + ".days", 7)));
    }

    static boolean running() {
        return running;
    }

    static Set<String> resting() {
        return resting;
    }

    /** Sets what rests now. */
    static void rest(Set<String> ids) {
        resting = ids;
    }

    /** Whether this upgrade works and can be chosen now. */
    static boolean offered(String id) {
        return !resting().contains(id);
    }

    static String remaining() {
        return time(endsAt - System.currentTimeMillis());
    }

    static String time(long millis) {
        long minutes = Math.max(1L, TimeUnit.MILLISECONDS.toMinutes(millis + 59999L));
        if (minutes >= 2880L) {
            return minutes / 1440L + " days";
        }

        return minutes >= 120L ? minutes / 60L + " hours" : minutes + (minutes == 1L ? " minute" : " minutes");
    }

    /** Runs every second. */
    static void tick() {
        if (!running) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now >= endsAt) {
            // Changes that were due while the server was off count too.
            long passed = 1L + (now - endsAt) / period();
            change((int)Math.min(passed, 100L), endsAt + passed * period());
        } else if (!warned && now >= endsAt - WARNING) {
            warned = true;
            write();
            for (Player player : Bukkit.getOnlinePlayers()) {
                warn(player);
            }
        }
    }

    /** Starts the next cycle now, with a full period from this moment. */
    static void advance() {
        change(1, System.currentTimeMillis() + period());
    }

    private static void change(int steps, long until) {
        for (int step = 0; step < steps; step++) {
            // An upgrade that was disabled since it was chosen is replaced here.
            active = pick(next, lastUsed);
            cycle++;
            use();
        }

        endsAt = until;
        warned = false;
        write();
        announce();
    }

    private static void announce() {
        if (!running) {
            return;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            Season3.msg(player, "§eThe upgrade pool changed. §7See what is available in §f/spree upgrades§7.");
            tell(player, settle(player));
            Season3.refresh(player);
            Season3.call(Season3.streaks(), "update", player);
        }
    }

    private static void tell(Player player, Map<Integer, String> left) {
        if (left.isEmpty()) {
            // Only with the replacement setting "none".
            Set<String> off = mine(player);
            off.retainAll(resting());
            if (!off.isEmpty()) {
                Season3.msg(player, "§f" + names(off) + " §cturned off until the next time in the cycle.");
            }

            return;
        }

        Season3.msg(player, "§f" + names(left.values()) + " §cleft the cycle. §ePick from 3 new options in §f/spree§e.");
    }

    private static void warn(Player player) {
        Set<String> leaving = mine(player);
        leaving.retainAll(active);
        leaving.removeAll(next);
        if (!leaving.isEmpty()) {
            Season3.msg(player, "§f" + names(leaving) + (leaving.size() == 1 ? " §eleaves" : " §eleave") + " the cycle in §f" + remaining() + "§e. You then pick 1 of 3 new options for that slot.");
        }
    }

    private static Set<String> mine(Player player) {
        return new LinkedHashSet<>(Season3.state(player).majors.values());
    }

    private static String names(Collection<String> ids) {
        return String.join("§7, §f", ids.stream().map(id -> SeasonProgress.OPTIONS.containsKey(id) ? SeasonProgress.OPTIONS.get(id).name() : id).toList());
    }

    private static String names(Set<String> ids, String kind) {
        return names(ids.stream().filter(id -> SeasonProgress.OPTIONS.containsKey(id) && SeasonProgress.OPTIONS.get(id).kind().equals(kind)).sorted().toList());
    }

    private static List<String> without(Set<String> ids, Set<String> others) {
        return ids.stream().filter(id -> !others.contains(id)).sorted().toList();
    }

    static List<String> status() {
        if (!running) {
            return List.of("The upgrade pool does not rotate. Turn on " + PATH + ".enabled in the settings.");
        }

        return List.of(
            "§eCycle " + cycle + "§7, changes in §f" + remaining(),
            "§dPassive upgrades now: §f" + names(active, "I"),
            "§dCombat upgrades now: §f" + names(active, "T"),
            "§cLeaving next: §f" + names(without(active, next)),
            "§aJoining next: §f" + names(without(next, active))
        );
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Map<Integer, String> left = settle(player);
        if (!left.isEmpty()) {
            Season3.refresh(player);
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !PracticeBuilds.locked()) {
                tell(player, left);
                if (running && warned) {
                    warn(player);
                }
            }
        }, 40L);
    }

    private static void read() {
        clear();
        if (Files.exists(file)) {
            Properties saved = new Properties();
            try (InputStream in = Files.newInputStream(file)) {
                saved.load(in);
                for (String entry : list(saved, "last-used")) {
                    int split = entry.indexOf(':');
                    lastUsed.put(entry.substring(0, split), Integer.parseInt(entry.substring(split + 1)));
                }

                for (String entry : list(saved, "since")) {
                    int split = entry.indexOf(':');
                    since.put(entry.substring(0, split), Integer.parseInt(entry.substring(split + 1)));
                }

                rule = saved.getProperty("rule", "");
                active = Collections.unmodifiableSet(new LinkedHashSet<>(list(saved, "active")));
                next = Collections.unmodifiableSet(new LinkedHashSet<>(list(saved, "next")));
                first = saved.getProperty("first", "");
                warned = Boolean.parseBoolean(saved.getProperty("warned"));
                endsAt = Long.parseLong(saved.getProperty("ends-at"));
                cycle = active.isEmpty() ? 0 : Math.max(0, Integer.parseInt(saved.getProperty("cycle")));
            } catch (IOException | RuntimeException error) {
                clear();
                plugin.getLogger().warning("rotation.properties cannot be read, so the upgrade rotation starts over: " + error.getMessage());
            }
        }
    }

    private static List<String> list(Properties saved, String key) {
        String value = saved.getProperty(key, "");
        return value.isEmpty() ? List.of() : List.of(value.split(","));
    }

    private static void write() {
        Properties saved = new Properties();
        saved.setProperty("cycle", String.valueOf(cycle));
        saved.setProperty("ends-at", String.valueOf(endsAt));
        saved.setProperty("warned", String.valueOf(warned));
        saved.setProperty("first", first);
        saved.setProperty("active", String.join(",", active));
        saved.setProperty("next", String.join(",", next));
        saved.setProperty("last-used", String.join(",", lastUsed.entrySet().stream().map(entry -> entry.getKey() + ":" + entry.getValue()).toList()));
        saved.setProperty("since", String.join(",", since.entrySet().stream().map(entry -> entry.getKey() + ":" + entry.getValue()).toList()));
        saved.setProperty("rule", rule);
        SaveQueue.write(file, out -> saved.store(out, "Upgrade rotation. Use /spreeadmin rotation to change it."), reason -> Season3.saveFailed("the upgrade rotation", reason));
    }
}
