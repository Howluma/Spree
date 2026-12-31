package dev.howluma.spreecore;

import java.util.Arrays;

public final class CapacityMath {
    private CapacityMath() {
    }

    public static int[] split(int amount, int max) {
        if (amount <= 0) {
            return new int[0];
        }

        max = Math.max(1, Math.min(99, max));
        int full = amount / max;
        int remainder = amount % max;
        int[] parts = new int[full + (remainder == 0 ? 0 : 1)];
        Arrays.fill(parts, 0, full, max);
        if (remainder > 0) {
            parts[full] = remainder;
        }

        return parts;
    }
}
