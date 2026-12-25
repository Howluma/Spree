package dev.howluma.spreecore;

import java.math.BigDecimal;
import java.util.ArrayList;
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
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityPotionEffectEvent.Action;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectTypeCategory;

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
        double limit = type == PerkType.CAPACITY ? 16.0 : 0.1;
        return Double.isFinite(configured) ? Math.max(0.0, Math.min(limit, configured)) : type.defaultPerCopy;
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

    public String[] detailLore(PerkType type, PlayerDataStore.Profile profile) {
        int active = this.stacks(profile, type);
        int earned = PerkMath.copies(profile.perkRolls, type, 30);
        double per = this.perCopy(type);
        double total = Math.min(hardBonusLimit(type), active * per);
        List<String> lore = new ArrayList<>();
        lore.add("&7Effect: &f" + type.effectDescription());
        if (!type.effectNote().isBlank()) {
            lore.add("&8" + type.effectNote());
        }

        lore.add("&7Per copy: &b" + bonusDescription(type, per));
        lore.add("&7Current bonus: &a" + bonusDescription(type, total));
        lore.add("&7Copies: &f" + active + " active &8/ &f" + earned + " earned &8/ &f" + this.cap(type) + " max");
        if (!this.enabled() || !this.allowed(type)) {
            lore.add("&cThis Perk is disabled in server settings");
        } else if (profile.streak <= 0) {
            lore.add("&8Inactive until positive Spree");
        }

        return lore.toArray(String[]::new);
    }

    private static double hardBonusLimit(PerkType type) {
        return type == PerkType.REACH ? 0.2 : (type == PerkType.SCALE ? 0.15 : (type == PerkType.CAPACITY ? 32.0 : 0.3));
    }

    private static String bonusDescription(PerkType type, double value) {
        if (type == PerkType.CAPACITY) {
            return "+" + format(value) + " items per stack";
        }

        if (type == PerkType.REACH) {
            return "+" + format(value) + " blocks entity reach";
        }

        String amount = format(value * 100.0) + "%";

        return switch (type) {
            case POWER -> "+" + amount + " hit/projectile damage";
            case FORTITUDE -> "-" + amount + " incoming damage";
            case AGILITY -> "+" + amount + " movement speed";
            case DEXTERITY -> "+" + amount + " attack speed";
            case RESTORATION -> "+" + amount + " healing received";
            case STABILITY -> "+" + amount + " knockback resistance";
            case ENDURANCE -> "-" + amount + " hunger exhaustion";
            case EFFICIENCY -> "+" + amount + " mining speed";
            case PRESERVATION -> "+" + amount + " item durability preserved";
            case INSIGHT -> "+" + amount + " experience gained";
            case SCALE -> "-" + amount + " size and hitbox";
            case ALCHEMY -> "+" + amount + " beneficial potion duration";
            default -> "+" + amount;
        };
    }

    public String[] activeLore(PlayerDataStore.Profile profile) {
        List<String> lines = new ArrayList<>();

        for (PerkType type : PerkType.values()) {
            int copies = this.stacks(profile, type);
            if (copies > 0) {
                double amount = Math.min(
                    type == PerkType.REACH ? 0.2 : (type == PerkType.SCALE ? 0.15 : (type == PerkType.CAPACITY ? 32.0 : 0.3)),
                    copies * this.perCopy(type)
                );
                String unit = type == PerkType.REACH
                    ? format(amount) + " blocks"
                    : (type == PerkType.CAPACITY ? format(amount) + " items" : format(amount * 100.0) + "%");

                String subject = switch (type) {
                    case POWER -> " damage dealt";
                    case FORTITUDE -> " damage resistance";
                    case AGILITY -> " movement speed";
                    case DEXTERITY -> " attack speed";
                    case RESTORATION -> " healing received";
                    case STABILITY -> " knockback resistance";
                    case ENDURANCE -> " lower hunger exhaustion";
                    case EFFICIENCY -> " block-breaking speed";
                    case PRESERVATION -> " durability saved";
                    case INSIGHT -> " XP earned";
                    case SCALE -> " player size";
                    case ALCHEMY -> " beneficial potion duration";
                    case REACH -> " entity reach";
                    case CAPACITY -> " per inventory stack";
                };
                String sign = type == PerkType.SCALE ? "-" : "+";
                lines.add("&9" + type.display + " &8x" + copies + " &7(" + sign + unit + subject + ")");
            }
        }

        return lines.isEmpty() ? new String[]{"&8No active Perks"} : lines.toArray(String[]::new);
    }

    private static String format(double n) {
        return BigDecimal.valueOf(Math.round(n * 100.0) / 100.0).stripTrailingZeros().toPlainString();
    }

    private void sync(Player player, PerkType type, Attribute attribute, Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            double desired = type == PerkType.SCALE ? -this.bonus(player, type) : this.bonus(player, type);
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
            this.sync(player, PerkType.EFFICIENCY, Attribute.BLOCK_BREAK_SPEED, Operation.MULTIPLY_SCALAR_1);
            this.sync(player, PerkType.REACH, Attribute.ENTITY_INTERACTION_RANGE, Operation.ADD_NUMBER);
            this.sync(player, PerkType.SCALE, Attribute.SCALE, Operation.MULTIPLY_SCALAR_1);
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
                Attribute.KNOCKBACK_RESISTANCE,
                PerkType.EFFICIENCY,
                Attribute.BLOCK_BREAK_SPEED,
                PerkType.REACH,
                Attribute.ENTITY_INTERACTION_RANGE,
                PerkType.SCALE,
                Attribute.SCALE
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
        CombatExtensions.marksman(var1);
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

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void potionChanged(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (PotionDurationMath.isPotionSource(event.getCause())) {
                if (event.getAction() == Action.ADDED || event.getAction() == Action.CHANGED) {
                    PotionEffect effect = event.getNewEffect();
                    if (effect != null
                        && !effect.isInfinite()
                        && effect.getDuration() >= 20
                        && !effect.getType().isInstant()
                        && effect.getType().getCategory() == PotionEffectTypeCategory.BENEFICIAL) {
                        int extraTicks = PotionDurationMath.extraTicks(
                            effect.getDuration(), this.bonus(player, PerkType.ALCHEMY)
                        );
                        if (extraTicks > 0) {
                            Bukkit.getScheduler()
                                .runTask(
                                    this.plugin,
                                    () -> {
                                        if (player.isOnline() && !player.isDead()) {
                                            PotionEffect current = player.getPotionEffect(effect.getType());
                                            if (current != null
                                                && !current.isInfinite()
                                                && current.getAmplifier() == effect.getAmplifier()) {
                                                int elapsed = effect.getDuration() - current.getDuration();
                                                if (elapsed >= 0 && elapsed <= 4) {
                                                    int upgraded = Math.min(2147483646, current.getDuration() + extraTicks);
                                                    if (upgraded > current.getDuration()) {
                                                        player.addPotionEffect(current.withDuration(upgraded), true);
                                                    }
                                                }
                                            }
                                        }
                                    }
                                );
                        }
                    }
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

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void exhausted(EntityExhaustionEvent event) {
        if (event.getEntity() instanceof Player player && !(event.getExhaustion() <= 0.0F)) {
            double amount = this.bonus(player, PerkType.ENDURANCE);
            if (amount > 0.0) {
                event.setExhaustion((float)(event.getExhaustion() * (1.0 - amount)));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void durability(PlayerItemDamageEvent event) {
        int damage = event.getDamage();
        if (damage > 0) {
            Player player = event.getPlayer();
            double amount = this.bonus(player, PerkType.PRESERVATION);
            if (!(amount <= 0.0)) {
                PlayerDataStore.Profile profile = this.plugin.data().get(player);
                double credit = profile.durabilityCredit + damage * amount;
                int saved = Math.min(damage, (int)Math.floor(credit + 1.0E-9));
                profile.durabilityCredit = PerkMath.fractionalPart(credit - saved);
                this.plugin.data().dirty();
                if (saved >= damage) {
                    event.setCancelled(true);
                } else if (saved > 0) {
                    event.setDamage(damage - saved);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void experience(PlayerExpChangeEvent event) {
        int exp = event.getAmount();
        if (exp > 0) {
            PlayerDataStore.Profile profile = this.plugin.data().get(event.getPlayer());
            double amount = this.bonus(event.getPlayer(), PerkType.INSIGHT);
            if (!(amount <= 0.0)) {
                double credit = profile.experienceCredit + exp * amount;
                int extra = (int)Math.floor(credit + 1.0E-9);
                profile.experienceCredit = PerkMath.fractionalPart(credit);
                this.plugin.data().dirty();
                if (extra > 0) {
                    event.setAmount(Math.addExact(exp, Math.min(extra, Integer.MAX_VALUE - exp)));
                }
            }
        }
    }

    public record Award(int milestone, PerkType type) {
    }
}
