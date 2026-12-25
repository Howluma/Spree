package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Map.Entry;

public final class PerkMath {
    private PerkMath() {
    }

    public static boolean isPerkMilestone(int level) {
        return level > 0 && (level % 5 == 2 || level % 5 == 4);
    }

    public static int copies(Map<Integer, String> history, PerkType type, int currentLevel) {
        int count = 0;

        for (Entry<Integer, String> e : history.entrySet()) {
            if (isPerkMilestone(e.getKey()) && e.getKey() <= currentLevel && e.getValue().equals(type.id)) {
                count++;
            }
        }

        return count;
    }

    public static PerkType draw(
        Map<Integer, String> history, Collection<PerkType> allowed, Map<PerkType, Integer> caps, Random random
    ) {
        List<PerkType> possible = new ArrayList<>();

        for (PerkType type : allowed) {
            int cap = Math.max(0, caps.getOrDefault(type, type.defaultMaxCopies));
            if (copies(history, type, Integer.MAX_VALUE) < cap) {
                possible.add(type);
            }
        }

        return possible.isEmpty() ? null : possible.get(random.nextInt(possible.size()));
    }

    public static double fractionalPart(double credit) {
        return Double.isFinite(credit) && !(credit < 0.0) ? Math.max(0.0, credit - Math.floor(credit + 1.0E-9)) : 0.0;
    }
}
