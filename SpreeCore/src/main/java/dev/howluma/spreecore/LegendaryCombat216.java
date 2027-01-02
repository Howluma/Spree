package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.PublicBukkitMethods;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LegendaryCombat216 {
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final ThreadLocal<LegendaryCombat216.Attempt> ACTIVE = new ThreadLocal<>();
    private static final ThreadLocal<Object> BLEED_CASTER = new ThreadLocal<>();
    private static final Map<UUID, LegendaryCombat216.Bleed> BLEEDS = new HashMap<>();
    private static boolean ready;
    private static boolean warned;
    private static Class<?> playerType;
    private static Class<?> livingType;
    private static Class<?> sourceType;
    private static Object sonic;
    private static Object[] modifiers;

    private static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    private static Object staticCall(Class<?> var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.staticCall(var0, var1, var2);
    }

    private static Class<?> api(String var0) throws Exception {
        return Class.forName(var0);
    }

    private static Object field(String var0, String var1) throws Exception {
        return api(var0).getField(var1).get(null);
    }

    private static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    private static double num(Object var0, String var1) throws Exception {
        return ((Number)call(var0, var1)).doubleValue();
    }

    private static void warn(Throwable var0) {
        if (!warned) {
            warned = true;
            LOG.log(Level.WARNING, "[Legendary true damage] Could not apply scoped damage", var0);
        }
    }

    private static Object proxy(Class<?> var0, InvocationHandler var1) {
        return Proxy.newProxyInstance(
            var0.getClassLoader(),
            new Class[]{var0},
            (proxy, method, args) -> {
                if (method.getDeclaringClass() != Object.class) {
                    return var1.invoke(proxy, method, args);
                }
                return switch (method.getName()) {
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "SpreeLegendaryDamage216";
                    default -> null;
                };
            }
        );
    }

    public static void install(Object var0) {
        if (!ready) {
            try {
                playerType = api("org.bukkit.entity.Player");
                livingType = api("org.bukkit.entity.LivingEntity");
                sourceType = api("org.bukkit.damage.DamageSource");
                sonic = field("org.bukkit.damage.DamageType", "SONIC_BOOM");
                Class var1 = api("org.bukkit.event.entity.EntityDamageEvent$DamageModifier");
                modifiers = var1.getEnumConstants();
                Object var2 = staticCall(api("org.bukkit.Bukkit"), "getPluginManager");
                Class var3 = api("org.bukkit.event.Listener");
                Class var4 = api("org.bukkit.plugin.EventExecutor");
                Class var5 = api("org.bukkit.event.EventPriority");
                Object var6 = proxy(var3, (var0x, var1x, var2x) -> null);
                Object var7 = proxy(var4, (var0x, var1x, var2x) -> {
                    if (var1x.getName().equals("execute")) {
                        normalize(var2x[1]);
                    }

                    return null;
                });
                api("org.bukkit.plugin.PluginManager")
                    .getMethod("registerEvent", Class.class, var3, var5, var4, api("org.bukkit.plugin.Plugin"), boolean.class)
                    .invoke(
                        var2,
                        api("org.bukkit.event.entity.EntityDamageEvent"),
                        var6,
                        var5.getField("HIGHEST").get(null),
                        var7,
                        var0,
                        false
                    );
                ready = true;
                LOG.info("[Legendary true damage] Scoped damage listener ready (2.1.16)");
            } catch (Throwable var8) {
                LOG.log(
                    Level.SEVERE,
                    "[Legendary true damage] Listener registration failed; true damage will not bypass defenses until fixed",
                    var8
                );
            }
        }
    }

    public static void clear() {
        ready = false;
        ACTIVE.remove();
        BLEED_CASTER.remove();
        BLEEDS.clear();
        warned = false;
    }

    public static boolean isInternal(Object var0) {
        LegendaryCombat216.Attempt var1 = ACTIVE.get();
        if (var1 != null && var0 != null) {
            try {
                if (!Objects.equals(var1.victim, call(var0, "getEntity"))) {
                    return false;
                }

                Object var2 = call(var0, "getDamageSource");
                return Objects.equals(sonic, call(var2, "getDamageType"))
                    && Objects.equals(var1.attacker, call(var2, "getCausingEntity"));
            } catch (Throwable var3) {
                return false;
            }
        } else {
            return false;
        }
    }

    private static void normalize(Object var0) {
        LegendaryCombat216.Attempt var1 = ACTIVE.get();
        if (var1 != null && isInternal(var0)) {
            var1.event = var0;

            label46: {
                try {
                    if (yes(call(var0, "isCancelled")) || num(var0, "getDamage") <= 0.0) {
                        break label46;
                    }

                    call(var0, "setDamage", var1.points);

                    for (Object var5 : modifiers) {
                        if (!"BASE".equals(((Enum)var5).name()) && yes(call(var0, "isApplicable", var5))) {
                            call(var0, "setDamage", var5, 0.0);
                        }
                    }
                } catch (Throwable var7) {
                    try {
                        call(var0, "setCancelled", true);
                    } catch (Throwable var6) {
                    }

                    warn(var7);
                }

                LegendaryRework242.verifyTrue(var0);
                return;
            }

            LegendaryRework242.verifyTrue(var0);
        } else {
            LegendaryRework242.verifyTrue(var0);
        }
    }

    public static boolean dealPlayer(Object var0, Object var1, double var2) {
        return playerType != null && playerType.isInstance(var1) && deal(var0, var1, var2);
    }

    public static boolean deal(Object var0, Object var1, double var2) {
        if (ready
            && ACTIVE.get() == null
            && Double.isFinite(var2)
            && !(var2 <= 0.0)
            && var0 != null
            && var1 != null
            && !var0.equals(var1)) {
            int var4 = 0;
            double var5 = 0.0;
            boolean var7 = false;

            try {
                if (!playerType.isInstance(var0) || !livingType.isInstance(var1)) {
                    return false;
                }

                if (yes(call(var0, "isOnline"))
                    && !yes(call(var0, "isDead"))
                    && !yes(call(var1, "isDead"))
                    && yes(call(var1, "isValid"))
                    && !yes(call(var1, "isInvulnerable"))) {
                    if (!Objects.equals(call(var0, "getWorld"), call(var1, "getWorld"))) {
                        return false;
                    }

                    if (playerType.isInstance(var1)) {
                        String var8 = String.valueOf(call(var1, "getGameMode"));
                        if (!yes(call(var1, "isOnline"))
                            || var8.equals("CREATIVE")
                            || var8.equals("SPECTATOR")
                            || !TundraTierBridge.canHitPlayer(var0, var1)) {
                            return false;
                        }
                    }

                    Object var30 = sourceType.getMethod("builder", api("org.bukkit.damage.DamageType")).invoke(null, sonic);
                    Class var9 = api("org.bukkit.damage.DamageSource$Builder");
                    Class var10 = api("org.bukkit.entity.Entity");
                    var30 = var9.getMethod("withCausingEntity", var10).invoke(var30, var0);
                    var30 = var9.getMethod("withDirectEntity", var10).invoke(var30, var0);
                    Object var11 = var9.getMethod("build").invoke(var30);
                    var4 = (int)num(var1, "getNoDamageTicks");
                    var5 = num(var1, "getLastDamage");
                    var7 = true;
                    call(var1, "setNoDamageTicks", 0);
                    call(var1, "setLastDamage", 0.0);
                    LegendaryCombat216.Attempt var12 = new LegendaryCombat216.Attempt(var0, var1, var2);
                    ACTIVE.set(var12);
                    api("org.bukkit.entity.Damageable").getMethod("damage", double.class, sourceType).invoke(var1, var2, var11);
                    boolean var13 = var12.event != null
                        && !yes(call(var12.event, "isCancelled"))
                        && num(var12.event, "getFinalDamage") > 0.0;
                    if (var13) {
                        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
                            LegendaryFx216.entity(var1, "true_hit");
                        }
                    }

                    return var13;
                } else {
                    return false;
                }
            } catch (Throwable var28) {
                warn(var28);
                return false;
            } finally {
                ACTIVE.remove();
                if (var7) {
                    try {
                        if (!yes(call(var1, "isDead"))) {
                            call(var1, "setLastDamage", var5);
                            call(var1, "setNoDamageTicks", var4);
                        }
                    } catch (Throwable var27) {
                        warn(var27);
                    }
                }
            }
        } else {
            return false;
        }
    }

    public static void startBleed(Object var0, Object var1, Object var2, int var3, int var4, Object var5, Object var6) {
        if (var5 != null && var1 != null && acceptBleedEvent(var6)) {
            Object var7 = BLEED_CASTER.get();
            BLEED_CASTER.set(var5);

            try {
                try (OwnParticles.Scope own = OwnParticles.by(var5)) {
                    LegendaryCopperBridge.replaceWither(var0, var1, var2);
                }
            } finally {
                if (var7 == null) {
                    BLEED_CASTER.remove();
                } else {
                    BLEED_CASTER.set(var7);
                }
            }
        }
    }

    public static void markBleed(UUID var0, long var1) {
        Object var3 = BLEED_CASTER.get();
        if (var3 != null) {
            try {
                long var4 = System.currentTimeMillis();
                BLEEDS.entrySet().removeIf(var2 -> var2.getValue().expires < var4);
                BLEEDS.put(var0, new LegendaryCombat216.Bleed(var1, (UUID)call(var3, "getUniqueId"), var4 + 300000L));
            } catch (Throwable var6) {
                warn(var6);
            }
        }
    }

    public static void bleedTick(UUID var0, long var1, Object var3, double var4, boolean var6) {
        try (OwnParticles.Scope own = OwnParticles.by(BLEEDS.get(var0) instanceof LegendaryCombat216.Bleed bleed ? bleed.caster : null)) {
            LegendaryCombat216.Bleed var7 = BLEEDS.get(var0);
            if (var7 != null && var7.epoch == var1) {
                try {
                    Object var8 = staticCall(api("org.bukkit.Bukkit"), "getPlayer", var7.caster);
                    if (deal(var8, var3, var4 * 2.0)) {
                        BloodButcherFeedback.bleedPulse(var3);
                    }
                } catch (Throwable var12) {
                    warn(var12);
                } finally {
                    if (var6) {
                        BLEEDS.remove(var0, var7);
                    }
                }
            }
        }
    }

    public static boolean acceptBleedEvent(Object var0) {
        try {
            return !yes(call(var0, "isCancelled")) && num(var0, "getFinalDamage") > 0.0;
        } catch (Throwable var2) {
            return false;
        }
    }

    private static final class Attempt {
        final Object attacker;
        final Object victim;
        final double points;
        Object event;

        Attempt(Object var1, Object var2, double var3) {
            this.attacker = var1;
            this.victim = var2;
            this.points = var3;
        }
    }

    private record Bleed(long epoch, UUID caster, long expires) {
    }
}
