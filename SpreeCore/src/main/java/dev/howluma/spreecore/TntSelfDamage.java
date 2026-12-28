package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.projectiles.ProjectileSource;

public final class TntSelfDamage {
    static final String KEY = "combat.tnt.igniter-self-damage-multiplier";
    private static final NamespacedKey DETONATOR = new NamespacedKey("spreecore", "tnt_detonator");

    private TntSelfDamage() {
    }

    static List<String> combatSettings(List<String> var0) {
        ArrayList var1 = new ArrayList(var0);
        if (!var1.contains("combat.tnt.igniter-self-damage-multiplier")) {
            var1.add("combat.tnt.igniter-self-damage-multiplier");
        }

        return List.copyOf(var1);
    }

    static UUID playerOwner(Entity var0, int var1) {
        if (var1 > 4 || var0 == null) {
            return null;
        } else if (var0 instanceof Player var2) {
            return var2.getUniqueId();
        } else {
            ProjectileSource var5;
            if (var0 instanceof Projectile var3 && (var5 = var3.getShooter()) instanceof Player) {
                Player var4 = (Player)var5;
                return var4.getUniqueId();
            } else if (!(var0 instanceof TNTPrimed var6)) {
                return null;
            } else {
                String var7 = var6.getPersistentDataContainer().get(DETONATOR, PersistentDataType.STRING);
                if (var7 != null) {
                    try {
                        return UUID.fromString(var7);
                    } catch (IllegalArgumentException var8) {
                    }
                }

                return playerOwner(var6.getSource(), var1 + 1);
            }
        }
    }

    static UUID igniter(EntityDamageEvent var0) {
        if (var0.getCause() != DamageCause.ENTITY_EXPLOSION && var0.getCause() != DamageCause.BLOCK_EXPLOSION) {
            return null;
        }

        DamageSource var1 = var0.getDamageSource();
        TNTPrimed var9;
        if ((var0 instanceof EntityDamageByEntityEvent var3 ? var3.getDamager() : null) instanceof TNTPrimed var5) {
            var9 = var5;
        } else {
            Entity var7;
            if (var1 != null && (var7 = var1.getDirectEntity()) instanceof TNTPrimed) {
                TNTPrimed var6 = (TNTPrimed)var7;
                var9 = var6;
            } else {
                var9 = null;
            }
        }

        TNTPrimed var4 = var9;
        if (var4 == null) {
            return null;
        }

        UUID var8 = playerOwner(var4, 0);
        return var8 == null && var1 != null ? playerOwner(var1.getCausingEntity(), 0) : var8;
    }

    static double multiplier(EntityDamageEvent var0) {
        Entity var2;
        if (!var0.isCancelled() && (var2 = var0.getEntity()) instanceof Player) {
            Player var1 = (Player)var2;
            Object var4 = Season3.plugin;
            if (Season3.plugin instanceof JavaPlugin) {
                JavaPlugin var3 = (JavaPlugin)var4;
                if (var3.getConfig().getBoolean("combat.tnt.enabled", true)) {
                    UUID var5 = igniter(var0);
                    if (var5 != null && var5.equals(var1.getUniqueId())) {
                        double var6 = var3.getConfig().getDouble("combat.tnt.igniter-self-damage-multiplier", 0.5);
                        return Double.isFinite(var6) ? Math.max(0.0, Math.min(1.0, var6)) : 0.5;
                    }

                    return 1.0;
                }
            }
        }

        return 1.0;
    }
}
