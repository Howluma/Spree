package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

public final class ThreadAim1857 {
    private static final Field THREADS;
    private static final Field TARGET;
    private static final Field PLUGIN;
    private static final Method CONFIRM;

    public static void mark(Object var0, Object var1) {
        if (var1 instanceof Player var2) {
            Map var3 = null;
            Object var4 = null;
            UUID var5 = var2.getUniqueId();

            try {
                var3 = (Map)THREADS.get(null);
                var4 = var3.get(var5);
                if (var4 == null || TARGET.get(var4) != null) {
                    return;
                }

                SpreeCorePlugin var6 = (SpreeCorePlugin)PLUGIN.get(var0);
                double var7 = Math.max(
                    1.0,
                    Math.min(
                        128.0,
                        var6.getConfig().getDouble("legendary.weapons.bloodsbane.crimson-thread-target-range-blocks", 32.0)
                    )
                );
                Location var9 = var2.getEyeLocation();
                RayTraceResult var10 = var2.getWorld()
                    .rayTrace(
                        var9,
                        var9.getDirection(),
                        var7,
                        FluidCollisionMode.NEVER,
                        true,
                        0.15,
                        var1x -> var1x instanceof Player var2x
                            && !var5.equals(var2x.getUniqueId())
                            && var2x.isOnline()
                            && !var2x.isDead()
                            && var2x.getGameMode() != GameMode.SPECTATOR
                    );
                if (var10 != null
                    && var10.getHitEntity() instanceof Player var11
                    && var11.getGameMode() != GameMode.CREATIVE
                    && TundraTierBridge.canHitPlayer(var2, var11)
                    && BaneEligibility1846.canPursue(var2, var11)) {
                    CONFIRM.invoke(null, var0, var2, var11, null, var4);
                    if (TARGET.get(var4) != null) {
                        return;
                    }
                }

                var3.remove(var5, var4);
                CrimsonThreadBridge.action(var2, "&4Crimson Thread &8| &7Aim at a visible enemy (" + (int)var7 + " blocks)");
            } catch (ReflectiveOperationException | RuntimeException | LinkageError var13) {
                if (var3 != null && var4 != null) {
                    var3.remove(var5, var4);
                }

                Logger.getLogger("SpreeCore.CrimsonThread").warning("Crosshair targeting: " + var13);
            }
        }
    }

    static {
        try {
            Class<CrimsonThreadBridge> var0 = CrimsonThreadBridge.class;
            Class var1 = Class.forName("dev.howluma.spreecore.CrimsonThreadBridge$ThreadState");
            THREADS = var0.getDeclaredField("THREADS");
            THREADS.setAccessible(true);
            TARGET = var1.getDeclaredField("targetId");
            TARGET.setAccessible(true);
            PLUGIN = LegendaryManager.class.getDeclaredField("plugin");
            PLUGIN.setAccessible(true);
            CONFIRM = var0.getDeclaredMethod("confirmMark", Object.class, Object.class, Object.class, Object.class, var1);
            CONFIRM.setAccessible(true);
        } catch (ReflectiveOperationException var2) {
            throw new ExceptionInInitializerError(var2);
        }
    }
}
