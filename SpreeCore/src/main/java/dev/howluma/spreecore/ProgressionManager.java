package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.entity.Player;

public final class ProgressionManager {
    private final SpreeCorePlugin plugin;

    ProgressionManager(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    private PlayerDataStore.Profile profile(Player player) {
        return this.plugin.data().get(player);
    }

    private Map<Integer, String> chosen(PlayerDataStore.Profile p, ProgressionCatalog.Kind kind) {
        return switch (kind) {
            case PRIVILEGE -> p.privilegeChoices;
            case INFUSION -> p.infusionChoices;
            case TALENT -> p.talentChoices;
            case PERK -> p.perkRolls;
        };
    }

    public String choice(Player player, ProgressionCatalog.Kind kind, int milestone) {
        return this.chosen(this.profile(player), kind).get(milestone);
    }

    public boolean active(Player var1, ProgressionCatalog.Kind var2, String var3) {
        return Season3.active(var1, var2, var3);
    }

    public boolean hasPrivilege(Player var1, String var2) {
        return Season3.privilege(var1, var2);
    }

    public boolean hasTalent(Player var1, String var2) {
        return Season3.legacyTalent(var1, var2);
    }

    public boolean hasInfusion(Player var1, String var2) {
        return Season3.infusion(var1, var2);
    }

    static boolean historicallyEarned(ProgressionCatalog.Kind kind, int level, int streak, int best) {
        return kind != null && level <= 30 && ProgressionCatalog.milestone(kind, level) && Math.max(streak, best) >= level;
    }

    public boolean milestoneUnlocked(Player player, ProgressionCatalog.Kind kind, int level) {
        PlayerDataStore.Profile p = this.profile(player);
        return historicallyEarned(kind, level, p.streak, p.best)
            || level <= 30 && ProgressionCatalog.milestone(kind, level) && this.chosen(p, kind).containsKey(level);
    }

    public int available(Player p, ProgressionCatalog.Kind kind) {
        int count = 0;

        for (int level : ProgressionCatalog.milestones(kind, this.plugin.streaks().progressionCap())) {
            if (this.milestoneUnlocked(p, kind, level) && !this.chosen(this.profile(p), kind).containsKey(level)) {
                count++;
            }
        }

        return count;
    }

    public void notifyMilestones(Player var1, int var2, int var3) {
        Season3.notifyGain(var1, var2, var3);
    }

    private Set<String> pickedExcept(PlayerDataStore.Profile p, ProgressionCatalog.Kind kind, int excludedLevel) {
        Set<String> used = new HashSet<>();

        for (Entry<Integer, String> e : this.chosen(p, kind).entrySet()) {
            if (e.getKey() != excludedLevel) {
                used.add(e.getValue());
            }
        }

        return used;
    }

    private List<String> buildTalentOffers(PlayerDataStore.Profile p, int level, String old) {
        Set<String> excluded = this.pickedExcept(p, ProgressionCatalog.Kind.TALENT, level);
        if (old != null) {
            excluded.add(old);
        }

        List<String> pool = new ArrayList<>();

        for (ProgressionCatalog.Option option : ProgressionCatalog.TALENTS) {
            if (!excluded.contains(option.id())) {
                pool.add(option.id());
            }
        }

        Collections.shuffle(pool, ThreadLocalRandom.current());
        return List.copyOf(pool.subList(0, Math.min(3, pool.size())));
    }

    public List<String> talentOffers(Player player, int level) {
        PlayerDataStore.Profile p = this.profile(player);
        if (this.milestoneUnlocked(player, ProgressionCatalog.Kind.TALENT, level) && !p.talentChoices.containsKey(level)) {
            List<String> old = p.talentOffers.get(level);
            if (old == null) {
                List<String> offers = this.buildTalentOffers(p, level, null);
                p.talentOffers.put(level, offers);
                this.plugin.data().dirty();
                return offers;
            } else {
                Set<String> chosen = this.pickedExcept(p, ProgressionCatalog.Kind.TALENT, level);
                return old.stream().filter(id -> !chosen.contains(id)).toList();
            }
        } else {
            return List.of();
        }
    }

    public ProgressionManager.Result claim(Player var1, ProgressionCatalog.Kind var2, int var3, String var4, boolean var5) {
        return (ProgressionManager.Result)Season3.adminUnavailable();
    }

    public ProgressionManager.Result adminSet(UUID var1, ProgressionCatalog.Kind var2, int var3, String var4) {
        return (ProgressionManager.Result)Season3.adminUnavailable();
    }

    public record Result(boolean ok, String message) {
    }
}
