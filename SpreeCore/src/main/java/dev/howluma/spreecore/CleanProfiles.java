package dev.howluma.spreecore;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.Map.Entry;

public final class CleanProfiles {
    static int readInt(Properties var0, String var1) {
        return Integer.parseInt(var0.getProperty(var1, "0"));
    }

    static long readLong(Properties var0, String var1) {
        return Long.parseLong(var0.getProperty(var1, "0"));
    }

    static double readDouble(Properties var0, String var1) {
        double var2 = Double.parseDouble(var0.getProperty(var1, "0"));
        if (!Double.isFinite(var2)) {
            throw new IllegalArgumentException(var1);
        } else {
            return var2;
        }
    }

    public static void load(File var0, Map<UUID, PlayerDataStore.Profile> var1) {
        HashMap<UUID, PlayerDataStore.Profile> var2 = new HashMap<>();
        if (!var0.exists()) {
            var1.clear();
        } else {
            try {
                Properties var3 = new Properties();

                try (InputStream var4 = Files.newInputStream(var0.toPath())) {
                    var3.load(var4);
                }

                for (String var5 : var3.stringPropertyNames()) {
                    int var6 = var5.indexOf(46);
                    if (var6 >= 0) {
                        UUID var7 = UUID.fromString(var5.substring(0, var6));
                        String var8 = var5.substring(var6 + 1);
                        String var9 = var3.getProperty(var5);
                        PlayerDataStore.Profile var10 = var2.computeIfAbsent(var7, PlayerDataStore.Profile::new);
                        switch (var8) {
                            case "name":
                                var10.name = var9;
                                break;
                            case "spree":
                                var10.streak = SeasonProgress.level(readInt(var3, var5));
                                break;
                            case "best":
                                var10.best = SeasonProgress.level(readInt(var3, var5));
                                break;
                            case "kills":
                                var10.kills = Math.max(0, readInt(var3, var5));
                                break;
                            case "deaths":
                                var10.deaths = Math.max(0, readInt(var3, var5));
                                break;
                            case "ended":
                                var10.ended = Math.max(0, readInt(var3, var5));
                                break;
                            case "lastDeath":
                                var10.lastDeath = readLong(var3, var5);
                                break;
                            case "deathsWithoutKill":
                                var10.deathsWithoutKill = Math.max(0, readInt(var3, var5));
                                break;
                            case "givesNoSpree":
                                var10.givesNoSpree = Boolean.parseBoolean(var9);
                                break;
                            case "hideHud":
                                var10.hideHud = Boolean.parseBoolean(var9);
                                break;
                            case "hideOwnParticles":
                                var10.hideOwnParticles = Boolean.parseBoolean(var9);
                                break;
                            case "durabilityCredit":
                                var10.durabilityCredit = readDouble(var3, var5);
                                break;
                            case "experienceCredit":
                                var10.experienceCredit = readDouble(var3, var5);
                            case "craftedBalance":
                                break;
                            default:
                                if (var8.startsWith("victim.")) {
                                    var10.recentVictims.put(UUID.fromString(var8.substring(7)), readLong(var3, var5));
                                } else if (var8.startsWith("cooldown.")) {
                                    var10.talentCooldowns.put(var8.substring(9), readLong(var3, var5));
                                }
                        }
                    }
                }

                var1.clear();
                var1.putAll(var2);
            } catch (IOException | RuntimeException var15) {
                throw new IllegalStateException("Cannot read fresh-season player data; file left intact", var15);
            }
        }
    }

    static void write(Properties var0, String var1, Object var2) {
        if (var2 != null) {
            var0.setProperty(var1, String.valueOf(var2));
        }
    }

    /** Takes a copy of every profile now and writes it in the background. */
    public static void save(File file, Map<UUID, PlayerDataStore.Profile> profiles, SaveQueue.Failure failure) {
        Properties var3 = new Properties();

        for (Entry<UUID, PlayerDataStore.Profile> var5 : profiles.entrySet()) {
            String var6 = var5.getKey() + ".";
            PlayerDataStore.Profile var7 = var5.getValue();
            write(var3, var6 + "name", var7.name);
            write(var3, var6 + "spree", SeasonProgress.level(var7.streak));
            write(var3, var6 + "best", SeasonProgress.level(var7.best));
            write(var3, var6 + "kills", var7.kills);
            write(var3, var6 + "deaths", var7.deaths);
            write(var3, var6 + "ended", var7.ended);
            write(var3, var6 + "lastDeath", var7.lastDeath);
            write(var3, var6 + "deathsWithoutKill", var7.deathsWithoutKill);
            write(var3, var6 + "givesNoSpree", var7.givesNoSpree ? true : null);
            write(var3, var6 + "hideHud", var7.hideHud);
            write(var3, var6 + "hideOwnParticles", var7.hideOwnParticles);
            write(var3, var6 + "durabilityCredit", var7.durabilityCredit);
            write(var3, var6 + "experienceCredit", var7.experienceCredit);
            var7.recentVictims.forEach((var2x, var3x) -> write(var3, var6 + "victim." + var2x, var3x));
            var7.talentCooldowns.forEach((var2x, var3x) -> write(var3, var6 + "cooldown." + var2x, var3x));
        }

        SaveQueue.write(file.toPath(), out -> var3.store(out, "SpreeCore 3 fresh-season core profiles"), failure);
    }
}
