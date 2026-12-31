package dev.howluma.spreecore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Keeps ability descriptions in step with the admin settings, also in menus that players already have open. */
final class AbilityText {
    /** config.yml settings that are the starting value of a balance setting. */
    private static final Map<String, String> CONFIG = Map.of(
        "privileges.enchanted-apple-max-effect-seconds", "forbidden_fruit.duration",
        "privileges.enchanted-apple-cooldown-seconds", "forbidden_fruit.cooldown",
        "combat.mace.slam-cooldown-seconds", "mace_wielder.cooldown",
        "talents.flame-rod.contact-tolerance", "flame_rod.tolerance",
        "talents.flame-rod.ignite-players", "flame_rod.players",
        "talents.flame-rod.tnt-fuse-ticks", "flame_rod.fuse",
        "talents.flame-rod.player-fire-seconds", "flame_rod.duration",
        "talents.flame-rod.max-ignitions-per-cast", "flame_rod.ignitions"
    );
    private static final Map<String, List<String>> shown = new HashMap<>();

    private AbilityText() {
    }

    /** An admin saved this config.yml setting. The newest change wins over an older value from the balance menu. */
    static void configSaved(String path) {
        String field = CONFIG.get(path);
        if (field != null) {
            SeasonTalentBalance.forget(field);
            AbilityBalance.refreshAll();
        }
    }

    /** Rewrites the descriptions that changed in every open menu. */
    static void changed() {
        Map<List<String>, List<String>> updates = new HashMap<>();
        for (SeasonProgress.Option option : SeasonProgress.OPTIONS.values()) {
            List<String> now = SeasonUI.effectLines(option);
            List<String> before = shown.put(option.id(), now);
            if (before != null && !before.equals(now)) {
                updates.put(before.stream().map(AbilityText::plain).toList(), now);
            }
        }

        if (!updates.isEmpty()) {
            for (Season3.Menu menu : Season3.menus.values()) {
                Inventory inventory = (Inventory)menu.inventory();
                for (int slot = 0; slot < inventory.getSize(); slot++) {
                    ItemStack item = inventory.getItem(slot);
                    if (item != null && rewrite(item, updates)) {
                        inventory.setItem(slot, item);
                    }
                }
            }
        }
    }

    private static boolean rewrite(ItemStack item, Map<List<String>, List<String>> updates) {
        ItemMeta meta = item.getItemMeta();
        List<Component> lore = meta == null ? null : meta.lore();
        if (lore == null) {
            return false;
        }

        List<String> lines = lore.stream().map(line -> PlainTextComponentSerializer.plainText().serialize(line)).toList();
        for (var update : updates.entrySet()) {
            int at = java.util.Collections.indexOfSubList(lines, update.getKey());
            if (at >= 0) {
                List<Component> result = new ArrayList<>(lore.subList(0, at));
                update.getValue().forEach(line -> result.add((Component)SeasonUI.component(line)));
                result.addAll(lore.subList(at + update.getKey().size(), lore.size()));
                meta.lore(result);
                item.setItemMeta(meta);
                return true;
            }
        }

        return false;
    }

    private static String plain(String line) {
        return line.replaceAll("§.", "");
    }
}
