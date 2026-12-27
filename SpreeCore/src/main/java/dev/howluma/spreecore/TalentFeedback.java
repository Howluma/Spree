package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class TalentFeedback implements Listener {
    private final SpreeCorePlugin plugin;
    private final Map<UUID, Map<String, Long>> recentPassive = new HashMap<>();
    private final Map<UUID, Long> toastUntil = new HashMap<>();

    TalentFeedback(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    public static String cooldownKey(String talent) {
        return switch (talent) {
            case "mace_mastery" -> "mace_smash";
            case "concussive_blow" -> "concussive";
            case "bloodlust" -> "bloodlust_heal";
            case "riposte", "sunder", "second_wind", "iron_will", "field_medic", "golden_aegis", "scavenger", "escape_artist", "streak_insurance" -> talent;
            default -> null;
        };
    }

    static long secondsLeft(long until, long now) {
        return until <= now ? 0L : Math.max(1L, (until - now + 999L) / 1000L);
    }

    private boolean enabled(String key) {
        return this.plugin.getConfig().getBoolean("talents.feedback.enabled", true)
            && this.plugin.getConfig().getBoolean("talents.feedback." + key, true);
    }

    public String cooldownLore(Player player, String talentId) {
        String key = cooldownKey(talentId);
        if (key == null) {
            return "&bAlways active &8(passive)";
        }

        long now = System.currentTimeMillis();
        long until = this.plugin.data().get(player).talentCooldowns.getOrDefault(key, 0L);
        long remaining = secondsLeft(until, now);
        return remaining == 0L ? "&aREADY &8| activates automatically" : "&eCooldown: &f" + format(remaining);
    }

    public static String format(long seconds) {
        return seconds < 60L ? seconds + "s" : seconds / 60L + "m " + seconds % 60L + "s";
    }

    private static String name(String key) {
        if (key.equals("mace_smash")) {
            return "Mace Slam";
        }

        if (key.equals("bloodlust_heal")) {
            return "Bloodlust";
        }

        if (key.equals("concussive")) {
            return "Concussive Blow";
        }

        for (ProgressionCatalog.Option o : ProgressionCatalog.TALENTS) {
            if (o.id().equals(key)) {
                return o.name();
            }
        }

        return key.replace('_', ' ');
    }

    private static String talentIdForKey(String key) {
        return switch (key) {
            case "mace_smash" -> "mace_mastery";
            case "bloodlust_heal" -> "bloodlust";
            case "concussive" -> "concussive_blow";
            default -> key;
        };
    }

    public String[] statusLines(Player player) {
        PlayerDataStore.Profile profile = this.plugin.data().get(player);
        List<String> out = new ArrayList<>();
        profile.talentChoices
            .entrySet()
            .stream()
            .filter(e -> e.getKey() <= SpreeMath.benefitLevel(profile.streak))
            .sorted(Entry.comparingByKey())
            .forEach(e -> {
                ProgressionCatalog.Option option = ProgressionCatalog.find(ProgressionCatalog.Kind.TALENT, e.getValue());
                if (option != null) {
                    out.add("&9Level " + e.getKey() + " &f" + option.name() + " &8- " + this.cooldownLore(player, option.id()));
                }
            });
        if (this.plugin.progression().hasPrivilege(player, "mace_wielder")
            && !this.plugin.progression().hasTalent(player, "mace_mastery")) {
            long until = profile.talentCooldowns.getOrDefault("mace_smash", 0L);
            long seconds = secondsLeft(until, System.currentTimeMillis());
            out.add(
                "&9Mace Slam &8- "
                    + (seconds == 0L ? "&aREADY" : "&e" + format(seconds) + " remaining")
                    + " &8| normal mace hits still work"
            );
        }

        return out.isEmpty() ? new String[]{"&8No currently active Talents."} : out.toArray(String[]::new);
    }

    private static Sound sound(String id) {
        return switch (id) {
            case "concussive_blow" -> Sound.BLOCK_ANVIL_LAND;
            case "sunder" -> Sound.ITEM_SHIELD_BREAK;
            case "riposte" -> Sound.ITEM_SHIELD_BLOCK;
            case "second_wind", "field_medic", "bloodlust" -> Sound.ENTITY_PLAYER_LEVELUP;
            case "iron_will" -> Sound.BLOCK_ANVIL_USE;
            case "escape_artist", "windrunner", "acrobat" -> Sound.ENTITY_ENDER_DRAGON_FLAP;
            case "golden_aegis" -> Sound.BLOCK_ENCHANTMENT_TABLE_USE;
            case "scavenger" -> Sound.ENTITY_ITEM_PICKUP;
            case "combo_breaker", "executioner" -> Sound.ENTITY_PLAYER_ATTACK_CRIT;
            case "battle_sense" -> Sound.BLOCK_AMETHYST_BLOCK_CHIME;
            case "streak_insurance" -> Sound.BLOCK_BEACON_ACTIVATE;
            case "flame_rod" -> Sound.ITEM_FIRECHARGE_USE;
            case "mace_mastery" -> Sound.ENTITY_IRON_GOLEM_ATTACK;
            default -> Sound.BLOCK_AMETHYST_BLOCK_CHIME;
        };
    }

    private static Particle particle(String id) {
        return switch (id) {
            case "concussive_blow", "sunder", "riposte", "combo_breaker" -> Particle.CRIT;
            case "second_wind", "field_medic", "bloodlust" -> Particle.HEART;
            case "iron_will", "golden_aegis" -> Particle.ENCHANT;
            case "escape_artist", "windrunner", "acrobat" -> Particle.CLOUD;
            case "scavenger", "blacksmith" -> Particle.HAPPY_VILLAGER;
            case "streak_insurance" -> Particle.TOTEM_OF_UNDYING;
            case "executioner" -> Particle.DAMAGE_INDICATOR;
            case "flame_rod" -> Particle.FLAME;
            default -> Particle.END_ROD;
        };
    }

    private void visual(Player player, String talent, boolean ready, boolean subtle) {
        if (!SeasonVisuals.legacyVisual(player, talent, ready, subtle)) {
            if (this.enabled("enabled")) {
                if (this.enabled("sounds")) {
                    Sound s = ready ? Sound.BLOCK_NOTE_BLOCK_PLING : sound(talent);
                    player.playSound(
                        player.getLocation(),
                        s,
                        subtle ? 0.22F : (ready ? 0.8F : 0.65F),
                        ready ? 1.65F : (subtle ? 1.5F : 1.05F)
                    );
                }

                if (this.enabled("particles")) {
                    Location where = player.getLocation().add(0.0, 1.15, 0.0);
                    player.getWorld()
                        .spawnParticle(
                            ready ? Particle.END_ROD : particle(talent),
                            where,
                            subtle ? 4 : (ready ? 8 : 13),
                            0.33,
                            0.48,
                            0.33,
                            0.018
                        );
                }
            }
        }
    }

    private void alert(Player p, String message) {
        if (this.enabled("actionbar")) {
            Text.action(p, message);
            this.toastUntil.put(p.getUniqueId(), System.currentTimeMillis() + 1650L);
        }
    }

    public void activated(Player player, String key, long seconds) {
        String id = talentIdForKey(key);
        this.visual(player, id, false, false);
        this.alert(player, "&9&l" + name(key) + " &bACTIVATED" + (seconds > 0L ? " &8| &7" + seconds + "s cooldown" : ""));
    }

    public void passive(Player player, String id) {
        if (this.enabled("enabled")) {
            long now = System.currentTimeMillis();
            long spacing = Math.max(1000L, this.plugin.getConfig().getLong("talents.feedback.passive-interval-ms", 2500L));
            Map<String, Long> per = this.recentPassive.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
            if (now - per.getOrDefault(id, 0L) >= spacing) {
                per.put(id, now);
                this.visual(player, id, false, true);
                if (!id.equals("acrobat") && !id.equals("quick_hands") && !id.equals("battle_sense")) {
                    this.alert(player, "&b" + name(id) + " &7activated");
                }
            }
        }
    }

    public void unlocked(Player player, String talentId) {
        this.visual(player, talentId, false, false);
        this.alert(player, "&b&lTALENT UNLOCKED &8| &f" + name(talentId));
    }

    public boolean suppressBattleSense(Player player) {
        return System.currentTimeMillis() < this.toastUntil.getOrDefault(player.getUniqueId(), 0L);
    }

    /** Called once when a cooldown ends. Only this player sees and hears it. */
    void ready(Player player, String label) {
        if (this.enabled("sounds")) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8F, 1.65F);
        }

        if (this.enabled("particles")) {
            player.spawnParticle(Particle.END_ROD, player.getLocation().add(0.0, 1.15, 0.0), 8, 0.33, 0.48, 0.33, 0.018);
        }

        if (this.enabled("actionbar")) {
            SpreeUi20.notice(player, "ready:" + label, "&a&l✔ " + label.toUpperCase(Locale.ROOT) + " READY", 85);
        }

        if (this.enabled("ready-chat")) {
            Text.send(player, this.plugin.prefix() + "&a✔ " + label + " is off cooldown and ready!");
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        this.recentPassive.remove(id);
        this.toastUntil.remove(id);
    }

    public void shutdown() {
        this.recentPassive.clear();
        this.toastUntil.clear();
    }
}
