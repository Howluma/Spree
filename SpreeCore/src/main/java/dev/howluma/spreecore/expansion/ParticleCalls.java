package dev.howluma.spreecore.expansion;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;

public final class ParticleCalls {
    private ParticleCalls() {
    }

    public static boolean accepts(Object var0, String var1, Object[] var2) {
        return "spawnParticle".equals(var1)
            && var0 instanceof World
            && var2 != null
            && var2.length >= 3
            && var2[0] instanceof Particle
            && var2[1] instanceof Location
            && var2[2] instanceof Integer;
    }

    public static Object spawn(Object var0, String var1, Object[] var2) {
        World var3 = (World)var0;
        Particle var4 = (Particle)var2[0];
        Location var5 = (Location)var2[1];
        int var6 = (Integer)var2[2];
        switch (var2.length) {
            case 3:
                var3.spawnParticle(var4, var5, var6);
                break;
            case 4:
                var3.spawnParticle(var4, var5, var6, var2[3]);
                break;
            case 5:
            default:
                throw new IllegalArgumentException("Unsupported particle argument count: " + var2.length);
            case 6:
                var3.spawnParticle(var4, var5, var6, doubleAt(var2, 3), doubleAt(var2, 4), doubleAt(var2, 5));
                break;
            case 7:
                if (var2[6] instanceof Number && var4.getDataType() == Void.class) {
                    var3.spawnParticle(
                        var4, var5, var6, doubleAt(var2, 3), doubleAt(var2, 4), doubleAt(var2, 5), doubleAt(var2, 6), null
                    );
                } else if (var2[6] instanceof Number && !var4.getDataType().isInstance(var2[6])) {
                    var3.spawnParticle(
                        var4, var5, var6, doubleAt(var2, 3), doubleAt(var2, 4), doubleAt(var2, 5), doubleAt(var2, 6), null
                    );
                } else {
                    var3.spawnParticle(var4, var5, var6, doubleAt(var2, 3), doubleAt(var2, 4), doubleAt(var2, 5), var2[6]);
                }
                break;
            case 8:
                var3.spawnParticle(
                    var4, var5, var6, doubleAt(var2, 3), doubleAt(var2, 4), doubleAt(var2, 5), doubleAt(var2, 6), var2[7]
                );
                break;
            case 9:
                var3.spawnParticle(
                    var4,
                    var5,
                    var6,
                    doubleAt(var2, 3),
                    doubleAt(var2, 4),
                    doubleAt(var2, 5),
                    doubleAt(var2, 6),
                    var2[7],
                    ((Boolean)var2[8]).booleanValue()
                );
        }

        return null;
    }

    private static double doubleAt(Object[] var0, int var1) {
        return ((Number)var0[var1]).doubleValue();
    }
}
