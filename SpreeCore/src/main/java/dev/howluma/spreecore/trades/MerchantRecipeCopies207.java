package dev.howluma.spreecore.trades;

import java.util.Objects;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;

public final class MerchantRecipeCopies207 {
    private MerchantRecipeCopies207() {
    }

    public static MerchantRecipe withResult(MerchantRecipe original, ItemStack result) {
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(result, "result");
        MerchantRecipe copy = new MerchantRecipe(
            result.clone(),
            original.getUses(),
            original.getMaxUses(),
            original.hasExperienceReward(),
            original.getVillagerExperience(),
            original.getPriceMultiplier(),
            original.getDemand(),
            original.getSpecialPrice(),
            original.shouldIgnoreDiscounts()
        );
        copy.setIngredients(original.getIngredients().stream().map(ItemStack::clone).toList());
        return copy;
    }

    public static MerchantRecipe copy(MerchantRecipe original) {
        Objects.requireNonNull(original, "original");
        return withResult(original, original.getResult());
    }
}
