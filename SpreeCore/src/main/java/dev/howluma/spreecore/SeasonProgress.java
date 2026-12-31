package dev.howluma.spreecore;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

public final class SeasonProgress {
    public static final Map<String, SeasonProgress.Option> OPTIONS = new LinkedHashMap<>();
    /** Every id in the order of the catalog. The resource pack numbers its labels this way, so removed upgrades (kind -) stay here. */
    static final List<String> LABELS = new ArrayList<>();
    public static final Set<String> DISABLED;
    public static final Map<String, Integer> WEIGHTS;
    public static final Map<String, Integer> COOLDOWNS;
    static Path settings;
    public static final String EXHAUSTED = "__exhausted__";

    static boolean enabled(SeasonProgress.Option var0) {
        return var0 != null && var0.ready && !DISABLED.contains(var0.id);
    }

    static void loadSettings(Path var0) throws IOException {
        settings = var0;
        DISABLED.clear();
        WEIGHTS.clear();
        COOLDOWNS.clear();
        if (!Files.exists(var0)) {
            Season11Fix.migrateSettings();
            Season61.migrateSettings();
            Season77.migrateSettings();
            Season105.migrateSettings();
        } else {
            Properties var1 = new Properties();

            try (InputStream var2 = Files.newInputStream(var0)) {
                var1.load(var2);
            }

            for (String var3 : var1.stringPropertyNames()) {
                String var4 = var1.getProperty(var3);
                if (var3.startsWith("disable.") && Boolean.parseBoolean(var4)) {
                    DISABLED.add(var3.substring(8));
                } else if (var3.startsWith("weight.")) {
                    WEIGHTS.put(var3.substring(7), Math.max(1, Math.min(100, Integer.parseInt(var4))));
                } else if (var3.startsWith("cooldown.")) {
                    COOLDOWNS.put(var3.substring(9), Math.max(1, Math.min(3600, Integer.parseInt(var4))));
                }
            }

            Season11Fix.migrateSettings();
            Season61.migrateSettings();
            Season77.migrateSettings();
            Season105.migrateSettings();
        }
    }

    static void persistSettings() {
        if (settings != null) {
            Properties var0 = new Properties();
            DISABLED.forEach(var1x -> var0.setProperty("disable." + var1x, "true"));
            WEIGHTS.forEach((var1x, var2x) -> var0.setProperty("weight." + var1x, var2x.toString()));
            COOLDOWNS.forEach((var1x, var2x) -> var0.setProperty("cooldown." + var1x, var2x.toString()));

            try {
                Files.createDirectories(settings.getParent());
                Path var1 = Files.createTempFile(settings.getParent(), "upgrades-", ".tmp");

                try (OutputStream var2 = Files.newOutputStream(var1)) {
                    var0.store(var2, "Season 3 upgrade configuration");
                }

                try {
                    Files.move(var1, settings, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException var6) {
                    Files.move(var1, settings, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException var8) {
                throw new IllegalStateException("Cannot save upgrade settings", var8);
            }
        }
    }

    public static int level(int var0) {
        return Math.max(0, Math.min(15, var0));
    }

    static {
        try (InputStream var0 = SeasonProgress.class.getResourceAsStream("/season3/catalog.tsv")) {
            if (var0 == null) {
                throw new IOException("catalog missing");
            }

            String var2;
            try (BufferedReader var1 = new BufferedReader(new InputStreamReader(var0, StandardCharsets.UTF_8))) {
                while ((var2 = var1.readLine()) != null) {
                    String[] var3 = var2.split("\t", -1);
                    if (var3.length != 7 || LABELS.contains(var3[1])) {
                        throw new IOException(var2);
                    }

                    LABELS.add(var3[1]);
                    if (var3[0].equals("-")) {
                        continue;
                    }

                    OPTIONS.put(
                        var3[1],
                        new SeasonProgress.Option(var3[0], var3[1], var3[2], var3[3], var3[4], var3[5], var3[6].equals("1"))
                    );
                }
            }
        } catch (IOException var8) {
            throw new ExceptionInInitializerError(var8);
        }

        DISABLED = new HashSet<>();
        WEIGHTS = new HashMap<>();
        COOLDOWNS = new HashMap<>();
    }

    public record Option(String kind, String id, String name, String material, String text, String prerequisite, boolean ready) {
        public String text() {
            return SeasonTalentBalance.description(this.id, this.text);
        }
    }

    public static final class State {
        public int rebirth;
        public double reserve;
        public final TreeMap<Integer, String> perks = new TreeMap<>();
        public final TreeMap<Integer, String> majors = new TreeMap<>();
        public final TreeMap<Integer, String> kinds = new TreeMap<>();
        /** Infusions and Talents that left the cycle. Their slot holds a replacement, or is open, until they are back. */
        public final TreeMap<Integer, String> parked = new TreeMap<>();
        public final LinkedHashSet<String> inherited = new LinkedHashSet<>();
        public final TreeMap<String, List<String>> offers = new TreeMap<>();
        public final TreeMap<String, Long> cooldowns = new TreeMap<>();
        public final TreeSet<Integer> reforge = new TreeSet<>();
        public String reforgeKind = "";
        public int resetPending = -1;

        public int stacks(int var1, String var2) {
            int copies = 0;

            for (Entry<Integer, String> perk : this.perks.entrySet()) {
                if (perk.getKey() <= var1 && var2.equals(perk.getValue())) {
                    copies++;
                }
            }

            return copies == 0 || !SeasonProgress.enabled(SeasonProgress.OPTIONS.get(var2))
                ? 0
                : Math.min(copies, AbilityBalance.maxCopies(var2));
        }

        /** Whether the upgrade is saved at any Spree. False means that active(...) cannot contain it. */
        boolean saved(String upgrade) {
            return this.majors.containsValue(upgrade) || this.inherited.contains(upgrade);
        }

        /** The upgrades that work now. Those resting in the rotation keep their slots and work again later. */
        public Set<String> active(int var1) {
            LinkedHashSet var2 = new LinkedHashSet<>(this.inherited);
            this.majors.forEach((var2x, var3x) -> {
                if (var2x <= var1) {
                    var2.add(var3x);
                }
            });

            boolean var3;
            do {
                var3 = var2.removeIf(
                    var1x -> {
                        SeasonProgress.Option var2x = SeasonProgress.OPTIONS.get(var1x);
                        return !SeasonProgress.enabled(var2x)
                            || !UpgradePool.offered((String)var1x)
                            || !var2x.prerequisite.isEmpty() && !var2.contains(var2x.prerequisite);
                    }
                );
            } while (var3);

            return var2;
        }

        public Set<String> owned() {
            LinkedHashSet var1 = new LinkedHashSet<>(this.inherited);
            var1.addAll(this.majors.values());
            var1.addAll(this.parked.values());
            var1.remove("__exhausted__");
            return var1;
        }

        public boolean complete(int var1) {
            for (int var2 = 0; var2 <= var1; var2++) {
                if (!Season25.perkClaimed(this.perks, var2)
                    || Season24.majorRemainder(var2, 3) == 0 && !this.majors.containsKey(var2)) {
                    return false;
                }
            }

            return true;
        }

        public int pending(int var1) {
            int var2 = 0;

            for (int var3 = 0; var3 <= var1; var3++) {
                if (!Season25.perkClaimed(this.perks, var3)) {
                    var2++;
                }

                if (Season24.majorRemainder(var3, 3) == 0 && !this.majors.containsKey(var3)) {
                    var2++;
                }
            }

            return var2;
        }

        /** Whether this slot can hold another copy. Copies saved above the current Spree count too. */
        private boolean roomFor(String perk, int slot) {
            return this.perks.entrySet().stream().filter(entry -> entry.getKey() != slot && perk.equals(entry.getValue())).count()
                < AbilityBalance.maxCopies(perk);
        }

        public List<String> eligible(String var1, int var2, int var3) {
            if (var3 == 0 && !var1.equals("V") && !PracticeBuilds.locked()) {
                return List.of();
            }

            Set var4 = this.owned();
            if (var3 > 0) {
                var4.remove(this.majors.get(var3));
            }

            Set var5 = this.active(Math.min(var2, var3));
            if (var3 > 0) {
                var5.remove(this.majors.get(var3));
            }

            String var6 = var1.equals("P") ? this.perks.get(var3) : this.majors.get(var3);
            return SeasonProgress.OPTIONS
                .values()
                .stream()
                .filter(
                    var4x -> SeasonProgress.enabled(var4x)
                        && var4x.kind.equals(var1)
                        && !var4x.id.equals(var6)
                        && UpgradePool.offered(var4x.id)
                        && (var1.equals("P") ? this.roomFor(var4x.id, var3) : !var4.contains(var4x.id))
                        && (var4x.prerequisite.isEmpty() || var5.contains(var4x.prerequisite))
                )
                .map(SeasonProgress.Option::id)
                .toList();
        }

        public List<String> roll(String var1, String var2, int var3, int var4, Random var5) {
            List<String> var6 = this.offers.get(var1);
            ArrayList var7 = new ArrayList<>(this.eligible(var2, var3, var4));
            if (var6 != null && var7.containsAll(var6)) {
                return var6;
            }

            ArrayList var8 = new ArrayList();
            if (var6 != null) {
                for (String var10 : var6) {
                    if (var7.contains(var10)) {
                        var8.add(var10);
                    }
                }
            }

            var7.removeAll(var8);

            while (var8.size() < 3 && !var7.isEmpty()) {
                int var12 = var7.stream().mapToInt(var0 -> SeasonProgress.WEIGHTS.getOrDefault(var0, 1)).sum();
                int var14 = var5.nextInt(var12);
                int var11 = 0;

                while (true) {
                    if (var11 < var7.size() - 1) {
                        var14 -= SeasonProgress.WEIGHTS.getOrDefault(var7.get(var11), 1);
                        if (var14 >= 0) {
                            var11++;
                            continue;
                        }
                    }

                    var8.add((String)var7.remove(var11));
                    break;
                }
            }

            List var13 = List.copyOf(var8);
            if (!var13.isEmpty()) {
                this.offers.put(var1, var13);
            }

            return var13;
        }

        public boolean choose(String var1, String var2, int var3, int var4, String var5) {
            SeasonProgress.Option var6 = SeasonProgress.OPTIONS.get(var5);
            if (SeasonProgress.enabled(var6)
                && var6.kind.equals(var2)
                && var4 >= Season25.minChoice(this, var1, var2)
                && var4 <= var3
                && this.offers.getOrDefault(var1, List.of()).contains(var5)
                && this.eligible(var2, var3, var4).contains(var5)) {
                if (var2.equals("P")) {
                    this.perks.put(var4, var5);
                } else {
                    if (var4 % 3 != 0) {
                        return false;
                    }

                    String var7 = this.majors.get(var4);
                    if (var7 != null && !this.removable(var7)) {
                        return false;
                    }

                    this.majors.put(var4, var5);
                    this.kinds.put(var4, var2);
                    if (var1.startsWith("rm")) {
                        // A Fate Sigil is a new choice for good.
                        this.parked.remove(var4);
                    }
                }

                this.offers.remove(var1);
                return true;
            } else {
                return false;
            }
        }

        public boolean exhausted(int var1, int var2) {
            return List.of("I", "T", "V").stream().allMatch(var3 -> this.eligible(var3, var1, var2).isEmpty());
        }

        public boolean skipExhausted(int var1, int var2) {
            if (var2 >= 0 && var2 % 3 == 0 && var2 <= var1 && !this.majors.containsKey(var2) && this.exhausted(var1, var2)) {
                this.majors.put(var2, "__exhausted__");
                this.kinds.remove(var2);
                return true;
            } else {
                return false;
            }
        }

        public boolean removable(String var1) {
            return this.owned()
                .stream()
                .noneMatch(
                    var1x -> !var1x.equals(var1)
                        && SeasonProgress.OPTIONS.get(var1x) != null
                        && SeasonProgress.OPTIONS.get(var1x).prerequisite.equals(var1)
                );
        }

        public boolean rebirth(int var1, Collection<String> var2) {
            return false;
        }

        public void write(Properties var1, String var2) {
            var1.setProperty(var2 + "rebirth", this.rebirth + "");
            var1.setProperty(var2 + "reserve", this.reserve + "");
            var1.setProperty(var2 + "inherited", String.join(",", this.inherited));
            this.perks.forEach((var2x, var3) -> var1.setProperty(var2 + "p." + var2x, var3));
            this.majors.forEach((var2x, var3) -> var1.setProperty(var2 + "m." + var2x, var3));
            this.kinds.forEach((var2x, var3) -> var1.setProperty(var2 + "k." + var2x, var3));
            this.parked.forEach((var2x, var3) -> var1.setProperty(var2 + "x." + var2x, var3));
            this.offers.forEach((var2x, var3) -> var1.setProperty(var2 + "o." + var2x, String.join(",", var3)));
            this.cooldowns.forEach((var2x, var3) -> var1.setProperty(var2 + "c." + var2x, var3 + ""));
            var1.setProperty(
                var2 + "reforge",
                this.reforge.stream().map(String::valueOf).reduce((var0, var1x) -> var0 + "," + var1x).orElse("")
            );
            var1.setProperty(var2 + "reforgeKind", this.reforgeKind);
            var1.setProperty(var2 + "resetPending", this.resetPending + "");
            var1.remove(var2.concat("rebirth"));
            var1.remove(var2.concat("inherited"));
        }

        public static SeasonProgress.State read(Properties var0, String var1) {
            SeasonProgress.State var2 = new SeasonProgress.State();

            for (String var4 : var0.stringPropertyNames()) {
                if (var4.startsWith(var1)) {
                    String var5 = var4.substring(var1.length());
                    String var6 = var0.getProperty(var4);
                    if (var5.equals("rebirth")) {
                        var2.rebirth = Integer.parseInt(var6);
                    } else if (var5.equals("reserve")) {
                        var2.reserve = Math.max(0.0, Math.min(10.0, Double.parseDouble(var6)));
                    } else if (var5.equals("inherited")) {
                        if (!var6.isEmpty()) {
                            var2.inherited.addAll(Arrays.asList(var6.split(",")));
                        }
                    } else if (var5.startsWith("p.")) {
                        var2.perks.put(Integer.parseInt(var5.substring(2)), var6);
                    } else if (var5.startsWith("m.")) {
                        var2.majors.put(Integer.parseInt(var5.substring(2)), var6);
                    } else if (var5.startsWith("k.")) {
                        var2.kinds.put(Integer.parseInt(var5.substring(2)), var6);
                    } else if (var5.startsWith("x.")) {
                        var2.parked.put(Integer.parseInt(var5.substring(2)), var6);
                    } else if (var5.startsWith("o.")) {
                        var2.offers.put(var5.substring(2), var6.isEmpty() ? List.of() : List.of(var6.split(",")));
                    } else if (var5.startsWith("c.")) {
                        var2.cooldowns.put(var5.substring(2), Long.parseLong(var6));
                    } else if (var5.equals("reforge")) {
                        if (!var6.isEmpty()) {
                            for (String var10 : var6.split(",")) {
                                var2.reforge.add(Integer.parseInt(var10));
                            }
                        }
                    } else if (var5.equals("reforgeKind")) {
                        var2.reforgeKind = var6;
                    } else if (var5.equals("resetPending")) {
                        var2.resetPending = Integer.parseInt(var6);
                    }
                }
            }

            return Season105.migrate(Season77.migrate(Season61.migrate(Season25.migrate(Season11Fix.migrate(var2)))));
        }
    }

    public static final class Store {
        public final Map<UUID, SeasonProgress.State> states = new HashMap<>();
        private final Path file;

        public Store(Path var1) throws IOException {
            this.file = var1;
            if (Files.exists(this.file)) {
                Properties var2 = new Properties();

                try (InputStream var3 = Files.newInputStream(this.file)) {
                    var2.load(var3);
                }

                HashMap<UUID, Properties> var10 = new HashMap<>();

                for (String var5 : var2.stringPropertyNames()) {
                    int var6 = var5.indexOf(46);
                    if (var6 > 0) {
                        UUID var7 = UUID.fromString(var5.substring(0, var6));
                        var10.computeIfAbsent(var7, var0 -> new Properties())
                            .setProperty(var5.substring(var6 + 1), var2.getProperty(var5));
                    }
                }

                var10.forEach((var1x, var2x) -> this.states.put(var1x, SeasonProgress.State.read(var2x, "")));
            }
        }

        public SeasonProgress.State state(UUID var1) {
            return this.states.computeIfAbsent(var1, var0 -> new SeasonProgress.State());
        }

        /** Takes a copy of every player's upgrades now and writes it in the background. */
        public void save(SaveQueue.Failure failure) {
            Properties copy = new Properties();
            this.states.forEach((id, state) -> state.write(copy, id + "."));
            SaveQueue.write(this.file, out -> copy.store(out, "SpreeCore 3 progression"), failure);
        }
    }
}
