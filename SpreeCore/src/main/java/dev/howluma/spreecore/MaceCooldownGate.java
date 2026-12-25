package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;

/**
 * Turns an airborne mace hit made during the smash cooldown into an ordinary hit.
 *
 * Paper calls EntityAttemptSmashAttackEvent after the damage has landed, and Wind Burst
 * checks only fall distance, so denying that event stops neither. Both depend on the
 * attacker's fall distance, which is lowered here before the attack is calculated.
 */
final class MaceCooldownGate {
    /** Vanilla smashes need more than 1.5 blocks; Wind Burst needs at least 1.5. */
    static final double TRIGGER_FALL = 1.5;
    /** Below the trigger but above zero, so an ordinary critical hit still works. */
    static final float ORDINARY_FALL = 1.0F;

    private final Map<UUID, Float> withheld = new HashMap<>();

    static boolean blocks(double fall, boolean gliding, long readyAt, long now) {
        return !gliding && fall >= TRIGGER_FALL && now < readyAt;
    }

    void withhold(Player player) {
        this.withheld.put(player.getUniqueId(), player.getFallDistance());
        player.setFallDistance(ORDINARY_FALL);
    }

    /** The hit landed: vanilla clears fall distance after a mace smash, so keep doing that. */
    boolean landed(Player player) {
        if (this.withheld.remove(player.getUniqueId()) == null) {
            return false;
        }

        player.setFallDistance(0.0F);
        return true;
    }

    /** The hit was cancelled or blocked: the player must still take their fall damage. */
    void restore(Player player) {
        Float fall = this.withheld.remove(player.getUniqueId());
        if (fall != null && player.getFallDistance() >= ORDINARY_FALL) {
            player.setFallDistance(player.getFallDistance() + fall - ORDINARY_FALL);
        }
    }

    void clear(UUID player) {
        this.withheld.remove(player);
    }
}
