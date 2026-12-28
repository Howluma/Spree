package dev.howluma.spreecore.rules;

import dev.howluma.spreecore.SpreeUpdate206;
import dev.howluma.spreecore.trades.MerchantRecipeCopies207;
import dev.howluma.spreecore.trades.TradeManagerSync207;
import io.papermc.paper.event.player.PlayerTradeEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.GameMode;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Villager;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;

public final class MerchantRules208 {
    private static final int STOCK = 999999;

    private MerchantRules208() {
    }

    public static int normalizeBeforeOpen(Merchant var0, HumanEntity var1, ItemNormalizer var2) {
        Objects.requireNonNull(var0, "merchant");
        Objects.requireNonNull(var1, "openingTrader");
        HumanEntity var3 = var0.getTrader();
        if (var3 != null && !var3.getUniqueId().equals(var1.getUniqueId())) {
            return 0;
        }

        boolean var4 = var0 instanceof AbstractVillager;
        List<MerchantRecipe> var5 = var0.getRecipes();
        ArrayList var6 = new ArrayList(var5.size());
        int var7 = 0;

        for (MerchantRecipe var9 : var5) {
            MerchantRecipe var10 = managed(var0, var9) ? freshStock(var9) : normalize(var9, var4, var2);
            var6.add(var10);
            if (var10 != var9) {
                var7++;
            }
        }

        if (var7 > 0) {
            var0.setRecipes(var6);
        }

        return var7;
    }

    /** Configured trades keep their price and result. Changing them here made TradeManagerSync207 convert the villager on every visit. */
    private static boolean managed(Object merchant, MerchantRecipe offer) {
        TradeManagerSync207 trades = SpreeUpdate206.trades();
        return trades != null && merchant instanceof Villager villager && trades.manages(villager, offer);
    }

    private static MerchantRecipe freshStock(MerchantRecipe offer) {
        if (offer.getUses() == 0 && offer.getDemand() == 0 && offer.getSpecialPrice() == 0) {
            return offer;
        }

        MerchantRecipe fresh = MerchantRecipeCopies207.copy(offer);
        fresh.setUses(0);
        fresh.setDemand(0);
        fresh.setSpecialPrice(0);
        return fresh;
    }

    private static MerchantRecipe normalize(MerchantRecipe var0, boolean var1, ItemNormalizer var2) {
        ItemStack var3 = var0.getResult().clone();
        boolean var4 = var2 != null && var2.normalize(var3);
        List<ItemStack> var5 = var0.getIngredients();
        boolean var6 = !var5.isEmpty() && var5.size() <= 2;

        for (ItemStack var8 : var5) {
            if (var8 == null || var8.getType().isAir() || var8.getAmount() <= 0) {
                var6 = false;
                break;
            }
        }

        boolean var14 = var1 && var6;
        boolean var15 = var14
            && (
                var0.getMaxUses() != 999999
                    || var0.getUses() != 0
                    || var0.getPriceMultiplier() != 0.0F
                    || var0.getDemand() != 0
                    || var0.getSpecialPrice() != 0
                    || !var0.shouldIgnoreDiscounts()
            );
        if (var14) {
            for (ItemStack var10 : var5) {
                if (var10.getAmount() != 1) {
                    var15 = true;
                }
            }
        }

        if (!var4 && !var15) {
            return var0;
        }

        if (!var14) {
            return MerchantRecipeCopies207.withResult(var0, var3);
        }

        MerchantRecipe var16 = new MerchantRecipe(
            var3, 0, 999999, var0.hasExperienceReward(), var0.getVillagerExperience(), 0.0F, 0, 0, true
        );
        ArrayList var17 = new ArrayList(var5.size());

        for (ItemStack var12 : var5) {
            ItemStack var13 = var12.clone();
            var13.setAmount(1);
            var17.add(var13);
        }

        var16.setIngredients(var17);
        return var16;
    }

    public static void open(InventoryOpenEvent var0, ItemNormalizer var1) {
        if (!var0.isCancelled() && var0.getInventory() instanceof MerchantInventory var2) {
            HumanEntity var6 = var0.getPlayer();
            Merchant var4 = var2.getMerchant();
            boolean var5 = var6.getGameMode() == GameMode.CREATIVE;
            if (!var5 || var4 instanceof AbstractVillager) {
                normalizeBeforeOpen(var4, var6, var5 ? null : var1);
            }
        }
    }

    public static void acquire(VillagerAcquireTradeEvent var0) {
        if (!var0.isCancelled() && !managed(var0.getEntity(), var0.getRecipe())) {
            MerchantRecipe var1 = var0.getRecipe();
            MerchantRecipe var2 = normalize(var1, true, null);
            if (var2 != var1) {
                var0.setRecipe(var2);
            }
        }
    }

    public static void purchase(PlayerTradeEvent var0) {
        if (!var0.isCancelled()) {
            var0.setIncreaseTradeUses(false);
        }
    }
}
