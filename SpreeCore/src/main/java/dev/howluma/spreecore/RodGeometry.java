package dev.howluma.spreecore;

public final class RodGeometry {
    private RodGeometry() {
    }

    public static double boundedMargin(double requested) {
        return !Double.isFinite(requested) ? 0.0 : Math.max(0.0, Math.min(0.5, requested));
    }

    public static double boundedSweep(double requested) {
        return !Double.isFinite(requested) ? 4.0 : Math.max(0.5, Math.min(5.0, requested));
    }

    public static double firstContact(
        double ax,
        double ay,
        double az,
        double bx,
        double by,
        double bz,
        double minX,
        double minY,
        double minZ,
        double maxX,
        double maxY,
        double maxZ,
        double margin
    ) {
        margin = boundedMargin(margin);
        double[] p = new double[]{ax, ay, az};
        double[] d = new double[]{bx - ax, by - ay, bz - az};
        double[] min = new double[]{minX - margin, minY - margin, minZ - margin};
        double[] max = new double[]{maxX + margin, maxY + margin, maxZ + margin};
        double enter = 0.0;
        double exit = 1.0;

        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(d[axis]) < 1.0E-10) {
                if (p[axis] < min[axis] || p[axis] > max[axis]) {
                    return Double.POSITIVE_INFINITY;
                }
            } else {
                double a = (min[axis] - p[axis]) / d[axis];
                double b = (max[axis] - p[axis]) / d[axis];
                if (a > b) {
                    double temp = a;
                    a = b;
                    b = temp;
                }

                enter = Math.max(enter, a);
                exit = Math.min(exit, b);
                if (enter > exit) {
                    return Double.POSITIVE_INFINITY;
                }
            }
        }

        return enter >= 0.0 && enter <= 1.0 ? enter : Double.POSITIVE_INFINITY;
    }
}
