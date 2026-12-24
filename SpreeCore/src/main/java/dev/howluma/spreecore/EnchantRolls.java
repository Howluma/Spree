package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** The enchanting table's odds. Everything comes from the player's saved seed, so offers only change on an enchant or a reroll. */
final class EnchantRolls {
    static final int SLOTS = 3;
    static final int FULL_POWER = 30;
    /** Enchantments with a single level, such as Mending, are always at their maximum, so weak options do not have them. */
    static final int SINGLE_LEVEL_POWER = 20;
    /** On books these roll at any level up to their maximum. Every other book is always at its maximum. */
    static final Set<String> ANY_LEVEL_BOOKS = Set.of("knockback");

    record Entry(String id, int max, int weight, Set<String> conflicts) {
        boolean fits(Set<String> chosen) {
            return !chosen.contains(this.id) && Collections.disjoint(this.conflicts, chosen);
        }
    }

    private EnchantRolls() {
    }

    /** Neighbouring seeds give similar first numbers in java.util.Random, so they are scrambled first. */
    private static Random random(int seed, int salt) {
        long mixed = (seed * 31L + salt) * 0x9E3779B97F4A7C15L;
        mixed = (mixed ^ mixed >>> 30) * 0xBF58476D1CE4E5B9L;
        return new Random(mixed ^ mixed >>> 27);
    }

    /** The level each option requires, by the vanilla formula. 0 means the option is not available. */
    static int cost(int seed, int slot, int shelves) {
        Random random = random(seed, 100);
        int power = Math.max(0, Math.min(15, shelves));
        int base = random.nextInt(8) + 1 + power / 2 + (int)(random.nextDouble() * (power + 1));

        int cost = switch (slot) {
            case 0 -> Math.max(base / 3, 1);
            case 1 -> base * 2 / 3 + 1;
            default -> Math.max(base, power * 2);
        };
        return cost < slot + 1 ? 0 : cost;
    }

    /** Only level 30 gives maximum levels. Below that, the level follows the level the option requires. */
    static int level(int max, int cost, double luck) {
        if (cost >= FULL_POWER || max == 1) {
            return max;
        }

        long level = Math.round(max * (double)cost / FULL_POWER * (0.8 + 0.4 * luck));
        return (int)Math.max(1L, Math.min(max - 1, level));
    }

    /**
     * Most rolls give a few enchantments: a second one with the given chance, and each further one half as often as the last.
     * Everything the item can hold together only comes from the full-set chance. Cheaper options lower both chances.
     */
    static Map<String, Integer> gear(List<Entry> pool, int seed, int slot, int cost, double secondChance, double fullChance) {
        Random random = random(seed, slot);
        double quality = Math.min(1.0, (double)cost / FULL_POWER);
        boolean full = random.nextDouble() < fullChance * quality;
        int count = 1;
        for (double chance = secondChance * (0.2 + 0.8 * quality); random.nextDouble() < chance; chance /= 2.0) {
            count++;
        }

        List<Map.Entry<String, Integer>> order = order(
            pool.stream().filter(entry -> entry.max > 1 || cost >= SINGLE_LEVEL_POWER).toList(), random, cost
        );
        int size = full ? order.size() : Math.min(count, Math.max(1, order.size() - 1));
        Map<String, Integer> result = new LinkedHashMap<>();
        order.stream().limit(size).forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return result;
    }

    /** Draws enchantments by weight until nothing else fits, so the ones that matter most tend to come first. */
    private static List<Map.Entry<String, Integer>> order(List<Entry> pool, Random random, int cost) {
        Map<String, Integer> result = new LinkedHashMap<>();

        while (true) {
            List<Entry> open = sorted(pool).stream().filter(entry -> entry.fits(result.keySet())).toList();
            int total = open.stream().mapToInt(Entry::weight).sum();
            if (total <= 0) {
                return List.copyOf(result.entrySet());
            }

            int pick = (int)(random.nextDouble() * total);
            for (Entry entry : open) {
                pick -= entry.weight;
                if (pick < 0) {
                    result.put(entry.id, level(entry.max, cost, random.nextDouble()));
                    break;
                }
            }
        }
    }

    /** One enchantment per book, and every enchantment is equally likely. The three options are always different books. */
    static Map<String, Integer> book(List<Entry> pool, int seed, int slot) {
        List<Entry> shuffled = sorted(pool);
        Random random = random(seed, 200);
        Collections.shuffle(shuffled, random);
        if (slot >= shuffled.size()) {
            return Map.of();
        }

        Entry entry = shuffled.get(slot);
        int level = ANY_LEVEL_BOOKS.contains(entry.id) ? 1 + random.nextInt(entry.max) : entry.max;
        return Map.of(entry.id, level);
    }

    private static List<Entry> sorted(List<Entry> pool) {
        List<Entry> result = new ArrayList<>(pool.stream().filter(entry -> entry.weight > 0).toList());
        result.sort(Comparator.comparing(Entry::id));
        return result;
    }

    static String name(String id, int level, int max) {
        StringBuilder name = new StringBuilder();
        for (String word : id.split("_")) {
            boolean small = word.equals("of") || word.equals("the");
            name.append(name.isEmpty() ? "" : " ").append(small ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }

        String[] roman = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return level == 1 && max == 1 ? name.toString() : name + " " + (level <= roman.length ? roman[level - 1] : level);
    }
}
