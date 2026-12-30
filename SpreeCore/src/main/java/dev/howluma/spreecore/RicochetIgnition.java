package dev.howluma.spreecore;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.block.TNTPrimeEvent.PrimeCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

final class RicochetIgnition {
    private static Method nativePrime;

    static void interact(PlayerInteractEvent var0) {
        Player var1 = var0.getPlayer();
        Block var2 = var0.getClickedBlock();
        ItemStack var3 = var0.getItem();
        EquipmentSlot var4 = var0.getHand();
        if (var0.getAction() == Action.RIGHT_CLICK_BLOCK
            && var2 != null
            && var2.getType() == Material.TNT
            && var3 != null
            && var3.getType() == Material.FLINT_AND_STEEL
            && var4 != null
            && var1.isSneaking()
            && SeasonMechanics.combatPlayer(var1)
            && Season3.has(var1, "ricochet")
            && Season3.canUseTnt(var1)
            && !var0.isCancelled()
            && var0.useInteractedBlock() != Result.DENY
            && var0.useItemInHand() != Result.DENY) {
            try {
                if (nativePrime == null) {
                    Method var5 = TntBlock.class
                        .getDeclaredMethod("prime", Level.class, BlockPos.class, LivingEntity.class, BooleanSupplier.class);
                    var5.setAccessible(true);
                    nativePrime = var5;
                }

                Level var11 = (Level)var2.getWorld().getClass().getMethod("getHandle").invoke(var2.getWorld());
                LivingEntity var6 = (LivingEntity)var1.getClass().getMethod("getHandle").invoke(var1);
                BlockPos var7 = new BlockPos(var2.getX(), var2.getY(), var2.getZ());
                BooleanSupplier var8 = () -> {
                    TNTPrimeEvent var2x = new TNTPrimeEvent(var2, PrimeCause.PLAYER, var1, null);
                    Bukkit.getPluginManager().callEvent(var2x);
                    return !var2x.isCancelled() && var2.getType() == Material.TNT;
                };
                var0.setCancelled(true);
                boolean var9 = (Boolean)nativePrime.invoke(null, var11, var7, var6, var8);
                if (!var9) {
                    return;
                }

                if (var2.getType() == Material.TNT) {
                    var2.setType(Material.AIR, false);
                }

                if (var1.getGameMode() != GameMode.CREATIVE) {
                    var1.damageItemStack(var4, 1);
                }

                if (var4 == EquipmentSlot.HAND) {
                    var1.swingMainHand();
                } else {
                    var1.swingOffHand();
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError var10) {
                Season3.warn("Ricochet TNT ignition", var10);
            }
        }
    }
}
