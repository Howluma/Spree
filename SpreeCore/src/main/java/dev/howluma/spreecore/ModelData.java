package dev.howluma.spreecore;

import dev.howluma.spreecore.expansion.UnifiedLegendaryLore;
import java.util.List;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;

public final class ModelData {
    private final SpreeCorePlugin plugin;

    ModelData(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean legendary(ItemMeta meta, LegendaryType type) {
        return this.apply(meta, type.id, 721001 + type.ordinal());
    }

    public boolean token(ItemMeta meta) {
        return this.apply(meta, "token", 721050);
    }

    public boolean sigil(ItemMeta meta) {
        return this.apply(meta, "fate-sigil", 721051);
    }

    public int id(String name, int fallback) {
        return this.plugin.getConfig().getInt("resource-pack.models." + name, fallback);
    }

    private boolean apply(ItemMeta meta, String name, int fallback) {
        LegendaryCopperBridge.decorateMeta(meta, name);
        boolean resetItemModel = meta.hasItemModel();
        if (resetItemModel) {
            meta.setItemModel(null);
        }

        CustomModelDataComponent component = meta.getCustomModelDataComponent();
        List<Float> floats = component.getFloats();
        float target = this.id(name, fallback);
        if (!this.plugin.getConfig().getBoolean("resource-pack.enabled", true)) {
            if (floats.size() == 1 && floats.get(0) >= 721000.0F && floats.get(0) <= 721999.0F) {
                component.setFloats(List.of());
                meta.setCustomModelDataComponent(component);
                UnifiedLegendaryLore.decorateNativeModel(meta, name);
                return true;
            } else {
                UnifiedLegendaryLore.decorateNativeModel(meta, name);
                return resetItemModel;
            }
        } else if (floats.size() == 1 && floats.get(0) == target) {
            UnifiedLegendaryLore.decorateNativeModel(meta, name);
            return resetItemModel;
        } else {
            component.setFloats(List.of(target));
            meta.setCustomModelDataComponent(component);
            UnifiedLegendaryLore.decorateNativeModel(meta, name);
            return true;
        }
    }
}
