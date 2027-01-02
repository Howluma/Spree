package dev.howluma.spreecore;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerAdvancementManager;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Trident;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerFishEvent.State;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public final class SpreeAchievements implements Listener {
    private static final List<String> MOVEMENT = List.of(
        "lancer", "gust_chain", "shield_bash", "grapple", "windrunner", "escape_artist"
    );
    private static SpreeAchievements live;
    private final SpreeCorePlugin core;
    private final boolean allowPractice;
    private final Map<String, SpreeAchievements.Node> catalog = new LinkedHashMap<>();
    private final Map<String, String> groups = new LinkedHashMap<>();
    private final Set<UUID> syncing = new HashSet<>();
    private final Map<UUID, SpreeAchievements.Combat> players = new HashMap<>();
    private final Map<PlayerDeathEvent, SpreeAchievements.Kill> paidKills = new IdentityHashMap<>();
    private final Map<UUID, Integer> chains = new HashMap<>();
    private final Set<String> errors = new HashSet<>();
    private final Map<UUID, Integer> deaths = new HashMap<>();
    private static final String PREFIX = "ach_";

    private SpreeAchievements(SpreeCorePlugin var1) {
        this.core = var1;
        this.allowPractice = this.core.getConfig().getBoolean("achievements.allow-practice", false);
    }

    public static void install(SpreeCorePlugin var0) {
        live = null;
        if (var0.getConfig().getBoolean("achievements.enabled", true)) {
            try {
                SpreeAchievements var1 = new SpreeAchievements(var0);
                if (!var1.allowPractice && Bukkit.getPluginManager().getPlugin("SpreePractice") != null) {
                    var0.getLogger()
                        .info(
                            "[Achievements] Practice server detected. Set achievements.allow-practice to true and restart to enable here."
                        );
                    return;
                }

                var1.registerTree();
                var1.wrapCommands();
                Bukkit.getPluginManager().registerEvents(var1, var0);
                live = var1;
                Bukkit.getScheduler().runTaskTimer(var0, var1::checkLanding, 1L, 1L);
                Bukkit.getScheduler().runTaskTimer(var0, var1::prune, 1200L, 1200L);

                for (Player var3 : Bukkit.getOnlinePlayers()) {
                    var1.joined(var3);
                }

                var0.getLogger().info("[Achievements] " + var1.total() + " achievements ready in the Spree SMP tab.");
            } catch (Exception | LinkageError var4) {
                var0.getLogger().log(Level.SEVERE, "[Achievements] Setup failed. Core gameplay remains enabled.", var4);
            }
        }
    }

    private void registerTree() throws IOException {
        try (InputStream var1 = Objects.requireNonNull(this.core.getResource("season3/achievements.json"))) {
            JsonObject var2 = JsonParser.parseReader(new InputStreamReader(var1, StandardCharsets.UTF_8)).getAsJsonObject();
            this.dropOutdated(var2);

            for (Entry var4 : var2.entrySet()) {
                JsonObject var5 = ((JsonElement)var4.getValue()).getAsJsonObject();
                String var6 = (String)var4.getKey();
                String var7 = var5.get("group").getAsString();
                JsonObject var8 = var5.getAsJsonObject("adv");
                JsonObject var9 = var8.getAsJsonObject("display");
                String var10 = var9.getAsJsonObject("title").get("text").getAsString();
                NamespacedKey var11 = new NamespacedKey("spree", var6);
                SpreeAchievements.Node var12 = new SpreeAchievements.Node(
                    var11,
                    var7,
                    var10,
                    var9.getAsJsonObject("description").get("text").getAsString(),
                    var5.get("header").getAsBoolean(),
                    var9.get("hidden").getAsBoolean(),
                    var9.get("frame").getAsString().equals("challenge")
                );
                Advancement var13 = Bukkit.getAdvancement(var11);
                if (var13 == null) {
                    String var14 = var8.toString();
                    var13 = Bukkit.getUnsafe().loadAdvancement(var11, var14);
                    if (var13 != null) {
                        this.persistDefinition(var6, var14);
                    }
                }

                if (var13 == null || !new HashSet<>(var13.getCriteria()).equals(var8.getAsJsonObject("criteria").keySet())) {
                    throw new IOException("Missing or incompatible advancement " + var11);
                }

                this.catalog.put(var6, var12);
                if (var12.header && !var6.equals("root")) {
                    this.groups.put(var6, var10);
                }
            }
        }
    }

    private static Path savedDefinitions() {
        return Bukkit.getWorlds().getFirst().getWorldFolder().toPath().resolve("datapacks/bukkit/data/spree");
    }

    /**
     * The world keeps its own copy of every achievement, and the server loads that copy before this plugin starts.
     * When a release changes or removes achievements, the copies are deleted here so registerTree saves the new ones.
     * Players keep their progress, because it is stored by achievement and step name.
     */
    private void dropOutdated(JsonObject wanted) throws IOException {
        Path saved = savedDefinitions().resolve("advancement");
        ServerAdvancementManager manager = MinecraftServer.getServer().getAdvancements();
        Set<Identifier> ours = new HashSet<>();
        int outdated = 0;

        for (AdvancementHolder holder : manager.getAllAdvancements()) {
            if (!holder.id().getNamespace().equals("spree")) {
                continue;
            }

            String id = holder.id().getPath();
            Path file = saved.resolve(id + ".json");
            boolean copied = Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS);
            if (!wanted.has(id)) {
                // Only what this plugin saved itself. Another datapack may use the same namespace.
                if (copied) {
                    ours.add(holder.id());
                    outdated++;
                }
                continue;
            }

            ours.add(holder.id());
            JsonObject definition = wanted.getAsJsonObject(id).getAsJsonObject("adv");
            if (!holder.value().criteria().keySet().equals(definition.getAsJsonObject("criteria").keySet())
                || copied && !Files.readString(file).equals(definition.toString())) {
                outdated++;
            }
        }

        if (outdated == 0) {
            return;
        }

        if (!Bukkit.getOnlinePlayers().isEmpty()) {
            Bukkit.savePlayers();
        }

        // Removing one also removes everything below it in the tab, so all of them are loaded again.
        for (Identifier id : ours) {
            Files.deleteIfExists(saved.resolve(id.getPath() + ".json"));
        }

        Map<Identifier, AdvancementHolder> kept = new LinkedHashMap<>(manager.advancements);
        kept.keySet().removeAll(ours);
        manager.advancements = Collections.unmodifiableMap(kept);
        for (Identifier id : ours) {
            if (manager.tree().get(id) != null) {
                manager.tree().remove(Set.of(id));
            }
        }

        this.core.getLogger().info("[Achievements] Updating " + outdated + " achievements saved by an older version.");
    }

    private void persistDefinition(String var1, String var2) {
        Path var3 = savedDefinitions();
        Path var4 = var3.resolve("advancements").resolve(var1 + ".json");
        Path var5 = var3.resolve("advancement").resolve(var1 + ".json");

        try {
            if (!Files.isRegularFile(var4, LinkOption.NOFOLLOW_LINKS)
                || Files.exists(var5)
                || !Files.readString(var4).equals(var2)) {
                return;
            }

            Files.createDirectories(var5.getParent());
            Files.move(var4, var5);
        } catch (IOException var7) {
            if (this.errors.add("pack")) {
                this.core.getLogger().warning("[Achievements] Could not persist the advancement layout: " + var7);
            }
        }
    }

    private long total() {
        return this.catalog.values().stream().filter(var0 -> !var0.header).count();
    }

    private boolean enabled() {
        return this.allowPractice || !PracticeBuilds.locked() && !Bukkit.getPluginManager().isPluginEnabled("SpreePractice");
    }

    private boolean valid(Player var1) {
        return var1 != null
            && var1.isOnline()
            && (var1.getGameMode() == GameMode.SURVIVAL || var1.getGameMode() == GameMode.ADVENTURE)
            && this.enabled();
    }

    private static NamespacedKey key(String var0) {
        return new NamespacedKey("spreecore", "ach_" + var0);
    }

    private static String get(Entity var0, String var1) {
        return var0.getPersistentDataContainer().getOrDefault(key(var1), PersistentDataType.STRING, "");
    }

    private static void put(Entity var0, String var1, String var2) {
        if (var2.isEmpty()) {
            var0.getPersistentDataContainer().remove(key(var1));
        } else {
            var0.getPersistentDataContainer().set(key(var1), PersistentDataType.STRING, var2);
        }
    }

    private static int num(Entity var0, String var1) {
        return var0.getPersistentDataContainer().getOrDefault(key(var1), PersistentDataType.INTEGER, 0);
    }

    private static void set(Entity var0, String var1, int var2) {
        if (var2 == 0) {
            var0.getPersistentDataContainer().remove(key(var1));
        } else {
            var0.getPersistentDataContainer().set(key(var1), PersistentDataType.INTEGER, var2);
        }
    }

    private static void guard(String var0, Runnable var1) {
        if (live != null) {
            try {
                var1.run();
            } catch (RuntimeException | LinkageError var3) {
                if (live.errors.add(var0)) {
                    live.core.getLogger().log(Level.WARNING, "[Achievements] " + var0, var3);
                }
            }
        }
    }

    private AdvancementProgress progress(Player var1, String var2) {
        SpreeAchievements.Node var3 = Objects.requireNonNull(this.catalog.get(var2), var2);
        Advancement var4 = Bukkit.getAdvancement(var3.key);
        if (var4 == null) {
            throw new IllegalStateException("Missing advancement " + var3.key);
        } else {
            return var1.getAdvancementProgress(var4);
        }
    }

    private boolean done(Player var1, String var2) {
        return this.progress(var1, var2).isDone();
    }

    private void earn(Player var1, String var2) {
        this.award(var1, var2, "done");
    }

    private void award(Player var1, String var2, String var3) {
        AdvancementProgress var4 = this.progress(var1, var2);
        if (!var4.isDone() && var4.getDateAwarded(var3) == null) {
            var4.awardCriteria(var3);
        }
    }

    private void increment(Player var1, String var2) {
        AdvancementProgress var3 = this.progress(var1, var2);
        if (!var3.isDone()) {
            var3.getRemainingCriteria().stream().findFirst().ifPresent(var3::awardCriteria);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUnlock(PlayerAdvancementDoneEvent var1) {
        NamespacedKey var2 = var1.getAdvancement().getKey();
        if (var2.getNamespace().equals("spree")) {
            SpreeAchievements.Node var3 = this.catalog.get(var2.getKey());
            if (var3 != null) {
                Player var4 = var1.getPlayer();
                if (!this.syncing.contains(var4.getUniqueId()) && !var3.header) {
                    if (var3.challenge) {
                        var4.playSound(var4.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9F, 0.75F);
                    }
                } else {
                    var1.message(null);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent var1) {
        Player var2 = var1.getPlayer();
        var2.getPersistentDataContainer().remove(key("title"));
        this.joined(var2);
    }

    private void joined(Player var1) {
        Bukkit.getScheduler()
            .runTaskLater(
                this.core,
                () -> guard(
                    "join",
                    () -> {
                        if (var1.isOnline() && this.enabled()) {
                            UUID var2 = var1.getUniqueId();
                            this.syncing.add(var2);

                            try {
                                for (Entry var4 : this.catalog.entrySet()) {
                                    if (((SpreeAchievements.Node)var4.getValue()).header) {
                                        this.earn(var1, (String)var4.getKey());
                                    }
                                }

                                if (this.valid(var1)) {
                                    int var11 = this.level(var1);
                                    if (var11 == 0 && num(var1, "crafted") == 0) {
                                        set(var1, "from_zero", 1);
                                    }

                                    this.thresholds(var1, var11);
                                    this.build(var1, var11);

                                    for (ItemStack var7 : var1.getInventory().getContents()) {
                                        this.acquired(var1, var7);
                                    }

                                    DragonEvent254 var13 = DragonEvent254.instance;
                                    if (var13 != null
                                        && Set.of("PENDING", "DELIVERING", "AWARDED", "FINISHED").contains(var13.status)
                                        && var13.totals.getOrDefault(var2, 0.0) > 0.0) {
                                        this.earn(var1, "dragon");
                                    }
                                }
                            } finally {
                                this.syncing.remove(var2);
                            }
                        }
                    }
                ),
                2L
            );
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void mode(PlayerGameModeChangeEvent var1) {
        if (var1.getNewGameMode() == GameMode.SURVIVAL || var1.getNewGameMode() == GameMode.ADVENTURE) {
            this.joined(var1.getPlayer());
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent var1) {
        UUID var2 = var1.getPlayer().getUniqueId();
        this.chains.remove(var2);
        this.deaths.remove(var2);
        SpreeAchievements.Combat var3 = this.players.get(var2);
        if (var3 != null) {
            var3.last = null;
        }
    }

    private int level(Player var1) {
        return this.core.streaks().streak(var1);
    }

    private void thresholds(Player var1, int var2) {
        for (int var3 = 3; var3 <= var2 && var3 <= 15; var3 += 3) {
            this.earn(var1, "level_" + var3);
        }
    }

    private void build(Player var1, int var2) {
        SeasonProgress.State var3 = Season3.store.state(var1.getUniqueId());
        Set<String> var4 = var3.active(var2);
        if (var3.perks
            .entrySet()
            .stream()
            .anyMatch(var1x -> var1x.getKey() <= var2 && SeasonProgress.enabled(SeasonProgress.OPTIONS.get(var1x.getValue())))) {
            this.earn(var1, "decisions");
        }

        int majors = 0;
        int var7 = 0;

        for (String var9 : var4) {
            SeasonProgress.Option var10 = SeasonProgress.OPTIONS.get(var9);
            if (var10 != null) {
                if (!var10.kind().equals("P")) {
                    majors++;
                }

                if (var10.kind().equals("V")) {
                    var7++;
                    this.award(var1, "completionist", var9);
                }
            }
        }

        if (majors >= 2) {
            this.earn(var1, "mixed");
        }

        if (majors >= 3) {
            this.earn(var1, "infusions");
        }

        if (majors >= 4) {
            this.earn(var1, "talents");
        }

        if (majors >= 6) {
            this.earn(var1, "five");
        }

        if (var7 >= 3) {
            this.earn(var1, "privileges");
        }

        if (var4.containsAll(List.of("demolitionist", "tnt_user", "mace_wielder"))) {
            this.earn(var1, "jack");
        }

        if (MOVEMENT.stream().filter(var4::contains).count() >= 3) {
            this.earn(var1, "agile");
        }

        if (var4.containsAll(List.of("undying", "netherite_specialist", "forbidden_fruit"))) {
            this.earn(var1, "plot_armor");
        }
    }

    public static void edited(Object var0) {
        guard("editor", () -> {
            if (var0 instanceof Player var1 && live.valid(var1)) {
                live.build(var1, live.level(var1));
            }
        });
    }

    public static void selected(Object var0, String var1) {
        guard("selection", () -> {
            if (var0 instanceof Player var1x && live.valid(var1x)) {
                live.build(var1x, live.level(var1x));
            }
        });
    }

    public static void spent(Player var0) {
        guard("sigil", () -> {
            if (live.valid(var0)) {
                live.earn(var0, "sigil");
                live.increment(var0, "gambling");
            }
        });
    }

    public static void dragon(List<UUID> var0) {
        guard("dragon", () -> {
            for (UUID var2 : var0) {
                Player var3 = Bukkit.getPlayer(var2);
                if (live.valid(var3)) {
                    live.earn(var3, "dragon");
                }
            }
        });
    }

    public static void changed(PlayerDataStore.Profile var0, int var1, int var2, String var3) {
        if (live != null && Bukkit.isPrimaryThread()) {
            guard("progression", () -> {
                Player var4 = Bukkit.getPlayer(var0.id);
                if (live.valid(var4)) {
                    if (var3.equals("ADMIN_EDIT") || var3.equals("IMPORT")) {
                        set(var4, "from_zero", 0);
                        set(var4, "recover", 0);
                        live.syncing.add(var4.getUniqueId());

                        try {
                            live.thresholds(var4, var2);
                            live.build(var4, var2);
                        } finally {
                            live.syncing.remove(var4.getUniqueId());
                        }
                    } else if (var2 > var1) {
                        if (var3.equals("CRAFTED_SPREE")) {
                            set(var4, "crafted", 1);
                            set(var4, "from_zero", 0);
                            live.earn(var4, "crafted");
                        }

                        if (var1 == 0 && num(var4, "crafted") == 0) {
                            set(var4, "from_zero", 1);
                        }

                        if (var3.equals("PLAYER_KILL")) {
                            live.earn(var4, "first_blood");
                        }

                        live.thresholds(var4, var2);
                        live.build(var4, var2);
                        if (num(var4, "recover") > 0 && var2 >= num(var4, "recover")) {
                            live.earn(var4, "recovery");
                            set(var4, "recover", 0);
                        }

                        if (var2 >= 15) {
                            if (num(var4, "from_zero") == 1 && num(var4, "crafted") == 0) {
                                live.earn(var4, "hard_way");
                            }

                            if (num(var4, "lost_max") == 1) {
                                live.earn(var4, "comeback");
                            }

                            if (hasEgg(var4)) {
                                live.earn(var4, "crown");
                            }
                        }
                    }
                }
            });
        }
    }

    private static boolean hasEgg(Player var0) {
        return var0.getInventory().contains(Material.DRAGON_EGG);
    }

    private void acquired(Player var1, ItemStack var2) {
        if (var2 != null && !var2.getType().isAir()) {
            if (var2.getType() == Material.DRAGON_EGG) {
                this.earn(var1, "egg");
            }

            if (LegendaryIdentity.valid(var2)) {
                this.earn(var1, "special");
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void slot(PlayerInventorySlotChangeEvent var1) {
        ItemStack var2 = var1.getNewItemStack();
        if (var2.getType() == Material.DRAGON_EGG || var2.hasItemMeta()) {
            if (this.valid(var1.getPlayer())) {
                this.acquired(var1.getPlayer(), var2);
            }
        }
    }

    public static void eligible(PlayerDeathEvent var0, Player var1, int var2) {
        guard("kill credit", () -> {
            if (live.valid(var1) && live.valid(var0.getEntity()) && !var1.equals(var0.getEntity())) {
                live.paidKills.put(var0, new SpreeAchievements.Kill(var1, live.level(var1), var2));
            }
        });
    }

    private SpreeAchievements.Combat combat(Player var1) {
        return this.players.computeIfAbsent(var1.getUniqueId(), var0 -> new SpreeAchievements.Combat());
    }

    private void checkLanding() {
        if (!this.chains.isEmpty()) {
            this.chains.keySet().removeIf(var0 -> {
                Player var1 = Bukkit.getPlayer(var0);
                return var1 == null || var1.isDead() || var1.isOnGround() || var1.isFlying() || var1.isInsideVehicle();
            });
        }
    }

    private void prune() {
        long var1 = System.currentTimeMillis() - 30000L;
        this.players.entrySet().removeIf(var2 -> {
            SpreeAchievements.Combat var3 = var2.getValue();
            var3.hurts.values().removeIf(var2x -> var2x < var1);
            var3.kills.values().removeIf(var2x -> var2x < var1);
            var3.pops.values().removeIf(var2x -> var2x.isEmpty() || var2x.getLast() < var1);
            var3.last = null;
            return Bukkit.getPlayer(var2.getKey()) == null;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void reel(PlayerFishEvent var1) {
        if (var1.getState() == State.CAUGHT_ENTITY
            && var1.getCaught() instanceof TNTPrimed var2
            && this.valid(var1.getPlayer())) {
            Player var4 = var1.getPlayer();
            put(var2, "reeled", var4.getUniqueId().toString());
            origin(var2, var4.getLocation());
            set(var2, "air", !var4.isOnGround() && !var4.isFlying() && !var4.isInsideVehicle() && !var4.isInWater() ? 1 : 0);
        }
    }

    private static void origin(Entity var0, Location var1) {
        PersistentDataContainer var2 = var0.getPersistentDataContainer();
        var2.set(key("x"), PersistentDataType.DOUBLE, var1.getX());
        var2.set(key("y"), PersistentDataType.DOUBLE, var1.getY());
        var2.set(key("z"), PersistentDataType.DOUBLE, var1.getZ());
        put(var0, "world", var1.getWorld().getUID().toString());
    }

    private static boolean distant(Entity var0, Player var1, int var2) {
        Location var3 = var1.getLocation();
        if (!var3.getWorld().getUID().toString().equals(get(var0, "world"))) {
            return false;
        }

        PersistentDataContainer var4 = var0.getPersistentDataContainer();
        Location var5 = new Location(
            var3.getWorld(),
            var4.getOrDefault(key("x"), PersistentDataType.DOUBLE, Double.NaN),
            var4.getOrDefault(key("y"), PersistentDataType.DOUBLE, Double.NaN),
            var4.getOrDefault(key("z"), PersistentDataType.DOUBLE, Double.NaN)
        );
        return var5.distanceSquared(var3) >= var2 * var2;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void shoot(ProjectileLaunchEvent var1) {
        if (var1.getEntity() instanceof AbstractArrow var2 && var2.getShooter() instanceof Player var3 && this.valid(var3)) {
            origin(var2, var3.getLocation());
            if (LegendaryIdentity.valid(var2.getWeapon())
                || var2 instanceof Trident var6 && LegendaryIdentity.valid(var6.getItemStack())) {
                set(var2, "legendary", 1);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void ignite(ProjectileHitEvent var1) {
        if (var1.getHitEntity() instanceof ExplosiveMinecart var2
            && !var2.isIgnited()
            && var1.getEntity() instanceof AbstractArrow var3
            && var3.getShooter() instanceof Player var4
            && this.valid(var4)
            && var3.getFireTicks() > 0
            && var3.isShotFromCrossbow()) {
            put(var2, "ignited", var4.getUniqueId().toString());
            set(var2, "ignited_tick", Bukkit.getCurrentTick());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void damage(EntityDamageEvent var1) {
        if (var1.getEntity() instanceof Player var2 && this.valid(var2) && !(var1.getFinalDamage() <= 0.0)) {
            DamageSource var12 = var1.getDamageSource();
            Entity var4 = var12.getDirectEntity();
            if (var1 instanceof EntityDamageByEntityEvent var5
                && (var4 == null || var5.getDamager() instanceof ExplosiveMinecart || var5.getDamager() instanceof TNTPrimed)) {
                var4 = var5.getDamager();
            }

            if (var12.getCausingEntity() instanceof ExplosiveMinecart || var12.getCausingEntity() instanceof TNTPrimed) {
                var4 = var12.getCausingEntity();
            }

            Player var13 = var12.getCausingEntity() instanceof Player var6 ? var6 : null;
            if (var4 instanceof Player var14) {
                var13 = var14;
            } else if (var4 instanceof Projectile var17 && var17.getShooter() instanceof Player var8) {
                var13 = var8;
            } else if (var4 instanceof TNTPrimed var9 && var9.getSource() instanceof Player var10) {
                var13 = var10;
            }

            if (var13 == null
                && (var4 instanceof ExplosiveMinecart || var4 instanceof TNTPrimed)
                && SeasonMechanics.owner(var4) instanceof Player var15) {
                var13 = var15;
            }

            SpreeAchievements.Combat var16 = this.combat(var2);
            boolean var19 = var4 instanceof Player
                && (
                    var1.getCause() == DamageCause.ENTITY_ATTACK
                        || var1.getCause() == DamageCause.ENTITY_SWEEP_ATTACK
                        || var12.getDamageType().equals(DamageType.SPEAR)
                        || var12.getDamageType().equals(DamageType.MACE_SMASH)
                );
            boolean var20 = var19
                && var13 != null
                && var13.hasActiveItem()
                && var13.getActiveItem().getType().name().endsWith("_SPEAR")
                && var12.getDamageType().equals(DamageType.SPEAR);
            ItemStack var21 = var20
                ? var13.getActiveItem()
                : (var19 && var13 != null ? var13.getInventory().getItemInMainHand() : null);
            boolean var22 = LegendaryIdentity.valid(var21) || var4 instanceof AbstractArrow && num(var4, "legendary") == 1;
            var16.last = new SpreeAchievements.Hit(
                Bukkit.getCurrentTick(),
                var13 == null ? null : var13.getUniqueId(),
                var4,
                var12.getDamageType(),
                var21 == null ? Material.AIR : var21.getType(),
                var22,
                var13 == null ? 0.0F : var13.getFallDistance(),
                !var2.isOnGround() && !var2.isInWater() && !var2.isInsideVehicle(),
                var20
            );
            if (this.valid(var13) && !var13.equals(var2)) {
                var16.hurts.put(var13.getUniqueId(), System.currentTimeMillis());
                if (var19
                    && var12.getDamageType().equals(DamageType.MACE_SMASH)
                    && !var13.isOnGround()
                    && !var13.isFlying()
                    && this.chains.merge(var13.getUniqueId(), 1, Integer::sum) >= 3) {
                    this.earn(var13, "floor");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pop(EntityResurrectEvent var1) {
        if (var1.getEntity() instanceof Player var2 && this.valid(var2)) {
            long var8 = System.currentTimeMillis();
            SpreeAchievements.Combat var5 = this.combat(var2);
            var5.totem = var8;
            var5.popper = var5.last != null && var5.last.tick == Bukkit.getCurrentTick() ? var5.last.attacker : null;
            if (var5.popper != null && !var5.popper.equals(var2.getUniqueId())) {
                Player var6 = Bukkit.getPlayer(var5.popper);
                if (this.valid(var6)) {
                    Deque<Long> var7 = var5.pops.computeIfAbsent(var5.popper, var0 -> new ArrayDeque<>());
                    var7.removeIf(var2x -> var8 - var2x > 30000L);
                    var7.add(var8);
                    if (var7.size() >= 3) {
                        this.earn(var6, "nuh_uh");
                        var7.removeFirst();
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void beforeDeath(PlayerDeathEvent var1) {
        if (this.valid(var1.getEntity())) {
            this.deaths.put(var1.getEntity().getUniqueId(), this.level(var1.getEntity()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void died(PlayerDeathEvent var1) {
        SpreeAchievements.Kill var2 = this.paidKills.remove(var1);
        Player var3 = var1.getEntity();
        UUID var4 = var3.getUniqueId();
        Integer var5 = this.deaths.remove(var4);
        if (!var1.isCancelled() && var5 != null) {
            if (var2 != null) {
                guard("kill", () -> this.kill(var2, var3, var1));
            }

            this.players.remove(var4);
            this.chains.remove(var4);
            put(var3, "revenge", var2 == null ? "" : var2.killer.getUniqueId().toString());
            set(var3, "master", 0);
            put(var3, "kills", "");
            set(var3, "crafted", 0);
            int var6 = this.level(var3);
            set(var3, "from_zero", var6 == 0 ? 1 : 0);
            if (var5 > var6) {
                set(var3, "recover", Math.max(num(var3, "recover"), var5));
                if (var5 >= 15) {
                    set(var3, "lost_max", 1);
                }
            }
        }
    }

    private static boolean full(Player var0, String var1) {
        for (ItemStack var5 : var0.getInventory().getArmorContents()) {
            if (var5 == null || !var5.getType().name().startsWith(var1 + "_")) {
                return false;
            }
        }

        return true;
    }

    private static boolean unarmored(Player var0) {
        for (ItemStack var4 : var0.getInventory().getArmorContents()) {
            if (var4 != null && !var4.getType().isAir()) {
                return false;
            }
        }

        return true;
    }

    private static Set<String> list(Player var0, String var1) {
        String var2 = get(var0, var1);
        return var2.isEmpty() ? new LinkedHashSet<>() : new LinkedHashSet<>(Arrays.asList(var2.split(",")));
    }

    private static boolean near(long var0, long var2, long var4) {
        return var2 != 0L && var0 >= var2 && var0 - var2 <= var4;
    }

    private void kill(SpreeAchievements.Kill var1, Player var2, PlayerDeathEvent var3) {
        Player var4 = var1.killer;
        UUID var5 = var2.getUniqueId();
        long var6 = System.currentTimeMillis();
        SpreeAchievements.Combat var8 = this.combat(var4);
        SpreeAchievements.Combat var9 = this.combat(var2);
        if (var1.score >= 15) {
            this.earn(var4, "overflow");
        }

        if (var1.victimScore - var1.score >= 10) {
            this.earn(var4, "odds");
        }

        if (var1.victimScore >= 15) {
            this.earn(var4, "king");
            if (var1.score == 0) {
                this.earn(var4, "nothing");
            }
        }

        if (var1.victimScore >= 10 && !this.done(var4, "bounty")) {
            Set var10 = list(var4, "bounties");
            if (var10.add(var5.toString())) {
                this.increment(var4, "bounty");
                put(var4, "bounties", this.done(var4, "bounty") ? "" : String.join(",", var10));
            }
        }

        if (var4.isDead() || var4.getHealth() <= 0.0) {
            this.earn(var4, "last_laugh");
        } else if (var4.getHealth() <= 1.0 && var4.getAbsorptionAmount() <= 0.0) {
            this.earn(var4, "close");
        }

        if (var5.toString().equals(get(var4, "revenge"))) {
            this.earn(var4, "revenge");
        }

        if (near(var6, var8.totem, 10000L)) {
            this.earn(var4, "insurance");
        }

        if (near(var6, var9.totem, 5000L) && var4.getUniqueId().equals(var9.popper)) {
            this.earn(var4, "expiration");
        }

        if (!near(var6, var8.hurts.getOrDefault(var5, 0L), 30000L)) {
            this.earn(var4, "flawless");
        }

        var8.kills.put(var5, var6);
        if (var8.kills.values().stream().filter(var2x -> near(var6, var2x, 10000L)).count() >= 2L) {
            this.earn(var4, "double");
        }

        if (var8.kills.values().stream().filter(var2x -> near(var6, var2x, 30000L)).count() >= 3L) {
            this.earn(var4, "army");
        }

        if (unarmored(var4) && full(var2, "DIAMOND")) {
            this.earn(var4, "budget");
        }

        if (hasEgg(var4)) {
            this.earn(var4, "doubled");
        }

        if (hasEgg(var2) || var3.getDrops().stream().anyMatch(var0 -> var0.getType() == Material.DRAGON_EGG)) {
            this.earn(var4, "scrambled");
        }

        if (Arrays.stream(var2.getInventory().getContents()).anyMatch(LegendaryIdentity::valid)
            || var3.getDrops().stream().anyMatch(LegendaryIdentity::valid)) {
            this.earn(var4, "keepers");
        }

        String var12 = "";
        SpreeAchievements.Hit var11 = var9.last;
        if (var11 != null
            && var11.tick == Bukkit.getCurrentTick()
            && var11.type.equals(var3.getDamageSource().getDamageType())
            && (var11.attacker == null || var4.getUniqueId().equals(var11.attacker))) {
            var12 = this.weapon(var4, var2, var11);
        }

        if (!var4.isDead() && var4.getHealth() > 0.0) {
            this.life(var4, var5, var12);
        }
    }

    private String weapon(Player var1, Player var2, SpreeAchievements.Hit var3) {
        Entity var4 = var3.source;
        String var5 = var1.getUniqueId().toString();
        if (var3.legendary) {
            this.earn(var1, "armed");
        }

        if (var4 instanceof TNTPrimed var10) {
            this.earn(var1, "short_fuse");
            if (get(var10, "reeled").equals(var5)) {
                this.earn(var1, "delivery");
                if (num(var10, "air") == 1 && distant(var10, var2, 40)) {
                    this.earn(var1, "howluma");
                }
            }

            return "tnt";
        } else if (var4 instanceof ExplosiveMinecart var9) {
            this.earn(var1, "cart");
            if (var5.equals(get(var9, "ignited"))
                && Bukkit.getCurrentTick() - num(var9, "ignited_tick") >= 0
                && Bukkit.getCurrentTick() - num(var9, "ignited_tick") <= 100) {
                this.earn(var1, "express");
            }

            return "cart";
        } else {
            if (var4 instanceof Trident) {
                return "trident";
            }

            if (var4 instanceof AbstractArrow var8) {
                if (distant(var8, var2, 50)) {
                    this.earn(var1, "marksman");
                }

                return var8.isShotFromCrossbow() ? "crossbow" : "bow";
            } else {
                if (var4 instanceof Firework) {
                    return "crossbow";
                }

                if (var4 instanceof Player var6 && var1.equals(var6)) {
                    Material var7 = var3.item;
                    if (var7 == Material.MACE) {
                        if (var3.type.equals(DamageType.MACE_SMASH)) {
                            this.earn(var1, "smash");
                            if (var3.fall >= 40.0F) {
                                this.earn(var1, "terminal");
                            }
                        }

                        return "mace";
                    } else if (var7.name().endsWith("_SPEAR")) {
                        if (var3.charging) {
                            this.earn(var1, "joust");
                        }

                        if (var7 == Material.WOODEN_SPEAR && full(var2, "NETHERITE")) {
                            this.earn(var1, "primitive");
                        }

                        if (var3.airborne) {
                            this.earn(var1, "grounded");
                        }

                        return "spear";
                    } else if (var7 == Material.FISHING_ROD) {
                        this.earn(var1, "rod");
                        return "rod";
                    } else if (var7 == Material.TRIDENT) {
                        return "trident";
                    } else if (var7.name().endsWith("_SWORD")) {
                        return "sword";
                    } else {
                        return var7.name().endsWith("_AXE") ? "axe" : "";
                    }
                } else {
                    return "";
                }
            }
        }
    }

    private void life(Player var1, UUID var2, String var3) {
        if (!this.done(var1, "master")) {
            byte var4 = switch (var3) {
                case "tnt" -> 1;
                case "cart" -> 2;
                case "mace" -> 4;
                default -> 0;
            };
            if (var4 != 0) {
                int var11 = num(var1, "master") | var4;
                set(var1, "master", var11);
                if (var11 == 7) {
                    this.earn(var1, "master");
                }
            }
        }

        boolean var10 = !this.done(var1, "hater");
        boolean var12 = !this.done(var1, "chaos");
        if (var10 || var12) {
            Set<String> var13 = list(var1, "kills");
            String var7 = var2 + "/";
            if (var10 && var13.stream().noneMatch(var1x -> var1x.startsWith(var7))) {
                String var8 = "rival_" + var2;
                int var9 = num(var1, var8) + 1;
                set(var1, var8, var9);
                if (var9 >= 5) {
                    this.earn(var1, "hater");
                }
            }

            if (var13.add(var7 + var3)) {
                put(var1, "kills", String.join(",", var13));
                if (var12 && var13.size() >= 5 && fivePairs(var13)) {
                    this.earn(var1, "chaos");
                }
            }
        }
    }

    static boolean fivePairs(Collection<String> var0) {
        HashMap<String, Set<String>> var1 = new HashMap<>();

        for (String var3 : var0) {
            int var4 = var3.indexOf(47);
            if (var4 > 0 && var4 < var3.length() - 1) {
                var1.computeIfAbsent(var3.substring(var4 + 1), var0x -> new HashSet<>()).add(var3.substring(0, var4));
            }
        }

        if (var1.size() < 5) {
            return false;
        }

        HashMap<String, String> var5 = new HashMap<>();

        for (String var7 : var1.keySet()) {
            if (match(var7, var1, var5, new HashSet<>()) && var5.size() >= 5) {
                return true;
            }
        }

        return false;
    }

    private static boolean match(String var0, Map<String, Set<String>> var1, Map<String, String> var2, Set<String> var3) {
        for (String var5 : var1.get(var0)) {
            if (var3.add(var5) && (!var2.containsKey(var5) || match((String)var2.get(var5), var1, var2, var3))) {
                var2.put(var5, var0);
                return true;
            }
        }

        return false;
    }

    public static Runnable profileButton(Object var0, List<String> var1) {
        if (live != null && var0 instanceof Player var2 && live.enabled()) {
            guard(
                "profile",
                () -> {
                    long var2x = live.catalog
                        .entrySet()
                        .stream()
                        .filter(var1xx -> !var1xx.getValue().header && live.done(var2, var1xx.getKey()))
                        .count();
                    var1.add("§bAchievements  §f" + var2x + " / " + live.total());
                    var1.add("§7Press L to open achievements");
                }
            );
            return () -> {
                var2.closeInventory();
                live.summary(var2);
            };
        } else {
            return null;
        }
    }

    private void wrapCommands() {
        PluginCommand var1 = Objects.requireNonNull(this.core.getCommand("spree"));
        CommandExecutor var2 = var1.getExecutor();
        TabCompleter var3 = var1.getTabCompleter();
        var1.setExecutor(
            (var2x, var3x, var4, var5) -> {
                if (var5.length == 0 || !var5[0].equalsIgnoreCase("achievements")) {
                    return var2.onCommand(var2x, var3x, var4, var5);
                }

                if (var2x instanceof Player var6) {
                    this.summary(var6);
                    return true;
                } else {
                    var2x.sendMessage(
                        "Spree SMP • " + this.total() + " achievements loaded. Use this command in game to view your progress."
                    );
                    return true;
                }
            }
        );
        var1.setTabCompleter(
            (var2x, var3x, var4, var5) -> {
                List var6 = var3 == null ? null : var3.onTabComplete(var2x, var3x, var4, var5);
                if (var5.length == 1) {
                    ArrayList var7 = new ArrayList();
                    if (var6 != null) {
                        var7.addAll(var6);
                    }

                    if ("achievements".startsWith(var5[0].toLowerCase(Locale.ROOT))) {
                        var7.add("achievements");
                    }

                    return var7;
                } else {
                    return var5[0].equalsIgnoreCase("achievements") ? List.of() : var6;
                }
            }
        );
    }

    private void summary(Player var1) {
        // The client fills in its own advancements key, which is L unless the player changed it.
        var1.sendMessage(
            LegacyComponentSerializer.legacySection()
                .deserialize("§9§lSPREE §8| §fPress ")
                .append(Component.keybind("key.advancements", NamedTextColor.AQUA))
                .append(Component.text(" to open achievements.", NamedTextColor.WHITE))
        );
    }

    private static final class Combat {
        final Map<UUID, Long> hurts = new HashMap<>();
        final Map<UUID, Long> kills = new HashMap<>();
        final Map<UUID, Deque<Long>> pops = new HashMap<>();
        SpreeAchievements.Hit last;
        long totem;
        UUID popper;
    }

    private record Hit(
        int tick,
        UUID attacker,
        Entity source,
        DamageType type,
        Material item,
        boolean legendary,
        float fall,
        boolean airborne,
        boolean charging
    ) {
    }

    private record Kill(Player killer, int score, int victimScore) {
    }

    private record Node(
        NamespacedKey key, String group, String name, String description, boolean header, boolean secret, boolean challenge
    ) {
    }
}
