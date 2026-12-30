package dev.howluma.spreecore;

public final class TntFalloffMath {
    private TntFalloffMath() {
    }

    public static double adjustMultiplier(double var0, double var2, double var4, double var6) {
        if (!Double.isFinite(var0) || var0 <= 0.0) {
            return var0;
        }

        if (!Double.isFinite(var2) || var2 < 0.0) {
            return var0;
        }

        if (Double.isFinite(var4) && !(var4 <= 0.0)) {
            if (!Double.isFinite(var6) || var6 <= 0.0) {
                var6 = 8.0;
            }

            double var8 = Math.min(1.0, var4);
            double var10 = Math.min(1.0, var2 / var6);
            return var0 * (1.0 - var8 * var10 * var10);
        } else {
            return var0;
        }
    }
}
