package dev.howluma.spreecore;

final class FlameRodRules {
    private FlameRodRules() {
    }

    static boolean canIgnitePlayer(
        boolean activeCast,
        boolean allowedPvp,
        boolean samePlayer,
        boolean allyWithFriendlyFireOff,
        boolean spectator,
        boolean alreadyIgnitedThisCast
    ) {
        return activeCast && allowedPvp && !samePlayer && !allyWithFriendlyFireOff && !spectator && !alreadyIgnitedThisCast;
    }

    static int fireTicks(double seconds) {
        if (!Double.isFinite(seconds)) {
            return 0;
        }

        double safe = Math.max(0.0, Math.min(15.0, seconds));
        return (int)Math.ceil(safe * 20.0);
    }
}
