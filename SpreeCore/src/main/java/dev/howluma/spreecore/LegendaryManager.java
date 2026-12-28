package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.CreativeInventoryFix;
import dev.howluma.spreecore.expansion.LegendaryExpansion;
import dev.howluma.spreecore.expansion.UnifiedLegendaryLore;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.AbstractArrow.PickupStatus;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

public final class LegendaryManager implements Listener {
    private final SpreeCorePlugin plugin;
    private final NamespacedKey itemId;
    private final NamespacedKey testId;
    private final NamespacedKey frostId;
    private final NamespacedKey volleyId;
    private final NamespacedKey visualId;
    private final Map<UUID, EnumMap<LegendaryType, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, EnumMap<LegendaryType, Long>> armed = new HashMap<>();
    private final Map<UUID, Integer> darkheartHits = new HashMap<>();
    private final Map<UUID, Integer> hailstormShots = new HashMap<>();
    private final Map<UUID, LegendaryManager.Combo> baneCombos = new HashMap<>();
    private final Map<UUID, LegendaryManager.Combo> aquaCombos = new HashMap<>();
    private final Map<UUID, Long> aquafierActive = new HashMap<>();
    private final Map<UUID, Long> frozen = new HashMap<>();
    private final Set<UUID> dashing = new HashSet<>();
    private UUID bloodsBaneHolder;
    private boolean syncQueued;

    LegendaryManager(SpreeCorePlugin plugin) {
        this.plugin = plugin;
        this.itemId = new NamespacedKey(plugin, "relic");
        this.testId = new NamespacedKey(plugin, "test_copy");
        this.frostId = new NamespacedKey(plugin, "frost_arrow");
        this.volleyId = new NamespacedKey(plugin, "hailstorm_volley");
        this.visualId = new NamespacedKey(plugin, "visual_arrow");
    }

    private String path(LegendaryType t, String property) {
        return "legendary.weapons." + t.id + "." + property;
    }

    private int i(LegendaryType t, String property, int fallback) {
        return this.plugin.getConfig().getInt(this.path(t, property), fallback);
    }

    private double d(LegendaryType t, String property, double fallback) {
        return StormbreakerTierBridge.adjustLegacyDouble(
            this.plugin.getConfig().getDouble(this.path(t, property), fallback), t, property
        );
    }

    private long now() {
        return System.currentTimeMillis();
    }

    public boolean hasAquafierSpeed(Player var1) {
        return false;
    }

    public boolean isBloodsBaneHolder(Player var1) {
        return true;
    }

    public UUID bloodsBaneHolder() {
        return null;
    }

    public ItemStack create(LegendaryType type, boolean test) {
        ItemStack var10000 = (ItemStack)LegendaryExpansion.createForType(type, test);
        if (var10000 != null) {
            return (ItemStack)LegendaryIdentity.stamp(var10000);
        }

        test = false;
        ItemStack stack = new ItemStack(type.material);
        if (type == LegendaryType.HAILSTORM) {
            stack.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
            stack.addUnsafeEnchantment(Enchantment.POWER, 3);
            stack.addUnsafeEnchantment(Enchantment.INFINITY, 1);
            stack.addUnsafeEnchantment(Enchantment.PIERCING, 4);
        } else {
            stack.addUnsafeEnchantment(Enchantment.SHARPNESS, 3);
            stack.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
            if (type != LegendaryType.BLOODSBANE) {
                stack.addUnsafeEnchantment(Enchantment.MENDING, 1);
            }
        }

        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(Text.c(type.coloredName));
        meta.setLore(this.buildLore(type, test));
        meta.getPersistentDataContainer().set(this.itemId, PersistentDataType.STRING, type.id);
        this.plugin.models().legendary(meta, type);
        if (test) {
            meta.getPersistentDataContainer().set(this.testId, PersistentDataType.BYTE, (byte)1);
        }

        stack.setItemMeta(meta);
        var10000 = (ItemStack)SpreeVisualBridge.polishItem(stack);
        LegendaryParityPatch.enforceItem(var10000, type.id);
        return (ItemStack)LegendaryIdentity.stamp(FinalLegendaries1868.prepareItem(var10000, type));
    }

    private List<String> buildLore(LegendaryType var1, boolean var2) {
        return UnifiedLegendaryLore.render(var1, 0, var2, this.plugin);
    }

    public LegendaryType type(ItemStack var1) {
        return LegendaryIdentity.strict(var1);
    }

    public boolean testCopy(ItemStack var1) {
        return false;
    }

    public int migrate(Player player) {
        LegendaryMenuParity1849.normalizeInventory(this, player);
        LegendaryCopperBridge.migrateInventory(player);
        int migrated = 0;
        ItemStack[] contents = player.getInventory().getContents();
        boolean inventoryChanged = false;

        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            LegendaryType type = this.type(item);
            if (type != null) {
                ItemMeta meta = item.getItemMeta();
                boolean wasTagged = meta.getPersistentDataContainer().has(this.itemId);
                if (!wasTagged) {
                    meta.getPersistentDataContainer().set(this.itemId, PersistentDataType.STRING, type.id);
                    if (this.testCopy(item)) {
                        meta.getPersistentDataContainer().set(this.testId, PersistentDataType.BYTE, (byte)1);
                    }

                    migrated++;
                }

                boolean visualChanged = this.plugin.models().legendary(meta, type);
                if (!wasTagged || visualChanged) {
                    item.setItemMeta(meta);
                    contents[slot] = item;
                    inventoryChanged = true;
                }
            }
        }

        if (inventoryChanged) {
            player.getInventory().setContents(contents);
        }

        LegendaryParityPatch.enforcePlayer(this, player);
        return migrated;
    }

    public void refreshHeld(Player var1) {
        UnifiedLegendaryLore.refreshPlayer(var1, this.plugin, false);
    }

    private boolean canUse(Player player, ItemStack item, LegendaryType type) {
        return type == LegendaryType.BLOODSBANE
            ? BaneEligibility1846.canUse(this, player, item)
            : type != LegendaryType.BLOODSBANE
                || this.testCopy(item)
                || this.plugin.events().bloodsBaneEnabled() && this.isBloodsBaneHolder(player);
    }

    private boolean ready(Player player, LegendaryType t) {
        long left = this.cooldowns.getOrDefault(player.getUniqueId(), new EnumMap<>(LegendaryType.class)).getOrDefault(t, 0L)
            - this.now();
        if (left > 0L) {
            Text.action(player, "&c" + t.display + " recharging: &7" + Text.time(left));
            return false;
        } else {
            return true;
        }
    }

    private void cooldown(Player p, LegendaryType t) {
        double mult = this.plugin.events().cooldownMultiplier(p);
        int ms = Math.max(200, (int)Math.round(this.i(t, "cooldown-seconds", 30) * 1000 * mult));
        this.cooldowns.computeIfAbsent(p.getUniqueId(), u -> new EnumMap<>(LegendaryType.class)).put(t, this.now() + ms);
        LegendaryExpansion.legacyActivated(p, t);
    }

    private boolean arm(Player player, LegendaryType t) {
        if (!this.ready(player, t)) {
            return false;
        }

        this.armed
            .computeIfAbsent(player.getUniqueId(), u -> new EnumMap<>(LegendaryType.class))
            .put(t, this.now() + 1000L * this.i(t, "arm-seconds", 8));
        if (t != LegendaryType.HAILSTORM) {
            this.cooldown(player, t);
        }

        player.playSound(player.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.8F, 1.0F);
        Text.action(player, "&9&l" + t.display + " &7- next hit empowered!");
        return true;
    }

    private boolean consumeArm(Player p, LegendaryType t) {
        EnumMap<LegendaryType, Long> map = this.armed.get(p.getUniqueId());
        if (map == null) {
            return false;
        }

        Long expiry = map.remove(t);
        return expiry != null && expiry > this.now();
    }

    private boolean isArmed(Player p, LegendaryType t) {
        EnumMap<LegendaryType, Long> map = this.armed.get(p.getUniqueId());
        return map != null && map.getOrDefault(t, 0L) > this.now();
    }

    private void effect(LivingEntity e, PotionEffectType type, int seconds, int level) {
        if (!LegendaryCopperBridge.replaceWither(this, e, type)) {
            e.addPotionEffect(new PotionEffect(type, seconds * 20, Math.max(0, level - 1), true, true, true));
        }
    }

    private void nonlethal(LivingEntity entity, double hearts) {
        if (!entity.isDead() && entity.isValid() && !(entity instanceof Player player && SeasonLaunch.shielded(player)) && !VillagerProtection.immune(entity)) {
            entity.setHealth(Math.max(1.0, entity.getHealth() - hearts * 2.0));
        }
    }

    private boolean chance(double p) {
        return ThreadLocalRandom.current().nextDouble() < Math.max(0.0, Math.min(1.0, p));
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void active(PlayerInteractEvent event) {
        if (!LegendaryRework242.offhandBlocked(event)) {
            if (!LegendaryExpansion.nativeInteract(event)) {
                if (!FinalLegendaries1868.skipInteract(event)) {
                    if (!Aquafier1857.skipLegacy(event)) {
                        if (!BaneRuntime1848.skipLegacyInteract(this, event)) {
                            if (!StormbreakerTierBridge.onInteract(this, event)) {
                                if (!BloodsBaneTierBridge.suppressRightClick(this, event)) {
                                    if (!TundraTierBridge.suppressRightClick(this, event)) {
                                        if (!BloodButcherTierBridge.suppressRightClick(this, event)) {
                                            if (event.getHand() == EquipmentSlot.HAND) {
                                                Action action = event.getAction();
                                                if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
                                                    Player p = event.getPlayer();
                                                    if (p.isSneaking()
                                                        && this.plugin.getConfig().getBoolean("legendary.enabled", true)) {
                                                        ItemStack held = p.getInventory().getItemInMainHand();
                                                        LegendaryType t = this.type(held);
                                                        if (t != null && this.canUse(p, held, t)) {
                                                            if (t != LegendaryType.HAILSTORM || !this.isArmed(p, t)) {
                                                                event.setCancelled(true);
                                                                switch (t) {
                                                                    case TUNDRA:
                                                                    case HAILSTORM:
                                                                    case BLOODSBANE:
                                                                        this.arm(p, t);
                                                                        break;
                                                                    case BUTCHERER:
                                                                        this.activateButcherer(p, t);
                                                                        break;
                                                                    case STORMBREAKER:
                                                                        this.activateStormbreaker(p, t);
                                                                        break;
                                                                    case AQUAFIER:
                                                                        this.activateAquafier(p, t);
                                                                        break;
                                                                    case DARKHEART:
                                                                        this.activateDarkheart(p, t);
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void activateButcherer(Player p, LegendaryType t) {
        if (this.ready(p, t)) {
            double cost = this.d(t, "sacrifice-hearts", 5.0) * 2.0;
            if (p.getHealth() <= cost) {
                Text.action(p, "&cNot enough hearts to sacrifice!");
            } else {
                p.setHealth(p.getHealth() - cost);
                this.effect(p, PotionEffectType.STRENGTH, this.i(t, "strength-seconds", 10), this.i(t, "strength-level", 3));
                this.cooldown(p, t);
                p.playSound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 1.0F, 0.7F);
                Text.action(p, "&4&lBLOOD RAGE &cStrength III!");
            }
        }
    }

    private void activateStormbreaker(Player p, LegendaryType t) {
        if (this.ready(p, t)) {
            this.cooldown(p, t);
            p.getWorld().strikeLightningEffect(p.getLocation());
            double radius = this.d(t, "active-radius", 6.0);
            double damage = this.d(t, "active-damage-hearts", 3.0);
            p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1.0F, 1.0F);

            for (Entity e : p.getWorld().getNearbyEntities(p.getLocation(), radius, radius, radius)) {
                if (e instanceof Player target
                    && !e.equals(p)
                    && !(target.getLocation().distanceSquared(p.getLocation()) > radius * radius)) {
                    target.getWorld().strikeLightningEffect(target.getLocation());
                    this.nonlethal(target, damage);
                    target.setVelocity(new Vector(0.0, this.d(t, "launch-velocity", 0.8), 0.0));
                }
            }

            Text.action(p, "&e&lSTORM BREAKER &7- lightning unleashed!");
        }
    }

    private void activateAquafier(Player var1, LegendaryType var2) {
    }

    private Block nearestWater(Location center, int radius) {
        World world = center.getWorld();
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();
        Block best = null;
        double bestD = Double.MAX_VALUE;
        int r = Math.max(1, Math.min(12, radius));

        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    double dist = dx * dx + dy * dy + dz * dz;
                    if (!(dist > r * r) && !(dist >= bestD)) {
                        int y = cy + dy;
                        if (y >= world.getMinHeight() && y < world.getMaxHeight()) {
                            Block block = world.getBlockAt(cx + dx, y, cz + dz);
                            if (block.getType() == Material.WATER) {
                                best = block;
                                bestD = dist;
                            }
                        }
                    }
                }
            }
        }

        return best;
    }

    private int sponge(Player player, Block origin, int max) {
        Queue<Block> queue = new ArrayDeque<>();
        Set<String> visited = new HashSet<>();
        queue.add(origin);
        int taken = 0;

        while (!queue.isEmpty() && taken < Math.max(1, Math.min(200, max))) {
            Block b = queue.remove();
            String key = b.getX() + "," + b.getY() + "," + b.getZ();
            if (visited.add(key)
                && Math.abs(b.getX() - origin.getX()) <= 4
                && Math.abs(b.getY() - origin.getY()) <= 4
                && Math.abs(b.getZ() - origin.getZ()) <= 4
                && b.getType() == Material.WATER) {
                BlockBreakEvent check = new BlockBreakEvent(b, player);
                Bukkit.getPluginManager().callEvent(check);
                if (!check.isCancelled()) {
                    b.setType(Material.AIR, false);
                    taken++;

                    for (BlockFace face : List.of(
                        BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN
                    )) {
                        queue.add(b.getRelative(face));
                    }
                }
            }
        }

        return taken;
    }

    private void activateDarkheart(Player p, LegendaryType t) {
        if (this.ready(p, t) && this.dashing.add(p.getUniqueId())) {
            this.cooldown(p, t);
            Vector direction = p.getLocation().getDirection().setY(0).normalize().multiply(this.d(t, "dash-speed", 0.9));
            if (direction.lengthSquared() < 0.01) {
                direction = new Vector(0, 0, 1);
            }

            Vector push = direction.clone().normalize().multiply(1.1).setY(0.35);
            Vector dash = direction.clone().setY(0.08);
            Set<UUID> hit = new HashSet<>();
            int ticks = Math.max(1, this.i(t, "dash-ticks", 6));
            double radius = this.d(t, "dash-radius", 1.8);
            p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 1.0F, 1.0F);

            for (int tick = 0; tick < ticks; tick++) {
                Bukkit.getScheduler()
                    .runTaskLater(
                        this.plugin,
                        () -> {
                            if (p.isOnline() && !p.isDead()) {
                                p.setVelocity(dash);

                                for (Entity e : p.getWorld().getNearbyEntities(p.getLocation(), radius, radius, radius)) {
                                    if (e instanceof Player victim
                                        && !victim.equals(p)
                                        && hit.add(victim.getUniqueId())
                                        && !(victim.getLocation().distanceSquared(p.getLocation()) > radius * radius)) {
                                        this.nonlethal(victim, this.d(t, "dash-damage-hearts", 3.5));
                                        victim.setVelocity(push);
                                        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 1.0F);
                                        Text.action(victim, "&8DARKHEART &7- you were struck!");
                                    }
                                }
                            }
                        },
                        tick
                    );
            }

            Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.dashing.remove(p.getUniqueId()), ticks + 1L);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void shot(EntityShootBowEvent event) {
        if (!LegendaryExpansion.nativeShoot(event)) {
            if (!FinalLegendaries1868.skipShot(event)) {
                if (event.getEntity() instanceof Player shooter && event.getProjectile() instanceof Arrow arrow) {
                    if (this.type(event.getBow()) == LegendaryType.HAILSTORM) {
                        this.hailstormShots.merge(shooter.getUniqueId(), 1, Integer::sum);
                        int count = this.hailstormShots.get(shooter.getUniqueId());
                        if (count % Math.max(1, this.i(LegendaryType.HAILSTORM, "frost-every-shots", 3)) == 0) {
                            arrow.getPersistentDataContainer().set(this.frostId, PersistentDataType.BYTE, (byte)1);
                            Text.action(shooter, "&1&lHAILSTORM &9- frost arrow!");
                        }

                        if (this.consumeArm(shooter, LegendaryType.HAILSTORM)) {
                            arrow.getPersistentDataContainer().set(this.volleyId, PersistentDataType.BYTE, (byte)1);
                            this.cooldown(shooter, LegendaryType.HAILSTORM);
                            Text.action(shooter, "&1&lHAILSTORM &9- empowered arrow fired!");
                        }

                        if (this.plugin.getConfig().getBoolean("legendary.weapons.hailstorm.replenished-arrows", true)) {
                            Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.replenish(shooter), 2L);
                        }
                    }
                }
            }
        }
    }

    private void replenish(Player var1) {
    }

    @EventHandler(ignoreCancelled = true)
    public void held(PlayerItemHeldEvent event) {
        BloodsBaneTierBridge.onHeld(this, event);
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.replenish(event.getPlayer()), 2L);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void damage(EntityDamageByEntityEvent event) {
        if (!LegendaryCombat216.isInternal(event)) {
            if (!LegendaryExpansion.nativeDamage(event)) {
                if (!StormbreakerTierBridge.onDamage(this, event)) {
                    if (!BloodsBaneTierBridge.isEchoDamage(event)) {
                        if (!BloodButcherTierBridge.skipOrdinaryOnHit(event)) {
                            if (event.getDamager() instanceof Arrow arrow
                                && arrow.getPersistentDataContainer().has(this.visualId)) {
                                event.setCancelled(true);
                            } else if (event.getEntity() instanceof LivingEntity victim) {
                                Player var11 = null;
                                boolean projectile = event.getDamager() instanceof Projectile;
                                if (event.getDamager() instanceof Player p) {
                                    var11 = p;
                                } else if (event.getDamager() instanceof Projectile proj
                                    && proj.getShooter() instanceof Player p) {
                                    var11 = p;
                                }

                                if (victim instanceof Player player && var11 != null && !victim.equals(var11)) {
                                    this.baneCombos.remove(player.getUniqueId());
                                    this.aquaCombos.remove(player.getUniqueId());
                                }

                                if (var11 != null
                                    && !var11.equals(victim)
                                    && this.plugin.getConfig().getBoolean("legendary.enabled", true)) {
                                    if (projectile) {
                                        if (event.getDamager() instanceof Arrow arrow) {
                                            if (arrow.getPersistentDataContainer().has(this.frostId)) {
                                                this.effect(
                                                    victim,
                                                    PotionEffectType.SLOWNESS,
                                                    this.i(LegendaryType.HAILSTORM, "frost-seconds", 3),
                                                    this.i(LegendaryType.HAILSTORM, "frost-level", 3)
                                                );
                                                victim.getWorld()
                                                    .playSound(victim.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.9F, 1.3F);
                                            }

                                            if (arrow.getPersistentDataContainer().has(this.volleyId)) {
                                                this.startVolley(var11, victim);
                                            }
                                        }
                                    } else {
                                        ItemStack weapon = var11.getInventory().getItemInMainHand();
                                        LegendaryType t = this.type(weapon);
                                        if (t != null && this.canUse(var11, weapon, t)) {
                                            switch (t) {
                                                case TUNDRA:
                                                    this.hitTundra(var11, victim);
                                                    break;
                                                case BUTCHERER:
                                                    if (this.chance(this.d(t, "bleed-chance", 0.05))) {
                                                        LegendaryCombat216.startBleed(
                                                            this,
                                                            victim,
                                                            PotionEffectType.WITHER,
                                                            this.i(t, "wither-seconds", 2),
                                                            this.i(t, "wither-level", 3),
                                                            var11,
                                                            event
                                                        );
                                                    }
                                                    break;
                                                case STORMBREAKER:
                                                    if (this.chance(this.d(t, "passive-chance", 0.1))) {
                                                        victim.getWorld().strikeLightningEffect(victim.getLocation());
                                                        event.setDamage(
                                                            event.getDamage()
                                                                + this.d(t, "passive-extra-damage-hearts", 1.5) * 2.0
                                                        );
                                                    }
                                                    break;
                                                case AQUAFIER:
                                                    if (this.hasAquafierSpeed(var11)) {
                                                        event.setDamage(
                                                            event.getDamage() * this.d(t, "active-damage-multiplier", 1.2)
                                                        );
                                                    }

                                                    if (victim instanceof Player player) {
                                                        this.hitAquafier(var11, player);
                                                    }
                                                    break;
                                                case DARKHEART:
                                                    this.hitDarkheart(var11);
                                                case HAILSTORM:
                                                default:
                                                    break;
                                                case BLOODSBANE:
                                                    this.hitBloodsBane(var11, victim, event);
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void hitTundraLegacy(Player attacker, LivingEntity victim) {
        LegendaryType t = LegendaryType.TUNDRA;
        if (this.chance(this.d(t, "passive-chance", 0.07))) {
            this.i(t, "slow-seconds", 2);
            boolean var10004 = true;
            FrostbiteBridge.onProc(this, attacker, victim);
        }

        if (this.consumeArm(attacker, t)) {
            int duration = this.i(t, "freeze-seconds", 2);
            short var6 = 255;
            var6 = 250;
            boolean var8 = true;
            if (victim instanceof Player p) {
                this.frozen.put(p.getUniqueId(), this.now() + duration * 1000L);
            }

            victim.getWorld().playSound(victim.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.0F, 0.7F);
            Text.action(attacker, "&9&lFROZEN &7- target locked!");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void frozenMove(PlayerMoveEvent event) {
        TundraMotionFix.onMove(event);
        FrostbiteBridge.onMove(event);
        Long expires = this.frozen.get(event.getPlayer().getUniqueId());
        if (expires != null) {
            if (expires <= this.now()) {
                this.frozen.remove(event.getPlayer().getUniqueId());
            } else {
                event.setTo(event.getFrom());
            }
        }
    }

    private void hitDarkheart(Player var1) {
    }

    private void hitAquafier(Player var1, Player var2) {
    }

    private void hitBloodsBane(Player attacker, LivingEntity target, EntityDamageByEntityEvent event) {
        BloodsBaneTierBridge.beforeHit(this, attacker, target, event);
        LegendaryType t = LegendaryType.BLOODSBANE;
        if (target instanceof Player) {
            long timestamp = this.now();
            LegendaryManager.Combo old = this.baneCombos.get(attacker.getUniqueId());
            int hits = old != null && timestamp - old.at() < this.i(t, "combo-reset-seconds", 7) * 1000L ? old.count() : 0;
            double increase = this.d(t, "combo-per-hit", 0.04) * Math.min(hits, this.i(t, "combo-max-stacks", 10));
            event.setDamage(event.getDamage() * (1.0 + increase));
            this.baneCombos
                .put(
                    attacker.getUniqueId(),
                    new LegendaryManager.Combo(
                        target.getUniqueId(), Math.min(hits + 1, this.i(t, "combo-max-stacks", 10)), timestamp
                    )
                );
            Text.action(attacker, "&4&lCOMBO &7x" + Math.min(hits + 1, this.i(t, "combo-max-stacks", 10)));
        }

        if (true) {
            BloodsBaneTierBridge.afterHit(this, attacker, target, event);
        } else {
            this.effect(target, PotionEffectType.LEVITATION, 1, 5);
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 1.0F);
            int hits = Math.max(1, this.i(t, "launch-hits", 6));
            int interval = Math.max(1, this.i(t, "launch-ticks-between-hits", 10));

            for (int j = 1; j <= hits; j++) {
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (!target.isDead() && target.isValid()) {
                        this.nonlethal(target, this.d(t, "launch-damage-per-hit-hearts", 0.75));
                        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_HURT, 0.7F, 1.0F);
                    }
                }, (long)j * interval);
            }

            Text.action(attacker, "&4&lBLOOD'S BANE &7- target launched!");
            BloodsBaneTierBridge.afterHit(this, attacker, target, event);
        }
    }

    private void startVolley(Player shooter, LivingEntity victim) {
        LegendaryType t = LegendaryType.HAILSTORM;
        int arrows = Math.max(1, Math.min(32, this.i(t, "volley-arrows", 10)));
        int interval = Math.max(1, this.i(t, "volley-interval-ticks", 10));
        Text.action(shooter, "&1&lHAILSTORM &9- incoming volley!");

        for (int n = 0; n < arrows; n++) {
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                if (!victim.isDead() && victim.isValid()) {
                    Location top = victim.getLocation().add(0.0, 4.0, 0.0);
                    if (!top.getBlock().isEmpty()) {
                        top = victim.getLocation().add(0.0, 2.0, 0.0);
                    }

                    Arrow visual = victim.getWorld().spawnArrow(top, new Vector(0, -1, 0), 1.6F, 0.0F);
                    visual.setDamage(0.0);
                    visual.setPickupStatus(PickupStatus.DISALLOWED);
                    visual.getPersistentDataContainer().set(this.visualId, PersistentDataType.BYTE, (byte)1);
                    visual.setShooter(shooter);
                    Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                        if (visual.isValid()) {
                            visual.remove();
                        }
                    }, 5L);
                    this.nonlethal(victim, this.d(t, "volley-damage-hearts", 0.5));
                    victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, 0.6F, 1.0F);
                }
            }, (long)n * interval);
        }
    }

    public void tick() {
        BloodsBaneTierBridge.onTick(this);
        BloodButcherTierBridge.refreshOnlineTooltips(this);
        long timestamp = this.now();
        this.aquafierActive.entrySet().removeIf(e -> e.getValue() <= timestamp);
        this.frozen.entrySet().removeIf(e -> e.getValue() <= timestamp);
        if (this.plugin.getConfig().getBoolean("legendary.weapons.hailstorm.replenished-arrows", true)) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                this.replenish(player);
            }
        }
    }

    @EventHandler
    public void death(PlayerDeathEvent event) {
        LegendaryRework242.eventClear(event);
        TundraMotionFix.onLeave(event.getEntity());
        BloodsBaneTierBridge.onDeath(this, event);
        BloodButcherTierBridge.onDeath(this, event);
        UUID id = event.getEntity().getUniqueId();
        this.frozen.remove(id);
        this.dashing.remove(id);
        this.darkheartHits.remove(id);
        this.hailstormShots.remove(id);
        this.aquaCombos.remove(id);
        this.baneCombos.remove(id);
        this.aquafierActive.remove(id);
        this.armed.remove(id);
        Set<LegendaryType> had = new LinkedHashSet<>();

        for (ItemStack item : event.getDrops()) {
            LegendaryType type = this.type(item);
            if (type != null) {
                had.add(type);
            }
        }

        event.getDrops().removeIf(var1x -> false);
        if (this.plugin.getConfig().getBoolean("legendary.announce-death-of-holder", true)) {
            for (LegendaryType type : had) {
                Bukkit.broadcastMessage(
                    Text.c(
                        "&8&lLEGENDARY &7"
                            + event.getEntity().getName()
                            + " has fallen while carrying &f"
                            + type.display
                            + "&7!"
                    )
                );
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void drop(PlayerDropItemEvent var1) {
    }

    @EventHandler(ignoreCancelled = true)
    public void pickup(EntityPickupItemEvent var1) {
    }

    private boolean blockedStorage(ItemStack var1) {
        return LegendaryMultiplicity1850.blockedStorage(this, var1);
    }

    @EventHandler(ignoreCancelled = true)
    public void containerClick(InventoryClickEvent event) {
        if (!CreativeInventoryFix.isPersonalCreativeView(event)) {
            if (event.getWhoClicked() instanceof Player p) {
                int var4 = event.getView().getTopInventory().getSize();
                if (event.getRawSlot() < var4 && event.getRawSlot() >= 0 && this.blockedStorage(event.getCursor())) {
                    event.setCancelled(true);
                }

                if (event.isShiftClick() && event.getRawSlot() >= var4 && this.blockedStorage(event.getCurrentItem())) {
                    event.setCancelled(true);
                }

                if (event.getRawSlot() < var4
                    && event.getHotbarButton() >= 0
                    && this.blockedStorage(p.getInventory().getItem(event.getHotbarButton()))) {
                    event.setCancelled(true);
                }

                if (event.getRawSlot() < var4
                    && event.getClick() == ClickType.SWAP_OFFHAND
                    && this.blockedStorage(p.getInventory().getItemInOffHand())) {
                    event.setCancelled(true);
                }

                if (event.isCancelled()) {
                    Text.action(p, "&cThis legendary weapon cannot be stored.");
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void containerDrag(InventoryDragEvent event) {
        if (!CreativeInventoryFix.isPersonalCreativeView(event)) {
            if (this.blockedStorage(event.getOldCursor())) {
                int topSize = event.getView().getTopInventory().getSize();
                if (event.getRawSlots().stream().anyMatch(slot -> slot < topSize)) {
                    event.setCancelled(true);
                }
            }
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this.plugin, this::syncBloodsBane, 3L);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        LegendaryRework242.eventClear(event);
        PublicLegendaryCatalog.quit(this, event);
        TundraMotionFix.onLeave(event.getPlayer());
        BloodsBaneTierBridge.onQuit(this, event);
        BloodButcherTierBridge.onQuit(this, event);
        this.cooldowns.remove(event.getPlayer().getUniqueId());
        UUID id = event.getPlayer().getUniqueId();
        this.armed.remove(id);
        this.darkheartHits.remove(id);
        this.hailstormShots.remove(id);
        this.baneCombos.remove(id);
        this.aquaCombos.remove(id);
        this.aquafierActive.remove(id);
        this.frozen.remove(id);
        this.dashing.remove(id);
        Bukkit.getScheduler().runTask(this.plugin, this::syncBloodsBane);
    }

    public void queueBloodsBaneSync() {
    }

    public void syncBloodsBane() {
    }

    @EventHandler
    public void bloodButcherSwap(PlayerSwapHandItemsEvent var1) {
        if (!FinalLegendaries1868.skipSwap(var1)) {
            if (!Aquafier1857.swap(var1)) {
                if (!StormbreakerTierBridge.onSwap(this, var1)) {
                    BloodsBaneTierBridge.onSwap(this, var1);
                    if (!TundraTierBridge.onSwap(this, var1)) {
                        BloodButcherTierBridge.onSwap(this, var1);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void bloodButcherFinalDamage(EntityDamageByEntityEvent var1) {
        TundraTierBridge.onDamage(this, var1);
        BloodButcherTierBridge.onFinalMeleeDamage(this, var1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void bloodButcherLoreJoin(PlayerJoinEvent var1) {
        BloodButcherTierBridge.onJoin(this, var1);
    }

    private void hitTundra(Player var1, LivingEntity var2) {
        this.hitTundraLegacy(var1, var2);
        LegendaryCueBridge.onIceLock(this, var1, var2);
        TundraMotionFix.afterTundraHit(this, var1, var2);
    }

    private record Combo(UUID target, int count, long at) {
    }
}
