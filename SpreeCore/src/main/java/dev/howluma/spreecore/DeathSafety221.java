package dev.howluma.spreecore;

import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

final class DeathSafety221 {
    private DeathSafety221() {
    }

    static Player killer(SpreeCorePlugin var0, Player var1) {
        Player var2 = null;

        try {
            var2 = var0.combat().killer(var1);
        } catch (RuntimeException | LinkageError var7) {
            warn(var0, "combat attribution", var1, var7);

            try {
                var2 = var1.getKiller();
            } catch (RuntimeException | LinkageError var6) {
            }
        }

        try {
            return (Player)PracticeKillBridge.resolveKiller(var2, var1);
        } catch (RuntimeException | LinkageError var5) {
            warn(var0, "practice attribution", var1, var5);
            return var2;
        }
    }

    static void clearVictim(SpreeCorePlugin var0, Player var1) {
        try {
            var0.combat().clearVictim(var1.getUniqueId());
        } catch (RuntimeException | LinkageError var3) {
            warn(var0, "combat cleanup", var1, var3);
        }
    }

    static void feedback(SpreeCorePlugin var0, Player var1) {
        try {
            var0.killDeathFeedback().onDeath(var1);
        } catch (RuntimeException | LinkageError var3) {
            warn(var0, "death feedback", var1, var3);
        }
    }

    static int enforceLoss(int var0, int var1) {
        return Season3.loss(var0);
    }

    static void apply(StreakManager var0, SpreeCorePlugin var1, Player var2, Player var3, int var4) {
        if (var1.events() == null || !var1.events().freezeActive()) {
            int var5 = Season3.loss(var4);

            try {
                SpreeAudit239.deathSet(var0, var2.getUniqueId(), var5, false, var3);
            } catch (RuntimeException | LinkageError var8) {
                warn(var1, "death state update", var2, var8);
            }

            PlayerDataStore.Profile var6 = var0.get(var2);
            if (var6.streak != var5 && (var1.events() == null || !var1.events().freezeActive())) {
                int var7 = var6.streak;
                SpreeAudit239.assign(var6, var5);
                var1.data().dirty();
                var1.getLogger()
                    .warning("[Spree] Corrected unexpected death result for " + var2.getName() + ": " + var7 + " -> " + var5);
            }

            var1.getLogger()
                .info(
                    "[Spree] "
                        + (var3 == null ? "Environmental death: " : "Player death: ")
                        + var2.getName()
                        + " "
                        + var4
                        + " -> "
                        + var6.streak
                );
        }
    }

    static void rearm(DeathLifeGuard var0, Player var1) {
        UUID var2 = var1.getUniqueId();
        DeathLifeGuard.Snapshot var3 = var0.snapshot(var2);
        if (var3 != null && Bukkit.getCurrentTick() - var3.tick() >= 4 && !var1.isDead() && var1.getHealth() > 0.0) {
            var0.respawn(var2);
        }
    }

    static void damage(DeathLifeGuard var0, EntityDamageEvent var1) {
        if (var1.getEntity() instanceof Player var2) {
            rearm(var0, var2);
        }
    }

    private static void warn(SpreeCorePlugin var0, String var1, Player var2, Throwable var3) {
        var0.getLogger()
            .log(
                Level.WARNING,
                "[DeathSafety] " + var1 + " failed for " + var2.getName() + "; continuing death processing",
                var3
            );
    }
}
