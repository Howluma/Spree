package dev.howluma.spreecore;

import org.bukkit.Bukkit;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityTransformEvent.TransformReason;

/** Villagers and wandering traders take no damage. Only /kill and falling out of the world still remove them. */
final class VillagerProtection implements Listener {
    private static final String PATH = "villagers.immune-to-damage";

    private VillagerProtection() {
    }

    static void install(SpreeCorePlugin plugin) {
        Bukkit.getPluginManager().registerEvents(new VillagerProtection(), plugin);
    }

    static boolean immune(Entity entity) {
        return entity instanceof AbstractVillager && SpreeCorePlugin.getPlugin(SpreeCorePlugin.class).getConfig().getBoolean(PATH);
    }

    private static void protect(EntityDamageEvent event) {
        if (event.getCause() != DamageCause.KILL && event.getCause() != DamageCause.VOID && immune(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** First, so that abilities which react to a hit never see one. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void early(EntityDamageEvent event) {
        protect(event);
    }

    /** Again at the end, in case something allowed the damage after all. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void late(EntityDamageEvent event) {
        protect(event);
    }

    /** Lightning turns a villager into a witch without damaging it. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void lightning(EntityTransformEvent event) {
        if (event.getTransformReason() == TransformReason.LIGHTNING && immune(event.getEntity())) {
            event.setCancelled(true);
        }
    }
}
