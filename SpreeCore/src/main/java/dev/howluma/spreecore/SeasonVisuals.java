package dev.howluma.spreecore;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class SeasonVisuals {
    private static final Map<String, SeasonVisuals.Cue> CUES = new HashMap<>();
    private static final Map<String, Object> PARTICLES = new HashMap<>();
    private static final Map<UUID, SeasonVisuals.Seen> SEEN = new HashMap<>();
    private static final long PRESENCE_INTERVAL = 6500L;
    private static long nextPrune;

    private static void add(String var0, String var1, String var2, float var3) {
        CUES.put(var0, new SeasonVisuals.Cue(var1, "minecraft:" + var2, var3));
    }

    private static boolean setting(String var0) {
        Object var1 = Season3.call(Season3.plugin, "getConfig");
        return Season3.yes(Season3.call(var1, "getBoolean", "talents.feedback." + var0, true));
    }

    private static boolean kind(String var0, String var1) {
        SeasonProgress.Option var2 = SeasonProgress.OPTIONS.get(var0);
        return var2 != null && var1.equals(var2.kind()) && CUES.containsKey(var0);
    }

    private static void show(Object var0, String var1, int var2, boolean var3, boolean var4) {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            SeasonVisuals.Cue var5 = CUES.get(var1);
            if (var5 != null && Season3.player(var0) && setting("enabled")) {
                Object var6 = Season3.call(var0, "getLocation");
                Object var7 = Season3.call(var0, "getWorld");
                if (setting("particles")) {
                    try {
                        Object var8 = PARTICLES.computeIfAbsent(
                            var5.particle(), var0x -> Season3.constant("org.bukkit.Particle", var0x)
                        );
                        Object var9 = Season3.call(Season3.call(var6, "clone"), "add", 0.0, 1.05, 0.0);
                        int var10 = var5.particle().equals("SWEEP_ATTACK") ? (var4 ? 1 : 3) : var2;
                        double var11 = var4 ? 0.22 : 0.45;
                        Season3.call(var7, "spawnParticle", var8, var9, var10, var11, 0.35, var11, 0.025);
                    } catch (RuntimeException | LinkageError var14) {
                        Season3.warn("vanilla ability particles: " + var5.particle(), var14);
                    }
                }

                if (var3 && setting("sounds")) {
                    try {
                        Season3.call(var7, "playSound", var6, var5.sound(), var4 ? 0.45F : 0.8F, var5.pitch());
                    } catch (RuntimeException | LinkageError var13) {
                        Season3.warn("vanilla ability sound: " + var5.sound(), var13);
                    }
                }
            }
        }
    }

    static void talent(Object var0, String var1) {
        Season3.guard("talent visual", () -> {
            if (kind(var1, "T")) {
                show(var0, var1, 14, true, false);
            }
        });
    }

    static void aftershock(Object var0) {
        Season3.guard("aftershock visual", () -> {
            talent(var0, "aftershock");
            Season3.msg(var0, "§6Aftershock activated");
        });
    }

    static void infusion(Object var0, String var1) {
        Season3.guard("infusion visual", () -> {
            if (kind(var1, "I") && setting("enabled") && Season3.has(var0, var1)) {
                long var2 = System.currentTimeMillis();
                SeasonVisuals.Seen var4 = SEEN.computeIfAbsent(Season3.uuid(var0), var0xx -> new SeasonVisuals.Seen());
                if (var2 - var4.used.getOrDefault(var1, 0L) >= 2500L) {
                    var4.used.put(var1, var2);
                    show(var0, var1, 8, true, true);
                }
            }
        });
    }

    static boolean legacyVisual(Object var0, String var1, boolean var2, boolean var3) {
        if (var2) {
            return false;
        } else if (kind(var1, "T")) {
            talent(var0, var1);
            return true;
        } else if (kind(var1, "I")) {
            infusion(var0, var1);
            return true;
        } else {
            return false;
        }
    }

    static void scan(Object var0, long var1) {
        Season3.guard(
            "infusion presence",
            () -> {
                if (setting("enabled")) {
                    if (var1 >= nextPrune) {
                        SEEN.values().removeIf(var2x -> var1 - var2x.lastSeen > 15000L);
                        nextPrune = var1 + 15000L;
                    }

                    UUID var3 = Season3.uuid(var0);
                    SeasonVisuals.Seen var4 = SEEN.computeIfAbsent(var3, var0xx -> new SeasonVisuals.Seen());
                    if (var1 - var4.lastSeen > 5000L) {
                        var4.active.clear();
                        var4.pending.clear();
                        var4.used.clear();
                        var4.nextPulse = var1 + 6500L + Math.floorMod(var3.hashCode(), 2000);
                    }

                    var4.lastSeen = var1;
                    LinkedHashSet<String> var5 = new LinkedHashSet<>();

                    for (String var7 : Season3.state(var0).active(Season3.levelOf(var0))) {
                        if (kind(var7, "I")) {
                            var5.add(var7);
                        }
                    }

                    ArrayList var9 = new ArrayList();

                    for (String var8 : var5) {
                        if (!var4.active.contains(var8)) {
                            var4.pending.addLast(var8);
                            var9.add(SeasonProgress.OPTIONS.get(var8).name());
                        }
                    }

                    var4.pending.removeIf(var1x -> !var5.contains(var1x));
                    var4.used.keySet().retainAll(var5);
                    var4.active = var5;
                    if (!var9.isEmpty()) {
                        Season3.msg(
                            var0, "§bActive upgrade" + (var9.size() == 1 ? "" : "s") + ": §f" + String.join("§7, §f", var9)
                        );
                    }

                    if (!var4.pending.isEmpty()) {
                        show(var0, var4.pending.removeFirst(), 9, true, true);
                        var4.nextPulse = var1 + 6500L;
                    } else if (var1 >= var4.nextPulse && !var5.isEmpty()) {
                        ArrayList var11 = new ArrayList(var5);
                        show(var0, (String)var11.get(Math.floorMod(var4.cursor++, var11.size())), 3, false, true);
                        var4.nextPulse = var1 + 6500L;
                    }
                }
            }
        );
    }

    static {
        add("combo_breaker", "SWEEP_ATTACK", "entity.player.attack.sweep", 1.2F);
        add("bloodlust", "HEART", "entity.player.levelup", 1.45F);
        add("momentum", "CLOUD", "entity.player.attack.knockback", 1.3F);
        add("concussive_blow", "CRIT", "block.anvil.land", 1.2F);
        add("riposte", "SWEEP_ATTACK", "item.shield.block", 1.55F);
        add("harpoon", "SPLASH", "entity.fishing_bobber.retrieve", 0.75F);
        add("breakthrough", "CRIT", "item.shield.break", 0.85F);
        add("fracture", "ELECTRIC_SPARK", "entity.iron_golem.damage", 1.05F);
        add("laceration", "DAMAGE_INDICATOR", "entity.player.attack.crit", 1.15F);
        add("crosswind", "CLOUD", "entity.wind_charge.wind_burst", 1.55F);
        add("second_wind", "END_ROD", "block.beacon.activate", 1.35F);
        add("iron_will", "WAX_ON", "block.anvil.use", 1.2F);
        add("cleanse", "HAPPY_VILLAGER", "block.amethyst_block.chime", 1.4F);
        add("tenacity", "ENCHANT", "block.respawn_anchor.charge", 1.5F);
        add("rearm", "WAX_ON", "item.armor.equip_iron", 1.5F);
        add("emergency_rations", "HAPPY_VILLAGER", "entity.player.burp", 1.5F);
        add("failsafe", "ELECTRIC_SPARK", "block.anvil.use", 0.8F);
        add("field_repair", "WAX_ON", "entity.experience_orb.pickup", 1.15F);
        add("escape_artist", "CLOUD", "entity.ender_dragon.flap", 1.3F);
        add("repulse", "CLOUD", "entity.breeze.shoot", 1.0F);
        add("pursuit", "CLOUD", "entity.player.attack.strong", 1.55F);
        add("aftershock", "ELECTRIC_SPARK", "entity.iron_golem.attack", 0.75F);
        add("cart_breach", "SMOKE", "item.shield.break", 0.6F);
        add("interruption", "CRIT", "block.note_block.bass", 0.8F);
        add("armorer", "WAX_ON", "item.armor.equip_diamond", 1.2F);
        add("airburst", "SMOKE", "item.shield.break", 0.75F);
        add("grapple", "CLOUD", "entity.fishing_bobber.retrieve", 1.35F);
        add("webbreaker", "POOF", "block.wool.break", 1.35F);
        add("siphon", "HEART", "entity.experience_orb.pickup", 0.8F);
        add("seismic_landing", "CRIT", "block.anvil.land", 0.85F);
        add("fleetfoot", "CLOUD", "entity.player.splash", 1.55F);
        add("invigorated", "ELECTRIC_SPARK", "block.beacon.power_select", 1.35F);
        add("regeneration", "HEART", "block.amethyst_block.chime", 1.1F);
        add("phoenix", "FLAME", "item.firecharge.use", 1.5F);
        add("fortunate", "HAPPY_VILLAGER", "entity.experience_orb.pickup", 1.6F);
        add("weaver", "POOF", "block.wool.place", 1.5F);
        add("overflow", "HEART", "block.amethyst_block.chime", 0.8F);
        add("golden_aegis", "WAX_ON", "block.enchantment_table.use", 1.4F);
        add("unburdened", "CLOUD", "item.armor.equip_leather", 1.6F);
        add("catalyst", "ENCHANT", "block.brewing_stand.brew", 1.15F);
        add("bastion", "WAX_ON", "item.shield.block", 0.8F);
        add("mastery", "ENCHANT", "entity.experience_orb.pickup", 1.35F);
        add("deep_reserve", "HAPPY_VILLAGER", "entity.player.burp", 0.9F);
        add("resolve", "WAX_ON", "block.respawn_anchor.charge", 0.85F);
        add("flowstate", "CRIT", "entity.player.attack.sweep", 1.55F);
        add("replenishment", "HAPPY_VILLAGER", "entity.item.pickup", 1.3F);
        add("free_spirit", "CLOUD", "entity.ender_dragon.flap", 1.4F);
        add("vital_exchange", "HEART", "block.brewing_stand.brew", 1.6F);
        add("sixth_sense", "END_ROD", "block.amethyst_block.chime", 1.5F);
        add("reflex", "ELECTRIC_SPARK", "item.shield.block", 1.6F);
        add("onslaught", "CRIT", "entity.player.attack.crit", 1.1F);
        add("versatility", "SWEEP_ATTACK", "item.armor.equip_chain", 1.45F);
        add("windrunner", "CLOUD", "entity.wind_charge.wind_burst", 1.45F);
        add("flame_rod", "FLAME", "item.firecharge.use", 1.1F);
        add("executioner", "DAMAGE_INDICATOR", "entity.player.attack.crit", 0.8F);
        add("sunder", "CRIT", "item.shield.break", 1.2F);
        add("scavenger", "HAPPY_VILLAGER", "entity.item.pickup", 1.55F);
        add("rebound", "CLOUD", "entity.wind_charge.wind_burst", 0.85F);
        add("disruptor", "ELECTRIC_SPARK", "item.crossbow.hit", 0.8F);
        add("bulwark", "WAX_ON", "item.shield.block", 1.05F);
    }

    private record Cue(String particle, String sound, float pitch) {
    }

    private static final class Seen {
        Set<String> active = new LinkedHashSet<>();
        ArrayDeque<String> pending = new ArrayDeque<>();
        Map<String, Long> used = new HashMap<>();
        long lastSeen;
        long nextPulse;
        int cursor;
    }
}
