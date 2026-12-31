package dev.howluma.spreecore;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerQuitEvent;


/**
 * Onslaught: a charged falling hit is a critical hit even while sprinting. The game refuses those, so this adds the
 * missing critical damage. The hit stays a sprint hit and keeps its extra knockback. Mace hits are left alone.
 */
final class Onslaught implements Listener {
    private static final Map<UUID, Hit> hits = new HashMap<>();

    private Onslaught() {
    }

    static void install(SpreeCorePlugin plugin) {
        Bukkit.getPluginManager().registerEvents(new Onslaught(), plugin);
    }

    /** True while the player's sprinting hit of this tick counts as a critical hit. */
    static boolean active(Object player) {
        Hit hit = hits.get(Season3.uuid(player));
        return hit != null && hit.tick == Bukkit.getCurrentTick();
    }

    /** The game multiplies only the weapon's own damage on a critical hit, never the enchantment part. */
    static double extra(double attackDamage, double charge, double share) {
        return Math.max(0.0, attackDamage * (0.2 + charge * charge * 0.8) * share);
    }

    /** Reads the charge and fall before the attack resets them. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void attack(PrePlayerAttackEntityEvent event) {
        Player player = event.getPlayer();
        hits.remove(player.getUniqueId());
        if (!event.isCancelled()
            && event.willAttack()
            && event.getAttacked() instanceof LivingEntity
            && player.isSprinting()
            && Season3.has(player, "onslaught")
            && player.getInventory().getItemInMainHand().getType() != Material.MACE
            && falling(((CraftPlayer)player).getHandle())) {
            double charge = player.getAttackCooldown();
            if (charge > 0.9) {
                double extra = extra(
                    player.getAttribute(Attribute.ATTACK_DAMAGE).getValue(), charge, SeasonTalentBalance.d("onslaught.percent", 0.01, 0.0)
                );
                hits.put(player.getUniqueId(), new Hit(event.getAttacked().getUniqueId(), Bukkit.getCurrentTick(), extra));
            }
        }
    }

    /** The game's own conditions for a critical hit, without the sprinting one. */
    private static boolean falling(ServerPlayer player) {
        return player.fallDistance > 0.0
            && !player.onGround()
            && !player.onClimbable()
            && !player.isInWater()
            && !player.isMobilityRestricted()
            && !player.isPassenger()
            && !player.isAutoSpinAttack();
    }

    private static Hit hit(EntityDamageByEntityEvent event) {
        if (event.getCause() != DamageCause.ENTITY_ATTACK || !(event.getDamager() instanceof Player player) || !active(player)) {
            return null;
        }

        Hit hit = hits.get(player.getUniqueId());
        return hit.target.equals(event.getEntity().getUniqueId()) ? hit : null;
    }

    /** Runs before every other bonus and cap, where the critical damage of a normal hit would already be included. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void damage(EntityDamageByEntityEvent event) {
        Hit hit = hit(event);
        if (hit != null && !hit.added) {
            hit.added = true;
            event.setDamage(event.getDamage() + hit.extra);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void show(EntityDamageByEntityEvent event) {
        Hit hit = hit(event);
        if (hit != null && !hit.shown && event.getFinalDamage() > 0.0) {
            hit.shown = true;
            Player player = (Player)event.getDamager();
            Entity target = event.getEntity();
            ((CraftPlayer)player).getHandle().crit(((CraftEntity)target).getHandle());
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.0F, 1.0F);
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        hits.remove(event.getPlayer().getUniqueId());
    }

    private static final class Hit {
        final UUID target;
        final int tick;
        final double extra;
        boolean added;
        boolean shown;

        Hit(UUID target, int tick, double extra) {
            this.target = target;
            this.tick = tick;
            this.extra = extra;
        }
    }
}
