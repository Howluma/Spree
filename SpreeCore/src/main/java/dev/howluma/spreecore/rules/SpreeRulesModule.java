package dev.howluma.spreecore.rules;

import dev.howluma.spreecore.TickSpread;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class SpreeRulesModule implements TabExecutor, AutoCloseable {
    private final JavaPlugin host;
    private final OverflowStore overflow;
    private final RulesListener listener;
    private BukkitTask timer;
    private ItemNormalizer normalizer;
    private CarryPolicy policy;
    private InventoryController controller;
    private int sharpnessMinimum;
    private int sharpnessTarget;
    private boolean closed;

    public SpreeRulesModule(JavaPlugin host) throws IOException {
        this.host = Objects.requireNonNull(host);
        this.overflow = new OverflowStore(host.getDataFolder().toPath().resolve("item-overflow"));
        this.configure();
        this.listener = new RulesListener(this);
        Bukkit.getPluginManager().registerEvents(this.listener, host);
        PluginCommand command = Objects.requireNonNull(host.getCommand("spreerules"), "Missing integrated spreerules command");
        command.setExecutor(this);
        command.setTabCompleter(this);
    }

    public void configure() {
        FileConfiguration config = this.host.getConfig();
        int seconds = config.getInt("item-rules.strength.duration-seconds", 480);
        int invisibility = config.getInt("item-rules.invisibility.duration-seconds", 180);
        int minimum = config.getInt("item-rules.sharpness.minimum-level-to-convert", 1);
        int target = config.getInt("item-rules.sharpness.target-level", 5);
        if (seconds > 0 && seconds <= 107374182 && invisibility >= 0 && invisibility <= 107374182 && minimum >= 1 && target >= 1 && target <= 255) {
            Map<Material, Integer> caps = new EnumMap<>(Material.class);
            caps.put(Material.TOTEM_OF_UNDYING, config.getInt("item-rules.limits.TOTEM_OF_UNDYING", 1));
            caps.put(Material.COBWEB, config.getInt("item-rules.limits.COBWEB", 64));
            caps.put(Material.WIND_CHARGE, config.getInt("item-rules.limits.WIND_CHARGE", 128));
            caps.put(Material.TNT, Math.max(config.getInt("item-rules.limits.TNT", 128), 0));
            caps.put(Material.EXPERIENCE_BOTTLE, config.getInt("item-rules.limits.EXPERIENCE_BOTTLE", 64));
            caps.put(Material.TIPPED_ARROW, config.getInt("item-rules.limits.TIPPED_ARROW", 16));
            CarryPolicy nextPolicy = new CarryPolicy(caps, config.getBoolean("item-rules.count-contained-items", true));
            ItemNormalizer nextNormalizer = new ItemNormalizer(seconds * 20, invisibility * 20, minimum, target);
            InventoryController nextController = new InventoryController(
                this,
                nextNormalizer,
                nextPolicy,
                this.overflow,
                Math.max(0L, config.getLong("item-rules.notification-cooldown-seconds", 3L)) * 1000L
            );
            if (this.timer != null) {
                this.timer.cancel();
            }

            if (this.controller != null) {
                this.controller.close();
            }

            this.normalizer = nextNormalizer;
            this.policy = nextPolicy;
            this.controller = nextController;
            this.sharpnessMinimum = minimum;
            this.sharpnessTarget = target;
            int interval = (int)Math.clamp(config.getLong("item-rules.scan-interval-ticks", 20L), 1L, 72000L);
            this.timer = Bukkit.getScheduler().runTaskTimer(this.host, () -> {
                if (!this.closed) {
                    int tick = Bukkit.getCurrentTick();

                    for (Player player : Bukkit.getOnlinePlayers()) {
                        if (TickSpread.due(player.getUniqueId(), tick, interval)) {
                            this.controller.audit(player);
                        }
                    }
                }
            }, 1L, 1L);
        } else {
            throw new IllegalArgumentException("Invalid item-rules potion duration or Sharpness levels in config.yml");
        }
    }

    public JavaPlugin host() {
        return this.host;
    }

    public Logger getLogger() {
        return this.host.getLogger();
    }

    public ItemNormalizer normalizer() {
        return this.normalizer;
    }

    public CarryPolicy policy() {
        return this.policy;
    }

    public InventoryController controller() {
        return this.controller;
    }

    public OverflowStore overflow() {
        return this.overflow;
    }

    public int sharpnessMinimum() {
        return this.sharpnessMinimum;
    }

    public int sharpnessTarget() {
        return this.sharpnessTarget;
    }

    public boolean isClosed() {
        return this.closed;
    }

    @Override
    public void close() {
        if (!this.closed) {
            this.closed = true;
            if (this.timer != null) {
                this.timer.cancel();
            }

            this.controller.close();
            HandlerList.unregisterAll(this.listener);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "info" : args[0].toLowerCase(Locale.ROOT);
        if (!sub.equals("claim") && !sub.equals("check")) {
            if (!sub.equals("reload")) {
                sender.sendMessage("SpreeCore item rules | " + this.controller.limitsText(sender));
                sender.sendMessage("Existing Sharpness becomes V. Strength II potion items become Strength I (8:00 base).");
                int invisibility = this.host.getConfig().getInt("item-rules.invisibility.duration-seconds", 180);
                if (invisibility > 0) {
                    sender.sendMessage(
                        String.format(Locale.ROOT, "Invisibility potions can only be drunk and last %d:%02d.", invisibility / 60, invisibility % 60)
                    );
                }

                sender.sendMessage("Excess carried items drop at your location. Offhand, cursor and carried containers count.");
                if (sender.hasPermission("spree.admin")) {
                    sender.sendMessage("Older saved overflow is still recoverable with /spreerules claim <player>.");
                }

                if (sender.hasPermission("spree.admin")) {
                    sender.sendMessage("Admin: /spreerules reload | /spreerules check [player] | /spreerules claim [player]");
                }

                return true;
            } else {
                if (!sender.hasPermission("spree.admin")) {
                    sender.sendMessage("You do not have permission.");
                    return true;
                }

                this.host.reloadConfig();

                try {
                    this.configure();
                    sender.sendMessage("SpreeCore item rules reloaded; inventories will be checked next tick.");
                } catch (IllegalArgumentException failure) {
                    sender.sendMessage("Config not applied: " + failure.getMessage());
                }

                return true;
            }
        } else {
            if (!sender.hasPermission("spree.admin")) {
                sender.sendMessage("An admin can check your inventory or recover saved excess items for you.");
                return true;
            }

            Player player = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
            if (player == null) {
                sender.sendMessage("Usage: /spreerules " + sub + " <online-player>");
                return true;
            }

            if (sub.equals("claim")) {
                this.controller.claim(player);
                if (sender != player) {
                    sender.sendMessage("Processed overflow recovery for " + player.getName() + ".");
                }
            } else {
                boolean ok = this.controller.audit(player);
                sender.sendMessage(
                    (ok ? "Checked " : "Could not fully check ") + player.getName() + ": " + this.controller.counts(player)
                );
            }

            return true;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("spree.admin")) {
            return List.of();
        } else if (args.length == 1) {
            return List.of("claim", "reload", "check")
                .stream()
                .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT)))
                .toList();
        } else {
            return args.length != 2 || !args[0].equalsIgnoreCase("check") && !args[0].equalsIgnoreCase("claim")
                ? List.of()
                : Bukkit.getOnlinePlayers()
                    .stream()
                    .map(Player::getName)
                    .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
    }
}
