package dev.howluma.spreecore;

final class AquaMath {
    static double capHearts(double var0) {
        return Double.isFinite(var0) ? Math.max(0.0, Math.min(5.0, var0)) : 5.0;
    }

    static double bonus(double var0, double var2, double var4) {
        return Math.max(0.0, var4) * Math.min(1.0, Math.max(0.0, var0) / Math.max(0.01, var2));
    }

    static double sq(double var0, double var2, double var4) {
        return var0 * var0 + var2 * var2 + var4 * var4;
    }

    static double segmentDistanceSq(
        double var0, double var2, double var4, double var6, double var8, double var10, double var12, double var14, double var16
    ) {
        double var18 = var12 - var6;
        double var20 = var14 - var8;
        double var22 = var16 - var10;
        double var24 = sq(var18, var20, var22);
        double var26 = var24 < 1.0E-9
            ? 0.0
            : Math.max(0.0, Math.min(1.0, ((var0 - var6) * var18 + (var2 - var8) * var20 + (var4 - var10) * var22) / var24));
        return sq(var0 - var6 - var26 * var18, var2 - var8 - var26 * var20, var4 - var10 - var26 * var22);
    }

    static boolean within(double var0, double var2, double var4, double var6) {
        return sq(var0, var2, var4) <= var6 * var6;
    }

    static final class Slip {
        long until = -1L;
        boolean used;
        boolean ready;

        void first(long var1, long var3) {
            this.until = var1 + var3;
            this.used = false;
            this.ready = false;
        }

        boolean hit(long var1) {
            if (!this.used && !this.ready && var1 <= this.until && this.until >= 0L) {
                this.ready = true;
                return true;
            } else {
                return false;
            }
        }

        boolean consume(long var1) {
            if (this.ready && !this.used) {
                this.ready = false;
                this.used = true;
                return true;
            } else {
                return false;
            }
        }
    }
}
