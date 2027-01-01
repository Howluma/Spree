package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

final class MilestoneEffects {
    private static final int DURATION_TICKS = 260;
    private static final int REFRESH_AT_TICKS = 100;
    private final SpreeCorePlugin plugin;
    private final Map<UUID, Map<PotionEffectType, Integer>> owned = new HashMap<>();

    MilestoneEffects(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    static boolean unlocked(int var0, int var1) {
        return false;
    }

    void refresh(Player var1, int var2, boolean var3) {
        ProgressionManager var4 = this.plugin.progression();
        this.maintain(var1, PotionEffectType.WEAVING, 0, var4.hasInfusion(var1, "weaving"));
        this.maintain(var1, PotionEffectType.SPEED, 0, var4.hasInfusion(var1, "speed"));
        this.maintain(var1, PotionEffectType.HASTE, 0, var4.hasInfusion(var1, "haste"));
        this.maintain(var1, PotionEffectType.REGENERATION, 0, var4.hasInfusion(var1, "regeneration"));
        this.maintain(var1, PotionEffectType.LUCK, 4, var4.hasInfusion(var1, "luck"));
        this.maintain(var1, PotionEffectType.HERO_OF_THE_VILLAGE, 9, var4.hasInfusion(var1, "hero"));
        Season3.clearLegacyGlow(var1);
    }

    private void maintain(Player player, PotionEffectType type, int amplifier, boolean enabled) {
        amplifier = AbilityBalance.amplifier(type, amplifier);
        UUID id = player.getUniqueId();
        Map<PotionEffectType, Integer> perPlayer = this.owned.get(id);
        Integer previous = perPlayer == null ? null : perPlayer.get(type);
        PotionEffect current = player.getPotionEffect(type);
        if (!enabled) {
            if (previous != null && looksOwned(current, previous)) {
                player.removePotionEffect(type);
            }

            this.forget(id, type);
        } else {
            if (current != null) {
                if (current.getAmplifier() > amplifier) {
                    this.forget(id, type);
                    return;
                }

                if (current.getAmplifier() == amplifier) {
                    if (previous == null || !looksOwned(current, previous)) {
                        this.forget(id, type);
                        return;
                    }

                    if (current.getDuration() > 100) {
                        return;
                    }
                }
            }

            player.addPotionEffect(new PotionEffect(type, 260, amplifier, true, false, false), true);
            this.owned.computeIfAbsent(id, ignored -> new HashMap<>()).put(type, amplifier);
        }
    }

    private static boolean looksOwned(PotionEffect effect, int amplifier) {
        return effect != null
            && effect.getAmplifier() == amplifier
            && effect.isAmbient()
            && !effect.hasParticles()
            && !effect.hasIcon()
            && effect.getDuration() > 0
            && effect.getDuration() <= 260;
    }

    private void forget(UUID id, PotionEffectType type) {
        Map<PotionEffectType, Integer> perPlayer = this.owned.get(id);
        if (perPlayer != null) {
            perPlayer.remove(type);
            if (perPlayer.isEmpty()) {
                this.owned.remove(id);
            }
        }
    }

    void clear(Player player) {
        SpreeUi20.releaseGlow(player);
        Map<PotionEffectType, Integer> perPlayer = this.owned.remove(player.getUniqueId());
        if (perPlayer != null) {
            for (Entry<PotionEffectType, Integer> entry : perPlayer.entrySet()) {
                if (looksOwned(player.getPotionEffect(entry.getKey()), entry.getValue())) {
                    player.removePotionEffect(entry.getKey());
                }
            }
        }
    }
}
