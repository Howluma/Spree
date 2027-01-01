package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CoreCommands implements CommandExecutor, TabCompleter {
    private final SpreeCorePlugin plugin;
    private final Map<String, Long> adminResets = new HashMap<>();

    CoreCommands(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    private void message(CommandSender to, String msg) {
        Text.send(to, this.plugin.prefix() + msg);
    }

    private boolean admin(CommandSender sender) {
        if (sender.hasPermission("spree.admin")) {
            return true;
        }

        this.message(sender, "&cNo permission.");
        return false;
    }

    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player p) {
            return p;
        } else {
            this.message(sender, "&cThis command requires a player.");
            return null;
        }
    }

    @Override
    public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
        return HudPreference.command(this.plugin, var1, var2, var4) || OwnParticles.command(this.plugin, var1, var2, var4) ? true : Season17Admin.command(this, var1, var2, var4);
    }

    public void withdraw(Player player, String[] args) {
        if (!player.hasPermission("spree.withdraw")) {
            this.message(player, "&cYou cannot withdraw Spree.");
        } else if (!this.plugin.getConfig().getBoolean("spree.withdrawal.enabled", true)) {
            this.message(player, "&cSpree withdrawal is disabled.");
        } else if (args.length > 2) {
            this.message(player, "&cUsage: /spree withdraw [amount|all]");
        } else {
            int streak = this.plugin.streaks().streak(player);
            if (streak <= 0) {
                this.message(player, "&cYou must have a positive Spree to withdraw.");
            } else {
                int amount = streak;
                if (args.length == 2 && !args[1].equalsIgnoreCase("all")) {
                    try {
                        amount = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ex) {
                        this.message(player, "&cUsage: /spree withdraw [amount|all]");
                        return;
                    }
                }

                StreakManager.WithdrawalResult result = this.plugin.streaks().withdrawSpree(player, amount);
                if (!result.success()) {
                    this.message(player, "&c" + result.message());
                } else {
                    this.message(
                        player,
                        "&aWithdrew &9&l" + result.amount() + " &aSpree item(s). &7Remaining Spree: &9&l" + result.remaining()
                    );
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 0.85F);
                }
            }
        }
    }

    public PlayerDataStore.Profile lookup(String input) {
        try {
            UUID id = UUID.fromString(input);
            return this.plugin.data().get(id);
        } catch (IllegalArgumentException var3) {
            Player online = Bukkit.getPlayerExact(input);
            return online != null
                ? this.plugin.data().get(online)
                : this.plugin.data().all().stream().filter(p -> p.name.equalsIgnoreCase(input)).findFirst().orElse(null);
        }
    }

    private Integer number(CommandSender sender, String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            this.message(sender, "&cInvalid number: " + s);
            return null;
        }
    }

    private void legendaryHelp(CommandSender sender) {
        Text.send(sender, "&9&lLEGENDARY &7- 7 weapons | SMPCore rituals");
        Text.send(sender, "&f/legendary list &7| &f/legendary status &7(admin)");
        Text.send(sender, "&f/legendary give <weapon> [player] &7(admin)");
        Text.send(sender, "&f/legendary refresh &7(refresh held weapon lore)");
        Text.send(sender, "&7Weapons: &f" + String.join(", ", LegendaryType.ids()));
    }

    public void legendaryCommand(CommandSender sender, String[] args) {
        if (!PublicLegendaryCatalog.command(this, sender, args)) {
            if (args.length > 0 && args[0].equalsIgnoreCase("refresh")) {
                Player p = this.requirePlayer(sender);
                if (p != null) {
                    this.plugin.legendaries().refreshHeld(p);
                }
            } else if (this.admin(sender)) {
                if (args.length == 0) {
                    if (sender instanceof Player p) {
                        this.plugin.menus().openLegendary(p);
                    } else {
                        this.legendaryHelp(sender);
                    }
                } else {
                    String cmd = args[0].toLowerCase(Locale.ROOT);
                    String var4 = cmd;
                    byte var5 = -1;
                    switch (var4.hashCode()) {
                        case -892481550:
                            if (var4.equals("status")) {
                                var5 = 1;
                            }
                            break;
                        case 3173137:
                            if (var4.equals("give")) {
                                var5 = 3;
                            }
                            break;
                        case 3322014:
                            if (var4.equals("list")) {
                                var5 = 0;
                            }
                            break;
                        case 97618791:
                            var4.equals("forge");
                            if (false) {
                                var5 = 4;
                            }
                            break;
                        case 1085444827:
                            if (var4.equals("refresh")) {
                                var5 = 2;
                            }
                    }

                    switch (var5) {
                        case 0:
                            this.legendaryHelp(sender);
                            break;
                        case 1:
                            for (LegendaryType t : LegendaryType.values()) {
                                Text.send(sender, "&9" + t.display + " &7- " + this.plugin.forges().status(t));
                            }
                            break;
                        case 2:
                            Player p = this.requirePlayer(sender);
                            if (p != null) {
                                this.plugin.legendaries().refreshHeld(p);
                            }
                            break;
                        case 3:
                            if (!sender.hasPermission("spree.legendary.give")) {
                                this.message(sender, "&cNo permission.");
                                return;
                            }

                            if (args.length < 2) {
                                this.message(sender, "&cUsage: /legendary give <weapon> [player]");
                                return;
                            }

                            LegendaryType t = LegendaryType.byId(args[1]);
                            if (t == null) {
                                this.message(sender, "&cUnknown weapon.");
                                return;
                            }

                            Player recipient = args.length > 2
                                ? Bukkit.getPlayerExact(args[2])
                                : (sender instanceof Player px ? px : null);
                            if (recipient == null) {
                                this.message(sender, "&cRecipient not online.");
                                return;
                            }

                            Map<Integer, ItemStack> unused = recipient.getInventory()
                                .addItem(this.plugin.legendaries().create(t, t == LegendaryType.BLOODSBANE));

                            for (ItemStack stack : unused.values()) {
                                recipient.getWorld().dropItemNaturally(recipient.getLocation(), stack);
                            }

                            this.message(sender, "&aGiven &f" + t.display + " &ato &f" + recipient.getName());
                            break;
                        case 4:
                            if (!this.admin(sender)) {
                                return;
                            }

                            if (args.length < 3) {
                                this.message(sender, "&cUsage: /legendary forge <end|reset> <weapon>");
                                return;
                            }

                            LegendaryType forgeType = LegendaryType.byId(args[2]);
                            if (forgeType == null || !forgeType.forgeable()) {
                                this.message(sender, "&cUnknown craftable legendary.");
                                return;
                            }
                            boolean success = switch (args[1].toLowerCase(Locale.ROOT)) {
                                case "end" -> this.plugin.forges().end(forgeType);
                                case "reset" -> this.plugin.forges().reset(forgeType);
                                default -> false;
                            };
                            this.message(
                                sender,
                                success
                                    ? "&aForge updated: &f" + forgeType.display
                                    : "&cLegendary acquisition is handled by SMPCore rituals."
                            );
                            break;
                        default:
                            this.legendaryHelp(sender);
                    }
                }
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
        List var5 = Season17Admin.complete(var1, var2, var4);
        return OwnParticles.complete(var1, var2, var4, HudPreference.complete(var1, var2, var4, var5));
    }
}
