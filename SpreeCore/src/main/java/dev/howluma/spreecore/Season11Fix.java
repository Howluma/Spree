package dev.howluma.spreecore;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class Season11Fix {
    private static final String OLD = "soft_landing";
    private static final String PERK = "explosive_power";
    private static final String OLD_SCALE = "quickdraw";
    private static final String SCALE = "scale";
    private static final Map<UUID, Season11Fix.Anchor> anchors = new HashMap<>();

    static Object call(Object var0, String var1, Object... var2) {
        return Season3.call(var0, var1, var2);
    }

    static Object maybe(Object var0, String var1, Object... var2) {
        return Season3.maybe(var0, var1, var2);
    }

    static boolean yes(Object var0) {
        return Season3.yes(var0);
    }

    static double n(Object var0) {
        return Season3.num(var0);
    }

    static Object loc(Object var0) {
        return SeasonMechanics.location(var0);
    }

    static Object vel(Object var0) {
        return SeasonMechanics.velocity(var0);
    }

    static double x(Object var0) {
        return SeasonMechanics.x(var0);
    }

    static double y(Object var0) {
        return SeasonMechanics.y(var0);
    }

    static double z(Object var0) {
        return SeasonMechanics.z(var0);
    }

    static Object v(double var0, double var2, double var4) {
        return SeasonMechanics.vector(var0, var2, var4);
    }

    static void setVel(Object var0, double var1, double var3, double var5) {
        call(var0, "setVelocity", v(var1, var3, var5));
    }

    static Object nativeField(Object var0, String var1) {
        try {
            Object var2 = call(var0, "getHandle");
            Field var3 = SeasonMechanics.findField(var2.getClass(), var1);
            var3.setAccessible(true);
            return var3.get(var2);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError var4) {
            return null;
        }
    }

    public static double multiplier(int var0) {
        return 1.0 + SeasonTalentBalance.d("explosive_power.percent", 0.01, 0.0) * Math.max(0, var0);
    }

    public static double scaleMultiplier(int var0) {
        return Math.pow(SeasonTalentBalance.d("scale.percent", -0.01, 1.0), Math.max(0, var0));
    }

    public static void scale(Object var0) {
        Season3.attr(var0, "SCALE", "scale", scaleMultiplier(Season3.copies(var0, "scale")) - 1.0, "MULTIPLY_SCALAR_1");
    }

    public static void clearScale(Object var0) {
        Season3.attr(var0, "SCALE", "scale", 0.0, "MULTIPLY_SCALAR_1");
    }

    private static String newId(String var0) {
        return "soft_landing".equals(var0) ? "explosive_power" : ("quickdraw".equals(var0) ? "scale" : var0);
    }

    public static double ricochetComponent(double var0, double var2, boolean var4) {
        return SeasonTalentBalance.d("ricochet.percent", 0.01, 0.0) * (var4 ? -var0 : var2 / 0.98);
    }

    public static SeasonProgress.State migrate(SeasonProgress.State var0) {
        var0.perks.replaceAll((var0x, var1) -> newId(var1));
        if (var0.inherited.remove("soft_landing")) {
            var0.inherited.add("explosive_power");
        }

        if (var0.inherited.remove("quickdraw")) {
            var0.inherited.add("scale");
        }

        var0.offers.replaceAll((var0x, var1) -> var1.stream().map(var0xx -> newId(var0xx)).distinct().toList());
        return var0;
    }

    public static void migrateSettings() {
        for (String var1 : List.of("soft_landing", "quickdraw")) {
            String var2 = newId(var1);
            if (SeasonProgress.DISABLED.remove(var1)) {
                SeasonProgress.DISABLED.add(var2);
            }

            Integer var3 = SeasonProgress.WEIGHTS.remove(var1);
            if (var3 != null) {
                SeasonProgress.WEIGHTS.putIfAbsent(var2, var3);
            }
        }
    }

    static double damageMultiplier(Object var0) {
        Object var1 = maybe(var0, "getEntity");
        Object var2 = SeasonMechanics.ownerOfDamage(var0);
        return Season3.player(var1) && Season3.player(var2) && !Season3.uuid(var1).equals(Season3.uuid(var2))
            ? multiplier(Season3.copies(var2, "explosive_power"))
            : 1.0;
    }

    public static void explosionDamage(Object var0) {
        String var1 = Season3.str(maybe(var0, "getCause"));
        if (var1.equals("ENTITY_EXPLOSION") || var1.equals("BLOCK_EXPLOSION")) {
            if (!SeasonMechanics.isCart(SeasonMechanics.origin(var0))) {
                double var2 = damageMultiplier(var0);
                if (var2 > 1.0) {
                    Season3.mult(var0, var2);
                }
            }
        }
    }

    public static double cartDamage(double var0, Object var2) {
        double var3 = damageMultiplier(var2);
        return SeasonMechanics.isCart(SeasonMechanics.origin(var2))
                && !(var3 <= 1.0)
                && !(var0 <= 0.0)
                && Double.isFinite(var0)
            ? Math.min(CombatExtensions.cartCap(SeasonTalentBalance.d("demolitionist.cap", 2.0, 0.0), var2), var0 * var3)
            : var0;
    }

    private static boolean solid(Object var0) {
        return var0 != null && yes(maybe(maybe(var0, "getType"), "isSolid"));
    }

    private static boolean solidAt(Object var0, double var1, double var3, double var5) {
        Object var7 = SeasonMechanics.cloneOf(var0);
        call(var7, "add", var1, var3, var5);
        return solid(maybe(var7, "getBlock"));
    }

    private static boolean wall(Object var0, double var1, boolean var3) {
        double var4 = Math.copySign(0.54, var1);

        for (double var9 : new double[]{0.12, 0.45, 0.77}) {
            for (double var14 : new double[]{-0.4, 0.0, 0.4}) {
                if (solidAt(var0, var3 ? var4 : var14, var9, var3 ? var14 : var4)) {
                    return true;
                }
            }
        }

        return false;
    }

    public static void projectileHit(Object var0) {
        Object var1 = maybe(var0, "getEntity");
        if ("FISHING_BOBBER".equals(SeasonMechanics.entityType(var1))
            || "FISHING_HOOK".equals(SeasonMechanics.entityType(var1))) {
            Object var2 = maybe(var0, "getHitBlock");
            if (solid(var2)) {
                anchors.put(Season3.uuid(var1), new Season11Fix.Anchor(var1, var2, loc(var1), SeasonMechanics.tick));
            }
        }
    }

    private static boolean anchored(Object var0, Season11Fix.Anchor var1) {
        if (var1 != null && solid(var1.block()) && SeasonMechanics.distance(loc(var0), var1.loc()) <= 0.9) {
            return true;
        }

        boolean var2 = yes(maybe(var0, "isOnGround"))
            || Boolean.TRUE.equals(nativeField(var0, "horizontalCollision"))
            || Boolean.TRUE.equals(nativeField(var0, "inGround"));
        if (!var2) {
            return false;
        }

        Object var3 = loc(var0);
        return solidAt(var3, 0.0, 0.0, 0.0)
            || solidAt(var3, 0.0, -0.35, 0.0)
            || solidAt(var3, 0.0, 0.35, 0.0)
            || solidAt(var3, 0.35, 0.0, 0.0)
            || solidAt(var3, -0.35, 0.0, 0.0)
            || solidAt(var3, 0.0, 0.0, 0.35)
            || solidAt(var3, 0.0, 0.0, -0.35);
    }

    public static void fish(Object var0) {
        CombatExtensions.grapple(var0);
        Object var1 = call(var0, "getPlayer");
        Object var2 = call(var0, "getHook");
        Object var3 = maybe(var0, "getCaught");
        String var4 = Season3.str(call(var0, "getState"));
        if (var2 != null && SeasonMechanics.combatPlayer(var1)) {
            UUID var5 = Season3.uuid(var2);
            if (var4.equals("FISHING")) {
                anchors.remove(var5);
            } else if (!var4.equals("BITE")) {
                Season11Fix.Anchor var6 = anchors.remove(var5);
                if (var4.equals("CAUGHT_ENTITY")
                    && Season3.player(var3)
                    && SeasonMechanics.enemy(var1, var3)
                    && Season3.proc(var1, "harpoon", 15)) {
                    Season3.next(() -> {
                        if (SeasonMechanics.valid(var1) && SeasonMechanics.valid(var3)) {
                            SeasonMechanics.trueDamage(var1, var3, SeasonTalentBalance.d("harpoon.damage", 2.0, 0.0));
                            TalentStatus.struck(var3, "HARPOONED", "Hit through your armor");
                        }
                    });
                }

                if (var4.equals("CAUGHT_ENTITY")
                    && SeasonMechanics.isTnt(var3)
                    && SeasonMechanics.valid(var3)
                    && !yes(maybe(var3, "isOnGround"))) {
                    if (Season3.has(var1, "__retired_airburst")
                        && yes(maybe(var1, "isSneaking"))
                        && n(maybe(var3, "getFuseTicks")) > SeasonTalentBalance.d("airburst.fuse", 20.0, 0.0)
                        && Season3.proc(var1, "__retired_airburst", 12)) {
                        call(var3, "setFuseTicks", SeasonTalentBalance.i("airburst.fuse", 20.0, 0.0));
                    }

                    Object var14 = SeasonMechanics.direction(loc(var2), loc(var1));
                    Object var15 = vel(var3);
                    double var16 = Season3.has(var1, "__retired_rebound") ? 0.025 : 0.0;
                    if (var16 > 0.0) {
                        setVel(var3, x(var15) + x(var14) * var16, y(var15) + y(var14) * var16, z(var15) + z(var14) * var16);
                    }

                    refreshBounce(
                        var3,
                        v(
                            x(var15) + x(var14) * (0.1 + var16),
                            y(var15) + y(var14) * (0.1 + var16),
                            z(var15) + z(var14) * (0.1 + var16)
                        )
                    );
                } else if (var3 == null && yes(maybe(var1, "isSneaking")) && Season3.has(var1, "__retired_grapple")) {
                    if (var4.equals("IN_GROUND") || var4.equals("REEL_IN") && anchored(var2, var6)) {
                        Object var7 = loc(var1);
                        Object var8 = loc(var2);
                        double var9 = SeasonMechanics.distance(var7, var8);
                        if (Double.isFinite(var9)
                            && !(var9 <= 1.0)
                            && !(var9 > SeasonTalentBalance.d("grapple.range", 1.0, 0.0))
                            && Season3.proc(var1, "__retired_grapple", 10)) {
                            Object var11 = SeasonMechanics.direction(var7, var8);
                            double var12 = Math.min(
                                    SeasonTalentBalance.d("grapple.speed", 1.0, 0.0),
                                    SeasonTalentBalance.d("grapple.base", 1.0, 0.0)
                                        + var9 * SeasonTalentBalance.d("grapple.acceleration", 1.0, 0.0)
                                )
                                / var9;
                            setVel(
                                var1,
                                x(var11) * var12,
                                Math.min(
                                    SeasonTalentBalance.d("grapple.vertical", 1.0, 0.0),
                                    y(var11) * var12 + SeasonTalentBalance.d("grapple.lift", 1.0, 0.0)
                                ),
                                z(var11) * var12
                            );
                        }
                    }
                }
            }
        }
    }

    private static void refreshBounce(Object var0, Object var1) {
        Map var2 = SeasonMechanics.bounces;
        UUID var3 = Season3.uuid(var0);
        Object var4 = var2.get(var3);
        if (var4 != null) {
            try {
                Constructor var5 = var4.getClass().getDeclaredConstructor(Object.class, Object.class, int.class);
                var5.setAccessible(true);
                int var6 = (int)n(maybe(var4, "until"));
                Map var7 = var2;
                var7.put(var3, var5.newInstance(var0, var1, var6));
            } catch (ReflectiveOperationException | RuntimeException var8) {
            }
        }
    }

    private static boolean ordinarySpear(Object var0, Object var1) {
        return var1 != null
            && Season3.material(var1).endsWith("_SPEAR")
            && SpearMastery.ordinarySpear(var0, var1)
            && Season3.enchant(var1, "lunge");
    }

    private static long remaining(Object var0) {
        return Math.max(0L, Season3.state(var0).cooldowns.getOrDefault("lunge", 0L) - System.currentTimeMillis());
    }

    private static boolean lungeKey(Object var0) {
        return maybe(var0, "unwrapKey") instanceof Optional var2
            && var2.isPresent()
            && "minecraft:lunge".equals(Season3.str(maybe(var2.get(), "identifier")));
    }

    private static void jabWithoutLunge(Object var0, Runnable var1) {
        Object var2;
        Object var3;
        Object var4;
        try {
            var2 = call(call(var0, "getHandle"), "getMainHandItem");
            var3 = Season3.constant("net.minecraft.core.component.DataComponents", "ENCHANTMENTS");
            var4 = call(var2, "get", var3);
            if (var4 == null) {
                throw new IllegalStateException("Missing native enchantments");
            }

            Object var5 = Season3.newObj(
                "net.minecraft.world.item.enchantment.ItemEnchantments$Mutable",
                new Class[]{Season3.type("net.minecraft.world.item.enchantment.ItemEnchantments")},
                var4
            );
            call(var5, "removeIf", (java.util.function.Predicate<Object>) Season11Fix::lungeKey);
            Object var6 = call(var5, "toImmutable");
            if (Objects.equals(var4, var6)) {
                throw new IllegalStateException("Lunge enchantment not removed");
            }

            call(var2, "set", var3, var6);
        } catch (RuntimeException | LinkageError var11) {
            Season3.warn("native Lunge gate", var11);
            Season3.msg(var0, "Lunge protection is unavailable; use an unenchanted spear.");
            return;
        }

        try {
            var1.run();
        } finally {
            call(var2, "set", var3, var4);
        }
    }

    public static Runnable wrapLunge(Runnable var0, Object var1) {
        return () -> {
            Object var2 = Season3.held(var1);
            if (SeasonMechanics.combatPlayer(var1) && ordinarySpear(var1, var2)) {
                if (Season3.has(var1, "lancer") && remaining(var1) <= 0L) {
                    long var3 = Season3.has(var1, "vanguard")
                        ? SeasonTalentBalance.j("vanguard.cooldown", 1000.0, 0.0)
                        : SeasonTalentBalance.j("lancer.cooldown", 1000.0, 0.0);
                    SeasonProgress.State var5 = Season3.state(var1);
                    var5.cooldowns.put("lunge", System.currentTimeMillis() + var3);
                    Season3.dirty = true;
                    var0.run();
                    SeasonMechanics.propulsion
                        .put(
                            Season3.uuid(var1),
                            System.currentTimeMillis() + SeasonTalentBalance.j("momentum.window", 1000.0, 0.0)
                        );
                    showCooldown(var1, var2, var3);
                    Season3.msg(var1, "Lunge cooldown: " + var3 / 1000.0 + "s");
                } else {
                    jabWithoutLunge(var1, var0);
                }
            } else {
                var0.run();
            }
        };
    }

    private static void showCooldown(Object var0, Object var1, long var2) {
        int var4 = (int)Math.min(2147483647L, (var2 + 49L) / 50L);
        if (var4 > 0) {
            try {
                int var5 = (int)n(call(var0, "getCooldown", var1));
                if (var5 < var4 - 2 || var5 == 0) {
                    call(var0, "setCooldown", var1, var4);
                }
            } catch (RuntimeException | LinkageError var8) {
                Object var6 = maybe(var1, "getType");
                int var7 = (int)n(maybe(var0, "getCooldown", var6));
                if (var7 < var4 - 2 || var7 == 0) {
                    call(var0, "setCooldown", var6, var4);
                }
            }
        }
    }

    public static void tickPlayer(Object var0) {
        if (SeasonMechanics.combatPlayer(var0)) {
            long var1 = remaining(var0);
            if (var1 > 0L) {
                Object var3 = Season3.held(var0);
                if (ordinarySpear(var0, var3)) {
                    showCooldown(var0, var3, var1);
                }
            }
        }
    }

    public static void prune() {
        if (SeasonMechanics.tick % 40 == 0) {
            anchors.values().removeIf(var0 -> !SeasonMechanics.valid(var0.hook()) || SeasonMechanics.tick - var0.tick() > 1200);
        }
    }

    public static void shutdown() {
        anchors.clear();
    }

    public static String packetAnchor(Object var0) {
        if (maybe(var0, "get", "packet_handler") != null) {
            return "packet_handler";
        }

        Object var1 = call(var0, "names");
        if (var1 instanceof Iterable var2) {
            for (Object var4 : var2) {
                Object var5 = maybe(var0, "get", String.valueOf(var4));
                if (var5 != null) {
                    for (Class var6 = var5.getClass(); var6 != null; var6 = var6.getSuperclass()) {
                        if (var6.getName().equals("net.minecraft.network.Connection")) {
                            return String.valueOf(var4);
                        }
                    }
                }
            }
        }

        throw new IllegalStateException("No Minecraft connection handler in channel pipeline: " + var1);
    }

    public static boolean bounce(Object var0, Object var1, int var2) {
        if (!SeasonMechanics.valid(var0)) {
            return false;
        } else if (Season3.maybe(var0, "getFuseTicks") instanceof Number var3 && var3.intValue() <= 0) {
            return false;
        } else {
            Object var32 = SeasonMechanics.velocity(var0);
            double var33 = SeasonMechanics.x(var1);
            double var6 = SeasonMechanics.z(var1);
            double var8 = SeasonMechanics.x(var32);
            double var10 = SeasonMechanics.y(var32);
            double var12 = SeasonMechanics.z(var32);
            boolean var14 = Math.abs(var8) < Math.min(0.035, Math.abs(var33) * 0.25);
            boolean var15 = Math.abs(var12) < Math.min(0.035, Math.abs(var6) * 0.25);
            if (var14 || var15) {
                Object var16 = nativeField(var0, "horizontalCollision");
                if (Boolean.FALSE.equals(var16)) {
                    var15 = false;
                    var14 = false;
                } else {
                    boolean var17 = Boolean.TRUE.equals(var16);
                    if (var14 && (!var17 || var8 != 0.0)) {
                        var14 = wall(SeasonMechanics.location(var0), var33, true);
                    }

                    if (var15 && (!var17 || var12 != 0.0)) {
                        var15 = wall(SeasonMechanics.location(var0), var6, false);
                    }
                }
            }

            double var34 = SeasonMechanics.y(var1);
            boolean var18 = var34 <= 0.04 && Boolean.TRUE.equals(Season3.maybe(var0, "isOnGround"));
            double var19 = 0.0;
            boolean var21 = false;
            if (var18) {
                double var22 = Math.hypot(var33, var6);
                double var24 = Math.max(0.0, Math.max(-var34 + 0.04, -var10));
                var19 = Math.min(
                    SeasonTalentBalance.d("ricochet.ground_cap", 1.0, 0.0),
                    var24 * SeasonTalentBalance.d("ricochet.ground_restitution", 0.01, 0.0)
                        + var22 * SeasonTalentBalance.d("ricochet.ground_momentum", 0.01, 0.0)
                );
                var21 = var19 >= 0.1 && var10 < var19;
                if (var21 && !var14 && !var15 && !Boolean.TRUE.equals(nativeField(var0, "horizontalCollision"))) {
                    double var26 = Math.hypot(var8, var12);
                    double var28 = var22 * SeasonTalentBalance.d("ricochet.ground_retention", 0.01, 0.0);
                    if (var26 > 1.0E-6 && var26 < var28 && var33 * var8 + var6 * var12 >= 0.97 * var22 * var26) {
                        double var30 = var28 / var26;
                        var8 *= var30;
                        var12 *= var30;
                    }
                }
            }

            if (var14 || var15) {
                var8 = ricochetComponent(var33, var8, var14);
                var12 = ricochetComponent(var6, var12, var15);
                double var35 = Math.max(15.209999999999999, var33 * var33 + var6 * var6);
                double var36 = var8 * var8 + var12 * var12;
                if (var36 > var35) {
                    double var37 = Math.sqrt(var35 / var36);
                    var8 *= var37;
                    var12 *= var37;
                }
            }

            if (var21 || var14 || var15) {
                setVel(var0, var8, var21 ? var19 : var10, var12);
                SpreeAchievements.wall(var0, var14, var15);
            }

            return true;
        }
    }

    private record Anchor(Object hook, Object block, Object loc, int tick) {
    }
}
