package dev.howluma.spreecore;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.server.ServerLoadEvent;

/**
 * The player guide behind /help and /info. Its text is in help.yml.
 * Console, and admins who name a topic such as "/help SpreeCore", still get the server's own /help.
 */
final class SpreeHelp extends Command implements Listener {
    record Entry(String command, String text, String permission) {
        /** The part before the first thing a player fills in. */
        String typed() {
            int hole = this.command.indexOf('<');
            return hole < 0 ? this.command : this.command.substring(0, hole);
        }

        String label() {
            return this.command.substring(1).split(" ", 2)[0];
        }
    }

    record Section(String title, String note, List<Entry> commands, List<String> lines, Entry button, List<String> text) {
    }

    record Page(String title, List<Section> sections) {
    }

    private static final String RULE = "§9§m" + " ".repeat(12) + "§r";
    /** The version in help.yml. Raise it with every change there, and keep the old file as help-versions/<version>.yml. */
    static final int VERSION = 20;
    /** Old and new titles of pages that got another name. */
    private static final Map<String, String> RENAMED = Map.of("Spree", "Commands", "Locked Gear", "Banned Items");
    private static SpreeHelp active;
    private final SpreeCorePlugin plugin;
    private List<Page> pages = List.of();
    private boolean loaded;
    private Command original;
    /** Another plugin's /info, if there was one. */
    private Command originalInfo;
    /**
     * A command of its own. The server lets a plugin that starts late take any name whose command has another label,
     * so /info as a second name for "help" was lost to an admin-only /info.
     */
    private final Command info = new Command("info", "Read the Spree SMP guide.", "/info [page]", List.of()) {
        @Override
        public boolean execute(CommandSender sender, String label, String[] args) {
            return SpreeHelp.this.execute(sender, label, args);
        }

        @Override
        public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
            return SpreeHelp.this.tabComplete(sender, alias, args);
        }
    };

    private SpreeHelp(SpreeCorePlugin plugin) {
        super("help", "See the commands you can use.", "/help [page]", List.of());
        this.plugin = plugin;
    }

    static void install(SpreeCorePlugin plugin) {
        active = new SpreeHelp(plugin);
        active.load();
        Bukkit.getPluginManager().registerEvents(active, plugin);
    }

    static void reload() {
        if (active != null) {
            active.load();
        }
    }

    static void remove() {
        if (active != null && active.loaded) {
            Map<String, Command> known = Bukkit.getCommandMap().getKnownCommands();
            restore(known, "help", active, active.original);
            restore(known, "info", active.info, active.originalInfo);
        }

        active = null;
    }

    private static void restore(Map<String, Command> known, String name, Command ours, Command before) {
        if (known.get(name) != ours) {
            return;
        }

        if (before == null) {
            known.remove(name);
        } else {
            known.put(name, before);
        }
    }

    private void load() {
        File file = new File(this.plugin.getDataFolder(), "help.yml");
        if (!file.exists()) {
            this.plugin.saveResource("help.yml", false);
        } else {
            this.updateDefaults(file);
        }

        try {
            this.pages = read(Files.newBufferedReader(file.toPath()));
        } catch (Exception error) {
            this.plugin.getLogger().warning("help.yml has a mistake in it, so /help keeps its last working text: " + error.getMessage());
            if (this.pages.isEmpty()) {
                try {
                    this.pages = read(new InputStreamReader(this.plugin.getResource("help.yml"), StandardCharsets.UTF_8));
                } catch (Exception broken) {
                    this.plugin.getLogger().warning("The built-in help text could not be read: " + broken.getMessage());
                }
            }
        }
    }

    /**
     * Brings the file of an older version up to date. Pages that were not edited are replaced, edited pages stay, and
     * new pages are added. The old file stays as help-old.yml.
     */
    private void updateDefaults(File file) {
        try {
            String saved = Files.readString(file.toPath());
            YamlConfiguration current = new YamlConfiguration();
            current.loadFromString(saved);
            int version = current.getInt("version", 1);
            if (version < 1 || version >= VERSION) {
                return;
            }

            String result = merge(saved, this.resource("help-versions/" + version + ".yml"), this.resource("help.yml"));
            Files.copy(file.toPath(), file.toPath().resolveSibling("help-old.yml"), StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(file.toPath(), result);
            this.plugin.getLogger().info("Updated the pages in help.yml. The old file is help-old.yml.");
        } catch (IOException | InvalidConfigurationException error) {
            // A file with a mistake is reported when it is read.
            this.plugin.getLogger().warning("help.yml did not get the new pages: " + error.getMessage());
        }
    }

    private String resource(String name) throws IOException {
        try (InputStream source = this.plugin.getResource(name)) {
            return new String(source.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static String merge(String saved, String before, String bundled) throws InvalidConfigurationException {
        // 3.71 had another text for one line.
        List<Map<?, ?>> mine = pages(saved.replace("text: Track your achievements}", "text: Press L to open achievements}"));
        List<Map<?, ?>> old = pages(before);
        List<Map<?, ?>> fresh = pages(bundled);
        List<Map<?, ?>> result = new ArrayList<>();
        for (Map<?, ?> page : mine) {
            Map<?, ?> replacement = old.contains(page) ? titled(fresh, renamed(page)) : null;
            result.add(replacement == null ? page : replacement);
        }

        List<String> known = old.stream().map(SpreeHelp::renamed).toList();
        for (int index = 0; index < fresh.size(); index++) {
            if (!known.contains(text(fresh.get(index).get("title")))) {
                result.add(Math.min(index, result.size()), fresh.get(index));
            }
        }

        if (result.equals(fresh)) {
            return bundled;
        }

        YamlConfiguration merged = new YamlConfiguration();
        merged.loadFromString(bundled);
        merged.set("pages", result);
        return merged.saveToString();
    }

    private static List<Map<?, ?>> pages(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return config.getMapList("pages");
    }

    private static String renamed(Map<?, ?> page) {
        String title = text(page.get("title"));
        return RENAMED.getOrDefault(title, title);
    }

    private static Map<?, ?> titled(List<Map<?, ?>> pages, String title) {
        return pages.stream().filter(page -> title.equals(text(page.get("title")))).findFirst().orElse(null);
    }

    private static List<Page> read(Reader source) throws IOException, InvalidConfigurationException {
        try (source) {
            YamlConfiguration config = new YamlConfiguration();
            config.load(source);
            return parse(config);
        }
    }

    static List<Page> parse(YamlConfiguration config) {
        List<Page> pages = new ArrayList<>();
        for (Map<?, ?> page : config.getMapList("pages")) {
            List<Section> sections = new ArrayList<>();
            for (Map<?, ?> section : maps(page.get("sections"))) {
                List<Entry> entries = new ArrayList<>();
                for (Map<?, ?> entry : maps(section.get("commands"))) {
                    String command = text(entry.get("command")).strip();
                    if (!command.isEmpty()) {
                        entries.add(new Entry(command.startsWith("/") ? command : "/" + command, text(entry.get("text")), text(entry.get("permission"))));
                    }
                }

                Entry button = section.get("button") instanceof Map<?, ?> map
                    ? new Entry(text(map.get("command")), text(map.get("text")), text(map.get("permission")))
                    : null;
                sections.add(new Section(text(section.get("title")), text(section.get("note")), entries, texts(section.get("lines")), button, texts(section.get("text"))));
            }

            pages.add(new Page(text(page.get("title")), sections));
        }

        return pages;
    }

    private static List<String> texts(Object value) {
        return value instanceof List<?> list ? list.stream().map(SpreeHelp::text).toList() : List.of();
    }

    private static List<Map<?, ?>> maps(Object value) {
        List<Map<?, ?>> maps = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    maps.add(map);
                }
            }
        }

        return maps;
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    /** The server adds its own /help after every plugin has started, so this takes the name afterwards. */
    @EventHandler
    public void loaded(ServerLoadEvent event) {
        // The Practice server has its own guide, /practicehelp.
        if (active != this || Bukkit.getPluginManager().isPluginEnabled("SpreePractice")) {
            return;
        }

        this.loaded = true;
        this.claim();
    }

    /** Takes /help and /info, again if another plugin took one of them since. */
    private void claim() {
        if (active != this || !this.loaded || this.owned()) {
            return;
        }

        Map<String, Command> known = Bukkit.getCommandMap().getKnownCommands();
        if (known.get("help") != this) {
            this.original = known.put("help", this);
        }

        if (known.get("info") != this.info) {
            this.originalInfo = known.put("info", this.info);
        }

        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
    }

    private boolean owned() {
        Map<String, Command> known = Bukkit.getCommandMap().getKnownCommands();
        return known.get("help") == this && known.get("info") == this.info;
    }

    /** Runs when a player joins or a plugin changes its commands. Both names are open to every player, so both are listed. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void listed(PlayerCommandSendEvent event) {
        if (active != this || !this.loaded) {
            return;
        }

        if (this.owned()) {
            event.getCommands().addAll(List.of("help", "info"));
        } else {
            // The list is being built right now, so the names change one tick later.
            Bukkit.getScheduler().runTask(this.plugin, this::claim);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void typed(PlayerCommandPreprocessEvent event) {
        String label = event.getMessage().split(" ", 2)[0];
        if (label.equalsIgnoreCase("/info") || label.equalsIgnoreCase("/help")) {
            this.claim();
        }
    }

    @Override
    public boolean execute(CommandSender sender, String label, String[] args) {
        boolean number = args.length == 1 && args[0].matches("\\d{1,3}");
        if (this.original != null && (!(sender instanceof Player) || args.length > 0 && !number && sender.hasPermission("spree.admin"))) {
            return this.original.execute(sender, label, args);
        }

        this.show(sender, number ? Integer.parseInt(args[0]) : 1);
        return true;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
        return args.length == 1
            ? IntStream.rangeClosed(1, this.visible(sender).size()).mapToObj(Integer::toString).filter(page -> page.startsWith(args[0])).toList()
            : List.of();
    }

    private static boolean usable(CommandSender sender, Entry entry) {
        Command command = Bukkit.getCommandMap().getCommand(entry.label());
        return command != null
            && command.testPermissionSilent(sender)
            && (entry.permission().isEmpty() || sender.hasPermission(entry.permission()));
    }

    /** Only what this player can really use. Empty sections and pages are left out. */
    private List<Page> visible(CommandSender sender) {
        List<Page> pages = new ArrayList<>();
        for (Page page : this.pages) {
            List<Section> sections = new ArrayList<>();
            for (Section section : page.sections()) {
                List<Entry> entries = section.commands().stream().filter(entry -> usable(sender, entry)).toList();
                Entry button = section.button() != null && usable(sender, section.button()) ? section.button() : null;
                if (!entries.isEmpty() || !section.lines().isEmpty() || !section.text().isEmpty()) {
                    sections.add(new Section(section.title(), section.note(), entries, section.lines(), button, section.text()));
                }
            }

            if (!sections.isEmpty()) {
                pages.add(new Page(page.title(), sections));
            }
        }

        return pages;
    }

    private void show(CommandSender sender, int wanted) {
        List<Page> pages = this.visible(sender);
        if (pages.isEmpty()) {
            Season3.msg(sender, "No commands to show.");
            return;
        }

        int number = Math.clamp(wanted, 1, pages.size());
        Page page = pages.get(number - 1);
        sender.sendMessage(Component.empty());
        sender.sendMessage(legacy(RULE + " §9§lSPREE SMP §8| §f" + Text.c(page.title()) + " " + RULE));
        for (Section section : page.sections()) {
            // A story is long, so its parts follow each other without an empty line.
            if (section != page.sections().getFirst() && section.text().isEmpty()) {
                sender.sendMessage(Component.empty());
            }

            sender.sendMessage(legacy("§9§l" + Text.c(section.title())));
            for (Entry entry : section.commands()) {
                sender.sendMessage(line(entry));
            }

            for (String line : section.lines()) {
                sender.sendMessage(legacy(info(line)));
            }

            for (String line : section.text()) {
                sender.sendMessage(legacy(story(line)));
            }

            if (section.button() != null) {
                sender.sendMessage(
                    legacy(" §8[§b§l" + Text.c(section.button().text()) + "§8]")
                        .hoverEvent(HoverEvent.showText(legacy("§7Opens a menu")))
                        .clickEvent(ClickEvent.runCommand(section.button().command()))
                );
            }

            if (!section.note().isEmpty()) {
                sender.sendMessage(legacy(" §7§o" + Text.c(section.note())));
            }
        }

        if (pages.size() > 1) {
            sender.sendMessage(tabs(pages, number));
        }
    }

    static Component line(Entry entry) {
        String shown = "§b" + entry.command().replaceAll("<([^>]*)>", "§3<$1>§b");
        return legacy(" " + shown + " §8» §7" + Text.c(entry.text()))
            .hoverEvent(HoverEvent.showText(legacy("§7Click to type §b" + entry.typed().strip())))
            .clickEvent(ClickEvent.suggestCommand(entry.typed()));
    }

    static String info(String line) {
        return " §8• §7" + Text.c(line);
    }

    static String story(String line) {
        return " §7" + Text.c(line);
    }

    /** Page numbers, with the name of the next page. The names show on hover. */
    static Component tabs(List<Page> pages, int open) {
        TextComponent.Builder row = Component.text().append(legacy("§7Pages "));
        for (int page = 1; page <= pages.size(); page++) {
            row.append(page == open ? legacy("§8[§b§l" + page + "§8] ") : link("§8[§f" + page + "§8] ", pages, page));
        }

        int next = open % pages.size() + 1;
        return row.append(link("§8» §f" + Text.c(pages.get(next - 1).title()), pages, next)).build();
    }

    private static Component link(String text, List<Page> pages, int page) {
        return legacy(text)
            .hoverEvent(HoverEvent.showText(legacy("§7Click to open §b" + Text.c(pages.get(page - 1).title()))))
            .clickEvent(ClickEvent.runCommand("/help " + page));
    }

    private static Component legacy(String text) {
        return LegacyComponentSerializer.legacySection().deserialize(text);
    }
}
