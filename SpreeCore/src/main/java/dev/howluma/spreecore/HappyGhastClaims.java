package dev.howluma.spreecore;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HappyGhast;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Claimed happy ghasts. Shift right click with a shovel claims one, and does the same again to open its menu. The claim
 * is saved on the ghast itself. A claimed ghast takes no damage, and has no AI unless its owner or a player they added
 * sits in the front seat. Others can only ride along behind such a driver.
 */
final class HappyGhastClaims implements Listener, TabExecutor {
    static final String ENABLED = "happy-ghasts.claiming";
    private static final NamespacedKey OWNER = new NamespacedKey("spreecore", "ghast_owner");
    private static final NamespacedKey DRIVERS = new NamespacedKey("spreecore", "ghast_drivers");
    private static final int SEATS = 4;
    private static final int HEADS = 45;
    /** The game lets nobody steer while this runs. It counts down each tick, so it is renewed more often than that. */
    private static final int STILL_TICKS = 10;
    private static HappyGhastClaims active;
    private final SpreeCorePlugin plugin;
    /** Ghasts that carry only players who may not drive. */
    private final Set<HappyGhast> held = new HashSet<>();
    private final Map<UUID, Integer> warned = new HashMap<>();
    private BukkitTask holding;

    private HappyGhastClaims(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    static void install(SpreeCorePlugin plugin) {
        active = new HappyGhastClaims(plugin);
        Bukkit.getPluginManager().registerEvents(active, plugin);
        plugin.getCommand("ghast").setExecutor(active);
        plugin.getCommand("ghast").setTabCompleter(active);
        for (World world : Bukkit.getWorlds()) {
            world.getEntitiesByClass(HappyGhast.class).forEach(active::later);
        }
    }

    record Person(UUID id, String name) {
        static Person of(OfflinePlayer player) {
            return new Person(player.getUniqueId(), player.getName() == null ? player.getUniqueId().toString() : player.getName());
        }

        static Person read(String text) {
            String[] parts = text.split(" ", 2);
            return new Person(UUID.fromString(parts[0]), parts.length > 1 ? parts[1] : parts[0]);
        }

        @Override
        public String toString() {
            return this.id + " " + this.name;
        }
    }

    static Person owner(HappyGhast ghast) {
        String saved = ghast.getPersistentDataContainer().get(OWNER, PersistentDataType.STRING);
        return saved == null ? null : Person.read(saved);
    }

    static Map<UUID, Person> drivers(HappyGhast ghast) {
        Map<UUID, Person> drivers = new LinkedHashMap<>();
        for (String saved : ghast.getPersistentDataContainer().getOrDefault(DRIVERS, PersistentDataType.STRING, "").split(";")) {
            if (!saved.isEmpty()) {
                Person person = Person.read(saved);
                drivers.put(person.id(), person);
            }
        }

        return drivers;
    }

    private static boolean claimed(Entity entity) {
        return entity instanceof HappyGhast ghast && ghast.getPersistentDataContainer().has(OWNER);
    }

    private static boolean owns(Entity player, HappyGhast ghast) {
        Person owner = owner(ghast);
        return owner != null && owner.id().equals(player.getUniqueId());
    }

    private static boolean mayDrive(Entity rider, HappyGhast ghast) {
        return rider instanceof Player && (owns(rider, ghast) || drivers(ghast).containsKey(rider.getUniqueId()));
    }

    /** Admins can change and remove every claim. They still cannot drive without being added. */
    private static boolean mayManage(Player player, HappyGhast ghast) {
        return ghast.isValid() && claimed(ghast) && (owns(player, ghast) || player.hasPermission("spree.admin"));
    }

    private static boolean harnessed(HappyGhast ghast) {
        return !ghast.getEquipment().getItem(EquipmentSlot.BODY).isEmpty();
    }

    private static boolean driven(HappyGhast ghast) {
        List<Entity> riders = ghast.getPassengers();
        return !riders.isEmpty() && harnessed(ghast) && mayDrive(riders.getFirst(), ghast);
    }

    // Moving

    private void later(HappyGhast ghast) {
        if (claimed(ghast)) {
            Bukkit.getScheduler().runTask(this.plugin, () -> this.update(ghast));
        }
    }

    /** The front seat drives, so a driver goes there. Without one the ghast stays where it is. */
    private void update(HappyGhast ghast) {
        if (!ghast.isValid() || !claimed(ghast)) {
            this.held.remove(ghast);
            return;
        }

        List<Entity> riders = ghast.getPassengers();
        if (!driven(ghast)) {
            Entity driver = riders.stream().filter(rider -> mayDrive(rider, ghast)).findFirst().orElse(null);
            if (driver != null && harnessed(ghast)) {
                riders.forEach(ghast::removePassenger);
                ghast.addPassenger(driver);
                riders.stream().filter(rider -> rider != driver).forEach(ghast::addPassenger);
            }
        }

        boolean driven = driven(ghast);
        if (ghast.hasAI() != driven) {
            ghast.setAI(driven);
            ghast.setVelocity(new Vector());
        }

        if (driven || ghast.isEmpty()) {
            this.held.remove(ghast);
        } else {
            this.held.add(ghast);
            holdStill(ghast);
            if (this.holding == null) {
                this.holding = Bukkit.getScheduler().runTaskTimer(this.plugin, this::hold, STILL_TICKS / 2, STILL_TICKS / 2);
            }
        }
    }

    private void hold() {
        this.held.removeIf(ghast -> !ghast.isValid() || !claimed(ghast) || ghast.isEmpty() || driven(ghast));
        this.held.forEach(HappyGhastClaims::holdStill);
        if (this.held.isEmpty()) {
            this.holding.cancel();
            this.holding = null;
        }
    }

    private static void holdStill(HappyGhast ghast) {
        try {
            for (Method method : MethodCache.declared(net.minecraft.world.entity.animal.happyghast.HappyGhast.class, "setServerStillTimeout")) {
                method.setAccessible(true);
                method.invoke(((CraftEntity) ghast).getHandle(), STILL_TICKS);
            }
        } catch (ReflectiveOperationException error) {
            // Without this a rider could steer, so nobody stays on.
            ghast.eject();
            Season3.warn("happy ghast seat", error);
        }
    }

    /** A loaded chunk, a portal, or a player who logs in on their ghast. */
    @EventHandler
    public void added(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof HappyGhast ghast) {
            this.later(ghast);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void mount(EntityMountEvent event) {
        if (event.getMount() instanceof HappyGhast ghast && claimed(ghast)) {
            if (mayDrive(event.getEntity(), ghast) || driven(ghast)) {
                this.later(ghast);
            } else {
                // Riders can be put back in their seats by update(), and then a driver is always first.
                event.setCancelled(true);
                if (event.getEntity() instanceof Player player) {
                    this.refuse(player, ghast);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void dismount(EntityDismountEvent event) {
        if (event.getDismounted() instanceof HappyGhast ghast) {
            this.later(ghast);
        }
    }

    /** The game saves a ghast with its last rider and takes it out of the world. That is only right for the owner. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void quit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        this.warned.remove(player.getUniqueId());
        if (player.getVehicle() instanceof HappyGhast ghast && claimed(ghast) && !owns(player, ghast)) {
            player.leaveVehicle();
        }
    }

    // Damage

    private static void protect(EntityDamageEvent event) {
        if (event.getCause() != DamageCause.KILL && event.getCause() != DamageCause.VOID && claimed(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** First, so that abilities which react to a hit never see one. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void early(EntityDamageEvent event) {
        protect(event);
    }

    /** Again at the end, in case something allowed the damage after all. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void late(EntityDamageEvent event) {
        protect(event);
    }

    @EventHandler(ignoreCancelled = true)
    public void burn(EntityCombustEvent event) {
        if (claimed(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    // Clicking

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void interact(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof HappyGhast ghast)) {
            return;
        }

        Player player = event.getPlayer();
        boolean main = event.getHand() == EquipmentSlot.HAND;
        if (player.isSneaking() && Tag.ITEMS_SHOVELS.isTagged(player.getInventory().getItemInMainHand().getType())) {
            if (claimed(ghast)) {
                event.setCancelled(true);
                if (main && mayManage(player, ghast)) {
                    this.menu(player, ghast, 0);
                } else if (main) {
                    this.refuse(player, ghast);
                }
            } else if (this.plugin.getConfig().getBoolean(ENABLED, true)) {
                event.setCancelled(true);
                if (main) {
                    this.claim(player, ghast);
                }
            }
        } else if (claimed(ghast) && !mayDrive(player, ghast)) {
            // Also keeps the harness, leads, name tags and feeding away from other players.
            event.setCancelled(true);
            if (!main) {
                return;
            }

            if (!player.isSneaking() && driven(ghast) && ghast.getPassengers().size() < SEATS) {
                if (player.getVehicle() == null) {
                    ghast.addPassenger(player);
                }
            } else {
                this.refuse(player, ghast);
            }
        } else if (claimed(ghast) && main && !player.isSneaking() && ghast.getPassengers().size() >= SEATS && !driven(ghast)) {
            // Riders who were left behind do not lock a driver out.
            ghast.removePassenger(ghast.getPassengers().getLast());
        }
    }

    private void refuse(Player player, HappyGhast ghast) {
        int now = Bukkit.getCurrentTick();
        Integer last = this.warned.get(player.getUniqueId());
        if (last == null || now - last >= 40) {
            this.warned.put(player.getUniqueId(), now);
            Season3.msg(player, "§cThis happy ghast belongs to §f" + owner(ghast).name() + "§c. Only they can let you drive it.");
        }
    }

    private void claim(Player player, HappyGhast ghast) {
        boolean used = ghast.getPassengers().stream().anyMatch(rider -> rider != player)
            || ghast.isLeashed() && ghast.getLeashHolder() instanceof Player holder && holder != player;
        if (used) {
            Season3.msg(player, "§cSomebody else is using this happy ghast.");
            return;
        }

        ghast.getPersistentDataContainer().set(OWNER, PersistentDataType.STRING, Person.of(player).toString());
        this.update(ghast);
        ghast.getWorld().spawnParticle(Particle.HEART, ghast.getLocation().add(0.0, ghast.getHeight() / 2.0, 0.0), 12, 2.0, 1.5, 2.0);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.4F);
        Season3.msg(player, "§aYou claimed this happy ghast. §7Shift right-click it with a shovel again to add players or unclaim it.");
    }

    private void unclaim(Player player, HappyGhast ghast) {
        PersistentDataContainer data = ghast.getPersistentDataContainer();
        data.remove(OWNER);
        data.remove(DRIVERS);
        this.held.remove(ghast);
        ghast.setVelocity(new Vector());
        ghast.setAI(true);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.7F, 1.4F);
        Season3.msg(player, "§eThis happy ghast is no longer claimed. §7Anyone can claim it now.");
    }

    private void add(Player player, HappyGhast ghast, Person person) {
        if (person.id().equals(owner(ghast).id())) {
            Season3.msg(player, "§f" + person.name() + " §cowns this happy ghast.");
            return;
        }

        Map<UUID, Person> drivers = drivers(ghast);
        if (drivers.putIfAbsent(person.id(), person) != null) {
            Season3.msg(player, "§f" + person.name() + " §ccan already drive this happy ghast.");
            return;
        }

        this.save(ghast, drivers);
        Season3.msg(player, "§f" + person.name() + " §acan now drive this happy ghast.");
        Player other = Bukkit.getPlayer(person.id());
        if (other != null && other != player) {
            Season3.msg(other, "§aYou can now drive §f" + owner(ghast).name() + "§a's happy ghast.");
        }
    }

    private void remove(Player player, HappyGhast ghast, String name, UUID id) {
        Map<UUID, Person> drivers = drivers(ghast);
        Person found = drivers.values().stream().filter(person -> person.id().equals(id) || person.name().equalsIgnoreCase(name)).findFirst().orElse(null);
        if (found == null) {
            Season3.msg(player, "§f" + name + " §cis not on the list of this happy ghast.");
            return;
        }

        drivers.remove(found.id());
        this.save(ghast, drivers);
        Season3.msg(player, "§f" + found.name() + " §ecan no longer drive this happy ghast.");
    }

    private void save(HappyGhast ghast, Map<UUID, Person> drivers) {
        if (drivers.isEmpty()) {
            ghast.getPersistentDataContainer().remove(DRIVERS);
        } else {
            ghast.getPersistentDataContainer().set(DRIVERS, PersistentDataType.STRING, String.join(";", drivers.values().stream().map(Person::toString).toList()));
        }

        this.update(ghast);
    }

    // Menu

    private void menu(Player player, HappyGhast ghast, int wanted) {
        Person owner = owner(ghast);
        Map<UUID, Person> drivers = drivers(ghast);
        List<Person> people = new ArrayList<>(drivers.values());
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.getUniqueId().equals(owner.id()) && !drivers.containsKey(online.getUniqueId()) && player.canSee(online)) {
                people.add(Person.of(online));
            }
        }

        int last = Math.max(0, (people.size() - 1) / HEADS);
        int page = Math.clamp(wanted, 0, last);
        Season3.Menu menu = Season3.menu(player, "Happy Ghast", 54);
        for (int index = page * HEADS; index < Math.min(people.size(), (page + 1) * HEADS); index++) {
            Person person = people.get(index);
            boolean added = drivers.containsKey(person.id());
            Season3.slot(menu, index - page * HEADS, head(person, added), this.action(player, ghast, () -> {
                if (added) {
                    this.remove(player, ghast, person.name(), person.id());
                } else {
                    this.add(player, ghast, person);
                }

                this.menu(player, ghast, page);
            }));
        }

        if (page > 0) {
            Season3.btn(menu, 45, "back", "Previous", "ARROW", List.of(), this.action(player, ghast, () -> this.menu(player, ghast, page - 1)));
        }

        Season3.slot(menu, 48, icon(Material.BOOK, "§bOwned by " + owner.name(), List.of(
            "§7Players you add can drive it.",
            "§7Others can only ride along with a driver.",
            "§7It takes no damage and stays where you leave it."
        )), null);
        Season3.slot(menu, 50, icon(Material.BARRIER, "§cUnclaim", List.of("§7Anyone can drive or claim it afterwards.", "", "§eClick to unclaim")), this.action(player, ghast, () -> {
            player.closeInventory();
            this.unclaim(player, ghast);
        }));
        if (page < last) {
            Season3.btn(menu, 53, "next", "Next", "ARROW", List.of(), this.action(player, ghast, () -> this.menu(player, ghast, page + 1)));
        }

        Season3.show(player, menu);
    }

    /** The claim can change while the menu is open. */
    private Runnable action(Player player, HappyGhast ghast, Runnable change) {
        return () -> {
            if (mayManage(player, ghast)) {
                change.run();
            } else {
                player.closeInventory();
                Season3.msg(player, "§cYou can no longer change this happy ghast.");
            }
        };
    }

    /** Without a model from the resource pack, which has none for these. */
    private static ItemStack icon(Material material, String name, List<String> lore) {
        ItemStack icon = new ItemStack(material);
        icon.editMeta(meta -> {
            meta.setDisplayName(name);
            meta.setLore(lore);
        });
        return icon;
    }

    private static ItemStack head(Person person, boolean added) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.editMeta(SkullMeta.class, meta -> {
            Player online = Bukkit.getPlayer(person.id());
            if (online != null) {
                meta.setPlayerProfile(online.getPlayerProfile());
            }

            meta.setDisplayName((added ? "§a" : "§f") + person.name());
            meta.setLore(added ? List.of("§a✔ Can drive", "", "§eClick to remove") : List.of("§7Cannot drive", "", "§eClick to add"));
            meta.setEnchantmentGlintOverride(added);
        });
        return head;
    }

    // Command

    /** The ghast this player sits on or looks at, or else the closest one they own. */
    private static HappyGhast target(Player player) {
        if (player.getVehicle() instanceof HappyGhast ghast) {
            return ghast;
        }

        RayTraceResult seen = player.getWorld().rayTraceEntities(player.getEyeLocation(), player.getLocation().getDirection(), 20.0, entity -> entity instanceof HappyGhast);
        if (seen != null) {
            return (HappyGhast) seen.getHitEntity();
        }

        return player.getWorld().getNearbyEntitiesByType(HappyGhast.class, player.getLocation(), 16.0, ghast -> owns(player, ghast)).stream()
            .min(java.util.Comparator.comparingDouble(ghast -> ghast.getLocation().distanceSquared(player.getLocation())))
            .orElse(null);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Text.send(sender, "&cThis command requires a player.");
            return true;
        }

        String action = args.length == 0 ? "menu" : args[0].toLowerCase(Locale.ROOT);
        boolean named = action.equals("add") || action.equals("remove");
        if (!named && !List.of("menu", "list", "unclaim").contains(action) || named && args.length != 2) {
            Season3.msg(player, "§7Use §f/ghast add <player>§7, §f/ghast remove <player>§7, §f/ghast list §7or §f/ghast unclaim§7.");
            return true;
        }

        HappyGhast ghast = target(player);
        if (ghast == null) {
            Season3.msg(player, "§cLook at your happy ghast, or stand next to it.");
        } else if (!claimed(ghast)) {
            Season3.msg(player, "§cThis happy ghast is not claimed. §7Shift right-click it with a shovel to claim it.");
        } else if (!mayManage(player, ghast)) {
            this.refuse(player, ghast);
        } else {
            switch (action) {
                case "add" -> {
                    Player online = Bukkit.getPlayerExact(args[1]);
                    OfflinePlayer other = online != null ? online : Bukkit.getOfflinePlayerIfCached(args[1]);
                    if (other == null) {
                        Season3.msg(player, "§cNo player named §f" + args[1] + " §chas been on this server.");
                    } else {
                        this.add(player, ghast, Person.of(other));
                    }
                }
                case "remove" -> this.remove(player, ghast, args[1], null);
                case "list" -> {
                    Map<UUID, Person> drivers = drivers(ghast);
                    Season3.msg(player, "§7Owner: §f" + owner(ghast).name() + "§7. Can also drive: §f"
                        + (drivers.isEmpty() ? "nobody" : String.join(", ", drivers.values().stream().map(Person::name).toList())));
                }
                case "unclaim" -> this.unclaim(player, ghast);
                default -> this.menu(player, ghast, 0);
            }
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> options = List.of();
        if (args.length == 1) {
            options = List.of("add", "remove", "list", "unclaim");
        } else if (args.length == 2 && sender instanceof Player player) {
            if (args[0].equalsIgnoreCase("add")) {
                options = Bukkit.getOnlinePlayers().stream().filter(player::canSee).map(Player::getName).toList();
            } else if (args[0].equalsIgnoreCase("remove")) {
                HappyGhast ghast = target(player);
                options = ghast == null || !mayManage(player, ghast) ? List.of() : drivers(ghast).values().stream().map(Person::name).toList();
            }
        }

        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
