package dev.howluma.spreecore;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class KillDeathFeedback {
    private static final DustOptions ICE_BLUE = new DustOptions(Color.fromRGB(5356543), 1.35F);
    private static final DustOptions MIDNIGHT_BLUE = new DustOptions(Color.fromRGB(2116763), 1.15F);
    private final SpreeCorePlugin plugin;

    KillDeathFeedback(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    static boolean celebrate(boolean creditedPlayerKill, boolean antiFarmRewardAllowed, boolean requireStreakReward) {
        return creditedPlayerKill && (!requireStreakReward || antiFarmRewardAllowed);
    }

    static float volume(double configured) {
        return !Double.isFinite(configured) ? 0.8F : (float)Math.max(0.0, Math.min(2.0, configured));
    }

    static int ringPoints(int configured) {
        return Math.max(8, Math.min(32, configured));
    }

    public void onCreditedKill(Player killer, Player victim, boolean rewarded) {
        FileConfiguration cfg = this.plugin.getConfig();
        if (cfg.getBoolean("combat-feedback.enabled", true) && cfg.getBoolean("combat-feedback.kill.enabled", true)) {
            if (celebrate(
                killer != null && victim != null && killer != victim,
                rewarded,
                cfg.getBoolean("combat-feedback.kill.only-rewarded", false)
            )) {
                if (cfg.getBoolean("combat-feedback.kill.sounds", true)) {
                    float volume = volume(cfg.getDouble("combat-feedback.kill.volume", 0.8));
                    killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, volume, 0.93F);
                    killer.playSound(killer.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, volume * 0.85F, 1.53F);
                }

                if (cfg.getBoolean("combat-feedback.kill.particles", true)) {
                    Location origin = victim.getLocation().clone().add(0.0, 1.0, 0.0);
                    World world = origin.getWorld();
                    if (world != null) {
                        int points = ringPoints(cfg.getInt("combat-feedback.kill.ring-points", 16));

                        for (int i = 0; i < points; i++) {
                            double angle = (Math.PI * 2) * i / points;
                            double x = Math.cos(angle);
                            double z = Math.sin(angle);
                            world.spawnParticle(
                                Particle.DUST, origin.clone().add(x * 0.68, -0.25, z * 0.68), 1, 0.0, 0.0, 0.0, 0.0, ICE_BLUE
                            );
                            world.spawnParticle(
                                Particle.DUST,
                                origin.clone().add(x * 1.08, 0.12, z * 1.08),
                                1,
                                0.0,
                                0.0,
                                0.0,
                                0.0,
                                MIDNIGHT_BLUE
                            );
                        }

                        world.spawnParticle(Particle.SOUL_FIRE_FLAME, origin, 12, 0.38, 0.46, 0.38, 0.025);
                        world.spawnParticle(Particle.END_ROD, origin.clone().add(0.0, 0.4, 0.0), 8, 0.3, 0.36, 0.3, 0.035);
                    }
                }
            }
        }
    }

    public void onDeath(Player victim) {
        FileConfiguration cfg = this.plugin.getConfig();
        if (victim != null
            && cfg.getBoolean("combat-feedback.enabled", true)
            && cfg.getBoolean("combat-feedback.death.enabled", true)
            && cfg.getBoolean("combat-feedback.death.sounds", true)) {
            float volume = volume(cfg.getDouble("combat-feedback.death.volume", 1.3));
            victim.playSound(victim.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, volume, 0.63F);
            victim.playSound(victim.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, volume * 0.9F, 0.85F);
        }
    }
}
