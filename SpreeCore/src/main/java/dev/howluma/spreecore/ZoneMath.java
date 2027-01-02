package dev.howluma.spreecore;

public final class ZoneMath {
    public static final int VILLAGER_RADIUS = 50;
    public static final long DECAY_MILLIS = 150000L;

    private ZoneMath() {
    }

    public static int killGain(int var0) {
        return 1 + Math.max(0, var0) / 3;
    }

    public static boolean nearby(double var0, double var2, double var4) {
        return var0 * var0 + var2 * var2 + var4 * var4 <= VILLAGER_RADIUS * VILLAGER_RADIUS;
    }

    /** Whether a spot is within the radius of 0, 0, at any height. */
    public static boolean nearSpawn(double x, double z, int radius) {
        return radius > 0 && x * x + z * z <= (double)radius * radius;
    }

    public static long activeSince(boolean var0, long var1, long var3) {
        return var0 ? (var1 < 0L ? var3 : var1) : -1L;
    }

    public static boolean expired(long var0, long var2) {
        return var0 >= 0L && var2 >= var0 && var2 - var0 >= 150000L;
    }

    public static boolean inBox(int var0, int var1, int var2, int var3, int var4, int var5, int var6, int var7, int var8) {
        return var0 >= Math.min(var3, var6)
            && var0 <= Math.max(var3, var6)
            && var1 >= Math.min(var4, var7)
            && var1 <= Math.max(var4, var7)
            && var2 >= Math.min(var5, var8)
            && var2 <= Math.max(var5, var8);
    }
}
