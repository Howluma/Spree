package dev.howluma.spreecore.trades;

import dev.howluma.spreecore.SpreeUpdate206;
import dev.howluma.spreecore.rules.SpreeRulesModule;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Villager.Profession;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public final class TradeMigrationPlan207 {
    static final NamespacedKey TRADE_ID = new NamespacedKey("trademanager", "custom_trade_id");
    static final NamespacedKey TRADE_LEVEL = new NamespacedKey("trademanager", "custom_trade_level");
    private static final String[] LEVELS = new String[]{"NOVICE", "APPRENTICE", "JOURNEYMAN", "EXPERT", "MASTER"};
    private static final String[] PROFESSIONS = new String[]{
        "Armorer",
        "Butcher",
        "Cartographer",
        "Cleric",
        "Farmer",
        "Fisherman",
        "Fletcher",
        "Leatherworker",
        "Librarian",
        "Mason",
        "Shepherd",
        "Toolsmith",
        "Weaponsmith"
    };
    private static final Pattern AMOUNT = Pattern.compile("(?:^|[,{])amount=(\\d+)(?=[,}])", 2);
    private static final Pattern SUFFIX = Pattern.compile(":(\\d+)$");
    private static final Pattern ENCHANT = Pattern.compile("([A-Z_]+)(?:\\([^)]*\\))?:(\\d+)(?:-\\d+)?");
    private static final Pattern RANGE = Pattern.compile("\\d+\\s*-\\s*\\d+");
    private final Map<String, List<TradeMigrationPlan207.Target>> targets = new LinkedHashMap<>();
    private final Map<String, List<Integer>> caps = new LinkedHashMap<>();
    private final List<String> problems = new ArrayList<>();
    private final Function<String, String> identity;
    private final List<String> disabledWorlds;

    private TradeMigrationPlan207(Function<String, String> var1, List<String> var2) {
        this.identity = var1;
        this.disabledWorlds = List.copyOf(var2);
    }

    public static TradeMigrationPlan207 load(TradeManagerBridge207 var0, TradeMigrationPlan207 previous) {
        TradeMigrationPlan207 var1 = new TradeMigrationPlan207(var0::identity, var0.list("General-Settings.Disabled-Worlds"));
        YamlConfiguration var2 = YamlConfiguration.loadConfiguration(var0.configPath().toFile());

        for (String var6 : PROFESSIONS) {
            String var7 = var6.toLowerCase(Locale.ROOT);
            String var8 = "Villager-Trades." + var6 + ".";
            ArrayList var9 = new ArrayList();
            ArrayList var10 = new ArrayList();

            for (String var14 : LEVELS) {
                String var15 = var8 + "Custom-Trades-Per-Level." + var14;
                int var16 = var2.getInt(var15, 2);

                try {
                    String var17 = var0.string(var15);
                    if (var17 != null) {
                        var16 = Integer.parseInt(var17.trim());
                    }
                } catch (RuntimeException var18) {
                }

                var10.add(Math.max(0, var16));
            }

            var1.caps.put(var7, List.copyOf(var10));
            String var20 = var0.string(var8 + "Custom-Trade-Selection-Mode");
            boolean var21 = "PERCENT".equalsIgnoreCase(var20);
            HashSet var22 = new HashSet();

            for (String var24 : var0.list(var8 + "Custom-Trades")) {
                try {
                    TradeMigrationPlan207.Target var25 = var1.stage(var24, var21, var0::parse);
                    if (!var22.add(var25.id)) {
                        throw new IllegalArgumentException("Duplicate custom-trade identity");
                    }

                    if (previous != null && previous.varies(var7, var25)) {
                        var25 = var25.asVarying();
                    }

                    var9.add(var25);
                } catch (RuntimeException var19) {
                    var1.problems.add(var6 + ": " + var24 + " (" + var19.getMessage() + ")");
                }
            }

            var1.targets.put(var7, List.copyOf(var9));
        }

        return var1;
    }

    private TradeMigrationPlan207.Target stage(String var1, boolean var2, Function<String, MerchantRecipe> var3) {
        String[] var4 = parts(var1);
        if (var4.length != 13 && var4.length != 15) {
            throw new IllegalArgumentException("Expected 13 or 15 fields");
        }

        int var5 = Arrays.asList(LEVELS).indexOf(upper(var4[6])) + 1;
        if (var5 == 0) {
            throw new IllegalArgumentException("Unknown trade level");
        }

        String var6 = this.identity.apply(var1);
        if (var6 != null && !var6.isBlank()) {
            MerchantRecipe var7 = Objects.requireNonNull((MerchantRecipe)var3.apply(var1), "No native recipe");
            ItemStack var8 = var7.getResult().clone();
            if (var8.getType().isAir()) {
                throw new IllegalArgumentException("Empty trade result");
            }

            fixAmount(var8, var4[2]);
            if (base(var4[0]).equals("NETHER_WART")
                && base(var4[2]).equals("CUSTOM_ITEM")
                && !Set.of("POTION", "SPLASH_POTION", "LINGERING_POTION").contains(var8.getType().name())) {
                throw new IllegalArgumentException("Potion definition did not resolve to a potion");
            }

            // Sell the potion that players may use, or the item rules and this plan would keep changing each other's offer.
            SpreeRulesModule rules = SpreeUpdate206.rules();
            if (rules != null) {
                rules.normalizer().normalizeInvisibility(var8);
            }

            ItemMeta var9 = var8.getItemMeta();
            if (var9 == null) {
                throw new IllegalArgumentException("Trade result cannot store identity");
            }

            PersistentDataContainer var10 = var9.getPersistentDataContainer();
            String var11 = var10.get(TRADE_ID, PersistentDataType.STRING);
            if (var11 != null && !var11.equals(var6)) {
                throw new IllegalArgumentException("Native trade identity mismatch");
            }

            var10.set(TRADE_ID, PersistentDataType.STRING, var6);
            var10.set(TRADE_LEVEL, PersistentDataType.STRING, LEVELS[var5 - 1]);
            var8.setItemMeta(var9);
            MerchantRecipe var12 = MerchantRecipeCopies207.withResult(var7, var8);
            ArrayList var13 = new ArrayList();

            for (ItemStack var15 : var7.getIngredients()) {
                var13.add(var15.clone());
            }

            int var18 = "EMPTY_SLOT".equals(upper(var4[1])) ? 1 : 2;
            if (var13.size() != var18) {
                throw new IllegalArgumentException("Invalid ingredient count");
            }

            for (int var19 = 0; var19 < var13.size(); var19++) {
                fixAmount((ItemStack)var13.get(var19), var4[var19]);
            }

            var12.setIngredients(var13);
            if (var12.getMaxUses() < 1) {
                throw new IllegalArgumentException("Invalid stock limit");
            }

            boolean var20 = var2
                && Double.parseDouble(var4[3].replace("%", "").trim()) == 100.0
                && upper(var4[10]).equals("ALL")
                && upper(var4[11]).equals("ANY")
                && upper(var4[12]).equals("ANY");
            boolean var16 = true;

            for (int var17 = 0; var17 < 3; var17++) {
                if (RANGE.matcher(var4[var17]).find() || var4[var17].contains("(") && !onlyCertainEnchants(var4[var17])) {
                    var16 = false;
                }
            }

            // TradeManager can build another item each time it reads the same rule. Such an offer has no single right result.
            MerchantRecipe again = Objects.requireNonNull((MerchantRecipe)var3.apply(var1), "No native recipe");
            boolean varies = !again.getResult().equals(var7.getResult());
            if (!again.getIngredients().equals(var7.getIngredients())) {
                var16 = false;
            }

            return new TradeMigrationPlan207.Target(var1, var6, var5, var20, var16, varies, var12);
        } else {
            throw new IllegalArgumentException("No native trade identity");
        }
    }

    private static boolean onlyCertainEnchants(String var0) {
        Matcher var1 = Pattern.compile("\\(([^)]+)\\)").matcher(var0);

        while (var1.find()) {
            if (!var1.group(1).equals("100%")) {
                return false;
            }
        }

        return true;
    }

    private static void fixAmount(ItemStack var0, String var1) {
        String var2 = var1.trim();
        String var3 = base(var2);
        if (!var3.equals("CUSTOM_ITEM") && !var3.equals("MONEY") && !var3.equals("EMPTY_SLOT")) {
            if (!var0.getType().name().equals(var3)) {
                throw new IllegalArgumentException("Native item does not match " + var3);
            }

            if (!var2.toLowerCase(Locale.ROOT).matches(".*amount\\s*=\\s*\\d+\\s*-\\s*\\d+.*")) {
                Matcher var4 = AMOUNT.matcher(var2);
                Matcher var5 = SUFFIX.matcher(var2);
                int var6 = var4.find() ? Integer.parseInt(var4.group(1)) : (var5.find() ? Integer.parseInt(var5.group(1)) : -1);
                if (var6 != -1) {
                    if (var6 < 1 || var6 > var0.getMaxStackSize()) {
                        throw new IllegalArgumentException("Invalid stack size " + var6 + " for " + var3);
                    }

                    var0.setAmount(var6);
                }
            }
        }
    }

    public boolean handles(Profession var1) {
        return var1 != null && this.targets.containsKey(var1.getKey().getKey());
    }

    /** Whether this is a configured offer that reconcile keeps as configured, so nothing else may change its price or result. */
    public boolean manages(Villager villager, MerchantRecipe offer) {
        List<Target> known = this.targets.get(villager.getProfession().getKey().getKey());
        String id = known == null || known.isEmpty() ? null : tag(offer.getResult(), TRADE_ID);
        return id != null
            && known.stream().anyMatch(target -> target.stable && target.level <= villager.getVillagerLevel() && target.id.equals(id));
    }

    private boolean varies(String profession, TradeMigrationPlan207.Target now) {
        return this.targets.getOrDefault(profession, List.of()).stream().anyMatch(old -> old.varies && old.rule.equals(now.rule));
    }

    public List<String> problems() {
        return List.copyOf(this.problems);
    }

    public boolean sameConfiguration(TradeMigrationPlan207 var1) {
        if (var1 != null
            && this.caps.equals(var1.caps)
            && this.disabledWorlds.equals(var1.disabledWorlds)
            && this.problems.equals(var1.problems)
            && this.targets.keySet().equals(var1.targets.keySet())) {
            for (String var3 : this.targets.keySet()) {
                List var4 = this.targets.get(var3);
                List var5 = var1.targets.get(var3);
                if (var4.size() != var5.size()) {
                    return false;
                }

                for (int var6 = 0; var6 < var4.size(); var6++) {
                    TradeMigrationPlan207.Target var7 = (TradeMigrationPlan207.Target)var4.get(var6);
                    TradeMigrationPlan207.Target var8 = (TradeMigrationPlan207.Target)var5.get(var6);
                    if (!var7.rule.equals(var8.rule)
                        || !var7.id.equals(var8.id)
                        || var7.guaranteed != var8.guaranteed
                        || var7.stable != var8.stable
                        || var7.varies != var8.varies
                        || var7.stable && !sameRecipe(var7.prototype, updated(var7.prototype, var8, true))) {
                        return false;
                    }
                }
            }

            return true;
        } else {
            return false;
        }
    }

    public TradeMigrationPlan207.Change reconcile(Villager var1) {
        List<MerchantRecipe> var2 = var1.getRecipes();
        String var3 = var1.getProfession().getKey().getKey();
        List<Target> var4 = this.targets.get(var3);
        if (var4 != null && !var4.isEmpty() && var1.getVillagerLevel() >= 1 && !var2.isEmpty()) {
            int var5 = Math.min(LEVELS.length, var1.getVillagerLevel());
            PersistentDataContainer var6 = var1.getPersistentDataContainer();
            HashMap var7 = new HashMap();
            HashMap var8 = new HashMap();

            for (TradeMigrationPlan207.Target var10 : var4) {
                if (var10.level <= var5) {
                    var7.put(var10.id, var10);
                }
            }

            LinkedHashMap<NamespacedKey, List<String>> var25 = new LinkedHashMap<>();
            LinkedHashMap<NamespacedKey, String> var26 = new LinkedHashMap<>();
            LinkedHashMap var11 = new LinkedHashMap();

            for (int var12 = 0; var12 < var5; var12++) {
                NamespacedKey var13 = selectionKey(var3, LEVELS[var12].toLowerCase(Locale.ROOT));
                String var14 = var6.get(var13, PersistentDataType.STRING);
                var26.put(var13, var14);
                ArrayList<String> var15 = new ArrayList<>();
                if (var14 != null && !var14.isBlank()) {
                    for (String var19 : var14.split("\\R")) {
                        if (!var19.isBlank()) {
                            try {
                                String var20 = this.identity.apply(var19);
                                TradeMigrationPlan207.Target var21 = (TradeMigrationPlan207.Target)var7.get(var20);
                                if (var21 == null) {
                                    var21 = historical(var19, var4, var12 + 1);
                                }

                                if (var21 != null) {
                                    var8.putIfAbsent(var20, var21);
                                    copyCooldown(var6, var11, var20, var21.id);
                                    var19 = var21.rule;
                                }
                            } catch (RuntimeException var24) {
                            }

                            if (!var15.contains(var19)) {
                                var15.add(var19);
                            }
                        }
                    }
                }

                var25.put(var13, var15);
            }

            ArrayList var27 = new ArrayList();
            HashSet var28 = new HashSet();
            int var29 = 0;
            int var30 = 0;

            for (MerchantRecipe var34 : var2) {
                String var36 = tag(var34.getResult(), TRADE_ID);
                TradeMigrationPlan207.Target var38 = var36 == null
                    ? untagged(var34, var4, var5)
                    : (TradeMigrationPlan207.Target)var7.get(var36);
                if (var38 == null && var36 != null) {
                    var38 = (TradeMigrationPlan207.Target)var8.get(var36);
                }

                if (var38 == null && var36 != null) {
                    var38 = taggedByShape(var34, var4, var5);
                }

                if (var38 != null && var38.level <= var5) {
                    var28.add(var38.id);
                    if (var36 != null) {
                        copyCooldown(var6, var11, var36, var38.id);
                    }

                    remember(var25, var3, var38);
                    if (!var38.stable && Objects.equals(var36, var38.id)) {
                        var27.add(var34);
                    } else {
                        MerchantRecipe var41 = updated(var34, var38, Objects.equals(var36, var38.id));
                        if (sameRecipe(var34, var41)) {
                            var27.add(var34);
                        } else {
                            var27.add(var41);
                            var29++;
                        }
                    }
                } else {
                    var27.add(var34);
                }
            }

            for (int var32 = 1; var32 <= var5; var32++) {
                NamespacedKey var35 = selectionKey(var3, LEVELS[var32 - 1].toLowerCase(Locale.ROOT));
                List<String> var37 = var25.get(var35);

                for (String var42 : new ArrayList<>(var37)) {
                    TradeMigrationPlan207.Target var44 = null;

                    try {
                        var44 = (TradeMigrationPlan207.Target)var7.get(this.identity.apply(var42));
                    } catch (RuntimeException var23) {
                    }

                    if (var44 != null && var44.level == var32 && var28.add(var44.id)) {
                        var27.add(MerchantRecipeCopies207.copy(var44.prototype));
                        var30++;
                    }
                }

                int var40 = this.caps.get(var3).get(var32 - 1);
                int var43 = 0;

                for (TradeMigrationPlan207.Target var22 : var4) {
                    if (var22.level == var32 && var28.contains(var22.id)) {
                        var43++;
                    }
                }

                for (TradeMigrationPlan207.Target var47 : var4) {
                    if (var47.level == var32 && var47.guaranteed && var43 < var40 && var28.add(var47.id)) {
                        var27.add(MerchantRecipeCopies207.copy(var47.prototype));
                        remember(var25, var3, var47);
                        var30++;
                        var43++;
                    }
                }
            }

            LinkedHashMap var33 = new LinkedHashMap();
            var25.forEach((var2x, var3x) -> {
                String var4x = String.join("\n", var3x);
                if (!var4x.isEmpty() && !Objects.equals(var26.get(var2x), var4x)) {
                    var33.put(var2x, var4x);
                }
            });
            return new TradeMigrationPlan207.Change(var27, var33, var11, var29, var30);
        } else {
            return new TradeMigrationPlan207.Change(var2, Map.of(), Map.of(), 0, 0);
        }
    }

    private static void remember(Map<NamespacedKey, List<String>> var0, String var1, TradeMigrationPlan207.Target var2) {
        List var3 = (List)var0.get(selectionKey(var1, LEVELS[var2.level - 1].toLowerCase(Locale.ROOT)));
        if (var3 != null && !var3.contains(var2.rule)) {
            var3.add(var2.rule);
        }
    }

    private static TradeMigrationPlan207.Target historical(String var0, List<TradeMigrationPlan207.Target> var1, int var2) {
        String[] var3 = parts(var0);
        if (var3.length < 7) {
            return null;
        }

        String var4 = signature(var3, true);
        String var5 = signature(var3, false);
        List var6 = var1.stream()
            .filter(var2x -> var2x.level == var2 && signature(parts(var2x.rule), true).equals(var4))
            .toList();
        if (var6.size() == 1) {
            return (TradeMigrationPlan207.Target)var6.getFirst();
        }

        if (var6.size() > 1) {
            return null;
        }

        var6 = var1.stream().filter(var2x -> var2x.level == var2 && signature(parts(var2x.rule), false).equals(var5)).toList();
        return var6.size() == 1 ? (TradeMigrationPlan207.Target)var6.getFirst() : null;
    }

    private static String signature(String[] var0, boolean var1) {
        String var2 = base(var0[0]) + "|" + base(var0[1]) + "|" + base(var0[2]);
        if (!var1) {
            return var2;
        }

        Matcher var3 = ENCHANT.matcher(upper(var0[2]));
        TreeSet var4 = new TreeSet();
        int var5 = var0[2].toLowerCase(Locale.ROOT).indexOf("enchants=");
        if (var5 >= 0) {
            var3 = ENCHANT.matcher(upper(var0[2].substring(var5)));

            while (var3.find()) {
                var4.add(var3.group(1));
            }
        }

        return var2 + "|" + String.join(",", var4);
    }

    private static TradeMigrationPlan207.Target taggedByShape(
        MerchantRecipe var0, List<TradeMigrationPlan207.Target> var1, int var2
    ) {
        List<Target> var3 = var1.stream()
            .filter(
                var2x -> var2x.level <= var2
                    && var2x.prototype.getResult().getType() == var0.getResult().getType()
                    && var2x.prototype
                        .getIngredients()
                        .stream()
                        .map(ItemStack::getType)
                        .toList()
                        .equals(var0.getIngredients().stream().map(ItemStack::getType).toList())
            )
            .toList();
        if (var3.size() == 1) {
            return (TradeMigrationPlan207.Target)var3.getFirst();
        }

        if (var3.size() > 1) {
            Set var4 = var0.getResult().getEnchantments().keySet();
            var3 = var3.stream().filter(var1x -> var1x.prototype.getResult().getEnchantments().keySet().equals(var4)).toList();
        }

        return var3.size() == 1 ? (TradeMigrationPlan207.Target)var3.getFirst() : null;
    }

    private static TradeMigrationPlan207.Target untagged(MerchantRecipe var0, List<TradeMigrationPlan207.Target> var1, int var2) {
        if (var0.getIngredients().size() != 2) {
            return null;
        } else {
            String var3 = var0.getIngredients().get(0).getType().name();
            String var4 = var0.getIngredients().get(1).getType().name();
            String var5 = var0.getResult().getType().name();
            if (var3.equals("NETHER_WART")
                || var3.equals("WIND_CHARGE") && var4.equals("FEATHER")
                || var3.equals(var5) && var4.equals("EMERALD")) {
                List var6 = var1.stream()
                    .filter(
                        var2x -> var2x.level <= var2
                            && var2x.prototype.getIngredients().size() == 2
                            && var2x.prototype.getResult().getType() == var0.getResult().getType()
                            && var2x.prototype.getIngredients().get(0).getType() == var0.getIngredients().get(0).getType()
                            && var2x.prototype.getIngredients().get(1).getType() == var0.getIngredients().get(1).getType()
                    )
                    .toList();
                return var6.size() == 1 ? (TradeMigrationPlan207.Target)var6.getFirst() : null;
            } else {
                return null;
            }
        }
    }

    /** The offer as configured. It keeps a larger stock, because other plugins give endless stock and that is not a wrong trade. */
    private static MerchantRecipe updated(MerchantRecipe var0, TradeMigrationPlan207.Target target, boolean sameTrade) {
        MerchantRecipe var1 = target.prototype;
        int stock = Math.max(var0.getMaxUses(), var1.getMaxUses());
        MerchantRecipe var2 = new MerchantRecipe(
            (target.varies && sameTrade ? var0 : var1).getResult().clone(),
            Math.min(var0.getUses(), stock),
            stock,
            var1.hasExperienceReward(),
            var1.getVillagerExperience(),
            var1.getPriceMultiplier(),
            var0.getDemand(),
            var0.getSpecialPrice(),
            var1.shouldIgnoreDiscounts()
        );
        var2.setIngredients(var1.getIngredients().stream().map(ItemStack::clone).toList());
        return var2;
    }

    private static boolean sameRecipe(MerchantRecipe var0, MerchantRecipe var1) {
        return var0.getResult().equals(var1.getResult())
            && var0.getIngredients().equals(var1.getIngredients())
            && var0.getUses() == var1.getUses()
            && var0.getMaxUses() == var1.getMaxUses()
            && var0.hasExperienceReward() == var1.hasExperienceReward()
            && var0.getVillagerExperience() == var1.getVillagerExperience()
            && Float.compare(var0.getPriceMultiplier(), var1.getPriceMultiplier()) == 0
            && var0.getDemand() == var1.getDemand()
            && var0.getSpecialPrice() == var1.getSpecialPrice()
            && var0.shouldIgnoreDiscounts() == var1.shouldIgnoreDiscounts();
    }

    private static void copyCooldown(PersistentDataContainer var0, Map<NamespacedKey, Long> var1, String var2, String var3) {
        if (var2 != null && !var2.equals(var3)) {
            Long var4 = var0.get(cooldownKey(var2), PersistentDataType.LONG);
            if (var4 != null) {
                NamespacedKey var5 = cooldownKey(var3);
                Long var6 = var1.getOrDefault(var5, var0.get(var5, PersistentDataType.LONG));
                if (var6 == null || var4 > var6) {
                    var1.put(var5, var4);
                }
            }
        }
    }

    static NamespacedKey cooldownKey(String var0) {
        try {
            return new NamespacedKey(
                "trademanager",
                "trademanager_tradecooldown_"
                    + HexFormat.of()
                        .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                .digest(("CUSTOM|TRADE=" + var0).getBytes(StandardCharsets.UTF_8))
                        )
                        .substring(0, 32)
            );
        } catch (Exception var2) {
            throw new IllegalStateException(var2);
        }
    }

    static NamespacedKey selectionKey(String var0, String var1) {
        return new NamespacedKey("trademanager", "custom_trades_" + var0 + "_" + var1);
    }

    private static String tag(ItemStack var0, NamespacedKey var1) {
        ItemMeta var2 = var0.getItemMeta();
        return var2 == null ? null : var2.getPersistentDataContainer().get(var1, PersistentDataType.STRING);
    }

    private static String[] parts(String var0) {
        return var0.split("->", -1);
    }

    private static String upper(String var0) {
        return var0.trim().toUpperCase(Locale.ROOT);
    }

    private static String base(String var0) {
        return upper(var0).split("[{: ]", 2)[0];
    }

    public record Change(
        List<MerchantRecipe> recipes,
        Map<NamespacedKey, String> selections,
        Map<NamespacedKey, Long> cooldowns,
        int replaced,
        int added
    ) {
        public Change(
            List<MerchantRecipe> recipes,
            Map<NamespacedKey, String> selections,
            Map<NamespacedKey, Long> cooldowns,
            int replaced,
            int added
        ) {
            recipes = List.copyOf(recipes);
            selections = Map.copyOf(selections);
            cooldowns = Map.copyOf(cooldowns);
            if (replaced >= 0 && added >= 0) {
                this.recipes = recipes;
                this.selections = selections;
                this.cooldowns = cooldowns;
                this.replaced = replaced;
                this.added = added;
            } else {
                throw new IllegalArgumentException("Negative migration count");
            }
        }

        public boolean changed() {
            return this.replaced > 0 || this.added > 0 || !this.selections.isEmpty() || !this.cooldowns.isEmpty();
        }
    }

    private record Target(
        String rule, String id, int level, boolean guaranteed, boolean stable, boolean varies, MerchantRecipe prototype
    ) {
        TradeMigrationPlan207.Target asVarying() {
            return this.varies
                ? this
                : new TradeMigrationPlan207.Target(this.rule, this.id, this.level, this.guaranteed, this.stable, true, this.prototype);
        }
    }
}
