package dev.howluma.spreecore;

import org.bukkit.util.Vector;

final class FlameRodMath {
    private FlameRodMath() {
    }

    static boolean touchesBlock(double px, double py, double pz, int bx, int by, int bz, double tolerance) {
        if (Double.isFinite(px)
            && Double.isFinite(py)
            && Double.isFinite(pz)
            && Double.isFinite(tolerance)
            && !(tolerance < 0.0)) {
            double dx = Math.max(0.0, Math.max(bx - px, px - (bx + 1)));
            double dy = Math.max(0.0, Math.max(by - py, py - (by + 1)));
            double dz = Math.max(0.0, Math.max(bz - pz, pz - (bz + 1)));
            return dx * dx + dy * dy + dz * dz <= tolerance * tolerance;
        } else {
            return false;
        }
    }

    /** True when something flying along the given path comes at the front of a player looking that way. */
    static boolean facing(Vector look, Vector path) {
        return look.getX() * path.getX() + look.getZ() * path.getZ() < 0.0;
    }

    static int samples(double dx, double dy, double dz) {
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return Double.isFinite(distance) && !(distance < 1.0E-4)
            ? Math.max(1, Math.min(32, (int)Math.ceil(distance / 0.35)))
            : 1;
    }
}
