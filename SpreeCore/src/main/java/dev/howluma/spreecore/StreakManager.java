package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class StreakManager implements Listener {
    private final SpreeCorePlugin plugin;
    private final NamespacedKey tokenOwner;
    private final NamespacedKey tokenValue;
    private final NamespacedKey tokenSerial;
    private final NamespacedKey spreeConsumable;
    private final Map<UUID, Integer> lastSpreeItemTick = new HashMap<>();
    private final Map<UUID, Long> tokenWarnings = new HashMap<>();
    private final DeathLifeGuard deathGuard = new DeathLifeGuard();
    private final MilestoneEffects milestones;
    private static final Pattern LEGACY_WORTH = Pattern.compile("Worth:\\s*\\+(\\d+)");
    private static final Pattern LEGACY_OWNER = Pattern.compile("Owner ID:\\s*([0-9a-fA-F-]{36})");

    StreakManager(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.milestones = new MilestoneEffects(plugin);
        this.tokenOwner = new NamespacedKey(plugin, "token_owner");
        this.tokenValue = new NamespacedKey(plugin, "token_value");
        this.tokenSerial = new NamespacedKey(plugin, "token_serial");
        this.spreeConsumable = new NamespacedKey(plugin, "spree_consumable");
    }

    private FileConfiguration c() {
        return this.plugin.getConfig();
    }

    public PlayerDataStore.Profile get(Player player) {
        PlayerDataStore.Profile var10000 = this.plugin.data().get(player);
        Season3.clampProfile(var10000);
        return var10000;
    }

    public int streak(OfflinePlayer player) {
        return SeasonProgress.level(this.plugin.data().get(player).streak);
    }

    public int cap() {
        return 15;
    }

    public int progressionCap() {
        return 15;
    }

    public String display(int var1) {
        return Season3.display(var1);
    }

    private boolean frozen() {
        return this.plugin.events() != null && this.plugin.events().freezeActive();
    }

    public void adminOverrideStreak(UUID id, int amount) {
        this.setStreakInternal(id, amount, false, true);
    }

    public void setStreak(UUID id, int amount, boolean admin) {
        this.setStreakInternal(id, amount, admin, admin);
    }

    private void setStreakInternal(UUID id, int amount, boolean admin, boolean bypassFreeze) {
        if (!PracticeBuilds.blocksLevel()) {
            if (!StreakFreezeMath.blocksAutomaticChange(this.frozen(), bypassFreeze)) {
                PlayerDataStore.Profile p = this.plugin.data().get(id);
                int newStreak = SpreeMath.clamp(amount, this.cap());
                if (admin) {
                    newStreak = Math.max(0, newStreak);
                }

                int var14 = SpreeFix1866.previousMilestone(p);
                int old = p.streak;
                SpreeAudit239.assign(p, newStreak);
                this.plugin.data().dirty();
                if (newStreak > p.best) {
                    p.best = newStreak;
                    Player online = Bukkit.getPlayer(id);
                    if (online != null && newStreak >= 5 && newStreak != old) {
                        Text.send(online, "&9&lNEW PERSONAL BEST &f" + newStreak + " Spree!");
                    }
                }

                List<PerkManager.Award> newPerks = this.plugin.perks().ensureRolls(p);
                this.plugin.data().dirty();
                Player online = Bukkit.getPlayer(id);
                if (online != null && newStreak > old) {
                    List<String> gainedPerks = new ArrayList<>();

                    for (int level = Math.max(1, Math.min(this.progressionCap(), var14) + 1);
                        level <= Math.min(this.progressionCap(), newStreak);
                        level++
                    ) {
                        if (PerkMath.isPerkMilestone(level)) {
                            String perk = p.perkRolls.get(level);
                            PerkType type = PerkType.fromId(perk);
                            if (type != null) {
                                gainedPerks.add("&f" + type.display + " &8(level " + level + ")");
                            }
                        }
                    }

                    if (!gainedPerks.isEmpty()) {
                        Text.send(online, this.plugin.prefix() + "&9Perk gained: &f" + String.join("&7, ", gainedPerks));
                    }

                    this.plugin.progression().notifyMilestones(online, var14, newStreak);
                }

                if (online != null) {
                    if (!online.isDead()) {
                        this.update(online);
                    }

                    this.tabName(online);
                }

                if (online != null) {
                    SpreeLore.spreeChanged(online, old, newStreak);
                }

                this.plugin.legendaries().queueBloodsBaneSync();
            }
        }
    }

    public void addStreak(Player player, int gain) {
        if (!this.frozen()) {
            this.setStreak(player.getUniqueId(), SpreeMath.applyKill(this.streak(player), gain, this.cap()), false);
        }
    }

    public void tabName(Player player) {
        this.plugin.indicators().refreshPlayer(player);
    }

    public void update(Player player) {
        CombatTuning241.applyPlayerDamage(player, this.c().getDouble("spree.base-attack-damage", 2.0));
        int streak = this.streak(player);
        double desired = SpreeMath.maxHealthPoints(
            streak,
            this.c().getDouble("spree.base-health-hearts", 10.0),
            this.c().getDouble("spree.health-per-level-hearts", 0.5)
        );
        if (this.plugin.events() != null && this.plugin.events().isJuggernaut(player)) {
            desired = Math.min(1024.0, desired + 2.0 * this.c().getDouble("events.juggernaut.bonus-hearts", 10.0));
        }

        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        if (attribute != null && Math.abs(attribute.getBaseValue() - desired) > 0.01) {
            double oldMax = attribute.getValue();
            attribute.setBaseValue(desired);
            double newMax = attribute.getValue();
            if (newMax > oldMax) {
                player.setHealth(Math.min(newMax, player.getHealth() + (newMax - oldMax)));
            } else if (player.getHealth() > newMax) {
                player.setHealth(Math.max(1.0, newMax));
            }
        }

        boolean eventGlow = this.plugin.events() != null && this.plugin.events().isJuggernaut(player)
            || this.plugin.forges() != null && this.plugin.forges().isForging(player);
        this.milestones.refresh(player, streak, eventGlow);
        this.plugin.perks().refresh(player);
        this.plugin.talents().refresh(player);
        Season3.refresh(player);
    }

    public void refreshOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            DeathSafety221.rearm(this.deathGuard, player);
            this.update(player);
        }
    }

    public void renderHud() {
        SpreeUi20.flushHud();
    }

    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.milestones.clear(player);
        }

        this.deathGuard.shutdown();
    }

    public int migrateTokenModels(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        int changed = 0;

        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item != null && item.getType() == Material.HEART_OF_THE_SEA && item.hasItemMeta()) {
                ItemMeta meta = item.getItemMeta();
                boolean owned = meta.getPersistentDataContainer().has(this.spreeConsumable, PersistentDataType.BYTE)
                    || meta.getPersistentDataContainer().has(this.tokenOwner, PersistentDataType.STRING);
                if (owned && this.plugin.models().token(meta)) {
                    item.setItemMeta(meta);
                    contents[slot] = item;
                    changed++;
                }
            }
        }

        if (changed > 0) {
            player.getInventory().setContents(contents);
        }

        TooltipFrameBridge.refresh(this, player);
        SpreeItemText.joined(this.plugin, player);
        return changed;
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        this.deathGuard.join(player.getUniqueId(), player.isDead());
        this.plugin.data().get(player);
        Bukkit.getScheduler()
            .runTaskLater(
                this.plugin,
                () -> {
                    if (player.isOnline()) {
                        this.update(player);
                        this.tabName(player);
                        if (!this.get(player).retiredTalentMilestones.isEmpty()) {
                            Text.send(
                                player,
                                this.plugin.prefix()
                                    + "&bIndustrious was retired. &7Your earned major slot(s) "
                                    + this.get(player).retiredTalentMilestones
                                    + " can be reselected &afor free &7in &9/spree&7."
                            );
                        }

                        this.plugin.legendaries().migrate(player);
                        this.migrateTokenModels(player);
                        if (this.streak(player) >= this.c().getInt("general.announce-joining-streak", 10)) {
                            Bukkit.broadcastMessage(
                                Text.c(
                                    this.plugin.prefix()
                                        + "&f"
                                        + player.getName()
                                        + " &7joined on a "
                                        + this.plugin.indicators().streakColor(this.streak(player))
                                        + this.streak(player)
                                        + " &7Spree!"
                                )
                            );
                        }
                    }
                },
                2L
            );
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        this.deathGuard.respawn(player.getUniqueId());
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (player.isOnline() && !player.isDead()) {
                this.update(player);
            }
        }, 2L);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        FrostbiteBridge.onQuit(event);
        this.tokenWarnings.remove(event.getPlayer().getUniqueId());
        this.lastSpreeItemTick.remove(event.getPlayer().getUniqueId());
        this.milestones.clear(event.getPlayer());
        this.plugin.data().dirty();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void death(PlayerDeathEvent var1) {
        Player var2 = var1.getEntity();
        PlayerDataStore.Profile var3 = this.get(var2);
        DeathLifeGuard.Snapshot var4 = this.deathGuard
            .begin(var2.getUniqueId(), var3.streak, Bukkit.getCurrentTick(), System.currentTimeMillis());
        if (var4 == null) {
            if (this.deathGuard.firstDuplicate(var2.getUniqueId())
                && this.c().getBoolean("spree.death-processing.warn-duplicate-events", true)) {
                DeathLifeGuard.Snapshot var11 = this.deathGuard.snapshot(var2.getUniqueId());
                EntityDamageEvent var12 = var2.getLastDamageCause();
                String var15 = var12 == null ? "UNKNOWN" : var12.getCause().name();
                String var17 = var12 instanceof EntityDamageByEntityEvent var20 ? var20.getDamager().getType().name() : "none";
                this.plugin
                    .getLogger()
                    .warning(
                        "[DeathGuard] Ignored duplicate player death for "
                            + var2.getName()
                            + ". Initial Spree="
                            + (var11 == null ? "?" : var11.streakBeforeDeath())
                            + ", current Spree="
                            + var3.streak
                            + ", first tick="
                            + (var11 == null ? "?" : var11.tick())
                            + ", duplicate tick="
                            + Bukkit.getCurrentTick()
                            + ", final damage="
                            + var15
                            + ", source="
                            + var17
                            + ". Check for another active Spree Skript/plugin if Spree changes more than once."
                    );
            }
        } else {
            int var5 = var4.streakBeforeDeath();
            SpreeUpdate220.markDeath(var2);
            Player var6 = DeathSafety221.killer(this.plugin, var2);
            DeathSafety221.clearVictim(this.plugin, var2);
            if (var2.equals(var6)) {
                var6 = null;
            }

            if (var6 != null) {
                AdminAlerts.kill(var6, var2);
            }

            SpreeCorePlugin var10001 = this.plugin;
            var3.lastCraftedLoss = 0;
            long now = System.currentTimeMillis();
            boolean naked = NoArmorProtection.protects(var2, var3, NoArmorProtection.seconds(this.c()), now);
            boolean diedBefore = RecentDeath.active(var3, RecentDeath.minutes(this.c()), now);
            boolean safe = RecentDeath.active(var3, RecentDeath.safeMinutes(this.c()), now);
            boolean keepsSpree = naked || safe;
            DeathSafety221.apply(this, var10001, var2, var6, var5, keepsSpree);
            DeathSafety221.feedback(this.plugin, var2);
            var3.deaths++;
            long protectedMinutes = RecentDeath.minutes(this.c());
            boolean antiFarm = this.c().getBoolean("spree.anti-farm.enabled", true);
            boolean recentlyDied = var6 != null && antiFarm && diedBefore;
            // These two rules work without telling anyone.
            boolean silent = var3.givesNoSpree
                || antiFarm && naked;
            var3.lastDeath = now;
            if (this.c().getBoolean("spree.death-processing.log-transitions", false)) {
                EntityDamageEvent var7 = var2.getLastDamageCause();
                String var8 = var7 == null ? "UNKNOWN" : var7.getCause().name();
                String var9 = var7 instanceof EntityDamageByEntityEvent var10 ? var10.getDamager().getType().name() : "none";
                this.plugin
                    .getLogger()
                    .info(
                        "[DeathGuard] Death "
                            + var2.getName()
                            + " tick="
                            + var4.tick()
                            + " score-before="
                            + var5
                            + " cause="
                            + var8
                            + " source="
                            + var9
                            + " credited-killer="
                            + (var6 == null ? "none" : var6.getName())
                    );
            }

            if (this.frozen()) {
                if (var6 != null) {
                    PlayerDataStore.Profile var14 = this.get(var6);
                    var14.kills++;
                    var14.deathsWithoutKill = 0;
                    this.plugin.killDeathFeedback().onCreditedKill(var6, var2, false);
                    Text.action(var6, "&b❄ Spree frozen &7- &fNo Spree gained");
                }

                this.plugin.data().dirty();
                Text.send(
                    var2,
                    this.plugin.prefix() + "&b❄ Spree Freeze active! &7Your " + this.display(var5) + " &7Spree was preserved."
                );
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (var2.isOnline() && !var2.isDead()) {
                        this.update(var2);
                    }
                }, 2L);
            } else {
                if (var5 > 0 && !keepsSpree) {
                    var3.ended++;
                }

                this.plugin.data().dirty();
                if (var6 == null) {
                    // A death that costs nothing drops nothing, or Spree would come from nowhere.
                    if (var5 > 0 && !keepsSpree && !var3.givesNoSpree) {
                        this.dropToken(var2, 1);
                    }

                    if (var5 == 0) {
                        Text.send(var2, this.plugin.prefix() + "&7Your Spree is already 0.");
                    } else if (!keepsSpree) {
                        Text.send(
                            var2,
                            this.plugin.prefix() + "&7Natural death: your Spree is now " + this.display(this.streak(var2))
                        );
                    }
                } else {
                    PlayerDataStore.Profile var13 = this.get(var6);
                    var13.kills++;
                    var13.deathsWithoutKill = 0;
                    boolean var16 = !silent && !recentlyDied && this.eligibleKill(var13, var2.getUniqueId(), var5);
                    int var18 = 0;
                    if (var16) {
                        var18 = Math.min(1, 15 - SeasonProgress.level(var13.streak));
                        SpreeAchievements.eligible(var1, var6, var5);
                        awardKillOrDrop19(this, var6, var18, var2, var5);
                        this.plugin.talents().onEligibleKill(var6);
                        Text.send(var6, killRewardMessage19(this.plugin.prefix(), var18, var2.getName()));
                        if (var18 == 0) {
                            Text.send(var6, SpreeLore.chat(SpreeLore.KILL_AT_LIMIT));
                        } else {
                            SpreeLore.spreeTaken(var6, var2);
                        }
                    } else if (recentlyDied && !silent) {
                        Text.action(var6, "&cNo Spree: &f" + var2.getName() + " &calready died in the past " + protectedMinutes + " minutes");
                    } else if (!silent) {
                        Text.action(var6, "&cNo Spree earned (anti-farm protection)");
                    }

                    if (this.plugin.events() != null) {
                        this.plugin.events().handleKill(var6, var2, var16);
                    }

                    this.plugin.data().dirty();
                    this.plugin.killDeathFeedback().onCreditedKill(var6, var2, var16);
                }

                if (keepsSpree && var5 > 0) {
                    Text.send(
                        var2,
                        this.plugin.prefix() + "&7You kept your " + this.display(var5) + " &7Spree"
                            + (safe ? ", because you died less than " + RecentDeath.safeMinutes(this.c()) + " minutes ago." : ".")
                    );
                }

                // Deaths without armor and deaths soon after another one do not count towards losing upgrades.
                if (!naked && !diedBefore) {
                    DeathPenalty.death(var2, var3, this.c(), var6 != null);
                }

                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (var2.isOnline() && !var2.isDead()) {
                        this.update(var2);
                    }
                }, 2L);
            }
        }
    }

    private boolean eligibleKill(PlayerDataStore.Profile killer, UUID victim, int oldStreak) {
        oldStreak = Math.max(0, oldStreak);
        if (!this.c().getBoolean("spree.anti-farm.enabled", true)) {
            return true;
        }

        if (oldStreak < 0 && this.c().getBoolean("spree.anti-farm.block-rewards-for-fractured-victim", true)) {
            return false;
        }

        long now = System.currentTimeMillis();
        long cooldown = Math.max(0L, this.c().getLong(KillCooldown.PATH, KillCooldown.SECONDS)) * 1000L;
        killer.recentVictims.entrySet().removeIf(entry -> now - entry.getValue() > cooldown);
        Long previous = killer.recentVictims.get(victim);
        if (previous != null && now - previous < cooldown) {
            return false;
        }

        killer.recentVictims.put(victim, now);
        this.plugin.data().dirty();
        return true;
    }

    public boolean isSpreeItem(ItemStack item) {
        return item != null
            && item.getType() == Material.HEART_OF_THE_SEA
            && item.hasItemMeta()
            && item.getItemMeta().getPersistentDataContainer().has(this.spreeConsumable, PersistentDataType.BYTE);
    }

    public ItemStack createSpreeItem(int amount) {
        if (amount >= 1 && amount <= 64) {
            ItemStack item = new ItemStack(Material.HEART_OF_THE_SEA, amount);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(Text.c("&9⚔ &9&lSpree"));
            meta.getPersistentDataContainer().set(this.spreeConsumable, PersistentDataType.BYTE, (byte)1);
            this.plugin.models().token(meta);
            SpreeItemText.apply(meta, SpreeItemText.SPREE);
            item.setItemMeta(meta);
            return item;
        } else {
            throw new IllegalArgumentException("Amount must be 1-64");
        }
    }

    public void giveSpreeItem(Player player, int amount) {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(this.createSpreeItem(amount));

        for (ItemStack item : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), item);
        }
    }

    public StreakManager.WithdrawalResult withdrawSpree(Player var1, int var2) {
        if (this.frozen()) {
            return new StreakManager.WithdrawalResult(
                false,
                "Spree Freeze is active for "
                    + this.plugin.events().freezeRemainingText()
                    + ". You cannot withdraw Spree points during the freeze.",
                0,
                this.streak(var1)
            );
        } else {
            int var3 = this.streak(var1);
            if (this.get(var1).givesNoSpree) {
                return new StreakManager.WithdrawalResult(false, "You cannot withdraw Spree.", 0, var3);
            } else if (var3 <= 0) {
                return new StreakManager.WithdrawalResult(false, "You need a positive Spree to withdraw Spree.", 0, var3);
            } else {
                return var2 > 0 && var2 <= var3
                    ? CraftedBalance243.withdraw(this.plugin, this, var1, var2, var3)
                    : new StreakManager.WithdrawalResult(false, "Withdraw between 1 and " + var3 + " Spree.", 0, var3);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void useSpreeItem(PlayerInteractEvent event) {
        if (!SpreeUpdate220.handleCrafted(event, this.lastSpreeItemTick)) {
            SpreeItemFix1851.normalizeHand(this, event);
            Action action = event.getAction();
            if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
                EquipmentSlot hand = event.getHand();
                if (hand != null) {
                    ItemStack item = hand == EquipmentSlot.HAND
                        ? event.getPlayer().getInventory().getItemInMainHand()
                        : event.getPlayer().getInventory().getItemInOffHand();
                    if (this.isSpreeItem(item)) {
                        event.setCancelled(true);
                        Player player = event.getPlayer();
                        if (this.frozen()) {
                            Text.action(player, "&b❄ Spree frozen &7- &fItem kept; no gain");
                        } else {
                            int tick = player.getTicksLived();
                            if (this.lastSpreeItemTick.getOrDefault(player.getUniqueId(), -1) != tick) {
                                this.lastSpreeItemTick.put(player.getUniqueId(), tick);
                                if (this.streak(player) >= this.cap()) {
                                    Text.action(player, "&cMaximum supported Spree reached.");
                                } else {
                                    ItemStack remaining = item.clone();
                                    if (remaining.getAmount() == 1) {
                                        remaining = new ItemStack(Material.AIR);
                                    } else {
                                        remaining.setAmount(remaining.getAmount() - 1);
                                    }

                                    if (hand == EquipmentSlot.HAND) {
                                        player.getInventory().setItemInMainHand(remaining);
                                    } else {
                                        player.getInventory().setItemInOffHand(remaining);
                                    }

                                    SpreeItemFix1851.redeemOne(this, player, 1);
                                    Text.send(player, this.plugin.prefix() + "&9&l+1 Spree &7from Spree!");
                                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 1.25F);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void dropToken(Player var1, int var2) {
        if (Season3.allowDrop(var1, var2)) {
            CraftedBalance243.drop(this.plugin, this, var1, var2);
        }
    }

    private StreakManager.Token token(ItemStack stack) {
        if (stack != null && stack.getType() != Material.AIR && stack.hasItemMeta()) {
            ItemMeta meta = stack.getItemMeta();
            String owner = meta.getPersistentDataContainer().get(this.tokenOwner, PersistentDataType.STRING);
            Integer value = meta.getPersistentDataContainer().get(this.tokenValue, PersistentDataType.INTEGER);
            if (owner != null && value != null) {
                try {
                    return value > 0 && value <= this.cap() ? new StreakManager.Token(UUID.fromString(owner), value) : null;
                } catch (IllegalArgumentException ignored) {
                    return null;
                }
            } else {
                if (stack.getType() != Material.HEART_OF_THE_SEA && stack.getType() != Material.NETHERITE_SCRAP) {
                    return null;
                }

                if (meta.getLore() == null) {
                    return null;
                }

                String lore = String.join(" ", meta.getLore().stream().map(ChatColor::stripColor).toList());
                if (!lore.contains("Spree Token")) {
                    return null;
                }

                Matcher m1 = LEGACY_WORTH.matcher(lore);
                Matcher m2 = LEGACY_OWNER.matcher(lore);
                if (m1.find() && m2.find()) {
                    try {
                        return new StreakManager.Token(UUID.fromString(m2.group(1)), Integer.parseInt(m1.group(1)));
                    } catch (IllegalArgumentException ex) {
                        return null;
                    }
                } else {
                    return null;
                }
            }
        } else {
            return null;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void pickup(EntityPickupItemEvent var1) {
        SpreeItemFix1851.onPickup(this, var1);
    }

    public void spree220$deathIfUnprocessed(PlayerDeathEvent var1) {
        if (this.deathGuard.snapshot(var1.getEntity().getUniqueId()) == null) {
            this.death(var1);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void spree221$rearmOnDamage(EntityDamageEvent var1) {
        DeathSafety221.damage(this.deathGuard, var1);
    }

    private static void awardKillOrDrop19(StreakManager var0, Player var1, int var2, Player var3, int var4) {
        if (var2 == 0) {
            var0.dropToken(var3, 1);
            EnderSpreeBank.capSigil(var0.plugin, var3);
        } else {
            SpreeAudit239.awardKill(var0, var1, var2, var3, var4);
        }
    }

    private static String killRewardMessage19(String var0, int var1, String var2) {
        return var1 == 0
            ? var0.concat("&a1 Spree and 1 Fate Sigil dropped at the victim's death location &7(max Spree).")
            : var0 + "&a+" + var1 + " Spree &7for eliminating &f" + var2;
    }

    private record Token(UUID owner, int value) {
    }

    public record WithdrawalResult(boolean success, String message, int amount, int remaining) {
    }
}
