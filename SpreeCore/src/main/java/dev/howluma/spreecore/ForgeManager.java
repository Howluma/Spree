package dev.howluma.spreecore;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

public final class ForgeManager implements Listener {
    private final SpreeCorePlugin plugin;

    ForgeManager(SpreeCorePlugin var1) {
        this.plugin = var1;
    }

    public boolean isForging(Player var1) {
        return false;
    }

    public boolean end(LegendaryType var1) {
        return false;
    }

    public boolean reset(LegendaryType var1) {
        return false;
    }

    public String status(LegendaryType var1) {
        return "SMPCore ritual altar";
    }

    public void tick() {
    }

    public void shutdown() {
    }

    public void registerRecipes() {
        Bukkit.removeRecipe(new NamespacedKey(this.plugin, "forge_tundra"));
        Bukkit.removeRecipe(new NamespacedKey(this.plugin, "forge_butcherer"));
        Bukkit.removeRecipe(new NamespacedKey(this.plugin, "forge_stormbreaker"));
        Bukkit.removeRecipe(new NamespacedKey(this.plugin, "forge_aquafier"));
    }
}
