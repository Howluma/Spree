package dev.howluma.spreecore;

import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlayerDataStore {
    private final JavaPlugin plugin;
    private final File file;
    private final Map<UUID, PlayerDataStore.Profile> players = new HashMap<>();
    private volatile boolean dirty;

    public PlayerDataStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "season3-players.properties");
        this.load();
    }

    public PlayerDataStore.Profile get(UUID id) {
        return this.players.computeIfAbsent(id, key -> {
            this.dirty = true;
            return new PlayerDataStore.Profile(key);
        });
    }

    public PlayerDataStore.Profile get(OfflinePlayer player) {
        PlayerDataStore.Profile p = this.get(player.getUniqueId());
        if (player.getName() != null && !player.getName().equals(p.name)) {
            p.name = player.getName();
            this.dirty = true;
        }

        return p;
    }

    public Collection<PlayerDataStore.Profile> all() {
        return Collections.unmodifiableCollection(this.players.values());
    }

    public void dirty() {
        this.dirty = true;
    }

    public void load() {
        CleanProfiles.load(this.file, this.players);
        this.dirty = false;
    }

    public void save() {
        if (this.dirty) {
            this.dirty = false;
            CleanProfiles.save(this.file, this.players, reason -> {
                this.dirty = true;
                Season3.saveFailed("core profiles", reason);
            });
        }
    }

    public List<PlayerDataStore.Profile> leaders(int amount) {
        return this.players
            .values()
            .stream()
            .sorted(
                Comparator.<PlayerDataStore.Profile>comparingInt(p -> p.streak)
                    .reversed()
                    .thenComparing(p -> p.name, String.CASE_INSENSITIVE_ORDER)
            )
            .limit(amount)
            .toList();
    }

    public static final class Profile {
        public final UUID id;
        public String name = "Unknown";
        public int streak;
        public int best;
        public int kills;
        public int deaths;
        public int ended;
        public boolean hideHud;
        /** Set with /spree particles. See OwnParticles. */
        public boolean hideOwnParticles;
        public UUID revengeAgainst;
        public final Map<UUID, Long> recentVictims = new HashMap<>();
        public long lastDeath;
        /** Deaths since this player last killed someone or lost upgrades. See DeathPenalty. */
        public int deathsWithoutKill;
        /** Set by admins: this player never gives Spree to others. */
        public boolean givesNoSpree;
        /** 0 while the player wears armor. */
        public transient long unarmoredSince;
        public final Map<Integer, String> perkRolls = new TreeMap<>();
        public final Map<Integer, String> privilegeChoices = new TreeMap<>();
        public final Map<Integer, String> talentChoices = new TreeMap<>();
        public final Map<Integer, String> infusionChoices = new TreeMap<>();
        public final Map<Integer, List<String>> talentOffers = new TreeMap<>();
        public final Set<Integer> retiredTalentMilestones = new TreeSet<>();
        public final Map<String, Long> talentCooldowns = new HashMap<>();
        public double durabilityCredit;
        public double experienceCredit;
        public int craftedBalance;
        public transient int lastCraftedLoss;

        Profile(UUID id) {
            this.id = id;
        }
    }
}
