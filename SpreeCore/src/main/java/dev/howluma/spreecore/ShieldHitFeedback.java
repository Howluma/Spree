package dev.howluma.spreecore;

import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.plugin.java.JavaPlugin;

public final class ShieldHitFeedback implements Listener {
    private final JavaPlugin plugin;

    public ShieldHitFeedback(JavaPlugin var1) {
        this.plugin = var1;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShieldHit(EntityDamageByEntityEvent var1) {
        if (!var1.isCancelled()) {
            if (var1.getEntity() instanceof Player var2) {
                if (var1.getDamager() instanceof Player var7 && var7 != var2) {
                    if (var2.isBlocking()) {
                        if (var1.isApplicable(DamageModifier.BLOCKING)) {
                            if (!(var1.getDamage(DamageModifier.BLOCKING) >= -0.001)) {
                                FileConfiguration var8 = this.plugin.getConfig();
                                if (var8.getBoolean("combat-feedback.enabled", true)
                                    && var8.getBoolean("combat-feedback.shield-hit.enabled", true)) {
                                    float var5 = (float)Math.max(
                                        0.0, Math.min(2.0, var8.getDouble("combat-feedback.shield-hit.volume", 1.0))
                                    );
                                    float var6 = (float)Math.max(
                                        0.5, Math.min(2.0, var8.getDouble("combat-feedback.shield-hit.pitch", 0.92))
                                    );
                                    if (var5 > 0.0F) {
                                        var7.playSound(var7.getLocation(), Sound.ITEM_SHIELD_BLOCK, var5, var6);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
