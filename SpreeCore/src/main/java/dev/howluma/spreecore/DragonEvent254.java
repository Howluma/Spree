package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.PublicBukkitMethods;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DragonEvent254 {
    static final String SETTINGS = "trueEnding_settings";
    static final String EXTRA = "trueEnding_health_extra";
    static final String MILLI = "spree_end_extra_milli";
    static final String INIT = "trueEnding_dragon_particlechecked";
    static final String MIRROR = "trueEnding_mirrordragon";
    static final String NOAI = "trueEnding_dragon_noAI";
    static final String ONE = "spree:music.dragon.phase_1";
    static final String TWO = "spree:music.dragon.phase_2";
    static final String ONE_LOOP = "spree:music.dragon.phase_1_loop";
    static final String TRANSITION = "spree:music.dragon.transition";
    static final long[] MUSIC_NS = new long[]{0L, 156365000000L, 153615000000L};
    static final long ONE_LOOP_NS = 153290000000L;
    static final long TRANSITION_NS = 800000000L;
    static final int TRANSITION_PHASE = 3;
    static final int HP = 1000;
    static final int RADIUS = 180;
    static DragonEvent254 instance;
    final Object plugin;
    final Logger log;
    final Path state;
    final Object board;
    final Object musicCategory;
    final Object oldMusicCategory;
    final Class<?> endermanClass;
    final Class<?> cloudClass;
    final Class<?> dragonFireballClass;
    Object hudDragon;
    UUID musicDragonId;
    boolean fightLive;
    final Class<?> dragonClass;
    final Class<?> partClass;
    final Class<?> playerClass;
    final Class<?> projectileClass;
    final Class<?> tntClass;
    final Class<?> damageByEntityClass;
    final Map<UUID, Double> totals = new HashMap<>();
    final Map<UUID, String> names = new HashMap<>();
    final Map<UUID, DragonEvent254.Music> music = new HashMap<>();
    final Map<String, Long> warnings = new HashMap<>();
    String status = "IDLE";
    String worldName = "world_the_end";
    UUID dragonId;
    UUID winner;
    boolean phaseTwo;
    boolean sawDeath;
    volatile boolean dirty;
    private static final String STATE_COMMENT = "Spree inaugural End event - do not edit during combat";
    boolean healthy = true;
    int ticks;
    Object listener;
    DragonEvent254.Pending pending;

    static Object call(Object var0, String var1, Object... var2) throws Exception {
        return PublicBukkitMethods.call(var0, var1, var2);
    }

    static Object b(String var0, Object... var1) throws Exception {
        return PublicBukkitMethods.staticCall(Class.forName("org.bukkit.Bukkit"), var0, var1);
    }

    static Class<?> cls(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    static Object field(String var0, String var1) throws Exception {
        return cls(var0).getField(var1).get(null);
    }

    static boolean yes(Object var0) {
        return Boolean.TRUE.equals(var0);
    }

    static double number(Object var0) {
        return ((Number)var0).doubleValue();
    }

    static UUID uuid(Object var0) throws Exception {
        return (UUID)call(var0, "getUniqueId");
    }

    static String name(Object var0) throws Exception {
        return String.valueOf(call(var0, "getName"));
    }

    static String fmt(double var0) {
        return String.format(Locale.ROOT, "%.1f", var0);
    }

    static UUID parseId(String var0) {
        return var0 != null && !var0.isBlank() ? UUID.fromString(var0) : null;
    }

    static double credit(double var0, double var2, double var4, boolean var6) {
        return !var6 && Double.isFinite(var0) && Double.isFinite(var2) && Double.isFinite(var4)
            ? Math.max(0.0, Math.min(Math.max(0.0, var4), Math.min(var0, var0 - var2)))
            : 0.0;
    }

    static List<UUID> ranking(Map<UUID, Double> var0) {
        return var0.keySet()
            .stream()
            .filter(var1 -> (Double)var0.get(var1) > 0.0)
            .sorted(Comparator.<UUID>comparingDouble(var1 -> -(Double)var0.get(var1)).thenComparing(UUID::toString))
            .toList();
    }

    static boolean isPhaseTwo(boolean var0, double var1) {
        return var0 || var1 <= 500.0;
    }

    static Object objectMethod(Object object, Method method, Object[] objectArray) {
        return switch (method.getName()) {
            case "hashCode" -> System.identityHashCode(object);
            case "equals" -> object == objectArray[0];
            case "toString" -> "SpreeDragonEvent";
            default -> null;
        };
    }

    DragonEvent254(Object var1) throws Exception {
        this.plugin = var1;
        this.log = (Logger)call(var1, "getLogger");
        this.state = ((File)call(var1, "getDataFolder")).toPath().resolve("dragon-event.properties");
        this.board = call(b("getScoreboardManager"), "getMainScoreboard");
        this.musicCategory = field("org.bukkit.SoundCategory", "HOSTILE");
        this.oldMusicCategory = field("org.bukkit.SoundCategory", "MUSIC");
        this.endermanClass = cls("org.bukkit.entity.Enderman");
        this.cloudClass = cls("org.bukkit.entity.AreaEffectCloud");
        this.dragonFireballClass = cls("org.bukkit.entity.DragonFireball");
        this.dragonClass = cls("org.bukkit.entity.EnderDragon");
        this.partClass = cls("org.bukkit.entity.EnderDragonPart");
        this.playerClass = cls("org.bukkit.entity.Player");
        this.projectileClass = cls("org.bukkit.entity.Projectile");
        this.tntClass = cls("org.bukkit.entity.TNTPrimed");
        this.damageByEntityClass = cls("org.bukkit.event.entity.EntityDamageByEntityEvent");
        Object var2 = call(var1, "getConfig");
        this.worldName = String.valueOf(call(var2, "getString", "dragon-event.world", "world_the_end"));
        this.load();
    }

    public static void install(Object var0) {
        if (instance == null) {
            DragonEvent254 var1 = null;

            try {
                var1 = new DragonEvent254(var0);
                var1.bind();
                instance = var1;
                var1.log.info("[DragonEvent] Ready. /dragon settings; /dragon start before opening the End.");
            } catch (Throwable var5) {
                Throwable var2 = var5;
                if (var1 != null) {
                    var1.close();
                }

                try {
                    ((Logger)call(var0, "getLogger"))
                        .log(Level.SEVERE, "[DragonEvent] Module not installed; core plugin unaffected.", var2);
                } catch (Throwable var4) {
                }
            }
        }
    }

    public static void shutdown(Object var0) {
        DragonEvent254 var1 = instance;
        instance = null;
        if (var1 != null) {
            var1.close();
        }
    }

    void warn(String var1, Throwable var2) {
        long var3 = System.currentTimeMillis();
        if (var3 - this.warnings.getOrDefault(var1, 0L) > 60000L) {
            this.warnings.put(var1, var3);
            this.log.log(Level.WARNING, "[DragonEvent] " + var1, var2);
        }
    }

    void bind() throws Exception {
        Class var1 = cls("org.bukkit.event.Listener");
        this.listener = Proxy.newProxyInstance(var1.getClassLoader(), new Class[]{var1}, DragonEvent254::objectMethod);
        this.register("org.bukkit.event.entity.EntityDamageEvent", this::damage);
        this.optionalRegister("org.bukkit.event.entity.EntityDamageEvent", this::protectEndermen);
        this.optionalRegister("org.bukkit.event.entity.EntityTargetEvent", this::protectTarget);
        this.optionalRegister("org.bukkit.event.entity.AreaEffectCloudApplyEvent", this::protectCloud);
        this.optionalRegister("io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent", this::protectPush);
        this.optionalRegister("org.bukkit.event.entity.ProjectileHitEvent", this::protectProjectileHit);
        this.optionalRegister("com.destroystokyo.paper.event.entity.EnderDragonFlameEvent", this::markNativeCloud);
        this.optionalRegister("com.destroystokyo.paper.event.entity.EnderDragonFireballHitEvent", this::markNativeCloud);
        this.register("org.bukkit.event.entity.EntityDeathEvent", this::death);
        this.register("org.bukkit.event.entity.PlayerDeathEvent", var1x -> this.stopPlayer(call(var1x, "getEntity")));
        this.register("org.bukkit.event.player.PlayerQuitEvent", var1x -> this.stopPlayer(call(var1x, "getPlayer")));
        this.register("org.bukkit.event.player.PlayerChangedWorldEvent", var1x -> this.stopPlayer(call(var1x, "getPlayer")));
        this.register("com.destroystokyo.paper.event.server.ServerTickEndEvent", var1x -> this.endTick());
        Object var2 = call(this.plugin, "getCommand", "dragon");
        if (var2 == null) {
            throw new IllegalStateException("Missing dragon command in plugin.yml");
        }

        Class var3 = cls("org.bukkit.command.TabExecutor");
        Object var4 = Proxy.newProxyInstance(var3.getClassLoader(), new Class[]{var3}, (var1x, var2x, var3x) -> {
            if (var2x.getDeclaringClass() == Object.class) {
                return objectMethod(var1x, var2x, var3x);
            }

            if (var2x.getName().equals("onCommand")) {
                try {
                    this.command(var3x[0], (String[])var3x[3]);
                } catch (Throwable var7) {
                    this.warn("Command failed", var7);

                    try {
                        this.send(var3x[0], "§cDragon command failed; check console.");
                    } catch (Exception var6) {
                    }
                }

                return true;
            } else if (var2x.getName().equals("onTabComplete")) {
                String[] var4x = (String[])var3x[3];
                if (var4x.length != 1) {
                    return List.of();
                }

                ArrayList<String> var5 = new ArrayList<>(List.of("stats", "claim", "settings"));
                if (yes(call(var3x[0], "hasPermission", "spree.admin"))) {
                    var5.addAll(List.of("prepare", "start", "reset", "award"));
                }

                return var5.stream().filter(var1xx -> var1xx.startsWith(var4x[0].toLowerCase(Locale.ROOT))).toList();
            } else {
                return null;
            }
        });
        call(var2, "setExecutor", var4);
        call(var2, "setTabCompleter", var4);
    }

    void optionalRegister(String var1, DragonEvent254.EventFn var2) {
        try {
            this.registerAt(var1, var2, "HIGHEST");
        } catch (Throwable var4) {
            this.warn("Optional protection unavailable: " + var1, var4);
        }
    }

    void register(String var1, DragonEvent254.EventFn var2) throws Exception {
        this.registerAt(var1, var2, "MONITOR");
    }

    void registerAt(String var1, DragonEvent254.EventFn var2, String var3) throws Exception {
        Class var4 = cls("org.bukkit.plugin.EventExecutor");
        Object var5 = Proxy.newProxyInstance(var4.getClassLoader(), new Class[]{var4}, (var3x, var4x, var5x) -> {
            if (var4x.getDeclaringClass() == Object.class) {
                return objectMethod(var3x, var4x, var5x);
            }

            try {
                if (this.healthy) {
                    var2.accept(var5x[1]);
                }
            } catch (Throwable var7) {
                this.warn("Event " + var1, var7);
            }

            return null;
        });
        call(
            b("getPluginManager"),
            "registerEvent",
            cls(var1),
            this.listener,
            field("org.bukkit.event.EventPriority", var3),
            var5,
            this.plugin,
            false
        );
    }

    void load() throws IOException {
        if (Files.exists(this.state)) {
            Properties var1 = new Properties();

            try (InputStream var2 = Files.newInputStream(this.state)) {
                var1.load(var2);
            }

            this.status = var1.getProperty("status", "IDLE");
            if (!Set.of("IDLE", "ACTIVE", "PENDING", "DELIVERING", "AWARDED", "FINISHED").contains(this.status)) {
                throw new IOException("Invalid dragon event status");
            }

            this.dragonId = parseId(var1.getProperty("dragon"));
            this.winner = parseId(var1.getProperty("winner"));
            this.phaseTwo = Boolean.parseBoolean(var1.getProperty("phaseTwo"));
            this.sawDeath = Boolean.parseBoolean(var1.getProperty("sawDeath"));
            if (!this.status.equals("IDLE")) {
                this.worldName = var1.getProperty("world", this.worldName);
            }

            for (String var3 : var1.stringPropertyNames()) {
                if (var3.startsWith("damage.")) {
                    UUID var4 = UUID.fromString(var3.substring(7));
                    double var5 = Double.parseDouble(var1.getProperty(var3));
                    if (!Double.isFinite(var5) || var5 < 0.0) {
                        throw new IOException("Invalid contribution");
                    }

                    this.totals.put(var4, var5);
                    this.names.put(var4, var1.getProperty("name." + var4, var4.toString()));
                }
            }
        }
    }

    /** For the regular save during the fight. Steps that must survive a crash use persist(). */
    void persistLater() {
        Properties copy = this.snapshot();
        this.dirty = false;
        SaveQueue.write(this.state, out -> copy.store(out, STATE_COMMENT), reason -> {
            this.dirty = true;
            this.log.warning("[DragonEvent] Could not save the event: " + reason);
        });
    }

    void persist() throws IOException {
        Properties var1 = this.snapshot();
        SaveQueue.flush();
        Files.createDirectories(this.state.getParent());
        Path var9 = this.state.resolveSibling(this.state.getFileName() + ".tmp");

        try (FileOutputStream var10 = new FileOutputStream(var9.toFile())) {
            var1.store(var10, STATE_COMMENT);
            var10.getFD().sync();
        }

        try {
            Files.move(var9, this.state, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException var7) {
            Files.move(var9, this.state, StandardCopyOption.REPLACE_EXISTING);
        }

        this.dirty = false;
    }

    private Properties snapshot() {
        Properties var1 = new Properties();
        var1.setProperty("status", this.status);
        var1.setProperty("world", this.worldName);
        var1.setProperty("phaseTwo", Boolean.toString(this.phaseTwo));
        var1.setProperty("sawDeath", Boolean.toString(this.sawDeath));
        if (this.dragonId != null) {
            var1.setProperty("dragon", this.dragonId.toString());
        }

        if (this.winner != null) {
            var1.setProperty("winner", this.winner.toString());
        }

        for (UUID var3 : this.totals.keySet()) {
            var1.setProperty("damage." + var3, Double.toString(this.totals.get(var3)));
            var1.setProperty("name." + var3, this.names.getOrDefault(var3, var3.toString()));
        }

        return var1;
    }

    Object objective(String var1) throws Exception {
        return call(this.board, "getObjective", var1);
    }

    Integer score(String var1, Object var2) throws Exception {
        Object var3 = this.objective(var1);
        if (var3 == null) {
            return null;
        }

        Object var4 = var2 instanceof String ? call(var3, "getScore", var2) : call(var3, "getScoreFor", var2);
        return yes(call(var4, "isScoreSet")) ? ((Number)call(var4, "getScore")).intValue() : null;
    }

    void set(String var1, String var2, int var3) throws Exception {
        Object var4 = this.objective(var1);
        if (var4 == null) {
            throw new IllegalStateException("Missing True Ending scoreboard " + var1);
        }

        call(call(var4, "getScore", var2), "setScore", var3);
    }

    boolean installed() throws Exception {
        return this.objective("trueEnding_settings") != null
            && this.objective("spree_end_extra_milli") != null
            && this.objective("spree_end_health_milli") != null;
    }

    double health(Object var1) throws Exception {
        return number(call(var1, "getHealth"));
    }

    double combined(Object var1) throws Exception {
        Integer var2 = this.score("spree_end_extra_milli", var1);
        Integer var3 = var2 == null ? this.score("trueEnding_health_extra", var1) : null;
        return Math.max(0.0, this.health(var1))
            + Math.max(0.0, var2 == null ? (var3 == null ? 0.0 : var3.doubleValue()) : var2.intValue() / 1000.0);
    }

    double maxHealth(Object var1) throws Exception {
        Integer var2 = this.score("trueEnding_health_max", var1);
        Integer var3 = this.score("trueEnding_health_extra_max", var1);
        return var2 == null ? 1000.0 : Math.max(1, var2 + Math.max(0, var3 == null ? 0 : var3));
    }

    boolean inWorld(Object var1) throws Exception {
        return this.worldName.equals(name(call(var1, "getWorld")));
    }

    boolean real(Object var1) throws Exception {
        if (var1 != null && this.dragonClass.isInstance(var1) && this.inWorld(var1)) {
            Set var2 = (Set)call(var1, "getScoreboardTags");
            return !var2.contains("trueEnding_mirrordragon") && !var2.contains("trueEnding_dragon_noAI");
        } else {
            return false;
        }
    }

    boolean initialized(Object var1) throws Exception {
        return ((Set)call(var1, "getScoreboardTags")).contains("trueEnding_dragon_particlechecked");
    }

    Object battle() throws Exception {
        Object var1 = b("getWorld", this.worldName);
        return var1 == null ? null : call(var1, "getEnderDragonBattle");
    }

    Object dragon() throws Exception {
        Object var1 = this.battle();
        if (var1 == null) {
            return null;
        }

        Object var2 = call(var1, "getEnderDragon");
        return this.real(var2) ? var2 : null;
    }

    boolean bindDragon(Object var1) throws Exception {
        if (!this.status.equals("ACTIVE") || !this.real(var1) || !this.initialized(var1) || !this.installed()) {
            return false;
        }

        if (this.dragonId != null) {
            return this.dragonId.equals(uuid(var1));
        }

        Object var2 = this.dragon();
        if (var2 != null && uuid(var2).equals(uuid(var1))) {
            Integer var3 = this.score("trueEnding_health_max", var1);
            Integer var4 = this.score("trueEnding_health_extra_max", var1);
            if (var3 != null && var3 + Math.max(0, var4 == null ? 0 : var4) == 1000) {
                this.dragonId = uuid(var1);
                this.dirty = true;
                this.persist();
                this.log.info("[DragonEvent] Bound native dragon " + this.dragonId + ".");
                // The event can be armed long before anyone enters the End. The dragon is there now.
                this.broadcast(SpreeLore.chat(SpreeLore.DRAGON_START));
                return true;
            } else {
                this.warn(
                    "Dragon not initialized to 1000 HP; use /dragon prepare before event",
                    new IllegalStateException("base=" + var3 + " reserve=" + var4)
                );
                return false;
            }
        } else {
            return false;
        }
    }

    Object parent(Object var1) throws Exception {
        return this.partClass.isInstance(var1) ? call(var1, "getParent") : var1;
    }

    Object owner(Object var1, int var2) throws Exception {
        if (var1 == null || var2 > 4) {
            return null;
        } else if (this.playerClass.isInstance(var1)) {
            return var1;
        } else if (this.projectileClass.isInstance(var1)) {
            return this.owner(call(var1, "getShooter"), var2 + 1);
        } else {
            return this.tntClass.isInstance(var1) ? this.owner(call(var1, "getSource"), var2 + 1) : null;
        }
    }

    DragonEvent254.Attacker fromPlayer(Object var1) throws Exception {
        if (var1 == null) {
            return null;
        }

        String var2 = String.valueOf(call(var1, "getGameMode"));
        return !var2.equals("SURVIVAL") && !var2.equals("ADVENTURE")
            ? null
            : new DragonEvent254.Attacker(uuid(var1), name(var1));
    }

    DragonEvent254.Attacker attacker(Object var1) throws Exception {
        Object var2 = call(var1, "getDamageSource");
        Object var3 = call(var2, "getCausingEntity");
        Object var4 = call(var2, "getDirectEntity");
        Object var5 = this.damageByEntityClass.isInstance(var1) ? call(var1, "getDamager") : null;
        Object var6 = this.owner(var3, 0);
        if (var6 == null) {
            var6 = this.owner(var4, 0);
        }

        if (var6 == null) {
            var6 = this.owner(var5, 0);
        }

        if (var6 != null) {
            return this.fromPlayer(var6);
        }

        Object[] var7 = new Object[]{var5, var4, var3};
        int var8 = var7.length;
        int var9 = 0;

        UUID var13;
        while (true) {
            if (var9 >= var8) {
                return null;
            }

            Object var10 = var7[var9];
            if (var10 != null && (this.tntClass.isInstance(var10) || cls("org.bukkit.entity.EnderCrystal").isInstance(var10))) {
                Object var11 = PublicBukkitMethods.staticCall(
                    cls("org.bukkit.NamespacedKey"), "fromString", "spreecore:tnt_detonator"
                );
                Object var12 = call(
                    call(var10, "getPersistentDataContainer"),
                    "get",
                    var11,
                    field("org.bukkit.persistence.PersistentDataType", "STRING")
                );
                if (var12 != null) {
                    try {
                        var13 = UUID.fromString(String.valueOf(var12));
                        break;
                    } catch (IllegalArgumentException var17) {
                    }
                }
            }

            var9++;
        }

        Object var14 = b("getPlayer", var13);
        if (var14 != null) {
            return this.fromPlayer(var14);
        }

        Object var15 = b("getOfflinePlayer", var13);
        String var16 = (String)call(var15, "getName");
        return new DragonEvent254.Attacker(var13, var16 == null ? var13.toString() : var16);
    }

    boolean dragonActor(Object var1) throws Exception {
        return this.actor(var1, this.dragonClass, 0);
    }

    boolean actor(Object var1, Class<?> var2, int var3) throws Exception {
        if (var1 != null && var3 <= 4) {
            Object var4 = this.parent(var1);
            if (var2.isInstance(var4)) {
                return this.inWorld(var4);
            } else if (var2 == this.dragonClass && this.dragonFireballClass.isInstance(var4)) {
                return this.inWorld(var4);
            } else {
                return this.projectileClass.isInstance(var4) ? this.actor(call(var4, "getShooter"), var2, var3 + 1) : false;
            }
        } else {
            return false;
        }
    }

    boolean endermanActor(Object var1) throws Exception {
        return this.actor(var1, this.endermanClass, 0);
    }

    boolean dragonCloud(Object var1) throws Exception {
        return this.cloudClass.isInstance(var1)
            && this.inWorld(var1)
            && (
                ((Set)call(var1, "getScoreboardTags")).contains("trueEnding_dragonbreath")
                    || ((Set)call(var1, "getScoreboardTags")).contains("spree_end_native_breath")
                    || this.dragonActor(call(var1, "getSource"))
            );
    }

    boolean dragonDamage(Object var1) throws Exception {
        Object var2 = call(var1, "getDamageSource");
        Object var3 = call(var2, "getDirectEntity");
        Object var4 = call(var2, "getCausingEntity");
        if (this.dragonActor(var3) || this.dragonActor(var4) || this.dragonCloud(var3) || this.dragonCloud(var4)) {
            return true;
        }

        if (!this.damageByEntityClass.isInstance(var1)) {
            return false;
        }

        Object var5 = call(var1, "getDamager");
        return this.dragonActor(var5) || this.dragonCloud(var5);
    }

    void protectEndermen(Object var1) throws Exception {
        Object var2 = call(var1, "getEntity");
        if (!yes(call(var1, "isCancelled"))) {
            boolean var3 = this.endermanClass.isInstance(var2);
            boolean var4 = this.dragonClass.isInstance(this.parent(var2));
            if (var3 || var4) {
                if (this.inWorld(this.parent(var2)) && this.installed()) {
                    if (var3 && this.dragonDamage(var1)) {
                        call(var1, "setCancelled", true);
                    } else {
                        if (var4) {
                            Object var5 = call(var1, "getDamageSource");
                            if (this.endermanActor(call(var5, "getDirectEntity"))
                                || this.endermanActor(call(var5, "getCausingEntity"))
                                || this.damageByEntityClass.isInstance(var1) && this.endermanActor(call(var1, "getDamager"))) {
                                call(var1, "setCancelled", true);
                            }
                        }
                    }
                }
            }
        }
    }

    void protectTarget(Object var1) throws Exception {
        Object var2 = call(var1, "getEntity");
        if (this.endermanClass.isInstance(var2) || this.dragonClass.isInstance(var2)) {
            Object var3 = call(var1, "getTarget");
            if ((this.endermanActor(var2) && this.dragonActor(var3) || this.dragonActor(var2) && this.endermanActor(var3))
                && this.installed()) {
                call(var1, "setCancelled", true);
            }
        }
    }

    void protectPush(Object var1) throws Exception {
        Object var2 = call(var1, "getEntity");
        if (this.endermanClass.isInstance(var2)
            && this.inWorld(var2)
            && this.dragonActor(call(var1, "getPushedBy"))
            && this.installed()) {
            call(var1, "setCancelled", true);
        }
    }

    void protectProjectileHit(Object var1) throws Exception {
        Object var2 = call(var1, "getHitEntity");
        if (this.endermanClass.isInstance(var2)
            && this.inWorld(var2)
            && this.dragonActor(call(var1, "getEntity"))
            && this.installed()) {
            call(var1, "setCancelled", true);
        }
    }

    void thinCloud(Object var1) {
        try {
            if (((Set)call(var1, "getScoreboardTags")).contains("spree_end_thin_breath")) {
                return;
            }

            Object var2 = PublicBukkitMethods.staticCall(cls("org.bukkit.Color"), "fromRGB", 173, 56, 230);
            Object var3 = cls("org.bukkit.Particle$DustOptions")
                .getConstructor(cls("org.bukkit.Color"), float.class)
                .newInstance(var2, 0.35F);
            call(var1, "setParticle", field("org.bukkit.Particle", "DUST"), var3);
            call(var1, "addScoreboardTag", "spree_end_thin_breath");
        } catch (Throwable var4) {
            this.warn("Thin dragon breath visuals", var4);
        }
    }

    void markNativeCloud(Object var1) throws Exception {
        if (this.dragonActor(call(var1, "getEntity")) && this.installed()) {
            Object var2 = call(var1, "getAreaEffectCloud");
            call(var2, "addScoreboardTag", "spree_end_native_breath");
            this.thinCloud(var2);
        }
    }

    void protectCloud(Object var1) throws Exception {
        Object var2 = call(var1, "getEntity");
        if (this.dragonCloud(var2) && this.installed()) {
            ((List)call(var1, "getAffectedEntities")).removeIf(this.endermanClass::isInstance);
            this.thinCloud(var2);
        }
    }

    void clearDragonTargets(Object var1) throws Exception {
        for (Object var3 : (Collection)call(call(var1, "getWorld"), "getEntitiesByClass", this.endermanClass)) {
            if (this.dragonActor(call(var3, "getTarget"))) {
                call(var3, "setTarget", (Object) null);
                call(var3, "setScreaming", false);
            }
        }
    }

    static DragonEvent254.Aim aim(Object var0) throws Exception {
        return new DragonEvent254.Aim(number(call(var0, "getX")), number(call(var0, "getY")), number(call(var0, "getZ")));
    }

    static double distanceSq(DragonEvent254.Aim var0, DragonEvent254.Aim var1) {
        double var2 = var0.x - var1.x;
        double var4 = var0.y - var1.y;
        double var6 = var0.z - var1.z;
        return var2 * var2 + var4 * var4 + var6 * var6;
    }

    DragonEvent254.Aim chooseChargeTarget(Object var1, boolean var2) throws Exception {
        DragonEvent254.Aim var3 = aim(call(var1, "getLocation"));
        ArrayList var4 = new ArrayList();
        ArrayList var5 = new ArrayList();

        for (Object var7 : (Collection)b("getOnlinePlayers")) {
            if (this.playerClass.isInstance(var7)
                && this.inWorld(var7)
                && !yes(call(var7, "isDead"))
                && this.fromPlayer(var7) != null) {
                DragonEvent254.Aim var8 = aim(call(var7, "getLocation"));
                if (!(var8.x * var8.x + var8.z * var8.z > 32400.0)) {
                    double var9 = distanceSq(var3, var8);
                    if (!(var9 < 100.0) && !(var9 > 12100.0)) {
                        DragonEvent254.Aim var11 = new DragonEvent254.Aim(var8.x, var8.y + 1.0, var8.z);
                        var4.add(var11);
                        if (var3.y - var8.y >= 12.0) {
                            var5.add(var11);
                        }
                    }
                }
            }
        }

        ArrayList var12 = var2 && !var5.isEmpty() ? var5 : var4;
        return var12.isEmpty() ? null : (DragonEvent254.Aim)var12.get(ThreadLocalRandom.current().nextInt(var12.size()));
    }

    void startPlayerCharge(Object var1) throws Exception {
        Set var2 = (Set)call(var1, "getScoreboardTags");
        if (var2.contains("spree_end_charge_request")
            && !var2.contains("spree_end_charge_failed")
            && !var2.contains("spree_end_final_perch")) {
            Object var3 = null;
            boolean var4 = false;

            try {
                var3 = call(var1, "getPhase");
                if (!Set.of("CIRCLING", "STRAFING", "HOVER").contains(String.valueOf(var3))
                    || this.health(var1) <= 0.0
                    || !yes(call(var1, "hasAI"))) {
                    call(var1, "addScoreboardTag", "spree_end_charge_failed");
                    return;
                }

                DragonEvent254.Aim var5 = this.chooseChargeTarget(var1, var2.contains("spree_end_charge_dive"));
                if (var5 == null) {
                    call(var1, "addScoreboardTag", "spree_end_charge_failed");
                    return;
                }

                Object var6 = call(var1, "getHandle");
                Object var7 = call(var6, "getPhaseManager");
                Class var8 = cls("net.minecraft.world.phys.Vec3");
                Object var9 = var8.getConstructor(double.class, double.class, double.class).newInstance(var5.x, var5.y, var5.z);
                Object var10 = field("net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase", "CHARGING_PLAYER");
                Object var11 = call(var7, "getPhase", var10);
                Method var12 = var11.getClass().getMethod("setTarget", var8);
                call(var1, "setPhase", field("org.bukkit.entity.EnderDragon$Phase", "CHARGE_PLAYER"));
                var4 = true;
                if (!"CHARGE_PLAYER".equals(String.valueOf(call(var1, "getPhase")))) {
                    call(var1, "addScoreboardTag", "spree_end_charge_failed");
                    return;
                }

                var12.invoke(call(var7, "getCurrentPhase"), var9);
                call(var1, "addScoreboardTag", "spree_end_charge_active");
                call(var1, "removeScoreboardTag", "spree_end_charge_request");
                call(var1, "removeScoreboardTag", "spree_end_charge_dive");
            } catch (Throwable var14) {
                if (var4) {
                    try {
                        if ("CHARGE_PLAYER".equals(String.valueOf(call(var1, "getPhase")))) {
                            call(var1, "setPhase", field("org.bukkit.entity.EnderDragon$Phase", "CIRCLING"));
                        }
                    } catch (Throwable var13) {
                    }
                }

                call(var1, "addScoreboardTag", "spree_end_charge_failed");
                this.warn("Native player charge unavailable; resuming ordinary attacks", var14);
            }
        }
    }

    void damage(Object var1) throws Exception {
        if (this.status.equals("ACTIVE")) {
            Object var2 = call(var1, "getEntity");
            Object var3 = this.parent(var2);
            if (this.real(var3) && this.bindDragon(var3)) {
                this.flush();
                if (!yes(call(var1, "isCancelled"))) {
                    DragonEvent254.Attacker var4 = this.attacker(var1);
                    if (var4 != null) {
                        double var5 = number(call(var1, "getFinalDamage"));
                        if (Double.isFinite(var5) && !(var5 <= 0.0)) {
                            this.pending = new DragonEvent254.Pending(
                                var3, var1, var4.id, var4.name, this.combined(var3), var5, this.maxHealth(var3)
                            );
                        }
                    }
                }
            }
        }
    }

    void flush() throws Exception {
        DragonEvent254.Pending var1 = this.pending;
        this.pending = null;
        if (var1 != null) {
            if (!(Math.abs(var1.max - this.maxHealth(var1.dragon)) > 0.01)) {
                double var2 = credit(var1.before, this.combined(var1.dragon), var1.limit, yes(call(var1.event, "isCancelled")));
                if (var2 > 1.0E-4) {
                    this.totals.merge(var1.player, var2, Double::sum);
                    this.names.put(var1.player, var1.name);
                    this.dirty = true;
                }
            }
        }
    }

    void death(Object var1) throws Exception {
        Object var2 = call(var1, "getEntity");
        if (this.status.equals("ACTIVE") && this.real(var2) && this.dragonId != null && this.dragonId.equals(uuid(var2))) {
            if (this.health(var2) <= 0.0 && !yes(call(var1, "isCancelled"))) {
                this.flush();
                if (!this.sawDeath) {
                    this.sawDeath = true;
                    this.dirty = true;
                    this.persist();
                }
            }
        }
    }

    void updateBossBar(Object var1) throws Exception {
        Object var2 = this.battle();
        if (var2 != null) {
            Object var3 = call(var2, "getBossBar");
            DragonFog257.clear(var3);

            try {
                if (!"The Spreebreaker".equals(call(var1, "getCustomName"))) {
                    call(var1, "setCustomName", "The Spreebreaker");
                }
            } catch (Throwable var16) {
                this.warn("Dragon name", var16);
            }

            double var4 = this.maxHealth(var1);
            double var6 = Math.max(0.0, Math.min(var4, this.combined(var1)));
            Set var8 = (Set)call(var1, "getScoreboardTags");
            boolean var9 = var8.contains("spree_end_enraged");
            boolean var10 = var8.contains("spree_end_music_phase_two");
            Object var11 = field("org.bukkit.boss.BarColor", var9 ? "RED" : (var10 ? "PINK" : "PURPLE"));
            Object var12 = field("org.bukkit.boss.BarStyle", "SEGMENTED_10");
            String var13 = (
                    var9
                        ? "§c§lTHE SPREEBREAKER §4§l| ENRAGED"
                        : (var10 ? "§d§lTHE SPREEBREAKER §5§l| II" : "§5§lTHE SPREEBREAKER §d§l| I")
                )
                + " §8- §f"
                + String.format(Locale.US, "%,d", (long)Math.ceil(var6))
                + "§7/"
                + String.format(Locale.US, "%,d", (long)var4)
                + " HP";
            if (!Objects.equals(call(var3, "getColor"), var11)) {
                call(var3, "setColor", var11);
            }

            if (!Objects.equals(call(var3, "getStyle"), var12)) {
                call(var3, "setStyle", var12);
            }

            if (!var13.equals(call(var3, "getTitle"))) {
                call(var3, "setTitle", var13);
            }

            double var14 = var6 / var4;
            if (Math.abs(number(call(var3, "getProgress")) - var14) > 1.0E-7) {
                call(var3, "setProgress", var14);
            }
        }
    }

    void endTick() throws Exception {
        this.flush();
        this.ticks++;
        if (this.ticks % 5 == 0) {
            Object var1 = this.installed() ? this.dragon() : null;
            boolean var2 = var1 != null && this.initialized(var1);
            boolean var3 = var2 && this.status.equals("ACTIVE") && this.bindDragon(var1);
            boolean var4 = var2
                && (this.health(var1) <= 0.0 || number(call(var1, "getDeathAnimationTicks")) > 0.0 || yes(call(var1, "isDead")));
            this.hudDragon = var2 && !var4 ? var1 : null;
            this.fightLive = this.hudDragon != null;
            if (var3) {
                if (var4) {
                    if (!this.sawDeath) {
                        this.sawDeath = true;
                        this.dirty = true;
                        this.persist();
                    }
                } else if (this.sawDeath) {
                    this.sawDeath = false;
                    this.dirty = true;
                }
            }

            if (!this.fightLive) {
                if (!this.music.isEmpty()) {
                    this.stopAll();
                }
            } else {
                UUID var5 = uuid(var1);
                Set var6 = (Set)call(var1, "getScoreboardTags");
                if (!var5.equals(this.musicDragonId)) {
                    if (!this.music.isEmpty()) {
                        this.stopAll();
                    }

                    this.musicDragonId = var5;
                    this.phaseTwo = var6.contains("spree_end_music_phase_two") || var3 && this.phaseTwo;
                }

                boolean var7 = this.phaseTwo || this.combined(var1) <= this.maxHealth(var1) / 2.0;
                if (var7 && !this.phaseTwo) {
                    this.phaseTwo = true;
                    if (var3) {
                        this.dirty = true;
                        this.persist();
                    }

                    this.broadcast("§5The Spreebreaker §d- Phase II begins!");
                }

                if (this.phaseTwo && !var6.contains("spree_end_music_phase_two")) {
                    call(var1, "addScoreboardTag", "spree_end_music_phase_two");
                }

                this.updateMusic();
                if (var6.contains("spree_end_charge_request")) {
                    try {
                        this.startPlayerCharge(var1);
                    } catch (Throwable var11) {
                        this.warn("Player charge", var11);
                    }
                }

                if (this.ticks % 100 == 0) {
                    try {
                        this.clearDragonTargets(var1);
                    } catch (Throwable var10) {
                        this.warn("Clear old Enderman targets", var10);
                    }
                }
            }

            if (this.status.equals("ACTIVE") && this.sawDeath && this.dragonId != null) {
                Object var14 = this.battle();
                if (var14 != null && yes(call(var14, "hasBeenPreviouslyKilled")) && call(var14, "getEnderDragon") == null) {
                    this.finish();
                }
            }
        }

        if (this.hudDragon != null) {
            try {
                this.updateBossBar(this.hudDragon);
            } catch (Throwable var9) {
                this.warn("Combined health bar", var9);
            }
        }

        if (this.fightLive && this.ticks % 5 != 0 && !this.music.isEmpty()) {
            long var12 = System.nanoTime();
            if (this.music.values().stream().anyMatch(var2x -> var12 >= var2x.end)) {
                this.updateMusicAt(var12);
            }
        }

        if (this.status.equals("PENDING") && this.ticks % 20 == 0) {
            Object var13 = b("getPlayer", this.winner);
            if (var13 != null) {
                this.deliver(var13);
            }
        }

        if (this.dirty && this.ticks % 100 == 0) {
            this.persistLater();
        }
    }

    void updateMusic() throws Exception {
        this.updateMusicAt(System.nanoTime());
    }

    void updateMusicAt(long var1) throws Exception {
        int var3 = this.phaseTwo ? 2 : 1;
        HashSet var4 = new HashSet();

        for (Object var6 : (Collection)b("getOnlinePlayers")) {
            if (this.inWorld(var6) && !yes(call(var6, "isDead"))) {
                String var7 = String.valueOf(call(var6, "getGameMode"));
                if (var7.equals("SURVIVAL") || var7.equals("ADVENTURE")) {
                    Object var8 = call(var6, "getLocation");
                    double var9 = number(call(var8, "getX"));
                    double var11 = number(call(var8, "getZ"));
                    if (!(var9 * var9 + var11 * var11 > 32400.0)) {
                        UUID var13 = uuid(var6);
                        var4.add(var13);
                        DragonEvent254.Music var14 = this.music.get(var13);
                        if (var14 == null) {
                            this.startMusic(
                                var6,
                                var8,
                                var13,
                                var3,
                                var3 == 1 ? "spree:music.dragon.phase_1" : "spree:music.dragon.phase_2",
                                MUSIC_NS[var3],
                                var1
                            );
                        } else if (var3 == 2 && var14.phase == 1) {
                            if (var14.end - var1 >= 800000000L) {
                                call(var6, "playSound", var8, "spree:music.dragon.transition", this.musicCategory, 1.0F, 1.0F);
                                this.music
                                    .put(var13, new DragonEvent254.Music(3, var1 + 800000000L, "spree:music.dragon.transition"));
                            } else {
                                this.startMusic(var6, var8, var13, 2, "spree:music.dragon.phase_2", MUSIC_NS[2], var1);
                            }
                        } else if (var14.phase == 3) {
                            if (var1 >= var14.end) {
                                this.startMusic(var6, var8, var13, 2, "spree:music.dragon.phase_2", MUSIC_NS[2], var1);
                            }
                        } else if (var1 >= var14.end) {
                            this.startMusic(
                                var6,
                                var8,
                                var13,
                                var3,
                                var3 == 1 ? "spree:music.dragon.phase_1_loop" : "spree:music.dragon.phase_2",
                                var3 == 1 ? 153290000000L : MUSIC_NS[2],
                                var1
                            );
                        }
                    }
                }
            }
        }

        for (UUID var16 : new ArrayList<>(this.music.keySet())) {
            if (!var4.contains(var16)) {
                Object var17 = b("getPlayer", var16);
                if (var17 != null) {
                    this.stopSounds(var17);
                }

                this.music.remove(var16);
            }
        }
    }

    void startMusic(Object var1, Object var2, UUID var3, int var4, String var5, long var6, long var8) throws Exception {
        this.stopSounds(var1);
        call(var1, "playSound", var2, var5, this.musicCategory, 1.0F, 1.0F);
        this.music.put(var3, new DragonEvent254.Music(var4, var8 + var6, var5));
    }

    void stopSounds(Object var1) throws Exception {
        for (String var3 : List.of(
            "spree:music.dragon.phase_1",
            "spree:music.dragon.phase_1_loop",
            "spree:music.dragon.phase_2",
            "spree:music.dragon.transition"
        )) {
            call(var1, "stopSound", var3, this.musicCategory);
            call(var1, "stopSound", var3, this.oldMusicCategory);
        }

        for (String var5 : List.of(
            "minecraft:music.dragon",
            "minecraft:music.dragon_ambience",
            "true_ending:music.dragon",
            "true_ending:music.dragon_defeat"
        )) {
            call(var1, "stopSound", var5, this.oldMusicCategory);
            call(var1, "stopSound", var5, this.musicCategory);
        }
    }

    void stopPlayer(Object var1) throws Exception {
        if (this.music.remove(uuid(var1)) != null) {
            this.stopSounds(var1);
        }
    }

    void stopAll() throws Exception {
        for (Object var2 : (Collection)b("getOnlinePlayers")) {
            if (this.music.containsKey(uuid(var2))) {
                this.stopSounds(var2);
            }
        }

        this.music.clear();
    }

    void finish() throws Exception {
        if (this.status.equals("ACTIVE")) {
            this.flush();
            List var1 = ranking(this.totals);
            this.winner = var1.isEmpty() ? null : (UUID)var1.getFirst();
            this.status = this.winner == null ? "FINISHED" : "PENDING";
            this.dirty = true;

            try {
                this.persist();
            } catch (IOException var4) {
                this.status = "ACTIVE";
                throw var4;
            }

            this.stopAll();
            SpreeAchievements.dragon(var1);
            this.broadcast("§6§lTHE END HAS BEEN CONQUERED");
            this.broadcast(SpreeLore.chat(SpreeLore.DRAGON_END));

            for (int var2 = 0; var2 < Math.min(3, var1.size()); var2++) {
                UUID var3 = (UUID)var1.get(var2);
                this.broadcast("§e#" + (var2 + 1) + " §f" + this.names.get(var3) + " §7- " + fmt(this.totals.get(var3)) + " HP");
            }

            if (this.winner != null) {
                this.broadcast("§6Faultline winner: §f" + this.names.get(this.winner) + ". §7Use /dragon claim if needed.");
                Object var5 = b("getPlayer", this.winner);
                if (var5 != null) {
                    this.deliver(var5);
                }
            } else {
                this.broadcast("§7No eligible player damage recorded. No Faultline issued.");
            }
        }
    }

    boolean deliver(Object var1) throws Exception {
        if (this.status.equals("PENDING")
            && this.winner != null
            && this.winner.equals(uuid(var1))
            && !yes(call(var1, "isDead"))) {
            Object var2 = call(var1, "getInventory");
            Object[] var3 = (Object[])call(var2, "getStorageContents");
            int var4 = -1;

            for (int var5 = 0; var5 < var3.length; var5++) {
                if (var3[var5] == null || yes(call(call(var3[var5], "getType"), "isAir"))) {
                    var4 = var5;
                    break;
                }
            }

            if (var4 < 0) {
                return false;
            }

            Object var15 = call(this.plugin, "legendaries");
            Object var6 = field("dev.howluma.spreecore.LegendaryType", "FAULTLINE");
            Object var7 = call(var15, "create", var6, false);
            if (var7 == null) {
                throw new IllegalStateException("Faultline factory returned null");
            }

            this.status = "DELIVERING";
            this.dirty = true;

            try {
                this.persist();
            } catch (IOException var13) {
                this.status = "PENDING";
                throw var13;
            }

            call(var2, "setItem", var4, var7);
            call(var1, "saveData");
            this.status = "AWARDED";
            this.dirty = true;
            this.persist();

            try {
                Object var8 = call(this.plugin, "getConfig");
                List var9 = (List)call(var8, "getStringList", "legendary.hidden-weapons");
                ArrayList var10 = new ArrayList();

                for (Object var12 : var9) {
                    if (!String.valueOf(var12).equalsIgnoreCase("faultline")) {
                        var10.add(String.valueOf(var12));
                    }
                }

                call(var8, "set", "legendary.hidden-weapons", var10);
                call(this.plugin, "saveConfig");
            } catch (Throwable var14) {
                this.warn("Faultline awarded; catalog reveal failed", var14);
            }

            this.send(var1, "§6§lFaultline §fhas been awarded to you!");
            this.log.info("[DragonEvent] Faultline delivered to " + this.winner);
            return true;
        } else {
            return false;
        }
    }

    void send(Object var1, String var2) throws Exception {
        call(var1, "sendMessage", var2);
    }

    void broadcast(String var1) throws Exception {
        b("broadcastMessage", var1);
    }

    void leaderboard(Object var1) throws Exception {
        this.send(var1, "§6§lDRAGON CONTRIBUTION §7[" + this.status + "]");
        List var2 = ranking(this.totals);

        for (int var3 = 0; var3 < Math.min(10, var2.size()); var3++) {
            UUID var4 = (UUID)var2.get(var3);
            this.send(var1, "§e#" + (var3 + 1) + " §f" + this.names.get(var4) + " §7- §f" + fmt(this.totals.get(var4)) + " HP");
        }

        if (var2.isEmpty()) {
            this.send(var1, "§7No damage recorded yet.");
        }

        if (this.winner != null) {
            this.send(var1, "§6Faultline: " + this.names.getOrDefault(this.winner, this.winner.toString()));
        }
    }

    void settings(Object var1) throws Exception {
        Object var2 = this.dragon();
        this.send(
            var1,
            "§6True Ending: " + (this.installed() ? "§aSpree integration detected" : "§cInstall Spree True Ending datapack")
        );
        this.send(var1, "§7World: " + this.worldName + " | Health: 1000 | Phase II: 500 HP | State: " + this.status);
        this.send(
            var1,
            "§7Dragon: "
                + (var2 == null ? "not loaded" : fmt(this.combined(var2)) + " combined HP")
                + " | Bound: "
                + (this.dragonId == null ? "none" : this.dragonId)
        );
        this.send(
            var1,
            "§7Music: "
                + (this.phaseTwo ? "Phase II" : "Phase I")
                + " (Hostile Creatures) | Faultline: "
                + (this.winner == null ? "not decided" : this.names.getOrDefault(this.winner, this.winner.toString()))
        );
        if (yes(call(var1, "hasPermission", "spree.admin"))) {
            this.send(var1, "§e/dragon prepare | start | reset confirm | award");
        }
    }

    void command(Object var1, String[] var2) throws Exception {
        String var3 = var2.length == 0 ? "leaderboard" : var2[0].toLowerCase(Locale.ROOT);
        switch (var3) {
            case "leaderboard":
            case "top":
                this.leaderboard(var1);
                break;
            case "settings":
            case "status":
                this.settings(var1);
                break;
            case "stats":
                if (!this.playerClass.isInstance(var1)) {
                    this.leaderboard(var1);
                    return;
                }

                UUID var13 = uuid(var1);
                List var14 = ranking(this.totals);
                int var17 = var14.indexOf(var13) + 1;
                this.send(
                    var1,
                    "§6Your dragon damage: §f"
                        + fmt(this.totals.getOrDefault(var13, 0.0))
                        + " HP"
                        + (var17 == 0 ? "" : " | Rank #" + var17)
                );
                break;
            case "claim":
                if (!this.playerClass.isInstance(var1) || this.winner == null || !this.winner.equals(uuid(var1))) {
                    this.send(var1, "§cNo reward belongs to you.");
                    return;
                }

                if (!this.deliver(var1)) {
                    this.send(var1, "§7Reward state: " + this.status + ". If pending, make an empty inventory slot.");
                }
                break;
            default:
                if (!yes(call(var1, "hasPermission", "spree.admin"))) {
                    this.send(var1, "§cNo permission.");
                    return;
                }

                switch (var3) {
                    case "prepare":
                        if (!this.status.equals("IDLE")) {
                            this.send(var1, "§cPrepare is only allowed before the event starts.");
                            return;
                        }

                        if (!this.installed()) {
                            this.send(var1, "§cSpree True Ending datapack is missing.");
                            return;
                        }

                        Object var16 = this.battle();
                        if (var16 == null || yes(call(var16, "hasBeenPreviouslyKilled"))) {
                            this.send(var1, "§cNo available inaugural battle in configured world.");
                            return;
                        }

                        this.set("trueEnding_settings", "dragonhealth", 1000);
                        this.set("trueEnding_settings", "music_boss", 0);
                        this.set("trueEnding_settings", "music_defeat", 0);
                        Object var18 = this.dragon();
                        if (var18 != null) {
                            if (this.health(var18) <= 0.0) {
                                this.send(var1, "§cDragon is dying; cannot prepare.");
                                return;
                            }

                            call(var18, "removeScoreboardTag", "trueEnding_dragon_particlechecked");
                            call(var18, "removeScoreboardTag", "trueEnding_halfhealth");
                            call(var18, "removeScoreboardTag", "trueEnding_quarterhealth");
                            call(var18, "removeScoreboardTag", "spree_end_music_phase_two");
                            call(var18, "removeScoreboardTag", "spree_end_enraged");
                            call(var18, "removeScoreboardTag", "spree_end_aggressive");
                            call(var18, "removeScoreboardTag", "spree_end_open_finish");
                            call(var18, "removeScoreboardTag", "spree_end_perch_used");
                            call(var18, "removeScoreboardTag", "spree_end_final_perch");
                            call(var18, "removeScoreboardTag", "spree_end_perch_landed");

                            for (String var11 : List.of(
                                "spree_end_charge_request",
                                "spree_end_charge_active",
                                "spree_end_charge_failed",
                                "spree_end_charge_dive"
                            )) {
                                call(var18, "removeScoreboardTag", var11);
                            }

                            this.phaseTwo = false;
                            this.musicDragonId = null;
                            this.stopAll();
                        }

                        this.send(
                            var1,
                            "§aPrepared 1000 HP. Existing loaded dragon will reinitialize on next datapack tick. Run /dragon start after /dragon settings reports full HP."
                        );
                        break;
                    case "start":
                        if (!this.status.equals("IDLE")) {
                            this.send(var1, "§cEvent already " + this.status + ". No second Faultline can be awarded.");
                            return;
                        }

                        if (!this.installed()) {
                            this.send(var1, "§cSpree True Ending datapack is missing.");
                            return;
                        }

                        Object var15 = this.battle();
                        if (var15 == null) {
                            this.send(var1, "§cConfigured End world not loaded; check dragon-event.world.");
                            return;
                        }

                        if (yes(call(var15, "hasBeenPreviouslyKilled"))) {
                            this.send(
                                var1,
                                "§cThe inaugural dragon is already defeated in this world. Refusing a second event reward."
                            );
                            return;
                        }

                        Object var9 = this.dragon();
                        if (var9 != null && (!this.initialized(var9) || Math.abs(this.combined(var9) - 1000.0) > 0.01)) {
                            this.send(
                                var1,
                                "§cDragon must be fresh and full. Run /dragon prepare, then /dragon settings, then /dragon start."
                            );
                            return;
                        }

                        this.set("trueEnding_settings", "dragonhealth", 1000);
                        this.set("trueEnding_settings", "music_boss", 0);
                        this.set("trueEnding_settings", "music_defeat", 0);
                        this.status = "ACTIVE";
                        this.dirty = true;

                        try {
                            this.persist();
                        } catch (IOException var12) {
                            this.status = "IDLE";
                            throw var12;
                        }

                        this.broadcast("§5§lThe End event is armed! §fHighest dragon damage earns Faultline. /dragon");
                        if (var9 != null) {
                            this.bindDragon(var9);
                        }
                        break;
                    case "reset":
                        if (var2.length < 2 || !var2[1].equalsIgnoreCase("confirm")) {
                            this.send(var1, "§cUse /dragon reset confirm. This clears contribution data, not boss health.");
                            return;
                        }

                        if (!this.status.equals("ACTIVE") || this.sawDeath) {
                            this.send(var1, "§cOnly a live unfinished event can have scores cleared.");
                            return;
                        }

                        this.pending = null;
                        this.totals.clear();
                        this.names.clear();
                        this.dirty = true;
                        this.persist();
                        this.send(var1, "§eContribution scores cleared. Current boss health and phase unchanged.");
                        break;
                    case "award":
                        if (this.status.equals("DELIVERING")) {
                            this.send(
                                var1,
                                "§cDelivery interrupted. Inspect the winner inventory and dragon-event.properties; no automatic reissue to avoid duplicates."
                            );
                            return;
                        }

                        if (this.status.equals("PENDING") && this.winner != null) {
                            Object var8 = b("getPlayer", this.winner);
                            this.send(
                                var1,
                                var8 != null && this.deliver(var8)
                                    ? "§aReward delivered."
                                    : "§7Waiting for winner online with free inventory slot."
                            );
                        } else {
                            this.send(var1, "§7Reward state: " + this.status);
                        }
                        break;
                    default:
                        this.send(var1, "§7/dragon [stats|settings|claim|prepare|start|reset confirm|award]");
                }
        }
    }

    void close() {
        try {
            this.flush();
            if (this.dirty) {
                this.persist();
            }
        } catch (Throwable var4) {
            this.warn("Save at shutdown failed", var4);
        }

        try {
            this.stopAll();
        } catch (Throwable var3) {
            this.warn("Music shutdown failed", var3);
        }

        this.healthy = false;
        if (this.listener != null) {
            try {
                PublicBukkitMethods.staticCall(cls("org.bukkit.event.HandlerList"), "unregisterAll", this.listener);
            } catch (Throwable var2) {
            }
        }
    }

    record Aim(double x, double y, double z) {
    }

    record Attacker(UUID id, String name) {
    }

    @FunctionalInterface
    interface EventFn {
        void accept(Object var1) throws Exception;
    }

    record Music(int phase, long end, String sound) {
    }

    record Pending(Object dragon, Object event, UUID player, String name, double before, double limit, double max) {
    }
}
