package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.SoundCategory;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/** Everyone online hears a player die. The more Spree the victim had, the more dramatic it sounds. */
final class DeathSounds implements Listener {
    private static final String PATH = "combat-feedback.global-death.";
    private final SpreeCorePlugin plugin;
    private final Map<UUID, Integer> spree = new HashMap<>();

    private DeathSounds(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    static void install(SpreeCorePlugin plugin) {
        Bukkit.getPluginManager().registerEvents(new DeathSounds(plugin), plugin);
    }

    static String tier(int spree) {
        return spree >= 15 ? "at-15" : spree > 10 ? "above-10" : spree > 5 ? "above-5" : "normal";
    }

    /** Reads "sound volume pitch delay". Returns null when the line has a mistake. */
    static Cue cue(String line) {
        String[] parts = line.trim().split("\\s+");
        try {
            float volume = parts.length > 1 ? Float.parseFloat(parts[1]) : 1.0F;
            float pitch = parts.length > 2 ? Float.parseFloat(parts[2]) : 1.0F;
            int delay = parts.length > 3 ? Integer.parseInt(parts[3]) : 0;
            return parts[0].matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+") && Float.isFinite(volume) && Float.isFinite(pitch)
                ? new Cue(parts[0], Math.max(0.0F, Math.min(4.0F, volume)), Math.max(0.5F, Math.min(2.0F, pitch)), Math.max(0, Math.min(200, delay)))
                : null;
        } catch (NumberFormatException error) {
            return null;
        }
    }

    /** Before the death takes half of the Spree away. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void before(PlayerDeathEvent event) {
        this.spree.put(event.getEntity().getUniqueId(), this.plugin.streaks().streak(event.getEntity()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void died(PlayerDeathEvent event) {
        Integer had = this.spree.remove(event.getEntity().getUniqueId());
        FileConfiguration config = this.plugin.getConfig();
        if (had == null || event.isCancelled() || !config.getBoolean(PATH + "enabled", true)) {
            return;
        }

        float volume = (float)Math.max(0.0, Math.min(2.0, config.getDouble(PATH + "volume", 1.0)));
        List<Cue> cues = new ArrayList<>();
        for (String line : config.getStringList(PATH + "sounds." + tier(had))) {
            Cue cue = cue(line);
            if (cue == null) {
                this.plugin.getLogger().warning("Ignoring death sound with a mistake: " + line);
            } else {
                cues.add(cue);
            }
        }

        for (Cue cue : cues) {
            if (cue.delay() == 0) {
                play(cue, volume);
            } else {
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> play(cue, volume), cue.delay());
            }
        }
    }

    private static void play(Cue cue, float volume) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), cue.sound(), SoundCategory.PLAYERS, cue.volume() * volume, cue.pitch());
        }
    }

    record Cue(String sound, float volume, float pitch, int delay) {
    }
}
