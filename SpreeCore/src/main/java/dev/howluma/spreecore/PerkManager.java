package dev.howluma.spreecore;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PerkManager implements Listener {
    private final SpreeCorePlugin plugin;
    private final Map<PerkType, NamespacedKey> modifierKeys = new EnumMap<>(PerkType.class);

    PerkManager(SpreeCorePlugin plugin) {
        this.plugin = plugin;

        for (PerkType type : PerkType.values()) {
            this.modifierKeys.put(type, new NamespacedKey(plugin, "perk_" + type.id));
        }
    }

    private String key(PerkType type, String suffix) {
        return "perks." + type.id + "." + suffix;
    }

    public boolean enabled() {
        return this.plugin.getConfig().getBoolean("perks.enabled", true);
    }

    private boolean allowed(PerkType type) {
        return this.plugin.getConfig().getBoolean(this.key(type, "enabled"), true);
    }

    private int cap(PerkType type) {
        return Math.max(0, Math.min(8, this.plugin.getConfig().getInt(this.key(type, "max-copies"), type.defaultMaxCopies)));
    }

    private double perCopy(PerkType type) {
        double configured = this.plugin.getConfig().getDouble(this.key(type, "per-copy"), type.defaultPerCopy);
        return Double.isFinite(configured) ? Math.max(0.0, Math.min(0.1, configured)) : type.defaultPerCopy;
    }

    public List<PerkManager.Award> ensureRolls(PlayerDataStore.Profile var1) {
        return List.of();
    }

    public void initializeExisting() {
    }

    public int stacks(PlayerDataStore.Profile var1, PerkType var2) {
        return Season3.stacks(var1, var2);
    }

    public double bonus(Player var1, PerkType var2) {
        return Season3.perkBonus(var1, var2);
    }

    private static String format(double n) {
        return BigDecimal.valueOf(Math.round(n * 100.0) / 100.0).stripTrailingZeros().toPlainString();
    }

    private void sync(Player player, PerkType type, Attribute attribute, Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            double desired = this.bonus(player, type);
            NamespacedKey key = this.modifierKeys.get(type);
            AttributeModifier previous = null;

            for (AttributeModifier modifier : instance.getModifiers()) {
                if (modifier.getKey().equals(key)) {
                    previous = modifier;
                    break;
                }
            }

            if (previous == null
                || !(Math.abs(previous.getAmount() - desired) < 1.0E-9)
                || previous.getOperation() != operation) {
                if (previous != null) {
                    instance.removeModifier(previous);
                }

                if (desired != 0.0) {
                    instance.addTransientModifier(new AttributeModifier(key, desired, operation));
                }
            }
        }
    }

    public void refresh(Player player) {
        if (!player.isDead()) {
            this.ensureRolls(this.plugin.data().get(player));
            this.sync(player, PerkType.AGILITY, Attribute.MOVEMENT_SPEED, Operation.ADD_SCALAR);
            this.sync(player, PerkType.DEXTERITY, Attribute.ATTACK_SPEED, Operation.MULTIPLY_SCALAR_1);
            this.sync(player, PerkType.STABILITY, Attribute.KNOCKBACK_RESISTANCE, Operation.ADD_NUMBER);
            this.plugin.capacity().refresh(player);
        }
    }

    public void clear(Player player) {
        for (Entry<PerkType, Attribute> pair : Map.of(
                PerkType.AGILITY,
                Attribute.MOVEMENT_SPEED,
                PerkType.DEXTERITY,
                Attribute.ATTACK_SPEED,
                PerkType.STABILITY,
                Attribute.KNOCKBACK_RESISTANCE
            )
            .entrySet()) {
            AttributeInstance instance = player.getAttribute(pair.getValue());
            if (instance != null) {
                NamespacedKey key = this.modifierKeys.get(pair.getKey());

                for (AttributeModifier modifier : instance.getModifiers()) {
                    if (modifier.getKey().equals(key)) {
                        instance.removeModifier(modifier);
                        break;
                    }
                }
            }
        }
    }

    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.clear(player);
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        this.clear(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void dealt(EntityDamageByEntityEvent var1) {
        Season3.ordinaryPower(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void taken(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && !(event.getDamage() <= 0.0)) {
            if (event.getCause() != DamageCause.VOID && event.getCause() != DamageCause.KILL) {
                double amount = this.bonus(player, PerkType.FORTITUDE);
                if (amount > 0.0) {
                    event.setDamage(event.getDamage() * (1.0 - amount));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void healed(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof Player player && !(event.getAmount() <= 0.0)) {
            double amount = this.bonus(player, PerkType.RESTORATION);
            if (amount > 0.0) {
                event.setAmount(event.getAmount() * (1.0 + amount));
            }
        }
    }

    public record Award(int milestone, PerkType type) {
    }
}
