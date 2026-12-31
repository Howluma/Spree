package dev.howluma.spreecore;

public final class TundraBalance1845 {
    private TundraBalance1845() {
    }

    private static boolean match(String var0, String var1) {
        return var0 != null && (var0.equals(var1) || var0.endsWith(".tundra." + var1));
    }

    public static int overrideInt(String var0, int var1) {
        if (match(var0, "slow-seconds") && var1 == 2) {
            return 3;
        } else if (match(var0, "frostbite-slow-percent") && var1 == 20) {
            return 25;
        } else if (match(var0, "glacial-rift-slow-percent") && var1 == 20) {
            return 25;
        } else {
            return match(var0, "glacial-rift-self-speed-percent") && var1 == 10 ? 20 : var1;
        }
    }

    public static double overrideDouble(String var0, double var1) {
        if (match(var0, "glacial-rift-slow-percent") && Math.abs(var1 - 20.0) < 1.0E-5) {
            return 25.0;
        } else if (match(var0, "glacial-rift-self-speed-percent") && Math.abs(var1 - 10.0) < 1.0E-5) {
            return 20.0;
        } else if (match(var0, "frostbite-slow-percent") && Math.abs(var1 - 20.0) < 1.0E-5) {
            return 25.0;
        } else {
            return match(var0, "slow-seconds") && Math.abs(var1 - 2.0) < 1.0E-5 ? 3.0 : var1;
        }
    }
}
