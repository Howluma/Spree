package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.List;

final class WebEscapeMath {
    private WebEscapeMath() {
    }

    static boolean occupied(
        double minX, double minY, double minZ, double maxX, double maxY, double maxZ, WebEscapeMath.BlockTest predicate
    ) {
        if (!(maxX <= minX) && !(maxY <= minY) && !(maxZ <= minZ)) {
            double epsilon = 1.0E-5;

            for (int x = (int)Math.floor(minX + 1.0E-5); x <= (int)Math.floor(maxX - 1.0E-5); x++) {
                for (int y = (int)Math.floor(minY + 1.0E-5); y <= (int)Math.floor(maxY - 1.0E-5); y++) {
                    for (int z = (int)Math.floor(minZ + 1.0E-5); z <= (int)Math.floor(maxZ - 1.0E-5); z++) {
                        if (predicate.matches(x, y, z)) {
                            return true;
                        }
                    }
                }
            }

            return false;
        } else {
            return false;
        }
    }

    static List<int[]> candidateOffsets(int maxRadius) {
        List<int[]> cells = new ArrayList<>();

        for (int radius = 1; radius <= Math.min(5, Math.max(0, maxRadius)); radius++) {
            for (int dy : new int[]{0, 1, -1}) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) == radius) {
                            cells.add(new int[]{dx, dy, dz});
                        }
                    }
                }
            }
        }

        return cells;
    }

    @FunctionalInterface
    interface BlockTest {
        boolean matches(int var1, int var2, int var3);
    }
}
