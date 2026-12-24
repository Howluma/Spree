package dev.howluma.spreecore;

final class SpearAssistMath {
    private SpearAssistMath() {
    }

    static double hit(double[] var0, double[] var1, double[] var2, double[] var3, double var4, double var6, double var8) {
        if (Double.isFinite(var6) && Double.isFinite(var8) && !(var6 > var8)) {
            double var10 = var6;
            double var12 = var8;

            for (int var14 = 0; var14 < 3; var14++) {
                double var15 = var2[var14] - var4;
                double var17 = var3[var14] + var4;
                if (Math.abs(var1[var14]) < 1.0E-9) {
                    if (var0[var14] < var15 || var0[var14] > var17) {
                        return Double.POSITIVE_INFINITY;
                    }
                } else {
                    double var19 = (var15 - var0[var14]) / var1[var14];
                    double var21 = (var17 - var0[var14]) / var1[var14];
                    var10 = Math.max(var10, Math.min(var19, var21));
                    var12 = Math.min(var12, Math.max(var19, var21));
                    if (var10 > var12) {
                        return Double.POSITIVE_INFINITY;
                    }
                }
            }

            return var10;
        } else {
            return Double.POSITIVE_INFINITY;
        }
    }

    static double nearestSquared(double[] var0, double[] var1, double[] var2) {
        double var3 = 0.0;

        for (int var5 = 0; var5 < 3; var5++) {
            double var6 = Math.max(var1[var5] - var0[var5], Math.max(0.0, var0[var5] - var2[var5]));
            var3 += var6 * var6;
        }

        return var3;
    }

    static double farthestSquared(double[] var0, double[] var1, double[] var2) {
        double var3 = 0.0;

        for (int var5 = 0; var5 < 3; var5++) {
            double var6 = Math.max(Math.abs(var1[var5] - var0[var5]), Math.abs(var2[var5] - var0[var5]));
            var3 += var6 * var6;
        }

        return var3;
    }

    static double distanceSquared(double[] var0, double[] var1) {
        double var2 = 0.0;

        for (int var4 = 0; var4 < 3; var4++) {
            double var5 = var0[var4] - var1[var4];
            var2 += var5 * var5;
        }

        return var2;
    }

    static boolean inFront(double[] var0, double[] var1, double[] var2, double[] var3) {
        double var4 = 0.0;

        for (int var6 = 0; var6 < 3; var6++) {
            var4 += var1[var6] * ((var1[var6] >= 0.0 ? var3[var6] : var2[var6]) - var0[var6]);
        }

        return var4 > 0.0;
    }

    static boolean aimChanged(double[] var0, double[] var1) {
        return distanceSquared(var0, var1) > 1.0E-6;
    }

    static boolean accepted(int var0, int var1) {
        return var0 > var1 && var1 >= 0 && var1 <= 1;
    }

    static double[] displacement(float var0, double var1, double[] var3, double var4, boolean var6) {
        double var7 = Math.toRadians(var0);
        double var9 = -Math.sin(var7) * var1;
        double var11 = Math.cos(var7) * var1;
        return new double[]{var9 - (var6 ? var3[0] : 0.0), var4, var11 - (var6 ? var3[2] : 0.0)};
    }

    static double groundVerticalDelta(double var0, double var2, boolean var4, double var5) {
        return var4 && !(var5 <= 0.0) ? Math.max(var0 + var2, Math.max(var0, var5)) - var0 : var2;
    }

    static double[] visiblePoint(double[] var0, double[] var1, double var2, double[] var4, double[] var5) {
        double[] var6 = new double[3];

        for (int var7 = 0; var7 < 3; var7++) {
            var6[var7] = Math.max(var4[var7] + 0.01, Math.min(var5[var7] - 0.01, var0[var7] + var1[var7] * var2));
        }

        return var6;
    }

    static boolean ready(double var0, float var2, int var3, int var4) {
        return Double.isFinite(var0) && var0 > 0.0 && var2 >= 0.8F && var3 >= var4;
    }

    static double clamp(double var0, double var2, double var4, double var6) {
        return Double.isFinite(var0) ? Math.max(var2, Math.min(var4, var0)) : var6;
    }
}
