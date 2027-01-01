package dev.howluma.spreecore;

import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class BloodHitFeedback1866 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.BloodFeedback");
    private static final Set<String> WARNED = new HashSet<>();
    private static final DustOptions CRIMSON = new DustOptions(Color.fromRGB(224, 24, 55), 1.75F);
    private static final DustOptions LIGHT = new DustOptions(Color.fromRGB(255, 210, 210), 1.35F);
    private static final DustOptions ECHO = new DustOptions(Color.fromRGB(255, 80, 122), 1.55F);

    private BloodHitFeedback1866() {
    }

    public static void cleaveHit(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            LegendaryFx216.entity(var0, "blood_butcher_cleave");
            if (var0 instanceof LivingEntity var2 && var1 instanceof Player var3) {
                try {
                    Location var4 = var2.getLocation().add(0.0, Math.min(1.05, var2.getHeight() * 0.6), 0.0);
                    Vector var5 = side(var3.getLocation(), var4);
                    slash(var4, var5, 0.8, CRIMSON, LIGHT);
                    ring(var4, 0.72, 24, CRIMSON);
                    World var6 = var4.getWorld();
                    OwnParticles.spawn(var6, Particle.SWEEP_ATTACK, var4, 2, 0.25, 0.18, 0.25, 0.0);
                    OwnParticles.spawn(var6, Particle.CRIT, var4, 20, 0.36, 0.48, 0.36, 0.16);
                    OwnParticles.spawn(var6, Particle.DAMAGE_INDICATOR, var4, 10, 0.3, 0.35, 0.3, 0.1);
                    var6.playSound(var4, "minecraft:entity.player.attack.crit", 1.15F, 0.65F);
                    var6.playSound(var4, "minecraft:entity.player.attack.strong", 0.95F, 0.8F);
                    var3.playSound(var3.getLocation(), "minecraft:entity.arrow.hit_player", 0.85F, 1.35F);
                    if (var2 instanceof Player var7) {
                        Text.action(var7, "&4&lCRIMSON CLEAVE &8| &cHit!");
                    }
                } catch (RuntimeException | LinkageError var8) {
                    warn("Cleave hit effects", var8);
                }
            }
        }
    }

    public static void echoHit(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            if (var1 instanceof LivingEntity var2 && var0 instanceof Player var3) {
                try {
                    Location var4 = var2.getLocation().add(0.0, Math.min(1.05, var2.getHeight() * 0.6), 0.0);
                    Vector var5 = side(var3.getLocation(), var4);
                    slash(var4, var5, 0.68, ECHO, LIGHT);
                    ring(var4.clone().add(0.0, -0.38, 0.0), 0.8, 22, ECHO);
                    ring(var4.clone().add(0.0, 0.38, 0.0), 0.65, 20, LIGHT);
                    OwnParticles.spawn(var4.getWorld(), Particle.SWEEP_ATTACK, var4, 1, 0.0, 0.0, 0.0, 0.0);
                    OwnParticles.spawn(var4.getWorld(), Particle.CRIT, var4, 16, 0.4, 0.5, 0.4, 0.12);
                    var4.getWorld().playSound(var4, "minecraft:block.amethyst_block.break", 0.75F, 0.75F);
                    var3.playSound(var3.getLocation(), "minecraft:block.note_block.chime", 0.65F, 1.55F);
                    Bukkit.getScheduler().runTaskLater(JavaPlugin.getProvidingPlugin(BloodHitFeedback1866.class), OwnParticles.carry(() -> {
                        try {
                            ring(var4, 1.02, 28, ECHO);
                            slash(var4, var5, 0.82, LIGHT, ECHO);
                        } catch (RuntimeException | LinkageError var3x) {
                            warn("Echo afterimage", var3x);
                        }
                    }), 3L);
                } catch (RuntimeException | LinkageError var6) {
                    warn("Echo hit effects", var6);
                }
            }
        }
    }

    private static Vector side(Location var0, Location var1) {
        Vector var2 = var1.toVector().subtract(var0.toVector()).setY(0);
        if (var2.lengthSquared() < 1.0E-6) {
            return new Vector(1, 0, 0);
        }

        var2.normalize();
        return new Vector(-var2.getZ(), 0.0, var2.getX());
    }

    private static void slash(Location var0, Vector var1, double var2, DustOptions var4, DustOptions var5) {
        for (byte var6 = -1; var6 <= 1; var6 += 2) {
            for (int var7 = 0; var7 <= 12; var7++) {
                double var8 = (var7 - 6) / 6.0;
                Location var10 = var0.clone().add(var1.clone().multiply(var8 * var2)).add(0.0, var6 * var8 * 0.67, 0.0);
                OwnParticles.spawn(var0.getWorld(), Particle.DUST, var10, 2, 0.015, 0.015, 0.015, 0.0, var7 % 3 == 0 ? var5 : var4);
            }
        }
    }

    private static void ring(Location var0, double var1, int var3, DustOptions var4) {
        for (int var5 = 0; var5 < var3; var5++) {
            double var6 = (Math.PI * 2) * var5 / var3;
            Location var8 = var0.clone().add(Math.cos(var6) * var1, 0.0, Math.sin(var6) * var1);
            OwnParticles.spawn(var0.getWorld(), Particle.DUST, var8, 1, 0.0, 0.0, 0.0, 0.0, var4);
        }
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.warning(var0 + ": " + var1);
        }
    }
}
