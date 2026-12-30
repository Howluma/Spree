package dev.howluma.spreecore;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SkriptImporter {
    private SkriptImporter() {
    }

    public static SkriptImporter.Result importDefault(SpreeCorePlugin plugin, boolean force) {
        File file = new File(plugin.getDataFolder().getParentFile(), "Skript/variables.csv");
        if (!file.isFile()) {
            return new SkriptImporter.Result(
                0, 0, 0, "Cannot find plugins/Skript/variables.csv. Import only supports Skript CSV variables storage."
            );
        }

        if (force) {
            File original = new File(plugin.getDataFolder(), "players.yml");
            plugin.data().save();
            if (original.exists()) {
                try {
                    Files.copy(
                        original.toPath(),
                        new File(plugin.getDataFolder(), "players-backup-" + System.currentTimeMillis() + ".yml").toPath()
                    );
                } catch (IOException ex) {
                    return new SkriptImporter.Result(0, 0, 0, "Cannot back up players.yml: " + ex.getMessage());
                }
            }
        }

        int imported = 0;
        int skipped = 0;
        int errors = 0;

        String line;
        try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank() && !line.startsWith("#")) {
                    List<String> parts = parseCsv(line);
                    if (parts.size() < 3) {
                        errors++;
                    } else {
                        String name = parts.get(0).trim();
                        String value = parts.get(2).trim();
                        if (name.startsWith("spree.")) {
                            int separator = name.lastIndexOf("::");
                            if (separator < 0) {
                                skipped++;
                            } else {
                                String key = name.substring(0, separator);

                                UUID uuid;
                                try {
                                    uuid = UUID.fromString(name.substring(separator + 2));
                                } catch (IllegalArgumentException ignored) {
                                    errors++;
                                    continue;
                                }

                                PlayerDataStore.Profile player = plugin.data().get(uuid);

                                try {
                                    switch (key) {
                                        case "spree.streak":
                                            int streakValue = Integer.parseInt(value);
                                            if (!force && player.streak != 0) {
                                                skipped++;
                                                break;
                                            }

                                            SpreeAudit239.assign(player, SpreeMath.clamp(streakValue, plugin.streaks().cap()));
                                            imported++;
                                            break;
                                        case "spree.best":
                                            int bestValue = Integer.parseInt(value);
                                            if (!force && player.best != 0) {
                                                skipped++;
                                                break;
                                            }

                                            player.best = bestValue;
                                            imported++;
                                            break;
                                        case "spree.kills":
                                            int killsValue = Integer.parseInt(value);
                                            if (!force && player.kills != 0) {
                                                skipped++;
                                                break;
                                            }

                                            player.kills = killsValue;
                                            imported++;
                                            break;
                                        case "spree.deaths":
                                            int deathsValue = Integer.parseInt(value);
                                            if (!force && player.deaths != 0) {
                                                skipped++;
                                                break;
                                            }

                                            player.deaths = deathsValue;
                                            imported++;
                                            break;
                                        case "spree.ended":
                                            int endedValue = Integer.parseInt(value);
                                            if (!force && player.ended != 0) {
                                                skipped++;
                                                break;
                                            }

                                            player.ended = endedValue;
                                            imported++;
                                            break;
                                        case "spree.name":
                                            if (!force && !player.name.equals("Unknown")) {
                                                skipped++;
                                                break;
                                            }

                                            player.name = value;
                                            imported++;
                                            break;
                                        case "spree.hidehud":
                                            if (!force && player.hideHud) {
                                                skipped++;
                                                break;
                                            }

                                            player.hideHud = Boolean.parseBoolean(value);
                                            imported++;
                                            break;
                                        case "spree.revenge":
                                            if (!force && player.revengeAgainst != null) {
                                                skipped++;
                                                break;
                                            }

                                            player.revengeAgainst = UUID.fromString(value);
                                            imported++;
                                            break;
                                        default:
                                            skipped++;
                                    }
                                } catch (IllegalArgumentException ex) {
                                    errors++;
                                }
                            }
                        }
                    }
                }
            }
        } catch (IOException ex) {
            return new SkriptImporter.Result(imported, skipped, errors, "CSV import failed: " + ex.getMessage());
        }

        plugin.data().dirty();
        plugin.data().save();
        return new SkriptImporter.Result(imported, skipped, errors, null);
    }

    static List<String> parseCsv(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (ch == ',' && !quoted) {
                cells.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }

        cells.add(current.toString());
        return cells;
    }

    public record Result(int imported, int skipped, int errors, String detail) {
        public String summary() {
            return this.detail != null
                ? "&c" + this.detail
                : "&aImported " + this.imported + " Skript stats, skipped " + this.skipped + ", malformed " + this.errors + ".";
        }
    }
}
