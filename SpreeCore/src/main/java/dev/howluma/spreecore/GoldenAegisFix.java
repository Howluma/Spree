package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent.Action;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.potion.PotionEffectType;

final class GoldenAegisFix {
    private static final NamespacedKey KEY = new NamespacedKey("spreecore", "golden_aegis_bonus");
    private static final Map<UUID, GoldenAegisFix.Active> ACTIVE = new HashMap<>();

    static boolean grant(Player var0, double var1) {
        if (var0.isOnline() && !var0.isDead() && var0.hasPotionEffect(PotionEffectType.ABSORPTION)) {
            if (Double.isFinite(var1) && !(var1 <= var0.getAbsorptionAmount() + 0.01)) {
                clear(var0);
                AttributeInstance var3 = var0.getAttribute(Attribute.MAX_ABSORPTION);
                if (var3 == null) {
                    return false;
                }

                double var4 = var0.getAbsorptionAmount();
                double var6 = var3.getValue();
                if (var1 <= var4 + 0.01) {
                    return false;
                }

                double var8 = Math.max(0.0, var1 - var6);
                if (var8 > 0.0) {
                    AttributeModifier var10 = new AttributeModifier(KEY, var8, Operation.ADD_NUMBER);
                    var3.addTransientModifier(var10);
                    ACTIVE.put(var0.getUniqueId(), new GoldenAegisFix.Active(var0, var10, var6));
                }

                var0.setAbsorptionAmount(Math.min(var1, var3.getValue()));
                if (var0.getAbsorptionAmount() <= var4 + 0.01) {
                    clear(var0);
                    return false;
                } else {
                    return true;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static void remove(GoldenAegisFix.Active var0) {
        Player var1 = var0.player();
        AttributeInstance var2 = var1.getAttribute(Attribute.MAX_ABSORPTION);
        if (var2 != null) {
            double var3 = var1.getAbsorptionAmount();
            var2.removeModifier(var0.modifier());
            double var5 = Math.min(var3, var2.getValue());
            if (!var1.isDead() && var1.getAbsorptionAmount() > var5) {
                var1.setAbsorptionAmount(var5);
            }
        }
    }

    static void clear(Player var0) {
        GoldenAegisFix.Active var1 = ACTIVE.remove(var0.getUniqueId());
        if (var1 != null) {
            remove(var1);
        }
    }

    static void onConsume(PlayerItemConsumeEvent var0) {
        if (!ACTIVE.isEmpty() && !var0.isCancelled()) {
            Material var1 = var0.getItem().getType();
            if (var1 == Material.GOLDEN_APPLE || var1 == Material.ENCHANTED_GOLDEN_APPLE) {
                clear(var0.getPlayer());
            }
        }
    }

    static void onEffect(EntityPotionEffectEvent var0) {
        if (!ACTIVE.isEmpty() && !var0.isCancelled() && var0.getModifiedType() == PotionEffectType.ABSORPTION) {
            if (var0.getAction() != Action.CHANGED || var0.isOverride()) {
                if (var0.getEntity() instanceof Player var1) {
                    clear(var1);
                }
            }
        }
    }

    static void tick(SpreeCorePlugin var0) {
        if (!ACTIVE.isEmpty()) {
            Iterator var1 = ACTIVE.values().iterator();

            while (var1.hasNext()) {
                GoldenAegisFix.Active var2 = (GoldenAegisFix.Active)var1.next();
                Player var3 = var2.player();
                if (!var3.isOnline()
                    || var3.isDead()
                    || !var3.hasPotionEffect(PotionEffectType.ABSORPTION)
                    || var3.getAbsorptionAmount() <= var2.normalCap()
                    || !var0.progression().hasTalent(var3, "golden_aegis")) {
                    var1.remove();
                    remove(var2);
                }
            }
        }
    }

    private record Active(Player player, AttributeModifier modifier, double normalCap) {
    }
}
