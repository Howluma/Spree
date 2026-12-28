package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.ExplosionResult;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.plugin.java.JavaPlugin;

final class TntChainIgnition {
    private static final Map<Entity, Float> POWERS = new WeakHashMap<>();
    private static final double[][] DIRECTIONS = directions();
    private static final float STEP_LOSS = 0.22500001F;
    private static final double STEP = 0.3F;
    private static final float TNT_LOSS = 0.09F;

    private TntChainIgnition() {
    }

    static void rememberPower(ExplosionPrimeEvent var0) {
        Entity var1 = var0.getEntity();
        if (var1 instanceof TNTPrimed || var1 instanceof ExplosiveMinecart) {
            if (var0.isCancelled()) {
                POWERS.remove(var1);
            } else {
                POWERS.put(var1, var0.getRadius());
            }
        }
    }

    static boolean eligible(EntityExplodeEvent var0) {
        Entity var1 = var0.getEntity();
        ExplosionResult var2 = var0.getExplosionResult();
        return !var0.isCancelled()
            && (var1 instanceof TNTPrimed || var1 instanceof ExplosiveMinecart)
            && (var2 == ExplosionResult.DESTROY || var2 == ExplosionResult.DESTROY_WITH_DECAY);
    }

    static List<Block> retainedTnt(EntityExplodeEvent var0) {
        if (!eligible(var0)) {
            return List.of();
        }

        ArrayList var1 = new ArrayList();

        for (Block var3 : var0.blockList()) {
            if (var3.getType() == Material.TNT) {
                var1.add(var3);
            }
        }

        return var1;
    }

    static void restoreTnt(EntityExplodeEvent var0, List<Block> var1) {
        if (!var1.isEmpty() && eligible(var0)) {
            HashSet var2 = new HashSet<>(var0.blockList());

            for (Block var4 : var1) {
                if (var4.getType() == Material.TNT && var2.add(var4)) {
                    var0.blockList().add(var4);
                }
            }
        }
    }

    static void expand(JavaPlugin var0, EntityExplodeEvent var1) {
        Float var2 = POWERS.remove(var1.getEntity());
        if (eligible(var1) && var0.getConfig().getBoolean("tnt-chain-ignition.ignore-cobweb-resistance", true)) {
            float var3 = var2 != null ? var2 : (var1.getEntity() instanceof TNTPrimed var4 ? var4.getYield() : 0.0F);
            if (Float.isFinite(var3) && !(var3 <= 0.0F) && !(var3 > 12.0F)) {
                boolean var7 = false;

                for (Block var6 : var1.blockList()) {
                    if (var6.getType() == Material.COBWEB) {
                        var7 = true;
                        break;
                    }
                }

                if (var7) {
                    trace(var1, var3, ThreadLocalRandom.current());
                }
            }
        }
    }

    private static double[][] directions() {
        ArrayList<double[]> var0 = new ArrayList<>(1352);

        for (int var1 = 0; var1 < 16; var1++) {
            for (int var2 = 0; var2 < 16; var2++) {
                for (int var3 = 0; var3 < 16; var3++) {
                    if (var1 == 0 || var1 == 15 || var2 == 0 || var2 == 15 || var3 == 0 || var3 == 15) {
                        double var4 = var1 / 15.0 * 2.0 - 1.0;
                        double var6 = var2 / 15.0 * 2.0 - 1.0;
                        double var8 = var3 / 15.0 * 2.0 - 1.0;
                        double var10 = Math.sqrt(var4 * var4 + var6 * var6 + var8 * var8);
                        var0.add(new double[]{var4 / var10 * 0.3F, var6 / var10 * 0.3F, var8 / var10 * 0.3F});
                    }
                }
            }
        }

        return var0.toArray(new double[0][]);
    }

    private static Material type(World var0, TntChainIgnition.Pos var1, Map<TntChainIgnition.Pos, Material> var2) {
        Material var3 = (Material)var2.get(var1);
        if (var3 != null) {
            return var3;
        } else if (var1.y >= var0.getMinHeight()
            && var1.y < var0.getMaxHeight()
            && var0.isChunkLoaded(var1.x >> 4, var1.z >> 4)) {
            Material var4 = var0.getBlockAt(var1.x, var1.y, var1.z).getType();
            var2.put(var1, var4);
            return var4;
        } else {
            return null;
        }
    }

    static void trace(EntityExplodeEvent var0, float var1, Random var2) {
        Location var3 = var0.getLocation();
        World var4 = var3.getWorld();
        if (var4 != null) {
            double var5 = var3.getX();
            double var7 = var3.getY();
            double var9 = var3.getZ();
            if (Double.isFinite(var5) && Double.isFinite(var7) && Double.isFinite(var9)) {
                HashSet var11 = new HashSet<>(var0.blockList());
                HashMap var12 = new HashMap();

                for (double[] var16 : DIRECTIONS) {
                    float var17 = var1 * (0.7F + var2.nextFloat() * 0.6F);
                    double var18 = var5;
                    double var20 = var7;
                    double var22 = var9;
                    boolean var24 = false;

                    for (int var25 = 0; var25 < 128 && var17 > 0.0F; var22 += var16[2]) {
                        TntChainIgnition.Pos var26 = new TntChainIgnition.Pos(
                            (int)Math.floor(var18), (int)Math.floor(var20), (int)Math.floor(var22)
                        );
                        Material var27 = type(var4, var26, var12);
                        if (var27 == null) {
                            break;
                        }

                        if (!var27.isAir()) {
                            if (var27 == Material.COBWEB) {
                                var24 = true;
                            } else {
                                if (var27 != Material.TNT) {
                                    break;
                                }

                                var17 -= 0.09F;
                                if (var24 && var17 > 0.0F) {
                                    Block var28 = var4.getBlockAt(var26.x, var26.y, var26.z);
                                    if (var11.add(var28)) {
                                        var0.blockList().add(var28);
                                    }
                                }
                            }
                        }

                        var25++;
                        var17 -= 0.22500001F;
                        var18 += var16[0];
                        var20 += var16[1];
                    }
                }
            }
        }
    }

    private record Pos(int x, int y, int z) {
    }
}
