package dev.howluma.spreecore;

import java.util.Locale;

final class StreakFreezeMath {
    static final long MAX_SECONDS = 604800L;

    private StreakFreezeMath() {
    }

    static long parseSeconds(String var0) {
        if (var0 == null) {
            return -1L;
        }

        String var1 = var0.trim().toLowerCase(Locale.ROOT);
        if (!var1.matches("[0-9]{1,9}[smhd]?")) {
            return -1L;
        }

        char var2 = var1.charAt(var1.length() - 1);

        long var3 = switch (var2) {
            case 'd' -> 86400L;
            case 'h' -> 3600L;
            case 's' -> 1L;
            default -> 60L;
        };
        String var5 = Character.isDigit(var2) ? var1 : var1.substring(0, var1.length() - 1);

        try {
            long var6 = Long.parseLong(var5);
            return var6 > 0L && var6 <= 604800L / var3 ? var6 * var3 : -1L;
        } catch (NumberFormatException var8) {
            return -1L;
        }
    }

    static long endAt(long var0, long var2) {
        if (var2 == Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        } else if (var2 > 0L && var2 <= 604800L) {
            return Math.addExact(var0, Math.multiplyExact(var2, 1000L));
        } else {
            throw new IllegalArgumentException("Freeze must be between 1 second and 7 days.");
        }
    }

    static boolean blocksAutomaticChange(boolean var0, boolean var1) {
        return var0 && !var1;
    }

    static boolean active(long var0, long var2) {
        return var0 > var2;
    }

    static long secondsRemaining(long var0, long var2) {
        if (!active(var0, var2)) {
            return 0L;
        }

        if (var0 == Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }

        long var4 = var0 - var2;
        return var4 / 1000L + (var4 % 1000L > 0L ? 1 : 0);
    }

    static String format(long var0) {
        if (var0 == Long.MAX_VALUE) {
            return "until unfrozen";
        }

        if (var0 <= 0L) {
            return "0s";
        }

        StringBuilder var2 = new StringBuilder();
        long var3 = var0 / 86400L;
        long var5 = var0 % 86400L / 3600L;
        long var7 = var0 % 3600L / 60L;
        long var9 = var0 % 60L;
        if (var3 > 0L) {
            var2.append(var3).append('d');
        }

        if (var5 > 0L) {
            var2.append(var5).append('h');
        }

        if (var7 > 0L) {
            var2.append(var7).append('m');
        }

        if (var9 > 0L || var2.isEmpty()) {
            var2.append(var9).append('s');
        }

        return var2.toString();
    }
}
