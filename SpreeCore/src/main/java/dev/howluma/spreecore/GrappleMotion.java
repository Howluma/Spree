package dev.howluma.spreecore;

import java.lang.reflect.Method;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

final class GrappleMotion {
    static final int IMPULSE_TICKS = 10;
    private static final double PACKET_SAFE_CAP = 3.6;

    private GrappleMotion() {
    }

    static Vector velocity(
        Location var0,
        Location var1,
        double var2,
        double var4,
        double var6,
        double var8,
        double var10,
        double var12,
        boolean var14
    ) {
        if (var0.getWorld() != var1.getWorld()) {
            return null;
        }

        Vector var15 = var1.toVector().subtract(var0.toVector());
        double var16 = var15.length();
        if (Double.isFinite(var16)
            && !(var16 < 0.15)
            && !(var16 > var2)
            && Double.isFinite(var4)
            && Double.isFinite(var6)
            && Double.isFinite(var8)
            && Double.isFinite(var10)
            && Double.isFinite(var12)) {
            double var18 = Math.min(3.6, Math.min(var4, var6 + var16 * var8));
            if (!(var18 <= 0.0) && !(var10 < 0.0)) {
                Vector var20 = var15.multiply(var18 / var16);
                double var21 = Math.max(-var10, Math.min(var10, var20.getY() + Math.max(0.0, var12)));
                if (var14 && var20.getX() * var20.getX() + var20.getZ() * var20.getZ() > 1.0E-6) {
                    var21 = Math.max(Math.min(0.08, var10), var21);
                }

                var20.setY(var21);
                if (var20.length() > 3.6) {
                    var20.normalize().multiply(3.6);
                }

                return var20.lengthSquared() > 1.0E-8 ? var20 : null;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    static boolean grantNativeImpulseGrace(Player var0) {
        try {
            Object var1 = var0.getClass().getMethod("getHandle").invoke(var0);
            Method var2 = var1.getClass().getMethod("applyPostImpulseGraceTime", int.class);
            var2.invoke(var1, 10);
            return true;
        } catch (ReflectiveOperationException | LinkageError | SecurityException var3) {
            return false;
        }
    }
}
