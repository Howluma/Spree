package dev.howluma.spreecore;

import dev.howluma.spreecore.rules.SpreeRulesModule;
import dev.howluma.spreecore.trades.TradeManagerSync207;
import java.io.IOException;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.HandlerList;

public final class SpreeUpdate206 {
    private static SpreeUpdate206 active;
    private final SpreeCorePlugin plugin;
    private SpreeRulesModule rules;
    private PrivilegeLock206 privilegeLock;
    private CustomItemProtection206 protection;
    private ShulkerTalent206 crafting;
    private TradeManagerSync207 trades;

    private SpreeUpdate206(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    public static void install(SpreeCorePlugin plugin) {
        shutdown(plugin);
        SpreeUpdate206 update = new SpreeUpdate206(plugin);
        active = update;

        try {
            update.migrateConfiguration();
            update.rules = new SpreeRulesModule(plugin);
            update.crafting = ShulkerTalent206.install(plugin);
            update.protection = CustomItemProtection206.install(plugin);
            update.privilegeLock = PrivilegeLock206.install(plugin);
            update.trades = TradeManagerSync207.install(plugin);
            plugin.getLogger().info("SpreeCore: item rules and villager integrations ready.");
        } catch (IOException | RuntimeException failure) {
            plugin.getLogger().log(Level.SEVERE, "Could not install the integrated 2.0.8 update safely", failure);
            shutdown(plugin);
            Bukkit.getPluginManager().disablePlugin(plugin);
        }
    }

    private void migrateConfiguration() {
    }

    public static void reload(SpreeCorePlugin plugin) {
        if (active != null && active.plugin == plugin) {
            active.migrateConfiguration();

            try {
                active.rules.configure();
            } catch (IllegalArgumentException failure) {
                plugin.getLogger().log(Level.SEVERE, "Item rules kept their previous settings: " + failure.getMessage());
            }

            if (active.trades != null) {
                active.trades.refresh();
            }
        }
    }

    public static void settingChanged(SpreeCorePlugin plugin, String path) {
        if (path.startsWith("item-rules.")) {
            reload(plugin);
        }
    }

    public static boolean ownsCarryLimit(Material var0) {
        return Season3.ownsCarry(var0);
    }

    public static SpreeRulesModule rules() {
        return active == null ? null : active.rules;
    }

    public static TradeManagerSync207 trades() {
        return active == null ? null : active.trades;
    }

    public static void shutdown(SpreeCorePlugin plugin) {
        SpreeUpdate206 update = active;
        if (update != null && update.plugin == plugin) {
            active = null;
            if (update.trades != null) {
                update.trades.close();
            }

            try {
                if (update.privilegeLock != null) {
                    update.privilegeLock.close();
                }
            } finally {
                try {
                    if (update.protection != null) {
                        update.protection.close();
                    }
                } finally {
                    if (update.rules != null) {
                        update.rules.close();
                    }

                    if (update.crafting != null) {
                        HandlerList.unregisterAll(update.crafting);
                    }

                    Bukkit.removeRecipe(ShulkerTalent206.KEY);
                    TrimCopy.unregister();
                }
            }
        }
    }
}
