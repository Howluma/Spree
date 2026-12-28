package dev.howluma.spreecore;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.FoodProperties;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Interruption: for a few seconds the golden apples of the hit player give less hunger, saturation, regeneration time and
 * absorption. Eating itself is never stopped. Enchanted golden apples count too; their other effects stay as they are.
 */
final class GoldenAppleWeakness implements Listener {
    private static final Map<UUID, Long> until = new HashMap<>();
    /** The weakened apple a player is finishing. The server applies its food and effects in the same tick. */
    private static final Map<UUID, Bite> bites = new HashMap<>();
    /** Share of the absorption that counts while this class adds an absorption effect. */
    private static double granting = 1.0;

    private GoldenAppleWeakness() {
    }

    static void install(SpreeCorePlugin plugin) {
        Bukkit.getPluginManager().registerEvents(new GoldenAppleWeakness(), plugin);
    }

    static boolean apple(Material type) {
        return type == Material.GOLDEN_APPLE || type == Material.ENCHANTED_GOLDEN_APPLE;
    }

    static void weaken(Object player, long now) {
        until.merge(Season3.uuid(player), now + SeasonTalentBalance.j("interruption.window", 1000.0, 0.0), Math::max);
    }

    static boolean active(UUID id) {
        return until.getOrDefault(id, 0L) > System.currentTimeMillis();
    }

    static void clear(UUID id) {
        until.remove(id);
        bites.remove(id);
    }

    /** Ends the weakness without changing an apple that was already eaten. */
    static void cleanse(UUID id) {
        until.remove(id);
    }

    static void prune(long now) {
        until.values().removeIf(end -> end <= now);
    }

    /** The share of {@code what} (hunger, saturation, regeneration or absorption) that this player gets from the item. */
    static double share(Object player, Object item, String what) {
        return Season3.material(item).endsWith("GOLDEN_APPLE") && active(Season3.uuid(player)) ? share(what) : 1.0;
    }

    private static double share(String what) {
        return remaining(SeasonTalentBalance.value("interruption." + what));
    }

    static double remaining(double reductionPercent) {
        return Math.max(0.0, Math.min(1.0, 1.0 - reductionPercent / 100.0));
    }

    static int scaled(int amount, double share) {
        return (int)Math.round(amount * share);
    }

    /** Share of a new absorption effect's hearts that counts, for code that restores them on top of stored hearts. */
    static double granting() {
        return granting;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void consume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        bites.remove(id);
        if (apple(event.getItem().getType()) && active(id)) {
            FoodProperties food = event.getItem().getData(DataComponentTypes.FOOD);
            Bite bite = new Bite(Bukkit.getCurrentTick(), food == null ? 0 : food.nutrition());
            bites.put(id, bite);
            double most = player.getSaturation() + (food == null ? 0.0 : food.saturation() * share("saturation"));
            Season3.next(() -> {
                bites.remove(id, bite);
                if (player.isOnline() && !player.isDead() && player.getSaturation() > most) {
                    player.setSaturation((float)most);
                    // Deep Reserve refills lost saturation, so it must not see this as a loss.
                    SeasonMechanics.satLast.computeIfPresent(id, (key, last) -> (double)player.getSaturation());
                }
            });
        }
    }

    private static Bite bite(UUID id) {
        Bite bite = bites.get(id);
        return bite != null && bite.tick == Bukkit.getCurrentTick() ? bite : null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void hunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && event.getItem() != null && apple(event.getItem().getType())) {
            Bite bite = bite(player.getUniqueId());
            if (bite != null) {
                int gained = Math.min(event.getFoodLevel() - player.getFoodLevel(), scaled(bite.nutrition, share("hunger")));
                event.setFoodLevel(player.getFoodLevel() + gained);
            }
        }
    }

    /** Runs first, so every other rule sees only the weakened effect. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void effect(EntityPotionEffectEvent event) {
        PotionEffect effect = event.getNewEffect();
        if (event.getCause() == EntityPotionEffectEvent.Cause.FOOD
            && effect != null
            && event.getEntity() instanceof Player player
            && bite(player.getUniqueId()) != null) {
            boolean regeneration = effect.getType().equals(PotionEffectType.REGENERATION);
            if (regeneration || effect.getType().equals(PotionEffectType.ABSORPTION)) {
                event.setCancelled(true);
                // Alchemist only extends effects that come straight from food, so its bonus is added here.
                int ticks = effect.getDuration()
                    + PotionDurationMath.extraTicks(effect.getDuration(), Season3.perkBonus(player, PerkType.ALCHEMY));
                if (!regeneration) {
                    absorb(player, effect.withDuration(ticks), share("absorption"));
                } else if (scaled(ticks, share("regeneration")) > 0) {
                    player.addPotionEffect(effect.withDuration(scaled(ticks, share("regeneration"))));
                }
            }
        }
    }

    /** Adds an absorption effect with only a share of its hearts. Absorption the player already has is kept. */
    static void absorb(Player player, PotionEffect effect, double share) {
        double before = player.getAbsorptionAmount();
        double hearts = 4.0 * (effect.getAmplifier() + 1) * share;
        if (hearts > 0.0) {
            grant(player, effect, share);
            double wanted = Math.max(before, hearts);
            if (player.getAbsorptionAmount() > wanted) {
                player.setAbsorptionAmount(wanted);
            }
        }
    }

    private static void grant(Player player, PotionEffect effect, double share) {
        granting = share;
        try {
            player.addPotionEffect(effect);
        } finally {
            granting = 1.0;
        }
    }

    /** Replaces the running absorption effect with a shorter one and leaves the hearts as they are. */
    static void shorten(Player player, PotionEffect effect, double share) {
        double before = player.getAbsorptionAmount();
        player.removePotionEffect(effect.getType());
        grant(player, effect, share);
        if (player.getAbsorptionAmount() != before) {
            player.setAbsorptionAmount(Math.min(before, player.getAttribute(Attribute.MAX_ABSORPTION).getValue()));
        }
    }

    private record Bite(int tick, int nutrition) {
    }
}
