package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.PublicBukkitMethods;
import dev.howluma.spreecore.rules.CarryPolicy;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

public final class Season3 {
    static Object plugin;
    static SeasonProgress.Store store;
    static final Map<UUID, Season3.Menu> menus = new HashMap<>();
    static final Set<UUID> packLoaded = new HashSet<>();
    static final Set<String> warned = new HashSet<>();
    static final Set<UUID> legacyGlowCleared = new HashSet<>();
    static final Map<UUID, Long> speedUntil = new HashMap<>();
    static final Map<UUID, Long> ironUntil = new HashMap<>();
    static final Map<UUID, Long> tenacityUntil = new HashMap<>();
    static final Map<UUID, Long> riposteUntil = new HashMap<>();
    static final Map<UUID, Long> failsafeUntil = new HashMap<>();
    static final Map<String, Season3.Combo> combos = new HashMap<>();
    static final Map<UUID, Long> secondUntil = new HashMap<>();
    static final Map<UUID, Double> secondExtra = new HashMap<>();
    static long lastSave;
    static boolean installed;
    static volatile boolean dirty;
    static final String B = "org.bukkit.";

    static Object call(Object var0, String var1, Object... var2) {
        if (var0 == null) {
            return null;
        }

        try {
            return PublicBukkitMethods.call(var0, var1, var2);
        } catch (Exception var4) {
            throw new IllegalStateException(var1 + " on " + var0.getClass().getName(), var4);
        }
    }

    static Object maybe(Object var0, String var1, Object... var2) {
        try {
            return call(var0, var1, var2);
        } catch (RuntimeException | LinkageError var4) {
            return null;
        }
    }

    static Class<?> type(String var0) {
        try {
            return MethodCache.type(var0);
        } catch (ClassNotFoundException var2) {
            throw new IllegalStateException(var0, var2);
        }
    }

    static Object stat(String var0, String var1, Object... var2) {
        try {
            return PublicBukkitMethods.staticCall(type(var0), var1, var2);
        } catch (Exception var4) {
            throw new IllegalStateException(var0 + "." + var1, var4);
        }
    }

    static Object field(Object var0, String var1) {
        try {
            Field var2 = MethodCache.field(var0.getClass(), var1);
            return var2.get(var0);
        } catch (Exception var3) {
            throw new IllegalStateException(var1, var3);
        }
    }

    static void put(Object var0, String var1, Object var2) {
        try {
            MethodCache.field(var0.getClass(), var1).set(var0, var2);
        } catch (Exception var4) {
            throw new IllegalStateException(var1, var4);
        }
    }

    static Object constant(String var0, String var1) {
        try {
            return MethodCache.field(type(var0), var1).get(null);
        } catch (Exception var3) {
            throw new IllegalStateException(var0 + "." + var1, var3);
        }
    }

    static Object newObj(String var0, Class<?>[] var1, Object... var2) {
        try {
            return type(var0).getConstructor(var1).newInstance(var2);
        } catch (Exception var4) {
            throw new IllegalStateException(var0, var4);
        }
    }

    static boolean player(Object var0) {
        return var0 != null && type("org.bukkit.entity.Player").isInstance(var0);
    }

    static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    static double num(Object var0) {
        return var0 instanceof Number var1 ? var1.doubleValue() : 0.0;
    }

    static int integer(Object var0) {
        return (int)num(var0);
    }

    static String str(Object var0) {
        return String.valueOf(var0);
    }

    static UUID uuid(Object var0) {
        return (UUID)call(var0, "getUniqueId");
    }

    static Object data() {
        return call(plugin, "data");
    }

    static Object profile(Object var0) {
        return call(data(), "get", uuid(var0));
    }

    static Object streaks() {
        return call(plugin, "streaks");
    }

    static int levelOf(Object var0) {
        return SeasonProgress.level(integer(field(profile(var0), "streak")));
    }

    static SeasonProgress.State state(Object var0) {
        return store.state(uuid(var0));
    }

    static SeasonProgress.State profileState(Object var0) {
        return store.state((UUID)field(var0, "id"));
    }

    static void msg(Object var0, String var1) {
        call(var0, "sendMessage", "§9§lSPREE §8| §f" + var1);
    }

    static void warn(String var0, Throwable var1) {
        if (warned.add(var0)) {
            ((Logger)call(plugin, "getLogger")).warning("[Season3] " + var0 + ": " + var1);
        }
    }

    static void guard(String var0, Runnable var1) {
        try {
            var1.run();
        } catch (RuntimeException | LinkageError var3) {
            warn(var0, var3);
        }
    }

    static void save() {
        dirty = false;
        lastSave = System.currentTimeMillis();
        store.save(reason -> {
            dirty = true;
            saveFailed("season progression", reason);
        });
    }

    /** Safe to call from the file writer's thread. */
    static void saveFailed(String what, Exception reason) {
        Logger log = plugin instanceof JavaPlugin owner ? owner.getLogger() : Logger.getLogger("SpreeCore");
        log.log(Level.SEVERE, "Cannot save " + what + ". The old file is unchanged and SpreeCore will try again.", reason);
    }

    static void saveNow(Object var0) {
        save();
        call(data(), "dirty");
        call(data(), "save");
    }

    static void next(Runnable var0) {
        later(var0, 1L);
    }

    static void later(Runnable var0, long var1) {
        call(stat("org.bukkit.Bukkit", "getScheduler"), "runTaskLater", plugin, var0, var1);
    }

    static Object config() {
        return call(plugin, "getConfig");
    }

    static void cfg(String var0, Object var1) {
        call(config(), "set", var0, var1);
    }

    public static void boot(Object var0) {
        plugin = var0;

        try {
            Path var1 = ((File)call(var0, "getDataFolder")).toPath();
            store = new SeasonProgress.Store(var1.resolve("season3-progression.properties"));
            SeasonProgress.loadSettings(var1.resolve("season3-upgrades.properties"));
        } catch (IOException | RuntimeException var2) {
            throw new IllegalStateException("Cannot load season-three progression; refusing to replace it", var2);
        }
    }

    public static void configure() {
        if (plugin != null) {
            cfg("general.max-spree", 15);
            cfg("general.announce-joining-streak", 100);
            cfg("internal.disabled-glow-level", 999);
            cfg("spree.base-health-hearts", 10);
            cfg("spree.health-per-level-hearts", 0);
            cfg("spree.base-attack-damage", 2.0);
            cfg("spree.kill-rewards.base-reward", 1);
            cfg("spree.kill-rewards.extra-per-tier", 0);
            cfg("spree.revenge.enabled", false);
            cfg("combat.mace.bonus-damage-per-victim-streak", 0);
            cfg("combat.mace.player-damage-multiplier", 1.0);
            cfg("combat.mace.short-smash-bonus-fraction", 0.0);
            cfg("combat.mace.short-smash-boost-cap-hearts", 8.0);
            cfg("combat.tnt.burst-limit.enabled", false);
            cfg("combat.tnt.bonus-damage-per-victim-streak", 0.0);
            cfg("combat.tnt.extra-edge-falloff", 0.0);
            cfg("combat.tnt-minecart.base-cap-hearts", 6.0);
            cfg("combat.tnt-minecart.bonus-hearts-per-two-victim-spree", 0.0);
            cfg("item-rules.limits.WIND_CHARGE", null);
            cfg("item-rules.limits.TOTEM_OF_UNDYING", 1);
            cfg("item-rules.limits.COBWEB", 64);
            cfg("item-rules.limits.TNT", 128);
            cfg("item-rules.limits.TIPPED_ARROW", 16);
            cfg("item-rules.limits.EXPERIENCE_BOTTLE", 64);
            cfg("item-rules.limits.ENCHANTED_GOLDEN_APPLE", 4);
            cfg("talents.battle-sense.duration-seconds", 8);
            cfg("talents.windrunner.velocity-multiplier", 1.25);
            cfg("talents.escape-artist.phase-ticks", 80);
            cfg("talents.escape-artist.cooldown-seconds", 40);
            cfg("perks.capacity.per-copy", 2);
            Season77.migrateBalance();
            SeasonTalentBalance.load();
            Season77.trimCopies();
        }
    }

    public static void install(Object var0) {
        if (!installed) {
            installed = true;
            plugin = var0;
            configure();
            reg("inventory.InventoryClickEvent", "LOWEST", false, Season3::click);
            reg("player.PlayerResourcePackStatusEvent", "MONITOR", false, var0x -> {
                UUID var1 = uuid(call(var0x, "getPlayer"));
                String var2x = str(call(var0x, "getStatus"));
                if (var2x.equals("SUCCESSFULLY_LOADED")) {
                    packLoaded.add(var1);
                } else if (Set.of("DECLINED", "FAILED_DOWNLOAD", "FAILED_RELOAD", "DISCARDED").contains(var2x)) {
                    packLoaded.remove(var1);
                }
            });
            reg("inventory.InventoryDragEvent", "LOWEST", false, var0x -> {
                Object var1 = call(var0x, "getWhoClicked");
                if (menuMatches(var1, call(var0x, "getView"))) {
                    call(var0x, "setCancelled", true);
                }
            });
            reg("inventory.InventoryCloseEvent", "MONITOR", false, var0x -> {
                Object var1 = call(var0x, "getPlayer");
                Season3.Menu var2x = menus.get(uuid(var1));
                if (var2x != null && Objects.equals(var2x.inventory, call(var0x, "getInventory"))) {
                    menus.remove(uuid(var1));
                }
            });
            reg("player.PlayerQuitEvent", "MONITOR", false, var0x -> {
                Object var1 = call(var0x, "getPlayer");
                UUID var2x = uuid(var1);
                menus.remove(var2x);
                packLoaded.remove(var2x);
                speedUntil.remove(var2x);
                ironUntil.remove(var2x);
                tenacityUntil.remove(var2x);
                riposteUntil.remove(var2x);
                failsafeUntil.remove(var2x);
                secondUntil.remove(var2x);
                secondExtra.remove(var2x);
            });
            reg("entity.EntityDamageByEntityEvent", "HIGH", true, Season3::offense);
            reg("entity.EntityDamageEvent", "HIGHEST", true, Season3::defense);
            reg("entity.EntityDamageByEntityEvent", "MONITOR", true, Season3::blocked);
            reg("entity.EntityRegainHealthEvent", "HIGHEST", true, Season3::heal);
            reg("player.PlayerItemConsumeEvent", "MONITOR", true, Season3::consume);
            reg("entity.ProjectileLaunchEvent", "MONITOR", true, Season3::launch);
            reg("entity.PotionSplashEvent", "HIGH", true, Season3::splash);
            reg("player.PlayerItemDamageEvent", "HIGH", true, Season3::itemDamage);
            reg("entity.EntityResurrectEvent", "HIGHEST", false, Season3::resurrect);
            reg("player.PlayerRiptideEvent", "HIGHEST", true, Season3::riptide);
            reg("player.PlayerInteractEvent", "HIGH", false, Season3::interact);
            reg("entity.EntityShootBowEvent", "HIGH", true, Season3::bow);
            reg("entity.EntityPotionEffectEvent", "HIGH", true, Season3::potionChange);
            reg("io.papermc.paper.event.player.PlayerShieldDisableEvent", "HIGH", true, Season3::shieldDisable);
            reg("player.PlayerFishEvent", "HIGH", true, Season3::fish);
            SeasonMechanics.install();
            MannequinRewards.install();

            for (Object var2 : online()) {
                guard("initial refresh", () -> refresh(var2));
            }

            ((Logger)call(plugin, "getLogger"))
                .info(
                    "Season 3 integrated progression: "
                        + SeasonProgress.OPTIONS.size()
                        + " catalog entries; "
                        + SeasonProgress.OPTIONS.values().stream().filter(SeasonProgress.Option::ready).count()
                        + " enabled in development build."
                );
        }
    }

    static void reg(String var0, String var1, boolean var2, Consumer<Object> var3) {
        String var4 = !var0.startsWith("io.") && !var0.startsWith("com.") ? "org.bukkit.event." + var0 : var0;
        guard(
            "register " + var4,
            () -> {
                Class var4x = type("org.bukkit.event.Listener");
                Class var5 = type("org.bukkit.plugin.EventExecutor");
                Object var6 = Proxy.newProxyInstance(
                    Season3.class.getClassLoader(),
                    new Class[]{var4x},
                    (var0xx, var1xx, var2xx) -> objectMethod(var0xx, var1xx, var2xx)
                );
                Object var7 = Proxy.newProxyInstance(
                    Season3.class.getClassLoader(), new Class[]{var5}, (var2xx, var3xx, var4xx) -> {
                        if (var3xx.getName().equals("execute")) {
                            if (type(var4).isInstance(var4xx[1])) {
                                guard(var4, () -> var3.accept(var4xx[1]));
                            }

                            return null;
                        } else {
                            return objectMethod(var2xx, var3xx, var4xx);
                        }
                    }
                );
                call(
                    stat("org.bukkit.Bukkit", "getPluginManager"),
                    "registerEvent",
                    type(var4),
                    var6,
                    constant("org.bukkit.event.EventPriority", var1),
                    var7,
                    plugin,
                    var2
                );
            }
        );
    }

    static Object objectMethod(Object object, Method method, Object[] objectArray) {
        return switch (method.getName()) {
            case "hashCode" -> System.identityHashCode(object);
            case "equals" -> object == objectArray[0];
            case "toString" -> "SpreeCore3Listener";
            default -> null;
        };
    }

    static Collection<?> online() {
        return (Collection<?>)stat("org.bukkit.Bukkit", "getOnlinePlayers");
    }

    public static void shutdown() {
        if (installed) {
            SeasonMechanics.shutdown();
        }

        if (store != null) {
            for (Object var1 : online()) {
                guard("clear modifiers", () -> clear(var1));
            }

            if (dirty) {
                save();
            }
        }

        menus.clear();
        installed = false;
        SeasonTalentBalance.clearSpeed();
    }

    public static void heartbeat() {
        if (installed) {
            long var0 = System.currentTimeMillis();
            if (dirty && var0 - lastSave >= 5000L) {
                guard("save", Season3::save);
            }

            if (combos.size() > 2000) {
                combos.entrySet().removeIf(var2 -> var0 - var2.getValue().time > 30000L);
            }

            for (Object var3 : online()) {
                if (!yes(call(var3, "isDead"))) {
                    guard("heartbeat modifiers", () -> refresh(var3));
                }
            }
        }
    }

    public static void clampProfile(Object var0) {
        int var1 = integer(field(var0, "streak"));
        if (var1 != SeasonProgress.level(var1)) {
            put(var0, "streak", SeasonProgress.level(var1));
            if (plugin != null && maybe(plugin, "data") != null) {
                call(data(), "dirty");
            }
        }
    }

    public static int stacks(Object var0, Object var1) {
        return store == null
            ? 0
            : profileState(var0).stacks(SeasonProgress.level(integer(field(var0, "streak"))), str(field(var1, "id")));
    }

    static int copies(Object var0, String var1) {
        return state(var0).stacks(levelOf(var0), var1);
    }

    static double perCopy(String var0) {
        return AbilityBalance.perCopy(var0);
    }

    public static double perkBonus(Object var0, Object var1) {
        if (store == null) {
            return 0.0;
        }

        String var2 = str(field(var1, "id"));
        int var3 = copies(var0, var2);
        double var4 = perCopy(var2);

        return switch (var2) {
            case "fortitude", "endurance", "preservation" -> 1.0 - Math.pow(1.0 - var4, var3);
            default -> var3 * var4;
        };
    }

    static boolean has(Object var0, String var1) {
        if (store == null || !player(var0)) {
            return false;
        }

        SeasonProgress.State state = state(var0);
        return state.saved(var1) && state.active(levelOf(var0)).contains(var1);
    }

    public static boolean active(Object var0, Object var1, String var2) {
        if (store == null) {
            return false;
        }

        return switch (str(var1)) {
            case "PRIVILEGE", "PRIVILEGES" -> privilege(var0, var2);
            case "INFUSION", "INFUSIONS" -> infusion(var0, var2);
            case "TALENT", "TALENTS" -> legacyTalent(var0, var2);
            default -> false;
        };
    }

    public static boolean privilege(Object var0, String var1) {
        return has(var0, var1.equals("last_stand") ? "undying" : var1);
    }

    public static boolean canUseTnt(Object var0) {
        return player(var0)
            && (
                privilege(var0, "tnt_user")
                    || "CREATIVE".equals(str(maybe(var0, "getGameMode")))
                    || yes(maybe(var0, "hasPermission", "spree.rules.bypass"))
            );
    }

    static String tntDenial(Object var0) {
        if (SeasonProgress.DISABLED.contains("tnt_user")) {
            return "TNT User is disabled in server settings.";
        }

        SeasonProgress.State var1 = state(var0);

        for (Entry var3 : var1.majors.entrySet()) {
            if (((String)var3.getValue()).equals("tnt_user") && (Integer)var3.getKey() > levelOf(var0)) {
                return "TNT User is saved but inactive. Regain Spree " + var3.getKey() + " to use TNT.";
            }
        }

        return "Unlock TNT User in /spree to use TNT.";
    }

    public static void clearLegacyGlow(Object var0) {
        if (player(var0) && !legacyGlowCleared.contains(uuid(var0))) {
            call(var0, "setGlowing", false);
            legacyGlowCleared.add(uuid(var0));
        }
    }

    public static boolean infusion(Object var0, String var1) {
        return has(var0, switch (var1) {
            case "speed", "hero" -> "__removed__";
            case "haste" -> "invigorated";
            case "luck" -> "fortunate";
            case "weaving" -> "weaver";
            default -> var1;
        });
    }

    public static boolean legacyTalent(Object var0, String var1) {
        return has(var0, switch (var1) {
            case "mace_mastery" -> "rapid_impact";
            case "battle_sense" -> "sixth_sense";
            case "blacksmith" -> "shulker_crafter";
            case "trailblazer" -> "__removed__";
            case "windrunner", "escape_artist", "flame_rod" -> var1;
            default -> "__removed__";
        });
    }

    public static void notifyGain(Object var0, int var1, int var2) {
        if (store != null && player(var0)) {
            if (var2 > var1 && state(var0).pending(SeasonProgress.level(var2)) > 0) {
                msg(var0, "§eUpgrade available. Open /spree to choose.");
            }
        }
    }

    public static int legendaryLevel(Object var0, Object var1) {
        int var2 = SeasonProgress.level(integer(call(var0, "streak", var1)));
        return var2 >= 15 ? 7 : (var2 >= 10 ? 5 : (var2 >= 5 ? 3 : 0));
    }

    public static String display(int var0) {
        return "§b" + SeasonProgress.level(var0);
    }

    public static int reward(Object var0, int var1) {
        return 1;
    }

    public static int carryLimit(Object var0, Object var1) {
        return AbilityBalance.carryLimit(var0, var1);
    }

    public static Object policy(Object var0, Object var1) {
        if (store != null && player(var1)) {
            HashMap var2 = new HashMap((Map)call(var0, "limits"));
            var2.remove(constant("org.bukkit.Material", "WIND_CHARGE"));

            for (String var4 : List.of("TNT", "COBWEB", "EXPERIENCE_BOTTLE", "TOTEM_OF_UNDYING", "ENCHANTED_GOLDEN_APPLE", "TIPPED_ARROW")) {
                Object var5 = constant("org.bukkit.Material", var4);
                var2.put(var5, carryLimit(var1, var5));
            }

            return newObj(
                "dev.howluma.spreecore.rules.CarryPolicy",
                new Class[]{Map.class, boolean.class},
                var2,
                yes(call(config(), "getBoolean", "item-rules.count-contained-items", true))
            );
        } else {
            return var0;
        }
    }

    public static boolean ownsCarry(Object var0) {
        return Set.of("TNT", "COBWEB", "EXPERIENCE_BOTTLE", "TOTEM_OF_UNDYING", "ENCHANTED_GOLDEN_APPLE", "WIND_CHARGE", "TIPPED_ARROW")
            .contains(str(var0));
    }

    /** The longest an enchanted golden apple's effects last for this player. */
    static int appleSeconds(Object player) {
        return has(player, "ambrosia")
            ? SeasonTalentBalance.i("ambrosia.duration", 1.0, 0.0)
            : SeasonTalentBalance.i("forbidden_fruit.duration", 1.0, 0.0);
    }

    public static int threshold(int var0) {
        return var0 <= 0 ? 0 : (var0 <= 3 ? 5 : (var0 <= 5 ? 10 : 15));
    }

    public static int legacyLevel(int var0) {
        return var0 >= 15 ? 7 : (var0 >= 10 ? 5 : (var0 >= 5 ? 3 : 0));
    }

    public static boolean profileTotem(Object var0) {
        return store != null
            && profileState(var0).active(SeasonProgress.level(integer(field(var0, "streak")))).contains("undying");
    }

    public static boolean allowDrop(Object var0, int var1) {
        return var1 > 0;
    }

    public static void ordinaryPower(Object var0) {
        if (!CombatExtensions.bashAttack(var0)) {
            Object var1 = call(var0, "getDamager");
            if (player(var1)
                && !SeasonMechanics.indirect.containsKey(uuid(var1))
                && ordinary(var1, held(var1))
                && Set.of("ENTITY_ATTACK", "ENTITY_SWEEP_ATTACK").contains(str(call(var0, "getCause")))) {
                String var2 = material(held(var1));
                mult(var0, 1.0 + SeasonTalentBalance.d("power.percent", 0.01, 0.0) * copies(var1, "power"));
            }
        }
    }

    public static int loss(int var0) {
        return SeasonProgress.level(var0) / 2;
    }

    public static int craftNext(int var0, int var1) {
        return var0 >= 15 ? var0 : Math.min(15, Math.max(0, var0) + 1);
    }

    public static double baseHP(int var0, double var1, double var3) {
        return 2.0 * var1;
    }

    public static void refresh(Object var0) {
        if (store != null && player(var0) && !yes(call(var0, "isDead"))) {
            Object var1 = profile(var0);
            clampProfile(var1);
            SeasonProgress.State var2 = state(var0);
            if (var2.resetPending == 0) {
                var2.resetPending = -1;
                call(streaks(), "adminOverrideStreak", uuid(var0), 0);
                call(data(), "dirty");
                call(data(), "save");
                var2.resetPending = -1;
                save();
            }

            long var3 = System.currentTimeMillis();
            int var5 = levelOf(var0);
            attr(
                var0,
                "MAX_HEALTH",
                "vitality",
                var2.stacks(var5, "vitality") * SeasonTalentBalance.d("vitality.hearts", 2.0, 0.0),
                "ADD_NUMBER"
            );
            // Featherweight, Springstep and Silkstride are gone. Zero removes the modifiers they left on players.
            attr(var0, "MOVEMENT_SPEED", "silkstride", 0.0, "MULTIPLY_SCALAR_1");
            attr(
                var0,
                "GRAVITY",
                "gravity",
                0.0,
                "MULTIPLY_SCALAR_1"
            );
            attr(
                var0,
                "JUMP_STRENGTH",
                "jump",
                0.0,
                "MULTIPLY_SCALAR_1"
            );
            attr(
                var0,
                "SNEAKING_SPEED",
                "sneak",
                SeasonTalentBalance.d("swiftness.percent", 0.01, 0.0) * var2.stacks(var5, "swiftness"),
                "MULTIPLY_SCALAR_1"
            );
            double var6 = (has(var0, "fleetfoot") ? 0.0 : 0.0)
                + (
                    (has(var0, "repulse") || has(var0, "pursuit")) && speedUntil.getOrDefault(uuid(var0), 0L) > var3
                        ? SeasonTalentBalance.speedBonus(var0)
                        : 0.0
                );
            attr(var0, "MOVEMENT_SPEED", "speed", var6, "ADD_SCALAR");
            attr(
                var0,
                "STEP_HEIGHT",
                "step",
                has(var0, "free_spirit") ? SeasonTalentBalance.d("free_spirit.step", 1.0, 0.0) : 0.0,
                "ADD_NUMBER"
            );
            if (has(var0, "phoenix")) {
                Object var8 = potionType("FIRE_RESISTANCE");
                Object var9 = call(var0, "getPotionEffect", var8);
                if (var9 == null || integer(call(var9, "getAmplifier")) == 0 && integer(call(var9, "getDuration")) < 40) {
                    addPotion(var0, "FIRE_RESISTANCE", 80, AbilityBalance.phoenixLevel());
                }
            }

            if (secondUntil.getOrDefault(uuid(var0), Long.MAX_VALUE) <= var3) {
                double var12 = secondExtra.getOrDefault(uuid(var0), 0.0);
                double var10 = num(call(var0, "getAbsorptionAmount"));
                call(var0, "setAbsorptionAmount", Math.max(0.0, var10 - var12));
                secondUntil.remove(uuid(var0));
                secondExtra.remove(uuid(var0));
            }

            double var13 = attribute(var0, "MAX_HEALTH");
            if (var13 > 0.0 && num(call(var0, "getHealth")) > var13) {
                call(var0, "setHealth", var13);
            }

            Season11Fix.scale(var0);
            Season12Fleetfoot.refresh(var0);
            Season27Netherite.safeSync(var0);
            CombatExtensions.refresh(var0);
            CapacitySync.refreshChanged(var0);
            AftershockMace.sync(var0);
        }
    }

    static void attr(Object var0, String var1, String var2, double var3, String var5) {
        guard(
            "attribute " + var1,
            () -> {
                Object var6 = call(var0, "getAttribute", constant("org.bukkit.attribute.Attribute", var1));
                if (var6 != null) {
                    String var7 = "spreecore:season3_" + var2;
                    Object var8 = null;

                    for (Object var10 : (Collection)call(var6, "getModifiers")) {
                        if (var7.equals(str(call(var10, "getKey")))) {
                            var8 = var10;
                            break;
                        }
                    }

                    if (var8 == null || !(Math.abs(num(call(var8, "getAmount")) - var3) < 1.0E-9)) {
                        if (var8 != null) {
                            call(var6, "removeModifier", var8);
                        }

                        if (Math.abs(var3) > 1.0E-9) {
                            Object var11 = newObj(
                                "org.bukkit.NamespacedKey",
                                new Class[]{String.class, String.class},
                                "spreecore",
                                "season3_" + var2
                            );
                            Object var12 = newObj(
                                "org.bukkit.attribute.AttributeModifier",
                                new Class[]{
                                    type("org.bukkit.NamespacedKey"),
                                    double.class,
                                    type("org.bukkit.attribute.AttributeModifier$Operation")
                                },
                                var11,
                                var3,
                                constant("org.bukkit.attribute.AttributeModifier$Operation", var5)
                            );
                            call(var6, "addTransientModifier", var12);
                        }
                    }
                }
            }
        );
    }

    static double attribute(Object var0, String var1) {
        Object var2 = maybe(var0, "getAttribute", constant("org.bukkit.attribute.Attribute", var1));
        return num(maybe(var2, "getValue"));
    }

    static void clear(Object var0) {
        Season27Netherite.clear(var0);
        Season14Absorption.clear(var0);
        attr(var0, "MAX_HEALTH", "vitality", 0.0, "ADD_NUMBER");
        attr(var0, "GRAVITY", "gravity", 0.0, "MULTIPLY_SCALAR_1");
        attr(var0, "JUMP_STRENGTH", "jump", 0.0, "MULTIPLY_SCALAR_1");
        attr(var0, "SNEAKING_SPEED", "sneak", 0.0, "MULTIPLY_SCALAR_1");
        attr(var0, "MOVEMENT_SPEED", "speed", 0.0, "ADD_SCALAR");
        attr(var0, "STEP_HEIGHT", "step", 0.0, "ADD_NUMBER");
        Season11Fix.clearScale(var0);
    }

    static Object potionType(String var0) {
        return constant("org.bukkit.potion.PotionEffectType", var0);
    }

    static void addPotion(Object var0, String var1, int var2, int var3) {
        Object var4 = newObj(
            "org.bukkit.potion.PotionEffect",
            new Class[]{
                type("org.bukkit.potion.PotionEffectType"), int.class, int.class, boolean.class, boolean.class, boolean.class
            },
            potionType(var1),
            var2,
            var3,
            false,
            true,
            true
        );
        call(var0, "addPotionEffect", var4);
    }

    static boolean goodEffect(Object var0) {
        Object var1 = call(var0, "getType");
        Object var2 = maybe(var1, "getCategory");
        if (var2 != null) {
            return str(var2).equals("BENEFICIAL");
        }

        String var3 = str(call(var1, "getKey"));
        return Set.of(
                "minecraft:speed",
                "minecraft:strength",
                "minecraft:regeneration",
                "minecraft:resistance",
                "minecraft:absorption",
                "minecraft:fire_resistance",
                "minecraft:haste",
                "minecraft:jump_boost",
                "minecraft:water_breathing",
                "minecraft:night_vision",
                "minecraft:invisibility",
                "minecraft:luck",
                "minecraft:slow_falling",
                "minecraft:health_boost"
            )
            .contains(var3);
    }

    /** What the Recovery perk leaves of this player's Talent cooldowns. */
    static double recovery(Object player) {
        return Math.pow(SeasonTalentBalance.d("recovery.percent", -0.01, 1.0), copies(player, "recovery"));
    }

    static boolean proc(Object var0, String var1, int var2) {
        if (!has(var0, var1)) {
            return false;
        }

        SeasonProgress.State var3 = state(var0);
        long var4 = System.currentTimeMillis();
        if (var3.cooldowns.getOrDefault(var1, 0L) > var4) {
            return false;
        }

        long var6 = Math.round(
            SeasonProgress.COOLDOWNS.getOrDefault(var1, var2) * 1000 * recovery(var0)
        );
        var3.cooldowns.put(var1, var4 + var6);
        dirty = true;
        msg(
            var0,
            "§6" + SeasonProgress.OPTIONS.get(var1).name() + " activated §8| §7"
                + TalentFeedback.format(TalentFeedback.secondsLeft(var6, 0L)) + " cooldown"
        );
        SeasonVisuals.talent(var0, var1);
        return true;
    }

    static boolean ready(Object var0, String var1) {
        return has(var0, var1) && state(var0).cooldowns.getOrDefault(var1, 0L) <= System.currentTimeMillis();
    }

    static int combo(Object var0, Object var1, String var2, int var3) {
        long var4 = System.currentTimeMillis();
        String var6 = uuid(var0) + ":" + var2;
        Season3.Combo var7 = combos.computeIfAbsent(var6, var0x -> new Season3.Combo());
        UUID var8 = uuid(var1);
        if (var4 - var7.time > var3 || !var8.equals(var7.target)) {
            var7.count = 0;
        }

        var7.time = var4;
        var7.target = var8;
        return ++var7.count;
    }

    static void resetCombo(Object var0, String var1) {
        combos.remove(uuid(var0) + ":" + var1);
    }

    static Object held(Object var0) {
        return call(call(var0, "getInventory"), "getItemInMainHand");
    }

    static String material(Object var0) {
        return var0 == null ? "AIR" : str(call(var0, "getType"));
    }

    static boolean melee(String var0) {
        return var0.endsWith("_SWORD")
            || var0.endsWith("_AXE")
            || var0.endsWith("_PICKAXE")
            || var0.endsWith("_SHOVEL")
            || var0.endsWith("_HOE")
            || var0.equals("AIR");
    }

    static boolean ordinary(Object var0, Object var1) {
        Object var2 = maybe(call(plugin, "legendaries"), "type", var1);
        return var2 == null && melee(material(var1));
    }

    static boolean charged(Object var0) {
        return num(maybe(var0, "getAttackCooldown")) >= 0.9;
    }

    /** What healing is multiplied by for this player: 1 plus the bonus of every Restoration copy. */
    static double healingFactor(Object player) {
        return 1.0 + SeasonTalentBalance.d("restoration.percent", 0.01, 0.0) * copies(player, "restoration");
    }

    /** Heals directly, without a healing event, so Restoration and Overflow are applied here. */
    static void restoreHealth(Object var0, double var1) {
        if (!yes(call(var0, "isDead"))) {
            var1 *= healingFactor(var0);
            double health = num(call(var0, "getHealth")) + var1;
            double maximum = attribute(var0, "MAX_HEALTH");
            call(var0, "setHealth", Math.min(maximum, health));
            Season14Absorption.overflow(var0, health - maximum);
        }
    }

    static double raw(Object var0) {
        return num(call(var0, "getDamage"));
    }

    static double fin(Object var0) {
        return num(call(var0, "getFinalDamage"));
    }

    static void mult(Object var0, double var1) {
        call(var0, "setDamage", Math.max(0.0, raw(var0) * var1));
    }

    static double beforeAbs(Object var0) {
        Object var1 = constant("org.bukkit.event.entity.EntityDamageEvent$DamageModifier", "ABSORPTION");
        Object var2 = maybe(var0, "isApplicable", var1);
        return fin(var0) - (yes(var2) ? num(maybe(var0, "getDamage", var1)) : 0.0);
    }

    static void cap(Object var0, double var1) {
        double var3 = beforeAbs(var0);
        if (!(var3 <= var1 + 1.0E-4)) {
            double var5 = 0.0;
            double var7 = raw(var0);

            for (int var9 = 0; var9 < 18; var9++) {
                double var10 = (var5 + var7) * 0.5;
                call(var0, "setDamage", var10);
                if (beforeAbs(var0) > var1) {
                    var7 = var10;
                } else {
                    var5 = var10;
                }
            }

            call(var0, "setDamage", var5);
        }
    }

    /** Counts one hit for Bloodlust and heals the attacker when the combo is complete. */
    static void bloodlust(Object attacker, Object victim) {
        if (ready(attacker, "bloodlust")
            && combo(attacker, victim, "bloodlust", SeasonTalentBalance.i("bloodlust.window", 1000.0, 0.0))
                >= SeasonTalentBalance.i("bloodlust.hits", 1.0, 0.0)
            && proc(attacker, "bloodlust", 16)) {
            restoreHealth(attacker, SeasonTalentBalance.d("bloodlust.heal", 2.0, 0.0));
            resetCombo(attacker, "bloodlust");
        }
    }

    static void offense(Object var0) {
        if (!CombatExtensions.bashAttack(var0)) {
            Object var1 = call(var0, "getDamager");
            Object var2 = call(var0, "getEntity");
            if (player(var1) && player(var2) && !SeasonMechanics.indirect.containsKey(uuid(var1)) && !(beforeAbs(var0) <= 0.0)) {
                Object var3 = held(var1);
                String var4 = material(var3);
                boolean var5 = ordinary(var1, var3);
                if (var5) {
                    if (ready(var1, "riposte")
                        && riposteUntil.getOrDefault(uuid(var1), 0L) > System.currentTimeMillis()
                        && proc(var1, "riposte", 12)) {
                        mult(var0, SeasonTalentBalance.d("riposte.damage", 0.01, 1.0));
                        riposteUntil.remove(uuid(var1));
                    }

                    double var6 = num(call(var2, "getHealth"));
                    double var8 = attribute(var2, "MAX_HEALTH");
                    if (has(var1, "executioner") && var6 < var8 * SeasonTalentBalance.d("executioner.threshold", 0.01, 0.0)) {
                        mult(var0, SeasonTalentBalance.d("executioner.percent", 0.01, 1.0));
                    }

                    if (ready(var1, "combo_breaker")
                        && combo(var1, var2, "combo_breaker", SeasonTalentBalance.i("combo_breaker.window", 1000.0, 0.0))
                            >= SeasonTalentBalance.i("combo_breaker.hits", 1.0, 0.0)
                        && proc(var1, "combo_breaker", 16)) {
                        mult(var0, SeasonTalentBalance.d("combo_breaker.damage", 0.01, 1.0));
                        resetCombo(var1, "combo_breaker");
                    }

                    if (charged(var1)) {
                        bloodlust(var1, var2);

                        if (ready(var1, "siphon")
                            && combo(var1, var2, "siphon", SeasonTalentBalance.i("siphon.window", 1000.0, 0.0))
                                >= SeasonTalentBalance.i("siphon.hits", 1.0, 0.0)) {
                            double var10 = num(call(var2, "getSaturation"));
                            double var12 = num(call(var1, "getSaturation"));
                            double var14 = num(call(var1, "getFoodLevel")) - var12;
                            float var16 = (float)Math.max(
                                0.0, Math.min(SeasonTalentBalance.d("siphon.amount", 1.0, 0.0), Math.min(var10, var14))
                            );
                            // With nothing to steal yet, stay charged for a later hit instead of wasting the cooldown.
                            if (var16 > 0.0F && proc(var1, "siphon", 20)) {
                                call(var2, "setSaturation", (float)var10 - var16);
                                call(var1, "setSaturation", (float)var12 + var16);
                                TalentStatus.struck(var2, "SIPHONED", "Some of your saturation was stolen");
                                TalentStatus.gained(
                                    var1, "siphon", "Siphoned " + SeasonTalentBalance.fmt(Math.round(var16 * 10.0) / 10.0) + " saturation"
                                );
                                resetCombo(var1, "siphon");
                            }
                        }

                        if (var4.endsWith("_AXE")
                            && num(call(var1, "getFallDistance")) > 0.0
                            && !yes(call(var1, "isOnGround"))
                            && proc(var1, "concussive_blow", 20)) {
                            addPotion(
                                var2,
                                "SLOWNESS",
                                SeasonTalentBalance.i("concussive_blow.duration", 20.0, 0.0),
                                SeasonTalentBalance.i("concussive_blow.slowness", 1.0, -1.0)
                            );
                            addPotion(
                                var2,
                                "WEAKNESS",
                                SeasonTalentBalance.i("concussive_blow.duration", 20.0, 0.0),
                                SeasonTalentBalance.i("concussive_blow.weakness", 1.0, -1.0)
                            );
                            TalentStatus.concussed(var2, SeasonTalentBalance.i("concussive_blow.duration", 20.0, 0.0));
                        }

                        if (ready(var1, "rearm")
                            && integer(call(var1, "getCooldown", constant("org.bukkit.Material", "SHIELD"))) > 0
                            && proc(var1, "rearm", 22)) {
                            call(var1, "setCooldown", constant("org.bukkit.Material", "SHIELD"), 0);
                        }
                    }

                    resetCombo(var2, "combo_breaker");
                }
            }
        }
    }

    static Object source(Object var0) {
        if (player(var0)) {
            return var0;
        }

        Object var1 = maybe(var0, "getSource");
        if (player(var1)) {
            return var1;
        }

        var1 = maybe(var0, "getShooter");
        return player(var1) ? var1 : null;
    }

    static void defense(Object var0) {
        Object var1 = call(var0, "getEntity");
        if (player(var1) && !(beforeAbs(var0) <= 0.0)) {
            String var2 = str(call(var0, "getCause"));
            if (has(var1, "__retired_resolve")) {
                double var3 = num(call(var1, "getHealth"));
                double var5 = attribute(var1, "MAX_HEALTH");
                mult(var0, 1.0 - 0.15 * Math.max(0.0, Math.min(1.0, (var5 - var3) / Math.max(1.0, var5 - 4.0))));
            }

            if (has(var1, "iron_will") && ironUntil.getOrDefault(uuid(var1), 0L) > System.currentTimeMillis()) {
                mult(var0, SeasonTalentBalance.d("iron_will.reduction", -0.01, 1.0));
            } else if (has(var1, "tenacity") && tenacityUntil.getOrDefault(uuid(var1), 0L) > System.currentTimeMillis()) {
                mult(var0, SeasonTalentBalance.d("tenacity.reduction", -0.01, 1.0));
            }

            Object var8 = maybe(var0, "getDamager");
            if (var8 != null) {
                String var4 = str(maybe(var8, "getType"));
                Object var10 = source(var8);
                if ((var4.equals("TNT") || var4.equals("PRIMED_TNT")) && player(var10) && !has(var10, "unrestrained")) {
                    cap(var0, SeasonTalentBalance.d("tnt_user.cap", 2.0, 0.0));
                }

                if (player(var8)
                    && material(held(var8)).equals("MACE")
                    && maybe(call(plugin, "legendaries"), "type", held(var8)) == null) {
                    if (has(var8, "heavy_impact")) {
                        mult(var0, SeasonTalentBalance.d("heavy_impact.percent", 0.01, 0.0));
                    } else {
                        cap(var0, SeasonTalentBalance.d("mace_wielder.cap", 2.0, 0.0));
                    }

                    if (has(var8, "aftershock")) {
                        cap(var0, SeasonTalentBalance.d("aftershock.cap", 2.0, 0.0));
                    }
                }
            }

        }
    }

    /** Runs after every cap and reduction, so these Talents see the damage the hit would really deal. */
    static void survive(EntityDamageEvent var0) {
        Object var1 = var0.getEntity();
        if (player(var1) && !var0.isCancelled() && !(beforeAbs(var0) <= 0.0)) {
            double var9 = num(call(var1, "getHealth"));
            if (ready(var1, "iron_will")
                && ironUntil.getOrDefault(uuid(var1), 0L) <= System.currentTimeMillis()
                && fin(var0) >= SeasonTalentBalance.d("iron_will.threshold", 2.0, 0.0)) {
                CombatExtensions.scaleFinal(var0, SeasonTalentBalance.d("iron_will.reduction", -0.01, 1.0));
                if (fin(var0) < var9 && proc(var1, "iron_will", 35)) {
                    ironUntil.put(
                        uuid(var1), System.currentTimeMillis() + SeasonTalentBalance.j("iron_will.duration", 1000.0, 0.0)
                    );
                }
            }

            double var6 = var9 - fin(var0);
            if (var6 > 0.0) {
                if (var9 >= SeasonTalentBalance.d("second_wind.threshold", 2.0, 0.0)
                    && var6 < SeasonTalentBalance.d("second_wind.threshold", 2.0, 0.0)
                    && proc(var1, "second_wind", 60)) {
                    next(() -> Season14Absorption.secondWind(var1));
                }

                if (var9 >= SeasonTalentBalance.d("repulse.threshold", 2.0, 0.0)
                    && var6 < SeasonTalentBalance.d("repulse.threshold", 2.0, 0.0)
                    && proc(var1, "repulse", 35)) {
                    SeasonTalentBalance.speedPut(
                        speedUntil,
                        uuid(var1),
                        System.currentTimeMillis() + SeasonTalentBalance.j("repulse.duration", 1000.0, 0.0),
                        "repulse"
                    );
                    next(() -> {
                        refresh(var1);
                        CombatExtensions.repulse((Player)var1);
                    });
                }
            }
        }
    }

    static void heal(Object var0) {
        Season14Absorption.heal(var0);
    }

    static void consume(Object var0) {
        Object var1 = call(var0, "getPlayer");
        String var2 = material(call(var0, "getItem"));
        if (var2.equals("GOLDEN_APPLE") || var2.equals("ENCHANTED_GOLDEN_APPLE")) {
            if (has(var1, "golden_aegis")) {
                double share = GoldenAppleWeakness.share(var1, call(var0, "getItem"), "absorption");
                next(() -> Season14Absorption.apple(var2, var1, share));
            }

            if (proc(var1, "cleanse", 30)) {
                next(() -> {
                    for (Object var2x : new ArrayList((Collection)call(var1, "getActivePotionEffects"))) {
                        if (!goodEffect(var2x)) {
                            call(var1, "removePotionEffect", call(var2x, "getType"));
                        }
                    }

                    SeasonMechanics.cleanse(var1);
                });
            }
        }
    }

    static void launch(Object var0) {
        Object var1 = call(var0, "getEntity");
        if (!str(maybe(var1, "getType")).equals("FISHING_BOBBER") && !str(maybe(var1, "getType")).equals("FISHING_HOOK")) {
            Object var2 = maybe(var1, "getShooter");
            if (player(var2)) {
                int var3 = copies(var2, "velocity");
                if (var3 > 0) {
                    Object var4 = call(var1, "getVelocity");
                    call(
                        var1,
                        "setVelocity",
                        call(var4, "multiply", 1.0 + SeasonTalentBalance.d("velocity.percent", 0.01, 0.0) * var3)
                    );
                }
            }
        }
    }

    static void splash(Object var0) {
        Object var1 = call(var0, "getPotion");
        Collection var2 = (Collection)call(var1, "getEffects");
        boolean var3 = var2.size() > 0 && var2.stream().allMatch(Season3::goodEffect);
        if (var3) {
            for (Object var5 : (Collection)call(var0, "getAffectedEntities")) {
                if (player(var5) && has(var5, "catalyst")) {
                    call(var0, "setIntensity", var5, SeasonTalentBalance.d("catalyst.percent", 0.01, 0.0));
                }
            }
        }
    }

    public static void eligibleKill(Object var0) {
        if (player(var0) && proc(var0, "armorer", 35)) {
            Object var1 = call(var0, "getInventory");
            Object[] var2 = (Object[])call(var1, "getArmorContents");

            for (Object var6 : var2) {
                if (var6 != null) {
                    Object var7 = call(var6, "getItemMeta");
                    if (var7 != null) {
                        int var8 = integer(maybe(var7, "getDamage"));
                        int var9 = integer(call(call(var6, "getType"), "getMaxDurability"));
                        if (var9 > 0 && var8 > 0) {
                            call(
                                var7,
                                "setDamage",
                                Math.max(0, var8 - (int)Math.ceil(var9 * SeasonTalentBalance.d("armorer.repair", 0.01, 0.0)))
                            );
                            call(var6, "setItemMeta", var7);
                        }
                    }
                }
            }

            call(var1, "setArmorContents", (Object)var2);
        }
    }

    static boolean tool(String var0) {
        return var0.endsWith("_SWORD")
            || var0.endsWith("_AXE")
            || var0.endsWith("_PICKAXE")
            || var0.endsWith("_SHOVEL")
            || var0.endsWith("_HOE")
            || var0.endsWith("_SPEAR")
            || Set.of("MACE", "TRIDENT", "SHEARS", "FLINT_AND_STEEL", "FISHING_ROD", "SHIELD", "BOW", "CROSSBOW", "BRUSH")
                .contains(var0);
    }

    static void itemDamage(Object var0) {
        Object var1 = call(var0, "getPlayer");
        if (has(var1, "eternal_arsenal") && tool(material(call(var0, "getItem")))) {
            call(var0, "setCancelled", true);
        }
    }

    static void resurrect(Object var0) {
        Object var1 = call(var0, "getEntity");
        if (player(var1)) {
            if (!has(var1, "undying")) {
                call(var0, "setCancelled", true);
            } else {
                if (yes(call(var0, "isCancelled")) && has(var1, "deaths_defiance") && maybe(var0, "getHand") == null) {
                    Object var2 = call(var1, "getInventory");
                    Object[] var3 = (Object[])call(var2, "getStorageContents");

                    for (int var4 = 0; var4 < var3.length; var4++) {
                        Object var5 = var3[var4];
                        if (material(var5).equals("TOTEM_OF_UNDYING")) {
                            int var6 = integer(call(var5, "getAmount"));
                            if (var6 == 1) {
                                call(var2, "setItem", var4, null);
                            } else {
                                call(var5, "setAmount", var6 - 1);
                                call(var2, "setItem", var4, var5);
                            }

                            call(var0, "setCancelled", false);
                            break;
                        }
                    }
                }

                if (!yes(call(var0, "isCancelled")) && has(var1, "resurrection")) {
                    ArrayList var7 = new ArrayList();

                    for (Object var9 : (Collection)call(var1, "getActivePotionEffects")) {
                        if (goodEffect(var9)) {
                            var7.add(var9);
                        }
                    }

                    next(() -> {
                        if (!yes(call(var1, "isDead"))) {
                            call(var1, "setHealth", AbilityBalance.resurrectionHealth(attribute(var1, "MAX_HEALTH")));

                            for (Object var3x : AbilityBalance.retainedEffects(var7)) {
                                call(var1, "addPotionEffect", var3x);
                            }
                        }
                    });
                }
            }
        }
    }

    static boolean enchant(Object var0, String var1) {
        if (var0 == null) {
            return false;
        }

        if (maybe(var0, "getEnchantments") instanceof Map var3) {
            for (Object var5 : var3.keySet()) {
                if (str(maybe(var5, "getKey")).equals("minecraft:" + var1)) {
                    return true;
                }
            }
        }

        return false;
    }

    static void riptide(Object var0) {
        Object var1 = call(var0, "getPlayer");
        if (!yes(maybe(var0, "isCancelled"))) {
            if (has(var1, "tidewalker") && state(var1).cooldowns.getOrDefault("riptide", 0L) <= System.currentTimeMillis()) {
                state(var1)
                    .cooldowns
                    .put("riptide", System.currentTimeMillis() + SeasonTalentBalance.j("tidewalker.cooldown", 1000.0, 0.0));
                dirty = true;
                call(
                    var1,
                    "setCooldown",
                    constant("org.bukkit.Material", "TRIDENT"),
                    SeasonTalentBalance.i("tidewalker.cooldown", 20.0, 0.0)
                );
            } else {
                maybe(var0, "setCancelled", true);
            }
        }
    }

    static void interact(Object var0) {
        Object var1 = call(var0, "getPlayer");
        if (str(call(var0, "getAction")).startsWith("RIGHT_CLICK")) {
            Object var2 = call(var0, "getItem");
            String var3 = material(var2);
            if (var3.equals("TRIDENT")
                && enchant(var2, "riptide")
                && (!has(var1, "tidewalker") || state(var1).cooldowns.getOrDefault("riptide", 0L) > System.currentTimeMillis())
                )
             {
                call(var0, "setCancelled", true);
                msg(var1, "Riptide requires Tidewalker and a ready cooldown.");
            }
        }
    }

    static void bow(Object var0) {
        Object var1 = call(var0, "getEntity");
        Object var2 = maybe(var0, "getConsumable");
        if (player(var1) && material(var2).equals("TIPPED_ARROW") && !has(var1, "toxicologist")) {
            call(var0, "setCancelled", true);
            msg(var1, "Tipped arrows require Toxicologist.");
        }
    }

    static void potionChange(Object var0) {
        Season14Absorption.effectChange(var0);
    }

    /** How long this player's shield stays disabled after Guard Recovery, in ticks. */
    static int shieldStun(Object player, int ticks) {
        return shortened(ticks, copies(player, "guard_recovery"));
    }

    static int shortened(int ticks, int copies) {
        return Math.max(1, ticks - (int)Math.round(AbilityBalance.perCopy("guard_recovery") * 20.0 * copies));
    }

    /** How long a shield stays disabled, with the attacker's Sunder and the victim's Guard Recovery. */
    static int disableTicks(Object victim, Object attacker, int ticks) {
        boolean sunder = player(attacker) && has(attacker, "sunder");
        return shieldStun(victim, ticks + (sunder ? SeasonTalentBalance.i("sunder.duration", 20.0, 0.0) : 0));
    }

    /** Starts Tenacity and Pursuit. Called for every shield disable: axes, Breakthrough, Breach Charge and Cart Breach. */
    static void shieldDisabled(Object victim, Object attacker) {
        if (proc(victim, "tenacity", 25)) {
            tenacityUntil.put(uuid(victim), System.currentTimeMillis() + SeasonTalentBalance.j("tenacity.duration", 1000.0, 0.0));
        }

        if (player(attacker) && proc(attacker, "pursuit", 16)) {
            SeasonTalentBalance.speedPut(
                speedUntil, uuid(attacker), System.currentTimeMillis() + SeasonTalentBalance.j("pursuit.duration", 1000.0, 0.0), "pursuit"
            );
            next(() -> refresh(attacker));
        }
    }

    static void shieldDisable(Object var0) {
        if (ShieldPolicy.enabled()) {
            Object var1 = call(var0, "getPlayer");
            if (player(var1)) {
                int var2 = integer(maybe(var0, "getCooldown"));
                if (var2 > 0) {
                    Object var3 = maybe(var0, "getDamager");
                    call(var0, "setCooldown", disableTicks(var1, var3, var2));
                    shieldDisabled(var1, var3);
                }
            }
        }
    }

    static void blocked(Object var0) {
        if (!CombatExtensions.bashAttack(var0)) {
            Object var1 = call(var0, "getEntity");
            Object var2 = call(var0, "getDamager");
            if (player(var1) && player(var2) && ordinary(var2, held(var2))) {
                Object var3 = constant("org.bukkit.event.entity.EntityDamageEvent$DamageModifier", "BLOCKING");
                if (yes(maybe(var0, "isApplicable", var3)) && num(maybe(var0, "getDamage", var3)) < 0.0) {
                    if (has(var1, "riposte")) {
                        riposteUntil.put(
                            uuid(var1), System.currentTimeMillis() + SeasonTalentBalance.j("riposte.window", 1000.0, 0.0)
                        );
                    }

                    if (material(held(var2)).endsWith("_SWORD")
                        && ShieldPolicy.ready(var2, "breakthrough")
                        && combo(var2, var1, "breakthrough", SeasonTalentBalance.i("breakthrough.window", 1000.0, 0.0))
                            >= SeasonTalentBalance.i("breakthrough.hits", 1.0, 0.0)
                        && ShieldPolicy.proc(var2, "breakthrough", 20)) {
                        int var4 = disableTicks(var1, var2, SeasonTalentBalance.i("breakthrough.stun", 20.0, 0.0));
                        call(var1, "setCooldown", constant("org.bukkit.Material", "SHIELD"), var4);
                        // A cooldown alone does not lower a shield that is already up.
                        next(() -> call(var1, "clearActiveItem"));
                        shieldDisabled(var1, var2);
                        TalentStatus.shieldDown(var1, "Breakthrough");
                        resetCombo(var2, "breakthrough");
                    }
                } else {
                    resetCombo(var2, "breakthrough");
                }
            }
        }
    }

    static void fish(Object var0) {
        Object var1 = call(var0, "getPlayer");
        String var2 = str(call(var0, "getState"));
        Object var3 = call(var0, "getHook");
        if (var2.equals("FISHING")) {
            int var4 = copies(var1, "velocity");
            if (var4 > 0) {
                Object var5 = call(var3, "getVelocity");
                call(
                    var3,
                    "setVelocity",
                    call(var5, "multiply", 1.0 + SeasonTalentBalance.d("velocity.percent", 0.01, 0.0) * var4)
                );
            }
        }
    }

    static Object icon(String var0, String var1, String var2, List<String> var3, int var4) {
        Object var5;
        try {
            var5 = constant("org.bukkit.Material", SeasonUI.fallbackMaterial(var0, var2));
        } catch (RuntimeException var8) {
            var5 = constant("org.bukkit.Material", "PAPER");
        }

        Object var6 = newObj(
            "org.bukkit.inventory.ItemStack",
            new Class[]{type("org.bukkit.Material"), int.class},
            var5,
            Math.max(1, Math.min(64, var4))
        );
        Object var7 = call(var6, "getItemMeta");
        SeasonUI.decorate(var7, var1, var3);
        guard(
            "custom menu models",
            () -> {
                Object var2x = newObj(
                    "org.bukkit.NamespacedKey", new Class[]{String.class, String.class}, "howluma", "season3/" + var0
                );
                call(var7, "setItemModel", var2x);
            }
        );
        call(var6, "setItemMeta", var7);
        return var6;
    }

    static String color(String var0) {
        return switch (var0) {
            case "P" -> "§b";
            case "I" -> "§d";
            case "T" -> "§6";
            default -> "§a";
        };
    }

    static String kindName(String var0) {
        return switch (var0) {
            case "P" -> "Perk";
            case "I" -> "Infusion";
            case "T" -> "Talent";
            default -> "Privilege";
        };
    }

    static Object option(String var0, String var1, int var2) {
        return option(var0, var1, var2, "");
    }

    static Object option(String var0, String var1, int var2, String cooldownLine) {
        SeasonProgress.Option var3 = SeasonProgress.OPTIONS.get(var0);
        if (var3 == null) {
            return icon("profile", "§7No selection", "PAPER", List.of(var1), 1);
        }

        String var4 = SeasonUI.modelVariant(var0, var1);
        ArrayList var5 = new ArrayList();
        var5.add(color(var3.kind()) + kindName(var3.kind()) + (!var3.prerequisite().isEmpty() ? " Upgrade" : ""));
        var5.add("");
        var5.addAll(SeasonUI.effectLines(var3));
        if (!var3.prerequisite().isEmpty()) {
            var5.add("§7Requires: §f" + SeasonProgress.OPTIONS.get(var3.prerequisite()).name());
        }

        if (!var1.isEmpty()) {
            var5.add("");
            var5.add((var4.endsWith("_inactive") ? "§7" : (var4.endsWith("_selected") ? "§a" : "§e")) + var1);
        }

        if (!cooldownLine.isEmpty()) {
            var5.add(cooldownLine);
        }

        return icon(
            var4,
            (var4.endsWith("_inactive") ? "§7" : color(var3.kind())) + "§l" + var3.name() + (var2 > 1 ? " §r§7x" + var2 : ""),
            var3.material(),
            var5,
            Math.max(1, var2)
        );
    }

    static List<String> wrap(String var0, int var1) {
        ArrayList var2 = new ArrayList();
        StringBuilder var3 = new StringBuilder();

        for (String var7 : var0.split(" ")) {
            if (var3.length() + var7.length() > var1 && var3.length() > 0) {
                var2.add("§f" + var3);
                var3.setLength(0);
            }

            if (var3.length() > 0) {
                var3.append(' ');
            }

            var3.append(var7);
        }

        if (var3.length() > 0) {
            var2.add("§f" + var3);
        }

        return var2;
    }

    static int menuSize(int var0) {
        return var0 <= 18 ? 27 : 54;
    }

    static int pageCapacity(int var0) {
        return var0 - 9;
    }

    static Season3.Menu menu(Object var0, String var1, int var2) {
        return menu(var0, var1, var2, "");
    }

    static Season3.Menu menu(Object var0, String var1, int var2, String var3) {
        return menu(var0, var1, var2, var3, List.of());
    }

    static Season3.Menu menu(Object var0, String var1, int var2, String var3, List<String> var4) {
        boolean var5 = SeasonUI.packed(var0);
        boolean var6 = var5 && yes(call(config(), "getBoolean", "season3.custom-menu-backgrounds", true));
        String var7 = SeasonUI.title((var6 ? SeasonUI.choiceLabels(var4) : "") + var1, var2, var3, var6);
        Object var8 = stat("org.bukkit.Bukkit", "createInventory", null, var2, var7);
        return new Season3.Menu(var8, new HashMap<>(), var5);
    }

    static void slot(Season3.Menu var0, int var1, Object var2, Runnable var3) {
        if (!var0.packed && var2 != null) {
            Object var4 = call(var2, "getItemMeta");
            if (var4 != null) {
                maybe(var4, "setItemModel", (Object) null);
                call(var2, "setItemMeta", var4);
            }
        }

        call(var0.inventory, "setItem", var1, var2);
        if (var3 != null) {
            var0.actions.put(var1, var3);
        }
    }

    static void btn(Season3.Menu var0, int var1, String var2, String var3, String var4, List<String> var5, Runnable var6) {
        slot(var0, var1, icon(var2, var3.startsWith("§") ? var3 : "§f" + var3, var4, var5, 1), var6);
    }

    static void show(Object var0, Season3.Menu var1) {
        call(var0, "openInventory", var1.inventory);
        menus.put(uuid(var0), var1);
    }

    static void back(Object var0, Season3.Menu var1, int var2) {
        btn(var1, var2, "back", "§7Back", "ARROW", List.of(), () -> open(var0));
    }

    static boolean menuMatches(Object var0, Object var1) {
        if (!player(var0)) {
            return false;
        }

        Season3.Menu var2 = menus.get(uuid(var0));
        return var2 != null && Objects.equals(var2.inventory, call(var1, "getTopInventory"));
    }

    static void click(Object var0) {
        if (!PracticeBuilds.blockOldClick(var0)) {
            Object var1 = call(var0, "getWhoClicked");
            if (menuMatches(var1, call(var0, "getView"))) {
                call(var0, "setCancelled", true);
                if (Set.of("LEFT", "RIGHT").contains(str(call(var0, "getClick")))) {
                    Season3.Menu var2 = menus.get(uuid(var1));
                    Runnable var3 = var2.actions.get(integer(call(var0, "getRawSlot")));
                    if (var3 != null) {
                        next(() -> {
                            if (menus.get(uuid(var1)) == var2 && yes(call(var1, "isOnline"))) {
                                MenuFeedback.click(var1);
                                guard("menu click", var3);
                            }
                        });
                    }
                }
            }
        }
    }

    public static void open(Object var0) {
        if (!PracticeBuilds.redirect(var0)) {
            SeasonProgress.State var1 = state(var0);
            int var2 = levelOf(var0);
            int var3 = var1.pending(var2);
            boolean var4 = !var1.reforge.isEmpty() && var1.reforge.first() <= var2;
            boolean var5 = var4 || var3 > 0 && var1.reforge.isEmpty();
            if (var2 == 15 && var1.complete(15) && var1.reforge.isEmpty()) {
                boolean var9 = true;
            } else {
                boolean var10000 = false;
            }

            boolean var6 = false;
            Season3.Menu var7 = menu(
                var0, "SPREE  " + var2 + " / 15", 27, var5 ? "main_claim" : (var6 ? "main_rebirth" : "main")
            );
            String var10002 = "§7Rebirth: §f" + var1.rebirth;
            String var10003 = "§7Inherited: §f" + var1.inherited.size();
            String.valueOf(var2 == 15 ? "Maximum" : (var2 / 3 + 1) * 3);
            ArrayList var8 = new ArrayList<>(
                Season24.lore4(
                    var10002, var10003, "§7Next major: §f" + Season25.nextMajorLabel(var2, var1), "§7Pending: §f" + var3
                )
            );
            if (CleanCommands.frozen()) {
                var8.add("§bSpree frozen: " + str(call(call(plugin, "events"), "freezeRemainingText")));
            }

            if (!var1.reforge.isEmpty() && !var4) {
                var8.add("§eFate reforge resumes at Spree " + var1.reforge.first());
            }

            btn(
                var7,
                4,
                "profile",
                "§b§lSpree " + var2 + " / 15",
                "NETHER_STAR",
                var8,
                SpreeAchievements.profileButton(var0, var8)
            );
            btn(
                var7,
                !var5 && !var6 ? 13 : 11,
                "build",
                "§b§lYour Build",
                "BOOK",
                List.of("§7View upgrades and swap saved ones"),
                () -> build(var0, 0)
            );
            if (var5) {
                btn(
                    var7,
                    15,
                    "claim",
                    "§e§l" + (var4 ? "Continue Reforge" : "Claim Upgrades"),
                    "CHEST",
                    var4 || !SeasonLaunch.majorLocked(0) || var1.majors.containsKey(0)
                        ? List.of("§7" + (var4 ? var1.reforge.size() : var3) + " remaining")
                        : wrap(SeasonLaunch.majorLockedText(), 34),
                    () -> claim(var0)
                );
            }

            if (var6) {
                btn(
                    var7,
                    15,
                    "rebirth",
                    "§d§lRebirth",
                    "ECHO_SHARD",
                    List.of("§7Keep two newly earned major upgrades", "§7Return to 0 Spree"),
                    () -> rebirth(var0, new LinkedHashSet<>())
                );
            }

            show(var0, var7);
        }
    }

    static List<String> buildOrder(SeasonProgress.State var0) {
        ArrayList var1 = new ArrayList();

        for (String var3 : List.of("P", "I", "T", "V")) {
            for (SeasonProgress.Option var5 : SeasonProgress.OPTIONS.values()) {
                if (var5.kind().equals(var3)
                    && (var3.equals("P") ? var0.perks.containsValue(var5.id()) : var0.owned().contains(var5.id()))) {
                    var1.add(var5.id());
                }
            }
        }

        return var1;
    }

    static List<List<String>> buildRows(SeasonProgress.State var0) {
        ArrayList var1 = new ArrayList();
        List var2 = buildOrder(var0);

        for (String var4 : List.of("P", "I", "T", "V")) {
            List var5 = var2.stream().filter(var1x -> SeasonProgress.OPTIONS.get(var1x).kind().equals(var4)).toList();

            for (byte var6 = 0; var6 < var5.size(); var6 += 8) {
                ArrayList var7 = new ArrayList();
                var7.add(var4);
                var7.addAll(var5.subList(var6, Math.min(var6 + 8, var5.size())));
                var1.add(List.copyOf(var7));
            }
        }

        return var1;
    }

    static void build(Object var0, int var1) {
        if (!PracticeBuilds.redirect(var0)) {
            SeasonProgress.State var2 = state(var0);
            int var3 = levelOf(var0);
            Set var4 = var2.active(var3);
            List var5 = buildRows(var2);
            int var6 = var5.size() <= 2 ? 27 : 54;
            int var7 = var6 / 9 - 1;
            int var8 = Math.max(0, Math.min(var1, Math.max(0, (var5.size() - 1) / var7)));
            Season3.Menu var9 = menu(
                var0,
                "Your Build | " + var3 + " / 15" + (var5.size() > var7 ? " | " + (var8 + 1) : ""),
                var6,
                var6 == 27 ? "build27" : "build54"
            );
            int var10 = var8 * var7;

            for (int var11 = var10; var11 < Math.min(var10 + var7, var5.size()); var11++) {
                List var12 = (List)var5.get(var11);
                int var13 = (var11 - var10) * 9;
                String var14 = (String)var12.get(0);
                btn(
                    var9,
                    var13,
                    "category_" + var14.toLowerCase(Locale.ROOT),
                    color(var14) + "§l" + kindName(var14) + "s",
                    "PAPER",
                    List.of(SeasonUI.categoryDescription(var14), "§7Selected upgrades on this row"),
                    null
                );

                for (int var15 = 1; var15 < var12.size(); var15++) {
                    String var16 = (String)var12.get(var15);
                    SeasonProgress.Option var17 = SeasonProgress.OPTIONS.get(var16);
                    int var19 = 1;
                    String var18;
                    if (var14.equals("P")) {
                        int var20 = var2.stacks(var3, var16);
                        long var21 = var2.perks.values().stream().filter(var16::equals).count();
                        var19 = Math.max(1, var20);
                        var18 = var20 + " active / " + var21 + " selected";
                    } else if (var2.inherited.contains(var16)) {
                        var18 = var4.contains(var16) ? "Inherited | Active" : "Inherited | Inactive";
                    } else {
                        int var24 = var2.majors
                            .entrySet()
                            .stream()
                            .filter(var1x -> var1x.getValue().equals(var16))
                            .mapToInt(Entry::getKey)
                            .findFirst()
                            .orElse(0);
                        var18 = (var4.contains(var16) ? "Active" : "Inactive") + " | Spree " + var24;
                    }

                    String swapLine = UpgradeSwap.buildLine(var2, var3, var16);
                    slot(
                        var9,
                        var13 + var15,
                        option(var16, var18, var19, swapLine.isEmpty() ? var4.contains(var16) ? TalentStatus.menuLine(var0, var16) : "" : swapLine),
                        swapLine.isEmpty() ? null : () -> UpgradeSwap.open(var0, var16, var8)
                    );
                }
            }

            int var23 = var6 - 9;
            back(var0, var9, var23 + 4);
            if (var5.isEmpty()) {
                btn(var9, 4, "profile", "§7No upgrades yet", "PAPER", List.of("Gain Spree to choose upgrades."), null);
            }

            if (var8 > 0) {
                btn(var9, var23, "back", "Previous", "ARROW", List.of(), () -> build(var0, var8 - 1));
            }

            if (var10 + var7 < var5.size()) {
                btn(var9, var23 + 8, "next", "Next", "ARROW", List.of(), () -> build(var0, var8 + 1));
            }

            show(var0, var9);
        }
    }

    static void claim(Object var0) {
        if (!PracticeBuilds.redirect(var0)) {
            SeasonProgress.State var1 = state(var0);
            int var2 = levelOf(var0);
            if (!Season25.reforgeCanWait(var1)) {
                continueReforge(var0);
            } else {
                for (int var3 = 0; var3 <= var2; var3++) {
                    if (!Season25.perkClaimed(var1.perks, var3)) {
                        rollMenu(var0, "p" + var3, "P", var3, false);
                        return;
                    }

                    if (Season24.majorRemainder(var3, 3) == 0 && !var1.majors.containsKey(var3)) {
                        if (SeasonLaunch.majorLocked(var3)) {
                            msg(var0, SeasonLaunch.majorLockedText());
                            return;
                        }

                        if (!var1.skipExhausted(var2, var3)) {
                            String var4 = var1.kinds.get(var3);
                            if (var4 == null) {
                                category(var0, var3, false);
                            } else {
                                rollMenu(var0, "m" + var3, var4, var3, false);
                            }

                            return;
                        }

                        save();
                    }
                }

                open(var0);
            }
        }
    }

    static void category(Object var0, int var1, boolean var2) {
        SeasonProgress.State var3 = state(var0);
        int var4 = levelOf(var0);
        Season3.Menu var5 = menu(var0, "Choose a category | " + var1, 27, "category");
        String[] var6 = new String[]{"I", "T", "V"};
        String[] var7 = new String[]{"AMETHYST_SHARD", "BLAZE_POWDER", "TRIPWIRE_HOOK"};
        int[] var8 = new int[]{10, 13, 16};

        for (int var9 = 0; var9 < 3; var9++) {
            String var10 = var6[var9];
            int var11 = var3.eligible(var10, var4, var1).size();
            btn(
                var5,
                var8[var9],
                "category_" + var10.toLowerCase(Locale.ROOT),
                color(var10) + kindName(var10),
                var7[var9],
                List.of(
                    "§f" + SeasonUI.categoryDescription(var10),
                    "",
                    var11 == 0 ? "§7No eligible upgrades" : "§eChoose from up to 3 of " + var11
                ),
                var11 == 0 ? null : () -> {
                    if (!var2 && SeasonLaunch.majorLocked(var1)) {
                        msg(var0, SeasonLaunch.majorLockedText());
                    } else if (var1 <= levelOf(var0)) {
                        if (var2) {
                            var3.reforgeKind = var10;
                        } else {
                            var3.kinds.put(var1, var10);
                        }

                        save();
                        rollMenu(var0, (var2 ? "rm" : "m") + var1, var10, var1, var2);
                    }
                }
            );
        }

        back(var0, var5, 22);
        show(var0, var5);
    }

    static void rollMenu(Object var0, String var1, String var2, int var3, boolean var4) {
        SeasonProgress.State var5 = state(var0);
        int var6 = levelOf(var0);
        if (var3 > var6) {
            msg(var0, "Regain Spree " + var3 + " to finish this selection.");
            open(var0);
        } else if (!var4 && SeasonLaunch.majorLocked(var3)) {
            msg(var0, SeasonLaunch.majorLockedText());
        } else {
            List var7 = var5.roll(var1, var2, var6, var3, ThreadLocalRandom.current());
            if (var7.isEmpty()) {
                msg(var0, "No eligible " + kindName(var2) + " options are currently available.");
                if (!var2.equals("P")) {
                    if (var4) {
                        var5.reforgeKind = "?";
                    } else {
                        var5.kinds.remove(var3);
                    }

                    category(var0, var3, var4);
                } else {
                    open(var0);
                }
            } else {
                save();
                Season3.Menu var8 = menu(var0, kindName(var2) + " | Spree " + var3, 27, var7.size() == 3 ? "roll" : "", var7);
                List var9 = SeasonUI.centered(var7.size(), 1);

                for (int var10 = 0; var10 < var7.size(); var10++) {
                    String var11 = (String)var7.get(var10);
                    slot(var8, (Integer)var9.get(var10), option(var11, "Click to select", 1), () -> {
                        if (!var4 && SeasonLaunch.majorLocked(var3)) {
                            msg(var0, SeasonLaunch.majorLockedText());
                        } else if (!var5.choose(var1, var2, levelOf(var0), var3, var11)) {
                            msg(var0, "Selection no longer eligible.");
                            open(var0);
                        } else {
                            if (var4) {
                                var5.reforge.remove(var3);
                                if (var5.reforge.isEmpty()) {
                                    var5.reforgeKind = "";
                                }
                            }

                            saveNow(var0);
                            refresh(var0);
                            SpreeAchievements.selected(var0, var11);
                            MenuFeedback.claim(var0, var11);
                            call(streaks(), "update", var0);
                            msg(var0, "Selected " + SeasonProgress.OPTIONS.get(var11).name() + ".");
                            claim(var0);
                        }
                    });
                }

                back(var0, var8, 22);
                show(var0, var8);
            }
        }
    }

    public static void sigil(Object var0) {
        if (!PracticeBuilds.redirect(var0)) {
            SeasonProgress.State var1 = state(var0);
            if (!var1.reforge.isEmpty()) {
                continueReforge(var0);
            } else {
                Season3.Menu var2 = menu(var0, "Fate Sigil", 27, "fate");
                btn(
                    var2,
                    11,
                    "category_p",
                    "§bReforge Perks",
                    "PAPER",
                    List.of("§7Select up to three perks"),
                    () -> pickReforge(var0, true, new TreeSet<>())
                );
                btn(
                    var2,
                    15,
                    "claim",
                    "§dReforge Major",
                    "AMETHYST_SHARD",
                    List.of("§7Replace one major in any category"),
                    () -> pickReforge(var0, false, new TreeSet<>())
                );
                back(var0, var2, 22);
                show(var0, var2);
            }
        }
    }

    static void pickReforge(Object var0, boolean var1, TreeSet<Integer> var2) {
        SeasonProgress.State var3 = state(var0);
        int var4 = levelOf(var0);
        Season3.Menu var5 = menu(var0, "Fate | Select upgrades", 27, "reforge");
        int var6 = 0;

        for (Entry var8 : (var1 ? var3.perks : var3.majors).entrySet()) {
            int var9 = (Integer)var8.getKey();
            String var10 = (String)var8.getValue();
            if (var9 <= var4
                && !"__exhausted__".equals(var10)
                && (var1 || var3.removable(var10) && !var3.exhausted(var4, var9))
                && (!var1 || !var3.eligible("P", var4, var9).isEmpty())) {
                slot(var5, var6++, option(var10, "Spree " + var9 + (var2.contains(var9) ? " | SELECTED" : ""), 1), () -> {
                    TreeSet var4x = new TreeSet(var2);
                    if (!var4x.remove(var9)) {
                        if (!var1) {
                            var4x.clear();
                        }

                        if (var4x.size() < (var1 ? 3 : 1)) {
                            var4x.add(var9);
                        }
                    }

                    pickReforge(var0, var1, var4x);
                });
            }
        }

        back(var0, var5, 18);
        if (!var2.isEmpty()) {
            btn(
                var5,
                22,
                "confirm",
                "§aConfirm | 1 Fate Sigil",
                "LIME_DYE",
                List.of("§7" + var2.size() + " selections"),
                () -> {
                    if (var3.reforge.isEmpty() && !var2.stream().anyMatch(var1xx -> var1xx > levelOf(var0))) {
                        Object var4x = call(plugin, "fate");
                        if (!yes(call(var4x, "consume", var0))) {
                            msg(var0, "You need a Fate Sigil.");
                        } else {
                            var3.reforge.addAll(var2);
                            var3.reforgeKind = var1 ? "P" : "?";
                            saveNow(var0);
                            continueReforge(var0);
                        }
                    }
                }
            );
        }

        show(var0, var5);
    }

    static void continueReforge(Object var0) {
        SeasonProgress.State var1 = state(var0);
        if (var1.reforge.isEmpty()) {
            claim(var0);
        } else {
            int var2 = var1.reforge.first();
            if (var2 > levelOf(var0)) {
                msg(var0, "Regain Spree " + var2 + " to finish your reforge.");
                open(var0);
            } else {
                if (var1.reforgeKind.equals("?")) {
                    category(var0, var2, true);
                } else {
                    rollMenu(var0, (var1.reforgeKind.equals("P") ? "rp" : "rm") + var2, var1.reforgeKind, var2, true);
                }
            }
        }
    }

    static void rebirth(Object var0, LinkedHashSet<String> var1) {
        msg(var0, "Rebirth has been removed from progression.");
    }

    public static int capacityBonus(Object var0) {
        return CapacitySync.bonus(var0);
    }

    public static void capacityClick(Object var0, Object var1) {
        if (!yes(call(var1, "isCancelled")) && str(call(var1, "getClick")).equals("SHIFT_RIGHT")) {
            Object var2 = call(var1, "getWhoClicked");
            if (player(var2) && capacityBonus(var2) > 0) {
                Object var3 = call(var1, "getView");
                Object var4 = call(var3, "getTopInventory");
                Object var5 = call(var1, "getClickedInventory");
                if (var5 != null
                    && var5.equals(var4)
                    && Set.of("CHEST", "BARREL", "SHULKER_BOX", "ENDER_CHEST", "HOPPER", "DISPENSER", "DROPPER")
                        .contains(str(call(var4, "getType")))) {
                    Object var6 = call(var1, "getCurrentItem");
                    if (var6 != null && integer(call(call(var6, "getType"), "getMaxStackSize")) > 1) {
                        Object var7 = call(plugin, "streaks");
                        if (!yes(call(var7, "isSpreeItem", var6))
                            && !yes(maybe(call(plugin, "fate"), "isSigil", var6))
                            && !yes(maybe(call(plugin, "legendaries"), "isLegendary", var6))) {
                            int var8 = integer(call(var6, "getAmount"));
                            Object var9 = call(var6, "getType");
                            Object var10 = call(var2, "getInventory");
                            int var11 = carryLimit(var2, var9);
                            if (var11 >= 0) {
                                int var12 = 0;

                                for (Object var16 : (Object[])call(var10, "getContents")) {
                                    if (CarryPolicy.sameLimit((ItemStack)var16, (ItemStack)var6)) {
                                        var12 += integer(call(var16, "getAmount"));
                                    }
                                }

                                var8 = Math.min(var8, Math.max(0, var11 - var12));
                            }

                            call(var1, "setCancelled", true);
                            if (var8 > 0) {
                                Object var19 = call(var0, "season3Adjusted", var6, capacityBonus(var2));
                                if (var19 == null) {
                                    var19 = call(var6, "clone");
                                }

                                call(var19, "setAmount", var8);
                                Object var20 = Array.newInstance(type("org.bukkit.inventory.ItemStack"), 1);
                                Array.set(var20, 0, var19);
                                Map var21 = (Map)call(var10, "addItem", var20);
                                int var22 = 0;

                                for (Object var17 : var21.values()) {
                                    var22 += integer(call(var17, "getAmount"));
                                }

                                int var24 = var8 - var22;
                                int var25 = integer(call(var6, "getAmount")) - var24;
                                if (var25 <= 0) {
                                    call(var1, "setCurrentItem", (Object) null);
                                } else {
                                    Object var18 = call(var6, "clone");
                                    call(var18, "setAmount", var25);
                                    call(var1, "setCurrentItem", var18);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    public static Object adminUnavailable() {
        return newObj(
            "dev.howluma.spreecore.ProgressionManager$Result",
            new Class[]{boolean.class, String.class},
            false,
            "Legacy upgrade editor is retired; use the season-three player menu."
        );
    }

    static final class Combo {
        int count;
        long time;
        UUID target;
    }

    record Menu(Object inventory, Map<Integer, Runnable> actions, boolean packed) {
    }
}
