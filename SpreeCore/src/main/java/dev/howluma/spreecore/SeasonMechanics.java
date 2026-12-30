package dev.howluma.spreecore;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.UseEffects;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class SeasonMechanics {
    static final String D = "io.papermc.paper.datacomponent.";
    static final String PE = "io.papermc.paper.event.";
    static final Map<UUID, SeasonMechanics.Use> uses = new HashMap<>();
    static final Map<UUID, Long> propulsion = new HashMap<>();
    static final Map<UUID, Long> repairUntil = new HashMap<>();
    static final Map<UUID, Long> smashChain = new HashMap<>();
    static final Map<UUID, Integer> smashChainTick = new HashMap<>();
    static final Map<UUID, Long> attackedAt = new HashMap<>();
    static final Map<UUID, Map<UUID, Long>> crosswind = new HashMap<>();
    static final Map<UUID, Float> fall = new HashMap<>();
    static final Map<UUID, Boolean> grounded = new HashMap<>();
    static final Map<UUID, Double> satLast = new HashMap<>();
    static final Map<UUID, Integer> cleansedAt = new HashMap<>();
    static final Map<UUID, Integer> turtleTick = new HashMap<>();
    static final Map<UUID, SeasonMechanics.Bounce> bounces = new HashMap<>();
    static final Map<UUID, Object> priorHotbar = new HashMap<>();
    static final Map<UUID, Double> indirect = new HashMap<>();
    static Object task;
    static int tick;
    static final Map<UUID, Long> tntWarnings = new HashMap<>();

    static long now() {
        return System.currentTimeMillis();
    }

    static Object mat(String var0) {
        return Season3.constant("org.bukkit.Material", var0);
    }

    static Object dc(String var0) {
        return Season3.constant("io.papermc.paper.datacomponent.DataComponentTypes", var0);
    }

    static Object component(Object var0, String var1) {
        return var0 == null ? null : Season3.maybe(var0, "getData", dc(var1));
    }

    static Object key(String var0) {
        return Season3.newObj("org.bukkit.NamespacedKey", new Class[]{String.class, String.class}, "spreecore", "s3_" + var0);
    }

    static Object ptype(String var0) {
        return Season3.constant("org.bukkit.persistence.PersistentDataType", var0);
    }

    static Object tag(Object var0, String var1) {
        Object var2 = Season3.maybe(var0, "getPersistentDataContainer");
        return Season3.maybe(var2, "get", key(var1), ptype("STRING"));
    }

    static void tagEntity(Object var0, String var1, String var2) {
        Season3.call(Season3.call(var0, "getPersistentDataContainer"), "set", key(var1), ptype("STRING"), var2);
    }

    static String entityType(Object var0) {
        return Season3.str(Season3.maybe(var0, "getType"));
    }

    static Object vector(double var0, double var2, double var4) {
        return Season3.newObj("org.bukkit.util.Vector", new Class[]{double.class, double.class, double.class}, var0, var2, var4);
    }

    static Object cloneOf(Object var0) {
        return Season3.call(var0, "clone");
    }

    static Object velocity(Object var0) {
        return cloneOf(Season3.call(var0, "getVelocity"));
    }

    static double x(Object var0) {
        return Season3.num(Season3.call(var0, "getX"));
    }

    static double y(Object var0) {
        return Season3.num(Season3.call(var0, "getY"));
    }

    static double z(Object var0) {
        return Season3.num(Season3.call(var0, "getZ"));
    }

    static Object location(Object var0) {
        return Season3.call(var0, "getLocation");
    }

    static double distance(Object var0, Object var1) {
        return !Objects.equals(Season3.call(var0, "getWorld"), Season3.call(var1, "getWorld"))
            ? Double.POSITIVE_INFINITY
            : Season3.num(Season3.call(var0, "distance", var1));
    }

    static Object direction(Object var0, Object var1) {
        Object var2 = Season3.call(var1, "toVector");
        return Season3.call(var2, "subtract", Season3.call(var0, "toVector"));
    }

    static boolean valid(Object var0) {
        return var0 != null && Season3.yes(Season3.maybe(var0, "isValid")) && !Season3.yes(Season3.maybe(var0, "isDead"));
    }

    static boolean combatPlayer(Object var0) {
        return Season3.player(var0)
            && !Season3.yes(Season3.call(var0, "isDead"))
            && Set.of("SURVIVAL", "ADVENTURE").contains(Season3.str(Season3.call(var0, "getGameMode")));
    }

    static boolean enemy(Object var0, Object var1) {
        if (combatPlayer(var0) && combatPlayer(var1) && var0 != var1 && !Season3.uuid(var0).equals(Season3.uuid(var1))) {
            Object var2 = Season3.maybe(var0, "getScoreboard");
            Object var3 = Season3.maybe(var2, "getEntryTeam", Season3.str(Season3.call(var0, "getName")));
            Object var4 = Season3.maybe(var2, "getEntryTeam", Season3.str(Season3.call(var1, "getName")));
            return var3 == null || !var3.equals(var4) || Season3.yes(Season3.maybe(var3, "allowFriendlyFire"));
        } else {
            return false;
        }
    }

    static boolean chance() {
        return ThreadLocalRandom.current().nextDouble() < SeasonTalentBalance.d("scavenger.percent", 0.01, 0.0);
    }

    static boolean isConsumable(Object var0) {
        return var0 != null && component(var0, "CONSUMABLE") != null;
    }

    /**
     * Speed bonus that gives back part of the slowdown the held item really causes. Items without a slowdown, such as
     * spears, get nothing: a fixed bonus made players 2.4 times as fast for as long as they held one ready.
     * The first ticks give nothing either, because a player who only taps the button is not slowed on their own screen.
     */
    static double unburdenedBonus(Player player, ItemStack item) {
        if (player.getActiveItemUsedTime() < 5) {
            return 0.0;
        }

        UseEffects effects = item.getData(DataComponentTypes.USE_EFFECTS);
        double kept = effects == null ? 0.2 : effects.speedMultiplier();
        return kept <= 0.0 || kept >= 1.0 ? 0.0 : SeasonTalentBalance.d("unburdened.percent", 0.01, 0.0) * (1.0 - kept) / kept;
    }

    static Object inventory(Object var0) {
        return Season3.call(var0, "getInventory");
    }

    static Object byUuid(UUID var0) {
        return var0 == null ? null : Season3.stat("org.bukkit.Bukkit", "getPlayer", var0);
    }

    static Object origin(Object var0) {
        Object var1 = Season3.maybe(var0, "getDamageSource");
        Object var2 = Season3.maybe(var1, "getDirectEntity");
        return var2 != null ? var2 : Season3.maybe(var0, "getDamager");
    }

    static Object owner(Object var0) {
        if (Season3.player(var0)) {
            return var0;
        }

        Object var1 = Season3.source(var0);
        if (Season3.player(var1)) {
            return var1;
        }

        Object var2 = tag(var0, "owner");
        if (var2 != null) {
            try {
                return byUuid(UUID.fromString(Season3.str(var2)));
            } catch (IllegalArgumentException var4) {
            }
        }

        return null;
    }

    static Object ownerOfDamage(Object var0) {
        Object var1 = owner(origin(var0));
        return Season3.player(var1) ? var1 : owner(Season3.maybe(Season3.maybe(var0, "getDamageSource"), "getCausingEntity"));
    }

    static boolean isCart(Object var0) {
        return entityType(var0).equals("TNT_MINECART");
    }

    static boolean isTnt(Object var0) {
        return Set.of("TNT", "PRIMED_TNT").contains(entityType(var0));
    }

    static boolean isWind(Object var0) {
        return Set.of("WIND_CHARGE", "BREEZE_WIND_CHARGE").contains(entityType(var0));
    }

    static boolean ordinaryHit(Object var0, Object var1) {
        return Season3.player(var1)
            && Season3.ordinary(var1, Season3.held(var1))
            && Set.of("ENTITY_ATTACK", "ENTITY_SWEEP_ATTACK").contains(Season3.str(Season3.call(var0, "getCause")));
    }

    static boolean critical(Object var0) {
        return (!Season3.yes(Season3.maybe(var0, "isSprinting")) || Onslaught.active(var0))
            && Season3.num(Season3.call(var0, "getFallDistance")) > 0.0
            && !Season3.yes(Season3.call(var0, "isOnGround"))
            && !Season3.yes(Season3.maybe(var0, "isInWater"))
            && !Season3.yes(Season3.maybe(var0, "isInsideVehicle"))
            && !Season3.yes(Season3.maybe(var0, "isClimbing"))
            && Season3.charged(var0);
    }

    static void install() {
        SeismicLanding.install();
        Season3.reg("io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent", "HIGH", true, SeasonMechanics::knockback);
        Season3.reg("entity.EntityDamageByEntityEvent", "HIGH", true, SeasonMechanics::attack);
        Season3.reg("entity.EntityDamageEvent", "HIGHEST", true, SeasonMechanics::finalDamage);
        Season3.reg("entity.EntityDamageByEntityEvent", "MONITOR", true, SeasonMechanics::recordDamage);
        Season3.reg("player.PlayerItemDamageEvent", "HIGHEST", true, SeasonMechanics::wear);
        Season3.reg("player.PlayerItemMendEvent", "HIGH", true, SeasonMechanics::mend);
        Season3.reg(
            "com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent", "HIGH", true, SeasonMechanics::launchConsumable
        );
        Season3.reg("entity.EntityShootBowEvent", "HIGHEST", true, SeasonMechanics::shoot);
        Season3.reg("block.BlockPlaceEvent", "HIGH", true, SeasonMechanics::place);
        Season3.reg("block.BlockPlaceEvent", "MONITOR", true, SeasonMechanics::scavengeWeb);
        Season3.reg("block.TNTPrimeEvent", "HIGH", true, SeasonMechanics::prime);
        Season3.reg("entity.EntityPlaceEvent", "HIGH", true, SeasonMechanics::entityPlace);
        Season3.reg("entity.EntitySpawnEvent", "MONITOR", true, SeasonMechanics::spawn);
        Season3.reg("entity.ProjectileHitEvent", "MONITOR", true, SeasonMechanics::projectileHit);
        Season3.reg("player.PlayerFishEvent", "HIGHEST", true, SeasonMechanics::fish);
        Season3.reg("player.PlayerItemConsumeEvent", "MONITOR", true, SeasonMechanics::consumeItem);
        Season3.reg("entity.PotionSplashEvent", "HIGHEST", true, SeasonMechanics::potionSplash);
        Season3.reg("player.PlayerItemConsumeEvent", "MONITOR", true, SeasonMechanics::turtleDrink);
        Season3.reg("entity.PotionSplashEvent", "MONITOR", true, SeasonMechanics::turtleSplash);
        Season3.reg("entity.AreaEffectCloudApplyEvent", "MONITOR", true, SeasonMechanics::turtleCloud);
        Season3.reg("entity.EntityPotionEffectEvent", "LOWEST", true, SeasonMechanics::fortress);
        Season3.reg("player.PlayerItemHeldEvent", "MONITOR", true, SeasonMechanics::swap);
        Season3.reg(
            "player.PlayerRiptideEvent",
            "MONITOR",
            true,
            var0 -> propulsion.put(
                Season3.uuid(Season3.call(var0, "getPlayer")), now() + SeasonTalentBalance.j("momentum.window", 1000.0, 0.0)
            )
        );
        Season3.reg("player.PlayerQuitEvent", "MONITOR", false, var0 -> cleanup(Season3.call(var0, "getPlayer")));
        Season3.reg("entity.PlayerDeathEvent", "LOWEST", false, var0 -> {
            Object var1 = Season3.call(var0, "getEntity");
            if (Season3.player(var1)) {
                cleanup(var1);
            }
        });
        Season3.reg("inventory.InventoryClickEvent", "MONITOR", true, var0 -> {
            Object var1 = Season3.call(var0, "getWhoClicked");
            if (Season3.player(var1)) {
                Object var2 = Season3.call(Season3.call(var0, "getView"), "getTopInventory");
                Season3.next(() -> {
                    normalizeContainer(var2);
                    if (valid(var1)) {
                        normalizeStale(var1);
                        Object var2x = Season3.call(var1, "getItemOnCursor");
                        if (normalize(var2x)) {
                            Season3.call(var1, "setItemOnCursor", var2x);
                        }
                    }
                });
            }
        });
        Season3.reg("inventory.InventoryDragEvent", "MONITOR", true, var0 -> {
            Object var1 = Season3.call(Season3.call(var0, "getView"), "getTopInventory");
            Season3.next(() -> normalizeContainer(var1));
        });
        Season3.reg("inventory.InventoryOpenEvent", "MONITOR", true, var0 -> {
            Object var1 = Season3.call(var0, "getInventory");
            normalizeContainer(var1);
        });
        Season3.reg("player.PlayerJoinEvent", "MONITOR", false, var0 -> {
            Object var1 = Season3.call(var0, "getPlayer");
            normalizeInventory(var1);
        });
        Season3.reg("player.PlayerDropItemEvent", "LOWEST", false, var0 -> {
            Object var2 = Season3.call(Season3.call(var0, "getItemDrop"), "getItemStack");
            if (normalize(var2)) {
                Season3.call(Season3.call(var0, "getItemDrop"), "setItemStack", var2);
            }
        });
        Season3.reg(
            "io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent", "MONITOR", true, SeasonMechanics::smashAttempt
        );
        task = Season3.call(
            Season3.stat("org.bukkit.Bukkit", "getScheduler"),
            "runTaskTimer",
            Season3.plugin,
            (Runnable)() -> Season3.guard("season mechanics tick", SeasonMechanics::tick),
            1L,
            1L
        );
        Season15Fix.install();
        Season27Netherite.install();
        AftershockMace.install();
    }

    static void shutdown() {
        SeismicLanding.shutdown();
        Season11Fix.shutdown();
        if (task != null) {
            Season3.maybe(task, "cancel");
        }

        for (Object var1 : Season3.online()) {
            Season3.guard("mechanics cleanup", () -> cleanup(var1));
        }

        bounces.clear();
    }

    static void cleanup(Object var0) {
        SeismicLanding.clear(var0);
        Season15Fix.clear(var0);
        Season14Absorption.clear(var0);
        if (Season3.player(var0)) {
            UUID var1 = Season3.uuid(var0);
            tntWarnings.remove(var1);
            cleansedAt.remove(var1);
            turtleTick.remove(var1);
            uses.remove(var1);
            propulsion.remove(var1);
            GoldenAppleWeakness.clear(var1);
            repairUntil.remove(var1);
            fall.remove(var1);
            grounded.remove(var1);
            satLast.remove(var1);
            priorHotbar.remove(var1);
            attackedAt.remove(var1);
            crosswind.remove(var1);
            smashChainTick.remove(var1);
            if (smashChain.remove(var1) != null) {
                applySmashCooldown(var0);
            }

            Season3.attr(var0, "MOVEMENT_SPEED", "item_slowdown", 0.0, "MULTIPLY_SCALAR_1");
            normalizeInventory(var0);
        }
    }

    static void tick() {
        tick++;
        long var0 = now();

        for (Object var3 : Season3.online()) {
            if (combatPlayer(var3)) {
                Season3.guard("season mechanics player tick", () -> tickPlayer(var3, var0));
            } else if (Season3.player(var3)
                && (uses.containsKey(Season3.uuid(var3)) || satLast.containsKey(Season3.uuid(var3)))) {
                Season3.guard("season mechanics cleanup", () -> cleanup(var3));
            }
        }

        if (tick % 20 == 0) {
            crosswind.values().forEach(var2 -> var2.values().removeIf(var2x -> var2x < var0));
            crosswind.values().removeIf(Map::isEmpty);
            attackedAt.values().removeIf(var2 -> var2 + 10000L < var0);
            GoldenAppleWeakness.prune(var0);
        }

        Iterator var4 = bounces.entrySet().iterator();

        while (var4.hasNext()) {
            Entry var5 = (Entry)var4.next();
            if (!bounce((SeasonMechanics.Bounce)var5.getValue())) {
                var4.remove();
            } else {
                var5.setValue(
                    new SeasonMechanics.Bounce(
                        ((SeasonMechanics.Bounce)var5.getValue()).tnt,
                        velocity(((SeasonMechanics.Bounce)var5.getValue()).tnt),
                        ((SeasonMechanics.Bounce)var5.getValue()).until
                    )
                );
            }
        }

        Season11Fix.prune();
    }

    static void tickPlayer(Object var0, long var1) {
        AftershockMace.sync(var0);
        UUID var3 = Season3.uuid(var0);
        if (TickSpread.due(var3, tick, 20)) {
            SeasonVisuals.scan(var0, var1);
        }

        Season27Netherite.heldTick(var0);
        Season14Absorption.tick(var0);
        Season14Absorption.regeneration(var0, tick);
        Season11Fix.tickPlayer(var0);
        boolean var4 = Season3.yes(Season3.maybe(var0, "hasActiveItem"));
        Object var5 = var4 ? Season3.call(var0, "getActiveItem") : null;
        String var6 = Season3.material(var5);
        SeasonMechanics.Use var7 = uses.get(var3);
        if (var4) {
            boolean var8 = isConsumable(var5);
            boolean var9 = var6.equals("BOW");
            int var10 = Season3.integer(Season3.call(var0, "getActiveItemRemainingTime"));
            String var11 = Season3.str(Season3.call(var0, "getActiveItemHand"));
            boolean var12 = var7 == null
                || !var7.material.equals(var6)
                || !var7.hand.equals(var11)
                || var10 > var7.lastRemaining + 1;
            boolean var13 = !var12 && var7.emergency;
            double var14 = var12 ? 0.0 : var7.fraction;
            Season22Consumption.start(var0, var5, var12);
            uses.put(var3, new SeasonMechanics.Use(var6, var11, var10, var14, var13));
        } else {
            uses.remove(var3);
        }

        boolean var18 = var4
            && Season3.has(var0, "unburdened")
            && (isConsumable(var5) || Set.of("BOW", "CROSSBOW", "TRIDENT").contains(var6));
        Season3.attr(
            var0,
            "MOVEMENT_SPEED",
            "item_slowdown",
            var18 ? unburdenedBonus((Player)var0, (ItemStack)var5) : 0.0,
            "MULTIPLY_SCALAR_1"
        );
        if (Season3.has(var0, "free_spirit")
            && !Season3.yes(Season3.call(var0, "isOnGround"))
            && !Season3.yes(Season3.maybe(var0, "isGliding"))
            && !Season3.yes(Season3.maybe(var0, "isInWater"))
            && attackedAt.getOrDefault(var3, 0L) + 300L < var1) {
            airControl(var0);
        }

        boolean var20 = Season3.yes(Season3.call(var0, "isOnGround"));
        float var21 = (float)Season3.num(Season3.call(var0, "getFallDistance"));
        SeismicLanding.sample(var0, var20, var21);
        if (Season3.has(var0, "deep_reserve")) {
            double var22 = Season3.num(Season3.call(var0, "getSaturation"));
            double var23 = satLast.getOrDefault(var3, var22);
            if (var22 < var23 && Season3.state(var0).reserve > 0.0) {
                double var16 = Math.min(var23 - var22, Season3.state(var0).reserve);
                Season3.call(
                    var0, "setSaturation", (float)Math.min(Season3.num(Season3.call(var0, "getFoodLevel")), var22 + var16)
                );
                Season3.state(var0).reserve -= var16;
                Season3.dirty = true;
            }

            satLast.put(var3, Season3.num(Season3.call(var0, "getSaturation")));
        } else {
            satLast.remove(var3);
        }

        if (smashChain.getOrDefault(var3, Long.MAX_VALUE) <= var1
            || smashChain.containsKey(var3) && !Season3.has(var0, "aftershock")) {
            smashChain.remove(var3);
            applySmashCooldown(var0);
        }

        if (TickSpread.due(var3, tick, 5)) {
            projectHands(var0);
            if (Season3.has(var0, "replenishment")) {
                refill(var0);
            } else {
                priorHotbar.remove(var3);
            }
        }

        if (TickSpread.due(var3, tick, 20)) {
            normalizeStale(var0);
        }

        Season22Consumption.refresh(var0);
    }

    static void airControl(Object var0) {
        CombatExtensions.airControl(var0);
    }

    static boolean touchesWeb(Object var0) {
        Object var1 = location(var0);
        Object var2 = Season3.call(var0, "getWorld");
        Object var3 = Season3.call(var0, "getBoundingBox");

        for (int var4 = (int)Math.floor(Season3.num(Season3.call(var3, "getMinX")));
            var4 <= (int)Math.floor(Season3.num(Season3.call(var3, "getMaxX")) - 1.0E-6);
            var4++
        ) {
            for (int var5 = (int)Math.floor(Season3.num(Season3.call(var3, "getMinY")));
                var5 <= (int)Math.floor(Season3.num(Season3.call(var3, "getMaxY")) - 1.0E-6);
                var5++
            ) {
                for (int var6 = (int)Math.floor(Season3.num(Season3.call(var3, "getMinZ")));
                    var6 <= (int)Math.floor(Season3.num(Season3.call(var3, "getMaxZ")) - 1.0E-6);
                    var6++
                ) {
                    if (Season3.str(Season3.call(Season3.call(var2, "getBlockAt", var4, var5, var6), "getType"))
                        .equals("COBWEB")) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    static void knockback(Object var0) {
        Object var1 = Season3.call(var0, "getPushedBy");
        Object var2 = Season3.call(var0, "getEntity");
        Object var3 = cloneOf(Season3.call(var0, "getKnockback"));
        String var4 = Season3.str(Season3.call(var0, "getCause"));
        if (Season3.player(var1)
            && Season3.ordinary(var1, Season3.held(var1))
            && Set.of("ENTITY_ATTACK", "SWEEP_ATTACK", "ATTACK").contains(var4)) {
            int var5 = Season3.copies(var1, "impact");
            if (var5 > 0) {
                Season3.call(
                    var0,
                    "setKnockback",
                    Season3.call(var3, "multiply", 1.0 + SeasonTalentBalance.d("impact.percent", 0.01, 0.0) * var5)
                );
            }
        }

        if (isWind(var1)) {
            Object var6 = owner(var1);
            if (!Season3.player(var6) || !Season3.player(var2)) {
                return;
            }

            if (Season3.uuid(var6).equals(Season3.uuid(var2))) {
                propulsion.put(Season3.uuid(var6), now() + SeasonTalentBalance.j("momentum.window", 1000.0, 0.0));
                if (Season3.has(var6, "webbreaker") && touchesWeb(var6) && Season3.ready(var6, "webbreaker")) {
                    webbreak(var6);
                }
            } else if (enemy(var6, var2)) {
                crosswind.computeIfAbsent(Season3.uuid(var6), var0x -> new HashMap<>())
                    .put(Season3.uuid(var2), now() + SeasonTalentBalance.j("crosswind.window", 1000.0, 0.0));
            }
        }
    }

    static void attack(Object var0) {
        if (!CombatExtensions.bashAttack(var0)) {
            Object var1 = Season3.maybe(var0, "getDamager");
            Object var2 = Season3.call(var0, "getEntity");
            if (Season3.player(var2)) {
                Object var3 = origin(var0);
                if (entityType(var3).equals("ARROW") && "crossbow".equals(tag(var3, "__retired_disruptor"))) {
                    double var4 = Season3.attribute(var2, "ARMOR_TOUGHNESS");
                    double var6 = Season3.attribute(var2, "ARMOR");
                    double var8 = Season3.raw(var0);
                    if (var4 > 0.0 && var6 > 0.0) {
                        double var10 = armorDamage(var8, var6, var4);
                        double var12 = armorDamage(var8, var6, var4 * 0.8);
                        if (var10 > 0.0) {
                            Season3.mult(var0, var12 / var10);
                        }
                    }
                }

                if (ordinaryHit(var0, var1)
                    && !(Season3.beforeAbs(var0) <= 0.0)
                    && enemy(var1, var2)
                    && !indirect.containsKey(Season3.uuid(var1))) {
                    if (propulsion.getOrDefault(Season3.uuid(var1), 0L) > now() && Season3.proc(var1, "momentum", 12)) {
                        Season3.mult(var0, SeasonTalentBalance.d("momentum.damage", 0.01, 1.0));
                        propulsion.remove(Season3.uuid(var1));
                    }

                    if (crosswind.getOrDefault(Season3.uuid(var1), Map.of()).getOrDefault(Season3.uuid(var2), 0L) > now()
                        && Season3.proc(var1, "crosswind", 16)) {
                        Season3.mult(var0, SeasonTalentBalance.d("crosswind.damage", 0.01, 1.0));
                        crosswind.get(Season3.uuid(var1)).remove(Season3.uuid(var2));
                    }

                    if (Season3.charged(var1)
                        && Season3.ready(var1, "fracture")
                        && Season3.combo(var1, var2, "fracture", SeasonTalentBalance.i("fracture.window", 1000.0, 0.0))
                            >= SeasonTalentBalance.i("fracture.hits", 1.0, 0.0)
                        && Season3.proc(var1, "fracture", 15)) {
                        Season3.resetCombo(var1, "fracture");
                        Season3.next(
                            () -> {
                                if (valid(var2)) {
                                    damageArmor(
                                        var2,
                                        Math.max(1, (int)Math.floor(Season3.raw(var0) / 4.0))
                                            * SeasonTalentBalance.i("fracture.wear", 1.0, -1.0)
                                    );
                                    TalentStatus.struck(var2, "ARMOR FRACTURED", "Your armor lost extra durability");
                                }
                            }
                        );
                    }

                    if (critical(var1)
                        && Season3.ready(var1, "laceration")
                        && Season3.combo(var1, var2, "laceration", SeasonTalentBalance.i("laceration.window", 1000.0, 0.0))
                            >= SeasonTalentBalance.i("laceration.hits", 1.0, 0.0)
                        && Season3.proc(var1, "laceration", 20)) {
                        Season3.resetCombo(var1, "laceration");
                        int started = tick;
                        TalentStatus.bleeding(
                            var1, var2, SeasonTalentBalance.i("laceration.duration", 20.0, 0.0), () -> !cleansedSince(var2, started)
                        );

                        for (long var7 : new long[]{
                            SeasonTalentBalance.j("laceration.duration", 5.0, 0.0),
                            SeasonTalentBalance.j("laceration.duration", 10.0, 0.0),
                            SeasonTalentBalance.j("laceration.duration", 15.0, 0.0),
                            SeasonTalentBalance.j("laceration.duration", 20.0, 0.0)
                        }) {
                            Season3.later(() -> {
                                if (valid(var1) && valid(var2) && enemy(var1, var2) && !cleansedSince(var2, started)) {
                                    trueDamage(var1, var2, SeasonTalentBalance.d("laceration.damage", 0.5, 0.0));
                                    TalentStatus.bleedTick(var2);
                                }
                            }, var7);
                        }
                    }

                    if (Season3.has(var1, "flowstate") && Season3.yes(Season3.call(var1, "isSprinting"))) {
                        Object var15 = velocity(var1);
                        Season3.next(
                            () -> {
                                if (valid(var1)
                                    && Season3.has(var1, "flowstate")
                                    && attackedAt.getOrDefault(Season3.uuid(var1), 0L) + 100L < now()) {
                                    Season3.call(var1, "setSprinting", true);
                                    SeasonVisuals.infusion(var1, "flowstate");
                                    Object var2x = velocity(var1);
                                    if (Math.hypot(x(var2x), z(var2x)) < Math.hypot(x(var15), z(var15))) {
                                        Season3.call(var1, "setVelocity", vector(x(var15), y(var2x), z(var15)));
                                    }
                                }
                            }
                        );
                    }
                }
            }
        }
    }

    static double armorDamage(double var0, double var2, double var4) {
        return var0 * (1.0 - Math.min(20.0, Math.max(var2 / 5.0, var2 - var0 / (2.0 + var4 / 4.0))) / 25.0);
    }

    static void recordDamage(Object var0) {
        Object var1 = Season3.call(var0, "getEntity");
        Object var2 = ownerOfDamage(var0);
        if (Season3.player(var1)
            && Season3.player(var2)
            && !Season3.uuid(var2).equals(Season3.uuid(var1))
            && Season3.beforeAbs(var0) > 0.0) {
            attackedAt.put(Season3.uuid(var1), now());
            UpgradeSwap.fought(Season3.uuid(var1), Season3.uuid(var2));
            if (Season3.has(var2, "interruption")
                && Season3.yes(Season3.maybe(var1, "hasActiveItem"))
                && Season3.material(Season3.call(var1, "getActiveItem")).endsWith("GOLDEN_APPLE")
                && Season3.proc(var2, "interruption", 25)) {
                GoldenAppleWeakness.weaken(var1, now());
                TalentStatus.applesWeakened(var1, SeasonTalentBalance.i("interruption.window", 20.0, 0.0));
            }
        }
    }

    static void finalDamage(Object var0) {
        Object var1 = Season3.call(var0, "getEntity");
        if (Season3.player(var1)) {
            Object var2 = ownerOfDamage(var0);
            Object var3 = origin(var0);
            if (Season3.player(var2) && indirect.containsKey(Season3.uuid(var2))) {
                double var4 = indirect.get(Season3.uuid(var2));
                Season3.call(var0, "setDamage", var4);

                for (String var7 : List.of("ARMOR", "MAGIC", "RESISTANCE", "BLOCKING", "HARD_HAT")) {
                    Object var8 = Season3.constant("org.bukkit.event.entity.EntityDamageEvent$DamageModifier", var7);
                    if (Season3.yes(Season3.maybe(var0, "isApplicable", var8))) {
                        Season3.call(var0, "setDamage", var8, 0.0);
                    }
                }

                Object var15 = Season3.constant("org.bukkit.event.entity.EntityDamageEvent$DamageModifier", "ABSORPTION");
                if (Season3.yes(Season3.maybe(var0, "isApplicable", var15))) {
                    Season3.call(
                        var0,
                        "setDamage",
                        var15,
                        -Math.min(
                            Season3.num(Season3.call(var1, "getAbsorptionAmount")), Math.max(0.0, Season3.beforeAbs(var0))
                        )
                    );
                }
            }

            Season11Fix.explosionDamage(var0);
            if (isTnt(var3) && Season3.player(var2) && !Season3.has(var2, "unrestrained")) {
                Season3.cap(var0, SeasonTalentBalance.d("tnt_user.cap", 2.0, 0.0));
            }

            if (isCart(var3)
                && Season3.player(var2)
                && !Season3.has(var2, "demolitionist")
                && !Season3.yes(Season3.maybe(var2, "hasPermission", "spree.rules.bypass"))) {
                Season3.call(var0, "setCancelled", true);
            } else {
                if (Season3.has(var1, "bulwark")) {
                    double var14 = Season3.beforeAbs(var0);
                    double var16 = Season3.num(Season3.call(var1, "getAbsorptionAmount"));
                    if (var14 > 0.0 && var16 > 0.0) {
                        double var17 = Math.min(var16, var14 / SeasonTalentBalance.d("bulwark.percent", 0.01, 1.0));
                        double var10 = var17 * SeasonTalentBalance.d("bulwark.percent", 0.01, 0.0);
                        Object var12 = Season3.constant("org.bukkit.event.entity.EntityDamageEvent$DamageModifier", "BASE");
                        Object var13 = Season3.constant(
                            "org.bukkit.event.entity.EntityDamageEvent$DamageModifier", "ABSORPTION"
                        );
                        if (Season3.yes(Season3.maybe(var0, "isApplicable", var13)) && Season3.raw(var0) >= var10) {
                            Season3.call(var0, "setDamage", var12, Season3.raw(var0) - var10);
                            Season3.call(var0, "setDamage", var13, -var17);
                        }
                    }
                }
            }
        }
    }

    static boolean blockedDamage(Object var0) {
        Object var1 = Season3.constant("org.bukkit.event.entity.EntityDamageEvent$DamageModifier", "BLOCKING");
        return Season3.yes(Season3.maybe(var0, "isApplicable", var1))
            && Season3.num(Season3.maybe(var0, "getDamage", var1)) < 0.0;
    }

    /** Ends the ability effects that other players put on this player. Potion effects are removed separately. */
    static void cleanse(Object player) {
        UUID id = Season3.uuid(player);
        cleansedAt.put(id, tick);
        GoldenAppleWeakness.cleanse(id);
        CombatExtensions.cleanse(player);
        TalentStatus.restoreShield(player);
    }

    static boolean cleansedSince(Object player, int started) {
        return cleansedAt.getOrDefault(Season3.uuid(player), Integer.MIN_VALUE) >= started;
    }

    static boolean armor(Object var0) {
        String var1 = Season3.material(var0);
        return var1.endsWith("_HELMET")
            || var1.endsWith("_CHESTPLATE")
            || var1.endsWith("_LEGGINGS")
            || var1.endsWith("_BOOTS")
            || var1.equals("ELYTRA");
    }

    static int maxDur(Object var0) {
        return Math.max(0, Season3.integer(Season3.maybe(Season3.call(var0, "getType"), "getMaxDurability")));
    }

    static int damage(Object var0) {
        return Season3.integer(Season3.maybe(Season3.maybe(var0, "getItemMeta"), "getDamage"));
    }

    static double remaining(Object var0) {
        int var1 = maxDur(var0);
        return var1 == 0 ? 1.0 : Math.max(0.0, 1.0 - (double)damage(var0) / var1);
    }

    static void wear(Object var0) {
        Object var1 = Season3.call(var0, "getPlayer");
        Object var2 = Season3.call(var0, "getItem");
        if (armor(var2) && Season3.has(var1, "failsafe")) {
            UUID var3 = Season3.uuid(var1);
            String var4 = Season3.material(var2);
            String var5 = "failsafe_" + var4;
            long var6 = Season3.state(var1).cooldowns.getOrDefault(var5, 0L);
            if (var6 > now()) {
                Season3.call(var0, "setCancelled", true);
            } else {
                int var8 = maxDur(var2);
                if (var8 > 0
                    && (double)(var8 - damage(var2) - Season3.integer(Season3.call(var0, "getDamage"))) / var8
                        < SeasonTalentBalance.d("failsafe.threshold", 0.01, 0.0)
                    && Season3.proc(var1, "failsafe", 50)) {
                    Season3.state(var1).cooldowns.put(var5, now() + SeasonTalentBalance.j("failsafe.duration", 1000.0, 0.0));
                    Season3.dirty = true;
                    Season3.call(var0, "setCancelled", true);
                }
            }
        }
    }

    static void damageArmor(Object var0, int var1) {
        Object var2 = inventory(var0);
        Object[] var3 = (Object[])Season3.call(var2, "getArmorContents");

        for (Object var7 : var3) {
            if (var7 != null && armor(var7) && maxDur(var7) > 0) {
                int var8 = 0;
                double var9 = Math.pow(
                    SeasonTalentBalance.d("preservation.percent", -0.01, 1.0), Season3.copies(var0, "preservation")
                );

                for (int var11 = 0; var11 < var1; var11++) {
                    if (ThreadLocalRandom.current().nextDouble() < var9) {
                        var8++;
                    }
                }

                if (var8 > 0) {
                    Object var12 = Season3.call(var7, "getItemMeta");
                    if (Season3.state(var0).cooldowns.getOrDefault("failsafe_" + Season3.material(var7), 0L) <= now()) {
                        Season3.call(var12, "setDamage", Math.min(maxDur(var7) - 1, damage(var7) + var8));
                        Season3.call(var7, "setItemMeta", var12);
                    }
                }
            }
        }

        Season3.call(var2, "setArmorContents", (Object)var3);
    }

    static Object[] equipment(Object var0) {
        Object var1 = inventory(var0);
        Object[] var2 = (Object[])Season3.call(var1, "getArmorContents");
        Object[] var3 = Arrays.copyOf(var2, var2.length + 2);
        var3[var2.length] = Season3.held(var0);
        var3[var2.length + 1] = Season3.call(var1, "getItemInOffHand");
        return var3;
    }

    static void mend(Object var0) {
        Object var1 = Season3.call(var0, "getPlayer");
        Object var2 = Season3.call(var0, "getItem");
        Object var3 = Season3.call(var0, "getExperienceOrb");
        int var4 = Season3.integer(Season3.call(var0, "getRepairAmount"));
        if (var4 > 0) {
            boolean var5 = Season3.uuid(var1).equals(Season3.maybe(var3, "getTriggerEntityId"))
                && Season3.str(Season3.maybe(var3, "getSpawnReason")).contains("EXP_BOTTLE");
            boolean var6 = var5
                && Season3.has(var1, "field_repair")
                && repairUntil.getOrDefault(Season3.uuid(var1), 0L) > now();
            if (Season3.has(var1, "mastery") || var6) {
                Object var7 = var2;
                int var8 = -1;
                Object[] var9 = equipment(var1);
                if (Season3.has(var1, "mastery")) {
                    for (int var10 = 0; var10 < var9.length; var10++) {
                        Object var11 = var9[var10];
                        if (var11 != null
                            && maxDur(var11) > 0
                            && damage(var11) > 0
                            && Season3.enchant(var11, "mending")
                            && remaining(var11) < remaining(var7)) {
                            var7 = var11;
                            var8 = var10;
                        }
                    }
                }

                if (var8 < 0) {
                    if (var6) {
                        Object var16 = Season3.maybe(var0, "getSlot");
                        Object var18 = cloneOf(var2);
                        int var19 = Math.min(damage(var2) - var4, SeasonTalentBalance.additionalMending(var4));
                        if (var19 > 0) {
                            Season3.next(() -> repairSlot(var1, var16, var18, var19));
                        }
                    }
                } else {
                    int var15 = Math.min(
                        damage(var7), var4 * (var6 ? SeasonTalentBalance.i("field_repair.multiplier", 1.0, 0.0) : 1)
                    );
                    int var17 = var8;
                    Object var12 = cloneOf(var7);
                    Object var13 = cloneOf(var2);
                    Object var14 = Season3.maybe(var0, "getSlot");
                    Season3.next(
                        () -> {
                            if (valid(var1)) {
                                Object var7x = slotItem(var1, var14);
                                Object var8x = slotItem(var1, eqSlot(var17));
                                if (sameEquipment(var7x, var13) && sameEquipment(var8x, var12)) {
                                    int var9x = Math.min(var4, Math.max(0, damage(var13) - damage(var7x)));
                                    if (var9x > 0) {
                                        int var10x = Math.min(
                                            damage(var8x),
                                            var9x * (var6 ? SeasonTalentBalance.i("field_repair.multiplier", 1.0, 0.0) : 1)
                                        );
                                        if (var10x > 0) {
                                            restoreNativeWear(var1, var14, var13, var9x);
                                            repairEquipment(var1, var17, var12, var10x);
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

    static Object slotItem(Object var0, Object var1) {
        return var1 == null ? null : Season3.maybe(inventory(var0), "getItem", var1);
    }

    static void repairSlot(Object var0, Object var1, Object var2, int var3) {
        Object var4 = slotItem(var0, var1);
        if (sameEquipment(var4, var2) && damage(var4) > 0) {
            Object var5 = Season3.call(var4, "getItemMeta");
            Season3.call(var5, "setDamage", Math.max(0, damage(var4) - var3));
            Season3.call(var4, "setItemMeta", var5);
            Season3.call(inventory(var0), "setItem", var1, var4);
        }
    }

    static boolean sameEquipment(Object var0, Object var1) {
        if (var0 != null && var1 != null && Season3.material(var0).equals(Season3.material(var1))) {
            Object var2 = cloneOf(var0);
            Object var3 = cloneOf(var1);

            for (Object var7 : new Object[]{var2, var3}) {
                Object var8 = Season3.call(var7, "getItemMeta");
                if (Season3.maybe(var8, "getDamage") == null) {
                    return false;
                }

                Season3.call(var8, "setDamage", 0);
                Season3.call(var7, "setItemMeta", var8);
            }

            return Season3.yes(Season3.call(var2, "isSimilar", var3));
        } else {
            return false;
        }
    }

    static Object eqSlot(int var0) {
        return Season3.constant(
            "org.bukkit.inventory.EquipmentSlot", new String[]{"FEET", "LEGS", "CHEST", "HEAD", "HAND", "OFF_HAND"}[var0]
        );
    }

    static boolean repairEquipment(Object var0, int var1, Object var2, int var3) {
        Object var4 = eqSlot(var1);
        Object var5 = slotItem(var0, var4);
        if (!sameEquipment(var5, var2)) {
            return false;
        }

        repairSlot(var0, var4, var2, var3);
        return true;
    }

    static void restoreNativeWear(Object var0, Object var1, Object var2, int var3) {
        Object var4 = slotItem(var0, var1);
        if (sameEquipment(var4, var2)) {
            Object var5 = Season3.call(var4, "getItemMeta");
            Season3.call(var5, "setDamage", Math.min(damage(var2), damage(var4) + var3));
            Season3.call(var4, "setItemMeta", var5);
            Season3.call(inventory(var0), "setItem", var1, var4);
        }
    }

    static void launchConsumable(Object var0) {
        Object var1 = Season3.call(var0, "getPlayer");
        Object var2 = Season3.call(var0, "getItemStack");
        String var3 = Season3.material(var2);
        if (var3.equals("EXPERIENCE_BOTTLE")
            && Season3.has(var1, "field_repair")
            && Arrays.<Object>stream((Object[])Season3.call(inventory(var1), "getArmorContents"))
                .anyMatch(
                    var0x -> var0x != null
                        && armor(var0x)
                        && remaining(var0x) < SeasonTalentBalance.d("field_repair.threshold", 0.01, 0.0)
                )
            && Season3.proc(var1, "field_repair", 35)) {
            repairUntil.put(Season3.uuid(var1), now() + SeasonTalentBalance.j("field_repair.duration", 1000.0, 0.0));
        }

        if (Season3.has(var1, "scavenger") && Set.of("WIND_CHARGE", "EXPERIENCE_BOTTLE").contains(var3) && chance()) {
            Season3.call(var0, "setShouldConsume", false);
        }
    }

    static void shoot(Object var0) {
        Object var1 = Season3.call(var0, "getEntity");
        Object var2 = Season3.call(var0, "getProjectile");
        Object var3 = Season3.call(var0, "getBow");
        Object var4 = Season3.maybe(var0, "getConsumable");
        if (Season3.player(var1)) {
            if (Season3.material(var3).equals("CROSSBOW") && Season3.has(var1, "disruptor")) {
                tagEntity(var2, "disruptor", "crossbow");
            }

            if (Season3.material(var4).equals("ARROW")
                && Season3.has(var1, "scavenger")
                && Season3.yes(Season3.maybe(var0, "shouldConsumeItem"))
                && chance()) {
                Season3.call(var0, "setConsumeItem", false);
                if (Season3.maybe(var2, "getPickupStatus") != null) {
                    Season3.call(
                        var2,
                        "setPickupStatus",
                        Season3.constant("org.bukkit.entity.AbstractArrow$PickupStatus", "CREATIVE_ONLY")
                    );
                }
            }

            if (entityType(var2).equals("ARROW")) {
                Object var5 = Season3.maybe(var2, "getBasePotionType");
                ArrayList var6 = new ArrayList();
                if (var5 != null && Season3.maybe(var5, "getPotionEffects") instanceof Collection var8) {
                    var6.addAll(var8);
                }

                if (Season3.maybe(var2, "getCustomEffects") instanceof Collection var14) {
                    var6.addAll(var14);
                }

                if (!var6.isEmpty() || Season3.material(var4).equals("TIPPED_ARROW")) {
                    if (!Season3.has(var1, "toxicologist")) {
                        Season3.call(var0, "setCancelled", true);
                        Season3.msg(var1, "Tipped arrows require Toxicologist.");
                    } else {
                        Season3.call(var2, "setBasePotionType", (Object) null);
                        Season3.call(var2, "clearCustomEffects");

                        for (Object var9 : var6) {
                            Object var10 = Season3.call(var9, "getType");
                            boolean var11 = Season3.yes(Season3.maybe(var10, "isInstant"));
                            Object var12 = Season3.newObj(
                                "org.bukkit.potion.PotionEffect",
                                new Class[]{Season3.type("org.bukkit.potion.PotionEffectType"), int.class, int.class},
                                var10,
                                var11
                                    ? 1
                                    : (
                                        Season3.has(var1, "potency")
                                            ? ArrowDurationFix.duration(
                                                SeasonTalentBalance.i("potency.duration", 20.0, 0.0), var2
                                            )
                                            : ArrowDurationFix.duration(
                                                SeasonTalentBalance.i("toxicologist.duration", 20.0, 0.0), var2
                                            )
                                    ),
                                Season3.integer(Season3.call(var9, "getAmplifier"))
                            );
                            Season3.call(var2, "addCustomEffect", var12, true);
                        }
                    }
                }
            }
        }
    }

    static void checkTnt(Object var0, Object var1) {
        if (Season3.player(var1) && !Season3.canUseTnt(var1)) {
            Season3.call(var0, "setCancelled", true);
            long var2 = now();
            if (var2 - tntWarnings.getOrDefault(Season3.uuid(var1), 0L) >= 2000L) {
                tntWarnings.put(Season3.uuid(var1), var2);
                Season3.msg(var1, Season3.tntDenial(var1));
            }
        }
    }

    static void place(Object var0) {
        Object var1 = Season3.call(var0, "getBlockPlaced");
        if ("TNT".equals(Season3.str(Season3.call(var1, "getType")))) {
            checkTnt(var0, Season3.call(var0, "getPlayer"));
        }
    }

    static void scavengeWeb(Object var0) {
        Object var1 = Season3.call(var0, "getPlayer");
        Object var2 = Season3.call(var0, "getBlockPlaced");
        if (Season3.str(Season3.call(var2, "getType")).equals("COBWEB")
            && Season3.has(var1, "scavenger")
            && chance()
            && combatPlayer(var1)) {
            Object var3 = cloneOf(Season3.call(var0, "getItemInHand"));
            Season3.call(var3, "setAmount", 1);
            Season3.next(() -> {
                if (valid(var1) && Season3.str(Season3.call(var2, "getType")).equals("COBWEB")) {
                    giveOrDrop(var1, var3);
                }
            });
            SeasonVisuals.infusion(var1, "scavenger");
        }
    }

    static void prime(Object var0) {
        Object var1 = Season3.source(Season3.call(var0, "getPrimingEntity"));
        checkTnt(var0, var1);
    }

    static void entityPlace(Object var0) {
        Object var1 = Season3.call(var0, "getPlayer");
        Object var2 = Season3.call(var0, "getEntity");
        if (Season3.player(var1) && isCart(var2)) {
            if (!Season3.has(var1, "demolitionist") && !Season3.yes(Season3.maybe(var1, "hasPermission", "spree.rules.bypass"))
                )
             {
                Season3.call(var0, "setCancelled", true);
            } else {
                tagEntity(var2, "owner", Season3.uuid(var1).toString());
            }
        }
    }

    static void spawn(Object var0) {
        Object var1 = Season3.call(var0, "getEntity");
        if (isTnt(var1)) {
            Object var2 = owner(var1);
            if (Season3.player(var2)) {
                tagEntity(var1, "owner", Season3.uuid(var2).toString());
                if (Season3.has(var2, "ricochet") && Season3.yes(Season3.call(var2, "isSneaking"))) {
                    bounces.put(Season3.uuid(var1), new SeasonMechanics.Bounce(var1, velocity(var1), tick + 200));
                }
            }
        }
    }

    static boolean bounce(SeasonMechanics.Bounce var0) {
        return Season11Fix.bounce(var0.tnt(), var0.velocity(), var0.until());
    }

    static boolean solidNear(Object var0, double var1, double var3) {
        Object var5 = Season3.call(cloneOf(var0), "add", var1, 0.35, var3);
        return Season3.yes(Season3.call(Season3.call(Season3.call(var5, "getBlock"), "getType"), "isSolid"));
    }

    static void projectileHit(Object var0) {
        Season11Fix.projectileHit(var0);
        Object var1 = Season3.call(var0, "getEntity");
        if (isWind(var1)) {
            Object var2 = owner(var1);
            if (combatPlayer(var2)) {
                if (distance(location(var2), location(var1)) <= 3.0) {
                    propulsion.put(Season3.uuid(var2), now() + SeasonTalentBalance.j("momentum.window", 1000.0, 0.0));
                    if (Season3.has(var2, "webbreaker") && touchesWeb(var2) && Season3.ready(var2, "webbreaker")) {
                        webbreak(var2);
                    }
                }
            }
        }
    }

    static void webbreak(Object var0) {
        CombatExtensions.webbreak(var0);
    }

    static void fish(Object var0) {
        Season11Fix.fish(var0);
    }

    static void trueDamage(Object var0, Object var1, double var2) {
        if (enemy(var0, var1) && !indirect.containsKey(Season3.uuid(var0))) {
            indirect.put(Season3.uuid(var0), var2);

            try {
                Season3.call(var1, "damage", var2, var0);
            } finally {
                indirect.remove(Season3.uuid(var0));
            }
        }
    }

    static void seismic(Object var0) {
        SeismicLanding.atPlayer(var0);
    }

    static void consumeItem(Object var0) {
        Object var1 = Season3.call(var0, "getPlayer");
        Object var2 = Season3.call(var0, "getItem");
        if (Season3.has(var1, "vital_exchange") && healingPotion(var2)) {
            Season3.next(() -> vital(var1));
        }

        if (Season3.has(var1, "deep_reserve")) {
            Object var3 = component(var2, "FOOD");
            if (var3 != null) {
                double var4 = Season3.num(Season3.call(var1, "getSaturation"));
                double var6 = Season3.num(Season3.call(var3, "saturation"))
                    * GoldenAppleWeakness.share(var1, var2, "saturation");
                int var8 = Math.min(
                    20,
                    Season3.integer(Season3.call(var1, "getFoodLevel"))
                        + GoldenAppleWeakness.scaled(
                            Season3.integer(Season3.call(var3, "nutrition")), GoldenAppleWeakness.share(var1, var2, "hunger")
                        )
                );
                double var9 = Math.max(0.0, var4 + var6 - var8);
                if (var9 > 0.0) {
                    Season3.state(var1).reserve = Math.min(
                        SeasonTalentBalance.d("deep_reserve.reserve", 1.0, 0.0), Season3.state(var1).reserve + var9
                    );
                    Season3.dirty = true;
                }
            }
        }
    }

    static boolean healingPotion(Object var0) {
        if (!Set.of("POTION", "SPLASH_POTION").contains(Season3.material(var0))) {
            return false;
        }

        Object var1 = Season3.call(var0, "getItemMeta");
        Object var2 = Season3.maybe(var1, "getBasePotionType");
        return Season3.str(var2).contains("HEALING");
    }

    static void potionSplash(Object var0) {
        Object var1 = Season3.call(var0, "getPotion");
        boolean var2 = ((Collection)Season3.call(var1, "getEffects"))
            .stream()
            .anyMatch(
                var0x -> Season3.str(Season3.call(Season3.call(var0x, "getType"), "getKey")).equals("minecraft:instant_health")
            );
        if (var2) {
            for (Object var4 : (Collection)Season3.call(var0, "getAffectedEntities")) {
                if (Season3.player(var4)
                    && Season3.has(var4, "vital_exchange")
                    && Season3.num(Season3.call(var0, "getIntensity", var4)) > 0.0) {
                    Season3.next(() -> vital(var4));
                }
            }
        }
    }

    static void vital(Object var0) {
        if (valid(var0) && Season3.has(var0, "vital_exchange")) {
            int var1 = Math.min(
                20,
                Season3.integer(Season3.call(var0, "getFoodLevel")) + SeasonTalentBalance.i("vital_exchange.hunger", 1.0, 0.0)
            );
            Season3.call(var0, "setFoodLevel", var1);
            Season3.call(
                var0,
                "setSaturation",
                (float)Math.min(
                    var1,
                    Season3.num(Season3.call(var0, "getSaturation"))
                        + SeasonTalentBalance.d("vital_exchange.saturation", 1.0, 0.0)
                )
            );
            SeasonVisuals.infusion(var0, "vital_exchange");
        }
    }

    /** Turtle Master is the only potion that gives both Slowness and Resistance. */
    static boolean turtle(Object effects) {
        boolean slowness = false;
        boolean resistance = false;
        if (effects instanceof Collection<?> list) {
            for (Object effect : list) {
                String key = Season3.str(Season3.call(Season3.call(effect, "getType"), "getKey"));
                slowness |= key.equals("minecraft:slowness");
                resistance |= key.equals("minecraft:resistance");
            }
        }

        return slowness && resistance;
    }

    private static void turtleTaken(Object player) {
        if (Season3.player(player) && Season3.has(player, "living_fortress")) {
            turtleTick.put(Season3.uuid(player), Season3.integer(Season3.stat("org.bukkit.Bukkit", "getCurrentTick")));
        }
    }

    static void turtleDrink(Object event) {
        Object item = Season3.call(event, "getItem");
        if (PrivilegeLock206.isTurtleMaster((ItemStack)item)) {
            turtleTaken(Season3.call(event, "getPlayer"));
        }
    }

    static void turtleSplash(Object event) {
        if (turtle(Season3.call(Season3.call(event, "getPotion"), "getEffects"))) {
            ((Collection<?>)Season3.call(event, "getAffectedEntities")).forEach(SeasonMechanics::turtleTaken);
        }
    }

    static void turtleCloud(Object event) {
        Object cloud = Season3.call(event, "getEntity");
        Object base = Season3.maybe(cloud, "getBasePotionType");
        if (turtle(Season3.maybe(base, "getPotionEffects")) || turtle(Season3.maybe(cloud, "getCustomEffects"))) {
            ((Collection<?>)Season3.call(event, "getAffectedEntities")).forEach(SeasonMechanics::turtleTaken);
        }
    }

    /** Living Fortress: the Slowness of a Turtle Master potion never reaches the player. */
    static void fortress(Object var0) {
        Object var1 = Season3.call(var0, "getEntity");
        Object var2 = Season3.maybe(var0, "getNewEffect");
        if (Season3.player(var1)
            && var2 != null
            && turtleTick.getOrDefault(Season3.uuid(var1), -1)
                == Season3.integer(Season3.stat("org.bukkit.Bukkit", "getCurrentTick"))
            && Season3.str(Season3.call(Season3.call(var2, "getType"), "getKey")).equals("minecraft:slowness")
            && Set.of("POTION_DRINK", "POTION_SPLASH", "AREA_EFFECT_CLOUD")
                .contains(Season3.str(Season3.call(var0, "getCause")))
            && Season3.has(var1, "living_fortress")) {
            Season3.call(var0, "setCancelled", true);
        }
    }

    static void swap(Object var0) {
        Season15Fix.swap(var0);
    }

    static void restoreCharge(Object var0, Object var1, double var2) {
        try {
            Field var4 = findField(var1.getClass(), "attackStrengthTicker");
            var4.setAccessible(true);
            int var5 = var4.getInt(var1);
            double var6 = Season3.attribute(var0, "ATTACK_SPEED");
            if (var6 > 0.0 && var5 <= 2) {
                var4.setInt(var1, Math.max(var5, (int)Math.floor(var2 * 20.0 / var6)));
            }
        } catch (ReflectiveOperationException var8) {
            Season3.warn("Versatility native recharge", var8);
        }
    }

    static Field findField(Class<?> var0, String var1) throws NoSuchFieldException {
        for (Class var2 = var0; var2 != null; var2 = var2.getSuperclass()) {
            try {
                return var2.getDeclaredField(var1);
            } catch (NoSuchFieldException var4) {
            }
        }

        throw new NoSuchFieldException(var1);
    }

    static void refill(Object var0) {
        UUID var1 = Season3.uuid(var0);
        Object var2 = inventory(var0);
        Object[] var3 = (Object[])priorHotbar.get(var1);
        Object[] var4 = new Object[9];

        for (int var5 = 0; var5 < 9; var5++) {
            Object var6 = Season3.call(var2, "getItem", var5);
            if ((var6 == null || Season3.material(var6).equals("AIR"))
                && var3 != null
                && var3[var5] != null
                && !Season3.material(var3[var5]).equals("TOTEM_OF_UNDYING")
                && eligibleRefill(var3[var5])) {
                Object var7 = var3[var5];

                for (int var8 = 9; var8 < 36; var8++) {
                    Object var9 = Season3.call(var2, "getItem", var8);
                    if (var9 != null && Season22Consumption.similar(var9, var7)) {
                        Season3.call(var2, "setItem", var8, null);
                        Season3.call(var2, "setItem", var5, var9);
                        var6 = var9;
                        SeasonVisuals.infusion(var0, "replenishment");
                        break;
                    }
                }
            }

            var4[var5] = var6 == null ? null : cloneOf(var6);
        }

        priorHotbar.put(var1, var4);
    }

    static boolean eligibleRefill(Object var0) {
        return !Season3.yes(Season3.maybe(Season3.streaks(), "isSpreeItem", var0))
            && !Season3.yes(Season3.maybe(Season3.call(Season3.plugin, "fate"), "isSigil", var0))
            && !Season3.yes(Season3.maybe(Season3.call(Season3.plugin, "legendaries"), "isLegendary", var0))
            && (
                isConsumable(var0)
                    || Set.of("TNT", "COBWEB", "WIND_CHARGE", "EXPERIENCE_BOTTLE", "ARROW", "TIPPED_ARROW")
                        .contains(Season3.material(var0))
            );
    }

    static void giveOrDrop(Object var0, Object var1) {
        Object var2 = Array.newInstance(Season3.type("org.bukkit.inventory.ItemStack"), 1);
        Array.set(var2, 0, var1);
        Map var3 = (Map)Season3.call(inventory(var0), "addItem", var2);

        for (Object var5 : var3.values()) {
            Season3.call(Season3.call(var0, "getWorld"), "dropItemNaturally", location(var0), var5);
        }
    }

    static boolean normalizeProjection(Object var0) {
        if (var0 == null) {
            return false;
        }

        Object var1 = Season3.maybe(var0, "getItemMeta");
        Object var2 = Season3.maybe(var1, "getPersistentDataContainer");
        if (var2 == null) {
            return false;
        }

        Object var3 = Season3.maybe(var2, "get", key("projection"), ptype("STRING"));
        if (var3 == null) {
            return false;
        }

        for (String var7 : Season3.str(var3).split("\\|")) {
            if (Set.of("FOOD", "BLOCKS_ATTACKS").contains(var7)) {
                Season3.call(var0, "resetData", dc(var7));
            }
        }

        var1 = Season3.call(var0, "getItemMeta");
        var2 = Season3.call(var1, "getPersistentDataContainer");
        Season3.call(var2, "remove", key("projection"));
        Season3.call(var0, "setItemMeta", var1);
        return true;
    }

    static void projectHands(Object var0) {
        if (!Season22Consumption.using(var0)) {
            Object var1 = inventory(var0);

            for (Object var5 : new Object[]{
                Season3.constant("org.bukkit.inventory.EquipmentSlot", "HAND"),
                Season3.constant("org.bukkit.inventory.EquipmentSlot", "OFF_HAND")
            }) {
                Object var6 = Season3.call(var1, "getItem", var5);
                if (var6 != null && !Season3.material(var6).equals("AIR")) {
                    boolean var7 = Season3.material(var6).equals("SHIELD")
                        && (Season3.has(var0, "reflex") || Season3.has(var0, "bastion"));
                    boolean var8 = Season3.has(var0, "deep_reserve") && component(var6, "FOOD") != null;
                    String var9 = var7 ? "BLOCKS_ATTACKS" : (var8 ? "FOOD" : "");
                    Object var10 = Season3.call(var6, "getItemMeta");
                    Object var11 = Season3.call(var10, "getPersistentDataContainer");
                    String var12 = Season3.str(Season3.maybe(var11, "get", key("projection"), ptype("STRING")));
                    String var13 = AbilityBalance.projectionKey(
                        var9 + "|" + (Season3.has(var0, "reflex") ? 1 : 0) + "|" + (Season3.has(var0, "bastion") ? 1 : 0)
                    );
                    if (!var12.equals(var13)) {
                        if (var12 != null && !var12.equals("null")) {
                            normalize(var6);
                        }

                        if (var9.isEmpty()) {
                            if (!var12.equals("null")) {
                                Season3.call(var1, "setItem", var5, var6);
                            }
                        } else if (!Season3.yes(Season3.call(var6, "isDataOverridden", dc(var9)))) {
                            Object var14 = component(var6, var9);
                            if (var14 != null) {
                                if (var8) {
                                    if (Season3.yes(Season3.call(var14, "canAlwaysEat"))) {
                                        continue;
                                    }

                                    Object var15 = Season3.call(var14, "toBuilder");
                                    Season3.call(var15, "canAlwaysEat", true);
                                    Season3.call(var6, "setData", dc("FOOD"), Season3.call(var15, "build"));
                                } else {
                                    Object var21 = Season3.stat(
                                        "io.papermc.paper.datacomponent.item.BlocksAttacks", "blocksAttacks"
                                    );

                                    for (String var17 : List.of(
                                        "disableCooldownScale", "itemDamage", "bypassedBy", "blockSound", "disableSound"
                                    )) {
                                        Object var18 = Season3.call(var14, var17);
                                        if (var18 != null) {
                                            Season3.call(var21, var17, var18);
                                        }
                                    }

                                    Season3.call(
                                        var21,
                                        "blockDelaySeconds",
                                        Season3.has(var0, "reflex")
                                            ? SeasonTalentBalance.f("reflex.delay", 1.0, 0.0)
                                            : (float)Season3.num(Season3.call(var14, "blockDelaySeconds"))
                                    );
                                    ArrayList var23 = new ArrayList();

                                    for (Object var25 : (Collection)Season3.call(var14, "damageReductions")) {
                                        Object var19 = Season3.stat(
                                            "io.papermc.paper.datacomponent.item.blocksattacks.DamageReduction",
                                            "damageReduction"
                                        );
                                        Object var20 = Season3.call(var25, "type");
                                        if (var20 != null) {
                                            Season3.call(var19, "type", var20);
                                        }

                                        Season3.call(var19, "base", (float)Season3.num(Season3.call(var25, "base")));
                                        Season3.call(var19, "factor", (float)Season3.num(Season3.call(var25, "factor")));
                                        Season3.call(
                                            var19,
                                            "horizontalBlockingAngle",
                                            (float)Math.min(
                                                180.0,
                                                Season3.num(Season3.call(var25, "horizontalBlockingAngle"))
                                                    + (
                                                        Season3.has(var0, "bastion")
                                                            ? SeasonTalentBalance.i("bastion.angle", 0.5, 0.0)
                                                            : 0
                                                    )
                                            )
                                        );
                                        var23.add(Season3.call(var19, "build"));
                                    }

                                    Season3.call(var21, "damageReductions", var23);
                                    Season3.call(var6, "setData", dc("BLOCKS_ATTACKS"), Season3.call(var21, "build"));
                                }

                                Object var22 = Season3.call(var6, "getItemMeta");
                                Season3.call(
                                    Season3.call(var22, "getPersistentDataContainer"),
                                    "set",
                                    key("projection"),
                                    ptype("STRING"),
                                    var13
                                );
                                Season3.call(var6, "setItemMeta", var22);
                                Season3.call(var1, "setItem", var5, var6);
                            }
                        }
                    }
                }
            }
        }
    }

    static void normalizeContainer(Object var0) {
        if (var0 != null && !Set.of("CRAFTING", "PLAYER", "CREATIVE").contains(Season3.str(Season3.maybe(var0, "getType")))) {
            Object[] var1 = (Object[])Season3.call(var0, "getContents");

            for (int var2 = 0; var2 < var1.length; var2++) {
                if (normalize(var1[var2])) {
                    Season3.call(var0, "setItem", var2, var1[var2]);
                }
            }
        }
    }

    static void normalizeInventory(Object var0) {
        Object var1 = inventory(var0);
        Object[] var2 = (Object[])Season3.call(var1, "getContents");

        for (int var3 = 0; var3 < var2.length; var3++) {
            if (normalize(var2[var3])) {
                Season3.call(var1, "setItem", var3, var2[var3]);
            }
        }
    }

    static void normalizeStale(Object var0) {
        Object var1 = inventory(var0);
        int var2 = Season3.integer(Season3.call(var1, "getHeldItemSlot"));
        Object[] var3 = (Object[])Season3.call(var1, "getContents");

        for (int var4 = 0; var4 < var3.length; var4++) {
            if (var4 != var2 && var4 != 40 && normalize(var3[var4])) {
                Season3.call(var1, "setItem", var4, var3[var4]);
            }
        }
    }

    public static int aftershockSeconds(int var0, Object var1) {
        if (!Season3.has(var1, "aftershock")) {
            return var0;
        }

        smashChain.put(Season3.uuid(var1), now() + SeasonTalentBalance.j("aftershock.window", 1000.0, 0.0));
        smashChainTick.put(Season3.uuid(var1), tick);
        SeasonVisuals.aftershock(var1);
        return 0;
    }

    static void smashAttempt(Object var0) {
        Object var1 = Season3.maybe(var0, "getAttacker");
        if (!Season3.player(var1)) {
            var1 = Season3.maybe(var0, "getEntity");
        }

        if (!Season3.player(var1)) {
            var1 = Season3.maybe(var0, "getPlayer");
        }

        // Paper calls this after the damage, so the smash that just extended the chain must not end it.
        if (Season3.player(var1)
            && smashChain.containsKey(Season3.uuid(var1))
            && smashChainTick.getOrDefault(Season3.uuid(var1), -1) != tick) {
            Object var2 = var1;
            long var3 = smashChain.get(Season3.uuid(var2));
            Season3.later(() -> {
                if (smashChain.getOrDefault(Season3.uuid(var2), 0L) == var3) {
                    smashChain.remove(Season3.uuid(var2));
                    applySmashCooldown(var2);
                }
            }, 4L);
        }
    }

    static void applySmashCooldown(Object var0) {
        if (Season3.player(var0)) {
            Season3.integer(
                Season3.call(
                    Season3.config(),
                    "getInt",
                    "combat.mace.slam-cooldown-seconds",
                    SeasonTalentBalance.i("mace_wielder.cooldown", 1.0, 0.0)
                )
            );
            int var1 = AbilityBalance.intValue("mace_wielder.cooldown");
            if (Season3.has(var0, "rapid_impact")) {
                var1 = Math.max(1, AbilityBalance.rapid(var1, var0));
            }

            Map<String, Long> var2 = (Map)Season3.field(Season3.profile(var0), "talentCooldowns");
            var2.put("mace_smash", Math.max(var2.getOrDefault("mace_smash", 0L), now() + var1 * 1000L));
            Season3.call(var0, "setCooldown", mat("MACE"), var1 * 20);
            Season3.call(Season3.data(), "dirty");
        }
    }

    public static double cartBonus(Object var0, double var1) {
        Object var3 = ownerOfDamage(var0);
        Object var4 = origin(var0);
        Object var5 = Season3.call(var0, "getEntity");
        if (Season3.player(var3) && Season3.player(var5) && isCart(var4) && Season3.has(var3, "overload")) {
            double var6 = Season3.num(
                Season3.call(
                    Season3.config(),
                    "getDouble",
                    "combat.tnt-minecart.debuffer.entity-damage.modes.distance-falloff.full-damage-radius",
                    1.1
                )
            );
            return distance(location(var4), location(var5)) > var6
                ? Season11Fix.cartDamage(
                    Math.min(
                        CombatExtensions.cartCap(SeasonTalentBalance.d("demolitionist.cap", 2.0, 0.0), var0),
                        Math.max(0.0, var1) * SeasonTalentBalance.d("overload.percent", 0.01, 1.0)
                    ),
                    var0
                )
                : Season11Fix.cartDamage(var1, var0);
        } else {
            return Season11Fix.cartDamage(var1, var0);
        }
    }

    public static Runnable wrapLunge(Runnable var0, Object var1) {
        return Season11Fix.wrapLunge(var0, var1);
    }

    static boolean normalize(Object var0) {
        return normalizeProjection(var0) | Season22Consumption.normalize(var0) | AftershockMace.normalize(var0);
    }

    record Bounce(Object tnt, Object velocity, int until) {
    }

    record Use(String material, String hand, int lastRemaining, double fraction, boolean emergency) {
    }
}
