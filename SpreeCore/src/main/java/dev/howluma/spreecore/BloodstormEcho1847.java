package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;

public final class BloodstormEcho1847 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.Bloodstorm");
    private static final Set<String> WARNED = new HashSet<>();

    private BloodstormEcho1847() {
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.warning("Bloodstorm " + var0 + ": " + var1);
        }
    }

    private static Object call(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        return CrimsonThreadBridge.call(var0, var1, var2);
    }

    private static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    private static double amount(Object var0, Object var1) throws ReflectiveOperationException {
        double var2 = ((Number)call(var1, "getFinalDamage")).doubleValue();
        Field var5 = var0.getClass().getDeclaredField("plugin");
        var5.setAccessible(true);
        Object var4 = var5.get(var0);
        Object var6 = call(var4, "getConfig");
        double var7 = ((Number)call(var6, "getDouble", "legendary.weapons.bloodsbane.bloodstorm-echo-fraction", 0.25))
            .doubleValue();
        return Double.isFinite(var2) && Double.isFinite(var7) ? Math.max(0.0, var2) * Math.max(0.0, Math.min(var7, 1.0)) : 0.0;
    }

    private static ThreadLocal<Boolean> echoFlag() throws ReflectiveOperationException {
        Field var0 = BloodsBaneTierBridge.class.getDeclaredField("ECHOING");
        var0.setAccessible(true);
        return (ThreadLocal<Boolean>)var0.get(null);
    }

    private static boolean teammates(Object var0, Object var1) {
        try {
            Object var2 = call(var0, "getScoreboard");
            Object var3 = call(var2, "getEntryTeam", call(var0, "getName"));
            return var3 == null
                ? false
                : yes(call(var3, "hasEntry", call(var1, "getName"))) && !yes(call(var3, "allowFriendlyFire"));
        } catch (Throwable var4) {
            return false;
        }
    }

    private static void effect(Object var0, Object var1) {
        CrimsonThreadBridge.dustBurst(var1, 16);
        CrimsonThreadBridge.dustBurst(var0, 5);
        CrimsonThreadBridge.sound(var1, "minecraft:entity.player.attack.sweep", 0.72F, 0.65F);
        CrimsonThreadBridge.sound(var0, "minecraft:block.amethyst_cluster.hit", 0.6F, 0.8F);
        CrimsonThreadBridge.action(var0, "&4&lBLOODSTORM &8| &7Echo landed (+25%)");
        CrimsonThreadBridge.action(var1, "&4&lBLOODSTORM &8| &7Echo hit!");
        BloodVisual1854.onEcho(var0, var1);
    }

    public static void schedule(Object var0, Object var1, Object var2, Object var3, Object var4, int var5) {
        try {
            Field var6 = var0.getClass().getDeclaredField("plugin");
            var6.setAccessible(true);
            Object var7 = var6.get(var0);
            Object var8 = Class.forName("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null);
            Runnable var9 = () -> apply(var0, var1, var2, var3, var4);
            call(var8, "runTaskLater", var7, var9, (long)Math.max(1, var5));
        } catch (Throwable var10) {
            warn("echo scheduling", var10);
        }
    }

    public static void apply(Object var0, Object var1, Object var2, Object var3, Object var4) {
        if (var0 != null && var1 != null && var2 != null && var3 != null && var4 != null) {
            try {
                if (yes(call(var3, "isCancelled")) || !BaneEligibility1846.confirmedHit(var1, var2, var3)) {
                    return;
                }

                if (!yes(call(var2, "isValid")) || yes(call(var2, "isDead"))) {
                    return;
                }

                if (yes(call(var2, "isInvulnerable"))) {
                    return;
                }

                double var5 = amount(var0, var3);
                if (!(var5 > 0.0)) {
                    return;
                }

                int var7 = ((Number)call(var2, "getNoDamageTicks")).intValue();
                double var8 = ((Number)call(var2, "getHealth")).doubleValue();
                double var10 = optionalAbsorption(var2);
                ThreadLocal var12 = echoFlag();
                var12.set(Boolean.TRUE);

                try {
                    Object var13 = damageSource(var1);
                    call(var2, "setNoDamageTicks", 0);
                    call(var2, "damage", var5, var13);
                } finally {
                    var12.remove();
                    if (!yes(call(var2, "isDead"))) {
                        int var15 = ((Number)call(var2, "getNoDamageTicks")).intValue();
                        if (var7 > var15) {
                            call(var2, "setNoDamageTicks", var7);
                        }
                    }
                }

                double var21 = ((Number)call(var2, "getHealth")).doubleValue();
                double var22 = optionalAbsorption(var2);
                if (var8 > var21 + 1.0E-4 || var10 > var22 + 1.0E-4) {
                    effect(var1, var2);
                }
            } catch (Throwable var20) {
                warn("echo application", var20);
            }
        }
    }

    private static double optionalAbsorption(Object var0) {
        try {
            return ((Number)call(var0, "getAbsorptionAmount")).doubleValue();
        } catch (Throwable var2) {
            return 0.0;
        }
    }

    private static Object damageSource(Object var0) throws ReflectiveOperationException {
        try {
            Class var1 = Class.forName("org.bukkit.damage.DamageType");
            Object var2 = var1.getField("SONIC_BOOM").get(null);
            Class var3 = Class.forName("org.bukkit.damage.DamageSource");
            Object var4 = var3.getMethod("builder", var1).invoke(null, var2);
            call(var4, "withCausingEntity", var0);
            call(var4, "withDirectEntity", var0);
            return call(var4, "build");
        } catch (InvocationTargetException var5) {
            throw new ReflectiveOperationException(var5.getCause());
        }
    }
}
