package dev.howluma.spreecore;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.entity.ProjectileHitEvent;

/** TNT minecarts that a crossbow shot ignites deal extra damage on top of the cart damage cap. */
final class CartCrossbow implements Listener {
    private static final String TAG = "crossbow_lit";
    private static SpreeCorePlugin plugin;

    static void install(SpreeCorePlugin owner) {
        plugin = owner;
        Bukkit.getPluginManager().registerEvents(new CartCrossbow(), owner);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void hit(ProjectileHitEvent event) {
        if (!(event.getHitEntity() instanceof ExplosiveMinecart cart) || !fromCrossbow(event.getEntity())) {
            return;
        }

        // A burning arrow sets the cart off at once. Any other shot can only light the fuse of a moving cart.
        boolean burning = event.getEntity() instanceof AbstractArrow && ((CraftEntity)event.getEntity()).getHandle().isOnFire();
        if (cart.isIgnited() && !burning) {
            return;
        }

        SeasonMechanics.tagEntity(cart, TAG, "1");
        // The shot may have left the cart unlit, and something else can light it later.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (cart.isValid() && !cart.isIgnited()) {
                cart.getPersistentDataContainer().remove((NamespacedKey)SeasonMechanics.key(TAG));
            }
        });
    }

    private static boolean fromCrossbow(Projectile shot) {
        return shot instanceof AbstractArrow arrow && arrow.isShotFromCrossbow()
            || shot instanceof Firework rocket && rocket.isShotAtAngle() && rocket.getShooter() instanceof LivingEntity;
    }

    /** Runs after the cap and every reduction. A blast that does no damage to the player gets no bonus. */
    static void apply(EntityDamageEvent event) {
        if (event.isCancelled()
            || !CartDebufferIntegration.shouldDeferDefense(plugin, event)
            || SeasonMechanics.tag(cart(event), TAG) == null
            || Season3.beforeAbs(event) <= 1.0E-4) {
            return;
        }

        double bonus = 2.0 * AbilityBalance.v("demolitionist.crossbow");
        double credit = CombatExtensions.bulwarkCredit(event);
        event.setDamage(DamageModifier.BASE, event.getDamage(DamageModifier.BASE) + bonus);
        CombatExtensions.absorption(event, credit);
    }

    private static Entity cart(EntityDamageEvent event) {
        if (event.getDamageSource().getDirectEntity() instanceof ExplosiveMinecart cart) {
            return cart;
        }

        return event instanceof EntityDamageByEntityEvent hit && hit.getDamager() instanceof ExplosiveMinecart cart
            ? cart
            : event.getDamageSource().getCausingEntity();
    }
}
