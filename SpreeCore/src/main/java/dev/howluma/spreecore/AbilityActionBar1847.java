package dev.howluma.spreecore;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

public final class AbilityActionBar1847 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.ActionBar");
    private static final Map<UUID, AbilityActionBar1847.Last> LAST = new HashMap<>();
    private static boolean warned;
    private static Method sender;
    private static final long BURST_REPEAT_MS = 1150L;
    private static final long STATE_REPEAT_MS = 1850L;

    private AbilityActionBar1847() {
    }

    public static void route(Object var0, String var1) {
        SpreeUi20.route(var0, var1);
    }

    private static int hold(int var0) {
        return var0 >= 95 ? 1200 : (var0 >= 75 ? 950 : (var0 >= 50 ? 650 : 200));
    }

    private static void direct(Object var0, String var1) throws Exception {
        if (sender == null) {
            Class var2 = Class.forName("org.bukkit.entity.Player");
            sender = Class.forName("dev.howluma.spreecore.Text").getDeclaredMethod("actionDirect", var2, String.class);
            sender.setAccessible(true);
        }

        try {
            sender.invoke(null, var0, var1);
        } catch (InvocationTargetException var5) {
            Throwable var3 = var5.getCause();
            if (var3 instanceof Exception var6) {
                throw var6;
            } else if (var3 instanceof Error var4) {
                throw var4;
            } else {
                throw var5;
            }
        }
    }

    private static String visible(String var0) {
        return var0.replaceAll("(?i)[&\\u00a7][0-9a-fk-or]", "").trim();
    }

    private static String kind(String var0) {
        String var1 = var0.toLowerCase(Locale.ROOT);

        for (String var5 : new String[]{
            "bloodstorm",
            "bloodlust",
            "relentless",
            "crimson thread",
            "threadstep",
            "static momentum",
            "thunderclap",
            "stormbrand",
            "tempest",
            "frostbite",
            "ice lock",
            "shatterpoint",
            "glacial rift",
            "frozen territory",
            "blood's bane",
            "tundra tanto",
            "blood butcher",
            "darkheart",
            "aquafier",
            "hailstorm"
        }) {
            if (var1.contains(var5)) {
                return var5;
            }
        }

        return var1;
    }

    private static int priority(String var0) {
        String var1 = visible(var0).toLowerCase(Locale.ROOT);
        if (var1.contains("combo") || var1.contains("bloodlust")) {
            return 10;
        } else if (var1.contains("charging")
            || var1.contains("cooldown")
            || var1.contains("ready in")
            || var1.contains("next hit")
            || var1.contains("offhand to dash")
            || var1.contains("offhand: dash")
            || var1.contains("storm is hunting")
            || var1.contains("has ended")) {
            return 30;
        } else if (var1.contains("marked")
            || var1.contains("frozen")
            || var1.contains("shocked")
            || var1.contains("slow")
            || var1.contains("incoming")
            || var1.contains("echo hit")
            || var1.contains("lightning struck")
            || var1.contains("counterattack")
            || var1.contains("discharged")
            || var1.contains("hit by")) {
            return 100;
        } else if (var1.contains("bloodstorm")
            || var1.contains("thunderclap")
            || var1.contains("tempest")
            || var1.contains("threadstep")
            || var1.contains("glacial rift")
            || var1.contains("ice lock")
            || var1.contains("shatterpoint")
            || var1.contains("frostbite")) {
            return 90;
        } else {
            return !var1.contains("relentless")
                    && !var1.contains("crimson thread")
                    && !var1.contains("stormbrand")
                    && !var1.contains("static momentum")
                ? 55
                : 75;
        }
    }

    private static String shorten(String var0) {
        String var1 = visible(var0).toLowerCase(Locale.ROOT);
        if (var1.contains("storm is hunting")) {
            return null;
        }

        if (var1.contains("blood's bane") && var1.contains("combo")) {
            String var2 = var1.replaceAll("^.*?combo\\s*", "").replaceAll("[^0-9].*$", "");
            if (!var2.isEmpty()) {
                return "&4BLOODLUST &8| &7Combo x" + var2;
            }
        }

        boolean var4 = var1.contains("crimson thread")
            || var1.contains("threadstep")
            || var1.contains("bloodstorm")
            || var1.contains("stormbreaker")
            || var1.contains("thunderclap")
            || var1.contains("tempest");
        String var3 = var0;
        if (var4) {
            var3 = var3.replaceAll("(?i)\\bsneak\\s*\\+\\s*f\\b", "Sneak + Offhand")
                .replaceAll("(?i)press\\s+F", "Use Offhand")
                .replaceAll("(?i)F\\s+to\\s+Threadstep", "Offhand to dash")
                .replaceAll("(?i)\\bf\\s+again\\b", "Offhand again");
        }

        if (var1.contains("the marked wielder is dashing toward you")) {
            return "&4&lTHREADSTEP &8| &7Enemy dashing toward you!";
        } else if (var1.contains("crimson thread") && var1.contains("hit a player to mark them")) {
            return "&4&lCRIMSON THREAD &8| &7Land a hit to mark";
        } else if (var1.contains("tempest") && var1.contains("lightning charging")) {
            return "&b&lTEMPEST &8| &7Lightning charging!";
        } else if (var1.contains("stormbrand") && var1.contains("hitting the wielder")) {
            return "&b&lSTORMBRAND &8| &7Hitting them shocks you";
        } else if (var1.contains("thunderclap") && var1.contains("hit by")) {
            return "&b&lTHUNDERCLAP &8| &7Shockwave hit!";
        } else if (var1.contains("stormbrand") && var1.contains("1 heart true damage")) {
            return "&b&lSTORMBRAND &8| &71 heart true damage";
        } else if (var1.contains("frozen territory") && var1.contains("movement and attacks slowed")) {
            return "&b&lFROZEN TERRITORY &8| &7Slowed movement + attacks";
        } else {
            return visible(var3).length() > 82 ? trimTo(var3, 82) : var3;
        }
    }

    private static String trimTo(String var0, int var1) {
        StringBuilder var2 = new StringBuilder();
        int var3 = 0;

        for (int var4 = 0; var4 < var0.length(); var4++) {
            char var5 = var0.charAt(var4);
            if ((var5 == '&' || var5 == 167)
                && var4 + 1 < var0.length()
                && "0123456789abcdefklmnorx".indexOf(Character.toLowerCase(var0.charAt(var4 + 1))) >= 0) {
                var2.append(var5).append(var0.charAt(++var4));
            } else {
                if (var3 >= var1 - 1) {
                    break;
                }

                var2.append(var5);
                var3++;
            }
        }

        return var2.append("…").toString();
    }

    static void clear() {
        LAST.clear();
        sender = null;
        warned = false;
    }

    private static final class Last {
        String text = "";
        String kind = "";
        int priority;
        long holdUntil;
        long sentAt;
    }
}
