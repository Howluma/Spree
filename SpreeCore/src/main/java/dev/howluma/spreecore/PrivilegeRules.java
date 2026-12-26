package dev.howluma.spreecore;

import dev.howluma.spreecore.rules.CarryPolicy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class PrivilegeRules implements Listener {
    private final SpreeCorePlugin plugin;
    private final Map<UUID, Long> warnings = new HashMap<>();

    PrivilegeRules(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    private boolean owns(Player p, String key) {
        return this.plugin.progression().hasPrivilege(p, key);
    }

    private int setting(String key, int def) {
        return this.plugin.getConfig().getInt("privileges." + key, def);
    }

    private void warn(Player p, String message) {
        long now = System.currentTimeMillis();
        if (now - this.warnings.getOrDefault(p.getUniqueId(), 0L) > 2500L) {
            Text.action(p, "&c" + message + " &7(/spree > Progression)");
            this.warnings.put(p.getUniqueId(), now);
        }
    }

    private boolean netherite(Material m) {
        return m == Material.NETHERITE_SWORD
            || m == Material.NETHERITE_AXE
            || m == Material.NETHERITE_PICKAXE
            || m == Material.NETHERITE_HOE
            || m == Material.NETHERITE_SHOVEL
            || m == Material.NETHERITE_SPEAR;
    }

    private boolean turtle(ItemStack var1) {
        return PrivilegeLock206.isTurtleMaster(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        ItemStack item = e.getItem();
        if (item != null) {
            if (item.getType() == Material.TNT_MINECART && !this.owns(p, "demolitionist")) {
                e.setCancelled(true);
                this.warn(p, "TNT minecart Privilege required.");
            } else if (!this.netherite(item.getType())
                || this.owns(p, "netherite_specialist")
                || e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.RIGHT_CLICK_AIR) {
                if ((item.getType() == Material.SPLASH_POTION || item.getType() == Material.LINGERING_POTION)
                    && this.turtle(item)
                    && !this.owns(p, "turtle_master")) {
                    e.setCancelled(true);
                    this.warn(p, "Turtle Master Privilege required.");
                }
            } else {
                e.setCancelled(true);
                this.warn(p, "Netherite Specialist Privilege required.");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void block(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (this.netherite(p.getInventory().getItemInMainHand().getType()) && !this.owns(p, "netherite_specialist")) {
            e.setCancelled(true);
            this.warn(p, "Netherite Specialist Privilege required.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void combat(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p
            && this.netherite(p.getInventory().getItemInMainHand().getType())
            && !this.owns(p, "netherite_specialist")) {
            e.setCancelled(true);
            this.warn(p, "Netherite Specialist Privilege required.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void throwTurtle(ProjectileLaunchEvent e) {
        if (e.getEntity() instanceof ThrownPotion potion
            && potion.getShooter() instanceof Player p
            && this.turtle(potion.getItem())
            && !this.owns(p, "turtle_master")) {
            e.setCancelled(true);
            this.warn(p, "Turtle Master Privilege required.");
        }
    }

    /** Heavy Draw: the arrow carries a copy of the bow with the Punch level its shooter may use. The bow is not changed. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void punch(EntityShootBowEvent e) {
        ItemStack bow = e.getBow();
        if (e.getEntity() instanceof Player p
            && e.getProjectile() instanceof AbstractArrow arrow
            && bow != null
            && bow.getType() == Material.BOW
            && this.plugin.legendaries().type(bow) == null) {
            int level = bow.getEnchantmentLevel(Enchantment.PUNCH);
            int allowed = this.owns(p, "heavy_draw") ? Math.min(level, AbilityBalance.intValue("heavy_draw.level")) : 0;
            if (level != allowed) {
                ItemStack weapon = bow.clone();
                if (allowed == 0) {
                    weapon.removeEnchantment(Enchantment.PUNCH);
                    this.warn(p, "Punch requires the Heavy Draw privilege.");
                } else {
                    weapon.addUnsafeEnchantment(Enchantment.PUNCH, allowed);
                }

                arrow.setWeapon(weapon);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void resurrect(EntityResurrectEvent e) {
        if (e.getEntity() instanceof Player p && !this.owns(p, "last_stand")) {
            e.setCancelled(true);
            this.warn(p, "Totems require the Undying privilege.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void consume(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        ItemStack item = e.getItem();
        if (this.turtle(item) && !this.owns(p, "turtle_master")) {
            e.setCancelled(true);
            this.warn(p, "Turtle Master Privilege required.");
        } else if (item.getType() == Material.ENCHANTED_GOLDEN_APPLE) {
            if (!this.owns(p, "forbidden_fruit")) {
                e.setCancelled(true);
                this.warn(p, "Forbidden Fruit Privilege required.");
            } else if (!p.hasCooldown(Material.ENCHANTED_GOLDEN_APPLE)
                && System.currentTimeMillis() >= this.plugin.data().get(p).talentCooldowns.getOrDefault("enchanted_apple", 0L)) {
                int seconds = Math.max(1, this.setting("enchanted-apple-cooldown-seconds", 30));
                p.setCooldown(Material.ENCHANTED_GOLDEN_APPLE, seconds * 20);
                this.plugin.data().get(p).talentCooldowns.put("enchanted_apple", System.currentTimeMillis() + seconds * 1000L);
                this.plugin.data().dirty();
                long consumedAt = System.currentTimeMillis();
                long deadline = consumedAt + Math.max(1, this.setting("enchanted-apple-max-effect-seconds", 60)) * 1000L;
                UUID playerId = p.getUniqueId();
                double absorption = GoldenAppleWeakness.share(p, item, "absorption");

                for (long delay : new long[]{1L, 2L, 5L, 10L, 20L}) {
                    Bukkit.getScheduler()
                        .runTaskLater(
                            this.plugin,
                            () -> {
                                Player player = Bukkit.getPlayer(playerId);
                                if (player != null && player.isOnline() && !player.isDead()) {
                                    int remainingTicks = (int)Math.max(0L, (deadline - System.currentTimeMillis()) / 50L);

                                    for (PotionEffectType type : List.of(
                                        PotionEffectType.REGENERATION,
                                        PotionEffectType.RESISTANCE,
                                        PotionEffectType.FIRE_RESISTANCE,
                                        PotionEffectType.ABSORPTION
                                    )) {
                                        PotionEffect current = player.getPotionEffect(type);
                                        if (current != null && !current.isInfinite() && current.getDuration() > remainingTicks) {
                                            if (type == PotionEffectType.ABSORPTION && absorption < 1.0 && remainingTicks > 0) {
                                                GoldenAppleWeakness.shorten(
                                                    player, current.withDuration(remainingTicks), absorption
                                                );
                                                continue;
                                            }

                                            player.removePotionEffect(type);
                                            if (remainingTicks > 0) {
                                                player.addPotionEffect(current.withDuration(remainingTicks), true);
                                            }
                                        }
                                    }
                                }
                            },
                            delay
                        );
                }
            } else {
                e.setCancelled(true);
                this.warn(p, "Enchanted golden apple is cooling down.");
            }
        }
    }

    private void cap(Player p, Material material, int max) {
        if (p.getGameMode() != GameMode.CREATIVE) {
            if (!SpreeUpdate206.ownsCarryLimit(material)) {
                int left = Math.max(0, max);
                ItemStack[] contents = p.getInventory().getContents();
                List<ItemStack> overflow = new ArrayList<>();
                boolean changed = false;

                for (int slot = 0; slot < contents.length; slot++) {
                    ItemStack item = contents[slot];
                    if (item != null && item.getType() == material) {
                        int keep = Math.min(left, item.getAmount());
                        left -= keep;
                        if (keep < item.getAmount()) {
                            ItemStack spare = item.clone();
                            spare.setAmount(item.getAmount() - keep);
                            overflow.add(spare);
                            if (keep <= 0) {
                                contents[slot] = null;
                            } else {
                                ItemStack smaller = item.clone();
                                smaller.setAmount(keep);
                                contents[slot] = smaller;
                            }

                            changed = true;
                        }
                    }
                }

                if (changed) {
                    p.getInventory().setContents(contents);

                    for (ItemStack item : overflow) {
                        for (int n : CapacityMath.split(item.getAmount(), item.getMaxStackSize())) {
                            ItemStack part = item.clone();
                            part.setAmount(n);
                            p.getWorld().dropItemNaturally(p.getLocation(), part);
                        }
                    }

                    this.warn(p, material.name().replace('_', ' ') + " carry limit; excess dropped.");
                }
            }
        }
    }

    public void enforce(Player p) {
        if (p.getGameMode() != GameMode.CREATIVE) {
            if (p.isOnline() && !p.isDead()) {
                this.cap(
                    p,
                    Material.TOTEM_OF_UNDYING,
                    this.owns(p, "last_stand") ? this.setting("max-totems", 1) : Integer.MAX_VALUE
                );
                this.cap(
                    p,
                    Material.ENCHANTED_GOLDEN_APPLE,
                    this.owns(p, "forbidden_fruit") ? this.setting("max-enchanted-apples", 4) : Integer.MAX_VALUE
                );
                int extra = this.plugin.progression().hasTalent(p, "expanded_reserves")
                    ? this.plugin.getConfig().getInt("talents.expanded-reserves.extra-items", 64)
                    : 0;
                this.cap(p, Material.WIND_CHARGE, this.setting("max-wind-charges", 64) + extra);
                this.cap(p, Material.EXPERIENCE_BOTTLE, this.setting("max-experience-bottles", 64) + extra);
                this.plugin.specialistItems().sync(p);
            }
        }
    }

    private int itemLimit(Player var1, Material var2) {
        return Season3.carryLimit(var1, var2);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void attemptPickup(PlayerAttemptPickupItemEvent e) {
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) {
            Player p = e.getPlayer();
            ItemStack stack = e.getItem().getItemStack();
            int cap = this.itemLimit(p, stack.getType());
            if (cap >= 0) {
                int room = Math.max(0, cap - held(p, stack));
                if (room < stack.getAmount()) {
                    e.setCancelled(true);
                    if (room > 0) {
                        ItemStack portion = stack.clone();
                        portion.setAmount(room);
                        // The raised stack size lets these join the stack the player already carries.
                        ItemStack larger = this.plugin.capacity().season3Adjusted(portion, CapacitySync.bonus(p));
                        if (larger != null) {
                            portion = larger;
                        }

                        Map<Integer, ItemStack> leftovers = p.getInventory().addItem(portion);
                        int notTaken = leftovers.values().stream().mapToInt(ItemStack::getAmount).sum();
                        int taken = room - notTaken;
                        if (taken > 0) {
                            if (taken >= stack.getAmount()) {
                                e.getItem().remove();
                            } else {
                                ItemStack remaining = stack.clone();
                                remaining.setAmount(stack.getAmount() - taken);
                                e.getItem().setItemStack(remaining);
                            }
                        }
                    }
                }
            }
        }
    }

    private static int held(Player player, ItemStack like) {
        int held = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (CarryPolicy.sameLimit(item, like)) {
                held += item.getAmount();
            }
        }

        return held;
    }

    /** Shot arrows are not item entities, so the pickup above never sees them. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void pickupArrow(PlayerPickupArrowEvent e) {
        ItemStack stack = e.getItem().getItemStack();
        int cap = this.itemLimit(e.getPlayer(), stack.getType());
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE && cap >= 0 && held(e.getPlayer(), stack) + stack.getAmount() > cap) {
            e.setCancelled(true);
        }
    }

    public void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            this.enforce(p);
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.enforce(e.getPlayer()), 10L);
    }
}
