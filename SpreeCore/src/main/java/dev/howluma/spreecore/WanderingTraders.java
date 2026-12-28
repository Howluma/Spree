package dev.howluma.spreecore;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import io.papermc.paper.configuration.WorldConfiguration;
import io.papermc.paper.event.player.PlayerNameEntityEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Boat;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/** Wandering traders stay while they have a name or sit in a boat, and appear a little more often. */
final class WanderingTraders implements Listener {
    private static final String PATH = "wandering-traders.";
    /** Not 0, which also means never: the trader's llamas copy this timer and would vanish at 0. */
    private static final int NEVER = Integer.MAX_VALUE;
    private static final int VANILLA_STAY = 48000;
    private static WanderingTraders instance;

    private final SpreeCorePlugin plugin;
    private final NamespacedKey saved;
    /** Each world's own setting, from the Paper config. */
    private final Map<UUID, Integer> intervals = new HashMap<>();

    private WanderingTraders(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.saved = new NamespacedKey(plugin, "trader_stay");
    }

    static void install(SpreeCorePlugin plugin) {
        instance = new WanderingTraders(plugin);
        Bukkit.getPluginManager().registerEvents(instance, plugin);
        refresh();
    }

    static void shutdown() {
        if (instance != null) {
            Bukkit.getWorlds().forEach(world -> {
                Integer interval = instance.intervals.get(world.getUID());
                if (interval != null) {
                    config(world).spawnDayLength = interval;
                }
            });
            instance = null;
        }
    }

    /** Applies the spawn rate and checks the traders that are already loaded. */
    static void refresh() {
        if (instance != null) {
            Bukkit.getWorlds().forEach(instance::applyRate);
            Bukkit.getWorlds().forEach(world -> world.getEntitiesByClass(WanderingTrader.class).forEach(instance::update));
        }
    }

    private static WorldConfiguration.Entities.Spawning.WanderingTrader config(World world) {
        return ((CraftWorld)world).getHandle().paperConfig().entities.spawning.wanderingTrader;
    }

    /** The game tries to spawn a trader once per interval (one day), so a shorter interval means more traders. */
    static int interval(int normal, double rate) {
        return (int)Math.max(1200L, Math.round(normal / Math.max(0.1, Math.min(10.0, rate))));
    }

    private void applyRate(World world) {
        int normal = this.intervals.computeIfAbsent(world.getUID(), id -> config(world).spawnDayLength);
        config(world).spawnDayLength = interval(normal, this.plugin.getConfig().getDouble(PATH + "spawn-rate-multiplier"));
    }

    private void update(WanderingTrader trader) {
        this.update(trader, trader.customName() != null || trader.getVehicle() instanceof Boat);
    }

    private void update(WanderingTrader trader, boolean stays) {
        PersistentDataContainer data = trader.getPersistentDataContainer();
        Integer before = data.get(this.saved, PersistentDataType.INTEGER);
        if (stays && this.plugin.getConfig().getBoolean(PATH + "keep-named-or-in-boats")) {
            if (before == null) {
                data.set(this.saved, PersistentDataType.INTEGER, trader.getDespawnDelay());
            }

            trader.setDespawnDelay(NEVER);
        } else if (before != null) {
            data.remove(this.saved);
            // Traders from commands or spawn eggs have no timer. Leave those as they were.
            trader.setDespawnDelay(Math.max(0, Math.min(VANILLA_STAY, before)));
        }
    }

    @EventHandler
    public void world(WorldLoadEvent event) {
        this.applyRate(event.getWorld());
    }

    /** Also covers names given by commands and traders that were in boats before this was installed. */
    @EventHandler
    public void load(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof WanderingTrader trader) {
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (trader.isValid()) {
                    this.update(trader);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void name(PlayerNameEntityEvent event) {
        if (event.getEntity() instanceof WanderingTrader trader && event.getName() != null) {
            this.update(trader, true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void enter(EntityMountEvent event) {
        if (event.getEntity() instanceof WanderingTrader trader && event.getMount() instanceof Boat) {
            this.update(trader, true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void leave(EntityDismountEvent event) {
        if (event.getEntity() instanceof WanderingTrader trader && event.getDismounted() instanceof Boat) {
            this.update(trader, trader.customName() != null);
        }
    }
}
