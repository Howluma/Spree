package dev.howluma.spreecore;

import java.util.*;
import eu.zjck.cartDebuffer.util.ExplosionMath;

public final class CoreChecks {
    private static int checked;
    private static void check(boolean value) {
        checked++;
        if (!value) throw new AssertionError("Core check " + checked);
    }
    private static void maceCooldown() {
        check(MaceCooldownGate.blocks(1.5, false, 100, 99));
        check(MaceCooldownGate.blocks(30, false, 100, 99));
        check(!MaceCooldownGate.blocks(1.49, false, 100, 99));
        check(!MaceCooldownGate.blocks(30, true, 100, 99));
        check(!MaceCooldownGate.blocks(30, false, 100, 100));
        check(MaceCooldownGate.ORDINARY_FALL < MaceCooldownGate.TRIGGER_FALL);
        float[] fall = {12};
        UUID id = new UUID(0, 1);
        var player = (org.bukkit.entity.Player) java.lang.reflect.Proxy.newProxyInstance(
            CoreChecks.class.getClassLoader(), new Class<?>[]{org.bukkit.entity.Player.class}, (p, m, a) -> switch (m.getName()) {
                case "getUniqueId" -> id;
                case "getFallDistance" -> fall[0];
                case "setFallDistance" -> { fall[0] = (Float) a[0]; yield null; }
                default -> throw new UnsupportedOperationException(m.getName());
            });
        var gate = new MaceCooldownGate();
        gate.withhold(player);
        check(fall[0] == 1);
        check(gate.landed(player) && fall[0] == 0);
        gate.restore(player);
        check(fall[0] == 0);
        fall[0] = 12;
        gate.withhold(player);
        fall[0] += 0.5F;
        gate.restore(player);
        check(fall[0] == 12.5F);
        gate.withhold(player);
        fall[0] = 0;
        gate.restore(player);
        check(fall[0] == 0);
        check(!gate.landed(player));
    }

    private static void talentStatus() {
        var none = new LinkedHashMap<String, Long>();
        check(TalentStatus.strip(none).isEmpty());
        none.put("Laceration", 0L);
        check(TalentStatus.strip(none).equals("&a✔ Laceration"));
        none.put("Grapple", 12L);
        check(TalentStatus.strip(none).equals("&7Grapple &c12s &8| &a✔ Laceration"));
        none.put("Siphon", 3L);
        none.put("Pursuit", 75L);
        none.put("Rearm", 9L);
        check(TalentStatus.strip(none).equals("&7Siphon &c3s &8| &7Rearm &c9s &8| &7Grapple &c12s &8| &7+1 more &8| &a✔ 1 ready"));
        check(TalentStatus.progress(100, 180, 100) == 1 && TalentStatus.progress(100, 180, 140) == 0.5F);
        check(TalentStatus.progress(100, 180, 200) == 0 && TalentStatus.progress(100, 100, 100) == 0);
        for (var option : SeasonProgress.OPTIONS.values()) {
            if (option.kind().equals("T")) check(TalentStatus.label(option.id()).equals(option.name()));
        }
        check(TalentStatus.label("mace_wielder").equals("Mace Slam"));
    }

    private static void goldenAppleWeakness() {
        check(GoldenAppleWeakness.remaining(75) == 0.25 && GoldenAppleWeakness.remaining(0) == 1);
        check(GoldenAppleWeakness.remaining(100) == 0 && GoldenAppleWeakness.remaining(150) == 0);
        check(GoldenAppleWeakness.scaled(4, 0.25) == 1 && GoldenAppleWeakness.scaled(100, 0.25) == 25);
        for (String what : List.of("hunger", "saturation", "regeneration", "absorption")) {
            check(SeasonTalentBalance.defaultValue("interruption." + what) == 75);
        }
        check(SeasonTalentBalance.defaultValue("interruption.window") == 4);
        var id = new java.util.UUID(0, 1);
        check(!GoldenAppleWeakness.active(id));
    }

    private static void spearArmorWear() {
        var random = new java.util.Random(1);
        check(SpearArmorWear.limited(5, 5, 1, random) == 1 && SpearArmorWear.limited(1, 1, 1, random) == 1);
        check(SpearArmorWear.limited(5, 5, 2, random) == 2 && SpearArmorWear.limited(2, 2, 3, random) == 2);
        // A piece where Unbreaking let 2 of 5 points through loses its single point 2 times in 5.
        int worn = 0;
        for (int i = 0; i < 20000; i++) {
            worn += SpearArmorWear.limited(5, 2, 1, random);
        }
        check(Math.abs(worn / 20000.0 - 0.4) < 0.02);
    }

    private static void catalog() {
        // The resource pack numbers the labels by row, so the rows never move.
        check(SeasonProgress.LABELS.indexOf("fleetfoot") == 30 && SeasonProgress.LABELS.indexOf("combo_breaker") == 60 && SeasonProgress.LABELS.indexOf("gust_chain") == 119);
        for (String id : Season105.REMOVED) check(SeasonProgress.LABELS.contains(id) && !SeasonProgress.OPTIONS.containsKey(id) && SeasonTalentBalance.fields(id).isEmpty());
        for (var option : SeasonProgress.OPTIONS.values()) {
            check(option.prerequisite().isEmpty() || SeasonProgress.OPTIONS.containsKey(option.prerequisite()));
            if (option.kind().equals("T") && !option.id().equals("aftershock")) check(SeasonUI.defaultCooldown(option) > 0);
        }
        for (String id : Season61.REPLACED) check(!SeasonProgress.OPTIONS.containsKey(id));
        for (String id : Season77.REPLACED) check(!SeasonProgress.OPTIONS.containsKey(id));
    }

    private static void rotation() throws Exception {
        var config = new org.bukkit.configuration.file.YamlConfiguration();
        config.loadFromString(java.nio.file.Files.readString(java.nio.file.Path.of("SpreeCore/src/main/resources/config.yml")));
        var first = config.getStringList(UpgradePool.PATH + ".first-cycle");
        check(first.size() == 30 && new HashSet<>(first).size() == 30 && config.getInt(UpgradePool.PATH + ".infusions") == 15 && config.getInt(UpgradePool.PATH + ".talents") == 15);
        // Privileges never rotate, so an upgrade in the cycle can only need one of those.
        for (var option : SeasonProgress.OPTIONS.values()) check(option.prerequisite().isEmpty() || SeasonProgress.OPTIONS.get(option.prerequisite()).kind().equals("V"));
        for (String kind : List.of("I", "T")) {
            check(first.stream().filter(id -> SeasonProgress.OPTIONS.get(id).kind().equals(kind)).count() == 15);
            var all = SeasonProgress.OPTIONS.values().stream().filter(o -> o.kind().equals(kind)).map(SeasonProgress.Option::id).toList();
            for (int seed = 0; seed < 50; seed++) {
                var random = new Random(seed);
                var used = new HashMap<String, Integer>();
                var since = new HashMap<String, Integer>();
                var active = UpgradePool.pick(kind, 15, first, Map.of(), random);
                check(new HashSet<>(first).containsAll(active));
                for (int cycle = 1; cycle <= 20; cycle++) {
                    check(active.size() == 15);
                    for (String id : active) { used.put(id, cycle); since.putIfAbsent(id, cycle); }
                    since.keySet().retainAll(active);
                    var next = UpgradePool.following(kind, 15, 5, active, since, used, random);
                    // 10 of 15 stay. The oldest leave, so nothing is in use for more than three cycles.
                    check(next.size() == 15 && next.stream().filter(active::contains).count() == 10);
                    for (String id : active) check(cycle - since.get(id) < 3);
                    // Nothing joins while something that was out longer stays out.
                    var joined = next.stream().filter(id -> !since.containsKey(id)).toList();
                    int newest = joined.stream().mapToInt(id -> used.getOrDefault(id, 0)).max().orElseThrow();
                    for (String id : all) check(next.contains(id) || active.contains(id) || used.getOrDefault(id, 0) >= newest);
                    for (String id : all) check(cycle < 8 || used.getOrDefault(id, 0) >= cycle - 5);
                    active = next;
                }

                for (String id : active) used.put(id, 21);
                check(UpgradePool.following(kind, 15, 0, active, since, used, random).equals(active));
                check(UpgradePool.following(kind, 15, 99, active, since, used, random).stream().noneMatch(active::contains));
            }
        }
        check(UpgradePool.pick("I", 3, List.of("power", "nothing", "riposte", "weaver"), Map.of(), new Random(1)).contains("weaver"));
        check(UpgradePool.pick("T", 99, List.of(), Map.of(), new Random(1)).size() == 36);
        check(UpgradePool.others(Set.copyOf(first)).size() == 45);
        check(UpgradePool.time(1).equals("1 minute") && UpgradePool.time(3600000L).equals("60 minutes") && UpgradePool.time(86400000L).equals("24 hours") && UpgradePool.time(604800000L).equals("7 days"));

        var state = new SeasonProgress.State();
        state.majors.putAll(Map.of(0, "harpoon", 3, "mace_wielder", 6, "aftershock", 9, "regeneration", 12, "riposte"));
        UpgradePool.rest(Set.of("harpoon", "aftershock", "fleetfoot"));
        try {
            // Resting upgrades keep their slots and do nothing. Nobody can choose them.
            check(state.active(15).equals(Set.of("mace_wielder", "regeneration", "riposte")) && state.pending(12) == 12 && state.owned().size() == 5);
            check(!state.eligible("I", 15, 15).contains("fleetfoot") && state.eligible("I", 15, 15).contains("overflow"));
            state.offers.put("m15", List.of("fleetfoot", "overflow", "bastion"));
            var roll = state.roll("m15", "I", 15, 15, new Random(5));
            check(roll.size() == 3 && !roll.contains("fleetfoot") && roll.containsAll(List.of("overflow", "bastion")));
            check(!state.choose("m15", "I", 15, 15, "fleetfoot"));
        } finally {
            UpgradePool.rest(Set.of());
        }

        check(state.active(15).size() == 5);
    }

    private static SeasonProgress.State majors(Map<Integer, String> majors) {
        var state = new SeasonProgress.State();
        state.majors.putAll(majors);
        majors.forEach((slot, id) -> state.kinds.put(slot, SeasonProgress.OPTIONS.get(id).kind()));
        return state;
    }

    private static void replacements() throws Exception {
        var state = majors(Map.of(0, "mace_wielder", 3, "fleetfoot", 9, "aftershock", 12, "riposte"));
        UpgradePool.rest(Set.of("harpoon", "fleetfoot", "aftershock"));
        try {
            check(UpgradePool.settle(state, true).equals(Map.of(3, "fleetfoot", 9, "aftershock")));
            // Each slot offers three new ones of any kind.
            check(state.majors.equals(Map.of(0, "mace_wielder", 12, "riposte")) && state.kinds.equals(Map.of(0, "V", 12, "T")));
            check(UpgradePool.settle(state, true).isEmpty() && state.owned().equals(Set.of("mace_wielder", "riposte")));
            var saved = new Properties();
            state.write(saved, "");
            // 3.105 saved the old upgrade to give it back later.
            saved.setProperty("x.3", "fleetfoot");
            state = SeasonProgress.State.read(saved, "");
            var roll = state.roll("m3", "M", 12, 3, new Random(1));
            check(roll.size() == 3 && !roll.contains("fleetfoot") && state.choose("m3", "M", 12, 3, roll.get(0)));
            // The old one does not come back by itself, but can be chosen again.
            UpgradePool.rest(Set.of("harpoon"));
            check(UpgradePool.settle(state, true).isEmpty() && state.majors.get(3).equals(roll.get(0)) && state.eligible("I", 12, 6).contains("fleetfoot"));
            UpgradePool.rest(Set.of(roll.get(0)));
            check(UpgradePool.settle(state, false).isEmpty() && state.majors.get(3).equals(roll.get(0)) && !state.active(15).contains(roll.get(0)));
        } finally {
            UpgradePool.rest(Set.of());
        }
    }

    /** Infusions, Talents and Privileges are one category, in every slot. */
    private static void oneCategory() {
        var state = new SeasonProgress.State();
        for (int slot = 0; slot <= 15; slot += 3) {
            check(state.eligible("M", 15, slot).size() == SeasonProgress.OPTIONS.values().stream().filter(o -> !o.kind().equals("P") && o.prerequisite().isEmpty()).count());
        }

        var seen = new HashSet<String>();
        var random = new Random(1);
        for (int i = 0; i < 300; i++) {
            state.offers.clear();
            var roll = state.roll("m0", "M", 0, 0, random);
            check(new HashSet<>(roll).size() == 3);
            roll.forEach(id -> seen.add(SeasonProgress.OPTIONS.get(id).kind()));
        }

        check(seen.equals(Set.of("I", "T", "V")));
        // Any of them fits at 0 Spree, and an upgrade there stays where it is.
        state.offers.put("m0", List.of("weaver", "riposte", "undying"));
        check(!state.choose("m0", "P", 0, 0, "weaver") && state.choose("m0", "M", 0, 0, "weaver") && state.kinds.equals(Map.of(0, "I")));
        state.majors.put(3, "mace_wielder");
        check(UpgradePool.settle(state, true).isEmpty() && state.majors.equals(Map.of(0, "weaver", 3, "mace_wielder")));
        // The offers of what needs Mace Wielder leave out the slot that holds it.
        check(!state.eligible("M", 15, 3).contains("aftershock") && state.eligible("M", 15, 6).contains("aftershock"));
        // A Fate Sigil at 0 Spree.
        state.reforge.add(0);
        state.reforgeKind = "M";
        state.offers.put("rm0", List.of("riposte"));
        check(state.choose("rm0", "M", 0, 0, "riposte") && state.majors.get(0).equals("riposte") && state.kinds.get(0).equals("T"));
        // Swaps work at 0 Spree too.
        check(UpgradeSwap.targets(majors(Map.of(0, "undying", 6, "weaver")), 3, "weaver").equals(List.of(0)));

        // Data from 3.106: a chosen category without an upgrade, and a reroll. Both start over with the whole pool.
        state = majors(Map.of(0, "tnt_user", 6, "weaver"));
        state.kinds.put(3, "V");
        state.offers.putAll(Map.of("m3", List.of("undying", "mace_wielder"), "p4", List.of("power"), "rm6", List.of("reflex")));
        state.reforge.add(6);
        state.reforgeKind = "I";
        var saved = new Properties();
        state.write(saved, "");
        state = SeasonProgress.State.read(saved, "");
        check(state.kinds.equals(Map.of(0, "V", 6, "I")) && state.offers.equals(Map.of("p4", List.of("power"))) && state.reforgeKind.equals("M") && state.reforge.equals(Set.of(6)));
        // An offer made by this version survives a restart.
        var roll = state.roll("m3", "M", 6, 3, random);
        saved.clear();
        state.write(saved, "");
        check(SeasonProgress.State.read(saved, "").offers.get("m3").equals(roll));
    }

    private static void shieldBash() {
        var player = new org.bukkit.util.BoundingBox(-0.3, 0, -0.3, 0.3, 1.5, 0.3);
        for (double angle = 0; angle < 6.3; angle += 0.3) {
            var ahead = new org.bukkit.util.Vector(Math.cos(angle), 0, Math.sin(angle));
            var left = new org.bukkit.util.Vector(-ahead.getZ(), 0, ahead.getX());
            // Standing still: 2.1 blocks ahead and 1.2 to each side, measured between the middles of both players.
            check(bash(player, player, ahead, ahead.clone().multiply(2.05)) && !bash(player, player, ahead, ahead.clone().multiply(2.15)));
            check(bash(player, player, ahead, left.clone().multiply(1.15).add(ahead)) && !bash(player, player, ahead, left.clone().multiply(1.25).add(ahead)));
            check(!bash(player, player, ahead, ahead.clone().multiply(-0.7)));
            // The way of one tick counts, also when the enemy was passed in it.
            var moved = player.clone().shift(ahead.clone().multiply(2));
            check(bash(player, moved, ahead, ahead.clone().multiply(0.5)) && bash(player, moved, ahead, ahead.clone().multiply(4)) && !bash(player, moved, ahead, ahead.clone().multiply(4.2)));
            check(bash(player, player, ahead, ahead.clone().setY(1.9)) && !bash(player, player, ahead, ahead.clone().setY(2.2)));
        }
    }

    private static boolean bash(org.bukkit.util.BoundingBox from, org.bukkit.util.BoundingBox to, org.bukkit.util.Vector ahead, org.bukkit.util.Vector at) {
        return CombatExtensions.inBashPath(from, to, ahead, new org.bukkit.util.BoundingBox(-0.3, 0, -0.3, 0.3, 1.8, 0.3).shift(at), SeasonTalentBalance.defaultValue("shield_bash.reach"), SeasonTalentBalance.defaultValue("shield_bash.width"));
    }

    private static void removedUpgrades() {
        var saved = new Properties();
        var state = new SeasonProgress.State();
        state.perks.putAll(Map.of(1, "insight", 2, "power", 3, "reach", 4, "precision", 5, "recovery"));
        state.majors.putAll(Map.of(0, "tnt_user", 3, "ricochet", 6, "riposte", 9, "potency", 12, "lancer", 15, "deep_reserve"));
        state.kinds.putAll(Map.of(0, "V", 3, "V", 6, "T", 9, "V", 12, "V", 15, "I"));
        state.reserve = 4;
        state.offers.put("m18", List.of("ambrosia", "undying"));
        state.offers.put("m21", List.of("vanguard", "toxicologist"));
        state.cooldowns.putAll(Map.of("ballistic_demolition", 5L, "failsafe_IRON_BOOTS", 5L, "riposte", 6L, "lunge", 7L, "riptide", 8L));
        state.reforge.addAll(List.of(3, 6));
        state.reforgeKind = "?";
        state.write(saved, "");
        var read = SeasonProgress.State.read(saved, "");
        check(read.perks.equals(Map.of(2, "power")) && read.majors.equals(Map.of(0, "tnt_user", 3, "ricochet", 6, "riposte", 12, "lancer", 15, "deep_reserve")));
        check(read.kinds.equals(Map.of(0, "V", 3, "T", 6, "T", 12, "T", 15, "I")) && read.offers.equals(Map.of("m18", List.of("undying"))) && read.reserve == 4);
        check(read.cooldowns.equals(Map.of("failsafe_IRON_BOOTS", 5L, "riposte", 6L, "lancer", 7L)) && read.reforge.equals(Set.of(3, 6)) && read.reforgeKind.equals("M"));
        check(read.pending(9) == 9);
        // Owners of Tidewalker, removed in 3.110, choose something else in its slot.
        var rider = new SeasonProgress.State();
        rider.majors.putAll(Map.of(0, "tidewalker", 3, "lancer"));
        rider.kinds.putAll(Map.of(0, "T", 3, "T"));
        rider.cooldowns.putAll(Map.of("tidewalker", 8L, "lancer", 7L));
        Season105.migrate(rider);
        check(rider.majors.equals(Map.of(3, "lancer")) && rider.kinds.equals(Map.of(3, "T")) && rider.cooldowns.equals(Map.of("lancer", 7L)));
        check(SaplingPulses.delay(60, 180, 0.0) == 1200 && SaplingPulses.delay(60, 180, 0.999999) == 3600 && SaplingPulses.delay(90, 10, 0.5) == 1800);
        var hill = new KingOfTheHill.Hill(new UUID(0, 1), 10, 70, -5, 8);
        check(hill.contains(10.5, 70, -4.5, 10, 3) && hill.contains(18.4, 80, -4.5, 10, 3) && hill.contains(2.6, 67, -4.5, 10, 3));
        check(!hill.contains(18.6, 70, -4.5, 10, 3) && !hill.contains(17, 70, 2, 10, 3) && !hill.contains(10.5, 80.1, -4.5, 10, 3) && !hill.contains(10.5, 66.9, -4.5, 10, 3));
        var times = new LinkedHashMap<UUID, KingOfTheHill.Score>();
        times.put(new UUID(0, 1), new KingOfTheHill.Score("A", 5000));
        times.put(new UUID(0, 2), new KingOfTheHill.Score("B", 9000));
        times.put(new UUID(0, 3), new KingOfTheHill.Score("C", 9000));
        check(KingOfTheHill.ranking(times).stream().map(score -> score.name).toList().equals(List.of("B", "C", "A")));
        check(KingOfTheHill.clock(1_800_000).equals("30:00") && KingOfTheHill.clock(61_999).equals("1:01") && KingOfTheHill.clock(5_400_000).equals("90:00"));

        // Balance numbers changed in the menu move with their upgrades.
        var balance = new Properties();
        balance.putAll(Map.of("lancer.cooldown", "20", "spear_mastery.cap", "4.0", "spear_mastery.wear", "bad", "unrestrained.falloff", "55", "power.percent", "7"));
        check(Season105.takeOld(balance).equals(Map.of("lancer.cooldown", 20.0, "spear_mastery.cap", 4.0)));
        check(balance.equals(Map.of("tnt_user.falloff", "55", "power.percent", "7")));
        for (var count : Map.of("P", 9, "I", 39, "T", 36, "V", 6).entrySet()) {
            check(SeasonProgress.OPTIONS.values().stream().filter(o -> o.kind().equals(count.getKey())).count() == count.getValue());
        }
    }

    private static void airSteering() {
        var still = new org.bukkit.util.Vector();
        var east = new org.bukkit.util.Vector(1, 0, 0);
        var west = new org.bukkit.util.Vector(-1, 0, 0);
        check(Math.abs(AirSteering.push(still, east, 1).getX() - AirSteering.VANILLA) < 1.0E-9);
        for (double speed : new double[]{0.1, 0.28, 1.5}) {
            var motion = new org.bukkit.util.Vector(speed, -3, 0);
            var ahead = AirSteering.push(motion, east, 3);
            check(ahead.getY() == 0 && speed + ahead.getX() <= Math.max(speed, AirSteering.CRUISE) + 1.0E-9);
            check(AirSteering.push(motion, west, 1).getX() < 0);
            var turned = motion.clone().setY(0).add(AirSteering.push(motion, new org.bukkit.util.Vector(0, 0, 1), 1));
            check(turned.getZ() > 0 && turned.length() <= Math.max(speed, AirSteering.CRUISE) + 1.0E-9);
        }
    }

    private static void replacedUpgrades() {
        var state = new SeasonProgress.State();
        state.majors.putAll(Map.of(0, "adrenaline", 3, "harpoon", 6, "portable_cache"));
        state.kinds.putAll(Map.of(0, "T", 3, "T", 6, "V"));
        state.cooldowns.put("chainbreaker", 5L);
        state.cooldowns.put("harpoon", 5L);
        state.offers.put("m9", List.of("chainbreaker", "harpoon"));
        state.offers.put("m12", List.of("adrenaline"));
        state.majors.put(9, "silkstride");
        state.kinds.put(9, "I");
        Season61.migrate(state);
        check(state.majors.equals(Map.of(3, "harpoon")) && state.kinds.equals(Map.of(3, "T")));
        check(state.cooldowns.keySet().equals(Set.of("harpoon")));
        check(state.offers.equals(Map.of("m9", List.of("harpoon"))));
    }

    private static void onslaught() {
        // A full-charge critical adds half of the weapon's damage; 0.9 charge scales it like the game does.
        check(Math.abs(Onslaught.extra(7, 1, 0.5) - 3.5) < 1.0E-9);
        check(Math.abs(Onslaught.extra(10, 0.9, 0.5) - 4.24) < 1.0E-9);
        check(SeasonTalentBalance.defaultValue("onslaught.percent") == 50);
    }

    private static void flameRod() {
        // A shield only stops the fire of something that comes at its front.
        var north = new org.bukkit.util.Vector(0, 0, -1);
        check(FlameRodMath.facing(north, new org.bukkit.util.Vector(0.4, -0.2, 2)));
        check(!FlameRodMath.facing(north, new org.bukkit.util.Vector(0.4, -0.2, -2)));
        check(SeasonTalentBalance.defaultValue("flame_rod.duration") == 4);
    }

    private static void balance377() {
        // Replaced perks and copies above the limit go back to their owner as open selections.
        var state = new SeasonProgress.State();
        for (int slot = 1; slot <= 7; slot++) state.perks.put(slot, "power");
        state.perks.putAll(Map.of(8, "featherweight", 9, "deflection", 10, "leech"));
        state.offers.put("p11", List.of("marksman", "power", "agility"));
        state.reforge.addAll(List.of(5, 7));
        state.reforgeKind = "P";
        Season77.migrate(state);
        check(state.offers.equals(Map.of("p11", List.of("power", "agility"))));
        check(Season77.trim(state) && !Season77.trim(state));
        check(state.perks.keySet().equals(Set.of(1, 2, 3, 4, 5, 10)) && state.reforge.equals(Set.of(5)));
        check(state.stacks(15, "power") == 5 && state.stacks(2, "power") == 2);
        check(!state.eligible("P", 15, 6).contains("power") && state.eligible("P", 15, 6).size() == 8);
        // An offer made before the limit was reached is filled up with other perks.
        check(state.roll("p11", "P", 15, 11, new Random(1)).size() == 3 && !state.offers.get("p11").contains("power"));
        state.perks.remove(3);
        check(state.eligible("P", 15, 6).contains("power"));

        // Every perk has a limit of 5, and a player who always stacks the same ones still gets three options each time.
        var perks = SeasonProgress.OPTIONS.values().stream().filter(o -> o.kind().equals("P")).map(SeasonProgress.Option::id).toList();
        check(Set.copyOf(perks).equals(Set.of("power", "dexterity", "vitality", "fortitude", "leech", "restoration", "agility", "stability", "attrition")));
        for (String perk : perks) check(AbilityBalance.maxCopies(perk) == 5 && SeasonProgress.OPTIONS.get(perk).text().endsWith("up to 5 copies"));
        check(AbilityBalance.maxCopies("fleetfoot") == Integer.MAX_VALUE);
        for (int seed = 0; seed < 50; seed++) {
            var greedy = new SeasonProgress.State();
            var random = new Random(seed);
            for (int slot = 1; slot <= 15; slot++) {
                var offer = greedy.roll("p" + slot, "P", 15, slot, random);
                check(offer.size() == 3 && new HashSet<>(offer).size() == 3);
                var best = offer.stream().min(java.util.Comparator.comparingInt(perks::indexOf)).orElseThrow();
                check(greedy.choose("p" + slot, "P", 15, slot, best));
            }
            for (String perk : perks) check(java.util.Collections.frequency(greedy.perks.values(), perk) <= 5);
        }

        // Old saved numbers make room for the new ones. Unrelated and higher values stay.
        var saved = new Properties();
        saved.putAll(Map.of("demolitionist.cap", "7.5", "momentum.damage", "40", "riposte.damage", "80", "tnt_user.cap", "8"));
        check(Season77.removeOld(saved).equals(Map.of("demolitionist.cap", "7.5", "momentum.damage", "40")));
        check(saved.stringPropertyNames().equals(Set.of("riposte.damage", "tnt_user.cap")));

        check(Math.abs(Season22Consumption.duration(1.6F, true) - 0.4F) < 1.0E-6);
        check(Season22Consumption.duration(1.6F, false) == 1.6F);
        double falloff = AbilityBalance.v("tnt_user.falloff") / 100;
        check(TntFalloffMath.adjustMultiplier(1, 1, falloff, 8) > 0.99 && Math.abs(TntFalloffMath.adjustMultiplier(1, 4, falloff, 8) - 0.9) < 1.0E-9);

        check(DeathSounds.tier(0).equals("normal") && DeathSounds.tier(5).equals("normal") && DeathSounds.tier(6).equals("above-5"));
        check(DeathSounds.tier(10).equals("above-5") && DeathSounds.tier(11).equals("above-10") && DeathSounds.tier(15).equals("at-15"));
        check(DeathSounds.cue("block.bell.use 0.8 0.6 4").equals(new DeathSounds.Cue("block.bell.use", 0.8F, 0.6F, 4)));
        check(DeathSounds.cue("Bad Sound") == null && DeathSounds.cue("block.bell.use loud") == null);
    }

    private static void upgradeSwaps() {
        var state = new SeasonProgress.State();
        state.majors.putAll(Map.of(0, "tnt_user", 3, "airburst", 6, "harpoon", 9, "laceration", 12, "undying"));
        state.kinds.putAll(Map.of(0, "V", 3, "T", 6, "T", 9, "T", 12, "V"));
        var majors = Map.copyOf(state.majors);
        // Spree 6: Laceration and Undying are saved, the other three are active.
        check(UpgradeSwap.savedSlot(state, 6, "laceration") == 9 && UpgradeSwap.savedSlot(state, 6, "harpoon") == -1);
        check(UpgradeSwap.targets(state, 6, "laceration").equals(List.of(0, 3, 6)));
        check(UpgradeSwap.problem(state, 6, "laceration", 9, 6).isEmpty());
        check(UpgradeSwap.problem(state, 6, "laceration", 9, 0).equals("Needed by Breach Charge"));
        check(UpgradeSwap.problem(state, 6, "undying", 12, 0).equals("Needed by Breach Charge"));
        var needs = new SeasonProgress.State();
        needs.majors.putAll(Map.of(3, "tnt_user", 9, "airburst"));
        needs.kinds.putAll(Map.of(3, "V", 9, "T"));
        check(UpgradeSwap.problem(needs, 6, "airburst", 9, 3).equals("Requires TNT User"));
        check(!UpgradeSwap.swap(state, 6, "laceration", 9, 0) && state.majors.equals(majors));
        check(!UpgradeSwap.swap(state, 9, "laceration", 9, 6) && !UpgradeSwap.swap(state, 6, "laceration", 9, 12));
        check(UpgradeSwap.swap(state, 6, "undying", 12, 6));
        check(state.majors.get(6).equals("undying") && state.majors.get(12).equals("harpoon"));
        check(state.kinds.get(6).equals("V") && state.kinds.get(12).equals("T"));
        check(state.active(6).equals(Set.of("tnt_user", "airburst", "undying")));
        check(new HashSet<>(state.majors.values()).equals(new HashSet<>(majors.values())));
        // Perks trade with perks, and swapping a perk for itself is not offered.
        var perks = SeasonProgress.OPTIONS.values().stream().filter(o -> o.kind().equals("P")).map(SeasonProgress.Option::id).limit(2).toList();
        state.perks.putAll(Map.of(1, perks.get(0), 2, perks.get(1), 7, perks.get(0)));
        check(UpgradeSwap.targets(state, 6, perks.get(0)).equals(List.of(2)));
        check(UpgradeSwap.swap(state, 6, perks.get(0), 7, 2));
        check(state.stacks(6, perks.get(0)) == 2 && state.stacks(6, perks.get(1)) == 0 && state.perks.get(7).equals(perks.get(1)));
    }

    static void seasonLaunch() {
        check(SeasonLaunch.inside(-10, -10, 20) && SeasonLaunch.inside(9.99, 9, 20));
        check(!SeasonLaunch.inside(10, 0, 20) && !SeasonLaunch.inside(0, -10.01, 20));
        check(SeasonLaunch.clock(1800000).equals("30:00") && SeasonLaunch.clock(59001).equals("1:00") && SeasonLaunch.clock(-5).equals("0:00"));
        check(SeasonLaunch.warningPassed(600500, 599500) == 600 && SeasonLaunch.warningPassed(599500, 598500) == 0);
        check(!SeasonLaunch.majorLocked(0));
        check(WanderingTraders.interval(24000, 1) == 24000 && WanderingTraders.interval(24000, 1.35) == 17778 && WanderingTraders.interval(24000, 99) == 2400);
        check(ZoneMath.nearby(50, 0, 0) && ZoneMath.nearby(-30, 40, 0) && !ZoneMath.nearby(50.1, 0, 0) && !ZoneMath.nearby(30, 40, 1));
        check(ZoneMath.nearSpawn(-200, 0, 200) && ZoneMath.nearSpawn(120, 160, 200) && !ZoneMath.nearSpawn(200.5, 0, 200) && !ZoneMath.nearSpawn(150, 150, 200) && !ZoneMath.nearSpawn(0, 0, 0));
    }

    private static EnchantRolls.Entry entry(String id, int max, int weight, String... conflicts) {
        return new EnchantRolls.Entry(id, max, weight, Set.of(conflicts));
    }

    private static void enchantRolls() {
        var sword = List.of(entry("sharpness", 5, 100), entry("unbreaking", 3, 25), entry("mending", 1, 15), entry("looting", 3, 12), entry("sweeping_edge", 3, 8), entry("off", 1, 0));
        int sharp = 0, count = 0, full = 0, rounds = 20000;
        for (int seed = 0; seed < rounds; seed++) {
            check(EnchantRolls.cost(seed, 2, 15) == 30 && EnchantRolls.cost(seed, 0, 0) >= 1);
            var top = EnchantRolls.gear(sword, seed, 2, 30, 0.7, 0.1);
            check(top.equals(EnchantRolls.gear(sword, seed, 2, 30, 0.7, 0.1)));
            for (var e : sword) check(!top.containsKey(e.id()) || top.get(e.id()) == e.max());
            check(!top.isEmpty() && !top.containsKey("off"));
            sharp += top.containsKey("sharpness") ? 1 : 0;
            count += top.size();
            full += top.size() == 5 ? 1 : 0;
        }
        System.out.println("level 30 sword: Sharpness " + sharp * 100.0 / rounds + "%, average enchantments " + count / (double)rounds);
        check(sharp > rounds * 0.75 && count < rounds * 2.5);
        check(full > rounds * 0.09 && full < rounds * 0.11);
        var shield = List.of(entry("unbreaking", 3, 25), entry("mending", 1, 15));
        for (int seed = 0; seed < 5000; seed++) {
            check(EnchantRolls.gear(shield, seed, 2, 30, 1.0, 0.0).size() == 1 && EnchantRolls.gear(shield, seed, 2, 30, 0.0, 1.0).size() == 2);
        }

        var tool = List.of(entry("efficiency", 5, 100), entry("fortune", 3, 12, "silk_touch"), entry("silk_touch", 1, 6, "fortune"));
        for (int seed = 0; seed < 5000; seed++) {
            var got = EnchantRolls.gear(tool, seed, 2, 30, 1.0, 1.0);
            check(got.size() == 2 && !(got.containsKey("fortune") && got.containsKey("silk_touch")));
            check(EnchantRolls.gear(tool, seed, 0, 1, 1.0, 1.0).values().stream().allMatch(level -> level >= 1 && level <= 2));
        }

        for (int seed = 0; seed < 5000; seed++) {
            for (int slot = 0; slot < 3; slot++) {
                int cost = EnchantRolls.cost(seed, slot, 0);
                check(cost <= 8);
                if (cost > 0) {
                    var weak = EnchantRolls.gear(sword, seed, slot, cost, 0.7, 0.1);
                    check(!weak.isEmpty() && !weak.containsKey("mending") && weak.values().stream().allMatch(level -> level <= 2));
                }
            }
        }
        for (int cost = 1; cost < 30; cost++) {
            check(EnchantRolls.level(5, cost, 1.0) <= 4 && EnchantRolls.level(5, cost, 1.0) <= EnchantRolls.level(5, cost + 1, 1.0));
            check(EnchantRolls.level(5, cost, 0.0) >= 1 && EnchantRolls.level(3, cost, 0.99) <= 2);
        }
        check(EnchantRolls.level(5, 30, 0.0) == 5 && EnchantRolls.level(5, 1, 1.0) == 1);

        var books = new java.util.ArrayList<EnchantRolls.Entry>();
        for (int i = 0; i < 20; i++) books.add(entry("e" + i, 4, 1));
        books.add(entry("knockback", 2, 1));
        var seen = new java.util.TreeMap<String, Integer>();
        for (int seed = 0; seed < 42000; seed++) {
            var ids = new HashSet<String>();
            for (int slot = 0; slot < 3; slot++) {
                var book = EnchantRolls.book(books, seed, slot);
                check(book.size() == 1);
                book.forEach((id, level) -> {
                    ids.add(id);
                    seen.merge(id.equals("knockback") ? id + level : id, 1, Integer::sum);
                    check(id.equals("knockback") || level == 4);
                });
            }
            check(ids.size() == 3);
        }
        for (var e : seen.entrySet()) check(Math.abs(e.getValue() - (e.getKey().startsWith("knockback") ? 3000 : 6000)) < 400);
        check(EnchantRolls.name("bane_of_arthropods", 5, 5).equals("Bane of Arthropods V") && EnchantRolls.name("mending", 1, 1).equals("Mending"));
    }

    /** Width in pixels in Minecraft's default font. Chat is 320 wide. */
    private static int width(String text) {
        int width = 0;
        boolean bold = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§') { bold = text.charAt(++i) == 'l'; continue; }
            width += (bold ? 1 : 0) + ("i!.,:;|'•".indexOf(c) >= 0 ? 2 : c == 'l' ? 3 : " tI[]()".indexOf(c) >= 0 ? 4 : "fk<>".indexOf(c) >= 0 ? 5 : c == '»' ? 7 : 6);
        }
        return width;
    }

    private static String resource(String name) throws java.io.IOException {
        try (var in = CoreChecks.class.getResourceAsStream(name)) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    private static void saving() {
        try {
            var folder = java.nio.file.Files.createTempDirectory("spree-saves");
            var file = folder.resolve("data.txt");
            var log = folder.resolve("logs/log.txt");
            SaveQueue.Failure none = reason -> { throw new AssertionError(reason); };
            SaveQueue.write(file, out -> out.write('0'), none);
            check(java.nio.file.Files.readString(file).equals("0"));
            SaveQueue.open();
            for (int i = 1; i <= 50; i++) {
                String text = i + "\n";
                SaveQueue.write(file, out -> out.write(text.getBytes()), none);
                SaveQueue.append(log, text, none);
            }
            SaveQueue.flush();
            check(java.nio.file.Files.readString(file).equals("50\n"));
            check(java.nio.file.Files.readAllLines(log).size() == 50 && java.nio.file.Files.readAllLines(log).get(9).equals("10"));
            var failures = new java.util.concurrent.atomic.AtomicInteger();
            SaveQueue.write(file, out -> { out.write('x'); throw new java.io.IOException("full"); }, reason -> failures.incrementAndGet());
            SaveQueue.flush();
            check(failures.get() == 1 && java.nio.file.Files.readString(file).equals("50\n"));
            SaveQueue.write(file, out -> out.write('z'), none);
            SaveQueue.close();
            check(java.nio.file.Files.readString(file).equals("z"));
            try (var left = java.nio.file.Files.list(folder)) { check(left.count() == 2); }
        } catch (java.io.IOException error) {
            throw new AssertionError(error);
        }
        var player = new UUID(5, 9);
        int once = 0;
        for (int tick = 100; tick < 120; tick++) {
            if (TickSpread.due(player, tick, 20)) { once++; check(TickSpread.due(player, tick, 10) && TickSpread.due(player, tick, 5)); }
        }
        check(once == 1);
    }

    /** Each move is attacker, victim, second. The answer is how many players teamed on V, asked at the end of the moves. */
    private static int teaming(String moves, int since, int now) {
        TeamFights fights = new TeamFights();
        for (String move : moves.split(" ")) {
            long when = Long.parseLong(move.substring(2)) * 1000;
            if (move.charAt(0) == '+') fights.died(new UUID(0, move.charAt(1)), when);
            else {
                fights.hit(new UUID(0, move.charAt(0)), new UUID(0, move.charAt(1)), 1, when, 15000, 36000);
                if (move.charAt(1) == 'V') fights.teaming(new UUID(0, 'V'), fights.since(new UUID(0, 'V'), when, 15000), when, 15000, 2);
            }
        }
        return fights.teaming(new UUID(0, 'V'), since * 1000L, now * 1000L, 15000, 2).size();
    }
    private static void teamFights() {
        check(teaming("AV100 AV101 AV102 VA103", 90, 105) == 0);
        check(teaming("AV100 AV101 BV102 BV103", 90, 105) == 2);
        check(teaming("AV100 AV101 BV102 BV103 CV103 CV104", 90, 105) == 3);
        check(teaming("AV100 AV101 BV102", 90, 105) == 0); // one stray hit
        check(teaming("AV100 AV101 BV102 BV103 VA103 VB104", 90, 105) == 2); // the victim fights back
        check(teaming("AV100 AV101 AB101 BV102 BV103 AV104 BV104", 90, 105) == 2); // attackers hit each other once
        check(teaming("AV100 AV101 AB101 BA102 BV102 BV103", 90, 105) == 0); // everybody for themselves
        check(teaming("AV100 AV101 BV102 BV103 DA104", 90, 105) == 0); // 2 against 2
        check(teaming("AV100 AV101 BV102 BV103 AD104", 90, 105) == 2); // a passer-by was hit once
        check(teaming("AV100 AV101 BV102 BV103 AD103 BD104", 90, 105) == 0); // the friend was only hit
        check(teaming("AV100 AV101 BV102 BV103 CV103 CD104 DC104", 90, 105) == 0); // 3 against 2
        check(teaming("AD90 AD91 DB91 +D092 AV100 AV101 BV102 BV103".replace("+D092", "+D92"), 90, 105) == 2); // D died before V was attacked
        check(teaming("AV100 AV101 BV102 BV103 DA103 +D104 AV110 AV118 BV124 BV130 AV131 AV138 BV139 AV146 BV147 AV150 BV151", 140, 152) == 0); // last one standing
        check(teaming("AV100 AV101 +V102 BV103 BV104", 102, 105) == 0); // different lives
        check(teaming("AV50 AV51 BV102 BV103", 90, 105) == 0);
        TeamFights blocked = new TeamFights();
        UUID a = new UUID(0, 1), b = new UUID(0, 2), v = new UUID(0, 3), d = new UUID(0, 4);
        blocked.hit(a, v, 9, 1000000, 15000, 36000);
        blocked.hit(b, v, 0, 1000000, 15000, 36000);
        blocked.hit(b, v, 0, 1001000, 15000, 36000);
        check(blocked.teaming(v, 990000, 1001000, 15000, 2).isEmpty()); // a shield took B's hits
        blocked.hit(b, v, 9, 1002000, 15000, 36000);
        check(blocked.teaming(v, 990000, 1002000, 15000, 2).size() == 2); // one heavy hit each
        blocked.hit(d, b, 0, 1003000, 15000, 36000);
        check(blocked.teaming(v, 990000, 1003000, 15000, 2).isEmpty()); // hits on a shield still show the sides
    }
    private static void noArmor() {
        check(!NoArmorProtection.expired(0, 60, 1_000_000) && !NoArmorProtection.expired(1000, 60, 61000));
        check(NoArmorProtection.expired(1000, 60, 61001) && !NoArmorProtection.expired(1000, 0, 61001));
        check(NoArmorProtection.armor("TURTLE_HELMET") && NoArmorProtection.armor("LEATHER_BOOTS"));
        check(!NoArmorProtection.armor("ELYTRA") && !NoArmorProtection.armor("CARVED_PUMPKIN") && !NoArmorProtection.armor("AIR"));
    }

    private static void deathPenalty() {
        var profile = new PlayerDataStore.Profile(new UUID(0, 1));
        check(!DeathPenalty.died(profile, 2, true, true) && DeathPenalty.died(profile, 2, true, false));
        check(profile.deathsWithoutKill == 0 && !DeathPenalty.died(profile, 2, false, false) && profile.deathsWithoutKill == 0);
        var config = new org.bukkit.configuration.file.YamlConfiguration();
        config.set(DeathPenalty.DEATHS_PATH, 2);
        config.set(DeathPenalty.NATURAL_PATH, true);
        check(DeathPenalty.migrate(config) && config.getInt(DeathPenalty.DEATHS_PATH) == 3 && !config.getBoolean(DeathPenalty.NATURAL_PATH));
        config.set(DeathPenalty.DEATHS_PATH, 2);
        check(!DeathPenalty.migrate(config) && config.getInt(DeathPenalty.DEATHS_PATH) == 2);
        check(!DeathPenalty.died(profile, 0, true, true) && DeathPenalty.died(profile, 1, true, true));
        var perks = SeasonProgress.OPTIONS.values().stream().filter(o -> o.kind().equals("P")).map(SeasonProgress.Option::id).toList();
        var lostSlots = new HashSet<Integer>();
        for (int seed = 0; seed < 500; seed++) {
            var random = new Random(seed);
            var state = new SeasonProgress.State();
            state.majors.putAll(Map.of(0, "tnt_user", 3, "airburst", 6, "harpoon", 9, "undying", 12, "laceration", 15, "__exhausted__"));
            state.kinds.putAll(Map.of(0, "V", 3, "T", 6, "T", 9, "V", 12, "T"));
            for (int i = 1; i <= 15; i++) state.perks.put(i, perks.get(i % 4));
            state.reforge.addAll(List.of(0));
            state.reforgeKind = "?";
            // 15 perks and 5 majors. A used-up major slot is not an upgrade.
            check(DeathPenalty.owned(state) == 20);
            var loss = DeathPenalty.lose(state, 7, random);
            check(DeathPenalty.owned(state) == 10 && state.majors.get(15).equals("__exhausted__"));
            check(loss.open() == state.pending(7));
            // No upgrade is kept without the one it needs, and lost majors get a new category.
            var kept = new HashSet<>(state.owned());
            check(state.active(15).equals(kept) && state.kinds.keySet().equals(new HashSet<>(state.majors.keySet().stream().filter(s -> s != 15).toList())));
            // An unfinished reroll of a lost slot is dropped with it.
            check(state.reforge.contains(0) == state.majors.containsKey(0) && state.reforge.isEmpty() == state.reforgeKind.isEmpty());
            state.reforge.clear();
            state.reforgeKind = "";
            state.majors.remove(15);
            for (int slot = 0; slot <= 15; slot++) {
                if (slot > 0 && !state.perks.containsKey(slot)) {
                    lostSlots.add(slot);
                    var roll = state.roll("p" + slot, "P", 15, slot, random);
                    check(roll.size() == 3 && state.choose("p" + slot, "P", 15, slot, roll.get(0)));
                }

                if (slot % 3 == 0 && !state.majors.containsKey(slot)) {
                    lostSlots.add(100 + slot);
                    String kind = slot == 0 ? "V" : "I";
                    state.kinds.put(slot, kind);
                    var roll = state.roll("m" + slot, kind, 15, slot, random);
                    check(roll.size() == 3 && state.choose("m" + slot, kind, 15, slot, roll.get(0)));
                }
            }

            check(state.complete(15) && state.pending(15) == 0);
        }

        check(lostSlots.size() == 21);
        var one = new SeasonProgress.State();
        one.majors.put(0, "tnt_user");
        check(DeathPenalty.lose(one, 0, new Random(1)).upgrades().isEmpty() && one.majors.size() == 1);
        // A reroll that waits for a higher Spree does not block the empty slots below it.
        one.reforge.add(9);
        one.reforgeKind = "P";
        check(!Season25.reforgeCanWait(one, 0) && Season25.reforgeCanWait(one, 1) && !Season25.reforgeCanWait(one, 9));
    }

    private static void recentDeath() {
        var victim = new PlayerDataStore.Profile(new UUID(0, 1));
        long start = 1_000_000_000L;
        long minute = 60000L;
        check(!RecentDeath.active(victim, 15, start));
        victim.lastDeath = start;
        victim.givesNoSpree = true;
        victim.deathsWithoutKill = 1;
        check(RecentDeath.active(victim, 15, start + 15 * minute - 1));
        check(!RecentDeath.active(victim, 15, start + 15 * minute) && !RecentDeath.active(victim, 0, start));
        try {
            var file = java.nio.file.Files.createTempFile("spree-profiles", ".properties").toFile();
            CleanProfiles.save(file, Map.of(victim.id, victim), reason -> { throw new AssertionError(reason); });
            var loaded = new HashMap<UUID, PlayerDataStore.Profile>();
            CleanProfiles.load(file, loaded);
            check(file.delete() && loaded.get(victim.id).lastDeath == start && loaded.get(victim.id).givesNoSpree && loaded.get(victim.id).deathsWithoutKill == 1);
        } catch (java.io.IOException error) {
            throw new AssertionError(error);
        }
    }

    private static void containerHistory() {
        var visit = new ContainerHistory.Visit(7L, ContainerHistory.Kind.VISIT, UUID.nameUUIDFromBytes(new byte[1]), "Bravo", List.of(new ContainerHistory.Spot("world", -5L), new ContainerHistory.Spot("world", 9L)), 123L);
        visit.items.put(new ContainerHistory.Thing(org.bukkit.Material.DIAMOND, "Dia\"mond\n"), -32);
        String line = ContainerHistory.write(visit);
        var read = ContainerHistory.read(line);
        check(!line.contains("\n") && ContainerHistory.write(read).equals(line) && read.items.equals(visit.items) && read.spots.equals(visit.spots));
        check(ContainerHistory.ago(59_999L).equals("just now") && ContainerHistory.ago(60_000L).equals("1 minute ago"));
        check(ContainerHistory.ago(7_200_000L).equals("2 hours ago") && ContainerHistory.ago(86_400_000L).equals("1 day ago"));
    }

    private static void help() {
        var config = new org.bukkit.configuration.file.YamlConfiguration();
        try (var in = new java.io.InputStreamReader(CoreChecks.class.getResourceAsStream("/help.yml"), java.nio.charset.StandardCharsets.UTF_8)) {
            config.load(in);
        } catch (Exception error) {
            throw new AssertionError(error);
        }
        var pages = SpreeHelp.parse(config);
        check(pages.size() == 10 && config.getInt("version") == SpreeHelp.VERSION);
        try {
            String now = resource("/help.yml");
            for (int version = 1; version < SpreeHelp.VERSION; version++) {
                String old = resource("/help-versions/" + version + ".yml");
                check(SpreeHelp.merge(old, old, now).equals(now));
                var edited = new org.bukkit.configuration.file.YamlConfiguration();
                edited.loadFromString(SpreeHelp.merge(old.replace("Send a private message", "Mine"), old, now));
                var merged = SpreeHelp.parse(edited);
                check(merged.size() == 10 && merged.get(1).sections().get(0).commands().get(0).text().equals("Mine"));
                for (int i = 0; i < 10; i++) check(i == 1 || merged.get(i).equals(pages.get(i)));
            }
        } catch (Exception error) {
            throw new AssertionError(error);
        }
        for (var page : pages) {
            int lines = 2 + page.sections().size();
            for (int i = 1; i < page.sections().size(); i++) if (!page.sections().get(i).text().isEmpty()) lines--;
            for (var section : page.sections()) {
                lines += 1 + section.commands().size() + section.lines().size() + section.text().size() + (section.button() == null ? 0 : 1) + (section.note().isEmpty() ? 0 : 1);
                for (var line : section.lines()) check(width(SpreeHelp.info(line)) <= 320);
                for (var line : section.text()) check(width(SpreeHelp.story(line)) <= 320);
                for (var entry : section.commands()) check(entry.command().startsWith("/") && !entry.text().isBlank() && !entry.typed().contains("<"));
            }
            // An open chat shows 20 lines.
            check(lines <= 20);
        }
        for (String kind : List.of("P", "M")) {
            var slots = new HashSet<Integer>();
            for (int i = 0; i < UpgradeGuide.options(kind).size(); i++) slots.add(i / 35 * 54 + UpgradeGuide.slot(i % 35));
            check(slots.size() == UpgradeGuide.options(kind).size() && slots.stream().allMatch(slot -> slot % 54 < 45));
        }
        check(new SpreeHelp.Entry("/spree withdraw <amount>", "", "").typed().equals("/spree withdraw "));
    }

    private static void itemText() {
        // Every legendary unlocks at 5, 10 and 15 Spree.
        for (var id : dev.howluma.spreecore.expansion.UnifiedLegendaryLore.ids()) {
            var story = SpreeLore.legendary(id);
            check(story.stream().allMatch(line -> line.replaceAll("§.", "").length() <= 44));
            check(!story.isEmpty() && dev.howluma.spreecore.expansion.UnifiedLegendaryLore.render(id, 0, false, null).subList(0, story.size()).equals(story));
            int[] unlocks = {5, 10, 15};
            // The menu shows the same ability lines as the item, and no blank ones.
            check(dev.howluma.spreecore.expansion.UnifiedLegendaryLore.menuPreview(id, 15, null, null).stream().noneMatch(line -> line.replaceAll("§.", "").isBlank()));
            for (int level = 0; level <= 15; level++) {
                String lore = String.join("\n", dev.howluma.spreecore.expansion.UnifiedLegendaryLore.render(id, level, false, null));
                for (int unlock : unlocks) check(lore.contains("Unlock at Spree " + unlock) == (level < unlock));
            }
        }
        for (var lines : List.of(SpreeItemText.SPREE, SpreeItemText.crafted(false), SpreeItemText.crafted(true), SpreeItemText.SIGIL))
            check(lines.stream().allMatch(line -> Text.c(line).replaceAll("§.", "").length() <= 42));
    }

    /** Balance settings that no description shows, because they are fine tuning a player cannot use. */
    private static final Set<String> HIDDEN_SETTINGS = Set.of(
        "phoenix.level", "repulse.strength", "grapple.speed", "grapple.base", "grapple.acceleration", "grapple.vertical", "grapple.lift",
        "flame_rod.tolerance", "ricochet.ground_restitution", "ricochet.ground_momentum", "ricochet.ground_retention", "ricochet.ground_cap",
        "webbreaker.launch", "shield_bash.speed", "shield_bash.width", "gust_chain.strength", "gust_chain.max_speed"
    );

    /** Every description shows the live value of every setting of its ability. */
    private static void descriptions() throws Exception {
        var before = SeasonProgress.settings;
        var folder = java.nio.file.Files.createTempDirectory("spreecore-checks");
        SeasonProgress.settings = folder.resolve("settings.properties");
        try {
            for (var option : SeasonProgress.OPTIONS.values()) {
                String text = option.text();
                if (!text.matches("[^{}\\[\\]|#]+") || text.endsWith(".")) throw new AssertionError(option.id() + ": " + text);
                check(!option.kind().equals("P") || text.matches(".* per copy, up to \\d+ copies"));
                for (var field : SeasonTalentBalance.fields(option.id())) {
                    check(SeasonTalentBalance.write(field.id(), field.min()));
                    String low = option.text();
                    check(SeasonTalentBalance.write(field.id(), field.max()));
                    if (low.equals(option.text()) != HIDDEN_SETTINGS.contains(field.id())) throw new AssertionError("Not in the description: " + field.id());
                    check(option.text().equals(option.text().trim()));
                    check(SeasonTalentBalance.write(field.id(), field.def()));
                }
                check(option.text().equals(text));
            }
            check(SeasonProgress.OPTIONS.get("reflex").text().equals("Your shield blocks immediately when you raise it"));
            for (var option : SeasonProgress.OPTIONS.values()) {
                int wait = SeasonUI.defaultCooldown(option);
                check((wait > 0) == (option.kind().equals("T") && !option.id().equals("aftershock")));
                if (wait == 0) continue;
                check(option.text().endsWith("; " + wait + "s cooldown"));
                SeasonProgress.COOLDOWNS.put(option.id(), wait + 7);
                check(option.text().endsWith("; " + (wait + 7) + "s cooldown") && SeasonUI.defaultCooldown(option) == wait);
                check(SeasonUI.effectLines(option).getLast().equals("§7Cooldown: §f" + (wait + 7) + "s"));
                SeasonProgress.COOLDOWNS.remove(option.id());
            }
            check(SeasonUI.effectLines(SeasonProgress.OPTIONS.get("forbidden_fruit")).getLast().equals("§7Cooldown: §f30s"));
            check(SeasonProgress.OPTIONS.get("interruption").text().contains("give 75% less hunger, saturation, absorption and regeneration time for 4s"));
            check(SeasonTalentBalance.write("interruption.hunger", 50.0));
            check(SeasonProgress.OPTIONS.get("interruption").text().contains("give 50% less hunger, 75% less saturation, 75% less absorption and 75% less regeneration time for 4s"));
            SeasonTalentBalance.forget("interruption.hunger");
            check(SeasonTalentBalance.value("interruption.hunger") == 75.0);
            // Whole seconds only, because the game rounds these.
            check(SeasonTalentBalance.write("mace_wielder.cooldown", 45.4) && SeasonTalentBalance.value("mace_wielder.cooldown") == 45.0);
            SeasonTalentBalance.forget("mace_wielder.cooldown");
            for (var id : List.of("concussive_blow", "breakthrough")) check(SeasonUI.effectLines(SeasonProgress.OPTIONS.get(id)).contains("§8No legendaries"));
            check(SeasonUI.effectLines(SeasonProgress.OPTIONS.get("riposte")).getLast().equals("§7Cooldown: §f12s"));
            // Only abilities that count melee hits get the line about which weapons count.
            String melee = "§8No mace, spear, trident, legendary";
            for (var id : List.of("power", "leech", "precision", "piercing", "executioner", "riposte", "bloodlust")) check(SeasonUI.effectLines(SeasonProgress.OPTIONS.get(id)).contains(melee));
            for (var id : List.of("attrition", "flowstate", "onslaught", "aftershock", "breakthrough")) check(!SeasonUI.effectLines(SeasonProgress.OPTIONS.get(id)).contains(melee));
        } finally {
            SeasonProgress.settings = before;
            try (var files = java.nio.file.Files.walk(folder)) {
                files.sorted(Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
            }
        }
    }

    public static void main(String[] args) throws Exception {
        check(SeasonProgress.LABELS.size() == 120 && SeasonProgress.OPTIONS.size() == 120 - Season105.REMOVED.size());
        for (int level = -2; level <= 20; level++) {
            int clamped = Math.min(15, Math.max(0, level));
            check(SpreeMath.benefitLevel(level) == clamped);
            check(SpreeMath.killGain(level) == 1);
            check(SpreeMath.deathStreak(level) == clamped / 2);
            check(SpreeMath.naturalDeathStreak(level) == clamped / 2);
            check(SpreeMath.applyKill(level, 1, 15) == Math.min(15, Math.max(level, 0) + 1));
            if (level >= 0 && level <= 15) check(Season3.craftNext(level, 0) == Math.min(level + 1, 15));
        }
        for (String kind : List.of("I","P","T","V")) {
            var state = new SeasonProgress.State();
            var choices = state.roll("test", kind, 6, 3, new Random(1701));
            check(choices.size() == 3 && new HashSet<>(choices).size() == 3);
            check(state.roll("test", kind, 6, 3, new Random(8)).equals(choices));
            check(choices.stream().allMatch(id -> SeasonProgress.OPTIONS.get(id).kind().equals(kind)));
            System.out.println(kind + " " + choices);
        }
        check(SpreeAchievements.fivePairs(List.of("a/1", "a/2", "b/1", "c/3", "d/4", "e/5")));
        check(!SpreeAchievements.fivePairs(List.of("a/1", "a/2", "a/3", "d/4", "e/5")));
        check(!SpreeAchievements.fivePairs(List.of("a/1", "b/2", "c/3", "d/4", "e/4")));
        check(SeasonSettings.adjust(5L, 5L, 1).equals(6L));
        check(SeasonSettings.adjust(5, 5, -1).equals(4));
        check(SeasonSettings.adjust(0.5, 0.5, 1).equals(0.55));
        check(CartDebufferIntegration.usesExposure(null) && CartDebufferIntegration.usesExposure("exposure") && !CartDebufferIntegration.usesExposure("blocks"));
        check(CartBalance1867.falloffFactor(Double.NaN, 1, 8, null) == 0);
        for (String curve : new String[]{null, "linear", "quadratic", "exponential"}) {
            double last = 1;
            for (int i=0; i<=36; i++) {
                double d=i*0.25;
                double factor=CartBalance1867.falloffFactor(d, 1, 8, curve);
                check(factor >= 0 && factor <= last);
                check(d <= 1 ? factor == 1 : d < 8 || factor == 0);
                last = factor;
                System.out.println(curve + " " + d + " " + factor + " " + ExplosionMath.applyFalloffCurve(15, d, 8, curve));
            }
        }
        maceCooldown();
        talentStatus();
        goldenAppleWeakness();
        spearArmorWear();
        catalog();
        rotation();
        replacements();
        oneCategory();
        shieldBash();
        removedUpgrades();
        descriptions();
        airSteering();
        replacedUpgrades();
        balance377();
        onslaught();
        flameRod();
        upgradeSwaps();
        seasonLaunch();
        enchantRolls();
        itemText();
        help();
        containerHistory();
        saving();
        recentDeath();
        noArmor();
        deathPenalty();
        teamFights();
        System.out.println("SpreeCore checks passed: " + checked);
    }
}
