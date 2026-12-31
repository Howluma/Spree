package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import org.bukkit.Material;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.file.FileConfiguration;

public final class ConfigEditor {
    private final SpreeCorePlugin plugin;

    ConfigEditor(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    public List<ConfigEditor.Category> categories() {
        Configuration defaults = this.plugin.getConfig().getDefaults();
        if (defaults == null) {
            return SpreeAudit239.reorder(List.of());
        }

        Map<String, List<ConfigEditor.Setting>> groups = new LinkedHashMap<>();

        for (String path : defaults.getKeys(true)) {
            if (!defaults.isConfigurationSection(path)) {
                Object value = defaults.get(path);
                if (value instanceof Boolean || value instanceof Number || value instanceof String) {
                    groups.computeIfAbsent(group(path), ignored -> new ArrayList<>())
                        .add(new ConfigEditor.Setting(path, label(path), value));
                }
            }
        }

        List<ConfigEditor.Category> result = new ArrayList<>();
        groups.forEach(
            (id, settings) -> result.add(
                new ConfigEditor.Category(
                    id, title(id), icon(id), List.copyOf((Collection<? extends ConfigEditor.Setting>)settings)
                )
            )
        );
        return SpreeAudit239.reorder(result);
    }

    public ConfigEditor.Category category(String id) {
        return this.categories().stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
    }

    public ConfigEditor.Setting find(String path) {
        for (ConfigEditor.Category c : this.categories()) {
            for (ConfigEditor.Setting setting : c.settings()) {
                if (setting.path().equals(path)) {
                    return setting;
                }
            }
        }

        return null;
    }

    public ConfigEditor.Result set(String path, String input) {
        ConfigEditor.Setting setting = this.find(path);
        if (setting == null) {
            return new ConfigEditor.Result(false, "Unknown or unsupported setting.");
        }

        String trimmed = input.trim();
        if (path.startsWith("combat.")
            && (path.endsWith("multiplier") || path.endsWith("bonus-damage-per-victim-streak"))
            && trimmed.endsWith("%")) {
            try {
                trimmed = Double.toString(Double.parseDouble(trimmed.substring(0, trimmed.length() - 1).trim()) / 100.0);
            } catch (NumberFormatException ex) {
                return new ConfigEditor.Result(false, "Use a percentage like 75% or a decimal like 0.75.");
            }
        }

        Object value;
        try {
            if (setting.toggle()) {
                value = switch (trimmed.toLowerCase(Locale.ROOT)) {
                    case "true", "on", "yes", "1" -> true;
                    case "false", "off", "no", "0" -> false;
                    default -> throw new IllegalArgumentException("Use on/off or true/false.");
                };
            } else if (setting.defaultValue() instanceof Integer) {
                value = Integer.parseInt(trimmed);
            } else if (setting.defaultValue() instanceof Long) {
                value = Long.parseLong(trimmed);
            } else if (setting.defaultValue() instanceof Number) {
                double parsed = Double.parseDouble(trimmed);
                if (!Double.isFinite(parsed)) {
                    throw new IllegalArgumentException("The number must be finite.");
                }

                value = parsed;
            } else {
                if (trimmed.isEmpty() || trimmed.length() > 160 || trimmed.contains("\n") || trimmed.contains("\r")) {
                    throw new IllegalArgumentException("Text must contain 1-160 characters on one line.");
                }

                value = input;
            }
        } catch (NumberFormatException ex) {
            return new ConfigEditor.Result(
                false, "Enter a valid " + (setting.defaultValue() instanceof Integer ? "whole number" : "number") + "."
            );
        } catch (IllegalArgumentException ex) {
            return new ConfigEditor.Result(false, ex.getMessage());
        }

        String problem = validate(path, value);
        if (problem != null) {
            return new ConfigEditor.Result(false, problem);
        }

        this.plugin.getConfig().set(path, value);
        this.plugin.saveConfig();
        if (path.startsWith(UpgradePool.PATH + ".")) {
            UpgradePool.configure();
        }

        this.plugin.applySettingChange(path);
        AbilityText.configSaved(path);
        return new ConfigEditor.Result(true, setting.label() + " = " + format(value));
    }

    public ConfigEditor.Result reset(String path) {
        ConfigEditor.Setting s = this.find(path);
        return s == null
            ? new ConfigEditor.Result(false, "Setting no longer exists.")
            : this.set(path, String.valueOf(s.defaultValue()));
    }

    public static String validate(String path, Object value) {
        String var10000 = CombatBalance244.validate(path, value);
        if (var10000 != null) {
            return var10000;
        }

        if (path.equals("wandering-traders.spawn-rate-multiplier") && value instanceof Number rate) {
            return between(rate.doubleValue(), 0.1, 10.0);
        }

        if (path.equals(UpgradePool.PATH + ".days") && value instanceof Number days) {
            return between(days.doubleValue(), 1.0, 60.0);
        }

        // A player can own 6 majors, and each selection shows 3 others.
        if ((path.equals(UpgradePool.PATH + ".infusions") || path.equals(UpgradePool.PATH + ".talents")) && value instanceof Number count) {
            return between(count.doubleValue(), 9.0, 50.0);
        }

        if (path.startsWith("launch.") && value instanceof Number launch) {
            return switch (path) {
                case "launch.spawn-size" -> between(launch.doubleValue(), 2.0, 1000.0);
                case "launch.villager-eggs" -> between(launch.doubleValue(), 0.0, 64.0);
                case "launch.border-size" -> between(launch.doubleValue(), 20.0, 5.9999968E7);
                default -> between(launch.doubleValue(), 0.1, 1440.0);
            };
        }

        if (path.startsWith("enchanting.") && value instanceof Number enchanting) {
            return switch (path) {
                case "enchanting.book-minimum-level" -> between(enchanting.doubleValue(), 1.0, 30.0);
                case "enchanting.reroll-levels" -> between(enchanting.doubleValue(), 0.0, 100.0);
                case "enchanting.second-enchant-chance-percent", "enchanting.full-set-chance-percent" -> between(enchanting.doubleValue(), 0.0, 100.0);
                default -> path.startsWith("enchanting.max-levels.")
                    ? between(enchanting.doubleValue(), 1.0, 10.0)
                    : between(enchanting.doubleValue(), 0.0, 1000.0);
            };
        }

        if (path.startsWith("fate-sigil.recipe.slot-")) {
            if (!(value instanceof String input)) {
                return "Enter a material name.";
            } else if (!input.equalsIgnoreCase("AIR") && !input.equalsIgnoreCase("SPREE_ITEM")) {
                Material m = Material.matchMaterial(input.trim());
                return m != null && m.isItem() && !m.isAir()
                    ? null
                    : "Use a valid material, SPREE_ITEM for a tagged Spree consumable, or AIR for an empty slot.";
            } else {
                return null;
            }
        } else if (path.equals("fate-sigil.recipe.result-amount") && value instanceof Number amount) {
            return between(amount.doubleValue(), 1.0, 16.0);
        } else {
            if (path.startsWith("talents.") && value instanceof Number talentValue) {
                double v = talentValue.doubleValue();
                if (path.equals("talents.flame-rod.contact-tolerance")) {
                    return between(v, 0.05, 0.7);
                }

                if (path.equals("talents.flame-rod.player-fire-seconds")) {
                    return between(v, 0.0, 15.0);
                }

                if (path.endsWith("-fraction") || path.endsWith(".chance")) {
                    return between(v, 0.0, 1.0);
                }

                if (path.endsWith("-multiplier")) {
                    return between(v, 0.0, 3.0);
                }

                if (path.endsWith("step-height-addition")) {
                    return between(v, 0.0, 1.5);
                }

                if (path.endsWith("-ticks")) {
                    return between(v, 0.0, 1200.0);
                }

                if (path.endsWith("-hearts")) {
                    return between(v, 0.0, 20.0);
                }

                if (path.endsWith("-seconds")) {
                    return between(v, 0.0, 3600.0);
                }

                if (path.endsWith("-items")) {
                    return between(v, 0.0, 256.0);
                }

                if (path.endsWith(".hits-required") || path.endsWith(".protected-levels")) {
                    return between(v, 1.0, 20.0);
                }
            }

            if (path.startsWith("rod-assist.") && value instanceof Number n) {
                if (path.endsWith("-extra-margin")) {
                    return between(n.doubleValue(), 0.0, 0.5);
                }

                if (path.endsWith("max-sweep-blocks-per-tick")) {
                    return between(n.doubleValue(), 0.5, 5.0);
                }
            }

            if (path.startsWith("perks.") && value instanceof Number perkNumber) {
                if (path.endsWith(".max-copies")) {
                    return between(perkNumber.doubleValue(), 1.0, 8.0);
                }

                if (path.endsWith(".per-copy")) {
                    return between(perkNumber.doubleValue(), 0.0, 0.1);
                }
            }

            if (path.startsWith("display.streak-indicators.tier-colors.")) {
                return value instanceof String str && str.matches("(?i)(?:&[0-9a-f]|<#[0-9a-f]{6}>)")
                    ? null
                    : "Use a single vanilla color code or six-digit RGB hex.";
            }

            if (value instanceof Number number) {
                double amount = number.doubleValue();
                if (!Double.isFinite(amount)) {
                    return "Enter a finite number.";
                } else if (path.equals("general.max-spree")) {
                    return between(amount, 31.0, 1.0E9);
                } else if (path.equals("spree.kill-rewards.levels-per-tier") || path.equals("spree.kill-rewards.base-reward")) {
                    return between(amount, 1.0, 1000.0);
                } else if (path.equals("spree.kill-rewards.extra-per-tier")) {
                    return between(amount, 0.0, 1000.0);
                } else if (path.equals("spree.mace-unlock-level") || path.startsWith("spree.milestones.")) {
                    return between(amount, 1.0, 1000.0);
                } else if (path.equals("spree.health-per-level-hearts")) {
                    return between(amount, 0.0, 2.0);
                } else if (path.startsWith("resource-pack.models.")) {
                    return between(amount, 1.0, 1.6E7);
                } else if (path.endsWith("chance")) {
                    return between(amount, 0.0, 1.0);
                } else if (path.startsWith("combat.") && path.endsWith("bonus-damage-per-victim-streak")) {
                    return between(amount, 0.0, 1.0);
                } else if (path.equals("combat.tnt-minecart.base-cap-hearts")) {
                    return between(amount, 0.0, 100.0);
                } else if (path.equals("combat.tnt-minecart.cap-increase-per-victim-streak-hearts")) {
                    return between(amount, 0.0, 5.0);
                } else if (path.startsWith("combat.") && path.endsWith("multiplier")) {
                    return between(amount, 0.0, 1.0);
                } else if (path.endsWith("multiplier") || path.endsWith("damage-multiplier")) {
                    return between(amount, 0.0, 10.0);
                } else if (path.contains("health-hearts") || path.endsWith("bonus-hearts") || path.endsWith("sacrifice-hearts")
                    )
                 {
                    return between(amount, 1.0, 200.0);
                } else if (path.endsWith("level")) {
                    return between(amount, 0.0, 10.0);
                } else if (path.contains("radius")) {
                    return between(amount, 0.0, 128.0);
                } else if (path.endsWith("seconds") || path.endsWith("seconds-between-hits")) {
                    return between(amount, 0.0, 86400.0);
                } else if (path.endsWith("ticks")) {
                    return between(amount, 1.0, 72000.0);
                } else {
                    return !path.contains("streak") && !path.endsWith("kill-bonus") && !path.endsWith("winner-bonus")
                        ? between(amount, 0.0, 100000.0)
                        : between(amount, 0.0, 1000.0);
                }
            } else {
                return null;
            }
        }
    }

    private static String between(double amount, double min, double max) {
        return !(amount < min) && !(amount > max) ? null : "Allowed range: " + format(min) + " to " + format(max) + ".";
    }

    public static String format(Object value) {
        if (value instanceof Double d && d == Math.rint(d)) {
            return Long.toString(d.longValue());
        } else if (value instanceof Float f && f.floatValue() == Math.rint(f.floatValue())) {
            return Long.toString(f.longValue());
        } else if (value instanceof Number) {
            return String.valueOf(value);
        } else if (value instanceof Boolean b) {
            return b ? "ON" : "OFF";
        } else {
            return String.valueOf(value);
        }
    }

    private static String group(String path) {
        String[] p = path.split("\\.");
        if (p[0].equals("general") || p[0].equals("resource-pack")) {
            return p[0];
        }

        if (p[0].equals("fate-sigil")) {
            return p.length >= 3 ? "fate-sigil.recipe" : "fate-sigil";
        }

        if (p[0].equals("talents")) {
            return p.length >= 3 ? "talents." + p[1] : "talents";
        }

        if (p[0].equals("killstreak")) {
            return p.length >= 3 ? "spree." + p[1] : "killstreak";
        }

        if (p[0].equals("legendary")) {
            if (p.length >= 4 && p[1].equals("weapons")) {
                return "legendary." + p[2];
            } else {
                return p.length >= 3 && p[1].equals("forging") ? "legendary.forging" : "legendary";
            }
        } else if (!p[0].equals("events")) {
            return p[0];
        } else {
            return p.length >= 3 && p[1].equals("timed") && p.length >= 4
                ? "events." + p[2]
                : (p.length >= 3 ? "events." + p[1] : "events");
        }
    }

    private static String title(String id) {
        return switch (id) {
            case "general" -> "General & Interface";
            case "combat" -> "Combat Balancing";
            case "rod-assist" -> "Fishing Rod Hitbox Assist";
            case "perks" -> "Stackable Perks";
            case "hunt" -> "Retired settings";
            case "privileges" -> "Privilege Item Limits";
            case "fate-sigil" -> "Fate Sigil";
            case "fate-sigil.recipe" -> "Fate Sigil Crafting Recipe";
            case "resource-pack" -> "Resource Pack Models";
            case "killstreak" -> "Spree & Health";
            case "spree.anti-farm" -> "Anti-Farming";
            case "spree.revenge" -> "Legacy Revenge (Disabled by Default)";
            case "spree.kill-rewards" -> "Retired settings";
            case "spree.withdrawal" -> "Spree Withdrawal";
            case "spree.milestones" -> "Milestone Buffs";
            case "display" -> "Tab & Nametag Indicators";
            case "legendary" -> "Legendary System";
            case "legendary.forging" -> "Legendary Forging";
            default -> capitalize(id.substring(id.lastIndexOf(46) + 1));
        };
    }

    private static String defaultLabel1867(String path) {
        if (path.startsWith("perks.")) {
            String[] parts = path.split("\\.");
            if (parts.length == 3) {
                return capitalize(parts[1]) + " " + (parts[2].equals("per-copy") ? "Bonus Per Copy" : capitalize(parts[2]));
            }
        }

        if (path.startsWith("display.streak-indicators.tier-colors.")) {
            int first = Integer.parseInt(path.substring(path.lastIndexOf(46) + 1));
            return first >= 30 ? "Level 30+ Number Color" : "Levels " + first + "-" + (first + 4) + " Number Color";
        } else {
            return capitalize(path.substring(path.lastIndexOf(46) + 1));
        }
    }

    private static String capitalize(String s) {
        String[] parts = s.replace('-', ' ').replace('_', ' ').split(" ");
        StringJoiner words = new StringJoiner(" ");

        for (String part : parts) {
            if (!part.isEmpty()) {
                words.add(Character.toUpperCase(part.charAt(0)) + part.substring(1));
            }
        }

        return words.toString();
    }

    private static Material icon(String id) {
        if (id.equals("general")) {
            return Material.COMPARATOR;
        }

        if (id.equals("combat")) {
            return Material.TNT;
        }

        if (id.equals("rod-assist")) {
            return Material.FISHING_ROD;
        }

        if (id.equals("perks")) {
            return Material.ENCHANTED_BOOK;
        }

        if (id.startsWith("fate-sigil")) {
            return Material.ECHO_SHARD;
        }

        if (id.startsWith("talents")) {
            String name = id.substring(id.lastIndexOf(46) + 1);

            return switch (name) {
                case "executioner" -> Material.NETHERITE_SWORD;
                case "combo-breaker" -> Material.IRON_SWORD;
                case "concussive-blow" -> Material.IRON_AXE;
                case "sunder" -> Material.SHIELD;
                case "riposte" -> Material.TURTLE_HELMET;
                case "bloodlust" -> Material.REDSTONE;
                case "second-wind" -> Material.GOLDEN_APPLE;
                case "iron-will" -> Material.IRON_CHESTPLATE;
                case "field-medic" -> Material.GLISTERING_MELON_SLICE;
                case "golden-aegis" -> Material.GOLDEN_APPLE;
                case "battle-sense" -> Material.SPYGLASS;
                case "acrobat" -> Material.FEATHER;
                case "trailblazer" -> Material.LEATHER_BOOTS;
                case "windrunner" -> Material.WIND_CHARGE;
                case "escape-artist" -> Material.SHEARS;
                case "quick-hands" -> Material.HONEY_BOTTLE;
                case "streak-insurance" -> Material.HEART_OF_THE_SEA;
                default -> Material.ENCHANTED_BOOK;
            };
        } else if (id.equals("privileges")) {
            return Material.TOTEM_OF_UNDYING;
        } else if (id.equals("hunt")) {
            return Material.COMPASS;
        } else if (id.equals("display")) {
            return Material.NAME_TAG;
        } else if (id.equals("resource-pack")) {
            return Material.PAINTING;
        } else if (id.contains("anti-farm")) {
            return Material.SHIELD;
        } else if (id.contains("revenge")) {
            return Material.IRON_SWORD;
        } else if (id.contains("withdrawal")) {
            return Material.HEART_OF_THE_SEA;
        } else if (id.contains("killstreak")) {
            return Material.NETHER_STAR;
        } else if (id.contains("forging")) {
            return Material.ANVIL;
        } else if (id.startsWith("legendary.")) {
            return Material.NETHERITE_SWORD;
        } else if (id.startsWith("legendary")) {
            return Material.DIAMOND_SWORD;
        } else {
            return id.startsWith("events") ? Material.CLOCK : Material.BOOK;
        }
    }

    private static String label(String var0) {
        String var10000 = CombatBalance244.label(var0);
        if (var10000 != null) {
            return var10000;
        } else if ("combat.tnt-minecart.base-cap-hearts".equals(var0)) {
            return "Cart Base Damage Cap (Hearts)";
        } else if ("combat.tnt-minecart.debuffer.entity-damage.modes.distance-falloff.full-damage-radius".equals(var0)) {
            return "Cart Full Damage Radius (Blocks)";
        } else {
            return "combat.tnt-minecart.debuffer.entity-damage.modes.distance-falloff.base-damage".equals(var0)
                ? "Cart Nonplayer Base Damage (HP)"
                : defaultLabel1867(var0);
        }
    }

    public record Category(String id, String title, Material icon, List<ConfigEditor.Setting> settings) {
    }

    public record Result(boolean success, String message) {
    }

    public record Setting(String path, String label, Object defaultValue) {
        public boolean toggle() {
            return this.defaultValue instanceof Boolean;
        }

        public boolean number() {
            return this.defaultValue instanceof Number;
        }

        private String shown(Object value) {
            if (this.path.startsWith("combat.")
                && this.path.endsWith("bonus-damage-per-victim-streak")
                && value instanceof Number number) {
                return ConfigEditor.format(number.doubleValue() * 100.0) + "% per target level";
            } else if (this.path.startsWith("display.streak-indicators.tier-colors.")) {
                String code = String.valueOf(value);
                return "&7" + code.replace("&", "＆") + "  " + code + "■";
            } else {
                return this.path.startsWith("combat.") && this.path.endsWith("multiplier") && value instanceof Number number
                    ? ConfigEditor.format(number.doubleValue() * 100.0) + "%"
                    : ConfigEditor.format(value);
            }
        }

        public String current(FileConfiguration config) {
            return this.shown(config.get(this.path, this.defaultValue));
        }

    }
}
