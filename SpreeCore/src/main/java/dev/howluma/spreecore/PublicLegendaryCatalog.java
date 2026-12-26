package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.UnifiedLegendaryLore;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Logger;
import org.bukkit.entity.Player;

public final class PublicLegendaryCatalog {
    static final String ROOT = "dev.howluma.spreecore.";
    static final String PUBLIC = "legendary-public";
    static final String ADMIN = "legendary-admin";
    static final String PATH = "legendary.hidden-weapons";
    static final List<String> DEFAULT_HIDDEN = List.of(
        "aquafier", "darkheart", "hailstorm", "bloodsbane", "deadpoint", "faultline", "parallax", "crescendo", "flicker"
    );
    private static final Map<String, Method> METHODS = new HashMap<>();
    private static final Map<String, Field> FIELDS = new HashMap<>();
    private static final Map<UUID, PublicLegendaryCatalog.Holding> holdings = new HashMap<>();
    private static Set<UUID> online = Set.of();
    private static Object ownerPlugin;
    private static boolean dirty = false;
    private static long nextScan = 0L;
    private static long lastWarning = 0L;

    private PublicLegendaryCatalog() {
    }

    static Class<?> cls(String var0) throws ClassNotFoundException {
        return Class.forName(var0);
    }

    static Class<?> boxed(Class<?> var0) {
        if (var0 == int.class) {
            return Integer.class;
        } else if (var0 == boolean.class) {
            return Boolean.class;
        } else if (var0 == long.class) {
            return Long.class;
        } else if (var0 == double.class) {
            return Double.class;
        } else if (var0 == float.class) {
            return Float.class;
        } else if (var0 == byte.class) {
            return Byte.class;
        } else if (var0 == short.class) {
            return Short.class;
        } else {
            return var0 == char.class ? Character.class : var0;
        }
    }

    static boolean matches(Method var0, String var1, Object[] var2, boolean var3) {
        if (var0.getName().equals(var1)
            && var0.getParameterCount() == var2.length
            && Modifier.isStatic(var0.getModifiers()) == var3) {
            Class[] var4 = var0.getParameterTypes();

            for (int var5 = 0; var5 < var4.length; var5++) {
                if (var2[var5] == null ? var4[var5].isPrimitive() : !boxed(var4[var5]).isInstance(var2[var5])) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    static Object invoke(Object var0, Class<?> var1, String var2, Object... var3) throws Exception {
        StringBuilder var4 = new StringBuilder(var1.getName()).append('#').append(var2).append(var0 == null ? "!" : ".");

        for (Object var8 : var3) {
            var4.append(':').append(var8 == null ? "null" : var8.getClass().getName());
        }

        Method var11 = METHODS.get(var4.toString());
        if (var11 == null) {
            for (Class var12 = var1; var12 != null && var11 == null; var12 = var12.getSuperclass()) {
                for (Method var10 : var12.getDeclaredMethods()) {
                    if (matches(var10, var2, var3, var0 == null)) {
                        var11 = var10;
                        break;
                    }
                }
            }

            if (var11 == null) {
                for (Method var18 : var1.getMethods()) {
                    if (matches(var18, var2, var3, var0 == null)) {
                        var11 = var18;
                        break;
                    }
                }
            }

            if (var11 == null) {
                throw new NoSuchMethodException(var1.getName() + "." + var2);
            }

            var11.trySetAccessible();
            METHODS.put(var4.toString(), var11);
        }

        return var11.invoke(var0, var3);
    }

    static Object call(Object var0, String var1, Object... var2) throws Exception {
        return invoke(var0, var0.getClass(), var1, var2);
    }

    static Object api(Object var0, String var1, String var2, Object... var3) throws Exception {
        return invoke(var0, cls(var1), var2, var3);
    }

    static Object stat(String var0, String var1, Object... var2) throws Exception {
        return invoke(null, cls(var0), var1, var2);
    }

    static Object field(Object var0, String var1) throws Exception {
        String var2 = var0.getClass().getName() + "#" + var1;
        Field var3 = FIELDS.get(var2);
        if (var3 == null) {
            for (Class var4 = var0.getClass(); var4 != null; var4 = var4.getSuperclass()) {
                try {
                    var3 = var4.getDeclaredField(var1);
                    break;
                } catch (NoSuchFieldException var6) {
                }
            }

            if (var3 == null) {
                throw new NoSuchFieldException(var1);
            }

            var3.trySetAccessible();
            FIELDS.put(var2, var3);
        }

        return var3.get(var0);
    }

    static Object[] types() throws Exception {
        return (Object[])stat("dev.howluma.spreecore.LegendaryType", "values");
    }

    static String id(Object var0) throws Exception {
        return (String)field(var0, "id");
    }

    static String display(Object var0) throws Exception {
        return (String)field(var0, "display");
    }

    static Object type(String var0) throws Exception {
        return stat("dev.howluma.spreecore.LegendaryType", "byId", var0);
    }

    static boolean perm(Object var0, String var1) throws Exception {
        return Boolean.TRUE.equals(api(var0, "org.bukkit.command.CommandSender", "hasPermission", var1));
    }

    static boolean player(Object var0) throws Exception {
        return cls("org.bukkit.entity.Player").isInstance(var0);
    }

    static String color(String var0) throws Exception {
        return (String)stat("dev.howluma.spreecore.Text", "c", var0);
    }

    static void send(Object var0, String var1) throws Exception {
        stat("dev.howluma.spreecore.Text", "send", var0, var1);
    }

    static void warn(Object var0, Exception var1) {
        long var2 = System.currentTimeMillis();
        if (var2 - lastWarning >= 15000L) {
            lastWarning = var2;

            try {
                ((Logger)call(var0, "getLogger")).warning("Legendary catalog: " + var1);
            } catch (Exception var5) {
            }
        }
    }

    static Object config(Object var0) throws Exception {
        return call(var0, "getConfig");
    }

    static Set<String> hidden(Object var0) throws Exception {
        Object var1 = config(var0);
        Object var2 = call(var1, "get", "legendary.hidden-weapons");
        LinkedHashSet var3 = new LinkedHashSet();
        if (var2 instanceof List) {
            for (Object var6 : (List)var2) {
                Object var7 = type(String.valueOf(var6));
                if (var7 != null) {
                    var3.add(id(var7));
                }
            }

            return var3;
        } else {
            return new LinkedHashSet<>(DEFAULT_HIDDEN);
        }
    }

    static boolean setHidden(Object var0, Object var1, boolean var2) throws Exception {
        Set var3 = hidden(var0);
        boolean var4 = var2 ? var3.add(id(var1)) : var3.remove(id(var1));
        call(config(var0), "set", "legendary.hidden-weapons", new ArrayList(var3));
        call(var0, "saveConfig");
        return var4;
    }

    static Collection<?> players() throws Exception {
        return (Collection<?>)stat("org.bukkit.Bukkit", "getOnlinePlayers");
    }

    static UUID uuid(Object var0) throws Exception {
        return (UUID)api(var0, "org.bukkit.entity.Player", "getUniqueId");
    }

    static String name(Object var0) throws Exception {
        return (String)api(var0, "org.bukkit.entity.Player", "getName");
    }

    static Object top(Object var0) throws Exception {
        return api(
            api(var0, "org.bukkit.entity.Player", "getOpenInventory"), "org.bukkit.inventory.InventoryView", "getTopInventory"
        );
    }

    static Object holder(Object var0) throws Exception {
        return api(var0, "org.bukkit.inventory.Inventory", "getHolder");
    }

    static String category(Object var0) throws Exception {
        return var0 != null && var0.getClass().getName().equals("dev.howluma.spreecore.MenuManager$Holder")
            ? (String)field(var0, "category")
            : null;
    }

    static File file(Object var0) throws Exception {
        return new File((File)call(var0, "getDataFolder"), "legendary-wielders.properties");
    }

    static void init(Object var0) throws Exception {
        if (ownerPlugin != var0) {
            holdings.clear();
            online = Set.of();
            dirty = false;
            nextScan = 0L;
            File var1 = file(var0);
            if (var1.isFile()) {
                Properties var2 = new Properties();

                try (FileInputStream var3 = new FileInputStream(var1)) {
                    var2.load(var3);
                }

                for (String var4 : var2.stringPropertyNames()) {
                    try {
                        UUID var5 = UUID.fromString(var4);
                        String[] var6 = var2.getProperty(var4).split("\\|", 2);
                        if (var6.length == 2) {
                            LinkedHashSet var7 = new LinkedHashSet<>(Arrays.asList(var6[1].split(",")));
                            var7.remove("");
                            if (!var7.isEmpty()) {
                                holdings.put(var5, new PublicLegendaryCatalog.Holding(var6[0], Set.copyOf(var7)));
                            }
                        }
                    } catch (IllegalArgumentException var9) {
                    }
                }
            }

            ownerPlugin = var0;
        }
    }

    static void save(Object var0) throws Exception {
        if (dirty) {
            File var1 = file(var0);
            Files.createDirectories(var1.toPath().getParent());
            Properties var2 = new Properties();

            for (Entry var4 : holdings.entrySet()) {
                var2.setProperty(
                    ((UUID)var4.getKey()).toString(),
                    ((PublicLegendaryCatalog.Holding)var4.getValue()).name()
                        + "|"
                        + String.join(",", new TreeSet<>(((PublicLegendaryCatalog.Holding)var4.getValue()).ids()))
                );
            }

            Path var16 = Files.createTempFile(var1.toPath().getParent(), "legendary-wielders-", ".tmp");

            try {
                try (OutputStream var17 = Files.newOutputStream(var16)) {
                    var2.store(var17, "Last observed legendary inventories (offline holders are not live verified)");
                }

                try {
                    Files.move(var16, var1.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException var13) {
                    Files.move(var16, var1.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }

                dirty = false;
            } finally {
                Files.deleteIfExists(var16);
            }
        }
    }

    static void scanPlayer(Object var0, Object var1) throws Exception {
        UUID var2 = uuid(var1);
        Object var3 = api(var1, "org.bukkit.entity.Player", "getInventory");
        Object[] var4 = (Object[])api(var3, "org.bukkit.inventory.PlayerInventory", "getContents");
        Object var5 = call(var0, "legendaries");
        TreeSet var6 = new TreeSet();

        for (Object var10 : var4) {
            if (var10 != null) {
                Object var11 = call(var5, "type", var10);
                if (var11 != null && !Boolean.TRUE.equals(call(var5, "testCopy", var10))) {
                    var6.add(id(var11));
                }
            }
        }

        Object var12 = api(var1, "org.bukkit.entity.Player", "getItemOnCursor");
        if (var12 != null) {
            Object var13 = call(var5, "type", var12);
            if (var13 != null && !Boolean.TRUE.equals(call(var5, "testCopy", var12))) {
                var6.add(id(var13));
            }
        }

        PublicLegendaryCatalog.Holding var14 = holdings.get(var2);
        if (var6.isEmpty()) {
            if (holdings.remove(var2) != null) {
                dirty = true;
            }
        } else {
            PublicLegendaryCatalog.Holding var15 = new PublicLegendaryCatalog.Holding(name(var1), Set.copyOf(var6));
            if (!var15.equals(var14)) {
                holdings.put(var2, var15);
                dirty = true;

                for (Object id : var6) {
                    if (var14 == null || !var14.ids().contains(id)) {
                        SpreeLore.legendaryGained((Player)var1, (String)id, UnifiedLegendaryLore.name((String)id));
                    }
                }
            }
        }
    }

    static void scan(Object var0) throws Exception {
        init(var0);
        HashSet var1 = new HashSet();

        for (Object var3 : players()) {
            var1.add(uuid(var3));
            scanPlayer(var0, var3);
        }

        online = Set.copyOf(var1);
        save(var0);
    }

    public static void tick(Object var0) {
        long var1 = System.currentTimeMillis();
        if (var1 >= nextScan || ownerPlugin != var0) {
            nextScan = var1 + 2000L;

            try {
                scan(var0);
            } catch (Exception var4) {
                warn(var0, var4);
            }
        }
    }

    public static void quit(Object var0, Object var1) {
        Object var2 = null;

        try {
            var2 = field(var0, "plugin");
            init(var2);
            Object var3 = call(var1, "getPlayer");
            scanPlayer(var2, var3);
            HashSet var4 = new HashSet<>(online);
            var4.remove(uuid(var3));
            online = Set.copyOf(var4);
            save(var2);
        } catch (Exception var5) {
            if (var2 != null) {
                warn(var2, var5);
            }
        }
    }

    public static void shutdown(Object var0) {
        try {
            scan(var0);
        } catch (Exception var2) {
            warn(var0, var2);
        }
    }

    /** Every legendary that a player had when last seen. */
    static Set<String> held(SpreeCorePlugin plugin) {
        Set<String> held = new TreeSet<>();

        try {
            init(plugin);
            holdings.values().forEach(holding -> held.addAll(holding.ids()));
        } catch (Exception error) {
            warn(plugin, error);
        }

        return held;
    }

    static List<String> wielders(String var0) {
        ArrayList var1 = new ArrayList();

        for (Entry var3 : holdings.entrySet()) {
            if (((PublicLegendaryCatalog.Holding)var3.getValue()).ids().contains(var0)) {
                var1.add(
                    ((PublicLegendaryCatalog.Holding)var3.getValue()).name()
                        + (online.contains(var3.getKey()) ? "" : " (offline, last seen)")
                );
            }
        }

        var1.sort(String.CASE_INSENSITIVE_ORDER);
        return var1;
    }

    static String summary(String var0) {
        List var1 = wielders(var0);
        return var1.isEmpty() ? "No known wielder" : String.join(", ", var1);
    }

    static int[] columns(int var0) {
        return switch (var0) {
            case 0 -> new int[0];
            case 1 -> new int[]{4};
            case 2 -> new int[]{3, 5};
            case 3 -> new int[]{2, 4, 6};
            case 4 -> new int[]{1, 3, 5, 7};
            case 5 -> new int[]{2, 3, 4, 5, 6};
            case 6 -> new int[]{1, 2, 3, 5, 6, 7};
            case 7 -> new int[]{1, 2, 3, 4, 5, 6, 7};
            default -> throw new IllegalArgumentException("row size " + var0);
        };
    }

    static int[] slots(int var0) {
        if (var0 >= 0 && var0 <= 14) {
            int[] var1 = new int[var0];
            int var2 = 0;
            int var3 = var0 <= 7 ? 1 : 2;

            for (int var4 = 0; var4 < var3; var4++) {
                int var5 = var0 / var3 + (var4 < var0 % var3 ? 1 : 0);

                for (int var9 : columns(var5)) {
                    var1[var2++] = 9 * (var4 + 1) + var9;
                }
            }

            return var1;
        } else {
            throw new IllegalArgumentException("catalog size");
        }
    }

    static Object material(String var0) throws Exception {
        return cls("org.bukkit.Material").getField(var0).get(null);
    }

    static Object icon(Object var0, Object var1, String var2, String... var3) throws Exception {
        return call(var0, "icon", var1, var2, var3);
    }

    static void put(Object var0, int var1, Object var2) throws Exception {
        api(var0, "org.bukkit.inventory.Inventory", "setItem", var1, var2);
    }

    static void open(Object var0, Object var1, boolean var2) throws Exception {
        Object var3 = field(var0, "plugin");
        var2 = var2 && perm(var1, "spree.admin");
        scan(var3);
        Set var4 = hidden(var3);
        ArrayList var5 = new ArrayList();

        for (Object var9 : types()) {
            if (var2 || !var4.contains(id(var9))) {
                var5.add(var9);
            }
        }

        Object var27 = cls("dev.howluma.spreecore.MenuManager$Screen").getField("LEGENDARY").get(null);
        Class var28 = cls("dev.howluma.spreecore.MenuManager$Holder");
        Constructor var29 = var28.getDeclaredConstructor(
            cls("dev.howluma.spreecore.MenuManager$Screen"), UUID.class, int.class, String.class
        );
        var29.trySetAccessible();
        Object var30 = var29.newInstance(var27, null, 0, var2 ? "legendary-admin" : "legendary-public");
        int var10 = var5.size() <= 7 ? 3 : 4;
        Object var11 = call(
            var0, "create", var30, var10, var2 ? "&9&lSPREE &8| &fLegendary Management" : "&9&lSPREE &8| &fLegendaries"
        );
        Map var12 = (Map)field(var30, "entries");
        int[] var13 = slots(var5.size());
        int var14 = ((Number)call(call(var3, "streaks"), "streak", var1)).intValue();

        for (int var15 = 0; var15 < var5.size(); var15++) {
            Object var16 = var5.get(var15);
            String var17 = id(var16);
            Object var18 = icon(var0, field(var16, "material"), (String)field(var16, "coloredName"));
            Object var19 = call(var18, "getItemMeta");
            call(call(var3, "models"), "legendary", var19, var16);

            String var20 = switch (var17) {
                case "tundra" -> "tundra_tanto";
                case "butcherer" -> "blood_butcher";
                case "bloodsbane" -> "bloods_bane";
                default -> var17;
            };
            Object var32 = cls("org.bukkit.NamespacedKey")
                .getConstructor(String.class, String.class)
                .newInstance("howluma", var20);
            api(var19, "org.bukkit.inventory.meta.ItemMeta", "setItemModel", var32);
            stat("dev.howluma.spreecore.expansion.UnifiedLegendaryLore", "decorateNativeModel", var19, var17);
            List var33 = (List)stat(
                "dev.howluma.spreecore.expansion.UnifiedLegendaryLore", "menuPreview", var17, var14, var3, List.of()
            );
            ArrayList var23 = new ArrayList();
            List var24 = wielders(var17);
            var23.add(
                color(
                    "&7Wielder"
                        + (var24.size() > 1 ? "s" : "")
                        + ": "
                        + (var24.isEmpty() ? "&8No known wielder" : "&f" + (String)var24.get(0))
                )
            );

            for (int var25 = 1; var25 < var24.size(); var25++) {
                var23.add(color("&f  " + (String)var24.get(var25)));
            }

            var23.add("");
            if (var33 != null) {
                var23.addAll(var33);
            }

            if (var2) {
                var23.add("");
                var23.add(color(var4.contains(var17) ? "&cHidden from players" : "&aVisible to players"));
                var23.add(color("&eRight-click to toggle visibility"));
                if (perm(var1, "spree.legendary.give")) {
                    var23.add(color("&7Shift-left-click to give yourself a copy"));
                }
            }

            api(var19, "org.bukkit.inventory.meta.ItemMeta", "setLore", var23);
            call(var18, "setItemMeta", var19);
            put(var11, var13[var15], var18);
            var12.put(var13[var15], var17);
        }

        if (var5.isEmpty()) {
            put(var11, 13, icon(var0, material("BOOK"), "&7No released legendaries"));
        }

        int var31 = (var10 - 1) * 9;
        put(var11, var31 + 4, icon(var0, material("BARRIER"), "&cClose"));
        if (var2) {
            put(var11, var31 + 7, icon(var0, material("ARROW"), "&ePublic preview"));
        }

        api(var1, "org.bukkit.entity.Player", "openInventory", var11);
    }

    public static void openMenu(Object var0, Object var1) {
        try {
            open(var0, var1, perm(var1, "spree.admin"));
        } catch (Exception var5) {
            Exception var2 = var5;

            try {
                warn(field(var0, "plugin"), var2);
                send(var1, "&cUnable to open the legendary menu.");
            } catch (Exception var4) {
            }
        }
    }

    static void refreshViewers(Object var0) throws Exception {
        Object var1 = call(var0, "menus");

        for (Object var3 : players()) {
            Object var4 = holder(top(var3));
            String var5 = category(var4);
            if ("legendary-public".equals(var5) || "legendary-admin".equals(var5)) {
                try {
                    open(var1, var3, "legendary-admin".equals(var5));
                } catch (Exception var7) {
                    api(var3, "org.bukkit.entity.Player", "closeInventory");
                    warn(var0, var7);
                }
            }
        }
    }

    public static boolean command(Object var0, Object var1, String[] var2) {
        Object var3 = null;

        try {
            var3 = field(var0, "plugin");
            String var4 = var2.length == 0 ? "" : var2[0].toLowerCase(Locale.ROOT);
            boolean var5 = perm(var1, "spree.admin");
            switch (var4) {
                case "":
                case "admin":
                    if (var4.equals("admin") && !var5) {
                        send(var1, "&cAdmin only.");
                        return true;
                    }

                    if (player(var1)) {
                        open(call(var3, "menus"), var1, var4.equals("admin"));
                    } else {
                        send(var1, "&7Use /legendary status to list released weapons.");
                    }

                    return true;
                case "list":
                case "status":
                    scan(var3);
                    Set var16 = hidden(var3);
                    boolean var9 = false;

                    for (Object var13 : types()) {
                        if (!var16.contains(id(var13))) {
                            send(var1, "&9" + display(var13) + " &8| &f" + summary(id(var13)));
                            var9 = true;
                        }
                    }

                    if (!var9) {
                        send(var1, "&7No released legendaries.");
                    }

                    return true;
                case "hide":
                case "show":
                    if (!var5) {
                        send(var1, "&cAdmin only.");
                        return true;
                    } else {
                        Object var8 = var2.length == 2 ? type(var2[1]) : null;
                        if (var8 == null) {
                            send(var1, "&cUsage: /legendary " + var4 + " <weapon>");
                            return true;
                        }

                        setHidden(var3, var8, var4.equals("hide"));
                        send(var1, "&9" + display(var8) + (var4.equals("hide") ? " &cis now hidden." : " &ais now public."));
                        refreshViewers(var3);
                        return true;
                    }
                default:
                    return false;
            }
        } catch (Exception var15) {
            if (var3 != null) {
                warn(var3, var15);
            }

            try {
                send(var1, "&cLegendary catalog operation failed. Check console.");
            } catch (Exception var14) {
            }

            return true;
        }
    }

    public static List<String> tab(Object var0, Object var1, Object var2, String[] var3) {
        try {
            String var4 = (String)call(var2, "getName");
            if (!var4.equalsIgnoreCase("legendary") && !var4.equalsIgnoreCase("relic")) {
                return null;
            }

            boolean var5 = perm(var1, "spree.admin");
            ArrayList<String> var6 = new ArrayList<>();
            if (var3.length == 1) {
                var6.addAll(List.of("list", "status", "refresh"));
                if (var5) {
                    var6.addAll(List.of("admin", "hide", "show", "previewfx"));
                }

                if (perm(var1, "spree.legendary.give")) {
                    var6.add("give");
                }
            } else if (var3.length == 2
                && (
                    var5 && (var3[0].equalsIgnoreCase("hide") || var3[0].equalsIgnoreCase("show"))
                        || perm(var1, "spree.legendary.give") && var3[0].equalsIgnoreCase("give")
                )) {
                for (Object var10 : types()) {
                    var6.add(id(var10));
                }
            } else if (var3.length == 3 && var3[0].equalsIgnoreCase("give") && perm(var1, "spree.legendary.give")) {
                for (Object var8 : players()) {
                    var6.add(name(var8));
                }
            }

            String var13 = var3.length == 0 ? "" : var3[var3.length - 1].toLowerCase(Locale.ROOT);
            return var6.stream().filter(var1x -> var1x.toLowerCase(Locale.ROOT).startsWith(var13)).sorted().toList();
        } catch (Exception var11) {
            return List.of();
        }
    }

    public static boolean click(Object var0, Object var1, Object var2, int var3, Object var4) {
        Object var5 = null;

        try {
            String var6 = category(var2);
            if (!"legendary-public".equals(var6) && !"legendary-admin".equals(var6)) {
                return false;
            }

            var5 = field(var0, "plugin");
            if (holder(top(var1)) != var2) {
                return true;
            }

            boolean var7 = "legendary-admin".equals(var6) && perm(var1, "spree.admin");
            int var8 = ((Number)api(field(var2, "inv"), "org.bukkit.inventory.Inventory", "getSize")).intValue();
            if (var3 == var8 - 5) {
                api(var1, "org.bukkit.entity.Player", "closeInventory");
                return true;
            }

            if (!var7) {
                return true;
            }

            if (var3 == var8 - 2) {
                open(var0, var1, false);
                return true;
            }

            Object var9 = ((Map)field(var2, "entries")).get(var3);
            if (var9 == null) {
                return true;
            }

            Object var10 = type(var9.toString());
            if (var10 == null) {
                return true;
            }

            String var11 = ((Enum)var4).name();
            if (var11.equals("RIGHT") || var11.equals("SHIFT_RIGHT")) {
                boolean var12 = !hidden(var5).contains(var9.toString());
                setHidden(var5, var10, var12);
                send(var1, "&9" + display(var10) + (var12 ? " &cis now hidden." : " &ais now public."));
                refreshViewers(var5);
            } else if (var11.equals("SHIFT_LEFT") && perm(var1, "spree.legendary.give")) {
                api(var1, "org.bukkit.entity.Player", "performCommand", "legendary give " + var9);
                scan(var5);
                open(var0, var1, true);
            }

            return true;
        } catch (Exception var13) {
            if (var5 != null) {
                warn(var5, var13);
            }

            return true;
        }
    }

    private record Holding(String name, Set<String> ids) {
    }
}
