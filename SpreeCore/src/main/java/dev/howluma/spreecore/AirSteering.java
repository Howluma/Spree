package dev.howluma.spreecore;

import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.phys.Vec3;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * Extra airborne steering for Free Spirit.
 *
 * <p>A player's own client moves them, so the server never knows their exact velocity. {@code setVelocity} replaces the
 * client's velocity with the server's outdated copy, which cancels jumps and falls. The explosion packet is the one packet
 * that adds to the client's velocity instead. It is sent here without sound, particles or blocks.
 */
final class AirSteering {
    /** Horizontal acceleration the game itself gives an airborne player, in blocks per tick. */
    static final double VANILLA = 0.02;
    /** Steering alone never pushes a player past sprinting speed. */
    static final double CRUISE = 0.28;
    private static final double FAR_BELOW = -100000.0;

    private AirSteering() {
    }

    /** Velocity to add this tick. Turns or slows the current motion, but never makes a fast player faster. */
    static Vector push(Vector motion, Vector wish, double control) {
        Vector current = motion.clone().setY(0);
        double speed = current.length();
        Vector next = current.clone().add(wish.clone().setY(0).multiply(VANILLA * control));
        double limit = Math.max(speed, CRUISE);
        if (next.length() > limit) {
            next.normalize().multiply(limit);
        }

        return next.subtract(current);
    }

    static void steer(Player player, Vector wish, double control) {
        ServerPlayer handle = ((CraftPlayer)player).getHandle();
        Vec3 motion = handle.getKnownMovement();
        Vector push = push(new Vector(motion.x, 0.0, motion.z), wish, control);
        if (push.lengthSquared() > 1.0E-8) {
            handle.connection.send(
                new ClientboundExplodePacket(
                    new Vec3(player.getX(), FAR_BELOW, player.getZ()),
                    0.0F,
                    0,
                    Optional.of(new Vec3(push.getX(), 0.0, push.getZ())),
                    ParticleTypes.EXPLOSION,
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.EMPTY),
                    WeightedList.of()
                )
            );
        }
    }
}
