package dev.howluma.spreecore;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/**
 * The story lines on items and in chat. The story page itself is in help.yml.
 * lore.yml remembers which first-time messages were already shown. /start and /spreelaunch reset clear it.
 */
public final class SpreeLore {
    static final String START = "The last seal has broken. Spree is awake.";
    static final String GRACE_END = "Mercy is over. Power belongs to whoever takes it.";
    static final String FREEZE_START = "Power stands still. No one rises, no one falls.";
    static final String FREEZE_END = "Power moves again. Take it.";
    static final String DRAGON_START = "The first to claim Spree wakes. The Spreebreaker will not share it.";
    static final String DRAGON_END = "The Spreebreaker has fallen. Her power is yours to fight over.";
    static final String KILL_AT_LIMIT = "You can hold no more. The rest falls as Fate.";
    private static final String FIRST_SPREE = "This is Spree. This is power. You will want more.";
    private static final String NO_SPREE = "Your Spree is gone. Your desire for it is not.";

    static final List<String> SPREE = item("A piece of someone's power. Yours now.");
    static final List<String> CRAFTED = item("Power made by hand, for those who won't wait to take it.");
    static final List<String> SIGIL = item("More than anyone could hold. Nothing written is final.");
    static final List<String> DRAGON_EGG = item("The first power sleeps inside. Everyone wants it.");
    private static final Map<String, List<String>> LEGENDARIES = Map.ofEntries(
        Map.entry("tundra", item("Its champion conquered the north, and had no one left to rule.")),
        Map.entry("butcherer", item("It paid for every victory in blood, and never its own for long.")),
        Map.entry("stormbreaker", item("The storm took its champion. The thunder still answers.")),
        Map.entry("aquafier", item("The tide carried its champion out. Only the blade came back.")),
        Map.entry("darkheart", item("It binds the souls it cuts. Its champion's was the first.")),
        Map.entry("hailstorm", item("Winter, taught to aim.")),
        Map.entry("bloodsbane", item("Every wound it gives remembers the last.")),
        Map.entry("deadpoint", item("Its champion never took a step back.")),
        Map.entry("faultline", item("The Dragon swallowed its champion. The ground still shakes.")),
        Map.entry("parallax", item("Its champion saw every death coming but one.")),
        Map.entry("crescendo", item("The song was never finished.")),
        Map.entry("flicker", item("No one saw its champion fall. No one saw its champion at all."))
    );
    private static final int LINE_LENGTH = 44;
    private static SpreeLore instance;

    private final SpreeCorePlugin plugin;
    private final File file;
    private final Set<String> gainedSpree = new HashSet<>();
    private final Set<String> reachedLimit = new HashSet<>();
    private final Set<String> ownedLegendaries = new HashSet<>();
    /** Whether anyone on the server took Spree with a kill. */
    private boolean spreeTaken;

    private SpreeLore(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "lore.yml");
    }

    static void install(SpreeCorePlugin plugin) {
        SpreeLore lore = new SpreeLore(plugin);
        if (lore.file.exists()) {
            YamlConfiguration data = YamlConfiguration.loadConfiguration(lore.file);
            lore.gainedSpree.addAll(data.getStringList("gained-spree"));
            lore.reachedLimit.addAll(data.getStringList("reached-limit"));
            lore.ownedLegendaries.addAll(data.getStringList("owned-legendaries"));
            lore.spreeTaken = data.getBoolean("spree-taken");
        } else {
            // What happened before this version is not a first time any more.
            for (PlayerDataStore.Profile profile : plugin.data().all()) {
                int best = Math.max(profile.best, profile.streak);
                if (best > 0) {
                    lore.gainedSpree.add(profile.id.toString());
                }

                if (best >= plugin.streaks().cap()) {
                    lore.reachedLimit.add(profile.id.toString());
                }
            }

            lore.spreeTaken = plugin.data().all().stream().anyMatch(profile -> profile.kills > 0);
            lore.ownedLegendaries.addAll(PublicLegendaryCatalog.held(plugin));
            lore.save();
        }

        instance = lore;
    }

    static void shutdown() {
        instance = null;
    }

    /** Makes every first-time message possible again. Spree and legendaries that players have now do not count as new. */
    static void newSeason() {
        if (instance != null) {
            instance.gainedSpree.clear();
            instance.reachedLimit.clear();
            instance.ownedLegendaries.clear();
            instance.spreeTaken = false;
            instance.save();
        }
    }

    /** Story text in gray italics. Text that is too long for one tooltip line is split after a sentence or a comma. */
    private static List<String> item(String text) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String part : text.split("(?<=[.,]) ")) {
            if (!line.isEmpty() && line.length() + 1 + part.length() > LINE_LENGTH) {
                lines.add(chat(line));
                line = "";
            }

            line = line.isEmpty() ? part : line + " " + part;
        }

        lines.add(chat(line));
        return List.copyOf(lines);
    }

    public static List<String> legendary(String id) {
        return LEGENDARIES.getOrDefault(id, List.of());
    }

    static String chat(String text) {
        return "§7§o" + text;
    }

    static void announce(String text) {
        Bukkit.broadcastMessage(chat(text));
    }

    static void spreeChanged(Player player, int before, int now) {
        SpreeLore lore = instance;
        if (lore == null || before == now || PracticeBuilds.locked()) {
            return;
        }

        String id = player.getUniqueId().toString();
        if (now == 0) {
            lore.later(() -> player.sendMessage(chat(NO_SPREE)));
        } else if (before == 0 && lore.gainedSpree.add(id)) {
            lore.save();
            lore.later(() -> player.sendMessage(chat(FIRST_SPREE)));
        }

        if (now >= lore.plugin.streaks().cap() && before < now && lore.reachedLimit.add(id)) {
            lore.save();
            lore.later(
                () -> Bukkit.broadcastMessage(
                    "§f" + player.getName() + chat(" holds all the Spree a body can bear. No champion has ever come back from it.")
                )
            );
        }
    }

    /** Called after a kill that gave Spree. Only the first one on the server is announced. */
    static void spreeTaken(Player killer, Player victim) {
        SpreeLore lore = instance;
        if (lore != null && !lore.spreeTaken) {
            lore.spreeTaken = true;
            lore.save();
            lore.later(
                () -> Bukkit.broadcastMessage(
                    "§f"
                        + killer.getName()
                        + chat(" has taken the first Spree from ")
                        + "§f"
                        + victim.getName()
                        + chat(". Now everyone knows what it is worth.")
                )
            );
        }
    }

    /** Called when a legendary appears in an inventory. Admins in creative mode do not use up the message. */
    static void legendaryGained(Player player, String id, String name) {
        SpreeLore lore = instance;
        if (lore != null
            && lore.plugin.isEnabled()
            && player.getGameMode() != GameMode.CREATIVE
            && player.getGameMode() != GameMode.SPECTATOR
            && lore.ownedLegendaries.add(id)) {
            lore.save();
            Bukkit.broadcastMessage(
                name + chat(" stirs. After an age asleep, it has chosen ") + "§f" + player.getName() + chat(".")
            );
        }
    }

    /** One tick later, so the line follows the message that says what happened. */
    private void later(Runnable message) {
        if (this.plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(this.plugin, message);
        }
    }

    private void save() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("gained-spree", this.gainedSpree.stream().sorted().toList());
        data.set("reached-limit", this.reachedLimit.stream().sorted().toList());
        data.set("owned-legendaries", this.ownedLegendaries.stream().sorted().toList());
        data.set("spree-taken", this.spreeTaken);

        SaveQueue.write(
            this.file.toPath(),
            out -> out.write(data.saveToString().getBytes(StandardCharsets.UTF_8)),
            error -> this.plugin.getLogger().warning("Cannot save lore.yml: " + error.getMessage())
        );
    }
}
