package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.LegendaryExpansion;
import dev.howluma.spreecore.expansion.SpreeGlowPalette;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class SpreeCorePlugin extends JavaPlugin {
    private PlayerDataStore data;
    private StreakManager streaks;
    private LegendaryManager legendaries;
    private ForgeManager forges;
    private EventManager events;
    private MenuManager menus;
    private CoreCommands commands;
    private ConfigEditor settings;
    private ModelData models;
    private StreakIndicators indicators;
    private CombatManager combat;
    private PerkManager perks;
    private CapacityPerk capacity;
    private ProgressionManager progression;
    private FateSigil fate;
    private PrivilegeRules privilegeRules;
    private SpecialistItems specialistItems;
    private TalentEffects talents;
    private QuickHands quickHands;
    private FlameRodTalent flameRod;
    private RodAssistManager rodAssist;
    private TalentFeedback talentFeedback;
    private KillDeathFeedback killDeathFeedback;
    private BukkitTask hudTask;
    private BukkitTask saveTask;
    private BukkitTask flameRodTask;
    private BukkitTask rodAssistTask;
    private int heartbeatCount;

    @Override
    public void onEnable() {
        SaveQueue.open();
        Startup252.trace("Starting SpreeCore initialization (3.115).");
        Startup252.trace("Initialize SpreeAudit239.install");
        SpreeAudit239.install(this);
        Startup252.trace("Initialize SpreeCorePlugin.saveDefaultConfig");
        this.saveDefaultConfig();
        Startup252.trace("Initialize SpreeCorePlugin.migrateLegacySettings");
        this.migrateLegacySettings();
        Season3.boot(this);
        Season3.configure();
        Startup252.trace("Construct ConfigEditor");
        this.settings = new ConfigEditor(this);
        Startup252.trace("Construct ModelData");
        this.models = new ModelData(this);
        Startup252.trace("Construct PlayerDataStore");
        this.data = new PlayerDataStore(this);
        Startup252.trace("Construct PerkManager");
        this.perks = new PerkManager(this);
        Startup252.trace("Construct CapacityPerk");
        this.capacity = new CapacityPerk(this);
        Startup252.trace("Construct FateSigil");
        this.fate = new FateSigil(this);
        Startup252.trace("Construct ProgressionManager");
        this.progression = new ProgressionManager(this);
        PerkManager var10000 = this.perks;
        Startup252.trace("Initialize PerkManager.initializeExisting");
        var10000.initializeExisting();
        Startup252.trace("Construct LegendaryManager");
        this.legendaries = new LegendaryManager(this);
        Startup252.trace("Construct StreakManager");
        this.streaks = new StreakManager(this);
        Startup252.trace("Construct ForgeManager");
        this.forges = new ForgeManager(this);
        Startup252.trace("Construct EventManager");
        this.events = new EventManager(this);
        Startup252.trace("Construct MenuManager");
        this.menus = new MenuManager(this);
        Startup252.trace("Construct CoreCommands");
        this.commands = new CoreCommands(this);
        Startup252.trace("Construct StreakIndicators");
        this.indicators = new StreakIndicators(this);
        Startup252.trace("Construct CombatManager");
        this.combat = new CombatManager(this);
        Startup252.trace("Construct PrivilegeRules");
        this.privilegeRules = new PrivilegeRules(this);
        Startup252.trace("Construct SpecialistItems");
        this.specialistItems = new SpecialistItems(this);
        Startup252.trace("Construct TalentEffects");
        this.talents = new TalentEffects(this);
        Startup252.trace("Construct TalentFeedback");
        this.talentFeedback = new TalentFeedback(this);
        Startup252.trace("Construct KillDeathFeedback");
        this.killDeathFeedback = new KillDeathFeedback(this);
        Startup252.trace("Construct QuickHands");
        this.quickHands = new QuickHands(this);
        Startup252.trace("Construct FlameRodTalent");
        this.flameRod = new FlameRodTalent(this);
        Startup252.trace("Construct RodAssistManager");
        this.rodAssist = new RodAssistManager(this);
        Bukkit.getPluginManager().registerEvents(this.streaks, this);
        Bukkit.getPluginManager().registerEvents(this.legendaries, this);
        Bukkit.getPluginManager().registerEvents(this.forges, this);
        Bukkit.getPluginManager().registerEvents(this.events, this);
        Bukkit.getPluginManager().registerEvents(this.menus, this);
        Bukkit.getPluginManager().registerEvents(this.indicators, this);
        Bukkit.getPluginManager().registerEvents(this.combat, this);
        PluginManager var5 = Bukkit.getPluginManager();
        Startup252.trace("Construct ShieldHitFeedback");
        var5.registerEvents(new ShieldHitFeedback(this), this);
        Bukkit.getPluginManager().registerEvents(new SpearArmorWear(), this);
        Bukkit.getPluginManager().registerEvents(this.perks, this);
        Bukkit.getPluginManager().registerEvents(this.capacity, this);
        Bukkit.getPluginManager().registerEvents(this.fate, this);
        Bukkit.getPluginManager().registerEvents(this.privilegeRules, this);
        Bukkit.getPluginManager().registerEvents(this.specialistItems, this);
        Bukkit.getPluginManager().registerEvents(this.talents, this);
        Bukkit.getPluginManager().registerEvents(this.talentFeedback, this);
        Bukkit.getPluginManager().registerEvents(this.quickHands, this);
        Bukkit.getPluginManager().registerEvents(this.flameRod, this);
        Bukkit.getPluginManager().registerEvents(this.rodAssist, this);

        for (String command : new String[]{"spree", "spreeadmin", "legendary"}) {
            Startup252.trace("Initialize SpreeCorePlugin.getCommand");
            Objects.requireNonNull(this.getCommand(command), "Missing command " + command).setExecutor(this.commands);
            Startup252.trace("Initialize SpreeCorePlugin.getCommand");
            Objects.requireNonNull(this.getCommand(command)).setTabCompleter(this.commands);
        }

        ForgeManager var6 = this.forges;
        Startup252.trace("Initialize ForgeManager.registerRecipes");
        var6.registerRecipes();
        FateSigil var7 = this.fate;
        Startup252.trace("Initialize FateSigil.registerRecipe");
        var7.registerRecipe();
        TalentEffects var8 = this.talents;
        Startup252.trace("Initialize TalentEffects.registerRecipes");
        var8.registerRecipes();
        TrimCopy.register();
        Bukkit.getScheduler().runTaskTimer(this, this::heartbeat, 20L, 20L);
        this.flameRodTask = Bukkit.getScheduler().runTaskTimer(this, this.flameRod::tick, 1L, 2L);
        this.rodAssistTask = Bukkit.getScheduler().runTaskTimer(this, this.rodAssist::tick, 1L, 1L);
        Startup252.trace("Initialize SpreeCorePlugin.scheduleConfigurableTasks");
        this.scheduleConfigurableTasks();
        Startup252.trace("Initialize SpreeCorePlugin.warnIfLegacySpreeScriptPresent");
        this.warnIfLegacyKillstreakScriptPresent();
        Startup252.trace("Initialize SpreeCorePlugin.getLogger");
        this.getLogger().info("Core listeners and tasks registered; initializing remaining integrations.");
        Startup252.trace("Initialize CartDebufferIntegration.install");
        CartDebufferIntegration.install(this);
        CartCrossbow.install(this);
        Startup252.trace("Initialize DeathSounds.install");
        DeathSounds.install(this);
        Startup252.trace("Initialize StormbreakerTierBridge.start");
        StormbreakerTierBridge.start(this);
        Startup252.trace("Initialize PracticeKillBridge.start");
        PracticeKillBridge.start(this);
        Startup252.trace("Initialize LegendaryDropGlow1845.start");
        LegendaryDropGlow1845.start(this);
        Startup252.trace("Initialize DevWeapon.start");
        DevWeapon.start(this);
        Startup252.trace("Initialize Aquafier1857.start");
        Aquafier1857.start(this);
        Startup252.trace("Initialize SpreeFix1866.install");
        SpreeFix1866.install(this);
        Startup252.trace("Initialize FinalLegendaries1868.start");
        FinalLegendaries1868.start(this);
        Startup252.trace("Initialize SpreeUi20.install");
        SpreeUi20.install(this);
        Startup252.trace("Initialize SpreeUpdate206.install");
        SpreeUpdate206.install(this);
        Startup252.trace("Initialize expansion/LegendaryExpansion.install");
        LegendaryExpansion.install(this);
        Startup252.trace("Initialize LegendaryCombat216.install");
        LegendaryCombat216.install(this);
        Startup252.trace("Initialize SpreeUpdate220.install");
        SpreeUpdate220.install(this);
        Startup252.trace("Initialize SpearTntAssist.install");
        SpearTntAssist.install(this);
        Startup252.trace("Initialize WindTntAssist.install");
        WindTntAssist.install(this);
        Startup252.trace("Initialize RodCombat333.install");
        RodCombat333.install(this);
        Startup252.trace("Initialize SpreeCorePlugin.getConfig");
        double var9 = this.getConfig().getDouble("spree.base-attack-damage", 2.0);
        Startup252.trace("Initialize CombatTuning241.applyOnline");
        CombatTuning241.applyOnline(var9);
        Startup252.trace("Initialize LegendaryRework242.install");
        LegendaryRework242.install(this);
        Startup252.trace("Initialize SpreeStorage243.install");
        SpreeStorage243.install(this);
        Startup252.trace("Initialize MaceShort245.install");
        MaceShort245.install(this);
        Startup252.trace("Initialize TntBurst247.install");
        TntBurst247.install(this);
        Startup252.defer(this);
        Startup252.trace("CORE STARTUP COMPLETE - SpreeCore 3.0.0-dev10.");
        DragonEvent254.install(this);
        DragonEgg261.install(this);
        Season3.install(this);
        LegendaryIdentity.install(this);
        CombatExtensions.install(this);
        SpreeAchievements.install(this);
        TalentStatus.install(this);
        GoldenAppleWeakness.install(this);
        Onslaught.install(this);
        SpreeLore.install(this);
        SeasonLaunch.install(this);
        UpgradePool.install(this);
        ReturnedUpgrades.install(this);
        WanderingTraders.install(this);
        VillagerProtection.install(this);
        HappyGhastClaims.install(this);
        SaplingPulses.install(this);
        KingOfTheHill.install(this);
        NoArmorProtection.install(this);
        AdminAlerts.install(this);
        ContainerHistory.install(this);
        SpreeItemText.install(this);
        EnchantTable.install(this);
        SpreeHelp.install(this);
    }

    private void warnIfLegacyKillstreakScriptPresent() {
        if (Bukkit.getPluginManager().isPluginEnabled("Skript")) {
            Path scripts = this.getDataFolder().getParentFile().toPath().resolve("Skript").resolve("scripts");
            if (Files.isDirectory(scripts)) {
                try (Stream<Path> paths = Files.walk(scripts, 3)) {
                    boolean found = paths.anyMatch(
                        path -> Files.isRegularFile(path) && path.getFileName().toString().equalsIgnoreCase("spree.sk")
                    );
                    if (found) {
                        this.getLogger()
                            .warning(
                                "[DeathGuard] A legacy killstreak.sk script is present and Skript is enabled. Verify that this script is NOT loaded alongside SpreeCore's killstreak handler. It can apply an independent second death penalty. This warning does not modify Skript."
                            );
                    }
                } catch (IOException ex) {
                    this.getLogger().fine("Cannot inspect legacy Skript scripts directory: " + ex.getMessage());
                }
            }
        }
    }

    private void heartbeat() {
        this.heartbeatCount++;
        this.events.tick();
        this.privilegeRules.tick();
        this.specialistItems.tick();
        this.talents.tick();
        this.forges.tick();
        this.legendaries.tick();
        if (this.heartbeatCount % 4 == 0) {
            this.streaks.refreshOnline();
        }

        if (this.heartbeatCount % 10 == 0) {
            this.legendaries.syncBloodsBane();
            this.indicators.refreshOnline();
        }

        PublicLegendaryCatalog.tick(this);
        Season3.heartbeat();
        UpgradePool.tick();
    }

    private void scheduleConfigurableTasks() {
        if (this.hudTask != null) {
            this.hudTask.cancel();
        }

        if (this.saveTask != null) {
            this.saveTask.cancel();
        }

        long hudInterval = Math.max(10L, this.getConfig().getLong("general.actionbar-interval-ticks", 40L));
        long saveInterval = 20L * Math.max(30L, this.getConfig().getLong("general.save-interval-seconds", 120L));
        this.hudTask = Bukkit.getScheduler().runTaskTimer(this, this.streaks::renderHud, hudInterval, hudInterval);
        this.saveTask = Bukkit.getScheduler().runTaskTimer(this, this.data::save, saveInterval, saveInterval);
    }

    @Override
    public void onDisable() {
        try {
            KingOfTheHill.shutdown();
            ContainerHistory.shutdown();
            WanderingTraders.shutdown();
            SeasonLaunch.shutdown();
            SpreeHelp.remove();
            TalentStatus.shutdown();
            CombatExtensions.shutdown();
            Season3.shutdown();
            DragonEvent254.shutdown(this);
            DragonEgg261.shutdown(this);
            Recovery251.features_shutdown(this);
            RodCombat333.shutdown();
            WindTntAssist.shutdown();
            SpearTntAssist.shutdown();
            SpreeUpdate220.stop(this);
            LegendaryCombat216.clear();
            PublicLegendaryCatalog.shutdown(this);
            SpreeLore.shutdown();
            SpreeUpdate206.shutdown(this);
            SpreeUi20.shutdown();
            FinalLegendaries1868.stop();
            Aquafier1857.stop();
            DevWeapon.stop();
            TundraMotionFix.clearAll();
            StormbreakerTierBridge.stop();
            BloodsBaneTierBridge.clearAll();
            FrostbiteBridge.clearAll();
            BloodButcherTierBridge.clearActiveHealth(this);
            if (this.hudTask != null) {
                this.hudTask.cancel();
            }

            if (this.saveTask != null) {
                this.saveTask.cancel();
            }

            if (this.forges != null) {
                this.forges.shutdown();
            }

            if (this.events != null) {
                this.events.shutdown();
            }

            if (this.indicators != null) {
                this.indicators.shutdown();
            }

            if (this.streaks != null) {
                this.streaks.shutdown();
            }

            if (this.perks != null) {
                this.perks.shutdown();
            }

            if (this.capacity != null) {
                this.capacity.shutdown();
            }

            if (this.talents != null) {
                this.talents.shutdown();
            }

            if (this.talentFeedback != null) {
                this.talentFeedback.shutdown();
            }

            if (this.quickHands != null) {
                this.quickHands.shutdown();
            }

            if (this.flameRodTask != null) {
                this.flameRodTask.cancel();
            }

            if (this.rodAssistTask != null) {
                this.rodAssistTask.cancel();
            }

            if (this.rodAssist != null) {
                this.rodAssist.shutdown();
            }

            if (this.flameRod != null) {
                this.flameRod.shutdown();
            }

            if (this.specialistItems != null) {
                this.specialistItems.shutdown();
            }

            if (this.data != null) {
                this.data.save();
            }

            PracticeKillBridge.stop();
            LegendaryDropGlow1845.stop();
            LegendaryExpansion.shutdown(this);
        } finally {
            SaveQueue.close();
        }
    }

    public PlayerDataStore data() {
        return this.data;
    }

    public StreakManager streaks() {
        return this.streaks;
    }

    public LegendaryManager legendaries() {
        return this.legendaries;
    }

    public ForgeManager forges() {
        return this.forges;
    }

    public EventManager events() {
        return this.events;
    }

    public MenuManager menus() {
        return this.menus;
    }

    public ConfigEditor settings() {
        return this.settings;
    }

    public ModelData models() {
        return this.models;
    }

    public StreakIndicators indicators() {
        return this.indicators;
    }

    public CombatManager combat() {
        return this.combat;
    }

    public PerkManager perks() {
        return this.perks;
    }

    public CapacityPerk capacity() {
        return this.capacity;
    }

    public ProgressionManager progression() {
        return this.progression;
    }

    public FateSigil fate() {
        return this.fate;
    }

    public PrivilegeRules privilegeRules() {
        return this.privilegeRules;
    }

    public SpecialistItems specialistItems() {
        return this.specialistItems;
    }

    public TalentEffects talents() {
        return this.talents;
    }

    public TalentFeedback talentFeedback() {
        return this.talentFeedback;
    }

    public QuickHands quickHands() {
        return this.quickHands;
    }

    public FlameRodTalent flameRod() {
        return this.flameRod;
    }

    public RodAssistManager rodAssist() {
        return this.rodAssist;
    }

    public KillDeathFeedback killDeathFeedback() {
        return this.killDeathFeedback;
    }

    public String prefix() {
        return this.getConfig().getString("general.prefix", "&9&lSPREE &8| &f");
    }

    public void applySettingChange(String path) {
        if (path.equals("general.actionbar-interval-ticks") || path.equals("general.save-interval-seconds")) {
            this.scheduleConfigurableTasks();
        }

        if (path.startsWith("spree.")
            || path.startsWith("events.juggernaut.")
            || path.startsWith("privileges.")
            || path.startsWith("talents.")) {
            this.streaks.refreshOnline();
        }

        if (path.startsWith("display.streak-indicators.") || path.equals("internal.disabled-glow-level")) {
            this.indicators.refreshOnline();
        }

        if (path.equals(SpreeStorage243.ANYWHERE)) {
            SpreeItemText.changed(this);
        }

        if (path.startsWith("wandering-traders.")) {
            WanderingTraders.refresh();
        }

        if (path.startsWith("perks.")) {
            this.perks.initializeExisting();

            for (Player player : Bukkit.getOnlinePlayers()) {
                this.perks.refresh(player);
            }
        }

        if (path.startsWith("privileges.")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                this.privilegeRules.enforce(player);
            }
        }

        if (path.startsWith("resource-pack.")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                this.legendaries.migrate(player);
            }
        }

        if (path.startsWith("fate-sigil.")
            || path.equals("resource-pack.enabled")
            || path.equals("resource-pack.models.fate-sigil")) {
            this.fate.registerRecipe();
        }

        if (path.equals("legendary.crafting-enabled") || path.startsWith("legendary.forging.")) {
            this.forges.registerRecipes();
        }

        if (path.startsWith("legendary.weapons.bloodsbane.")) {
            this.legendaries.syncBloodsBane();
        }

        SpreeUpdate206.settingChanged(this, path);
    }

    private void migrateLegacySettings() {
        if (FateSigil.migrateOldRecipe(this.getConfig())
            | SpreeGlowPalette.migrate(this.getConfig())
            | BaseDamage352.migrate(this.getConfig())
            | LegendaryUnlocks.migrate(this.getConfig())
            | SpreeStorage243.migrate(this.getConfig())
            | KillCooldown.migrate(this.getConfig())
            | DeathPenalty.migrate(this.getConfig())) {
            this.saveConfig();
        }
    }

    public void reloadSpreeConfiguration() {
        this.reloadConfig();
        this.migrateLegacySettings();
        Season3.configure();
        UpgradePool.configure();
        this.scheduleConfigurableTasks();
        this.forges.registerRecipes();
        this.fate.registerRecipe();
        this.talents.registerRecipes();
        TrimCopy.register();

        for (Player player : Bukkit.getOnlinePlayers()) {
            this.legendaries.migrate(player);
        }

        this.perks.initializeExisting();
        this.streaks.refreshOnline();
        this.indicators.refreshOnline();
        this.legendaries.syncBloodsBane();
        SpreeUpdate206.reload(this);
        SpreeItemText.changed(this);
        SpreeHelp.reload();
        Recovery251.features_reload(this);
    }
}
