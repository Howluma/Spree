package dev.howluma.spreecore;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Remembers who hit whom, and tells several players on one victim apart from a fight with several players on each side.
 * The victim has a side when somebody else fights the attackers. Attackers who fight each other are not together.
 */
final class TeamFights {
    /** One heavy hit counts as much as the configured number of hits. 4 damage is 2 hearts. */
    static final double HEAVY_DAMAGE = 4.0;

    private record Hit(UUID attacker, long when, double damage) {
    }

    private record Pair(UUID one, UUID other) {
        static Pair of(UUID a, UUID b) {
            return a.compareTo(b) < 0 ? new Pair(a, b) : new Pair(b, a);
        }
    }

    private static final class Sides {
        private final Set<UUID> attackers;
        private long lastHit;

        private Sides(Set<UUID> attackers, long lastHit) {
            this.attackers = attackers;
            this.lastHit = lastHit;
        }
    }

    private final Map<UUID, ArrayDeque<Hit>> hits = new HashMap<>();
    private final Map<UUID, Long> deaths = new HashMap<>();
    private final Map<UUID, Sides> teamfights = new HashMap<>();
    private long nextSweep;

    /** Records a hit. A hit that a shield blocked has no damage: it shows who fights whom, but does not count as damage. */
    void hit(UUID attacker, UUID victim, double damage, long now, long window, long keep) {
        if (now >= this.nextSweep) {
            this.nextSweep = now + 10000L;
            this.hits.values().removeIf(list -> expire(list, now - keep));
            this.deaths.values().removeIf(when -> now - when > keep);
            this.teamfights.values().removeIf(sides -> now - sides.lastHit > 2L * window);
        }

        this.hits.computeIfAbsent(victim, ignored -> new ArrayDeque<>()).addLast(new Hit(attacker, now, damage));
        this.keepSides(victim, attacker, now, window);
        this.keepSides(attacker, victim, now, window);
    }

    private static boolean expire(ArrayDeque<Hit> list, long before) {
        while (!list.isEmpty() && list.peekFirst().when < before) {
            list.removeFirst();
        }

        return list.isEmpty();
    }

    /** The last player standing in a teamfight is still in that teamfight until the hits stop. */
    private void keepSides(UUID player, UUID enemy, long now, long window) {
        Sides sides = this.teamfights.get(player);
        if (sides != null && now - sides.lastHit <= 2L * window && sides.attackers.contains(enemy)) {
            sides.lastHit = now;
        }
    }

    void died(UUID player, long now) {
        this.deaths.put(player, now);
        this.teamfights.remove(player);
    }

    void clear() {
        this.hits.clear();
        this.deaths.clear();
        this.teamfights.clear();
    }

    /** The start of the window that ends now. Damage from before the victim's last death does not count. */
    long since(UUID victim, long now, long window) {
        return Math.max(now - window, this.deaths.getOrDefault(victim, 0L));
    }

    /**
     * The players who damaged the victim together since that time, with their number of hits, most hits first. Empty when
     * there are fewer than two, or when the victim has help.
     */
    Map<UUID, Integer> teaming(UUID victim, long since, long now, long window, int minHits) {
        Collection<Hit> onVictim = this.hits.getOrDefault(victim, new ArrayDeque<>());
        long death = this.deaths.getOrDefault(victim, 0L);
        // Sides are clear from a longer time than the damage.
        long start = Math.max(since - window, death <= since ? death : 0L);
        Map<UUID, Integer> contact = new LinkedHashMap<>();
        Map<UUID, Integer> landed = new HashMap<>();
        Map<UUID, Double> damage = new HashMap<>();

        for (Hit hit : onVictim) {
            if (hit.when >= start) {
                contact.merge(hit.attacker, 1, Integer::sum);
                if (hit.when >= since && hit.damage > 0.0) {
                    landed.merge(hit.attacker, 1, Integer::sum);
                    damage.merge(hit.attacker, hit.damage, Double::sum);
                }
            }
        }

        landed.entrySet().removeIf(entry -> entry.getValue() < minHits && damage.get(entry.getKey()) < HEAVY_DAMAGE);
        if (landed.size() < 2) {
            return Map.of();
        }

        Map<Pair, Integer> between = new HashMap<>();
        this.hits.forEach((target, list) -> {
            for (Hit hit : list) {
                if (hit.when >= start) {
                    between.merge(Pair.of(hit.attacker, target), 1, Integer::sum);
                }
            }
        });
        List<UUID> order = new ArrayList<>(contact.keySet());
        order.sort((a, b) -> Integer.compare(contact.get(b), contact.get(a)));
        Set<UUID> group = new HashSet<>();

        for (UUID attacker : order) {
            if (group.stream().noneMatch(member -> opponents(contact, between, attacker, member))) {
                group.add(attacker);
            }
        }

        landed.keySet().retainAll(group);
        if (landed.size() < 2) {
            return Map.of();
        }

        Sides known = this.teamfights.get(victim);
        if (known != null && now - known.lastHit <= 2L * window && !Collections.disjoint(known.attackers, landed.keySet())) {
            return Map.of();
        }

        if (this.hasHelp(victim, group, between, start)) {
            this.teamfights.put(victim, new Sides(group, now));
            return Map.of();
        }

        Map<UUID, Integer> result = new LinkedHashMap<>();
        landed.entrySet()
            .stream()
            .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
            .forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return result;
    }

    /** Two attackers fight each other when they trade at least half as many hits as the less active one lands on the victim. */
    private static boolean opponents(Map<UUID, Integer> contact, Map<Pair, Integer> between, UUID a, UUID b) {
        int traded = between.getOrDefault(Pair.of(a, b), 0);
        return traded > 0 && traded * 2 >= Math.min(contact.get(a), contact.get(b));
    }

    /** Whether somebody who is not against the victim fights the group. One stray hit from the group does not count. */
    private boolean hasHelp(UUID victim, Set<UUID> group, Map<Pair, Integer> between, long start) {
        Map<UUID, Integer> toGroup = new HashMap<>();
        Map<UUID, Integer> fromGroup = new HashMap<>();
        long firstContact = Long.MAX_VALUE;

        for (Map.Entry<UUID, ArrayDeque<Hit>> entry : this.hits.entrySet()) {
            UUID target = entry.getKey();
            boolean targetInGroup = group.contains(target);

            for (Hit hit : entry.getValue()) {
                if (hit.when >= start && targetInGroup != group.contains(hit.attacker)) {
                    UUID outsider = targetInGroup ? hit.attacker : target;
                    if (outsider.equals(victim)) {
                        firstContact = Math.min(firstContact, hit.when);
                    } else {
                        (targetInGroup ? toGroup : fromGroup).merge(outsider, 1, Integer::sum);
                    }
                }
            }
        }

        Set<UUID> others = new HashSet<>(toGroup.keySet());
        others.addAll(fromGroup.keySet());

        for (UUID other : others) {
            int hitThem = toGroup.getOrDefault(other, 0);
            int wasHit = fromGroup.getOrDefault(other, 0);
            // Somebody who died before the group turned to this victim was an earlier victim, not help.
            Long death = this.deaths.get(other);
            if ((hitThem >= 1 || wasHit >= 2)
                && hitThem + wasHit > 2 * between.getOrDefault(Pair.of(other, victim), 0)
                && (death == null || death < start || death >= firstContact)) {
                return true;
            }
        }

        return false;
    }
}
