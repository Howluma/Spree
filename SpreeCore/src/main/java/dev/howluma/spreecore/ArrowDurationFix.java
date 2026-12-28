package dev.howluma.spreecore;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

final class ArrowDurationFix {
    private ArrowDurationFix() {
    }

    static int duration(int var0, Object var1) {
        if (var0 <= 0) {
            return var0;
        }

        try {
            if (var1.getClass().getMethod("getHandle").invoke(var1) instanceof AbstractArrow var3) {
                var3.getPickupItemStackOrigin().set(DataComponents.POTION_DURATION_SCALE, 1.0F);
                return var0;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError var4) {
        }

        return (int)Math.min(2147483646L, 8L * var0);
    }
}
