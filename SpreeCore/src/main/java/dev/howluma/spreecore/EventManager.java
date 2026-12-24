package dev.howluma.spreecore;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

public final class EventManager implements Listener {
    private final SpreeCorePlugin plugin;
    private final File file;
    private final NamespacedKey compassKey;
    private final Map<UUID, UUID> huntTargets = new HashMap<>();
    private final Map<UUID, Location> previousCompassTargets = new HashMap<>();
    private final Map<UUID, Integer> raceKills = new HashMap<>();
    private EventManager.Mode mode = EventManager.Mode.NONE;
    private EventManager.Timed timed = EventManager.Timed.NONE;
    private long timedEnds;
    private long freezeEnds;
    private boolean locator;
    private boolean bloodsBane;
    private UUID juggernaut;

    EventManager(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "events.yml");
        this.compassKey = new NamespacedKey(plugin, "event_compass");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(this.file);

        try {
            this.mode = EventManager.Mode.valueOf(y.getString("compass-mode", "NONE"));
        } catch (IllegalArgumentException var10) {
        }

        try {
            this.timed = EventManager.Timed.valueOf(y.getString("timed-event", "NONE"));
        } catch (IllegalArgumentException var9) {
        }

        this.timedEnds = y.getLong("timed-ends");
        this.freezeEnds = Math.max(0L, y.getLong("streak-freeze-ends", 0L));
        if (this.freezeEnds <= System.currentTimeMillis()) {
            this.freezeEnds = 0L;
        }

        if (this.timed == EventManager.Timed.SURGE) {
            this.timed = EventManager.Timed.NONE;
            this.timedEnds = 0L;
        }

        this.locator = y.getBoolean("locator");
        this.bloodsBane = y.getBoolean("bloodsbane");

        try {
            this.juggernaut = UUID.fromString(y.getString("juggernaut", ""));
        } catch (IllegalArgumentException var8) {
        }

        for (String key : y.getStringList("hunt-targets")) {
            String[] parts = key.split(":", 2);
            if (parts.length == 2) {
                try {
                    this.huntTargets.put(UUID.fromString(parts[0]), UUID.fromString(parts[1]));
                } catch (IllegalArgumentException var7) {
                }
            }
        }

        this.mode = EventManager.Mode.NONE;
        this.timed = EventManager.Timed.NONE;
        this.timedEnds = 0L;
        this.huntTargets.clear();
        this.raceKills.clear();
        this.previousCompassTargets.clear();
        this.juggernaut = null;
    }

    public EventManager.Mode mode() {
        return this.mode;
    }

    public EventManager.Timed timed() {
        return this.timed;
    }

    public boolean bloodsBaneEnabled() {
        return this.bloodsBane;
    }

    public boolean locatorEnabled() {
        return this.locator;
    }

    public boolean isJuggernaut(Player var1) {
        return false;
    }

    public UUID juggernaut() {
        return this.juggernaut;
    }

    public int timedSecondsRemaining() {
        return this.timed == EventManager.Timed.NONE
            ? 0
            : (int)Math.max(0L, (this.timedEnds - System.currentTimeMillis() + 999L) / 1000L);
    }

    public boolean freezeActive() {
        return PracticeBuilds.locked() ? true : StreakFreezeMath.active(this.freezeEnds, System.currentTimeMillis());
    }

    public long freezeSecondsRemaining() {
        return StreakFreezeMath.secondsRemaining(this.freezeEnds, System.currentTimeMillis());
    }

    public String freezeRemainingText() {
        return PracticeBuilds.locked() ? "practice build mode" : StreakFreezeMath.format(this.freezeSecondsRemaining());
    }

    public void startFreeze(long seconds) {
        boolean running = this.freezeActive();
        this.freezeEnds = StreakFreezeMath.endAt(System.currentTimeMillis(), seconds);
        this.persist();
        Bukkit.broadcastMessage(
            Text.c(
                "&9&lSPREE FREEZE &7| &bSpree gains and losses paused for &f"
                    + StreakFreezeMath.format(seconds)
                    + "&b. &7PvP and other gameplay continue."
            )
        );
        if (!running) {
            SpreeLore.announce(SpreeLore.FREEZE_START);
        }
    }

    public void stopFreeze() {
        if (this.freezeEnds > 0L) {
            this.freezeEnds = 0L;
            this.persist();
            Bukkit.broadcastMessage(Text.c("&9&lSPREE FREEZE &7| &aEnded. &7Spree gains and losses resumed."));
            SpreeLore.announce(SpreeLore.FREEZE_END);
        }
    }

    private void persist() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("compass-mode", this.mode.name());
        y.set("timed-event", this.timed.name());
        y.set("timed-ends", this.timedEnds);
        y.set("streak-freeze-ends", this.freezeEnds);
        y.set("locator", this.locator);
        y.set("bloodsbane", this.bloodsBane);
        y.set("juggernaut", this.juggernaut == null ? null : this.juggernaut.toString());
        y.set("hunt-targets", this.huntTargets.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).toList());

        try {
            y.save(this.file);
        } catch (IOException ex) {
            this.plugin.getLogger().severe("Could not save event state: " + ex.getMessage());
        }
    }

    public boolean setMode(EventManager.Mode var1) {
        return false;
    }

    private void stopCompasses() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            this.stripCompasses(p);
            Location old = this.previousCompassTargets.get(p.getUniqueId());
            if (old != null && old.getWorld() != null && p.getWorld().equals(old.getWorld())) {
                p.setCompassTarget(old);
            }
        }

        this.previousCompassTargets.clear();
        this.huntTargets.clear();
        this.juggernaut = null;
    }

    private boolean eventCompass(ItemStack item) {
        if (item == null || item.getType() != Material.COMPASS || !item.hasItemMeta()) {
            return false;
        }

        if (item.getItemMeta().getPersistentDataContainer().has(this.compassKey)) {
            return true;
        }

        List<String> lore = item.getItemMeta().getLore();
        return lore != null && lore.stream().anyMatch(line -> {
            String raw = ChatColor.stripColor(line);
            return raw.contains("Relic: Hunt Compass") || raw.contains("Relic: Juggernaut Compass");
        });
    }

    private void stripCompasses(Player p) {
        ItemStack[] items = p.getInventory().getContents();
        boolean changed = false;

        for (int i = 0; i < items.length; i++) {
            if (this.eventCompass(items[i])) {
                items[i] = null;
                changed = true;
            }
        }

        if (changed) {
            p.getInventory().setContents(items);
        }
    }

    public void setLocator(boolean value) {
        this.locator = value;

        for (World world : Bukkit.getWorlds()) {
            world.setGameRule(GameRules.LOCATOR_BAR, value);
        }

        Bukkit.broadcastMessage(Text.c("&9&lSPREE &7Locator bar " + (value ? "&aON" : "&cOFF")));
        this.persist();
    }

    public void setBloodsBane(boolean value) {
        this.bloodsBane = value;
        Bukkit.broadcastMessage(Text.c("&4&lBLOOD'S BANE &7auto-award " + (value ? "&aON" : "&cOFF")));
        this.persist();
        this.plugin.legendaries().syncBloodsBane();
    }

    public void setTimed(EventManager.Timed var1) {
    }

    public int timedKillBonus() {
        return 0;
    }

    public double cooldownMultiplier(Player var1) {
        return 1.0;
    }

    public void handleKill(Player var1, Player var2, boolean var3) {
    }

    public void tick() {
        if (this.freezeEnds > 0L && !this.freezeActive()) {
            this.stopFreeze();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void death(PlayerDeathEvent var1) {
        var1.getDrops().removeIf(this::eventCompass);
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.stripCompasses(p), 2L);
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent event) {
        Player p = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.stripCompasses(p), 2L);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        this.huntTargets.remove(event.getPlayer().getUniqueId());
        this.previousCompassTargets.remove(event.getPlayer().getUniqueId());
        this.persist();
    }

    public void drop(PlayerDropItemEvent var1) {
    }

    public void pickup(EntityPickupItemEvent var1) {
    }

    public void shutdown() {
        this.persist();

        for (Player p : Bukkit.getOnlinePlayers()) {
            Location old = this.previousCompassTargets.get(p.getUniqueId());
            if (old != null && p.getWorld().equals(old.getWorld())) {
                p.setCompassTarget(old);
            }
        }
    }

    public enum Mode {
        NONE,
        HUNT,
        JUGGERNAUT;
    }

    public enum Timed {
        NONE,
        BLOODMOON,
        SURGE,
        CHAOS,
        RACE;
    }
}
