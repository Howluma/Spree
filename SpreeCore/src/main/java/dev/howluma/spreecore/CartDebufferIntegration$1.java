package dev.howluma.spreecore;

import java.util.function.DoubleUnaryOperator;
import org.bukkit.event.entity.EntityDamageEvent;

class CartDebufferIntegration$1 implements DoubleUnaryOperator {
    private final EntityDamageEvent val$event;
    CartDebufferIntegration$1(EntityDamageEvent var1) {
        this.val$event = var1;
    }

    @Override
    public double applyAsDouble(double var1) {
        this.val$event.setDamage(var1);
        return this.val$event.getFinalDamage();
    }
}
