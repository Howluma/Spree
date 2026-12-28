package dev.howluma.spreecore;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import io.papermc.paper.event.player.PlayerItemGroupCooldownEvent;
import io.papermc.paper.event.player.PlayerShieldDisableEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.WindCharge;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityKnockbackByEntityEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.entity.EntityKnockbackEvent.KnockbackCause;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerFishEvent.State;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

public final class CombatExtensions implements Listener {
    private static CombatExtensions instance;
    private final JavaPlugin plugin;
    private final Map<UUID, Long> gust = new HashMap<>();
    private final Map<UUID, Integer> grappleUntil = new HashMap<>();
    private final Map<UUID, CombatExtensions.Wear> wear = new HashMap<>();
    private final Map<UUID, CombatExtensions.Charge> charges = new HashMap<>();
    private final Map<UUID, CombatExtensions.Dash> dashes = new HashMap<>();
    private final Map<UUID, Long> crippled = new HashMap<>();
    private final Set<UUID> bashSource = new HashSet<>();
    private final Set<UUID> potionReentry = new HashSet<>();
    private int ticks;
    private static final NamespacedKey BOW_SHOT = new NamespacedKey("spreecore", "ballistic_bow_shot");
    private static final NamespacedKey GUST_PRIME = new NamespacedKey("spreecore", "gust_prime");
    private static final NamespacedKey BALLISTIC = new NamespacedKey("spreecore", "ballistic_cart");
    private static final Set<String> HARMFUL = Set.of(
        "slowness",
        "mining_fatigue",
        "instant_damage",
        "nausea",
        "blindness",
        "hunger",
        "weakness",
        "poison",
        "wither",
        "levitation",
        "darkness",
        "unluck"
    );

    private CombatExtensions(JavaPlugin var1) {
        this.plugin = var1;
    }

    public static void install(JavaPlugin var0) {
        if (instance == null) {
            instance = new CombatExtensions(var0);
            Bukkit.getPluginManager().registerEvents(instance, var0);
            Bukkit.getScheduler().runTaskTimer(var0, instance::tick, 1L, 1L);
        }
    }

    public static void shutdown() {
        if (instance != null) {
            for (Player var0 : Bukkit.getOnlinePlayers()) {
                instance.clear(var0);
            }

            instance = null;
        }
    }

    static double v(String var0) {
        return AbilityBalance.v(var0);
    }

    static int copies(Player var0, String var1) {
        return Season3.store == null ? 0 : Season3.copies(var0, var1);
    }

    static boolean has(Player var0, String var1) {
        return Season3.has(var0, var1);
    }

    static boolean combat(Player var0) {
        return var0 != null && var0.isOnline() && SeasonMechanics.combatPlayer(var0);
    }

    static double frac(String var0) {
        return v(var0) / 100.0;
    }

    static double clamped(double var0, double var2, double var4) {
        return Math.max(var2, Math.min(var4, var0));
    }

    static boolean enemy(Player var0, Player var1) {
        return var0.getWorld() == var1.getWorld() && var0.getWorld().getPVP() && SeasonMechanics.enemy(var0, var1);
    }

    static boolean validAbility(Player var0, String var1) {
        return combat(var0) && has(var0, var1);
    }

    static boolean isExplosion(EntityDamageEvent var0) {
        return var0.getCause() == DamageCause.ENTITY_EXPLOSION || var0.getCause() == DamageCause.BLOCK_EXPLOSION;
    }

    static void attr(Player var0, String var1, String var2, double var3, String var5) {
        Season3.attr(var0, var1, var2, var3, var5);
    }

    public static boolean bashAttack(Object var0) {
        Entity var3;
        if (instance != null && var0 instanceof EntityDamageByEntityEvent var1 && (var3 = var1.getDamager()) instanceof Player) {
            Player var2 = (Player)var3;
            if (instance.bashSource.contains(var2.getUniqueId())) {
                return true;
            }
        }

        return false;
    }

    static void scaleFinal(EntityDamageEvent var0, double var1) {
        if (var1 != 1.0 && !var0.isCancelled()) {
            double var3 = bulwarkCredit(var0) * var1;
            DamageModifier[] var8;
            int var7 = (var8 = DamageModifier.values()).length;

            for (int var6 = 0; var6 < var7; var6++) {
                DamageModifier var5 = var8[var6];
                if (var5 != DamageModifier.ABSORPTION && var0.isApplicable(var5)) {
                    var0.setDamage(var5, var0.getDamage(var5) * var1);
                }
            }

            absorption(var0, var3);
        }
    }

    static double bulwarkCredit(EntityDamageEvent var0) {
        Entity var2;
        if ((var2 = var0.getEntity()) instanceof Player) {
            Player var1 = (Player)var2;
            if (has(var1, "bulwark") && var0.isApplicable(DamageModifier.ABSORPTION)) {
                return Math.max(0.0, -var0.getDamage(DamageModifier.ABSORPTION)) * frac("bulwark.percent");
            }
        }

        return 0.0;
    }

    static void absorption(EntityDamageEvent var0, double var1) {
        Entity var4;
        if ((var4 = var0.getEntity()) instanceof Player) {
            Player var3 = (Player)var4;
            if (var0.isApplicable(DamageModifier.ABSORPTION)) {
                DamageModifier var5 = DamageModifier.ABSORPTION;
                double var6 = Math.max(0.0, var0.getFinalDamage() - var0.getDamage(var5) + var1);
                double var8 = has(var3, "bulwark") ? frac("bulwark.percent") : 0.0;
                double var10 = Math.min(var6 / (1.0 + var8), var3.getAbsorptionAmount());
                var0.setDamage(DamageModifier.BASE, Math.max(0.0, var0.getDamage() + var1 - var10 * var8));
                var0.setDamage(var5, -var10);
            }
        }
    }

    public static double resolveReduction(double var0, double var2, double var4, double var6, double var8) {
        if (var2 <= 0.0) {
            return 0.0;
        } else {
            double var10 = 100.0 * var0 / var2;
            if (var6 <= var8) {
                return var10 <= var8 ? var4 : 0.0;
            } else {
                return var4 * clamped((var6 - var10) / (var6 - var8), 0.0, 1.0);
            }
        }
    }

    public static double reduction(Player var0) {
        AttributeInstance var1 = var0.getAttribute(Attribute.MAX_HEALTH);
        return has(var0, "resolve") && var1 != null
            ? resolveReduction(
                var0.getHealth(), var1.getValue(), frac("resolve.percent"), v("resolve.start_at"), v("resolve.max_at")
            )
            : 0.0;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void finalDamage(EntityDamageEvent var1) {
        Entity var3;
        if ((var3 = var1.getEntity()) instanceof Player) {
            Player var2 = (Player)var3;
            if (var1 instanceof EntityDamageByEntityEvent var4) {
                Object var5 = SeasonMechanics.origin(var4);
                if (var5 instanceof AbstractArrow var6 && "crossbow".equals(SeasonMechanics.tag(var6, "disruptor"))) {
                    disruptor(var4, var2);
                }

                if (SeasonMechanics.isTnt(var5) && SeasonMechanics.blockedDamage(var4)) {
                    breach(var4, var2, "airburst", 24);
                }
            }

            double var10 = 1.0;
            if (var1.getCause() != DamageCause.VOID && var1.getCause() != DamageCause.KILL) {
                var10 *= 1.0 - reduction(var2);
            }

            if (isExplosion(var1)) {
                var10 *= Math.pow(1.0 - frac("blast_guard.percent"), copies(var2, "blast_guard"));
            }

            scaleFinal(var1, var10 * TntSelfDamage.multiplier(var1));
            SpearMastery.apply(var1);
            Season3.survive(var1);
        }
    }

    /** Disables the shield that just blocked this explosion, if its owner has the Talent ready. */
    private static boolean breach(EntityDamageEvent event, Player victim, String talent, int cooldown) {
        if (instance == null
            || !(SeasonMechanics.ownerOfDamage(event) instanceof Player owner)
            || !enemy(owner, victim)
            || !ShieldPolicy.proc(owner, talent, cooldown)) {
            return false;
        }

        int ticks = Season3.disableTicks(victim, owner, (int)Math.round(v(talent + ".stun") * 20.0));
        Bukkit.getScheduler().runTask(instance.plugin, () -> {
            if (ShieldPolicy.enabled() && combat(victim)) {
                victim.clearActiveItem();
                victim.setCooldown(Material.SHIELD, Math.max(victim.getCooldown(Material.SHIELD), ticks));
                TalentStatus.shieldDown(victim, TalentStatus.label(talent));
                Season3.shieldDisabled(victim, owner);
            }
        });
        return true;
    }

    /** The share of a blocked TNT minecart blast that still hurts: 0 unless Cart Breach triggers. */
    static double cartBreach(EntityDamageEvent event) {
        return event.getEntity() instanceof Player victim && breach(event, victim, "cart_breach", 40) ? frac("cart_breach.through") : 0.0;
    }

    /**
     * Piercing: melee hits remove more absorption than they normally would. Only the absorption that is left after
     * the hit is taken, so the bonus never reaches normal health and never changes armor wear.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void piercing(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim && ordinaryHit(event, victim) && event.isApplicable(DamageModifier.ABSORPTION)) {
            int copies = copies((Player)event.getDamager(), "piercing");
            double absorbed = -event.getDamage(DamageModifier.ABSORPTION);
            double left = victim.getAbsorptionAmount() - absorbed;
            if (copies > 0 && absorbed > 0.0 && left > 0.0) {
                victim.setAbsorptionAmount(absorbed + Math.max(0.0, left - absorbed * frac("piercing.percent") * copies));
            }
        }
    }

    /** True for a direct melee hit on an enemy player with an ordinary weapon, not a bash or indirect hit. */
    private static boolean ordinaryHit(EntityDamageByEntityEvent event, Player victim) {
        return event.getCause() == DamageCause.ENTITY_ATTACK
            && event.getDamager() instanceof Player attacker
            && !bashAttack(event)
            && !SeasonMechanics.indirect.containsKey(attacker.getUniqueId())
            && Season3.ordinary(attacker, Season3.held(attacker))
            && enemy(attacker, victim);
    }

    /**
     * The enemy player behind damage that came from a projectile, explosion, thrown potion or similar source. Null for
     * damage a player deals directly: melee, Thorns and Talent or legendary abilities.
     */
    private static Player remoteAttacker(EntityDamageEvent event, Player victim) {
        if (SeasonMechanics.origin(event) instanceof Player) {
            return null;
        }

        Player owner = SeasonMechanics.ownerOfDamage(event) instanceof Player player
            ? player
            : ((SpreeCorePlugin)instance.plugin).combat().creditedPlayer(event);
        return owner != null && enemy(owner, victim) ? owner : null;
    }

    /**
     * Lifesteal from damage that really landed on a player. Leech heals for part of ordinary melee and remote damage.
     * Remote hits also count for Bloodlust here; its melee hits are counted in Season3.offense.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void lifesteal(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player victim) {
            double dealt = Math.min(Season3.beforeAbs(event), victim.getHealth() + victim.getAbsorptionAmount());
            if (dealt > 0.0) {
                Player remote = remoteAttacker(event, victim);
                Player attacker = remote == null && event instanceof EntityDamageByEntityEvent hit && ordinaryHit(hit, victim)
                    ? (Player)hit.getDamager()
                    : remote;
                if (attacker != null) {
                    int copies = copies(attacker, "leech");
                    if (copies > 0) {
                        Season3.restoreHealth(attacker, dealt * frac("leech.percent") * copies);
                    }

                    if (remote != null) {
                        Season3.bloodlust(remote, victim);
                    }
                }
            }
        }
    }

    private static void disruptor(EntityDamageByEntityEvent var0, Player var1) {
        DamageModifier var2 = DamageModifier.ARMOR;
        if (var0.isApplicable(var2) && !(var0.getDamage(var2) >= 0.0)) {
            AttributeInstance var3 = var1.getAttribute(Attribute.ARMOR);
            AttributeInstance var4 = var1.getAttribute(Attribute.ARMOR_TOUGHNESS);
            if (var3 != null && var4 != null) {
                double var5 = bulwarkCredit(var0);
                double var7 = var0.getDamage(var2);
                double var9 = var0.getDamage() + var5;
                if (var0.isApplicable(DamageModifier.BLOCKING)) {
                    var9 += var0.getDamage(DamageModifier.BLOCKING);
                }

                if (var0.isApplicable(DamageModifier.HARD_HAT)) {
                    var9 += var0.getDamage(DamageModifier.HARD_HAT);
                }

                if (!(var9 <= 0.0)) {
                    double var11 = SeasonMechanics.armorDamage(
                        var9,
                        var3.getValue() * (1.0 - frac("disruptor.defense")),
                        var4.getValue() * (1.0 - frac("disruptor.percent"))
                    );
                    double var13 = var9 + var7;
                    if (!(var11 <= var13) && !(var13 <= 0.0)) {
                        var0.setDamage(var2, var11 - var9);

                        for (DamageModifier var15 : List.of(DamageModifier.RESISTANCE, DamageModifier.MAGIC)) {
                            if (var0.isApplicable(var15)) {
                                var0.setDamage(var15, var0.getDamage(var15) * var11 / var13);
                            }
                        }

                        absorption(var0, var5);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void critical(EntityDamageByEntityEvent var1) {
        Entity var3;
        if (var1.getCause() == DamageCause.ENTITY_ATTACK && (var3 = var1.getDamager()) instanceof Player) {
            Player var2 = (Player)var3;
            Entity var5;
            if ((var5 = var1.getEntity()) instanceof Player) {
                Player var4 = (Player)var5;
                if (enemy(var2, var4) && !bashAttack(var1)) {
                    int var6 = copies(var2, "precision");
                    if (var6 > 0
                        && Season3.ordinary(var2, var2.getInventory().getItemInMainHand())
                        && SeasonMechanics.critical(var2)
                        && !var2.hasPotionEffect(PotionEffectType.BLINDNESS)
                        && !var2.isSwimming()) {
                        var1.setDamage(var1.getDamage() * (1.0 + frac("precision.percent") * var6));
                    }

                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordWear(EntityDamageByEntityEvent var1) {
        Entity var3;
        if ((var3 = var1.getEntity()) instanceof Player) {
            Player var2 = (Player)var3;
            Object var4 = SeasonMechanics.ownerOfDamage(var1);
            if (var4 instanceof Player var5 && enemy(var5, var2)) {
                int var6 = copies(var5, "attrition");
                if (var6 > 0) {
                    this.wear.put(var2.getUniqueId(), new CombatExtensions.Wear(this.ticks, frac("attrition.percent") * var6));
                } else {
                    this.wear.remove(var2.getUniqueId());
                }
            } else {
                this.wear.remove(var2.getUniqueId());
            }

            if (bashAttack(var1) && var4 instanceof Player var7 && enemy(var7, var2)) {
                this.crippled
                    .put(var2.getUniqueId(), System.currentTimeMillis() + Math.round(v("shield_bash.duration") * 1000.0));
                this.cripple(var2);
                TalentStatus.crippled(
                    var2, (int)Math.round(v("shield_bash.duration") * 20.0), () -> this.crippled.containsKey(var2.getUniqueId())
                );
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void itemWear(PlayerItemDamageEvent var1) {
        CombatExtensions.Wear var2 = this.wear.get(var1.getPlayer().getUniqueId());
        if (var2 != null && var2.tick == this.ticks && var1.getDamage() > 0) {
            String var3 = var1.getItem().getType().name();
            if (var3.equals("SHIELD")
                || var3.endsWith("_HELMET")
                || var3.endsWith("_CHESTPLATE")
                || var3.endsWith("_LEGGINGS")
                || var3.endsWith("_BOOTS")
                || var3.equals("ELYTRA")) {
                double var4 = var1.getDamage() * var2.multiplier;
                int var6 = (int)var4;
                if (ThreadLocalRandom.current().nextDouble() < var4 - var6) {
                    var6++;
                }

                if (var6 > 0) {
                    var1.setDamage(var1.getDamage() + var6);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void potion(EntityPotionEffectEvent var1) {
        Entity var3;
        if ((var3 = var1.getEntity()) instanceof Player) {
            Player var2 = (Player)var3;
            if (!this.potionReentry.contains(var2.getUniqueId())
                && var1.getNewEffect() != null
                && (var1.isOverride() || var1.getOldEffect() == null)) {
                PotionEffect var4 = var1.getNewEffect();
                if (var4.getDuration() > 1 && HARMFUL.contains(var4.getType().getKey().getKey()) && !var4.getType().isInstant()
                    )
                 {
                    int var5 = copies(var2, "resilience");
                    if (var5 <= 0) {
                        return;
                    }

                    int var6 = Math.max(
                        1, (int)Math.round(var4.getDuration() * Math.pow(1.0 - frac("resilience.percent"), var5))
                    );
                    if (var6 >= var4.getDuration()) {
                        return;
                    }

                    var1.setCancelled(true);
                    Bukkit.getScheduler()
                        .runTask(
                            this.plugin,
                            () -> {
                                if (combat(var2)) {
                                    this.potionReentry.add(var2.getUniqueId());

                                    try {
                                        var2.addPotionEffect(
                                            new PotionEffect(
                                                var4.getType(),
                                                var6,
                                                var4.getAmplifier(),
                                                var4.isAmbient(),
                                                var4.hasParticles(),
                                                var4.hasIcon()
                                            )
                                        );
                                    } finally {
                                        this.potionReentry.remove(var2.getUniqueId());
                                    }
                                }
                            }
                        );
                    return;
                }

                return;
            }
        }
    }

    public static String safeMaterial(String var0, String var1) {
        if (var0.endsWith("_selected")) {
            return "LIME_DYE";
        }

        if (var0.endsWith("_inactive")) {
            return "GRAY_DYE";
        }

        String var2 = var1;
        switch (var1.hashCode()) {
            case -2076338707:
                if (!var2.equals("CHARCOAL")) {
                    return "PAPER";
                }
                break;
            case -2071130378:
                if (!var2.equals("BLAZE_POWDER")) {
                    return "PAPER";
                }
                break;
            case -1966975285:
                if (var2.equals("ENCHANTED_GOLDEN_APPLE")) {
                    return "GOLD_NUGGET";
                }

                return "PAPER";
            case -1929101933:
                if (var2.equals("POTION")) {
                    return "PRISMARINE_CRYSTALS";
                }

                return "PAPER";
            case -1921929932:
                if (!var2.equals("DIAMOND")) {
                    return "PAPER";
                }
                break;
            case -1895488869:
                if (!var2.equals("QUARTZ")) {
                    return "PAPER";
                }
                break;
            case -1893189120:
                if (!var2.equals("GHAST_TEAR")) {
                    return "PAPER";
                }
                break;
            case -1850010775:
                if (var2.equals("SHIELD")) {
                    return "IRON_INGOT";
                }

                return "PAPER";
            case -1838656495:
                if (!var2.equals("STRING")) {
                    return "PAPER";
                }
                break;
            case -1560511928:
                if (!var2.equals("RECOVERY_COMPASS")) {
                    return "PAPER";
                }
                break;
            case -1555688322:
                if (!var2.equals("PLAYER_HEAD")) {
                    return "PAPER";
                }
                break;
            case -1389040246:
                if (var2.equals("CROSSBOW")) {
                    return "STRING";
                }

                return "PAPER";
            case -1254804630:
                if (var2.equals("HONEY_BOTTLE")) {
                    return "PRISMARINE_CRYSTALS";
                }

                return "PAPER";
            case -1080169432:
                if (!var2.equals("WRITABLE_BOOK")) {
                    return "PAPER";
                }
                break;
            case -1065341820:
                if (var2.equals("GOLDEN_APPLE")) {
                    return "GOLD_NUGGET";
                }

                return "PAPER";
            case -916080124:
                if (!var2.equals("EMERALD")) {
                    return "PAPER";
                }
                break;
            case -829199152:
                if (!var2.equals("TURTLE_HELMET")) {
                    return "PAPER";
                }
                break;
            case -359581482:
                if (!var2.equals("COMPARATOR")) {
                    return "PAPER";
                }
                break;
            case -342000110:
                if (var2.equals("TRIDENT")) {
                    return "STRING";
                }

                return "PAPER";
            case -287426696:
                if (var2.equals("TNT_MINECART")) {
                    return "GUNPOWDER";
                }

                return "PAPER";
            case -286003271:
                if (!var2.equals("GLOWSTONE_DUST")) {
                    return "PAPER";
                }
                break;
            case -261237629:
                if (!var2.equals("FEATHER")) {
                    return "PAPER";
                }
                break;
            case -176914292:
                if (!var2.equals("AMETHYST_SHARD")) {
                    return "PAPER";
                }
                break;
            case -104507664:
                if (!var2.equals("IRON_INGOT")) {
                    return "PAPER";
                }
                break;
            case -69117298:
                if (var2.equals("MILK_BUCKET")) {
                    return "PRISMARINE_CRYSTALS";
                }

                return "PAPER";
            case 65962:
                if (var2.equals("BOW")) {
                    return "STRING";
                }

                return "PAPER";
            case 83226:
                if (var2.equals("TNT")) {
                    return "GUNPOWDER";
                }

                return "PAPER";
            case 2044649:
                if (!var2.equals("BOOK")) {
                    return "PAPER";
                }
                break;
            case 2074007:
                if (!var2.equals("COAL")) {
                    return "PAPER";
                }
                break;
            case 15786612:
                if (!var2.equals("REDSTONE")) {
                    return "PAPER";
                }
                break;
            case 62553065:
                if (!var2.equals("ARROW")) {
                    return "PAPER";
                }
                break;
            case 63467553:
                if (!var2.equals("BRICK")) {
                    return "PAPER";
                }
                break;
            case 64089825:
                if (!var2.equals("CHEST")) {
                    return "PAPER";
                }
                break;
            case 64218094:
                if (!var2.equals("CLOCK")) {
                    return "PAPER";
                }
                break;
            case 66983241:
                if (!var2.equals("FLINT")) {
                    return "PAPER";
                }
                break;
            case 75897196:
                if (!var2.equals("PAPER")) {
                    return "PAPER";
                }
                break;
            case 79226992:
                if (!var2.equals("STICK")) {
                    return "PAPER";
                }
                break;
            case 79254806:
                if (!var2.equals("SUGAR")) {
                    return "PAPER";
                }
                break;
            case 190832590:
                if (!var2.equals("GOLD_BLOCK")) {
                    return "PAPER";
                }
                break;
            case 197349512:
                if (!var2.equals("GOLD_INGOT")) {
                    return "PAPER";
                }
                break;
            case 345845640:
                if (!var2.equals("REPEATER")) {
                    return "PAPER";
                }
                break;
            case 523096779:
                if (var2.equals("WIND_CHARGE")) {
                    return "FEATHER";
                }

                return "PAPER";
            case 647953427:
                if (var2.equals("LINGERING_POTION")) {
                    return "PRISMARINE_CRYSTALS";
                }

                return "PAPER";
            case 768817161:
                if (!var2.equals("LEATHER")) {
                    return "PAPER";
                }
                break;
            case 892326516:
                if (!var2.equals("GRAY_DYE")) {
                    return "PAPER";
                }
                break;
            case 932862893:
                if (!var2.equals("PRISMARINE_SHARD")) {
                    return "PAPER";
                }
                break;
            case 974990977:
                if (!var2.equals("COPPER_INGOT")) {
                    return "PAPER";
                }
                break;
            case 1001281846:
                if (!var2.equals("SLIME_BALL")) {
                    return "PAPER";
                }
                break;
            case 1204832045:
                if (!var2.equals("IRON_NUGGET")) {
                    return "PAPER";
                }
                break;
            case 1205114450:
                if (var2.equals("FISHING_ROD")) {
                    return "STRING";
                }

                return "PAPER";
            case 1206535129:
                if (!var2.equals("GUNPOWDER")) {
                    return "PAPER";
                }
                break;
            case 1226127931:
                if (var2.equals("EXPERIENCE_BOTTLE")) {
                    return "AMETHYST_SHARD";
                }

                return "PAPER";
            case 1230633226:
                if (var2.equals("TOTEM_OF_UNDYING")) {
                    return "GOLD_INGOT";
                }

                return "PAPER";
            case 1338545582:
                if (!var2.equals("PRISMARINE_CRYSTALS")) {
                    return "PAPER";
                }
                break;
            case 1434107850:
                if (!var2.equals("NETHERITE_INGOT")) {
                    return "PAPER";
                }
                break;
            case 1520850076:
                if (!var2.equals("HONEYCOMB")) {
                    return "PAPER";
                }
                break;
            case 1668466930:
                if (!var2.equals("COMPASS")) {
                    return "PAPER";
                }
                break;
            case 1676861811:
                if (!var2.equals("RABBIT_FOOT")) {
                    return "PAPER";
                }
                break;
            case 1801966978:
                if (!var2.equals("RED_DYE")) {
                    return "PAPER";
                }
                break;
            case 1854040683:
                if (var2.equals("SPLASH_POTION")) {
                    return "PRISMARINE_CRYSTALS";
                }

                return "PAPER";
            case 1943924454:
                if (!var2.equals("LIME_DYE")) {
                    return "PAPER";
                }
                break;
            case 1968673840:
                if (var2.equals("ENCHANTED_BOOK")) {
                    return "AMETHYST_SHARD";
                }

                return "PAPER";
            case 1972469909:
                if (!var2.equals("GOLD_NUGGET")) {
                    return "PAPER";
                }
                break;
            case 1993163294:
                if (var2.equals("COBWEB")) {
                    return "STRING";
                }

                return "PAPER";
            case 2107153837:
                if (!var2.equals("FLINT_AND_STEEL")) {
                    return "PAPER";
                }
                break;
            default:
                return "PAPER";
        }

        switch (var1) {
            case "TURTLE_HELMET":
                return "PRISMARINE_SHARD";
            case "ARROW":
                return "FEATHER";
            case "FLINT_AND_STEEL":
                return "FLINT";
        }

        return var1;
    }

    public static void noGlint(Object var0) {
        if (var0 instanceof ItemMeta var1) {
            var1.setEnchantmentGlintOverride(false);
        }
    }

    public static String senseText(Player var0) {
        return "&c" + String.format(Locale.ROOT, "%.1f", var0.getHealth()) + " HP";
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void arrow(EntityShootBowEvent var1) {
        LivingEntity var3;
        if ((var3 = var1.getEntity()) instanceof Player) {
            Player var2 = (Player)var3;
            Entity var5;
            if ((var5 = var1.getProjectile()) instanceof AbstractArrow) {
                AbstractArrow var4 = (AbstractArrow)var5;
                if (var1.getBow() != null) {
                    Material var6 = var1.getBow().getType();
                    if (var6 == Material.BOW || var6 == Material.CROSSBOW) {
                        var4.getPersistentDataContainer().set(BOW_SHOT, PersistentDataType.BYTE, (byte)1);
                    }

                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void cartHit(ProjectileHitEvent var1) {
        Projectile var3;
        if ((var3 = var1.getEntity()) instanceof AbstractArrow) {
            AbstractArrow var2 = (AbstractArrow)var3;
            Entity var5;
            if ((var5 = var1.getHitEntity()) instanceof ExplosiveMinecart) {
                ExplosiveMinecart var4 = (ExplosiveMinecart)var5;
                ProjectileSource var7;
                if (!var4.isIgnited() && var2.getFireTicks() > 0 && (var7 = var2.getShooter()) instanceof Player) {
                    Player var6 = (Player)var7;
                    if (has(var6, "ballistic_demolition")
                        && var2.getPersistentDataContainer().has(BOW_SHOT, PersistentDataType.BYTE)) {
                        var4.getPersistentDataContainer()
                            .set(BALLISTIC, PersistentDataType.STRING, var6.getUniqueId().toString());
                        SeasonMechanics.tagEntity(var4, "owner", var6.getUniqueId().toString());
                        return;
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void cancelCart(ExplosionPrimeEvent var1) {
        Entity var3;
        if (var1.isCancelled() && (var3 = var1.getEntity()) instanceof ExplosiveMinecart) {
            ExplosiveMinecart var2 = (ExplosiveMinecart)var3;
            var2.getPersistentDataContainer().remove(BALLISTIC);
        }
    }

    public static double cartCap(double var0, Object var2) {
        if (var2 instanceof EntityDamageEvent var3 && isExplosion(var3)) {
            Entity var4 = var3.getDamageSource().getDirectEntity();
            if (!(var4 instanceof ExplosiveMinecart)) {
                var4 = var3.getDamageSource().getCausingEntity();
            }

            if (!(var4 instanceof ExplosiveMinecart) && var3 instanceof EntityDamageByEntityEvent var5) {
                var4 = var5.getDamager();
            }

            if (!(var4 instanceof ExplosiveMinecart)) {
                return var0;
            }

            String var6 = var4.getPersistentDataContainer().get(BALLISTIC, PersistentDataType.STRING);
            return var6 != null ? v("ballistic_demolition.cap") * 2.0 : var0;
        } else {
            return var0;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void blastlift(EntityKnockbackByEntityEvent var1) {
        LivingEntity var3;
        if ((var3 = var1.getEntity()) instanceof Player) {
            Player var2 = (Player)var3;
            if (has(var2, "rebound")
                && var1.getCause() == KnockbackCause.EXPLOSION
                && SeasonMechanics.isTnt(var1.getSourceEntity())) {
                if (SeasonMechanics.owner(var1.getSourceEntity()) instanceof Player var5
                    && var2.getUniqueId().equals(var5.getUniqueId())) {
                    Vector var6 = var2.getVelocity();
                    var1.setFinalKnockback(
                        var6.clone().add(var1.getFinalKnockback().subtract(var6).multiply(1.0 + frac("rebound.propulsion")))
                    );
                    SeasonVisuals.infusion(var2, "rebound");
                }

                return;
            }
        }
    }

    public static boolean grapple(Object var0) {
        if (instance != null && var0 instanceof PlayerFishEvent var1 && !var1.isCancelled()) {
            Player var2 = var1.getPlayer();
            if (!validAbility(var2, "grapple")
                || !var2.isSneaking()
                || var2.isDead()
                || var2.isInsideVehicle()
                || var2.isFlying()
                || var2.isGliding()
                || var1.getCaught() != null
                || var1.getHook().getHookedEntity() != null) {
                return false;
            } else if (!Set.of(State.IN_GROUND, State.REEL_IN, State.FAILED_ATTEMPT).contains(var1.getState())) {
                return false;
            } else {
                Location var3 = var2.getLocation();
                Location var4 = var1.getHook().getLocation();
                if (grappleVelocity(var2, var3, var4) != null && Season3.ready(var2, "grapple")) {
                    CombatExtensions var5 = instance;
                    Bukkit.getScheduler()
                        .runTask(
                            var5.plugin,
                            () -> {
                                if (instance == var5
                                    && !var1.isCancelled()
                                    && validAbility(var2, "grapple")
                                    && !var2.isDead()
                                    && !var2.isInsideVehicle()
                                    && !var2.isFlying()
                                    && !var2.isGliding()
                                    && var2.getWorld() == var3.getWorld()) {
                                    Location var5x = var2.getLocation();
                                    if (!(var5x.distanceSquared(var3) > 16.0)) {
                                        Vector var6 = grappleVelocity(var2, var5x, var4);
                                        if (var6 != null && Season3.proc(var2, "grapple", 10)) {
                                            var2.setVelocity(var6);
                                            GrappleMotion.grantNativeImpulseGrace(var2);
                                            var5.grappleUntil.put(var2.getUniqueId(), var5.ticks + 10);
                                        }
                                    }
                                }
                            }
                        );
                    return true;
                } else {
                    return false;
                }
            }
        } else {
            return false;
        }
    }

    static Vector grappleVelocity(Player var0, Location var1, Location var2) {
        return GrappleMotion.velocity(
            var1,
            var2,
            v("grapple.range"),
            v("grapple.speed"),
            v("grapple.base"),
            v("grapple.acceleration"),
            v("grapple.vertical"),
            v("grapple.lift"),
            var0.isOnGround()
        );
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void shieldDisableEarly(PlayerShieldDisableEvent var1) {
        ShieldPolicy.cancelNative(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void shieldDisableLate(PlayerShieldDisableEvent var1) {
        ShieldPolicy.cancelNative(var1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void shieldDisabled(PlayerShieldDisableEvent var1) {
        ShieldPolicy.recordDisable(var1);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void shieldFollowupEarly(EntityDamageByEntityEvent var1) {
        ShieldPolicy.preventFollowup(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void shieldFollowupLate(EntityDamageByEntityEvent var1) {
        ShieldPolicy.preventFollowup(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void shieldCooldown(PlayerItemGroupCooldownEvent var1) {
        ShieldPolicy.cancelCooldown(var1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void joinShield(PlayerJoinEvent var1) {
        if (!ShieldPolicy.enabled()) {
            ShieldPolicy.clearResidual(var1.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void grappleTeleport(PlayerTeleportEvent var1) {
        this.grappleUntil.remove(var1.getPlayer().getUniqueId());
    }

    public static void airControl(Object var0) {
        if (var0 instanceof Player var1
            && combat(var1)
            && !var1.isFlying()
            && !var1.isGliding()
            && !var1.isInWater()
            && !var1.isClimbing()
            && !var1.isInsideVehicle()) {
            if (instance == null || instance.grappleUntil.getOrDefault(var1.getUniqueId(), -1) <= instance.ticks) {
                Input var2 = var1.getCurrentInput();
                int var3 = (var2.isForward() ? 1 : 0) - (var2.isBackward() ? 1 : 0);
                int var4 = (var2.isLeft() ? 1 : 0) - (var2.isRight() ? 1 : 0);
                if (var3 != 0 || var4 != 0) {
                    double var5 = Math.toRadians(var1.getLocation().getYaw());
                    Vector var7 = new Vector(
                            -Math.sin(var5) * var3 + Math.cos(var5) * var4, 0.0, Math.cos(var5) * var3 + Math.sin(var5) * var4
                        )
                        .normalize();
                    AirSteering.steer(var1, var7, frac("free_spirit.control"));
                }
            }
        }
    }

    public static void webbreak(Object var0) {
        if (var0 instanceof Player var1
            && combat(var1)
            && SeasonMechanics.touchesWeb(var1)
            && Season3.proc(var1, "webbreaker", 25)) {
            BoundingBox var2 = var1.getBoundingBox().clone().expand(0.12, 0.0, 0.12);
            var2.expand(0.0, 0.0, 0.0, 0.0, v("webbreaker.clearance"), 0.0);
            World var3 = var1.getWorld();

            for (int var4 = (int)Math.floor(var2.getMinX()); var4 <= Math.floor(var2.getMaxX() - 1.0E-6); var4++) {
                for (int var5 = (int)Math.floor(var2.getMinY()); var5 <= Math.floor(var2.getMaxY() - 1.0E-6); var5++) {
                    for (int var6 = (int)Math.floor(var2.getMinZ()); var6 <= Math.floor(var2.getMaxZ() - 1.0E-6); var6++) {
                        if (var3.isChunkLoaded(var4 >> 4, var6 >> 4)
                            && var5 >= var3.getMinHeight()
                            && var5 < var3.getMaxHeight()) {
                            Block var7 = var3.getBlockAt(var4, var5, var6);
                            if (var7.getType() == Material.COBWEB) {
                                BlockBreakEvent var8 = new BlockBreakEvent(var7, var1);
                                Bukkit.getPluginManager().callEvent(var8);
                                if (!var8.isCancelled()) {
                                    var7.setType(Material.AIR, false);
                                }
                            }
                        }
                    }
                }
            }

            Bukkit.getScheduler().runTask((JavaPlugin)Season3.plugin, () -> {
                if (combat(var1) && var1.getWorld() == var3) {
                    Vector var2x = var1.getVelocity();
                    var2x.setY(Math.max(var2x.getY(), v("webbreaker.launch")));
                    var1.setVelocity(var2x);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void gustSecond(PlayerLaunchProjectileEvent var1) {
        Player var2 = var1.getPlayer();
        UUID var3 = var2.getUniqueId();
        if (var1.getItemStack().getType() == Material.WIND_CHARGE && var1.getProjectile() instanceof WindCharge) {
            Long var4 = this.gust.get(var3);
            if (var4 != null
                && var4 >= System.currentTimeMillis()
                && validAbility(var2, "gust_chain")
                && Season3.ready(var2, "gust_chain")) {
                ItemStack var5 = var1.getItemStack();
                if (var5.getAmount() > 0) {
                    if (privilegeProc(var2, "gust_chain")) {
                        this.gust.remove(var3);
                        var1.setCancelled(true);
                        var5.setAmount(var5.getAmount() - 1);
                        Vector var6 = var2.getEyeLocation().getDirection().normalize();
                        Vector var7 = var2.getVelocity().add(var6.clone().multiply(-v("gust_chain.strength")));
                        double var8 = v("gust_chain.max_speed");
                        if (var7.length() > var8) {
                            var7.normalize().multiply(var8);
                        }

                        boolean var10 = false;

                        try {
                            Location var11 = var2.getEyeLocation().add(var6.clone().multiply(0.35));
                            WindCharge var12 = var2.getWorld().spawn(var11, WindCharge.class, var1x -> {
                                var1x.setShooter(var2);
                                var1x.setVelocity(new Vector());
                            });
                            if (var12.isValid()) {
                                var12.explode();
                                var10 = true;
                            }
                        } catch (IllegalArgumentException var13) {
                        }

                        if (!var10) {
                            var2.getWorld()
                                .spawnParticle(Particle.GUST_EMITTER_SMALL, var2.getLocation().add(0.0, 0.6, 0.0), 1);
                            var2.getWorld().playSound(var2.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0F, 1.0F);
                        }

                        var2.setVelocity(var7);
                        var2.setFallDistance(0.0F);
                        SeasonMechanics.propulsion
                            .put(var3, System.currentTimeMillis() + Math.round(v("momentum.window") * 1000.0));
                        Bukkit.getScheduler().runTask(this.plugin, () -> {
                            if (combat(var2)) {
                                var2.setCooldown(Material.WIND_CHARGE, 10);
                            }
                        });
                        if (has(var2, "webbreaker") && SeasonMechanics.touchesWeb(var2)) {
                            webbreak(var2);
                        }
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void gustPrime(PlayerLaunchProjectileEvent var1) {
        Player var2 = var1.getPlayer();
        var2.getUniqueId();
        if (var1.getItemStack().getType() == Material.WIND_CHARGE
            && var1.getProjectile() instanceof WindCharge
            && var2.isSneaking()
            && validAbility(var2, "gust_chain")
            && Season3.ready(var2, "gust_chain")) {
            var1.setShouldConsume(true);
            var1.getProjectile().getPersistentDataContainer().set(GUST_PRIME, PersistentDataType.BYTE, (byte)1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void gustLaunched(ProjectileLaunchEvent var1) {
        Projectile var3;
        if ((var3 = var1.getEntity()) instanceof WindCharge) {
            WindCharge var2 = (WindCharge)var3;
            ProjectileSource var5;
            if (var2.getPersistentDataContainer().has(GUST_PRIME, PersistentDataType.BYTE)
                && (var5 = var2.getShooter()) instanceof Player) {
                Player var4 = (Player)var5;
                if (validAbility(var4, "gust_chain")) {
                    UUID var6 = var4.getUniqueId();
                    var2.getPersistentDataContainer().remove(GUST_PRIME);
                    this.gust.put(var6, System.currentTimeMillis() + Math.round(v("gust_chain.window") * 1000.0));
                    Bukkit.getScheduler().runTask(this.plugin, () -> {
                        if (validAbility(var4, "gust_chain") && this.gust.containsKey(var6)) {
                            var4.setCooldown(Material.WIND_CHARGE, 0);
                        }
                    });
                    Text.action(var4, "&bGust Chain ready — throw again!");
                    return;
                }
            }
        }
    }

    private static boolean privilegeProc(Player var0, String var1) {
        if (validAbility(var0, var1) && Season3.ready(var0, var1)) {
            Season3.state(var0).cooldowns.put(var1, System.currentTimeMillis() + Math.round(v(var1 + ".cooldown") * 1000.0));
            Season3.dirty = true;
            Season3.msg(var0, "§6" + SeasonProgress.OPTIONS.get(var1).name() + " activated");
            return true;
        } else {
            return false;
        }
    }

    private boolean canBash(Player var1) {
        return validAbility(var1, "shield_bash")
            && var1.isSneaking()
            && var1.isBlocking()
            && var1.getWorld().getPVP()
            && Season3.ready(var1, "shield_bash")
            && !var1.isInsideVehicle()
            && !var1.isFlying();
    }

    private boolean beginBash(Player var1) {
        if (this.canBash(var1) && privilegeProc(var1, "shield_bash")) {
            CombatExtensions.Dash var2 = new CombatExtensions.Dash(var1, v("shield_bash.distance"));
            this.dashes.put(var1.getUniqueId(), var2);
            var1.clearActiveItem();
            var1.getWorld().playSound(var1.getLocation(), Sound.ITEM_SHIELD_BLOCK, 0.8F, 0.75F);
            this.dashVelocity(var1, var2);
            return true;
        } else {
            return false;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void bashSwing(PlayerAnimationEvent var1) {
        if (var1.getAnimationType() == PlayerAnimationType.ARM_SWING && this.beginBash(var1.getPlayer())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void bashSwap(PlayerSwapHandItemsEvent var1) {
        if (this.beginBash(var1.getPlayer())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void bashInteract(PlayerInteractEvent var1) {
        if (var1.getHand() == EquipmentSlot.HAND && var1.getAction().isLeftClick() && this.beginBash(var1.getPlayer())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void bashMelee(EntityDamageByEntityEvent var1) {
        Entity var3;
        if ((var3 = var1.getDamager()) instanceof Player) {
            Player var2 = (Player)var3;
            if (!this.bashSource.contains(var2.getUniqueId())
                && (this.dashes.containsKey(var2.getUniqueId()) || this.beginBash(var2))) {
                var1.setCancelled(true);
            }
        }
    }

    private void dashVelocity(Player var1, CombatExtensions.Dash var2) {
        double var3 = Math.min(var2.remaining, v("shield_bash.speed"));
        Vector var5 = var2.direction.clone().multiply(var3).setY(var1.getVelocity().getY());
        var1.setVelocity(var5);
    }

    private boolean stepDash(Player var1, CombatExtensions.Dash var2) {
        if (combat(var1) && has(var1, "shield_bash") && var1.getWorld() == var2.world && !var1.isInsideVehicle()) {
            Location var3 = var1.getLocation();
            Vector var4 = var3.toVector().subtract(var2.previous.toVector());
            double var5 = var4.clone().setY(0).dot(var2.direction);
            if (var4.lengthSquared() > 25.0) {
                return false;
            }

            BoundingBox var7 = var1.getBoundingBox().clone().shift(var4.clone().multiply(-1));
            BoundingBox var8 = var7.clone().union(var1.getBoundingBox()).expand(0.18, 0.1, 0.18);

            for (Entity var9 : var1.getWorld().getNearbyEntities(var8)) {
                if (var9 instanceof Player var11 && enemy(var1, var11) && !var2.hit.contains(var11.getUniqueId())) {
                    BoundingBox var12 = var11.getBoundingBox()
                        .clone()
                        .expand(var1.getWidth() / 2.0 + 0.18, var1.getHeight() / 2.0, 0.18 + var1.getWidth() / 2.0);
                    Vector var13 = var7.getCenter();
                    if ((
                            var12.contains(var13)
                                || !(var4.lengthSquared() < 1.0E-8)
                                    && var12.rayTrace(var13, var4.clone().normalize(), var4.length()) != null
                        )
                        && var1.hasLineOfSight(var11)) {
                        var2.hit.add(var11.getUniqueId());
                        this.bashSource.add(var1.getUniqueId());

                        try {
                            var11.damage(v("shield_bash.damage") * 2.0, var1);
                        } finally {
                            this.bashSource.remove(var1.getUniqueId());
                        }
                    }
                }
            }

            var2.remaining = var2.remaining - Math.max(0.0, var5);
            var2.previous = var3;
            var2.ticks++;
            if (var2.remaining <= 0.05 || var2.ticks >= 10 || var2.ticks > 1 && var5 < 0.04) {
                Vector var17 = var1.getVelocity();
                double var18 = var17.clone().setY(0).dot(var2.direction);
                if (var18 > 0.35) {
                    var17.subtract(var2.direction.clone().multiply(var18 - 0.35));
                }

                var1.setVelocity(var17);
                return false;
            } else {
                this.dashVelocity(var1, var2);
                return true;
            }
        } else {
            return false;
        }
    }

    private void cripple(Player var1) {
        attr(var1, "MOVEMENT_SPEED", "shield_bash_speed", -frac("shield_bash.slow"), "MULTIPLY_SCALAR_1");
        attr(var1, "JUMP_STRENGTH", "shield_bash_jump", -frac("shield_bash.jump"), "MULTIPLY_SCALAR_1");
    }

    static void cleanse(Object player) {
        if (instance != null && player instanceof Player target && instance.crippled.remove(target.getUniqueId()) != null) {
            instance.uncripple(target);
        }
    }

    /** Repulse: throws visible enemies near the player away from them. */
    static void repulse(Player player) {
        if (combat(player)) {
            double radius = v("repulse.radius");
            Location center = player.getLocation();
            player.getWorld().spawnParticle(Particle.GUST_EMITTER_SMALL, center.clone().add(0.0, 0.8, 0.0), 1);
            player.getWorld().playSound(center, Sound.ENTITY_BREEZE_WIND_BURST, 1.0F, 0.9F);

            for (Player target : player.getWorld().getPlayers()) {
                if (enemy(player, target)
                    && target.getLocation().distanceSquared(center) <= radius * radius
                    && player.hasLineOfSight(target)) {
                    Vector away = target.getLocation().toVector().subtract(center.toVector()).setY(0);
                    if (away.lengthSquared() < 1.0E-6) {
                        away = center.getDirection().setY(0);
                    }

                    if (away.lengthSquared() < 1.0E-6) {
                        away = new Vector(1, 0, 0);
                    }

                    target.setVelocity(away.normalize().multiply(v("repulse.strength")).setY(0.4));
                    TalentStatus.struck(target, "REPULSED", "Thrown back by a wounded enemy");
                }
            }
        }
    }

    private void uncripple(Player var1) {
        attr(var1, "MOVEMENT_SPEED", "shield_bash_speed", 0.0, "MULTIPLY_SCALAR_1");
        attr(var1, "JUMP_STRENGTH", "shield_bash_jump", 0.0, "MULTIPLY_SCALAR_1");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void jump(PlayerJumpEvent var1) {
        if (this.crippled.getOrDefault(var1.getPlayer().getUniqueId(), 0L) > System.currentTimeMillis()
            && v("shield_bash.jump") >= 100.0) {
            var1.setCancelled(true);
        }
    }

    public static void refresh(Object var0) {
        if (var0 instanceof Player var1) {
            attr(
                var1,
                "BLOCK_INTERACTION_RANGE",
                "fieldcraft",
                v("fieldcraft.blocks") * copies(var1, "fieldcraft"),
                "ADD_NUMBER"
            );
        }
    }

    private void tick() {
        this.ticks++;
        long var1 = System.currentTimeMillis();
        this.gust.entrySet().removeIf(var2 -> var2.getValue() <= var1);
        boolean var3 = this.ticks % 20 == 0 && !ShieldPolicy.enabled();
        if (this.ticks % 20 == 0) {
            ShieldPolicy.prune();
            this.wear.entrySet().removeIf(var1x -> var1x.getValue().tick < this.ticks - 1);
            this.grappleUntil.values().removeIf(var1x -> var1x <= this.ticks);
        }

        for (Player var4 : Bukkit.getOnlinePlayers()) {
            UUID var6 = var4.getUniqueId();
            if (var3) {
                ShieldPolicy.clearResidual(var4);
            }

            if (!combat(var4)) {
                if (this.dashes.containsKey(var6)
                    || this.crippled.containsKey(var6)
                    || this.charges.containsKey(var6)
                    || this.gust.containsKey(var6)) {
                    this.clear(var4);
                }
            } else {
                Long var7 = this.crippled.get(var6);
                if (var7 != null && var7 <= var1) {
                    this.crippled.remove(var6);
                    this.uncripple(var4);
                }

                CombatExtensions.Dash var8 = this.dashes.get(var6);
                if (var8 != null && !this.stepDash(var4, var8)) {
                    this.dashes.remove(var6);
                }

                this.quickload(var4);
            }
        }
    }

    private void quickload(Player var1) {
        UUID var2 = var1.getUniqueId();
        if (!var1.hasActiveItem()) {
            this.charges.remove(var2);
        } else {
            ItemStack var3 = var1.getActiveItem();
            Material var4 = var3.getType();
            if (var4 != Material.BOW && var4 != Material.CROSSBOW) {
                this.charges.remove(var2);
            } else {
                int var5 = copies(var1, "quickload");
                if (var5 <= 0) {
                    this.charges.remove(var2);
                } else {
                    int var6 = var1.getActiveItemRemainingTime();
                    EquipmentSlot var7 = var1.getActiveItemHand();
                    if (var6 < 1) {
                        this.charges.remove(var2);
                    } else {
                        CombatExtensions.Charge var8 = this.charges.get(var2);
                        if (var8 == null || var8.type != var4 || var8.hand != var7 || var6 > var8.lastTime + 1) {
                            var8 = new CombatExtensions.Charge(var4, var7, var6);
                            this.charges.put(var2, var8);
                        }

                        double var9 = Math.min(3.0, 1.0 / Math.pow(1.0 - frac("quickload.percent"), var5) - 1.0);
                        var8.fraction += var9;
                        int var11 = Math.min(var6 - 1, (int)var8.fraction);
                        if (var11 > 0) {
                            var1.setActiveItemRemainingTime(var6 - var11);
                            var8.fraction -= var11;
                            var6 -= var11;
                        }

                        var8.lastTime = var6;
                    }
                }
            }
        }
    }

    private void clear(Player var1) {
        ShieldPolicy.clear(var1);
        UUID var2 = var1.getUniqueId();
        this.dashes.remove(var2);
        this.gust.remove(var2);
        this.charges.remove(var2);
        this.wear.remove(var2);
        this.grappleUntil.remove(var2);
        this.crippled.remove(var2);
        this.uncripple(var1);
        attr(var1, "MOVEMENT_SPEED", "land_crawl", 0.0, "MULTIPLY_SCALAR_1");
        attr(var1, "BLOCK_INTERACTION_RANGE", "fieldcraft", 0.0, "ADD_NUMBER");
    }

    @EventHandler
    public void quit(PlayerQuitEvent var1) {
        this.clear(var1.getPlayer());
    }

    @EventHandler
    public void death(PlayerDeathEvent var1) {
        this.clear(var1.getEntity());
    }

    @EventHandler
    public void world(PlayerChangedWorldEvent var1) {
        this.clear(var1.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void ricochetIgnite(PlayerInteractEvent var1) {
        RicochetIgnition.interact(var1);
    }

    private static final class Charge {
        final Material type;
        final EquipmentSlot hand;
        int lastTime;
        double fraction;

        Charge(Material var1, EquipmentSlot var2, int var3) {
            this.type = var1;
            this.hand = var2;
            this.lastTime = var3;
        }
    }

    private static final class Dash {
        final Vector direction;
        final World world;
        final Set<UUID> hit = new HashSet<>();
        Location previous;
        double remaining;
        int ticks;

        Dash(Player var1, double var2) {
            this.world = var1.getWorld();
            this.previous = var1.getLocation();
            this.direction = this.previous.getDirection().setY(0).normalize();
            this.remaining = var2;
        }
    }

    private record Wear(int tick, double multiplier) {
    }
}
