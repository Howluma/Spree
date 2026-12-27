package dev.howluma.spreecore;

import eu.zjck.cartDebuffer.util.ExplosionMath;
import java.util.Locale;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.util.Vector;

public final class CartDebufferIntegration implements Listener {
    private static final String BASE = "combat.tnt-minecart.debuffer.";
    private static final String DAMAGE = "combat.tnt-minecart.debuffer.entity-damage.";
    private static final String SETTINGS = "combat.tnt-minecart.debuffer.settings.";
    private static final String MODES = "combat.tnt-minecart.debuffer.entity-damage.modes.";
    private final SpreeCorePlugin plugin;

    private CartDebufferIntegration(SpreeCorePlugin var1) {
        this.plugin = var1;
    }

    public static void install(SpreeCorePlugin var0) {
        CartDebufferIntegration var1 = new CartDebufferIntegration(var0);
        Bukkit.getPluginManager().registerEvents(var1, var0);
        CleanCommands.cartStartup(var0);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCartDamage(EntityDamageEvent var1) {
        if (!var1.isCancelled() && isCartDamage(var1)) {
            boolean var2 = shouldDeferDefense(this.plugin, var1);
            boolean var3 = applyInternal(this.plugin, var1);
            if (var2 && this.plugin.talents() != null) {
                this.plugin.talents().damageAfterCart1867(var1);
            }

            if (var3 && !var1.isCancelled()) {
                refreshAbsorption(var1);
            }
        }
    }

    public static void apply(SpreeCorePlugin var0, EntityDamageEvent var1) {
        applyInternal(var0, var1);
    }

    public static boolean shouldDeferDefense(SpreeCorePlugin var0, EntityDamageEvent var1) {
        return var1.getEntity() instanceof Player
            && var0.getConfig().getBoolean("combat.tnt-minecart.enabled", true)
            && isCartDamage(var1);
    }

    public static boolean isCartDamage(EntityDamageEvent var0) {
        if (var0.getCause() != DamageCause.ENTITY_EXPLOSION && var0.getCause() != DamageCause.BLOCK_EXPLOSION) {
            return false;
        }

        DamageSource var1 = var0.getDamageSource();
        return var1 != null
                && (var1.getDirectEntity() instanceof ExplosiveMinecart || var1.getCausingEntity() instanceof ExplosiveMinecart)
            || var0 instanceof EntityDamageByEntityEvent var2 && var2.getDamager() instanceof ExplosiveMinecart;
    }

    private static boolean applyInternal(SpreeCorePlugin var0, EntityDamageEvent var1) {
        FileConfiguration var2 = var0.getConfig();
        if (!var1.isCancelled()
            && var2.getBoolean("combat.tnt-minecart.enabled", true)
            && Double.isFinite(var1.getDamage())
            && !(var1.getDamage() <= 0.0)) {
            Entity var3 = var1.getEntity();
            if (var3 != null
                && (var1.getCause() == DamageCause.ENTITY_EXPLOSION || var1.getCause() == DamageCause.BLOCK_EXPLOSION)) {
                DamageSource var4 = var1.getDamageSource();
                Entity var5 = var4 == null ? null : var4.getDirectEntity();
                Entity var6 = var4 == null ? null : var4.getCausingEntity();
                Entity var7 = var1 instanceof EntityDamageByEntityEvent var8 ? var8.getDamager() : null;
                Entity var9 = var5 instanceof ExplosiveMinecart
                    ? var5
                    : (var6 instanceof ExplosiveMinecart ? var6 : (var7 instanceof ExplosiveMinecart ? var7 : null));
                boolean blocked = var9 != null && fullyBlocked(var1);
                double through = blocked ? CombatExtensions.cartBreach(var1) : 1.0;
                if (var9 != null && through > 0.0) {
                    double var10 = var3 instanceof Player var12
                        ? CombatExtensions.cartCap(SpreeUi20.cartCap(var0, var12), var1)
                        : Double.POSITIVE_INFINITY;
                    boolean var13 = var2.getBoolean("combat.tnt-minecart.debuffer.entity-damage.enabled", true)
                        && (
                            !var2.getBoolean("combat.tnt-minecart.debuffer.settings.only-players", true)
                                || var3 instanceof Player
                        )
                        && !var2.getStringList("combat.tnt-minecart.debuffer.settings.disabled-worlds")
                            .contains(var3.getWorld().getName());
                    boolean var14 = false;
                    if (var13) {
                        Location var15 = var4 == null ? null : var4.getDamageLocation();
                        if (var15 == null) {
                            var15 = var9.getLocation();
                        }

                        Location var16 = var3.getLocation();
                        if (var15 != null && sameWorld(var15, var16)) {
                            String var17 = "distance-falloff";
                            double var18 = var1.getDamage();
                            double var20 = var3 instanceof Player ? var10 : Double.NaN;
                            double var22 = compute(var2, var17, var18, var16, var15, var20, var3);
                            var22 = SeasonMechanics.cartBonus(var1, var22);
                            boolean var24 = var3 instanceof Player var25
                                && var2.getBoolean("combat.tnt-minecart.debuffer.settings.shield-block.enabled", true)
                                && var25.isBlocking()
                                && facesExplosion(
                                    var25,
                                    var15,
                                    var2.getDouble("combat.tnt-minecart.debuffer.settings.shield-block.max-angle-degrees", 90.0)
                                );
                            if (blocked) {
                                var22 *= through;
                            } else if (var24) {
                                var22 *= 1.0
                                    - clamp(
                                        CartBalance1867.finiteOr(
                                            var2.getDouble(
                                                "combat.tnt-minecart.debuffer.settings.shield-block.damage-reduction", 1.0
                                            ),
                                            1.0
                                        ),
                                        0.0,
                                        1.0
                                    );
                            }

                            if (Double.isFinite(var22)) {
                                var22 = Math.max(0.0, Math.min(var10, var22));
                                applyReplacement(var1, var22);
                                var14 = true;
                            }

                            if (var2.getBoolean("combat.tnt-minecart.debuffer.settings.debug", false)) {
                                var0.getLogger()
                                    .info(
                                        String.format(
                                            Locale.ROOT,
                                            "[cart-debuffer] mode=%s victim=%s incomingRaw=%.3f budget=%.3f appliedBeforeAbsorption=%.3f final=%.3f distance=%.2f shield=%s",
                                            var17,
                                            var3.getName(),
                                            var18,
                                            var10,
                                            var22,
                                            var1.getFinalDamage(),
                                            var16.distance(var15),
                                            var24
                                        )
                                    );
                            }

                            if (var2.getBoolean("combat.tnt-minecart.debuffer.settings.notify-admins-in-chat", false)) {
                                String var26 = "§7[§bCartDebuffer§7] §f"
                                    + var3.getName()
                                    + "§7: §f"
                                    + String.format(Locale.ROOT, "%.2f", var1.getFinalDamage())
                                    + "§7 HP (§b"
                                    + var17
                                    + "§7)";

                                for (Player var27 : Bukkit.getOnlinePlayers()) {
                                    if (var27.hasPermission("cartdebuffer.admin")) {
                                        var27.sendMessage(var26);
                                    }
                                }
                            }
                        }
                    }

                    if (!var14 && blocked) {
                        var1.setDamage(DamageModifier.BLOCKING, var1.getDamage(DamageModifier.BLOCKING) * (1.0 - through));
                    }

                    if (!var14 && var3 instanceof Player && damageBeforeAbsorption(var1) > var10) {
                        double var29 = CombatMath.capRawDamage(var1.getDamage(), var10, var1x -> {
                            var1.setDamage(var1x);
                            return damageBeforeAbsorption(var1);
                        });
                        var1.setDamage(var29);
                    }

                    return var14;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static boolean fullyBlocked(EntityDamageEvent var0) {
        if (var0.isApplicable(DamageModifier.BLOCKING) && !(var0.getDamage(DamageModifier.BLOCKING) >= 0.0)) {
            double var1 = 0.0;
            DamageModifier[] var6;
            int var5 = (var6 = DamageModifier.values()).length;

            for (int var4 = 0; var4 < var5; var4++) {
                DamageModifier var3 = var6[var4];
                if (var0.isApplicable(var3)) {
                    var1 += var0.getDamage(var3);
                }

                if (var3 == DamageModifier.BLOCKING) {
                    if (var1 <= 1.0E-9) {
                        return true;
                    }

                    return false;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private static double damageBeforeAbsorption(EntityDamageEvent var0) {
        double var1 = var0.isApplicable(DamageModifier.ABSORPTION) ? var0.getDamage(DamageModifier.ABSORPTION) : 0.0;
        return Math.max(0.0, var0.getFinalDamage() - var1);
    }

    private static void refreshAbsorption(EntityDamageEvent var0) {
        Entity var2;
        if ((var2 = var0.getEntity()) instanceof LivingEntity) {
            LivingEntity var1 = (LivingEntity)var2;
            if (var0.isApplicable(DamageModifier.ABSORPTION)) {
                double var3 = Math.max(0.0, CartBalance1867.finiteOr(var1.getAbsorptionAmount(), 0.0));
                var0.setDamage(DamageModifier.ABSORPTION, -Math.min(damageBeforeAbsorption(var0), var3));
            }
        }
    }

    private static void applyReplacement(EntityDamageEvent var0, double var1) {
        Entity var6;
        double var10000;
        if ((var6 = var0.getEntity()) instanceof LivingEntity) {
            LivingEntity var5 = (LivingEntity)var6;
            var10000 = Math.max(0.0, CartBalance1867.finiteOr(var5.getAbsorptionAmount(), 0.0));
        } else {
            var10000 = 0.0;
        }

        double var3 = var10000;
        double var7 = var0.isApplicable(DamageModifier.INVULNERABILITY_REDUCTION)
            ? Math.min(var1, Math.max(0.0, -var0.getDamage(DamageModifier.INVULNERABILITY_REDUCTION)))
            : 0.0;
        DamageModifier[] var12;
        int var11 = (var12 = DamageModifier.values()).length;

        for (int var10 = 0; var10 < var11; var10++) {
            DamageModifier var9 = var12[var10];
            if (var9 != DamageModifier.BASE
                && var9 != DamageModifier.ABSORPTION
                && var9 != DamageModifier.INVULNERABILITY_REDUCTION
                && var0.isApplicable(var9)) {
                var0.setDamage(var9, 0.0);
            }
        }

        var0.setDamage(DamageModifier.BASE, var1);
        if (var0.isApplicable(DamageModifier.INVULNERABILITY_REDUCTION)) {
            var0.setDamage(DamageModifier.INVULNERABILITY_REDUCTION, -var7);
        }

        if (var0.isApplicable(DamageModifier.ABSORPTION)) {
            var0.setDamage(DamageModifier.ABSORPTION, -Math.min(Math.max(0.0, var1 - var7), var3));
        }
    }

    static double compute(FileConfiguration var0, String var1, double var2, Location var4, Location var5) {
        return compute(var0, var1, var2, var4, var5, Double.NaN, null);
    }

    static double compute(FileConfiguration var0, String var1, double var2, Location var4, Location var5, double var6, Entity victim) {
        ConfigurationSection var8 = var0.getConfigurationSection(
            "combat.tnt-minecart.debuffer.entity-damage.modes." + "distance-falloff"
        );
        double var9 = Double.isFinite(var6) ? Math.max(0.0, var6) : value(var8, "base-damage", 10.0);
        double var11 = sameWorld(var4, var5) ? var4.distance(var5) : Double.POSITIVE_INFINITY;
        double var13 = CartBalance1867.falloffFactor(
            var11,
            value(var8, "full-damage-radius", 1.1),
            value(var8, "falloff-radius", 8.0),
            var8 == null ? "quadratic" : var8.getString("falloff-curve", "quadratic")
        );
        double var15 = Math.max(0.0, value(var8, "min-damage", 0.0));
        if (var13 <= 0.0) {
            return Math.min(var9, var15);
        }

        if (victim != null && usesExposure(var8 == null ? null : var8.getString("cover-mode"))) {
            return Math.min(var9, Math.max(var15, var9 * var13 * exposure(victim, var5)));
        }

        int var17 = var8 == null ? 12 : Math.max(0, var8.getInt("max-blocks-checked", 12));
        int var18 = var17 == 0 ? 0 : ExplosionMath.countObstructingBlocks(var5, var4, var17);
        double var19 = clamp(value(var8, "damage-reduction-per-block", 0.15), 0.0, 1.0);
        return Math.min(var9, Math.max(var15, var9 * var13 * Math.max(0.0, 1.0 - var18 * var19)));
    }

    /** Cover works like a normal explosion unless the config asks for the older flat reduction per block. */
    static boolean usesExposure(String mode) {
        return !"blocks".equalsIgnoreCase(mode);
    }

    /** The share of the victim's body that the blast can reach, from 0 (fully behind blocks) to 1 (in the open). */
    private static double exposure(Entity victim, Location blast) {
        return clamp(
            ServerExplosion.getSeenPercent(new Vec3(blast.getX(), blast.getY(), blast.getZ()), ((CraftEntity)victim).getHandle()),
            0.0,
            1.0
        );
    }

    private static double value(ConfigurationSection var0, String var1, double var2) {
        return var0 == null ? var2 : CartBalance1867.finiteOr(var0.getDouble(var1, var2), var2);
    }

    private static boolean sameWorld(Location var0, Location var1) {
        return var0 != null && var1 != null && var0.getWorld() != null && var0.getWorld().equals(var1.getWorld());
    }

    private static double clamp(double var0, double var2, double var4) {
        return Math.max(var2, Math.min(var4, var0));
    }

    static boolean facesExplosion(Player var0, Location var1, double var2) {
        Location var4 = var0.getLocation();
        if (!sameWorld(var4, var1)) {
            return false;
        } else {
            Vector var5 = var1.toVector().subtract(var4.toVector()).setY(0.0);
            Vector var6 = var4.getDirection().clone().setY(0.0);
            if (!(var5.lengthSquared() < 1.0E-4) && !(var6.lengthSquared() < 1.0E-4)) {
                double var7 = clamp(var6.normalize().dot(var5.normalize()), -1.0, 1.0);
                return Math.toDegrees(Math.acos(var7)) <= CartBalance1867.finiteOr(var2, 90.0);
            } else {
                return true;
            }
        }
    }
}
