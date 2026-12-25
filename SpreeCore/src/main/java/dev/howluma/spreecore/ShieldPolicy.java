package dev.howluma.spreecore;

import io.papermc.paper.event.player.PlayerItemCooldownEvent;
import io.papermc.paper.event.player.PlayerItemGroupCooldownEvent;
import io.papermc.paper.event.player.PlayerShieldDisableEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.plugin.java.JavaPlugin;

public final class ShieldPolicy {
    static final String KEY = "combat.shield-stuns.enabled";
    static final String DISABLE_KEY = "combat.shield-disables.enabled";
    static final String DELAY_KEY = "combat.shield-stuns.followup-delay-ticks";
    static final NamespacedKey SHIELD_GROUP = NamespacedKey.minecraft("shield");
    private static final Map<UUID, ShieldPolicy.Disable> RECENT = new HashMap<>();

    private ShieldPolicy() {
    }

    static JavaPlugin smpCore() {
        return Bukkit.getPluginManager().getPlugin("SMPCore") instanceof JavaPlugin var1 && var1.isEnabled() ? var1 : null;
    }

    static boolean enabled() {
        Object var1 = Season3.plugin;
        if (Season3.plugin instanceof JavaPlugin) {
            JavaPlugin var0 = (JavaPlugin)var1;
            if (var0.getConfig().getBoolean("combat.shield-disables.enabled", true)) {
                JavaPlugin var2 = smpCore();
                if (var2 != null) {
                    Object var3 = var2.getConfig().get("rules.shield_cooldown");
                    if (Boolean.FALSE.equals(var3) || var3 instanceof Number var4 && var4.doubleValue() <= 0.0) {
                        return false;
                    }
                }

                return true;
            }
        }

        return false;
    }

    static boolean stunsAllowed() {
        Object var1 = Season3.plugin;
        if (Season3.plugin instanceof JavaPlugin) {
            JavaPlugin var0 = (JavaPlugin)var1;
            if (var0.getConfig().getBoolean("combat.shield-stuns.enabled", false)) {
                JavaPlugin var2 = smpCore();
                if (var2 != null
                    && Boolean.FALSE.equals(var2.getConfig().get("shield_tweaks.skip-vanilla-damage-tick-when-shield-blocked"))
                    )
                 {
                    return false;
                }

                return true;
            }
        }

        return false;
    }

    static int followupTicks() {
        Object var1 = Season3.plugin;
        int var10000;
        if (Season3.plugin instanceof JavaPlugin) {
            JavaPlugin var0 = (JavaPlugin)var1;
            var10000 = Math.max(1, Math.min(20, var0.getConfig().getInt("combat.shield-stuns.followup-delay-ticks", 5)));
        } else {
            var10000 = 5;
        }

        return var10000;
    }

    static boolean proc(Object var0, String var1, int var2) {
        return enabled() && Season3.proc(var0, var1, var2);
    }

    static boolean ready(Object var0, String var1) {
        return enabled() && Season3.ready(var0, var1);
    }

    static void cancelNative(PlayerShieldDisableEvent var0) {
        if (!enabled()) {
            var0.setCancelled(true);
        }
    }

    static void cancelCooldown(PlayerItemGroupCooldownEvent var0) {
        if (var0.getCooldown() > 0) {
            boolean var1 = SHIELD_GROUP.equals(var0.getCooldownGroup())
                || var0 instanceof PlayerItemCooldownEvent var2 && var2.getType() == Material.SHIELD;
            if (var1 && !enabled()) {
                var0.setCancelled(true);
            }
        }
    }

    static void recordDisable(PlayerShieldDisableEvent var0) {
        Entity var2;
        if (!var0.isCancelled()
            && var0.getCooldown() > 0
            && enabled()
            && !stunsAllowed()
            && (var2 = var0.getDamager()) instanceof Player) {
            Player var1 = (Player)var2;
            Player var3 = var0.getPlayer();
            if (!var3.getUniqueId().equals(var1.getUniqueId()) && var3.getWorld() == var1.getWorld()) {
                RECENT.put(
                    var3.getUniqueId(), new ShieldPolicy.Disable(var1.getUniqueId(), var3.getWorld(), Bukkit.getCurrentTick())
                );
            }
        }
    }

    static void preventFollowup(EntityDamageByEntityEvent var0) {
        Entity var2;
        if ((var2 = var0.getDamager()) instanceof Player) {
            Player var1 = (Player)var2;
            Entity var4;
            if ((var4 = var0.getEntity()) instanceof Player) {
                Player var3 = (Player)var4;
                if (var0.getCause() != DamageCause.ENTITY_ATTACK && var0.getCause() != DamageCause.ENTITY_SWEEP_ATTACK) {
                    return;
                }

                ShieldPolicy.Disable var5 = RECENT.get(var3.getUniqueId());
                if (var5 == null) {
                    return;
                }

                int var6 = Bukkit.getCurrentTick() - var5.tick();
                if (var6 >= 0 && var6 < followupTicks()) {
                    if (!stunsAllowed()
                        && var5.attacker().equals(var1.getUniqueId())
                        && var3.getWorld() == var5.world()
                        && var1.getWorld() == var5.world()
                        && var3.hasCooldown(Material.SHIELD)) {
                        var0.setCancelled(true);
                    }

                    return;
                }

                RECENT.remove(var3.getUniqueId());
                return;
            }
        }
    }

    static void prune() {
        int var0 = Bukkit.getCurrentTick();
        int var1 = followupTicks();
        RECENT.values().removeIf(var2 -> var0 - var2.tick() < 0 || var0 - var2.tick() >= var1);
    }

    static void clear(Player var0) {
        RECENT.remove(var0.getUniqueId());
    }

    static void clearResidual(Player var0) {
        if (var0.hasCooldown(Material.SHIELD)) {
            var0.setCooldown(Material.SHIELD, 0);
        }
    }

    static List<String> combatSettings(List<String> var0) {
        ArrayList var1 = new ArrayList(var0);
        var1.add("combat.shield-stuns.enabled");
        var1.add("combat.shield-disables.enabled");
        var1.add("combat.shield-stuns.followup-delay-ticks");
        return List.copyOf(var1);
    }

    private record Disable(UUID attacker, World world, int tick) {
    }
}
