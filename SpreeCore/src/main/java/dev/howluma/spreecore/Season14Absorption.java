package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class Season14Absorption {
    private static final double EPS = 1.0E-7;
    private static final String KEY = "bonus_absorption";
    private static final Map<UUID, Season14Absorption.Pool> pools = new HashMap<>();

    private static double amount(Object var0) {
        return Math.max(0.0, Season3.num(Season3.call(var0, "getAbsorptionAmount")));
    }

    private static boolean alive(Object var0) {
        return Season3.player(var0)
            && !Season3.yes(Season3.maybe(var0, "isDead"))
            && !Boolean.FALSE.equals(Season3.maybe(var0, "isOnline"));
    }

    private static boolean effect(Object var0) {
        return Season3.yes(Season3.maybe(var0, "hasPotionEffect", Season3.potionType("ABSORPTION")));
    }

    private static Season14Absorption.Pool pool(Object var0) {
        return pools.computeIfAbsent(Season3.uuid(var0), var1 -> {
            Season14Absorption.Pool var2 = new Season14Absorption.Pool();
            var2.last = amount(var0);
            var2.effect = effect(var0);
            return var2;
        });
    }

    private static void capacity(Object var0, double var1) {
        Season3.attr(var0, "MAX_ABSORPTION", "bonus_absorption", var1, "ADD_NUMBER");
    }

    private static void set(Object var0, double var1) {
        double var3 = Season3.attribute(var0, "MAX_ABSORPTION");
        double var5 = Math.max(0.0, Math.min(var1, var3));
        if (Math.abs(amount(var0) - var5) > 1.0E-7) {
            Season3.call(var0, "setAbsorptionAmount", var5);
        }
    }

    private static void apply(Object var0, Season14Absorption.Pool var1, double var2) {
        capacity(var0, var1.sum());
        set(var0, var2);
        var1.last = amount(var0);
        if (var1.sum() > var1.last + 1.0E-7) {
            var1.spent(var1.sum() - var1.last, false);
            capacity(var0, var1.sum());
            set(var0, var1.last);
            var1.last = amount(var0);
        }

        if (var1.sum() < 1.0E-7) {
            pools.remove(Season3.uuid(var0));
        }
    }

    private static void observe(Object var0, Season14Absorption.Pool var1) {
        double var2 = amount(var0);
        boolean active = effect(var0);
        if (var2 < var1.last) {
            var1.spent(var1.last - var2, var1.effect && !active);
        }

        var1.last = var2;
        var1.effect = active;
    }

    static void tick(Object var0) {
        tickAt(var0, System.currentTimeMillis());
    }

    static void tickAt(Object var0, long var1) {
        if (Season3.player(var0)) {
            Season14Absorption.Pool var3 = pools.get(Season3.uuid(var0));
            if (var3 != null) {
                if (!alive(var0)) {
                    clear(var0);
                } else {
                    double var4 = var3.sum();
                    observe(var0, var3);
                    double var6 = 0.0;
                    if (var3.second > 0.0 && (var1 >= var3.until || !Season3.has(var0, "second_wind"))) {
                        var6 += var3.second;
                        var3.second = 0.0;
                    }

                    if (var3.golden > 0.0 && (!effect(var0) || !Season3.has(var0, "golden_aegis"))) {
                        var6 += var3.golden;
                        var3.golden = 0.0;
                    }

                    if (var3.overflow > 0.0 && !Season3.has(var0, "overflow")) {
                        var6 += var3.overflow;
                        var3.overflow = 0.0;
                    }

                    if (Math.abs(var4 - var3.sum()) > 1.0E-7 || var3.sum() < 1.0E-7) {
                        apply(var0, var3, var3.last - var6);
                    }
                }
            }
        }
    }

    static void clear(Object var0) {
        if (Season3.player(var0)) {
            Season14Absorption.Pool var1 = pools.remove(Season3.uuid(var0));
            if (var1 != null) {
                observe(var0, var1);
                double var2 = Math.max(0.0, var1.last - var1.sum());
                capacity(var0, 0.0);
                set(var0, var2);
            }
        }
    }

    static void heal(Object var0) {
        Object var1 = Season3.call(var0, "getEntity");
        if (alive(var1) && Season3.has(var1, "overflow")) {
            double var2 = Season3.num(Season3.call(var0, "getAmount"))
                - (Season3.attribute(var1, "MAX_HEALTH") - Season3.num(Season3.call(var1, "getHealth")));
            overflow(var1, var2);
        }
    }

    /** Stores healing that found no missing health. The cap counts only Overflow's own hearts, so apples stack with it. */
    static void overflow(Object player, double excess) {
        if (excess > 1.0E-7 && alive(player) && Season3.has(player, "overflow")) {
            tick(player);
            Season14Absorption.Pool pool = pools.get(Season3.uuid(player));
            double stored = pool == null ? 0.0 : pool.overflow;
            double added = Math.min(excess, SeasonTalentBalance.d("overflow.cap", 2.0, 0.0) - stored);
            if (added > 1.0E-7) {
                double before = amount(player);
                pool = pool(player);
                pool.overflow += added;
                apply(player, pool, before + added);
                SeasonVisuals.infusion(player, "overflow");
            }
        }
    }

    /**
     * The server skips Regeneration pulses at full health without an event, so golden apples never produced excess healing.
     * This counts the pulses that were skipped.
     */
    static void regeneration(Object player, int tick) {
        if (Season3.has(player, "overflow")
            && Season3.num(Season3.call(player, "getHealth")) >= Season3.attribute(player, "MAX_HEALTH")) {
            Object effect = Season3.maybe(player, "getPotionEffect", Season3.potionType("REGENERATION"));
            if (effect != null) {
                int interval = 50 >> Math.min(30, Math.max(0, Season3.integer(Season3.call(effect, "getAmplifier"))));
                int time = Season3.yes(Season3.call(effect, "isInfinite"))
                    ? tick
                    : Season3.integer(Season3.call(effect, "getDuration"));
                if (interval <= 0 || time % interval == 0) {
                    overflow(
                        player,
                        1.0 + SeasonTalentBalance.d("restoration.percent", 0.01, 0.0) * Season3.copies(player, "restoration")
                    );
                }
            }
        }
    }

    /**
     * An Absorption effect raises the player to its own amount instead of adding to it. When one starts while bonus hearts
     * are stored, this restores the full effect on top of them.
     */
    static void effectChange(Object event) {
        Object player = Season3.call(event, "getEntity");
        Object added = Season3.maybe(event, "getNewEffect");
        if (Season3.player(player)
            && added != null
            && Season3.str(Season3.call(Season3.call(added, "getType"), "getKey")).equals("minecraft:absorption")) {
            double share = GoldenAppleWeakness.granting();
            Season3.next(() -> stack(player, share));
        }
    }

    private static void stack(Object player, double share) {
        if (alive(player)) {
            tick(player);
            Season14Absorption.Pool pool = pools.get(Season3.uuid(player));
            Object effect = Season3.maybe(player, "getPotionEffect", Season3.potionType("ABSORPTION"));
            if (pool != null && effect != null) {
                double full = pool.sum() + 4.0 * (Season3.integer(Season3.call(effect, "getAmplifier")) + 1) * share;
                if (amount(player) < full - 1.0E-7) {
                    apply(player, pool, full);
                }
            }
        }
    }

    static void apple(String var0, Object var1, double share) {
        if (alive(var1) && Season3.has(var1, "golden_aegis") && effect(var1)) {
            tick(var1);
            double var2 = (var0.equals("GOLDEN_APPLE") ? 4.0 : 16.0) * share;
            double bonus = SeasonTalentBalance.d("golden_aegis.bonus", 2.0, 0.0) * share;
            double var4 = amount(var1);
            Season14Absorption.Pool var6 = pool(var1);
            double var7 = Math.min(
                bonus - var6.golden,
                Math.max(
                    0.0, var2 + bonus - (var4 - var6.second - var6.overflow)
                )
            );
            if (var7 > 1.0E-7) {
                var6.golden += var7;
                apply(var1, var6, var4 + var7);
                SeasonVisuals.infusion(var1, "golden_aegis");
            } else if (var6.sum() < 1.0E-7) {
                pools.remove(Season3.uuid(var1));
            }
        }
    }

    static void secondWind(Object var0) {
        secondWindAt(var0, System.currentTimeMillis());
    }

    static void secondWindAt(Object var0, long var1) {
        if (alive(var0) && Season3.has(var0, "second_wind")) {
            tickAt(var0, var1);
            double var3 = amount(var0);
            Season14Absorption.Pool var5 = pool(var0);
            double var6 = SeasonTalentBalance.d("second_wind.absorption", 2.0, 0.0) - var5.second;
            var5.second = SeasonTalentBalance.d("second_wind.absorption", 2.0, 0.0);
            var5.until = var1 + SeasonTalentBalance.j("second_wind.duration", 1000.0, 0.0);
            apply(var0, var5, var3 + var6);
        }
    }

    private static final class Pool {
        double overflow;
        double golden;
        double second;
        double last;
        boolean effect;
        long until;

        double sum() {
            return this.overflow + this.golden + this.second;
        }

        /** Uses up timed hearts first: Second Wind, then the potion effect, then the lasting bonuses. */
        void spent(double var1, boolean effectEnded) {
            double effectHearts = Math.max(0.0, this.last - this.sum());
            if (effectEnded) {
                var1 -= Math.min(effectHearts, var1);
                effectHearts = 0.0;
            }

            double var3 = Math.min(this.second, var1);
            this.second -= var3;
            var1 -= var3;
            var1 -= Math.min(effectHearts, var1);
            var3 = Math.min(this.golden, var1);
            this.golden -= var3;
            var1 -= var3;
            this.overflow = Math.max(0.0, this.overflow - var1);
        }
    }
}
