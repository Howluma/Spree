package dev.howluma.spreecore;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;

/** Death's Defiance and Resurrection, the two Talents for players with Undying. */
final class TotemTalents {
    private TotemTalents() {
    }

    static void resurrect(EntityResurrectEvent event) {
        Player player = (Player)event.getEntity();
        // Without a totem in a hand the event starts out cancelled.
        if (event.isCancelled() && event.getHand() == null) {
            PlayerInventory inventory = player.getInventory();
            int slot = inventory.first(Material.TOTEM_OF_UNDYING);
            if (slot >= 0 && Season3.proc(player, "deaths_defiance", 60)) {
                ItemStack totem = inventory.getItem(slot);
                inventory.setItem(slot, totem.getAmount() == 1 ? null : totem.asQuantity(totem.getAmount() - 1));
                event.setCancelled(false);
            }
        }

        if (!event.isCancelled() && Season3.proc(player, "resurrection", 60)) {
            List<PotionEffect> kept = AbilityBalance.intValue("resurrection.retain") == 1
                ? player.getActivePotionEffects().stream().filter(Season3::goodEffect).toList()
                : List.of();
            // The totem sets the health and clears all effects after this event.
            Bukkit.getScheduler().runTask((JavaPlugin)Season3.plugin, () -> {
                if (!player.isDead()) {
                    double full = player.getAttribute(Attribute.MAX_HEALTH).getValue();
                    player.setHealth(Math.min(full, Math.max(player.getHealth(), full * AbilityBalance.v("resurrection.percent") / 100.0)));
                    kept.forEach(player::addPotionEffect);
                }
            });
        }
    }
}
