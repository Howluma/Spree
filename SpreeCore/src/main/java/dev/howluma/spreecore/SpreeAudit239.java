package dev.howluma.spreecore;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;

public final class SpreeAudit239 {
    private static Path folder;
    private static Logger logger;
    private static long nextWarning;
    private static final ThreadLocal<SpreeAudit239.Source> context = new ThreadLocal<>();

    public static void install(SpreeCorePlugin var0) {
        folder = var0.getDataFolder().toPath().resolve("spree-logs");
        logger = var0.getLogger();
        PluginCommand var1 = var0.getCommand("spreelog");
        if (var1 != null) {
            var1.setExecutor((var1x, var2, var3, var4) -> query(var0, var1x, var4));
        } else {
            logger.warning("spreelog command missing from plugin.yml");
        }
    }

    private static String clean(String var0) {
        return var0 == null ? "" : var0.replaceAll("[\\p{Cntrl}\\u00a7]", " ");
    }

    private static String who(Player var0) {
        return var0 == null ? "environment" : clean(var0.getName()) + " (" + var0.getUniqueId() + ")";
    }

    private static String actor(CommandSender var0) {
        return var0 instanceof Player var1 ? who(var1) : clean(var0.getName());
    }

    private static void scoped(SpreeAudit239.Source var0, Runnable var1) {
        SpreeAudit239.Source var2 = context.get();
        context.set(var0);

        try {
            var1.run();
        } finally {
            if (var2 == null) {
                context.remove();
            } else {
                context.set(var2);
            }
        }
    }

    public static void awardKill(StreakManager var0, Player var1, int var2, Player var3, int var4) {
        scoped(
            new SpreeAudit239.Source(
                "PLAYER_KILL", "victim=" + who(var3) + " victim_spree=" + var4 + " requested_reward=" + var2
            ),
            () -> var0.addStreak(var1, var2)
        );
    }

    public static void awardEvent(StreakManager var0, Player var1, int var2, Player var3, String var4) {
        scoped(
            new SpreeAudit239.Source(var4, "victim=" + who(var3) + " requested_reward=" + var2),
            () -> var0.addStreak(var1, var2)
        );
    }

    public static void deathSet(StreakManager var0, UUID var1, int var2, boolean var3, Player var4) {
        scoped(
            new SpreeAudit239.Source(var4 == null ? "ENVIRONMENTAL_DEATH" : "PLAYER_DEATH", "killer=" + who(var4)),
            () -> var0.setStreak(var1, var2, var3)
        );
    }

    public static void adminSet(StreakManager var0, UUID var1, int var2, CommandSender var3) {
        scoped(
            new SpreeAudit239.Source("ADMIN_EDIT", "actor=" + actor(var3) + " requested_value=" + var2),
            () -> var0.adminOverrideStreak(var1, var2)
        );
    }

    public static void adminNormalSet(StreakManager var0, UUID var1, int var2, boolean var3, CommandSender var4) {
        scoped(
            new SpreeAudit239.Source("ADMIN_EDIT", "actor=" + actor(var4) + " requested_value=" + var2),
            () -> var0.setStreak(var1, var2, var3)
        );
    }

    private static SpreeAudit239.Source classify() {
        SpreeAudit239.Source var0 = context.get();
        if (var0 != null) {
            return var0;
        }

        StackTraceElement[] var1 = Thread.currentThread().getStackTrace();
        StackTraceElement[] var2 = var1;
        int var3 = var2.length;
        int var4 = 0;

        while (var4 < var3) {
            StackTraceElement var5 = var2[var4];
            String var6 = var5.getClassName();
            String var7 = var5.getMethodName();
            if (var6.endsWith(".CraftedSpree")) {
                return new SpreeAudit239.Source("CRAFTED_SPREE", "consumed crafted spree");
            }

            if ((!var6.endsWith(".SpreeItemFix1851") || !var7.equals("redeemOne"))
                && (!var6.endsWith(".StreakManager") || !var7.equals("useSpreeItem"))) {
                if (var6.endsWith(".StreakManager") && var7.equals("withdrawSpree")) {
                    return new SpreeAudit239.Source("WITHDRAWAL", "converted spree to items");
                }

                if (var6.endsWith(".DeathSafety221")) {
                    return new SpreeAudit239.Source("DEATH_FALLBACK", "death penalty safeguard");
                }

                if (var6.endsWith(".SkriptImporter")) {
                    return new SpreeAudit239.Source("IMPORT", "legacy data import");
                }

                if ((!var6.endsWith(".StreakManager") || !var7.equals("adminOverrideStreak"))
                    && !var6.endsWith(".MenuManager")
                    && !var6.endsWith(".CoreCommands")) {
                    if (var6.endsWith(".EventManager")) {
                        return new SpreeAudit239.Source("EVENT_REWARD", var7);
                    }

                    if (var6.endsWith(".StreakManager") && var7.equals("death")) {
                        return new SpreeAudit239.Source("DEATH_OR_KILL", var7);
                    }

                    var4++;
                    continue;
                }

                return new SpreeAudit239.Source("ADMIN_EDIT", var6.substring(var6.lastIndexOf(46) + 1) + "." + var7);
            }

            return new SpreeAudit239.Source("SPREE_ITEM", "redeemed regular spree item");
        }

        for (StackTraceElement var11 : var1) {
            String var12 = var11.getClassName();
            if (var12.startsWith("dev.howluma.spreecore.")
                && !var12.endsWith("SpreeAudit239")
                && !var12.endsWith("StreakManager")) {
                return new SpreeAudit239.Source(
                    "OTHER", var12.substring(var12.lastIndexOf(46) + 1) + "." + var11.getMethodName()
                );
            }
        }

        return new SpreeAudit239.Source("OTHER", "streak API");
    }

    public static synchronized void assign(PlayerDataStore.Profile var0, int var1) {
        int var2 = var0.streak;
        var0.streak = var1;
        if (var2 != var1) {
            try {
                if (folder == null) {
                    throw new IOException("audit not initialized");
                }

                SpreeAudit239.Source var3;
                SpreeAudit239.Source var10000 = var3 = classify();
                SpreeAchievements.changed(var0, var2, var1, var3.kind());
                var3 = var10000;
                Files.createDirectories(folder);
                Path var8 = folder.resolve(var0.id.toString() + ".tsv");
                String var5 = Instant.now()
                    + "\t"
                    + clean(var0.name)
                    + "\t"
                    + var3.kind()
                    + "\t"
                    + var2
                    + "\t"
                    + var1
                    + "\t"
                    + (var1 - var2)
                    + "\t"
                    + clean(var3.detail())
                    + "\n";
                Files.writeString(var8, var5, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception var6) {
                long var4 = System.currentTimeMillis();
                if (var4 >= nextWarning) {
                    nextWarning = var4 + 30000L;
                    if (logger != null) {
                        logger.warning("Could not write spree audit: " + var6);
                    }
                }
            }
        }
    }

    private static List<String> tail(Path var0, int var1) throws IOException {
        try (RandomAccessFile var2 = new RandomAccessFile(var0.toFile(), "r")) {
            long var3 = var2.length();
            long var5 = var3;
            int var7 = 0;

            while (var5 > 0L && var3 - var5 < 262144L && var7 <= var1) {
                var2.seek(--var5);
                if (var2.read() == 10 && var5 != var3 - 1L) {
                    var7++;
                }
            }

            if (var5 > 0L) {
                var5++;
            }

            byte[] var8 = new byte[(int)(var3 - var5)];
            var2.seek(var5);
            var2.readFully(var8);
            List var9 = new String(var8, StandardCharsets.UTF_8).lines().filter(var0x -> !var0x.isBlank()).toList();
            return var9.subList(Math.max(0, var9.size() - var1), var9.size());
        }
    }

    private static boolean query(SpreeCorePlugin var0, CommandSender var1, String[] var2) {
        if (!var1.hasPermission("spree.admin")) {
            var1.sendMessage("You need spree.admin.");
            return true;
        }

        if (var2.length >= 1 && var2.length <= 2) {
            int var3 = 10;

            try {
                if (var2.length == 2) {
                    var3 = Integer.parseInt(var2[1]);
                }

                if (var3 < 1 || var3 > 50) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException var12) {
                var1.sendMessage("Count must be between 1 and 50.");
                return true;
            }

            UUID var4 = null;
            String var5 = var2[0];

            try {
                var4 = UUID.fromString(var2[0]);
            } catch (IllegalArgumentException var11) {
                for (PlayerDataStore.Profile var8 : var0.data().all()) {
                    if (var8.name != null && var8.name.equalsIgnoreCase(var2[0])) {
                        if (var4 != null && !var4.equals(var8.id)) {
                            var1.sendMessage("Multiple matching players. Use a UUID.");
                            return true;
                        }

                        var4 = var8.id;
                        var5 = var8.name;
                    }
                }
            }

            if (var4 == null) {
                var1.sendMessage("Unknown player. Use a saved player name or UUID.");
                return true;
            }

            try {
                Path var6 = folder.resolve(var4 + ".tsv");
                if (!Files.exists(var6)) {
                    var1.sendMessage("No recorded spree changes for " + var5 + " since audit logging was enabled.");
                    return true;
                }

                var1.sendMessage("§bSpree history for " + clean(var5) + " (latest last, UTC)");

                for (String var14 : tail(var6, var3)) {
                    String[] var9 = var14.split("\t", 7);
                    if (var9.length == 7) {
                        var1.sendMessage(
                            "§7"
                                + var9[0]
                                + " §f"
                                + var9[2]
                                + " §b"
                                + var9[3]
                                + " -> "
                                + var9[4]
                                + " ("
                                + (var9[5].startsWith("-") ? "" : "+")
                                + var9[5]
                                + ") §7"
                                + var9[6]
                        );
                    }
                }
            } catch (Exception var10) {
                var1.sendMessage("Unable to read spree history; check the server console.");
                if (logger != null) {
                    logger.warning("Could not read spree audit: " + var10);
                }
            }

            return true;
        } else {
            var1.sendMessage("Usage: /spreelog <player|uuid> [count 1-50]");
            return true;
        }
    }

    public static List<ConfigEditor.Category> reorder(List<ConfigEditor.Category> var0) {
        ArrayList var1 = new ArrayList();
        ArrayList var2 = new ArrayList();

        for (ConfigEditor.Category var4 : var0) {
            String var5 = var4.id();
            if (!var5.equals("rod-assist")
                && !var5.equals("rod-combat-tuning")
                && !var5.equals("spear-tnt-assist")
                && !var5.equals("wind-charge-tnt-assist")
                && !var5.equals("tnt-chain-ignition")) {
                var1.add(var4);
            } else {
                var2.add(var4);
            }
        }

        var1.addAll(var2);
        return var1;
    }

    public static boolean windCharge(String var0) {
        return "WIND_CHARGE".equals(var0) || "BREEZE_WIND_CHARGE".equals(var0);
    }

    private record Source(String kind, String detail) {
    }
}
