package dev.howluma.spreecore;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import dev.howluma.spreecore.expansion.LegendaryExpansion;
import io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent;
import io.papermc.paper.event.player.PlayerShieldDisableEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

public final class TalentEffects implements Listener {
    private final SpreeCorePlugin plugin;
    private final Map<UUID, TalentEffects.Combo> combos = new HashMap<>();
    private final Map<UUID, Integer> bloodlust = new HashMap<>();
    private final Map<UUID, Long> jumpBlocked = new HashMap<>();
    private final Map<UUID, TalentEffects.Sense> sensed = new HashMap<>();
    private final Map<UUID, TalentEffects.SmashAttempt> acceptedSmashes = new HashMap<>();
    private final Map<UUID, Integer> lastSmashFx = new HashMap<>();
    private final MaceCooldownGate maceGate = new MaceCooldownGate();
    private final Map<UUID, Location> lastWebSafe = new HashMap<>();
    private final Set<UUID> pendingEscapes = new HashSet<>();
    private final Map<UUID, Long> lastEscapeFailure = new HashMap<>();
    private final Map<UUID, Integer> insuranceOnRespawn = new HashMap<>();
    private final NamespacedKey jumpKey;
    private final NamespacedKey stepKey;
    private final NamespacedKey appleKey;
    private final NamespacedKey rodKey;

    TalentEffects(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.jumpKey = new NamespacedKey(plugin, "talent_acrobat_jump");
        this.stepKey = new NamespacedKey(plugin, "talent_trail_step");
        this.appleKey = new NamespacedKey(plugin, "blacksmith_golden_apple");
        this.rodKey = new NamespacedKey(plugin, "blacksmith_breeze_rod");
    }

    private boolean has(Player p, String talent) {
        return this.plugin.progression().hasTalent(p, talent);
    }

    private int ti(String name, int fallback) {
        return AbilityBalance.tic(name, this.plugin.getConfig().getInt("talents." + name, fallback));
    }

    private double td(String name, double fallback) {
        double var4 = this.plugin.getConfig().getDouble("talents." + name, fallback);
        return AbilityBalance.tdc(name, var4);
    }

    private boolean available(Player p, String key) {
        return System.currentTimeMillis() >= this.plugin.data().get(p).talentCooldowns.getOrDefault(key, 0L);
    }

    private void start(Player p, String key, int seconds) {
        seconds = SeasonTalentBalance.legacyCooldown(key, seconds);
        if (key.equals("escape_artist")) {
            seconds = (int)Math.round(seconds * Season3.recovery(p));
        }

        int bounded = Math.max(0, Math.min(3600, seconds));
        this.plugin.data().get(p).talentCooldowns.put(key, System.currentTimeMillis() + bounded * 1000L);
        this.plugin.data().dirty();
        this.plugin.talentFeedback().activated(p, key, bounded);
    }

    private boolean defensiveAvailable(Player p, String key) {
        return this.available(p, key) && this.available(p, "defensive_shared");
    }

    private void startDefense(Player p, String key, int seconds) {
        this.plugin
            .data()
            .get(p)
            .talentCooldowns
            .put(
                "defensive_shared",
                System.currentTimeMillis() + 1000L * Math.max(0, this.ti("defense.shared-cooldown-seconds", 10))
            );
        this.start(p, key, seconds);
    }

    private boolean apply(Player p, PotionEffectType type, int amplifier, int seconds) {
        int duration = Math.max(1, seconds) * 20;
        PotionEffect old = p.getPotionEffect(type);
        return old == null
                || old.getAmplifier() <= amplifier && (old.getAmplifier() != amplifier || old.getDuration() < duration)
            ? p.addPotionEffect(new PotionEffect(type, duration, amplifier, true, false, true), true)
            : false;
    }

    private BoundingBox at(Player player, Location location) {
        Location current = player.getLocation();
        return player.getBoundingBox()
            .clone()
            .shift(location.getX() - current.getX(), location.getY() - current.getY(), location.getZ() - current.getZ());
    }

    private boolean touchesWeb(Player player, Location location) {
        if (location != null && player.getWorld().equals(location.getWorld())) {
            BoundingBox box = this.at(player, location);
            return WebEscapeMath.occupied(
                box.getMinX(),
                box.getMinY(),
                box.getMinZ(),
                box.getMaxX(),
                box.getMaxY(),
                box.getMaxZ(),
                (x, y, z) -> location.getWorld().getBlockAt(x, y, z).getType() == Material.COBWEB
            );
        } else {
            return false;
        }
    }

    private boolean clearBody(Player player, Location location, boolean allowWeb) {
        if (location != null && player.getWorld().equals(location.getWorld())) {
            World world = location.getWorld();
            BoundingBox box = this.at(player, location);
            return !WebEscapeMath.occupied(
                box.getMinX(),
                box.getMinY(),
                box.getMinZ(),
                box.getMaxX(),
                box.getMaxY(),
                box.getMaxZ(),
                (x, y, z) -> {
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                        return true;
                    }

                    Block block = world.getBlockAt(x, y, z);
                    Material m = block.getType();
                    return !block.isPassable() && (!allowWeb || m != Material.COBWEB)
                        || block.isLiquid()
                        || !allowWeb && m == Material.COBWEB
                        || m == Material.FIRE
                        || m == Material.SOUL_FIRE
                        || m == Material.POWDER_SNOW
                        || m == Material.SWEET_BERRY_BUSH;
                }
            );
        } else {
            return false;
        }
    }

    private boolean safeLanding(Player player, Location location) {
        World world = location.getWorld();
        int x = location.getBlockX();
        int y = (int)Math.floor(location.getY() - 0.1);
        int z = location.getBlockZ();
        return world.isChunkLoaded(x >> 4, z >> 4)
            && world.getBlockAt(x, y, z).getType().isSolid()
            && this.clearBody(player, location, false);
    }

    private boolean routeClear(Player player, Location from, Location to) {
        if (!from.getWorld().equals(to.getWorld())) {
            return false;
        }

        double distance = from.distance(to);
        int steps = Math.max(1, (int)Math.ceil(distance * 5.0));

        for (int i = 1; i <= steps; i++) {
            double alpha = (double)i / steps;
            Location step = from.clone()
                .add((to.getX() - from.getX()) * alpha, (to.getY() - from.getY()) * alpha, (to.getZ() - from.getZ()) * alpha);
            if (!this.clearBody(player, step, true)) {
                return false;
            }
        }

        return true;
    }

    private Location escapeDestination(Player player) {
        Location current = player.getLocation();
        Location previous = this.lastWebSafe.get(player.getUniqueId());
        if (previous != null
            && previous.getWorld().equals(current.getWorld())
            && previous.distanceSquared(current) <= 36.0
            && this.safeLanding(player, previous)
            && this.routeClear(player, current, previous)) {
            Location back = previous.clone();
            back.setYaw(current.getYaw());
            back.setPitch(current.getPitch());
            return back;
        }

        int bx = current.getBlockX();
        int by = current.getBlockY();
        int bz = current.getBlockZ();

        for (int[] offset : WebEscapeMath.candidateOffsets(5)) {
            Location candidate = new Location(
                current.getWorld(),
                bx + offset[0] + 0.5,
                by + offset[1],
                bz + offset[2] + 0.5,
                current.getYaw(),
                current.getPitch()
            );
            if (this.safeLanding(player, candidate) && this.routeClear(player, current, candidate)) {
                return candidate;
            }
        }

        return null;
    }

    private void queueEscape(Player player) {
        UUID id = player.getUniqueId();
        if (System.currentTimeMillis() - this.lastEscapeFailure.getOrDefault(id, 0L) >= 1500L) {
            if (this.pendingEscapes.add(id)) {
                Bukkit.getScheduler()
                    .runTask(
                        this.plugin,
                        () -> {
                            this.pendingEscapes.remove(id);
                            if (player.isOnline()
                                && !player.isDead()
                                && this.has(player, "escape_artist")
                                && this.available(player, "escape_artist")) {
                                boolean var3 = this.touchesWeb(player, player.getLocation());
                                PotionEffect var4 = player.getPotionEffect(PotionEffectType.SLOWNESS);
                                if (var3 || var4 != null) {
                                    if (!var3 || Recovery251.features_phaseWeb(this.plugin, player)) {
                                        if (var4 != null) {
                                            player.removePotionEffect(PotionEffectType.SLOWNESS);
                                        }

                                        this.apply(player, PotionEffectType.SPEED, 2, 3);
                                        this.start(player, "escape_artist", this.ti("escape-artist.cooldown-seconds", 50));
                                        if (var4 != null && var4.getDuration() > 60) {
                                            Bukkit.getScheduler()
                                                .runTaskLater(
                                                    this.plugin,
                                                    () -> {
                                                        if (player.isOnline()
                                                            && !player.isDead()
                                                            && !player.hasPotionEffect(PotionEffectType.SLOWNESS)) {
                                                            player.addPotionEffect(
                                                                var4.withDuration(var4.getDuration() - 60), true
                                                            );
                                                        }
                                                    },
                                                    60L
                                                );
                                        }
                                    }
                                }
                            }
                        }
                    );
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void moveIntoWeb(PlayerMoveEvent event) {
        if (!(event instanceof PlayerTeleportEvent) && event.hasChangedPosition()) {
            Player player = event.getPlayer();
            if (this.has(player, "escape_artist") && this.available(player, "escape_artist")) {
                Location next = event.getTo();
                if (this.touchesWeb(player, next)) {
                    Location before = event.getFrom();
                    if (!this.touchesWeb(player, before) && this.safeLanding(player, before)) {
                        this.lastWebSafe.put(player.getUniqueId(), before.clone());
                    }

                    this.queueEscape(player);
                } else if (player.isOnGround() && this.safeLanding(player, next)) {
                    this.lastWebSafe.put(player.getUniqueId(), next.clone());
                }
            }
        }
    }

    private static boolean axe(Material type) {
        return type.name().endsWith("_AXE");
    }

    private static Player credited(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player p) {
            return p;
        } else {
            return event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player p
                ? p
                : null;
        }
    }

    private static double maxHealth(Player p) {
        AttributeInstance health = p.getAttribute(Attribute.MAX_HEALTH);
        return health == null ? 20.0 : health.getValue();
    }

    private void heal(Player p, double hearts) {
        if (!p.isDead()) {
            p.setHealth(Math.min(maxHealth(p), p.getHealth() + 2.0 * hearts));
        }
    }

    private void modifier(Player p, Attribute attribute, NamespacedKey key, Operation operation, double amount) {
        AttributeInstance instance = p.getAttribute(attribute);
        if (instance != null) {
            AttributeModifier previous = null;

            for (AttributeModifier modifier : instance.getModifiers()) {
                if (modifier.getKey().equals(key)) {
                    previous = modifier;
                    break;
                }
            }

            if (previous == null || previous.getOperation() != operation || !(Math.abs(previous.getAmount() - amount) < 1.0E-9)
                )
             {
                if (previous != null) {
                    instance.removeModifier(previous);
                }

                if (amount != 0.0) {
                    instance.addTransientModifier(new AttributeModifier(key, amount, operation));
                }
            }
        }
    }

    public void refresh(Player p) {
        if (!p.isDead()) {
            this.modifier(
                p,
                Attribute.JUMP_STRENGTH,
                this.jumpKey,
                Operation.MULTIPLY_SCALAR_1,
                this.has(p, "acrobat") ? this.td("acrobat.jump-bonus-fraction", 0.1) : 0.0
            );
            this.modifier(
                p,
                Attribute.STEP_HEIGHT,
                this.stepKey,
                Operation.ADD_NUMBER,
                this.has(p, "trailblazer") ? this.td("trailblazer.step-height-addition", 0.4) : 0.0
            );
            this.plugin.quickHands().refresh(p);
            if (this.plugin.progression().hasPrivilege(p, "mace_wielder") && p.getCooldown(Material.MACE) == 0) {
                this.restoreMaceOverlay(p);
            }
        }
    }

    public void clear(Player p) {
        Recovery251.features_clearPlayer(p);
        GoldenAegisFix.clear(p);
        SpreeUi20.clearViewer(p);

        for (Entry<NamespacedKey, Attribute> pair : Map.of(
                this.jumpKey, Attribute.JUMP_STRENGTH, this.stepKey, Attribute.STEP_HEIGHT
            )
            .entrySet()) {
            this.modifier(
                p,
                pair.getValue(),
                pair.getKey(),
                pair.getKey().equals(this.jumpKey) ? Operation.MULTIPLY_SCALAR_1 : Operation.ADD_NUMBER,
                0.0
            );
        }

        this.comboClear(p.getUniqueId());
        this.jumpBlocked.remove(p.getUniqueId());
        this.sensed.remove(p.getUniqueId());
        this.insuranceOnRespawn.remove(p.getUniqueId());
        this.lastWebSafe.remove(p.getUniqueId());
        this.pendingEscapes.remove(p.getUniqueId());
        this.lastEscapeFailure.remove(p.getUniqueId());
        this.acceptedSmashes.remove(p.getUniqueId());
        this.lastSmashFx.remove(p.getUniqueId());
        this.maceGate.clear(p.getUniqueId());
    }

    private void comboClear(UUID id) {
        this.combos.remove(id);
        this.bloodlust.remove(id);
    }

    public void clearCombatCombo(Player player) {
        this.comboClear(player.getUniqueId());
    }

    public void shutdown() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            this.clear(p);
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        this.clear(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void gateCooldownSmash(PrePlayerAttackEntityEvent e) {
        Player attacker = e.getPlayer();
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        if (e.willAttack()
            && weapon.getType() == Material.MACE
            && !LegendaryPolish249.faultline(weapon)
            && this.plugin.progression().hasPrivilege(attacker, "mace_wielder")) {
            long now = System.currentTimeMillis();
            long until = this.plugin.data().get(attacker).talentCooldowns.getOrDefault("mace_smash", 0L);
            if (MaceCooldownGate.blocks(attacker.getFallDistance(), attacker.isGliding(), until, now)) {
                this.maceGate.withhold(attacker);
                Text.action(attacker, "&cMace slam recharging: &f" + Math.max(1L, (until - now + 999L) / 1000L) + "s");
                Bukkit.getScheduler().runTask(this.plugin, () -> this.maceGate.restore(attacker));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void smash(EntityAttemptSmashAttackEvent e) {
        if (!LegendaryExpansion.bypassMace(e)) {
            if (e.getEntity() instanceof Player attacker
                && e.getWeapon().getType() == Material.MACE
                && this.plugin.progression().hasPrivilege(attacker, "mace_wielder")
                && e.getResult() != Result.DENY
                && (e.getResult() != Result.DEFAULT || e.getOriginalResult())) {
                long until = this.plugin.data().get(attacker).talentCooldowns.getOrDefault("mace_smash", 0L);
                if (System.currentTimeMillis() < until) {
                    e.setResult(Result.DENY);
                    long seconds = (until - System.currentTimeMillis() + 999L) / 1000L;
                    Text.action(attacker, "&cMace slam recharging: &f" + Math.max(1L, seconds) + "s");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void observedSmashAttempt(EntityAttemptSmashAttackEvent event) {
        if (event.getEntity() instanceof Player gated) {
            this.maceGate.landed(gated);
        }

        MaceShort245.observe(event);
        if (!LegendaryExpansion.bypassMace(event)) {
            if (event.getEntity() instanceof Player player && event.getWeapon().getType() == Material.MACE) {
                UUID id = player.getUniqueId();
                Result result = event.getResult();
                if (MaceSmashMath.successfulAttempt(event.getOriginalResult(), result == Result.ALLOW, result == Result.DENY)
                    && this.plugin.progression().hasPrivilege(player, "mace_wielder")) {
                    this.acceptedSmashes
                        .put(id, new TalentEffects.SmashAttempt(event.getTarget().getUniqueId(), Bukkit.getCurrentTick()));
                } else {
                    this.acceptedSmashes.remove(id);
                }
            }
        }
    }

    private void maceImpact(Player attacker, Entity target) {
        Location center = target.getLocation().add(0.0, 0.9, 0.0);
        World world = center.getWorld();
        if (this.plugin.getConfig().getBoolean("combat.mace.impact-particles", true)) {
            world.spawnParticle(Particle.GUST_EMITTER_SMALL, center, 1);
            world.spawnParticle(Particle.CLOUD, center, 26, 0.42, 0.32, 0.42, 0.06);
            DustOptions blue = new DustOptions(Color.fromRGB(3768298), 1.45F);
            world.spawnParticle(Particle.DUST, center, 17, 0.65, 0.35, 0.65, 0.025, blue);

            for (int step = 0; step < 16; step++) {
                double angle = (Math.PI * 2) * step / 16.0;
                Location ring = center.clone().add(Math.cos(angle) * 1.65, -0.67, Math.sin(angle) * 1.65);
                world.spawnParticle(Particle.DUST, ring, 1, 0.0, 0.0, 0.0, 0.0, blue);
            }
        }

        if (this.plugin.getConfig().getBoolean("combat.mace.impact-sound", true)) {
            world.playSound(center, Sound.ITEM_MACE_SMASH_GROUND, 0.75F, 1.13F);
        }
    }

    private void restoreMaceOverlay(Player player) {
        if (LegendaryExpansion.maceOverlayAllowed(player)) {
            long remaining = this.plugin.data().get(player).talentCooldowns.getOrDefault("mace_smash", 0L)
                - System.currentTimeMillis();
            int ticks = MaceSmashMath.overlayTicks(remaining);
            if (ticks > 0
                && this.plugin.progression().hasPrivilege(player, "mace_wielder")
                && this.plugin.getConfig().getBoolean("combat.mace.cooldown-overlay", true)
                && player.getCooldown(Material.MACE) < ticks) {
                player.setCooldown(Material.MACE, ticks);
            }
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (player.isOnline() && !player.isDead()) {
                this.restoreMaceOverlay(player);
            }
        }, 3L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void confirmedSmash(EntityDamageByEntityEvent e) {
        if (!LegendaryRepair217.faultlineHit(e)) {
            if (e.getDamager() instanceof Player attacker
                && attacker.getInventory().getItemInMainHand().getType() == Material.MACE
                && this.plugin.progression().hasPrivilege(attacker, "mace_wielder")) {
                TalentEffects.SmashAttempt observed = this.acceptedSmashes.get(attacker.getUniqueId());
                int tick = Bukkit.getCurrentTick();
                boolean actualAttempt = observed != null
                    && observed.target().equals(e.getEntity().getUniqueId())
                    && tick >= observed.tick()
                    && tick - observed.tick() <= 2;
                boolean special = DamageType.MACE_SMASH.equals(e.getDamageSource().getDamageType()) || actualAttempt;
                boolean shield = e.getEntity() instanceof Player defender && this.actualShieldBlock(e, defender, attacker);
                if (MaceSmashMath.connects(special, e.isCancelled(), MaceShort245.beforeAbsorption(e), shield)) {
                    Map<String, Long> timers = this.plugin.data().get(attacker).talentCooldowns;
                    long timestamp = System.currentTimeMillis();
                    if (timers.getOrDefault("mace_smash", 0L) <= timestamp
                        && this.lastSmashFx.getOrDefault(attacker.getUniqueId(), Integer.MIN_VALUE) != tick) {
                        int base = this.plugin.getConfig().getInt("combat.mace.slam-cooldown-seconds", 60);
                        int mastery = this.plugin.getConfig().getInt("combat.mace.mastery-slam-cooldown-seconds", 30);
                        int seconds = Math.max(0, Math.min(3600, this.has(attacker, "mace_mastery") ? mastery : base));
                        seconds = SeasonMechanics.aftershockSeconds(
                            AbilityBalance.rapid(AbilityBalance.intValue("mace_wielder.cooldown"), attacker), attacker
                        );
                        this.lastSmashFx.put(attacker.getUniqueId(), tick);
                        this.acceptedSmashes.remove(attacker.getUniqueId());
                        if (seconds > 0) {
                            timers.put("mace_smash", timestamp + seconds * 1000L);
                            this.plugin.data().dirty();
                            if (this.plugin.getConfig().getBoolean("combat.mace.cooldown-overlay", true)) {
                                attacker.setCooldown(Material.MACE, Math.max(attacker.getCooldown(Material.MACE), seconds * 20));
                            }
                        }

                        this.maceImpact(attacker, e.getEntity());
                        this.plugin.talentFeedback().activated(attacker, "mace_smash", seconds);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void combat(EntityDamageByEntityEvent e) {
        if (!(e.getDamage() <= 0.0) && e.getEntity() instanceof Player victim) {
            Player attacker = credited(e);
            if (attacker != null && !attacker.equals(victim)) {
                if (this.has(attacker, "executioner")
                    && victim.getHealth() < maxHealth(victim) * this.td("executioner.health-threshold-fraction", 0.5)) {
                    e.setDamage(e.getDamage() * (1.0 + this.td("executioner.bonus-damage-fraction", 0.1)));
                    if (e.getFinalDamage() > 0.0) {
                        this.plugin.talentFeedback().passive(attacker, "executioner");
                    }
                }

                if (e.getDamager() instanceof Player
                    && e.getCause() == DamageCause.ENTITY_ATTACK
                    && this.has(attacker, "combo_breaker")) {
                    TalentEffects.Combo previous = this.combos.get(attacker.getUniqueId());
                    int threshold = Math.max(1, this.ti("combo-breaker.hits-required", 3));
                    if (previous != null
                        && previous.victim().equals(victim.getUniqueId())
                        && System.currentTimeMillis() - previous.lastHit()
                            <= this.ti("combo-breaker.window-seconds", 5) * 1000L
                        && previous.hits() >= threshold) {
                        e.setDamage(e.getDamage() * (1.0 + this.td("combo-breaker.bonus-damage-fraction", 0.1)));
                        if (e.getFinalDamage() > 0.0 && previous.hits() == threshold) {
                            this.plugin.talentFeedback().passive(attacker, "combo_breaker");
                        }
                    }
                }
            }
        }
    }

    private boolean actualShieldBlock(EntityDamageByEntityEvent e, Player defender, Player attacker) {
        if (defender.isBlocking() && e.getCause() == DamageCause.ENTITY_ATTACK) {
            try {
                if (e.isApplicable(DamageModifier.BLOCKING)) {
                    return e.getDamage(DamageModifier.BLOCKING) < -0.01;
                }
            } catch (UnsupportedOperationException | IllegalArgumentException var6) {
            }

            if (!(e.getFinalDamage() > 0.001) && !(e.getDamage() <= 0.0)) {
                Vector toward = attacker.getLocation().toVector().subtract(defender.getLocation().toVector()).setY(0);
                Vector facing = defender.getLocation().getDirection().setY(0);
                return toward.lengthSquared() > 0.001
                    && facing.lengthSquared() > 0.001
                    && facing.normalize().dot(toward.normalize()) > 0.25;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void shieldDisable(PlayerShieldDisableEvent e) {
        if (e.getDamager() instanceof Player attacker
            && axe(attacker.getInventory().getItemInMainHand().getType())
            && this.has(attacker, "sunder")
            && this.available(attacker, "sunder")) {
            int extra = Math.max(0, this.ti("sunder.extra-shield-disable-ticks", 30));
            if (extra > 0) {
                e.setCooldown(Math.min(72000, e.getCooldown() + extra));
                this.start(attacker, "sunder", this.ti("sunder.cooldown-seconds", 45));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void blockedShield(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player defender
            && e.getDamager() instanceof Player attacker
            && !defender.equals(attacker)
            && this.has(defender, "riposte")
            && this.actualShieldBlock(e, defender, attacker)
            && this.available(defender, "riposte")) {
            int length = Math.max(1, this.ti("riposte.duration-seconds", 2));
            boolean slow = this.apply(attacker, PotionEffectType.SLOWNESS, 1, length);
            this.jumpBlocked.put(attacker.getUniqueId(), System.currentTimeMillis() + length * 1000L);
            this.start(defender, "riposte", this.ti("riposte.cooldown-seconds", 45));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void landedHit(EntityDamageByEntityEvent e) {
        if (!(e.getFinalDamage() <= 0.0) && e.getEntity() instanceof Player victim) {
            Player attacker = credited(e);
            if (attacker != null && !attacker.equals(victim)) {
                this.combos.remove(victim.getUniqueId());
                boolean melee = e.getDamager() instanceof Player && e.getCause() == DamageCause.ENTITY_ATTACK;
                if (melee) {
                    if (this.has(attacker, "combo_breaker")) {
                        long now = System.currentTimeMillis();
                        TalentEffects.Combo previous = this.combos.get(attacker.getUniqueId());
                        int hits = previous != null
                                && previous.victim().equals(victim.getUniqueId())
                                && now - previous.lastHit() <= this.ti("combo-breaker.window-seconds", 5) * 1000L
                            ? previous.hits()
                            : 0;
                        this.combos.put(attacker.getUniqueId(), new TalentEffects.Combo(victim.getUniqueId(), hits + 1, now));
                    }

                    if (this.has(attacker, "concussive_blow")
                        && this.available(attacker, "concussive")
                        && this.apply(
                            victim, PotionEffectType.MINING_FATIGUE, 1, this.ti("concussive-blow.duration-seconds", 5)
                        )) {
                        this.start(attacker, "concussive", this.ti("concussive-blow.cooldown-seconds", 45));
                    }

                    if (this.has(attacker, "bloodlust") && attacker.getCooledAttackStrength(0.0F) >= 0.9) {
                        int needed = Math.max(1, this.ti("bloodlust.hits-required", 5));
                        int count = Math.min(needed, this.bloodlust.getOrDefault(attacker.getUniqueId(), 0) + 1);
                        if (count >= needed
                            && this.available(attacker, "bloodlust_heal")
                            && attacker.getHealth() < maxHealth(attacker) - 0.01) {
                            this.heal(attacker, this.td("bloodlust.heal-hearts", 1.0));
                            this.start(attacker, "bloodlust_heal", this.ti("bloodlust.cooldown-seconds", 15));
                            count = 0;
                        }

                        this.bloodlust.put(attacker.getUniqueId(), count);
                    }
                }

                if (this.has(attacker, "battle_sense")) {
                    TalentEffects.Sense previous = this.sensed.get(attacker.getUniqueId());
                    long now = System.currentTimeMillis();
                    if (previous == null || now >= previous.expires() || !previous.target().equals(victim.getUniqueId())) {
                        this.plugin.talentFeedback().passive(attacker, "battle_sense");
                    }

                    this.sensed
                        .put(
                            attacker.getUniqueId(),
                            new TalentEffects.Sense(
                                victim.getUniqueId(), now + this.ti("battle-sense.duration-seconds", 8) * 1000L
                            )
                        );
                    SpreeUi20.markSense(this.plugin, attacker, victim, now, this.ti("battle-sense.duration-seconds", 8));
                }

                if (this.has(attacker, "scavenger")
                    && this.available(attacker, "scavenger")
                    && ThreadLocalRandom.current().nextDouble() < this.td("scavenger.chance", 0.15)) {
                    int cap = SpreeUpdate206.scavengerCap(
                        this.plugin.getConfig().getInt("privileges.max-wind-charges", 64)
                            + (this.has(attacker, "expanded_reserves") ? this.ti("expanded-reserves.extra-items", 64) : 0),
                        attacker
                    );
                    int held = 0;
                    int free = 0;

                    for (ItemStack item : attacker.getInventory().getStorageContents()) {
                        if (item != null && !item.getType().isAir()) {
                            if (item.getType() == Material.WIND_CHARGE) {
                                held += item.getAmount();
                                free += Math.max(0, item.getMaxStackSize() - item.getAmount());
                            }
                        } else {
                            free += 64;
                        }
                    }

                    ItemStack offhand = attacker.getInventory().getItemInOffHand();
                    if (offhand.getType() == Material.WIND_CHARGE) {
                        held += offhand.getAmount();
                    }

                    int amount = Math.min(this.ti("scavenger.wind-charges", 4), Math.min(Math.max(0, cap - held), free));
                    if (amount > 0) {
                        Map<Integer, ItemStack> overflow = attacker.getInventory()
                            .addItem(new ItemStack(Material.WIND_CHARGE, amount));
                        int delivered = amount - overflow.values().stream().mapToInt(ItemStack::getAmount).sum();
                        if (delivered > 0) {
                            this.start(attacker, "scavenger", this.ti("scavenger.cooldown-seconds", 90));
                        }
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent e) {
        if (!CartDebufferIntegration.shouldDeferDefense(this.plugin, e)) {
            if (e.getEntity() instanceof Player p && !(e.getFinalDamage() <= 0.0)) {
                if (e.getCause() == DamageCause.FALL && this.has(p, "acrobat")) {
                    double factor = Math.max(0.0, Math.min(1.0, this.td("acrobat.fall-damage-multiplier", 0.6)));
                    if (factor < 1.0) {
                        e.setDamage(e.getDamage() * factor);
                        this.plugin.talentFeedback().passive(p, "acrobat");
                    }
                }

                if (this.has(p, "second_wind")
                    && p.getHealth() - e.getFinalDamage()
                        <= maxHealth(p) * this.td("second-wind.health-threshold-fraction", 0.3)
                    && this.defensiveAvailable(p, "second_wind")
                    && this.apply(p, PotionEffectType.ABSORPTION, 0, this.ti("second-wind.duration-seconds", 8))) {
                    this.startDefense(p, "second_wind", this.ti("second-wind.cooldown-seconds", 90));
                } else if (this.has(p, "iron_will")
                    && e.getFinalDamage() >= this.td("iron-will.trigger-hearts", 3.0) * 2.0
                    && this.defensiveAvailable(p, "iron_will")
                    && this.apply(p, PotionEffectType.RESISTANCE, 0, this.ti("iron-will.duration-seconds", 5))) {
                    this.startDefense(p, "iron_will", this.ti("iron-will.cooldown-seconds", 75));
                }

                if (this.has(p, "escape_artist")
                    && this.available(p, "escape_artist")
                    && (p.hasPotionEffect(PotionEffectType.SLOWNESS) || this.touchesWeb(p, p.getLocation()))) {
                    this.queueEscape(p);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void noJump(PlayerJumpEvent e) {
        if (System.currentTimeMillis() < this.jumpBlocked.getOrDefault(e.getPlayer().getUniqueId(), 0L)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void goldenApple(PlayerItemConsumeEvent e) {
        GoldenAegisFix.onConsume(e);
        Player p = e.getPlayer();
        if (e.getItem().getType() == Material.GOLDEN_APPLE && this.has(p, "golden_aegis") && this.available(p, "golden_aegis")) {
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                if (p.isOnline() && !p.isDead() && this.has(p, "golden_aegis") && this.available(p, "golden_aegis")) {
                    double before = p.getAbsorptionAmount();
                    double added = Math.max(0, this.ti("golden-aegis.extra-absorption-hearts", 2) * 2);
                    double after = Math.max(before, Math.min(4.0 + added, before + added));
                    if (after > before + 0.01 && GoldenAegisFix.grant(p, after)) {
                        this.start(p, "golden_aegis", this.ti("golden-aegis.cooldown-seconds", 45));
                    }
                }
            }, 2L);
        }
    }

    public void onEligibleKill(Player var1) {
        Season3.eligibleKill(var1);
    }

    public int protectedDeath(Player var1, int var2, int var3) {
        return var3;
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent e) {
        Integer saved = this.insuranceOnRespawn.remove(e.getPlayer().getUniqueId());
        if (saved != null) {
            Bukkit.getScheduler()
                .runTaskLater(
                    this.plugin,
                    () -> {
                        Player p = e.getPlayer();
                        if (p.isOnline() && !p.isDead()) {
                            Text.send(
                                p,
                                this.plugin.prefix()
                                    + "&aStreak Insurance saved &f"
                                    + saved
                                    + " &aSpree levels! &7Check &b/spree cooldowns &7for its recharge."
                            );
                            this.plugin
                                .talentFeedback()
                                .activated(p, "streak_insurance", this.ti("streak-insurance.cooldown-seconds", 600));
                        }
                    },
                    2L
                );
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void wind(ProjectileHitEvent e) {
        if (e.getEntity() instanceof WindCharge charge && charge.getShooter() instanceof Player p && this.has(p, "windrunner")) {
            if (charge.getWorld().equals(p.getWorld()) && !(charge.getLocation().distanceSquared(p.getLocation()) > 16.0)) {
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (p.isOnline() && !p.isDead() && this.has(p, "windrunner")) {
                        p.setVelocity(p.getVelocity().multiply(this.td("windrunner.velocity-multiplier", 1.25)));
                        this.plugin.talentFeedback().passive(p, "windrunner");
                    }
                }, 1L);
            }
        }
    }

    public void tick() {
        GoldenAegisFix.tick(this.plugin);
        long now = System.currentTimeMillis();

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.isDead()
                && this.has(p, "escape_artist")
                && this.available(p, "escape_artist")
                && this.touchesWeb(p, p.getLocation())) {
                this.queueEscape(p);
            }

            TalentEffects.Sense sense = this.sensed.get(p.getUniqueId());
            if (sense != null
                && now < sense.expires()
                && this.has(p, "battle_sense")
                && !this.plugin.talentFeedback().suppressBattleSense(p)) {
                Player target = Bukkit.getPlayer(sense.target());
                if (target != null && target.isOnline() && !target.isDead()) {
                    String ignored = "&9&lBATTLE SENSE &7"
                        + FinalLegendaries1868.visibleName(target)
                        + " &c"
                        + Math.round(target.getHealth() / 1.0 * 10.0) / 10.0
                        + " HP";
                }
            }
        }
    }

    public void registerRecipes() {
        ShulkerTalent206.register(this.plugin);
    }

    private boolean blacksmithRecipe(Recipe var1) {
        return ShulkerTalent206.isRecipe(var1);
    }

    @EventHandler
    public void prepared(PrepareItemCraftEvent e) {
        if (this.blacksmithRecipe(e.getRecipe())) {
            if (!(e.getView().getPlayer() instanceof Player p && this.has(p, "blacksmith"))) {
                e.getInventory().setResult(new ItemStack(Material.AIR));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void crafted(CraftItemEvent e) {
        if (this.blacksmithRecipe(e.getRecipe())) {
            if (!(e.getWhoClicked() instanceof Player p && this.has(p, "blacksmith"))) {
                e.setCancelled(true);
                if (e.getWhoClicked() instanceof Player p) {
                    Text.action(p, "&cShulker Crafter Talent required.");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void craftedFeedback(CraftItemEvent e) {
        if (this.blacksmithRecipe(e.getRecipe())
            && e.getWhoClicked() instanceof Player p
            && this.has(p, "blacksmith")
            && e.getCurrentItem() != null
            && !e.getCurrentItem().getType().isAir()) {
            this.plugin.talentFeedback().passive(p, "blacksmith");
        }
    }

    public void damageAfterCart1867(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && !(e.getFinalDamage() <= 0.0)) {
            if (e.getCause() == DamageCause.FALL && this.has(p, "acrobat")) {
                double factor = Math.max(0.0, Math.min(1.0, this.td("acrobat.fall-damage-multiplier", 0.6)));
                if (factor < 1.0) {
                    e.setDamage(e.getDamage() * factor);
                    this.plugin.talentFeedback().passive(p, "acrobat");
                }
            }

            if (this.has(p, "second_wind")
                && p.getHealth() - e.getFinalDamage() <= maxHealth(p) * this.td("second-wind.health-threshold-fraction", 0.3)
                && this.defensiveAvailable(p, "second_wind")
                && this.apply(p, PotionEffectType.ABSORPTION, 0, this.ti("second-wind.duration-seconds", 8))) {
                this.startDefense(p, "second_wind", this.ti("second-wind.cooldown-seconds", 90));
            } else if (this.has(p, "iron_will")
                && e.getFinalDamage() >= this.td("iron-will.trigger-hearts", 3.0) * 2.0
                && this.defensiveAvailable(p, "iron_will")
                && this.apply(p, PotionEffectType.RESISTANCE, 0, this.ti("iron-will.duration-seconds", 5))) {
                this.startDefense(p, "iron_will", this.ti("iron-will.cooldown-seconds", 75));
            }

            if (this.has(p, "escape_artist")
                && this.available(p, "escape_artist")
                && (p.hasPotionEffect(PotionEffectType.SLOWNESS) || this.touchesWeb(p, p.getLocation()))) {
                this.queueEscape(p);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void goldenAegisAbsorptionChange(EntityPotionEffectEvent var1) {
        GoldenAegisFix.onEffect(var1);
    }

    private record Combo(UUID victim, int hits, long lastHit) {
    }

    private record Sense(UUID target, long expires) {
    }

    private record SmashAttempt(UUID target, int tick) {
    }
}
