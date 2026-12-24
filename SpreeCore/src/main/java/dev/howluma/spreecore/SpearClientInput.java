package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class SpearClientInput {
    static ItemStack inputView(ItemStack var0) {
        if (var0 != null && !var0.isEmpty() && var0.is(Items.WOODEN_SPEAR)) {
            Float var1 = var0.get(DataComponents.MINIMUM_ATTACK_CHARGE);
            if (var1 != null && !(var1 <= 0.0F)) {
                ItemStack var2 = var0.copy();
                var2.set(DataComponents.MINIMUM_ATTACK_CHARGE, 0.0F);
                return var2;
            } else {
                return var0;
            }
        } else {
            return var0;
        }
    }

    static boolean prepared(int var0, int var1) {
        return var1 >= 0 && var1 < 9 && (var0 & 1 << var1) != 0;
    }

    static int hotbarSlot(int var0, int var1) {
        if (var0 == 0 && var1 >= 36 && var1 <= 44) {
            return var1 - 36;
        } else {
            return var0 == -2 && var1 >= 0 && var1 <= 8 ? var1 : -1;
        }
    }

    static Object rewrite(Object var0, int var1) {
        if (var1 == 0) {
            return var0;
        }

        if (var0 instanceof ClientboundContainerSetSlotPacket var9) {
            if (!prepared(var1, hotbarSlot(var9.getContainerId(), var9.getSlot()))) {
                return var9;
            }

            ItemStack var11 = inputView(var9.getItem());
            return var11 == var9.getItem()
                ? var9
                : new ClientboundContainerSetSlotPacket(var9.getContainerId(), var9.getStateId(), var9.getSlot(), var11);
        } else if (var0 instanceof ClientboundContainerSetContentPacket var8) {
            if (var8.containerId() != 0) {
                return var8;
            }

            List var10 = var8.items();
            ArrayList var4 = null;

            for (int var5 = 36; var5 < Math.min(45, var10.size()); var5++) {
                if (prepared(var1, var5 - 36)) {
                    ItemStack var6 = (ItemStack)var10.get(var5);
                    ItemStack var7 = inputView(var6);
                    if (var7 != var6) {
                        if (var4 == null) {
                            var4 = new ArrayList(var10);
                        }

                        var4.set(var5, var7);
                    }
                }
            }

            return var4 == null
                ? var8
                : new ClientboundContainerSetContentPacket(var8.containerId(), var8.stateId(), var4, var8.carriedItem());
        } else if (var0 instanceof ClientboundSetPlayerInventoryPacket var2) {
            if (!prepared(var1, var2.slot())) {
                return var2;
            }

            ItemStack var3 = inputView(var2.contents());
            return var3 == var2.contents() ? var2 : new ClientboundSetPlayerInventoryPacket(var2.slot(), var3);
        } else {
            return var0;
        }
    }
}
