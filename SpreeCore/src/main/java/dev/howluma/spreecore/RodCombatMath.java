package dev.howluma.spreecore;

final class RodCombatMath {
    static double clamp(double var0, double var2, double var4, double var6) {
        return Double.isFinite(var0) ? Math.max(var2, Math.min(var4, var0)) : var6;
    }

    static double lift(double var0, double var2) {
        return Math.max(0.0, Math.min(1.0, var0)) * var2;
    }

    static double groundScale(double var0, double var2, double var4, double var6, double var8) {
        double var10 = Math.hypot(var0, var2);
        double var12 = Math.hypot(var4, var6);
        if (Double.isFinite(var10) && Double.isFinite(var12) && !(var10 < 0.025) && !(var12 < 0.017)) {
            double var14 = var12 / var10;
            double var16 = (var0 * var4 + var2 * var6) / (var10 * var12);
            return !(var14 < 0.66) && !(var14 > 0.715) && !(var16 < 0.998)
                ? Math.max(1.0, Math.min(1.18, clamp(var8, 0.686, 0.81, 0.78) / var14))
                : 1.0;
        } else {
            return 1.0;
        }
    }

    static boolean consistentMovement(double var0, double var2, double var4, double var6) {
        double var8 = Math.hypot(var0, var2);
        double var10 = Math.hypot(var4, var6);
        if (Double.isFinite(var8) && Double.isFinite(var10) && !(var8 < 0.025) && !(var10 < 0.025)) {
            double var12 = var10 / var8;
            double var14 = (var0 * var4 + var2 * var6) / (var8 * var10);
            return var12 >= 0.96 && var12 <= 1.04 && var14 >= 0.998;
        } else {
            return false;
        }
    }

    static double[] redirect(double var0, double var2, double var4, double var6, double var8, double var10) {
        double var12 = Math.hypot(var6 + 0.5 * var2, var8 + 0.5 * var4);
        if (!(Math.hypot(var6, var8) < 1.0E-6) && !(var12 < 1.0E-6) && Double.isFinite(var12)) {
            double var14 = Math.min(var10, var12);
            double var16 = Math.toRadians(var0);
            return new double[]{-Math.sin(var16) * var14 - var2, Math.cos(var16) * var14 - var4};
        } else {
            return null;
        }
    }
}
