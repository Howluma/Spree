package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.PublicBukkitMethods;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LegendaryFx216 {
    private static final Map<String, Object> PARTICLES = new HashMap<>();
    private static final Map<String, Object> DUST = new HashMap<>();
    private static long window;
    private static int spent;
    private static boolean warned;
    private static final int ICE = 7588079;
    private static final int PALE = 14808575;
    private static final int RED = 13246510;
    private static final int BLOOD = 6555935;
    private static final int BLUE = 2719662;
    private static final int GOLD = 16765802;
    private static final int PURPLE = 8803007;
    private static final int DARK = 3678798;
    private static final int SILVER = 12835301;
    private static final int GREEN = 6082238;

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    private static Object apiField(String var0, String var1) throws Exception {
        return Class.forName(var0).getField(var1).get(null);
    }

    private static Object particle(String var0) throws Exception {
        Object var1 = PARTICLES.get(var0);
        if (var1 == null) {
            var1 = apiField("org.bukkit.Particle", var0);
            PARTICLES.put(var0, var1);
        }

        return var1;
    }

    private static Object dust(int var0, float var1) throws Exception {
        String var2 = var0 + ":" + var1;
        Object var3 = DUST.get(var2);
        if (var3 == null) {
            Class var4 = Class.forName("org.bukkit.Color");
            Object var5 = var4.getMethod("fromRGB", int.class, int.class, int.class)
                .invoke(null, var0 >> 16 & 0xFF, var0 >> 8 & 0xFF, var0 & 0xFF);
            var3 = Class.forName("org.bukkit.Particle$DustOptions").getConstructor(var4, float.class).newInstance(var5, var1);
            DUST.put(var2, var3);
        }

        return var3;
    }

    private static boolean budget() {
        long var0 = System.nanoTime() / 50000000L;
        if (var0 != window) {
            window = var0;
            spent = 0;
        }

        return spent++ < 480;
    }

    private static boolean loaded(Object var0, Object var1) throws Exception {
        return var0 != null
            && var1 != null
            && Boolean.TRUE
                .equals(
                    call(
                        var0,
                        "isChunkLoaded",
                        ((Number)call(var1, "getBlockX")).intValue() >> 4,
                        ((Number)call(var1, "getBlockZ")).intValue() >> 4
                    )
                );
    }

    private static Object at(Object var0, double var1, double var3, double var5) throws Exception {
        return call(call(var0, "clone"), "add", var1, var3, var5);
    }

    private static void emit(
        Object var0, Object var1, String var2, int var3, double var4, double var6, double var8, double var10
    ) throws Exception {
        if (budget() && loaded(var0, var1)) {
            call(var0, "spawnParticle", particle(var2), var1, var3, var4, var6, var8, var10);
        }
    }

    private static void color(Object var0, Object var1, int var2, float var3, int var4, double var5) throws Exception {
        if (budget() && loaded(var0, var1)) {
            call(var0, "spawnParticle", particle("DUST"), var1, var4, var5, var5, var5, 0.0, dust(var2, var3));
        }
    }

    private static void ring(Object var0, Object var1, double var2, double var4, int var6, int var7, int var8) throws Exception {
        for (int var9 = 0; var9 < var6; var9++) {
            double var10 = (Math.PI * 2) * var9 / var6;
            color(
                var0,
                at(var1, var2 * Math.cos(var10), var4, var2 * Math.sin(var10)),
                var9 % 3 == 0 ? var8 : var7,
                0.9F,
                1,
                0.025
            );
        }
    }

    private static void slash(Object var0, Object var1, double var2, int var4, int var5) throws Exception {
        double var6 = Math.toRadians(((Number)call(var1, "getYaw")).doubleValue());

        for (int var8 = 0; var8 < 11; var8++) {
            double var9 = var6 + Math.PI * (var8 / 10.0 - 0.5);
            color(
                var0,
                at(var1, -Math.sin(var9) * var2, 0.8 + 0.4 * Math.sin(Math.PI * var8 / 10.0), Math.cos(var9) * var2),
                var8 % 3 == 0 ? var5 : var4,
                1.05F,
                1,
                0.035
            );
        }
    }

    private static void line(Object var0, Object var1, int var2, int var3) throws Exception {
        Object var4 = call(var1, "getDirection");
        double var5 = ((Number)call(var4, "getX")).doubleValue();
        double var7 = ((Number)call(var4, "getY")).doubleValue();
        double var9 = ((Number)call(var4, "getZ")).doubleValue();

        for (int var11 = 0; var11 < 8; var11++) {
            double var12 = var11 * 0.22;
            color(var0, at(var1, var5 * var12, var7 * var12, var9 * var12), var11 % 2 == 0 ? var2 : var3, 0.85F, 1, 0.02);
        }
    }

    public static void segment(Object var0, Object var1, int var2, int var3, double var4, int var6) {
        try {
            Object var7 = call(var0, "getWorld");
            if (!Objects.equals(var7, call(var1, "getWorld"))) {
                return;
            }

            double var8 = ((Number)call(var1, "getX")).doubleValue() - ((Number)call(var0, "getX")).doubleValue();
            double var10 = ((Number)call(var1, "getY")).doubleValue() - ((Number)call(var0, "getY")).doubleValue();
            double var12 = ((Number)call(var1, "getZ")).doubleValue() - ((Number)call(var0, "getZ")).doubleValue();
            int var14 = Math.max(
                1, Math.min(var6, (int)Math.ceil(Math.sqrt(var8 * var8 + var10 * var10 + var12 * var12) / var4))
            );

            for (int var15 = 0; var15 <= var14; var15++) {
                double var16 = (double)var15 / var14;
                Object var18 = at(var0, var8 * var16, var10 * var16, var12 * var16);
                color(var7, var18, var15 % 3 == 0 ? var3 : var2, var15 % 3 == 0 ? 1.2F : 1.0F, 1, 0.015);
            }
        } catch (Throwable var19) {
        }
    }

    public static void shockwave(Object var0, double var1) {
        try {
            Object var3 = call(var0, "getWorld");
            ring(var3, var0, var1, 0.08, 32, 16765802, 14808575);
            ring(var3, var0, var1 * 0.72, 0.16, 24, 13014369, 16765802);
            emit(var3, var0, "CLOUD", 20, var1 * 0.48, 0.13, var1 * 0.48, 0.04);
        } catch (Throwable var4) {
        }
    }

    public static void betweenEntities(Object var0, Object var1, int var2, int var3) {
        try {
            segment(
                at(call(var0, "getLocation"), 0.0, 1.1, 0.0),
                at(call(var1, "getLocation"), 0.0, 1.1, 0.0),
                var2,
                var3,
                0.18,
                40
            );
        } catch (Throwable var5) {
        }
    }

    private static void figure(Object var0, Object var1, int var2, int var3) throws Exception {
        double var4 = Math.toRadians(((Number)call(var1, "getYaw")).doubleValue());
        double var6 = Math.cos(var4);
        double var8 = Math.sin(var4);

        for (int var10 = 0; var10 <= 9; var10++) {
            double var11 = -0.75 + var10 * 0.18;
            color(var0, at(var1, 0.0, var11, 0.0), var2, 1.1F, 2, 0.07);
        }

        for (int var17 = 0; var17 < 9; var17++) {
            double var19 = var17 * Math.PI * 2.0 / 9.0;
            color(var0, at(var1, 0.25 * Math.cos(var19), 0.8, 0.25 * Math.sin(var19)), var3, 0.95F, 1, 0.02);
        }

        for (int var13 : new int[]{-1, 1}) {
            for (int var14 = 1; var14 < 5; var14++) {
                double var15 = var14 * 0.14;
                color(var0, at(var1, var6 * var13 * var15, 0.32 - var15 * 0.36, var8 * var13 * var15), var2, 1.05F, 1, 0.02);
                color(
                    var0, at(var1, var6 * var13 * var15 * 0.5, -0.35 - var15, var8 * var13 * var15 * 0.5), var2, 1.05F, 1, 0.02
                );
            }
        }

        ring(var0, var1, 0.5, -0.75, 14, var2, var3);
    }

    public static void timed(Object var0, Object var1, Object var2, String var3, int var4) {
        render(var1, var2, var3);
        if (Set.of("parallax_archer", "flicker_afterimage", "crescendo_rune", "crescendo_blade").contains(var3) && var4 >= 10) {
            try {
                Object var5 = call(call(var0, "getServer"), "getScheduler");
                Object var6 = call(var2, "clone");

                for (byte var7 = 5; var7 < Math.min(var4, 40); var7 += 5) {
                    Runnable var8 = OwnParticles.carry(() -> render(var1, var6, var3));
                    call(var5, "runTaskLater", var0, var8, (long)var7);
                }
            } catch (Throwable var9) {
            }
        }
    }

    public static void entity(Object var0, String var1) {
        try {
            if (var0 != null) {
                render(call(var0, "getWorld"), call(var0, "getLocation"), var1);
            }
        } catch (Throwable var3) {
        }
    }

    public static void location(Object var0, String var1) {
        try {
            if (var0 != null) {
                render(call(var0, "getWorld"), var0, var1);
            }
        } catch (Throwable var3) {
        }
    }

    public static void iceImpact(Object var0, boolean var1) {
        location(var0, var1 ? "hailstorm_railshot" : "hailstorm_bullet");
    }

    public static void aquaCue(Object var0, String var1) {
        if (var1.contains("riptide") || var1.contains("conduit") || var1.contains("splash") || var1.contains("bubble")) {
            location(var0, "aquifer_wave");
        }
    }

    public static void stormCue(Object var0, String var1) {
        if (var1.contains("lightning") || var1.contains("thunder")) {
            entity(var0, "stormbreaker_cloud");
        }
    }

    public static void render(Object var0, Object var1, String var2) {
        try {
            if (!loaded(var0, var1)) {
                return;
            }

            Object var3 = at(var1, 0.0, 0.7, 0.0);
            switch (var2) {
                case "tundra_freeze":
                    ring(var0, var1, 0.9, 0.18, 14, 7588079, 14808575);
                    ring(var0, var1, 0.67, 1.1, 10, 14808575, 7588079);
                    emit(var0, var3, "SNOWFLAKE", 16, 0.36, 0.55, 0.36, 0.025);
                    break;
                case "blood_butcher_cleave":
                    slash(var0, var1, 1.3, 13246510, 6555935);
                    color(var0, var3, 13246510, 1.1F, 10, 0.28);
                    emit(var0, var3, "CRIT", 6, 0.25, 0.3, 0.25, 0.1);
                    break;
                case "blood_bleed":
                    color(var0, var3, 13246510, 0.8F, 7, 0.24);
                    color(var0, var3, 6555935, 1.1F, 4, 0.2);
                    break;
                case "blood_rush":
                    ring(var0, var1, 0.9, 0.15, 12, 13246510, 6555935);
                    emit(var0, var3, "CRIT", 10, 0.35, 0.45, 0.35, 0.12);
                    break;
                case "crimson_thread":
                case "bloodsbane_echo":
                    ring(var0, var1, 0.72, 0.65, 10, 13246510, 8803007);
                    color(var0, var3, 6555935, 1.0F, 9, 0.32);
                    emit(var0, var3, "WITCH", 5, 0.22, 0.3, 0.22, 0.03);
                    break;
                case "stormbreaker_cloud":
                    ring(var0, var1, 1.1, 0.2, 14, 16765802, 14808575);
                    emit(var0, var3, "ELECTRIC_SPARK", 15, 0.4, 0.45, 0.4, 0.08);
                    break;
                case "aquifer_wave":
                    ring(var0, var1, 1.1, 0.12, 14, 2719662, 6082238);
                    emit(var0, var3, "SPLASH", 14, 0.4, 0.25, 0.4, 0.1);
                    emit(var0, var3, "BUBBLE_POP", 8, 0.3, 0.35, 0.3, 0.03);
                    break;
                case "darkheart_sweep":
                    slash(var0, var1, 1.9, 8803007, 14858751);
                    slash(var0, var1, 2.7, 3678798, 8803007);
                    emit(var0, var3, "REVERSE_PORTAL", 12, 0.35, 0.3, 0.35, 0.06);
                    break;
                case "soulbound_chain":
                    ring(var0, var1, 0.85, 0.25, 12, 3678798, 8803007);
                    ring(var0, var1, 0.6, 1.15, 10, 8803007, 12835301);
                    break;
                case "abyssal_exchange":
                    ring(var0, var1, 1.2, 0.2, 16, 3678798, 8803007);
                    emit(var0, var3, "PORTAL", 18, 0.4, 0.65, 0.4, 0.12);
                    emit(var0, var3, "SOUL", 5, 0.3, 0.3, 0.3, 0.02);
                    break;
                case "hailstorm_bullet":
                    color(var0, var1, 7588079, 0.85F, 5, 0.11);
                    emit(var0, var1, "SNOWFLAKE", 6, 0.13, 0.13, 0.13, 0.035);
                    break;
                case "hailstorm_railshot":
                    ring(var0, var1, 0.65, 0.0, 14, 7588079, 14808575);
                    color(var0, var1, 14808575, 1.4F, 12, 0.18);
                    emit(var0, var1, "SNOWFLAKE", 18, 0.3, 0.3, 0.3, 0.05);
                    emit(var0, var1, "ELECTRIC_SPARK", 12, 0.2, 0.2, 0.2, 0.06);
                    break;
                case "hailstorm_frenzy":
                    ring(var0, var1, 0.95, 0.2, 14, 7588079, 14808575);
                    emit(var0, var3, "SNOWFLAKE", 20, 0.4, 0.5, 0.4, 0.06);
                    break;
                case "phantom_thrust":
                    ring(var0, var1, 0.33, 0.0, 10, 12835301, 5564141);
                    line(var0, var1, 12835301, 5564141);
                    emit(var0, var1, "CRIT", 5, 0.12, 0.12, 0.12, 0.04);
                    break;
                case "deadpoint_dash":
                    line(var0, var1, 12835301, 5564141);
                    emit(var0, var1, "CLOUD", 12, 0.22, 0.12, 0.22, 0.035);
                    break;
                case "faultline_launch":
                    ring(var0, var1, 1.0, 0.12, 18, 16765802, 12835301);
                    ring(var0, var1, 1.65, 0.12, 20, 13014369, 16765802);
                    emit(var0, var3, "CLOUD", 20, 0.6, 0.18, 0.6, 0.045);
                    break;
                case "faultline_wave":
                    ring(var0, var1, 1.05, 0.1, 16, 16765802, 16772541);
                    emit(var0, var1, "CLOUD", 8, 0.42, 0.08, 0.42, 0.025);
                    break;
                case "parallax_archer":
                    figure(var0, var1, 16038994, 16774067);
                    emit(var0, var1, "END_ROD", 5, 0.12, 0.35, 0.12, 0.01);
                    break;
                case "parallax_charge":
                    ring(var0, var1, 0.75, 1.15, 18, 16038994, 16774067);
                    emit(var0, var3, "ELECTRIC_SPARK", 8, 0.25, 0.3, 0.25, 0.025);
                    break;
                case "parallax_beam":
                    color(var0, var1, 16765802, 1.2F, 4, 0.05);
                    emit(var0, var1, "END_ROD", 2, 0.05, 0.05, 0.05, 0.005);
                    break;
                case "parallax_ricochet":
                    ring(var0, var1, 0.55, 0.05, 12, 16765802, 14808575);
                    emit(var0, var1, "ELECTRIC_SPARK", 14, 0.18, 0.18, 0.18, 0.1);
                    break;
                case "crescendo_rune":
                    ring(var0, var1, 0.95, 0.15, 18, 16765802, 16774844);
                    ring(var0, var1, 0.6, 0.2, 12, 16765802, 14808575);
                    emit(var0, var3, "ENCHANT", 12, 0.4, 0.35, 0.4, 0.1);
                    break;
                case "crescendo_blade":
                    for (int var6 = 0; var6 < 9; var6++) {
                        color(
                            var0, at(var1, 0.0, -0.55 + var6 * 0.15, 0.0), var6 % 3 == 0 ? 14808575 : 16765802, 1.15F, 1, 0.02
                        );
                    }

                    emit(var0, var1, "END_ROD", 4, 0.08, 0.25, 0.08, 0.015);
                    break;
                case "crescendo_slash":
                    slash(var0, var1, 0.9, 16765802, 16774844);
                    emit(var0, var1, "END_ROD", 4, 0.12, 0.2, 0.12, 0.025);
                    break;
                case "flicker_afterimage":
                    figure(var0, at(var1, 0.0, 0.8, 0.0), 6082238, 14221298);
                    emit(var0, var3, "REVERSE_PORTAL", 6, 0.2, 0.4, 0.2, 0.03);
                    break;
                case "flicker_cut":
                    slash(var0, var1, 1.25, 6082238, 14221298);
                    emit(var0, var3, "CRIT", 9, 0.22, 0.3, 0.22, 0.08);
                    break;
                case "true_hit":
                    emit(var0, var3, "CRIT", 4, 0.18, 0.2, 0.18, 0.06);
                    break;
                default:
                    emit(var0, var3, "END_ROD", 4, 0.2, 0.2, 0.2, 0.02);
            }
        } catch (Throwable var7) {
            if (!warned) {
                warned = true;
                Logger.getLogger("SpreeCore")
                    .log(Level.WARNING, "[Legendary effects] A vanilla particle could not be rendered", var7);
            }
        }
    }

    public static void sound(Object var0, String var1, float var2, float var3) {
        try {
            if (var0 == null || var1 == null) {
                return;
            }

            Object var4 = call(var0, "getWorld");
            Object var5 = call(var0, "getLocation");
            if (!var1.contains(":")) {
                Object var6 = apiField("org.bukkit.Sound", var1);
                var1 = String.valueOf(call(var6, "getKey"));
            }

            if (loaded(var4, var5)) {
                call(var4, "playSound", var5, var1, Math.max(0.75F, Math.min(1.6F, var2)), var3);
            }
        } catch (Throwable var7) {
            LegendaryRepair217.warn("Sound " + var1, var7);
        }
    }
}
