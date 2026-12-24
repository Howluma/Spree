package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

public final class StormVisual1853 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.StormVisual");
    private static final Set<String> WARNED = new HashSet<>();
    private static Object DARK_DUST;
    private static Object BLUE_DUST;
    private static Object SPARK;
    private static Object CLOUD;
    private static Object SMOKE;
    private static Object DARK_OPT;
    private static Object BLUE_OPT;

    private StormVisual1853() {
    }

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.warning("[Tempest visuals] " + var0 + ": " + var1);
        }
    }

    private static Object field(Object var0, String var1) throws Exception {
        Field var2 = var0.getClass().getDeclaredField(var1);
        var2.setAccessible(true);
        return var2.get(var0);
    }

    private static Object staticField(String var0) throws Exception {
        Field var1 = StormbreakerTierBridge.class.getDeclaredField(var0);
        var1.setAccessible(true);
        return var1.get(null);
    }

    private static int ticks(Object var0) throws Exception {
        return ((Number)field(var0, "ticks")).intValue();
    }

    private static Object part(String var0) throws Exception {
        Class var1 = Class.forName("org.bukkit.Particle");
        return Enum.valueOf(var1.asSubclass(Enum.class), var0);
    }

    private static Object opt(int var0, float var1) throws Exception {
        Class var2 = Class.forName("org.bukkit.Color");
        Class var3 = Class.forName("org.bukkit.Particle$DustOptions");
        Object var4 = var2.getMethod("fromRGB", int.class, int.class, int.class)
            .invoke(null, var0 >> 16 & 0xFF, var0 >> 8 & 0xFF, var0 & 0xFF);
        return var3.getConstructor(var2, float.class).newInstance(var4, var1);
    }

    private static void init() {
        if (SPARK == null) {
            try {
                DARK_DUST = part("DUST");
                BLUE_DUST = DARK_DUST;
                DARK_OPT = opt(2635593, 1.35F);
                BLUE_OPT = opt(5094399, 0.9F);
                SPARK = part("ELECTRIC_SPARK");
                CLOUD = part("CLOUD");

                try {
                    SMOKE = part("SMOKE");
                } catch (Throwable var1) {
                    SMOKE = CLOUD;
                }
            } catch (Throwable var2) {
                warn("particle initialization", var2);
                SPARK = null;
            }
        }
    }

    private static double radius() {
        try {
            Object var0 = staticField("plugin");
            Object var1 = call(var0, "getConfig");
            return Math.max(
                2.0,
                Math.min(
                    20.0,
                    ((Number)call(var1, "getDouble", "legendary.weapons.stormbreaker.tempest-radius-blocks", 7.0))
                        .doubleValue()
                )
            );
        } catch (Throwable var2) {
            return 7.0;
        }
    }

    private static void spawn(Object var0, Object var1, Object var2, int var3, Object var4) {
        try {
            call(var0, "spawnParticle", var2, var1, var3, 0.0, 0.0, 0.0, 0.0, var4);
        } catch (Throwable var6) {
            warn("particle rendering", var6);
        }
    }

    private static Object offset(Object var0, double var1, double var3, double var5) throws Exception {
        Object var7 = call(var0, "clone");
        call(var7, "add", var1, var3, var5);
        return var7;
    }

    private static void cloud(Object var0, Object var1, int var2) {
        try {
            for (int var3 = 0; var3 < 12; var3++) {
                double var4 = var3 * 2 * Math.PI / 12.0 + var2 * 0.019;
                double var6 = var3 % 3 == 0 ? 0.5 : (var3 % 3 == 1 ? 1.05 : 1.65);
                double var8 = 3.25 + var3 % 4 * 0.17 + Math.sin(var4 * 2.0) * 0.1;
                Object var10 = offset(var1, var6 * Math.cos(var4), var8, var6 * Math.sin(var4));
                spawn(var0, var10, DARK_DUST, 2, DARK_OPT);
                if (var3 % 3 == 0) {
                    spawn(var0, var10, CLOUD, 1, null);
                }

                if (var3 % 5 == 0) {
                    spawn(var0, var10, SPARK, 1, null);
                }
            }

            for (int var12 = 0; var12 < 3; var12++) {
                double var13 = var2 * 0.07 + var12 * 2 * Math.PI / 3.0;
                Object var14 = offset(var1, Math.cos(var13) * 1.3, 3.45, Math.sin(var13) * 1.3);
                spawn(var0, var14, BLUE_DUST, 1, BLUE_OPT);
            }
        } catch (Throwable var11) {
            warn("canopy rendering", var11);
        }
    }

    private static void perimeter(Object var0, Object var1, double var2, int var4) {
        try {
            for (int var5 = 0; var5 < 36; var5++) {
                double var6 = (Math.PI * 2) * var5 / 36.0 + var4 * 0.005;
                Object var8 = offset(var1, var2 * Math.cos(var6), 0.14, var2 * Math.sin(var6));
                spawn(var0, var8, BLUE_DUST, 1, BLUE_OPT);
                if (var5 % 4 == 0) {
                    spawn(var0, var8, SPARK, 1, null);
                }
            }

            for (int var10 = 0; var10 < 12; var10++) {
                double var11 = (Math.PI * 2) * var10 / 12.0 + var4 * 0.013;
                Object var12 = offset(var1, var2 * 0.66 * Math.cos(var11), 0.25, var2 * 0.66 * Math.sin(var11));
                spawn(var0, var12, DARK_DUST, 1, DARK_OPT);
            }
        } catch (Throwable var9) {
            warn("radius rendering", var9);
        }
    }

    public static void tick(Object var0) {
        try {
            if (var0 == null) {
                return;
            }

            Object var1 = field(var0, "caster");
            UUID var2 = (UUID)field(var0, "id");
            Map var3 = (Map)staticField("STORMS");
            if (var3.get(var2) != var0) {
                return;
            }

            if (!Boolean.TRUE.equals(call(var1, "isOnline")) || Boolean.TRUE.equals(call(var1, "isDead"))) {
                return;
            }

            int var4 = ticks(var0);
            if (var4 < 1) {
                return;
            }

            Object var5 = call(var1, "getWorld");
            if (!var5.equals(field(var0, "world"))) {
                return;
            }

            init();
            if (SPARK == null) {
                return;
            }

            Object var6 = call(var1, "getLocation");
            if (var4 % 6 == 0) {
                cloud(var5, var6, var4);
            }

            if (var4 % 10 == 0) {
                perimeter(var5, var6, radius(), var4);
            }
        } catch (Throwable var7) {
            warn("cloud tick", var7);
        }
    }

    public static void clear() {
        DARK_DUST = null;
        BLUE_DUST = null;
        SPARK = null;
        CLOUD = null;
        SMOKE = null;
        DARK_OPT = null;
        BLUE_OPT = null;
        WARNED.clear();
    }
}
