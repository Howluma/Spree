package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class SeismicLanding {
    static final String ID = "seismic_landing";
    static final Map<UUID, SeismicLanding.Flight> flights = new HashMap<>();

    static void install() {
        Season3.reg("entity.EntityDamageEvent", "MONITOR", true, SeismicLanding::fallEvent);
        Season3.reg("player.PlayerTeleportEvent", "MONITOR", true, SeismicLanding::teleport);
        Season3.reg("player.PlayerGameModeChangeEvent", "MONITOR", true, var0 -> clear(Season3.call(var0, "getPlayer")));
    }

    static void clear(Object var0) {
        if (Season3.player(var0)) {
            flights.remove(Season3.uuid(var0));
        }
    }

    static void shutdown() {
        flights.clear();
    }

    static boolean flag(Object var0, String var1) {
        return Season3.yes(Season3.maybe(var0, var1));
    }

    static boolean eligible(Object var0) {
        return SeasonMechanics.combatPlayer(var0)
            && Season3.has(var0, "seismic_landing")
            && !flag(var0, "isFlying")
            && !flag(var0, "isGliding")
            && !flag(var0, "isInsideVehicle")
            && !flag(var0, "isInWater")
            && !flag(var0, "isInLava")
            && !flag(var0, "isClimbing")
            && !flag(var0, "isSwimming");
    }

    static Object world(Object var0) {
        return Season3.call(var0, "getWorld");
    }

    static double saneFall(double var0) {
        return Double.isFinite(var0) ? Math.max(0.0, var0) : 0.0;
    }

    static double required() {
        return SeasonTalentBalance.d("seismic_landing.fall", 1.0, 0.0);
    }

    static SeismicLanding.Flight state(Object var0, Object var1, boolean var2) {
        UUID var3 = Season3.uuid(var0);
        Object var4 = world(var1);
        SeismicLanding.Flight var5 = flights.get(var3);
        if (var5 == null || !Objects.equals(var4, var5.world)) {
            var5 = new SeismicLanding.Flight(var4, SeasonMechanics.y(var1), var2);
            flights.put(var3, var5);
        }

        return var5;
    }

    static void sample(Object var0, boolean var1, float var2) {
        if (!eligible(var0)) {
            clear(var0);
        } else {
            Object var3 = SeasonMechanics.location(var0);
            SeismicLanding.Flight var4 = state(var0, var3, false);
            double var5 = SeasonMechanics.y(var3);
            if (!Double.isFinite(var5)) {
                clear(var0);
            } else {
                double var7 = var4.suppressNative ? 0.0 : saneFall(var2);
                if (var4.touchdown != null) {
                    Object var9 = var1 ? var3 : var4.touchdown;
                    double var10 = Math.max(var4.eventFall, Math.max(0.0, var4.peak - SeasonMechanics.y(var9)));
                    var4.touchdown = null;
                    var4.eventFall = 0.0;
                    double var12 = SeasonMechanics.y(var9);
                    var4.airborne = false;
                    var4.peak = var4.previousY = var12;
                    var4.suppressNative = false;
                    var7 = 0.0;
                    if (var10 + 1.0E-5 >= required()) {
                        shockwave(var0, var9);
                    }
                }

                if (!var1) {
                    if (!var4.airborne) {
                        var4.airborne = true;
                        var4.peak = Math.max(var4.previousY, var5 + var7);
                    } else {
                        var4.peak = Math.max(var4.peak, var5 + var7);
                    }

                    var4.previousY = var5;
                } else {
                    double var14 = var4.airborne ? Math.max(var7, var4.peak - var5) : 0.0;
                    var4.airborne = false;
                    var4.peak = var4.previousY = var5;
                    var4.suppressNative = false;
                    if (var14 + 1.0E-5 >= required()) {
                        shockwave(var0, var3);
                    }
                }
            }
        }
    }

    static void fallEvent(Object var0) {
        if ("FALL".equals(Season3.str(Season3.call(var0, "getCause")))) {
            Object var1 = Season3.call(var0, "getEntity");
            if (eligible(var1)) {
                Object var2 = SeasonMechanics.location(var1);
                SeismicLanding.Flight var3 = state(var1, var2, false);
                double var4 = SeasonMechanics.y(var2);
                double var6 = var3.suppressNative ? 0.0 : saneFall(Season3.num(Season3.maybe(var1, "getFallDistance")));
                var3.eventFall = Math.max(var6, Math.max(0.0, var3.peak - var4));
                var3.touchdown = SeasonMechanics.cloneOf(var2);
            }
        }
    }

    static void teleport(Object var0) {
        Object var1 = Season3.call(var0, "getPlayer");
        clear(var1);
        Object var2 = Season3.maybe(var0, "getTo");
        if (var2 != null && eligible(var1)) {
            flights.put(Season3.uuid(var1), new SeismicLanding.Flight(world(var2), SeasonMechanics.y(var2), true));
        }
    }

    static boolean target(Object var0, Object var1) {
        return SeasonMechanics.enemy(var0, var1)
            ? true
            : "MANNEQUIN".equals(Season3.str(Season3.maybe(var1, "getType")))
                && SeasonMechanics.valid(var1)
                && !flag(var1, "isInvulnerable");
    }

    static void shockwave(Object var0, Object var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            if (eligible(var0) && Season3.ready(var0, "seismic_landing")) {
                double var2 = SeasonTalentBalance.d("seismic_landing.radius", 1.0, 0.0);
                double var4 = SeasonTalentBalance.d("seismic_landing.damage", 2.0, 0.0);
                if (Double.isFinite(var2) && !(var2 <= 0.0) && Double.isFinite(var4) && !(var4 <= 0.0)) {
                    if (Season3.call(world(var1), "getNearbyEntities", var1, var2, var2, var2) instanceof Collection var7) {
                        ArrayList var8 = new ArrayList();

                        for (Object var10 : var7) {
                            if (target(var0, var10)
                                && !(SeasonMechanics.distance(var1, SeasonMechanics.location(var10)) > var2)
                                && flagLineOfSight(var0, var10)) {
                                var8.add(var10);
                            }
                        }

                        if (!var8.isEmpty() && Season3.proc(var0, "seismic_landing", 16)) {
                            Season3.guard("Seismic Landing shockwave ring", () -> ring(var1, var2));

                            for (Object var12 : var8) {
                                Season3.guard(
                                    "Seismic Landing target",
                                    () -> {
                                        if (SeasonMechanics.valid(var12)) {
                                            Object var7x = SeasonMechanics.location(var12);
                                            double var8x = SeasonMechanics.distance(var1, var7x);
                                            if (Double.isFinite(var8x) && !(var8x > var2)) {
                                                double var10x = Math.max(0.0, 1.0 - var8x / var2);
                                                double var12x = Math.max(0.2, var4 * var10x);
                                                double var14 = health(var12);
                                                Season3.call(var12, "damage", var12x, var0);
                                                if (SeasonMechanics.valid(var12) && health(var12) < var14) {
                                                    TalentStatus.struck(var12, "SEISMIC LANDING", "A shockwave knocked you back");
                                                    double var16 = SeasonMechanics.x(var7x) - SeasonMechanics.x(var1);
                                                    double var18 = SeasonMechanics.z(var7x) - SeasonMechanics.z(var1);
                                                    double var20 = Math.hypot(var16, var18);
                                                    if (var20 < 1.0E-6) {
                                                        var16 = 1.0;
                                                        var18 = 0.0;
                                                        var20 = 1.0;
                                                    }

                                                    double var22 = 0.8 * Math.max(0.2, var10x);
                                                    Season3.call(
                                                        var12,
                                                        "setVelocity",
                                                        SeasonMechanics.vector(var16 / var20 * var22, 0.3, var18 / var20 * var22)
                                                    );
                                                }
                                            }
                                        }
                                    }
                                );
                            }
                        }
                    }
                }
            }
        }
    }

    static boolean flagLineOfSight(Object var0, Object var1) {
        return Season3.yes(Season3.maybe(var0, "hasLineOfSight", var1));
    }

    static double health(Object var0) {
        return Season3.num(Season3.call(var0, "getHealth")) + Season3.num(Season3.call(var0, "getAbsorptionAmount"));
    }

    static void ring(Object var0, double var1) {
        Object var3 = Season3.config();
        if (Season3.yes(Season3.call(var3, "getBoolean", "talents.feedback.enabled", true))
            && Season3.yes(Season3.call(var3, "getBoolean", "talents.feedback.particles", true))) {
            Object var4 = world(var0);
            Object var5 = Season3.constant("org.bukkit.Particle", "CLOUD");
            int var6 = Math.max(12, Math.min(32, (int)Math.ceil(var1 * 5.0)));

            for (int var7 = 0; var7 < var6; var7++) {
                double var8 = (Math.PI * 2) * var7 / var6;
                Object var10 = Season3.call(
                    SeasonMechanics.cloneOf(var0), "add", Math.cos(var8) * var1, 0.12, Math.sin(var8) * var1
                );
                Season3.call(var4, "spawnParticle", var5, var10, 1, 0.04, 0.04, 0.04, 0.01);
            }
        }
    }

    static void atPlayer(Object var0) {
        shockwave(var0, SeasonMechanics.location(var0));
    }

    static final class Flight {
        final Object world;
        double peak;
        double previousY;
        double eventFall;
        boolean airborne;
        boolean suppressNative;
        Object touchdown;

        Flight(Object var1, double var2, boolean var4) {
            this.world = var1;
            this.peak = this.previousY = var2;
            this.suppressNative = var4;
        }
    }
}
