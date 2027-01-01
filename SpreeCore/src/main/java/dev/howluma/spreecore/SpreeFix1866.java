package dev.howluma.spreecore;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.SpectralArrow;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustByEntityEvent;

public final class SpreeFix1866 implements Listener {
    static final String AQUA_CAP = "legendary.weapons.aquafier.hydrokinetic-max-bonus-hearts";
    static final String OLD_AQUA_CAP = "legendary.weapons.aquafier.hydrokinetic-max-bonus-damage";

    public static void install(SpreeCorePlugin var0) {
        Bukkit.getPluginManager().registerEvents(new SpreeFix1866(), var0);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventArrowPlayerFire(EntityCombustByEntityEvent var1) {
        if (var1.getEntity() instanceof Player
            && (var1.getCombuster() instanceof Arrow || var1.getCombuster() instanceof SpectralArrow)
            && !FlameRodTalent.lit(var1.getCombuster())) {
            var1.setCancelled(true);
        }
    }

    public static int previousMilestone(PlayerDataStore.Profile var0) {
        return Math.max(var0.streak, var0.best);
    }

    public static boolean migrateAquifer(FileConfiguration var0) {
        double var1 = var0.getDouble("legendary.weapons.aquafier.hydrokinetic-max-bonus-hearts", 5.0);
        double var3 = Double.isFinite(var1) ? Math.max(0.0, Math.min(5.0, var1)) : 5.0;
        boolean var5 = !var0.isSet("legendary.weapons.aquafier.hydrokinetic-max-bonus-hearts")
            || Double.compare(var1, var3) != 0
            || var0.isSet("legendary.weapons.aquafier.hydrokinetic-max-bonus-damage");
        if (var5) {
            var0.set("legendary.weapons.aquafier.hydrokinetic-max-bonus-hearts", var3);
            var0.set("legendary.weapons.aquafier.hydrokinetic-max-bonus-damage", null);
        }

        return var5;
    }

    public static void migrate(SpreeCorePlugin var0) {
        if (migrateAquifer(var0.getConfig())) {
            var0.saveConfig();
        }
    }
}
