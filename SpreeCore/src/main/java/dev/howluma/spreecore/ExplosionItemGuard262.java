package dev.howluma.spreecore;

import org.bukkit.entity.Item;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

final class ExplosionItemGuard262 {
    private ExplosionItemGuard262() {
    }

    static void protect(EntityDamageEvent var0) {
        if (var0.getEntity() instanceof Item) {
            DamageCause var1 = var0.getCause();
            if (var1 == DamageCause.ENTITY_EXPLOSION || var1 == DamageCause.BLOCK_EXPLOSION) {
                var0.setCancelled(true);
            }
        }
    }
}
