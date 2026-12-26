package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class HudPreference {
    private HudPreference() {
    }

    public static boolean hidden(SpreeCorePlugin var0, Player var1) {
        return var0 != null && var0.data() != null && var0.data().get(var1.getUniqueId()).hideHud;
    }

    private static boolean matches(Command var0, String[] var1) {
        return var0.getName().equalsIgnoreCase("spree")
            && var1.length > 0
            && (var1[0].equalsIgnoreCase("hud") || var1[0].equalsIgnoreCase("actionbar"));
    }

    public static boolean command(SpreeCorePlugin var0, CommandSender var1, Command var2, String[] var3) {
        if (!matches(var2, var3)) {
            return false;
        }

        if (var1 instanceof Player var4) {
            String var5 = var3.length == 1 ? "toggle" : var3[1].toLowerCase(Locale.ROOT);
            if (var3.length <= 2 && Set.of("on", "off", "toggle", "status").contains(var5)) {
                PlayerDataStore var6 = var0.data();
                PlayerDataStore.Profile var7 = var6.get(var4.getUniqueId());
                if (!var5.equals("status")) {
                    boolean var10000;
                    label48: {
                        String var9 = var5;
                        switch (var5.hashCode()) {
                            case 3551:
                                if (var9.equals("on")) {
                                    var10000 = false;
                                    break label48;
                                }
                                break;
                            case 109935:
                                if (var9.equals("off")) {
                                    var10000 = true;
                                    break label48;
                                }
                        }

                        var10000 = !var7.hideHud;
                    }

                    boolean var8 = var10000;
                    if (var7.hideHud != var8) {
                        var7.hideHud = var8;
                        var6.dirty();
                        var6.save();
                        SpreeUi20.flushHud();
                    }
                }

                Text.send(
                    var4,
                    "&9Spree action bar: "
                        + (var7.hideHud ? "&cOFF" : "&aON")
                        + "&7. &f/spree actionbar "
                        + (var7.hideHud ? "on" : "off")
                );
                return true;
            } else {
                Text.send(var4, "&7Usage: &f/spree actionbar [on|off|toggle|status]");
                return true;
            }
        } else {
            Text.send(var1, "&cThis is a personal player setting.");
            return true;
        }
    }

    public static List<String> complete(CommandSender var0, Command var1, String[] var2, List<String> var3) {
        if (var1.getName().equalsIgnoreCase("spree") && var0 instanceof Player) {
            if (var2.length <= 1) {
                LinkedHashSet var8 = new LinkedHashSet();
                if (var3 != null) {
                    var8.addAll(var3);
                }

                String var5 = var2.length == 0 ? "" : var2[0].toLowerCase(Locale.ROOT);

                for (String var6 : List.of("hud", "actionbar")) {
                    if (var6.startsWith(var5)) {
                        var8.add(var6);
                    }
                }

                return new ArrayList<>(var8);
            } else if (var2.length == 2 && matches(var1, var2)) {
                String var4 = var2[1].toLowerCase(Locale.ROOT);
                return List.of("on", "off", "toggle", "status").stream().filter(var1x -> var1x.startsWith(var4)).toList();
            } else {
                return var3;
            }
        } else {
            return var3;
        }
    }
}
