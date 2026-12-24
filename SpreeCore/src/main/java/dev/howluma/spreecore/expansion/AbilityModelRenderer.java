package dev.howluma.spreecore.expansion;

import dev.howluma.spreecore.LegendaryFx216;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;

public final class AbilityModelRenderer {
    public static final Set<String> EFFECTS = Set.of(
        "abyssal_exchange",
        "aquifer_wave",
        "blood_butcher_cleave",
        "bloodsbane_echo",
        "crescendo_blade",
        "crescendo_rune",
        "crescendo_slash",
        "crimson_thread",
        "darkheart_sweep",
        "deadpoint_dash",
        "faultline_launch",
        "faultline_wave",
        "flicker_afterimage",
        "flicker_cut",
        "hailstorm_bullet",
        "hailstorm_railshot",
        "hailstorm_frenzy",
        "parallax_archer",
        "parallax_beam",
        "parallax_ricochet",
        "phantom_thrust",
        "soulbound_chain",
        "stormbreaker_cloud",
        "tundra_freeze"
    );
    private static final Set<String> WARNED = new HashSet<>();

    private AbilityModelRenderer() {
    }

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    private static Object quiet(Object var0, String var1, Object... var2) {
        try {
            return var0 == null ? null : call(var0, var1, var2);
        } catch (Throwable var4) {
            return null;
        }
    }

    private static void warn(Object var0, String var1, Throwable var2) {
        if (WARNED.add(var1 + ":" + var2.getClass().getSimpleName())) {
            if (quiet(var0, "getLogger") instanceof Logger var4) {
                var4.warning("[Legendary FX] " + var1 + ": " + var2);
            }
        }
    }

    private static Object value(String var0, String var1) throws Exception {
        return Enum.valueOf(Class.forName(var0).asSubclass(Enum.class), var1);
    }

    private static Object particle(Object var0, Object var1, String var2, int var3, double var4) {
        try {
            Object var6 = value("org.bukkit.Particle", var2);
            return call(var0, "spawnParticle", var6, var1, var3, var4, var4 * 0.65, var4);
        } catch (Throwable var7) {
            return null;
        }
    }

    private static void effectParticles(Object var0, Object var1, String var2) {
        LegendaryFx216.render(var0, var1, var2);
    }

    public static boolean spawn(Object var0, Object var1, String var2, int var3) {
        if (EFFECTS.contains(var2) && var0 != null && var1 != null) {
            try {
                Object var4 = call(var1, "getLocation");
                Object var5 = call(var1, "getWorld");
                if (var4 != null && var5 != null) {
                    effectParticles(var5, var4, var2);
                    return true;
                } else {
                    return false;
                }
            } catch (Throwable var6) {
                warn(var0, var2, var6);
                return false;
            }
        } else {
            return false;
        }
    }
}
