package dev.howluma.spreecore;

import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class DevWeapon implements Listener, CommandExecutor, TabCompleter {
    private static DevWeapon instance;
    private final JavaPlugin plugin;
    private final NamespacedKey weaponKey;
    private final NamespacedKey ownerKey;
    private final NamespacedKey combatOwnerKey;
    private final Map<UUID, DevWeapon.Shot> active = new HashMap<>();
    private final Map<UUID, Integer> lastRight = new HashMap<>();
    private final Map<UUID, Integer> lastShot = new HashMap<>();
    private final Map<UUID, Integer> blastHandled = new HashMap<>();
    private final Map<UUID, DevWeapon.BlastMomentum> blastMomentum = new HashMap<>();
    private final Map<UUID, DevWeapon.LandingProtection> landing = new HashMap<>();
    private static final DustOptions CYAN = new DustOptions(Color.fromRGB(69, 194, 255), 1.05F);
    private BukkitTask task;
    private int tick;
    private static final int FLIGHT_TICKS = 200;
    private static final int RELOAD_TICKS = 12;

    private DevWeapon(JavaPlugin var1) {
        this.plugin = var1;
        this.weaponKey = new NamespacedKey(var1, "dev_weapon");
        this.ownerKey = new NamespacedKey(var1, "dev_tnt_owner");
        this.combatOwnerKey = new NamespacedKey(var1, "tnt_detonator");
    }

    public static void start(JavaPlugin var0) {
        stop();
        DevWeapon var1 = new DevWeapon(var0);
        instance = var1;
        PluginCommand var2 = var0.getCommand("devweapon");
        if (var2 == null) {
            throw new IllegalStateException("Missing devweapon command in plugin.yml");
        }

        var2.setExecutor(var1);
        var2.setTabCompleter(var1);
        Bukkit.getPluginManager().registerEvents(var1, var0);
        var1.task = Bukkit.getScheduler().runTaskTimer(var0, var1::tick, 1L, 1L);
    }

    public static void stop() {
        DevWeapon var0 = instance;
        instance = null;
        if (var0 != null) {
            if (var0.task != null) {
                var0.task.cancel();
            }

            for (DevWeapon.Shot var2 : var0.active.values()) {
                var0.cleanup(var2);
            }

            var0.active.clear();
            var0.lastRight.clear();
            var0.lastShot.clear();
            var0.blastHandled.clear();
            var0.blastMomentum.clear();
            var0.landing.clear();
        }
    }

    private static DevPhysics.Vec vec(Vector var0) {
        return new DevPhysics.Vec(var0.getX(), var0.getY(), var0.getZ());
    }

    private static Vector bv(DevPhysics.Vec var0) {
        return new Vector(var0.x(), var0.y(), var0.z());
    }

    private static DevPhysics.Vec pos(Location var0) {
        return new DevPhysics.Vec(var0.getX(), var0.getY(), var0.getZ());
    }

    private static Location at(World var0, DevPhysics.Vec var1) {
        return new Location(var0, var1.x(), var1.y(), var1.z());
    }

    private static DevPhysics.Vec look(Player var0) {
        return vec(var0.getEyeLocation().getDirection()).unit();
    }

    private static DevPhysics.Vec center(TNTPrimed var0) {
        return pos(var0.getLocation()).add(new DevPhysics.Vec(0.0, 0.49, 0.0));
    }

    private boolean isDev(ItemStack var1) {
        if (var1 != null && var1.getType() == Material.CROSSBOW && var1.hasItemMeta()) {
            ItemMeta var2 = var1.getItemMeta();
            return var2 != null && "1".equals(var2.getPersistentDataContainer().get(this.weaponKey, PersistentDataType.STRING));
        } else {
            return false;
        }
    }

    private boolean equipped(Player var1) {
        return this.isDev(var1.getInventory().getItemInMainHand());
    }

    private ItemStack create() {
        ItemStack var1 = new ItemStack(Material.CROSSBOW);
        ItemMeta var2 = var1.getItemMeta();
        var2.setDisplayName(Text.c("&b&lD&3&l.&b&lE&3&l.&b&lV&3&l."));
        List var3 = blastLore();
        var2.setLore(
            List.of(
                Text.c("&7Destroy Everything Violently"),
                Text.c("&6&lDEVELOPER WEAPON"),
                "",
                Text.c("&bGravitational Containment &8[RIGHT CLICK]"),
                Text.c("&7Catch nearby primed TNT or load one TNT."),
                "",
                Text.c("&bKinetic Discharge &8[LEFT CLICK]"),
                Text.c("&7Launch the TNT with recoil."),
                "",
                Text.c("&bVector Override &8[RIGHT CLICK]"),
                Text.c("&7Tap: redirect TNT to your crosshair."),
                Text.c("&7Hold: lock TNT at the targeted block."),
                Text.c("&7Aim into air: steer in flight."),
                "",
                (String)var3.get(0),
                (String)var3.get(1),
                (String)var3.get(2),
                (String)var3.get(3),
                "",
                Text.c("&8&o\"No safety features were harmed in development.\"")
            )
        );
        var2.setUnbreakable(true);
        var2.setItemModel(new NamespacedKey("howluma", "dev"));
        var2.getPersistentDataContainer().set(this.weaponKey, PersistentDataType.STRING, "1");
        var1.setItemMeta(var2);
        return var1;
    }

    @Override
    public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
        if (!var1.hasPermission("spree.dev.give")) {
            Text.send(var1, "&cYou do not have permission.");
            return true;
        }

        String var5 = null;
        if (var4.length == 1 && !var4[0].equalsIgnoreCase("give")) {
            var5 = var4[0];
        } else if (var4.length == 2 && var4[0].equalsIgnoreCase("give")) {
            var5 = var4[1];
        } else if (var4.length > 1) {
            Text.send(var1, "&cUsage: /dev give [player]");
            return true;
        }

        Player var6 = var5 == null ? (var1 instanceof Player var7 ? var7 : null) : Bukkit.getPlayerExact(var5);
        if (var6 == null) {
            Text.send(var1, "&cSpecify an online player: /dev give <player>");
            return true;
        }

        if (var6.getInventory().firstEmpty() < 0) {
            Text.send(var1, "&cThat player's inventory is full.");
            return true;
        }

        if (!var6.getInventory().addItem(this.create()).isEmpty()) {
            Text.send(var1, "&cCould not add the DEV; inventory full.");
            return true;
        }

        Text.send(var6, "&b&lD.E.V. &8| &7Safety features disabled.");
        if (var1 != var6) {
            Text.send(var1, "&aGave D.E.V. to " + var6.getName() + ".");
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
        if (!var1.hasPermission("spree.dev.give")) {
            return List.of();
        }

        ArrayList var5 = new ArrayList();
        String var6 = var4.length == 0 ? "" : var4[var4.length - 1].toLowerCase(Locale.ROOT);
        if (var4.length == 1 && "give".startsWith(var6)) {
            var5.add("give");
        }

        if (var4.length == 1 || var4.length == 2 && var4[0].equalsIgnoreCase("give")) {
            for (Player var8 : Bukkit.getOnlinePlayers()) {
                if (var8.getName().toLowerCase(Locale.ROOT).startsWith(var6)) {
                    var5.add(var8.getName());
                }
            }
        }

        return var5;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent var1) {
        Player var2 = var1.getPlayer();
        if (this.equipped(var2)) {
            Action var3 = var1.getAction();
            boolean var4 = var3 == Action.RIGHT_CLICK_AIR || var3 == Action.RIGHT_CLICK_BLOCK;
            boolean var5 = var3 == Action.LEFT_CLICK_AIR || var3 == Action.LEFT_CLICK_BLOCK;
            if (var4 || var5) {
                var1.setCancelled(true);
                if (var1.getHand() == EquipmentSlot.HAND) {
                    if (var4) {
                        this.refreshLore(var2);
                        this.right(var2);
                    } else {
                        this.launch(var2);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void interactEntity(PlayerInteractEntityEvent var1) {
        Player var2 = var1.getPlayer();
        if (this.equipped(var2)) {
            var1.setCancelled(true);
            if (var1.getHand() == EquipmentSlot.HAND) {
                this.refreshLore(var2);
                this.right(var2);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void swing(PlayerAnimationEvent var1) {
        if (var1.getAnimationType() == PlayerAnimationType.ARM_SWING && this.equipped(var1.getPlayer())) {
            if (this.tick - this.lastRight.getOrDefault(var1.getPlayer().getUniqueId(), -100) > 1) {
                this.launch(var1.getPlayer());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void melee(EntityDamageByEntityEvent var1) {
        if ((var1.getCause() == DamageCause.ENTITY_ATTACK || var1.getCause() == DamageCause.ENTITY_SWEEP_ATTACK)
            && var1.getDamager() instanceof Player var2
            && this.equipped(var2)) {
            var1.setCancelled(true);
            this.launch(var2);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void swap(PlayerSwapHandItemsEvent var1) {
        Player var2 = var1.getPlayer();
        if (this.equipped(var2)) {
            var1.setCancelled(true);
            DevWeapon.Shot var3 = this.active.get(var2.getUniqueId());
            if (var3 != null && var3.tnt.isValid()) {
                this.detonate(var3);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void quit(PlayerQuitEvent var1) {
        this.removePlayer(var1.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void death(PlayerDeathEvent var1) {
        this.removePlayer(var1.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void worldChange(PlayerChangedWorldEvent var1) {
        this.removePlayer(var1.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent var1) {
        this.landing.remove(var1.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void safeLanding(EntityDamageEvent var1) {
        if (var1.getCause() == DamageCause.FALL && var1.getEntity() instanceof Player var2) {
            DevWeapon.LandingProtection var4 = this.landing.remove(var2.getUniqueId());
            if (var4 != null && var4.world.equals(var2.getWorld())) {
                var1.setCancelled(true);
                var2.setFallDistance(0.0F);
            }
        }
    }

    private void protectLanding(Player var1) {
        this.landing.put(var1.getUniqueId(), new DevWeapon.LandingProtection(this.tick, var1.getWorld(), !var1.isOnGround()));
        var1.setFallDistance(0.0F);
    }

    private void updateLandings() {
        this.landing
            .entrySet()
            .removeIf(
                var1 -> {
                    Player var2 = Bukkit.getPlayer(var1.getKey());
                    DevWeapon.LandingProtection var3 = var1.getValue();
                    if (var2 != null && var2.isOnline() && !var2.isDead() && var3.world.equals(var2.getWorld())) {
                        boolean var4 = var2.isOnGround();
                        if (!var4) {
                            var3.airborne = true;
                        }

                        return !DevPhysics.retainLandingProtection(
                            this.tick - var3.started, var3.airborne, var4, var2.isInWater() || var2.isFlying()
                        );
                    } else {
                        return true;
                    }
                }
            );
    }

    private void removePlayer(Player var1) {
        UUID var2 = var1.getUniqueId();
        this.landing.remove(var2);
        DevWeapon.Shot var3 = this.active.remove(var2);
        if (var3 != null) {
            this.cleanup(var3);
        }

        this.lastRight.remove(var2);
        this.lastShot.remove(var2);
    }

    private void cleanup(DevWeapon.Shot var1) {
        if (var1.tnt.isValid()) {
            if (var1.caught) {
                var1.tnt.getPersistentDataContainer().remove(this.ownerKey);
                if (var1.oldOwner == null) {
                    var1.tnt.getPersistentDataContainer().remove(this.combatOwnerKey);
                } else {
                    var1.tnt.getPersistentDataContainer().set(this.combatOwnerKey, PersistentDataType.STRING, var1.oldOwner);
                }

                var1.tnt.setSource(var1.oldSource != null && var1.oldSource.isValid() ? var1.oldSource : null);
                var1.tnt.setGravity(true);
                var1.tnt.setPersistent(true);
                var1.tnt.setFuseTicks(Math.max(1, var1.oldFuse));
                var1.tnt.setVelocity(bv(var1.velocity.cap(2.5)));
            } else {
                var1.tnt.remove();
            }
        }
    }

    private static List<String> blastLore() {
        return List.of(
            Text.c("&cCatastrophic Failure &8[SWAP OFFHAND]"),
            Text.c("&7Detonate for a rocket jump with less"),
            Text.c("&7self-damage and no fall damage."),
            Text.c("&7Faster TNT launches you harder.")
        );
    }

    private void refreshLore(Player var1) {
        ItemStack var2 = var1.getInventory().getItemInMainHand();
        ItemMeta var3 = var2.getItemMeta();
        if (var3 != null && var3.getLore() != null) {
            ArrayList var4 = new ArrayList<>(var3.getLore());
            int var5 = -1;
            int var6 = -1;

            for (int var7 = 0; var7 < var4.size(); var7++) {
                if (((String)var4.get(var7)).startsWith(Text.c("&bVector Override"))) {
                    var5 = var7;
                    break;
                }
            }

            if (var5 >= 0) {
                for (int var12 = var5 + 1; var12 < var4.size(); var12++) {
                    if (((String)var4.get(var12)).isEmpty()
                        || ((String)var4.get(var12)).startsWith(Text.c("&cCatastrophic Failure"))) {
                        var6 = var12;
                        break;
                    }
                }

                if (var6 >= 0) {
                    List var13 = List.of(
                        Text.c("&bVector Override &8[RIGHT CLICK]"),
                        Text.c("&7Tap: redirect TNT to your crosshair."),
                        Text.c("&7Hold: lock TNT at the targeted block."),
                        Text.c("&7Aim into air: steer in flight.")
                    );
                    boolean var8 = !var4.subList(var5, var6).equals(var13);
                    if (var8) {
                        var4.subList(var5, var6).clear();
                        var4.addAll(var5, var13);
                    }

                    for (int var9 = 0; var9 < var4.size(); var9++) {
                        if (((String)var4.get(var9)).startsWith(Text.c("&cCatastrophic Failure"))) {
                            int var10 = var9 + 1;

                            while (var10 < var4.size() && !((String)var4.get(var10)).isEmpty()) {
                                var10++;
                            }

                            List var11 = blastLore();
                            if (!var4.subList(var9, var10).equals(var11)) {
                                var4.subList(var9, var10).clear();
                                var4.addAll(var9, var11);
                                var8 = true;
                            }
                            break;
                        }
                    }

                    if (var8) {
                        var3.setLore(var4);
                        var2.setItemMeta(var3);
                        var1.getInventory().setItemInMainHand(var2);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void stopUsing(PlayerStopUsingItemEvent var1) {
        if (this.isDev(var1.getItem())) {
            DevWeapon.Shot var2 = this.active.get(var1.getPlayer().getUniqueId());
            if (var2 != null) {
                clearGuide(var2);
            }
        }
    }

    private void right(Player var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            UUID var2 = var1.getUniqueId();
            DevWeapon.Shot var3 = this.active.get(var2);
            if (var3 != null && !var3.tnt.isValid()) {
                this.active.remove(var2);
                var3 = null;
            }

            if (var3 != null && !var3.held) {
                boolean var8 = !DevPhysics.pullInputFresh(this.tick, var3.lastGuideInput);
                if (var8) {
                    var3.firstGuideInput = this.tick;
                    var3.guiding = true;
                    var3.locking = false;
                    fx(var3.tnt.getLocation(), Particle.ELECTRIC_SPARK, 10, 0.3, 0.02);
                    sound(var1.getLocation(), "minecraft:block.beacon.activate", 0.6F, 1.4F);
                }

                if (var3.lastGuideInput != this.tick && !DevPhysics.lockRequested(var3.firstGuideInput, this.tick)) {
                    DevPhysics.Vec var9 = look(var1);
                    DevPhysics.Vec var10 = this.aimTarget(var1, var9);
                    if (var10 != null) {
                        var3.velocity = DevPhysics.redirect(var3.velocity, center(var3.tnt), var9, var10);
                    }
                }

                var3.lastGuideInput = this.tick;
                this.lastRight.put(var2, this.tick);
            } else if (this.tick - this.lastRight.getOrDefault(var2, -100) >= 3) {
                this.lastRight.put(var2, this.tick);
                if (var3 == null) {
                    if (this.tick - this.lastShot.getOrDefault(var2, -100) >= 12) {
                        Location var4 = this.holdLocation(var1);
                        if (var4 == null) {
                            Text.actionDirect(var1, "&cD.E.V. &8| &7No room to contain TNT");
                        } else {
                            TNTPrimed var5 = this.catchTarget(var1);
                            boolean var6 = var5 != null;
                            if (!var6) {
                                if (!this.ammo(var1, false)) {
                                    Text.actionDirect(var1, "&cD.E.V. &8| &7Requires TNT in inventory");
                                    return;
                                }

                                var5 = var1.getWorld().spawn(var4, TNTPrimed.class);
                                if (!var5.isValid()) {
                                    return;
                                }

                                if (!this.ammo(var1, true)) {
                                    var5.remove();
                                    return;
                                }
                            }

                            DevWeapon.Shot var7 = new DevWeapon.Shot(
                                var2,
                                var5,
                                var6,
                                var6 ? var5.getSource() : null,
                                var6 ? var5.getPersistentDataContainer().get(this.combatOwnerKey, PersistentDataType.STRING) : null,
                                var6 ? var5.getFuseTicks() : 80
                            );
                            var5.setSource(var1);
                            var5.getPersistentDataContainer().set(this.ownerKey, PersistentDataType.STRING, var2.toString());
                            var5.getPersistentDataContainer().set(this.combatOwnerKey, PersistentDataType.STRING, var2.toString());
                            var5.setGravity(false);
                            var5.setPersistent(false);
                            var5.setFuseTicks(80);
                            var5.setVelocity(bv(DevPhysics.ZERO));
                            if (!var5.teleport(var4)) {
                                this.cleanup(var7);
                            } else {
                                this.active.put(var2, var7);
                                sound(
                                    var1.getLocation(),
                                    var6 ? "minecraft:block.beacon.activate" : "minecraft:block.piston.extend",
                                    0.85F,
                                    var6 ? 1.5F : 1.0F
                                );
                                fx(var5.getLocation(), Particle.ELECTRIC_SPARK, 18, 0.42, 0.1);
                                if (var6) {
                                    Text.actionDirect(var1, "&bD.E.V. &8| &fGRAVITY CATCH");
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean ammo(Player var1, boolean var2) {
        if (var1.getGameMode() == GameMode.CREATIVE) {
            return true;
        }

        PlayerInventory var3 = var1.getInventory();
        ItemStack[] var4 = var3.getStorageContents();

        for (int var5 = 0; var5 < var4.length; var5++) {
            if (var4[var5] != null && var4[var5].getType() == Material.TNT && var4[var5].getAmount() > 0) {
                if (var2) {
                    ItemStack var6 = var4[var5];
                    if (var6.getAmount() == 1) {
                        var3.setItem(var5, null);
                    } else {
                        var6.setAmount(var6.getAmount() - 1);
                        var3.setItem(var5, var6);
                    }
                }

                return true;
            }
        }

        return false;
    }

    private TNTPrimed catchTarget(Player var1) {
        Location var2 = var1.getEyeLocation();
        DevPhysics.Vec var3 = pos(var2);
        DevPhysics.Vec var4 = look(var1);
        World var5 = var1.getWorld();
        TNTPrimed var6 = null;
        double var7 = Double.POSITIVE_INFINITY;

        for (Entity var10 : var5.getNearbyEntities(var2, 8.0, 8.0, 8.0)) {
            if (var10 instanceof TNTPrimed var11
                && var11.isValid()
                && var11.getFuseTicks() > 1
                && !var11.getPersistentDataContainer().has(this.ownerKey)) {
                DevPhysics.Vec var12 = center(var11).sub(var3);
                double var13 = var12.len();
                if (!(var13 < 0.01) && !(var13 > 8.0)) {
                    double var15 = var12.dot(var4);
                    double var17 = var12.sub(var4.mul(var15)).len();
                    if (!(var15 < 0.0) && !(var17 > 1.25)) {
                        RayTraceResult var19 = var5.rayTraceBlocks(
                            var2, bv(var12.unit()), var13, FluidCollisionMode.NEVER, true
                        );
                        if (var19 == null || !(vec(var19.getHitPosition()).sub(var3).len() < var13 - 0.15)) {
                            double var20 = var17 * 2.0 + var13 * 0.2;
                            if (var20 < var7) {
                                var6 = var11;
                                var7 = var20;
                            }
                        }
                    }
                }
            }
        }

        return var6;
    }

    private static void clearGuide(DevWeapon.Shot var0) {
        var0.firstGuideInput = -100;
        var0.lastGuideInput = -100;
        var0.guiding = false;
        var0.locking = false;
    }

    private DevPhysics.Vec aimTarget(Player var1, DevPhysics.Vec var2) {
        Location var3 = var1.getEyeLocation();
        World var4 = var1.getWorld();
        DevPhysics.Vec var5 = pos(var3);
        double var6 = DevPhysics.loadedRayDistance(var5, var2, var4.getMinHeight(), var4.getMaxHeight(), var4::isChunkLoaded);
        if (var6 < 0.01) {
            return null;
        } else {
            RayTraceResult var8 = var4.rayTraceBlocks(var3, bv(var2), var6, FluidCollisionMode.NEVER, true);
            if (var8 != null && var8.getHitBlockFace() != null) {
                DevPhysics.Vec var9 = DevPhysics.surfaceTarget(
                    vec(var8.getHitPosition()), vec(var8.getHitBlockFace().getDirection())
                );
                return loaded(var4, var9) ? var9 : null;
            } else {
                return null;
            }
        }
    }

    private Location holdLocation(Player var1) {
        Location var2 = var1.getEyeLocation();
        DevPhysics.Vec var3 = pos(var2);
        DevPhysics.Vec var4 = look(var1);
        World var5 = var1.getWorld();
        double var6 = 1.85;
        RayTraceResult var8 = var5.rayTraceBlocks(var2, bv(var4), var6 + 0.48, FluidCollisionMode.NEVER, true);
        if (var8 != null) {
            var6 = Math.min(var6, vec(var8.getHitPosition()).sub(var3).len() - 0.52);
        }

        if (var6 < 0.65) {
            return null;
        }

        DevPhysics.Vec var9 = var3.add(var4.mul(var6));
        return at(var5, var9.sub(new DevPhysics.Vec(0.0, 0.49, 0.0)));
    }

    private void launch(Player var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            DevWeapon.Shot var2 = this.active.get(var1.getUniqueId());
            if (var2 != null && var2.held && var2.tnt.isValid()) {
                Location var3 = this.holdLocation(var1);
                if (var3 != null) {
                    if (var2.tnt.teleport(var3)) {
                        double var4 = DevPhysics.charge(var2.charge);
                        var2.held = false;
                        var2.velocity = DevPhysics.launch(look(var1), vec(var1.getVelocity()), var4);
                        var2.flight = 0;
                        clearGuide(var2);
                        DevPhysics.Vec var6 = vec(var1.getVelocity());
                        DevPhysics.Vec var7 = DevPhysics.recoil(look(var1), var6, var4);
                        if (DevPhysics.recoilLandingProtection(var6, var7, var1.isOnGround())) {
                            this.protectLanding(var1);
                        }

                        var1.setVelocity(bv(var7));
                        var2.tnt.setFuseTicks(80);
                        sound(var1.getLocation(), "minecraft:entity.firework_rocket.launch", 1.0F, 0.75F + (float)var4 * 0.35F);
                        fx(var2.tnt.getLocation(), Particle.ELECTRIC_SPARK, 24, 0.4, 0.18);
                        fx(var2.tnt.getLocation(), Particle.SMOKE, 8, 0.25, 0.06);
                        Text.actionDirect(var1, "&bD.E.V. &8| &fDISCHARGED");
                    }
                }
            }
        }
    }

    private void detonate(DevWeapon.Shot var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1.owner)) {
            this.active.remove(var1.owner, var1);
            this.lastShot.put(var1.owner, this.tick);
            if (var1.tnt.isValid()) {
                this.blastMomentum
                    .put(
                        var1.tnt.getUniqueId(),
                        new DevWeapon.BlastMomentum(
                            this.tick, DevPhysics.flightMomentum(var1.held, var1.velocity, vec(var1.tnt.getVelocity()))
                        )
                    );
                var1.tnt.setVelocity(bv(DevPhysics.ZERO));
                var1.tnt.setGravity(false);
                var1.tnt.setFuseTicks(1);
                sound(var1.tnt.getLocation(), "minecraft:block.respawn_anchor.deplete", 0.9F, 1.7F);
                fx(var1.tnt.getLocation(), Particle.ELECTRIC_SPARK, 24, 0.5, 0.15);
            }
        }
    }

    private void tick() {
        this.tick++;
        this.updateLandings();
        this.blastMomentum.entrySet().removeIf(var1 -> this.tick - var1.getValue().savedAt() > 200);

        for (DevWeapon.Shot var2 : new ArrayList<>(this.active.values())) {
            try {
                this.update(var2);
            } catch (RuntimeException var4) {
                this.active.remove(var2.owner, var2);
                this.cleanup(var2);
                this.plugin.getLogger().warning("DEV projectile stopped: " + var4);
            }
        }

        if (this.tick % 200 == 0) {
            this.lastRight.entrySet().removeIf(var1 -> this.tick - var1.getValue() > 200);
            this.lastShot.entrySet().removeIf(var1 -> this.tick - var1.getValue() > 200);
            this.blastHandled.entrySet().removeIf(var1 -> this.tick - var1.getValue() > 200);
        }
    }

    private void update(DevWeapon.Shot var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var1.owner)) {
            Player var2 = Bukkit.getPlayer(var1.owner);
            TNTPrimed var3 = var1.tnt;
            if (!var3.isValid()) {
                this.active.remove(var1.owner, var1);
                this.lastShot.put(var1.owner, this.tick);
            } else if (var2 != null && var2.isOnline() && !var2.isDead() && var2.getWorld().equals(var3.getWorld())) {
                if (var1.held) {
                    if (!this.equipped(var2)) {
                        var1.held = false;
                        var1.flight = 0;
                        var1.velocity = vec(var2.getVelocity()).mul(0.35).add(new DevPhysics.Vec(0.0, -0.1, 0.0));
                    } else {
                        Location var4 = this.holdLocation(var2);
                        if (var4 != null) {
                            if (!var3.teleport(var4)) {
                                this.detonate(var1);
                                return;
                            }

                            var3.setVelocity(bv(DevPhysics.ZERO));
                            var3.setFuseTicks(80);
                            var1.charge = Math.min(25, var1.charge + 1);
                            if (var1.charge == 25 && this.tick % 25 == 0) {
                                sound(var2.getLocation(), "minecraft:block.amethyst_block.chime", 0.45F, 1.8F);
                            }

                            if (this.tick % 2 == 0) {
                                Location var23 = var3.getLocation().add(0.0, 0.49, 0.0);
                                fx(var23, Particle.ELECTRIC_SPARK, 3 + var1.charge / 8, 0.4, 0.015);
                                DevPhysics.Vec var25 = look(var2);
                                DevPhysics.Vec var26 = var25.cross(
                                        Math.abs(var25.y()) > 0.95 ? new DevPhysics.Vec(1.0, 0.0, 0.0) : DevPhysics.UP
                                    )
                                    .unit();
                                DevPhysics.Vec var28 = var26.cross(var25).unit();

                                for (int var29 = 0; var29 < 6; var29++) {
                                    double var10 = this.tick * 0.18 + var29 * Math.PI / 3.0;
                                    DevPhysics.Vec var30 = var26.mul(Math.cos(var10) * 0.68).add(var28.mul(Math.sin(var10) * 0.68));
                                    dust(at(var3.getWorld(), pos(var23).add(var30)), 1, 0.025);
                                }
                            }

                            if (this.tick % 5 == 0) {
                                int var24 = (int)Math.round(10.0 * DevPhysics.charge(var1.charge));
                                Text.actionDirect(
                                    var2,
                                    "&bD.E.V. &8| &b"
                                        + "|".repeat(var24)
                                        + "&8"
                                        + "|".repeat(10 - var24)
                                        + " &f"
                                        + (var1.charge == 25 ? "READY" : (int)(100.0 * DevPhysics.charge(var1.charge)) + "%")
                                );
                            }

                            return;
                        }

                        var1.held = false;
                        var1.flight = 0;
                        var1.velocity = new DevPhysics.Vec(0.0, -0.08, 0.0);
                    }
                }

                if (++var1.flight >= 200) {
                    this.detonate(var1);
                } else {
                    DevPhysics.Vec var22 = vec(var3.getVelocity()).cap(1.4);
                    var1.velocity = var1.velocity.add(var22);
                    var3.setVelocity(bv(DevPhysics.ZERO));
                    var3.setFuseTicks(80);
                    World var5 = var3.getWorld();
                    DevPhysics.Vec var6 = center(var3);
                    var1.guiding = DevPhysics.overrideEngaged(this.equipped(var2), this.tick, var1.lastGuideInput);
                    if (!var1.guiding) {
                        clearGuide(var1);
                    }

                    DevPhysics.Vec var7 = null;
                    var1.locking = false;
                    if (var1.guiding) {
                        DevPhysics.Vec var8 = look(var2);
                        var7 = this.aimTarget(var2, var8);
                        var1.locking = DevPhysics.positionLock(var7, var1.firstGuideInput, var1.lastGuideInput);
                        var1.velocity = DevPhysics.overrideVelocity(
                            var1.velocity, pos(var2.getEyeLocation()), var8, var6, var7, var1.firstGuideInput, var1.lastGuideInput
                        );
                        if (var1.locking && this.tick % 4 == 0) {
                            dust(at(var5, var7), 2, 0.035);
                        }
                    }

                    if (!var1.locking) {
                        var1.velocity = var1.velocity.add(new DevPhysics.Vec(0.0, -0.035, 0.0)).mul(0.995).cap(2.8);
                    }

                    DevPhysics.Vec var27 = var1.velocity;
                    double var9 = var27.len();
                    if (!(var9 < 0.005) || var1.locking && !(var9 < 1.0E-6)) {
                        DevPhysics.Vec var11 = var27.unit();
                        DevPhysics.Vec var12 = var6.add(var27);
                        if (loaded(var5, var6) && loaded(var5, var12)) {
                            DevWeapon.Impact var13 = this.collision(var5, var6, var11, var9);
                            if (var13 != null) {
                                DevPhysics.Vec var14 = var6.add(var11.mul(Math.max(0.0, var13.distance - 0.055)));
                                boolean var15 = DevPhysics.guidedFloor(var1.guiding, var13.normal);
                                var1.velocity = DevPhysics.collisionVelocity(var27, var13.normal, var1.guiding);
                                if (!var15 && var1.velocity.len() < 0.15 && var13.normal.y() > 0.5) {
                                    var1.velocity = new DevPhysics.Vec(var1.velocity.x(), 0.1, var1.velocity.z());
                                }

                                var12 = var14.add(var13.normal.mul(0.035));
                                if (var15) {
                                    DevPhysics.Vec var16 = DevPhysics.remainingGlide(var1.velocity, var13.distance, var9);
                                    double var17 = var16.len();
                                    if (var17 > 0.005) {
                                        DevPhysics.Vec var19 = var12.add(var16);
                                        DevPhysics.Vec var20 = var16.unit();
                                        if (!loaded(var5, var12) || !loaded(var5, var19)) {
                                            this.detonate(var1);
                                            return;
                                        }

                                        DevWeapon.Impact var21 = this.collision(var5, var12, var20, var17);
                                        if (var21 == null) {
                                            var12 = var19;
                                        } else {
                                            var12 = var12.add(var20.mul(Math.max(0.0, var21.distance - 0.055)))
                                                .add(var21.normal.mul(0.035));
                                            var1.velocity = DevPhysics.collisionVelocity(var1.velocity, var21.normal, var1.guiding);
                                        }
                                    }
                                }

                                if ((!var15 || var27.y() < -0.165) && this.tick - var1.lastBounce > 2) {
                                    var1.bounces++;
                                    var1.lastBounce = this.tick;
                                    fx(at(var5, var12), Particle.ELECTRIC_SPARK, 12, 0.2, 0.1);
                                    sound(at(var5, var12), "minecraft:block.anvil.hit", 0.55F, 1.65F);
                                }
                            }

                            if (!var3.teleport(at(var5, var12.sub(new DevPhysics.Vec(0.0, 0.49, 0.0))))) {
                                this.detonate(var1);
                            } else {
                                if (var1.locking && DevPhysics.arrived(var12, var7)) {
                                    var1.velocity = DevPhysics.ZERO;
                                }

                                var3.setVelocity(bv(DevPhysics.ZERO));
                                if (this.tick % 2 == 0) {
                                    fx(at(var5, var12), Particle.ELECTRIC_SPARK, 3, 0.16, 0.01);
                                    dust(at(var5, var12), 3, 0.12);
                                    fx(at(var5, var12), Particle.SMOKE, 1, 0.12, 0.01);
                                }

                                if (this.equipped(var2) && this.tick % 5 == 0) {
                                    Text.actionDirect(
                                        var2,
                                        "&bD.E.V. &8| &f"
                                            + (
                                                var1.locking
                                                    ? (DevPhysics.arrived(var12, var7) ? "POSITION LOCKED" : "POSITION LOCK")
                                                    : (var1.guiding ? "VECTOR OVERRIDE" : "IN FLIGHT")
                                            )
                                            + " &8| &7"
                                            + var1.bounces
                                            + " bounces &8| &cF: DETONATE"
                                    );
                                }
                            }
                        } else {
                            this.detonate(var1);
                        }
                    } else {
                        if (var1.guiding && this.tick % 5 == 0) {
                            Text.actionDirect(
                                var2,
                                "&bD.E.V. &8| &f"
                                    + (var1.locking ? "POSITION LOCKED" : "VECTOR OVERRIDE")
                                    + " &8| &7HELD &8| &cF: DETONATE"
                            );
                        }
                    }
                }
            } else {
                this.active.remove(var1.owner, var1);
                this.cleanup(var1);
            }
        }
    }

    private static boolean loaded(World var0, DevPhysics.Vec var1) {
        return var0.isChunkLoaded((int)Math.floor(var1.x()) >> 4, (int)Math.floor(var1.z()) >> 4);
    }

    private DevWeapon.Impact collision(World var1, DevPhysics.Vec var2, DevPhysics.Vec var3, double var4) {
        DevWeapon.Impact var6 = null;
        DevPhysics.Vec[] var7 = new DevPhysics.Vec[]{
            DevPhysics.ZERO,
            new DevPhysics.Vec(0.32, 0.0, 0.0),
            new DevPhysics.Vec(-0.32, 0.0, 0.0),
            new DevPhysics.Vec(0.0, 0.32, 0.0),
            new DevPhysics.Vec(0.0, -0.32, 0.0),
            new DevPhysics.Vec(0.0, 0.0, 0.32),
            new DevPhysics.Vec(0.0, 0.0, -0.32)
        };

        for (DevPhysics.Vec var11 : var7) {
            DevPhysics.Vec var12 = var2.add(var11);
            DevPhysics.Vec var13 = var12.add(var3.mul(var4));
            if (loaded(var1, var12) && loaded(var1, var13)) {
                RayTraceResult var14 = var1.rayTraceBlocks(at(var1, var12), bv(var3), var4, FluidCollisionMode.NEVER, true);
                if (var14 != null) {
                    BlockFace var15 = var14.getHitBlockFace();
                    if (var15 != null) {
                        DevPhysics.Vec var16 = vec(var15.getDirection());
                        if (!(var3.dot(var16) >= -1.0E-5)) {
                            double var17 = vec(var14.getHitPosition()).sub(var12).len();
                            if (var6 == null || var17 < var6.distance) {
                                var6 = new DevWeapon.Impact(var17, var16);
                            }
                        }
                    }
                }
            }
        }

        return var6;
    }

    private TNTPrimed devBlast(EntityDamageByEntityEvent var1) {
        Entity var2 = var1.getDamager();
        if (!(var2 instanceof TNTPrimed)) {
            var2 = var1.getDamageSource().getDirectEntity();
        }

        return var2 instanceof TNTPrimed var3 && var3.getPersistentDataContainer().has(this.ownerKey) ? var3 : null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void reduceSelfDamage(EntityDamageByEntityEvent var1) {
        if (var1.getEntity() instanceof Player var2) {
            TNTPrimed var4 = this.devBlast(var1);
            if (var4 != null) {
                if (var2.getUniqueId()
                    .toString()
                    .equals(var4.getPersistentDataContainer().get(this.ownerKey, PersistentDataType.STRING))) {
                    var1.setDamage(Math.min(2.0, Math.max(0.0, var1.getDamage() * 0.16)));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void blastJump(EntityDamageByEntityEvent var1) {
        if (var1.getEntity() instanceof Player var2) {
            TNTPrimed var4 = this.devBlast(var1);
            if (var4 != null) {
                if (var2.getUniqueId()
                    .toString()
                    .equals(var4.getPersistentDataContainer().get(this.ownerKey, PersistentDataType.STRING))) {
                    if (this.blastHandled.put(var4.getUniqueId(), this.tick) == null && !var1.isCancelled()) {
                        this.queueJump(var2, center(var4), this.momentumAtBlast(var2, var4));
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void explosionJumpFallback(EntityExplodeEvent var1) {
        if (var1.getEntity() instanceof TNTPrimed var2 && !this.blastHandled.containsKey(var2.getUniqueId())) {
            String var10 = var2.getPersistentDataContainer().get(this.ownerKey, PersistentDataType.STRING);
            if (var10 != null) {
                Player var4;
                try {
                    var4 = Bukkit.getPlayer(UUID.fromString(var10));
                } catch (IllegalArgumentException var9) {
                    return;
                }

                if (var4 != null && !var4.isDead() && var4.getWorld().equals(var1.getLocation().getWorld())) {
                    DevPhysics.Vec var5 = pos(var1.getLocation()).add(new DevPhysics.Vec(0.0, 0.49, 0.0));
                    DevPhysics.Vec var6 = pos(var4.getLocation()).add(new DevPhysics.Vec(0.0, 0.8, 0.0)).sub(var5);
                    double var7 = var6.len();
                    if (!(var7 > 7.5)) {
                        if (!(var7 > 0.1)
                            || var4.getWorld()
                                    .rayTraceBlocks(
                                        at(var4.getWorld(), var5), bv(var6.unit()), var7, FluidCollisionMode.NEVER, true
                                    )
                                == null) {
                            this.blastHandled.put(var2.getUniqueId(), this.tick);
                            this.queueJump(var4, var5, this.momentumAtBlast(var4, var2));
                        }
                    }
                }
            }
        }
    }

    private DevPhysics.Vec momentumAtBlast(Player var1, TNTPrimed var2) {
        DevWeapon.BlastMomentum var3 = this.blastMomentum.remove(var2.getUniqueId());
        if (var3 != null) {
            return var3.velocity();
        }

        DevWeapon.Shot var4 = this.active.get(var1.getUniqueId());
        return var4 != null && var4.tnt.getUniqueId().equals(var2.getUniqueId())
            ? DevPhysics.flightMomentum(var4.held, var4.velocity, vec(var2.getVelocity()))
            : vec(var2.getVelocity()).cap(2.8);
    }

    private void queueJump(Player var1, DevPhysics.Vec var2, DevPhysics.Vec var3) {
        try (OwnParticles.Scope own = OwnParticles.by(var1)) {
            DevPhysics.Vec var4 = pos(var1.getLocation()).add(new DevPhysics.Vec(0.0, 0.8, 0.0)).sub(var2);
            double var5 = var4.len();
            DevPhysics.Vec var7 = DevPhysics.jump(var4, vec(var1.getVelocity()), var5, var3);
            World var8 = var1.getWorld();
            this.protectLanding(var1);
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (var1.isOnline() && !var1.isDead() && var1.getWorld().equals(var8)) {
                    this.protectLanding(var1);
                    var1.setVelocity(bv(var7));
                    fx(var1.getLocation(), Particle.ELECTRIC_SPARK, 16, 0.35, 0.1);
                }
            });
        }
    }

    private static void dust(Location var0, int var1, double var2) {
        OwnParticles.spawn(var0.getWorld(), Particle.DUST, var0, var1, var2, var2, var2, 0.0, CYAN);
    }

    private static void fx(Location var0, Particle var1, int var2, double var3, double var5) {
        OwnParticles.spawn(var0.getWorld(), var1, var0, var2, var3, var3, var3, var5);
    }

    private static void sound(Location var0, String var1, float var2, float var3) {
        var0.getWorld().playSound(var0, var1, var2, var3);
    }

    private record BlastMomentum(int savedAt, DevPhysics.Vec velocity) {
    }

    private record Impact(double distance, DevPhysics.Vec normal) {
    }

    private static final class LandingProtection {
        final int started;
        final World world;
        boolean airborne;

        LandingProtection(int var1, World var2, boolean var3) {
            this.started = var1;
            this.world = var2;
            this.airborne = var3;
        }
    }

    private static final class Shot {
        final UUID owner;
        final TNTPrimed tnt;
        final boolean caught;
        final Entity oldSource;
        final String oldOwner;
        final int oldFuse;
        boolean held = true;
        boolean guiding;
        boolean locking;
        int charge;
        int flight;
        int bounces;
        int lastBounce = -100;
        int firstGuideInput = -100;
        int lastGuideInput = -100;
        DevPhysics.Vec velocity = DevPhysics.ZERO;

        Shot(UUID var1, TNTPrimed var2, boolean var3, Entity var4, String var5, int var6) {
            this.owner = var1;
            this.tnt = var2;
            this.caught = var3;
            this.oldSource = var4;
            this.oldOwner = var5;
            this.oldFuse = var6;
        }
    }
}
