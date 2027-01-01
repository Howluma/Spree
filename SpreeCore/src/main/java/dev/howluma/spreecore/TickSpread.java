package dev.howluma.spreecore;

import java.util.UUID;

/** Gives every player their own tick for repeating checks, so that they do not all run in the same tick. */
public final class TickSpread {
    private TickSpread() {
    }

    /** True once every period ticks for each player. */
    public static boolean due(UUID player, int tick, int period) {
        return Math.floorMod(tick + player.hashCode(), period) == 0;
    }
}
