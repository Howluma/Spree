package dev.howluma.spreecore;

import io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;

public final class MaceShort245 implements Listener {
    private static final Map<Player, MaceShort245.Attempt> attempts = new WeakHashMap<>();
    private static final Map<EntityDamageByEntityEvent, MaceShort245.Pending> pending = new WeakHashMap<>();
    private final SpreeCorePlugin plugin;

    private MaceShort245(SpreeCorePlugin var1) {
        this.plugin = var1;
    }

    public static void install(SpreeCorePlugin var0) {
    }

    public static void observe(EntityAttemptSmashAttackEvent var0) {
        if (var0.getEntity() instanceof Player var1) {
            attempts.remove(var1);
            if (var0.getWeapon().getType() == Material.MACE
                && var0.getResult() != Result.DENY
                && (var0.getResult() != Result.DEFAULT || var0.getOriginalResult())
                && var0.getTarget() != null) {
                attempts.put(
                    var1,
                    new MaceShort245.Attempt(var0.getTarget().getUniqueId(), Bukkit.getCurrentTick(), var1.getFallDistance())
                );
            }
        }
    }

    static boolean shortFall(double var0) {
        return Double.isFinite(var0) && var0 > 1.5 && var0 <= 8.0;
    }

    static double referenceRaw(double var0) {
        if (var0 <= 2.0) {
            return 36.0 + 16.0 * Math.max(0.0, var0 - 1.5);
        } else {
            return var0 <= 4.0 ? 44.0 + 4.0 * (var0 - 2.0) : 52.0 + 2.0 * (Math.min(8.0, var0) - 4.0);
        }
    }

    static double boostedRaw(double var0, double var2, double var4, double var6) {
        double var8 = referenceRaw(var4) * Math.max(0.0, Math.min(1.0, var2)) / 0.75;
        return var0 + Math.max(0.0, var8 - var0) * var6;
    }

    static double modifier(EntityDamageByEntityEvent var0, DamageModifier var1) {
        return var0.isApplicable(var1) ? var0.getDamage(var1) : 0.0;
    }

    public static double beforeAbsorption(EntityDamageByEntityEvent var0) {
        return Math.max(0.0, var0.getFinalDamage() - Math.min(0.0, modifier(var0, DamageModifier.ABSORPTION)));
    }

    public static double damage(double var0, double var2, EntityDamageByEntityEvent var4, FileConfiguration var5) {
        return var0;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void capShortSmash(EntityDamageByEntityEvent var1) {
        MaceShort245.Pending var2 = pending.remove(var1);
        if (var2 != null) {
            clamp(var1, var2.cap);
            if (this.plugin.getConfig().getBoolean("combat.mace.debug-short-smash", false)) {
                this.plugin
                    .getLogger()
                    .info(
                        String.format(
                            Locale.ROOT,
                            "Short mace smash: fall=%.2f blocks; raw=%.2f points; after mitigation=%.2f hearts (including absorption); health damage=%.2f hearts",
                            var2.fall,
                            var1.getDamage(),
                            beforeAbsorption(var1) / 2.0,
                            var1.getFinalDamage() / 2.0
                        )
                    );
            }
        }
    }

    static void clamp(EntityDamageByEntityEvent var0, double var1) {
        if (!var0.isCancelled() && Double.isFinite(var1) && !(var1 < 0.0) && !(beforeAbsorption(var0) <= var1)) {
            double var3 = var0.getDamage();
            double var5 = 0.0;
            if (Double.isFinite(var3) && !(var3 <= 0.0)) {
                for (int var7 = 0; var7 < 18; var7++) {
                    double var8 = var5 + (var3 - var5) * 0.5;
                    var0.setDamage(var8);
                    if (beforeAbsorption(var0) <= var1) {
                        var5 = var8;
                    } else {
                        var3 = var8;
                    }
                }

                var0.setDamage(var5);
                if (beforeAbsorption(var0) > var1 + 1.0E-6) {
                    var0.setDamage(0.0);
                }
            }
        }
    }

    private record Attempt(UUID target, int tick, double fall) {
    }

    private record Pending(double fall, double cap) {
    }
}
