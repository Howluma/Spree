package dev.howluma.spreecore;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class Startup252 {
    private static final Logger LOG = Logger.getLogger("SpreeCore");

    private Startup252() {
    }

    public static void trace(String var0) {
        LOG.info("[Startup252] " + var0);
    }

    public static void defer(JavaPlugin var0) {
        try {
            if (!var0.getConfig().getBoolean("startup.enable-new-features", true)) {
                trace("Optional teleport/vault/web module disabled by config; core remains enabled.");
                return;
            }

            Bukkit.getScheduler().runTask(var0, () -> install(var0));
            trace("Optional teleport/vault/web module queued for next tick.");
        } catch (RuntimeException | LinkageError var2) {
            LOG.log(Level.SEVERE, "[Startup252] Could not queue optional module; core stays enabled.", var2);
        }
    }

    private static void install(JavaPlugin var0) {
        if (var0.isEnabled()) {
            trace("Optional module initialization starting.");

            try {
                SpreeFeatures250.install(var0);
                trace("Optional teleport/vault/web module initialized.");
            } catch (RuntimeException | LinkageError var4) {
                LOG.log(
                    Level.SEVERE, "[Startup252] Optional module failed; core remains enabled. Report this stack trace.", var4
                );

                try {
                    SpreeFeatures250.shutdown(var0);
                } catch (RuntimeException | LinkageError var3) {
                    LOG.log(Level.SEVERE, "[Startup252] Optional module cleanup failed.", var3);
                }
            }
        }
    }
}
