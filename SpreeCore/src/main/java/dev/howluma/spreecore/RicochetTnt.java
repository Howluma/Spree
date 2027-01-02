package dev.howluma.spreecore;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.block.TNTPrimeEvent.PrimeCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Vector;

/** Ricochet: TNT lit while sneaking hops over the ground and bounces off walls. */
final class RicochetTnt {
    /** Bouncing TNT with its velocity one tick ago. */
    private static final Map<TNTPrimed, Vector> bouncing = new HashMap<>();
    private static Method prime;

    private RicochetTnt() {
    }

    static void clear() {
        bouncing.clear();
    }

    static void lit(TNTPrimed tnt, Player owner) {
        if (owner.isSneaking() && Season3.proc(owner, "ricochet", 12)) {
            bouncing.put(tnt, tnt.getVelocity());
        }
    }

    static void tick() {
        bouncing.keySet().removeIf(tnt -> !tnt.isValid() || tnt.getFuseTicks() <= 0);
        bouncing.replaceAll((tnt, before) -> {
            bounce(tnt, before);
            return tnt.getVelocity();
        });
    }

    /** Fishing TNT changes its velocity. Without this the next tick would take that for a wall. */
    static void pulled(TNTPrimed tnt, Vector pull) {
        bouncing.computeIfPresent(tnt, (same, before) -> tnt.getVelocity().add(pull));
    }

    /** Compares the velocity with the one a tick ago to find out what the TNT ran into. */
    private static void bounce(TNTPrimed tnt, Vector before) {
        Vector now = tnt.getVelocity();
        double x = now.getX();
        double z = now.getZ();
        boolean collided = Boolean.TRUE.equals(Season11Fix.nativeField(tnt, "horizontalCollision"));
        boolean wallX = collided && stopped(before.getX(), x) && (x == 0.0 && before.getX() != 0.0 || wall(tnt, before.getX(), true));
        boolean wallZ = collided && stopped(before.getZ(), z) && (z == 0.0 && before.getZ() != 0.0 || wall(tnt, before.getZ(), false));
        double speed = Math.hypot(before.getX(), before.getZ());
        double up = 0.0;
        boolean hop = false;
        if (tnt.isOnGround() && before.getY() <= 0.04) {
            up = Math.min(
                AbilityBalance.v("ricochet.ground_cap"),
                Math.max(0.0, Math.max(0.04 - before.getY(), -now.getY())) * CombatExtensions.frac("ricochet.ground_restitution")
                    + speed * CombatExtensions.frac("ricochet.ground_momentum")
            );
            hop = up >= 0.1 && now.getY() < up;
            double left = Math.hypot(x, z);
            double wanted = speed * CombatExtensions.frac("ricochet.ground_retention");
            if (hop && !collided && left > 1.0E-6 && left < wanted && before.getX() * x + before.getZ() * z >= 0.97 * speed * left) {
                x *= wanted / left;
                z *= wanted / left;
            }
        }

        if (wallX || wallZ) {
            double kept = CombatExtensions.frac("ricochet.percent");
            x = kept * (wallX ? -before.getX() : x / 0.98);
            z = kept * (wallZ ? -before.getZ() : z / 0.98);
            double most = Math.max(3.9, speed);
            double fast = Math.hypot(x, z);
            if (fast > most) {
                x *= most / fast;
                z *= most / fast;
            }
        }

        if (hop || wallX || wallZ) {
            tnt.setVelocity(new Vector(x, hop ? up : now.getY(), z));
        }
    }

    private static boolean stopped(double before, double now) {
        return Math.abs(now) < Math.min(0.035, Math.abs(before) * 0.25);
    }

    private static boolean wall(TNTPrimed tnt, double direction, boolean alongX) {
        double ahead = Math.copySign(0.54, direction);
        for (double height : new double[]{0.12, 0.45, 0.77}) {
            for (double side : new double[]{-0.4, 0.0, 0.4}) {
                if (Season11Fix.solidAt(tnt.getLocation(), alongX ? ahead : side, height, alongX ? side : ahead)) {
                    return true;
                }
            }
        }

        return false;
    }

    /** Sneaking with flint and steel normally puts a fire next to the TNT. With Ricochet it lights the TNT. */
    static void interact(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        EquipmentSlot hand = event.getHand();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
            || block == null
            || block.getType() != Material.TNT
            || event.getItem() == null
            || event.getItem().getType() != Material.FLINT_AND_STEEL
            || hand == null
            || !player.isSneaking()
            || !SeasonMechanics.combatPlayer(player)
            || !Season3.has(player, "ricochet")
            || !Season3.canUseTnt(player)
            || event.useInteractedBlock() == Result.DENY
            || event.useItemInHand() == Result.DENY) {
            return;
        }

        try {
            if (prime == null) {
                Method found = TntBlock.class.getDeclaredMethod("prime", Level.class, BlockPos.class, LivingEntity.class, BooleanSupplier.class);
                found.setAccessible(true);
                prime = found;
            }

            BooleanSupplier allowed = () -> {
                TNTPrimeEvent primed = new TNTPrimeEvent(block, PrimeCause.PLAYER, player, null);
                Bukkit.getPluginManager().callEvent(primed);
                return !primed.isCancelled() && block.getType() == Material.TNT;
            };
            event.setCancelled(true);
            if ((Boolean)prime.invoke(
                null,
                ((CraftWorld)block.getWorld()).getHandle(),
                new BlockPos(block.getX(), block.getY(), block.getZ()),
                ((CraftPlayer)player).getHandle(),
                allowed
            )) {
                if (block.getType() == Material.TNT) {
                    block.setType(Material.AIR, false);
                }

                if (player.getGameMode() != GameMode.CREATIVE) {
                    player.damageItemStack(hand, 1);
                }

                player.swingHand(hand);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            Season3.warn("Ricochet TNT ignition", error);
        }
    }
}
