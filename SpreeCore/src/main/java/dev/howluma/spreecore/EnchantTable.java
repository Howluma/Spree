package dev.howluma.spreecore;

import dev.howluma.spreecore.rules.ItemNormalizer;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.keys.tags.EnchantmentTagKeys;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Spree's enchanting table menu. It lists every enchantment of each option and can reroll them.
 * The chosen item never leaves the player's inventory: the menu shows a copy, so closing it cannot lose or copy anything.
 */
final class EnchantTable implements Listener {
    /** Enchantments that do nothing without their Privilege or Talent, so players who lack it never roll them. */
    static final Map<String, String> PRIVILEGES = Map.of(
        "riptide", "tidewalker",
        "density", "mace_wielder",
        "breach", "mace_wielder",
        "wind_burst", "mace_wielder"
    );
    private static final String PATH = "enchanting.";
    private static final int SIZE = 27;
    private static final int ITEM = 10;
    private static final int[] OPTIONS = {12, 13, 14};
    private static final int REROLL = 16;
    private static final int STATUS = 22;
    private static final double REACH = 8.0;
    private static final int LOOK_TICKS = 10;
    private static final NamespacedKey RELIC = new NamespacedKey("spreecore", "relic");
    private static final NamespacedKey DEV = new NamespacedKey("spreecore", "dev_weapon");

    /** One option: the level it requires, and everything it gives. */
    record Offer(int slot, int cost, Map<String, Integer> enchants) {
        /** Levels and lapis spent, as in vanilla. */
        int price() {
            return this.slot + 1;
        }
    }

    private final SpreeCorePlugin plugin;

    private EnchantTable(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    static void install(SpreeCorePlugin plugin) {
        Bukkit.getPluginManager().registerEvents(new EnchantTable(plugin), plugin);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void open(InventoryOpenEvent event) {
        if (event.getInventory().getType() == InventoryType.ENCHANTING
            && event.getPlayer() instanceof Player player
            && this.config().getBoolean(PATH + "enabled")) {
            Location at = event.getInventory().getLocation();
            event.setCancelled(true);
            this.openLater(player, (at == null ? player.getLocation() : at).getBlock());
        }
    }

    /** The vanilla menu hides enchantments. If another plugin opens it anyway, replace it with this one. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void vanillaOffer(PrepareItemEnchantEvent event) {
        if (this.config().getBoolean(PATH + "enabled")) {
            event.setCancelled(true);
            this.openLater(event.getEnchanter(), event.getEnchantBlock());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void vanillaEnchant(EnchantItemEvent event) {
        if (event.getView().getTopInventory().getType() == InventoryType.ENCHANTING && this.config().getBoolean(PATH + "enabled")) {
            event.setCancelled(true);
        }
    }

    private void openLater(Player player, Block table) {
        Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (player.isOnline() && !player.isDead()) {
                if (player.getOpenInventory().getTopInventory().getType() == InventoryType.ENCHANTING) {
                    player.closeInventory();
                }

                new Session(player, table).open();
            }
        });
    }

    private FileConfiguration config() {
        return this.plugin.getConfig();
    }

    private double chance(String key) {
        return Math.max(0.0, Math.min(100.0, this.config().getDouble(PATH + key))) / 100.0;
    }

    private int rerollPrice() {
        return Math.max(0, this.config().getInt(PATH + "reroll-levels"));
    }

    // ---- What an item can roll ----

    static Registry<Enchantment> registry() {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
    }

    private static String id(Enchantment enchantment) {
        NamespacedKey key = enchantment.getKey();
        return key.getNamespace().equals("minecraft") ? key.getKey() : key.toString();
    }

    private static Enchantment enchantment(String id) {
        return registry().get(NamespacedKey.fromString(id));
    }

    private static boolean plainBook(ItemStack item) {
        return item.getType() == Material.BOOK;
    }

    /** Unenchanted, and not a legendary or another special item. */
    private static boolean untouched(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.getEnchantments().isEmpty() || item.getAmount() > 1 && !plainBook(item)) {
            return false;
        }

        PersistentDataContainer data = item.hasItemMeta() ? item.getItemMeta().getPersistentDataContainer() : null;
        return data == null || !data.getKeys().contains(RELIC) && !data.getKeys().contains(DEV);
    }

    private Set<Enchantment> rollable() {
        Set<Enchantment> result = new HashSet<>(registry().getTagValues(EnchantmentTagKeys.IN_ENCHANTING_TABLE));

        for (String id : this.config().getStringList(PATH + "also-roll")) {
            Enchantment extra = enchantment(id);
            if (extra != null) {
                result.add(extra);
            }
        }

        this.config().getStringList(PATH + "never-roll").forEach(id -> result.remove(enchantment(id)));
        // Punch is banned, and Lancer gives spears Lunge without the enchantment.
        result.removeAll(Set.of(Enchantment.PUNCH, Enchantment.LUNGE));
        result.removeIf(enchantment -> serverLimit(enchantment) == 0);
        return result;
    }

    private int maximum(Enchantment enchantment) {
        String path = PATH + "max-levels." + id(enchantment);
        int max = enchantment.getMaxLevel();
        if (this.config().contains(path)) {
            max = Math.max(1, Math.min(max, this.config().getInt(path)));
        }

        int limit = serverLimit(enchantment);
        return limit > 0 ? Math.min(max, limit) : max;
    }

    /** SMPCore takes enchantments above its limits off items, so never sell those. 0 bans one and -1 means no limit. */
    private static int serverLimit(Enchantment enchantment) {
        JavaPlugin smpCore = ShieldPolicy.smpCore();
        return smpCore == null ? -1 : smpCore.getConfig().getInt("enchant-limits." + enchantment.getKey().getKey(), -1);
    }

    List<EnchantRolls.Entry> pool(Player player, ItemStack item) {
        List<EnchantRolls.Entry> result = new ArrayList<>();
        if (!untouched(item)) {
            return result;
        }

        boolean book = plainBook(item);
        List<String> booksOnly = this.config().getStringList(PATH + "books-only");
        Set<Enchantment> rollable = this.rollable();

        for (Enchantment enchantment : rollable) {
            String id = id(enchantment);
            String privilege = PRIVILEGES.get(id);
            if ((book || enchantment.canEnchantItem(item) && !booksOnly.contains(id))
                && (privilege == null || this.plugin.progression().hasPrivilege(player, privilege))) {
                Set<String> conflicts = new HashSet<>();
                for (Enchantment other : rollable) {
                    if (other != enchantment && (enchantment.conflictsWith(other) || other.conflictsWith(enchantment))) {
                        conflicts.add(id(other));
                    }
                }

                String weight = PATH + "weights." + id;
                // Books ignore weights: each enchantment is equally likely.
                int share = book ? 1 : this.config().contains(weight) ? Math.max(0, this.config().getInt(weight)) : 5;
                result.add(new EnchantRolls.Entry(id, this.maximum(enchantment), share, conflicts));
            }
        }

        return result;
    }

    List<Offer> offers(Player player, ItemStack item, int shelves) {
        List<Offer> result = new ArrayList<>();
        List<EnchantRolls.Entry> pool = this.pool(player, item);
        int seed = player.getEnchantmentSeed();
        double second = this.chance("second-enchant-chance-percent");
        double full = this.chance("full-set-chance-percent");

        for (int slot = 0; slot < EnchantRolls.SLOTS && !pool.isEmpty(); slot++) {
            int cost = EnchantRolls.cost(seed, slot, shelves);
            if (cost > 0 && (!plainBook(item) || cost >= this.config().getInt(PATH + "book-minimum-level"))) {
                Map<String, Integer> enchants = new LinkedHashMap<>(
                    plainBook(item) ? EnchantRolls.book(pool, seed, slot) : EnchantRolls.gear(pool, seed, slot, cost, second, full)
                );
                enchants.computeIfPresent("sharpness", (id, level) -> this.sharpness(level));
                if (!enchants.isEmpty()) {
                    result.add(new Offer(slot, cost, enchants));
                }
            }
        }

        return result;
    }

    /** The best Sharpness is the level that item-rules.sharpness gives every other Sharpness item. */
    private int sharpness(int level) {
        return level >= this.maximum(Enchantment.SHARPNESS) ? this.sharpnessTarget() : level;
    }

    private int sharpnessTarget() {
        return Math.max(1, this.config().getInt("item-rules.sharpness.target-level"));
    }

    static int shelves(Block table) {
        Level level = ((CraftWorld)table.getWorld()).getHandle();
        BlockPos at = new BlockPos(table.getX(), table.getY(), table.getZ());
        return (int)Math.min(
            15L, EnchantingTableBlock.BOOKSHELF_OFFSETS.stream().filter(offset -> EnchantingTableBlock.isValidBookShelf(level, at, offset)).count()
        );
    }

    private static int lapis(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            count += item != null && item.getType() == Material.LAPIS_LAZULI ? item.getAmount() : 0;
        }

        return count;
    }

    private static void takeLapis(Player player, int amount) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize() && amount > 0; slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && item.getType() == Material.LAPIS_LAZULI) {
                int taken = Math.min(amount, item.getAmount());
                amount -= taken;
                item.setAmount(item.getAmount() - taken);
                inventory.setItem(slot, item.getAmount() > 0 ? item : null);
            }
        }
    }

    private static String describe(Map<String, Integer> enchants, String separator) {
        return String.join(
            separator,
            enchants.entrySet().stream().map(e -> {
                Enchantment enchantment = enchantment(e.getKey());
                String id = e.getKey().substring(e.getKey().indexOf(':') + 1);
                return EnchantRolls.name(id, e.getValue(), enchantment == null ? e.getValue() : enchantment.getMaxLevel());
            }).toList()
        );
    }

    private static ItemStack icon(Material material, int amount, boolean glint, String name, List<String> lore) {
        ItemStack icon = new ItemStack(material, amount);
        ItemMeta meta = icon.getItemMeta();
        SeasonUI.decorate(meta, name, lore);
        meta.setEnchantmentGlintOverride(glint);
        icon.setItemMeta(meta);
        return icon;
    }

    private static String need(String text, boolean met) {
        return (met ? "§a✔ " : "§c✘ ") + text;
    }

    // ---- One player's open menu ----

    private final class Session {
        private final Player player;
        private final Block table;
        private final boolean real;
        private Season3.Menu menu;
        private int chosen = -1;
        /** New options appear under the cursor, so a double-click must not buy one before it was seen. */
        private int readyAt;

        Session(Player player, Block table) {
            this.player = player;
            this.table = table;
            // Another plugin can open a table that is not in the world.
            this.real = table.getType() == Material.ENCHANTING_TABLE;
        }

        void open() {
            PlayerInventory inventory = this.player.getInventory();
            for (int slot : new int[]{inventory.getHeldItemSlot(), 40}) {
                if (this.chosen < 0 && !EnchantTable.this.pool(this.player, inventory.getItem(slot)).isEmpty()) {
                    this.chosen = slot;
                }
            }

            this.menu = Season3.menu(this.player, "Enchanting", SIZE);
            this.render();
            Season3.show(this.player, this.menu);
        }

        private Inventory top() {
            return (Inventory)this.menu.inventory();
        }

        private ItemStack item() {
            return this.chosen < 0 ? null : this.player.getInventory().getItem(this.chosen);
        }

        private boolean free() {
            return this.player.getGameMode() == GameMode.CREATIVE;
        }

        private List<Offer> offers() {
            return EnchantTable.this.offers(this.player, this.item(), shelves(this.table));
        }

        private void render() {
            Inventory top = this.top();
            top.clear();
            this.menu.actions().clear();
            // Raw slots after the menu are the player's own inventory: 27 slots of storage, then the hotbar.
            for (int slot = 0; slot < 36; slot++) {
                int own = slot < 27 ? slot + 9 : slot - 27;
                this.menu.actions().put(SIZE + slot, () -> this.choose(own));
            }

            int levels = this.player.getLevel();
            int lapis = lapis(this.player);
            top.setItem(
                STATUS,
                icon(
                    Material.LAPIS_LAZULI,
                    1,
                    false,
                    "§b§lYour resources",
                    List.of("§7Levels: §f" + levels, "§7Lapis: §f" + lapis, "§7Bookshelves: §f" + shelves(this.table) + " / 15")
                )
            );
            ItemStack item = this.item();
            List<Offer> offers = this.offers();
            if (item == null || item.getType().isAir()) {
                top.setItem(
                    ITEM,
                    icon(Material.ENCHANTING_TABLE, 1, false, "§b§lChoose an item", List.of("§7Click a book or an unenchanted item", "§7in your inventory below."))
                );
                return;
            }

            ItemStack shown = item.clone();
            shown.setAmount(1);
            top.setItem(ITEM, shown);
            if (offers.isEmpty()) {
                top.setItem(
                    OPTIONS[1],
                    icon(Material.BARRIER, 1, false, "§cNothing to roll", plainBook(item)
                        ? List.of("§7Books need a level " + EnchantTable.this.config().getInt(PATH + "book-minimum-level") + " option.", "§7Add bookshelves around the table.")
                        : List.of("§7This item is already enchanted", "§7or cannot be enchanted here."))
                );
                return;
            }

            if (plainBook(item)) {
                for (int slot : OPTIONS) {
                    top.setItem(
                        slot,
                        icon(
                            Material.GRAY_DYE,
                            1,
                            false,
                            "§7Too weak for books",
                            List.of("§7Books need a level " + EnchantTable.this.config().getInt(PATH + "book-minimum-level") + " option.")
                        )
                    );
                }
            }

            for (Offer offer : offers) {
                boolean level = this.free() || levels >= offer.cost;
                boolean paid = this.free() || lapis >= offer.price();
                List<String> lore = new ArrayList<>();
                lore.add("§7You will get:");
                for (String line : describe(offer.enchants, "\n").split("\n")) {
                    lore.add("§8• §b" + line);
                }

                lore.add("");
                lore.add(need("Requires level " + offer.cost, level));
                lore.add(need("Costs " + offer.price() + (offer.price() == 1 ? " level" : " levels") + " and " + offer.price() + " lapis", level && paid));
                if (level && paid) {
                    lore.add("§eClick to enchant");
                }

                top.setItem(
                    OPTIONS[offer.slot],
                    icon(level && paid ? Material.ENCHANTED_BOOK : Material.BOOK, offer.slot + 1, level && paid, "§d§lOption " + (offer.slot + 1), lore)
                );
                this.menu.actions().put(OPTIONS[offer.slot], () -> this.enchant(offer));
            }

            int price = EnchantTable.this.rerollPrice();
            boolean affordable = this.free() || levels >= price;
            top.setItem(
                REROLL,
                icon(
                    Material.EXPERIENCE_BOTTLE,
                    1,
                    false,
                    "§e§lReroll",
                    List.of(
                        "§7Changes every option.",
                        need("Costs " + price + (price == 1 ? " level" : " levels"), affordable),
                        affordable ? "§eClick to reroll" : "§7Offers stay the same until then."
                    )
                )
            );
            this.menu.actions().put(REROLL, this::reroll);
        }

        /** False, and the menu closes, when the table is gone or out of reach. */
        private boolean usable() {
            boolean near = this.player.getWorld() == this.table.getWorld()
                && this.player.getLocation().distanceSquared(this.table.getLocation().add(0.5, 0.5, 0.5)) <= REACH * REACH;
            if (!this.player.isDead()
                && this.player.getGameMode() != GameMode.SPECTATOR
                && (!this.real || near && this.table.getType() == Material.ENCHANTING_TABLE)) {
                return true;
            }

            this.player.closeInventory();
            return false;
        }

        private void refuse(String message) {
            Season3.msg(this.player, message);
            this.player.playSound(this.player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6F, 0.7F);
            this.render();
        }

        private void choose(int slot) {
            ItemStack item = this.player.getInventory().getItem(slot);
            if (!this.usable() || item == null || item.getType().isAir()) {
                return;
            }

            if (EnchantTable.this.pool(this.player, item).isEmpty()) {
                this.refuse(
                    item.getEnchantments().isEmpty() ? "That item cannot be enchanted here." : "That item is already enchanted."
                );
                return;
            }

            this.chosen = slot;
            this.render();
        }

        private void newOptions() {
            this.player.setEnchantmentSeed(ThreadLocalRandom.current().nextInt());
            this.readyAt = Bukkit.getCurrentTick() + LOOK_TICKS;
        }

        private void reroll() {
            if (!this.usable()) {
                return;
            }

            int price = EnchantTable.this.rerollPrice();
            if (this.offers().isEmpty()) {
                this.render();
            } else if (!this.free() && this.player.getLevel() < price) {
                this.refuse("You need " + price + (price == 1 ? " level" : " levels") + " to reroll.");
            } else {
                if (!this.free()) {
                    this.player.giveExpLevels(-price);
                }

                this.newOptions();
                this.player.playSound(this.player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8F, 1.2F);
                this.render();
            }
        }

        private void enchant(Offer offer) {
            if (!this.usable() || Bukkit.getCurrentTick() < this.readyAt) {
                return;
            }

            if (!this.offers().contains(offer)) {
                this.refuse("The options changed. Check them again.");
                return;
            }

            if (!this.free() && this.player.getLevel() < offer.cost) {
                this.refuse("You need level " + offer.cost + " for that option.");
                return;
            }

            if (!this.free() && lapis(this.player) < offer.price()) {
                this.refuse("You need " + offer.price() + " lapis for that option.");
                return;
            }

            ItemStack item = this.item();
            Map<Enchantment, Integer> add = new LinkedHashMap<>();
            offer.enchants.forEach((id, level) -> add.put(enchantment(id), level));
            Enchantment hint = add.keySet().iterator().next();
            // Other plugins see this as a normal enchant. They can stop it, lower it or take something out, but not add to it.
            EnchantItemEvent event = new EnchantItemEvent(
                this.player, this.player.getOpenInventory(), this.table, item.asOne(), offer.cost, add, hint, add.get(hint), offer.slot
            );
            boolean allowed = event.callEvent();
            Map<Enchantment, Integer> result = this.listedOnly(offer, event.getEnchantsToAdd());
            if (!allowed || result.isEmpty()) {
                this.refuse("That item cannot be enchanted right now.");
                return;
            }

            if (!this.free()) {
                this.player.giveExpLevels(-offer.price());
                takeLapis(this.player, offer.price());
            }

            this.newOptions();
            this.apply(item, result);
            this.player.incrementStatistic(Statistic.ITEM_ENCHANTED);
            this.advancement();
            this.player.getWorld().playSound(this.table.getLocation().add(0.5, 0.5, 0.5), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0F, 1.0F);
            Map<String, Integer> added = new LinkedHashMap<>();
            result.forEach((enchantment, level) -> added.put(id(enchantment), level));
            Season3.msg(this.player, "Enchanted with " + describe(added, ", ") + ".");
            this.render();
        }

        /** The option is a promise: nothing it did not list, and no higher levels. */
        private Map<Enchantment, Integer> listedOnly(Offer offer, Map<Enchantment, Integer> wanted) {
            Map<Enchantment, Integer> result = new LinkedHashMap<>();
            Map<String, Integer> extra = new LinkedHashMap<>();
            wanted.forEach((enchantment, level) -> {
                Integer listed = offer.enchants.get(id(enchantment));
                if (listed == null) {
                    extra.put(id(enchantment), level);
                } else if (level > 0) {
                    result.put(enchantment, Math.min(level, listed));
                }
            });
            if (!extra.isEmpty()) {
                Set<String> plugins = new TreeSet<>();
                for (RegisteredListener listener : EnchantItemEvent.getHandlerList().getRegisteredListeners()) {
                    plugins.add(listener.getPlugin().getName());
                }

                EnchantTable.this.plugin.getLogger().warning(
                    "Another plugin tried to add " + describe(extra, ", ") + " to an enchanting table option that did not list it. "
                        + "It was left out. Plugins that watch enchanting: " + String.join(", ", plugins)
                );
            }

            return result;
        }

        private void apply(ItemStack item, Map<Enchantment, Integer> enchants) {
            PlayerInventory inventory = this.player.getInventory();
            if (!plainBook(item)) {
                enchants.forEach(item::addUnsafeEnchantment);
                if (enchants.getOrDefault(Enchantment.SHARPNESS, Integer.MAX_VALUE) < EnchantTable.this.sharpnessTarget()) {
                    ItemNormalizer.keepSharpness(item);
                }

                inventory.setItem(this.chosen, item);
                return;
            }

            ItemStack book = item.asOne().withType(Material.ENCHANTED_BOOK);
            EnchantmentStorageMeta meta = (EnchantmentStorageMeta)book.getItemMeta();
            enchants.forEach((enchantment, level) -> meta.addStoredEnchant(enchantment, level, true));
            book.setItemMeta(meta);
            if (item.getAmount() == 1) {
                inventory.setItem(this.chosen, book);
                return;
            }

            // Keep the rest of the stack chosen, ready for the next book.
            item.setAmount(item.getAmount() - 1);
            inventory.setItem(this.chosen, item);
            for (ItemStack left : inventory.addItem(book).values()) {
                this.player.getWorld().dropItem(this.player.getLocation(), left).setOwner(this.player.getUniqueId());
            }
        }

        private void advancement() {
            Advancement advancement = Bukkit.getAdvancement(NamespacedKey.minecraft("story/enchant_item"));
            if (advancement != null) {
                AdvancementProgress progress = this.player.getAdvancementProgress(advancement);
                List.copyOf(progress.getRemainingCriteria()).forEach(progress::awardCriteria);
            }
        }
    }
}
