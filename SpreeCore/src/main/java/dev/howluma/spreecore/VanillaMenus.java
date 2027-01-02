package dev.howluma.spreecore;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Menus use Minecraft's own background. The icons of the resource pack stay. */
final class VanillaMenus {
    static final String SETTING = "season3.custom-menu-backgrounds";
    private static final String DONE = "migrations.vanilla-menus";

    private VanillaMenus() {
    }

    /** Older versions saved the blue background as turned on. Turns it off once, so it can be turned on again. */
    static void migrate() {
        if (Season3.plugin instanceof JavaPlugin plugin && turnOff(plugin.getConfig())) {
            plugin.saveConfig();
        }
    }

    static boolean turnOff(FileConfiguration config) {
        if (config.getBoolean(DONE, false)) {
            return false;
        }

        config.set(SETTING, false);
        config.set(DONE, true);
        return true;
    }
}
