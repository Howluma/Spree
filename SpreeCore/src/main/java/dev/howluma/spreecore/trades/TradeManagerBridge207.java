package dev.howluma.spreecore.trades;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.plugin.Plugin;

public final class TradeManagerBridge207 {
    private static final String MAIN_CLASS = "me.cantbejohn.tradeManager.TradeManager";
    private static final String UTIL_CLASS = "me.cantbejohn.tradeManager.F.C";
    private static final String WEAPONSMITH_RULES = "Villager-Trades.Weaponsmith.Custom-Trades";
    private static final String CLERIC_RULES = "Villager-Trades.Cleric.Custom-Trades";
    private static final String WEAPONSMITH_MODE = "Villager-Trades.Weaponsmith.Custom-Trade-Selection-Mode";
    private static final String CLERIC_MODE = "Villager-Trades.Cleric.Custom-Trade-Selection-Mode";
    private static final String DISABLED_WORLDS = "General-Settings.Disabled-Worlds";
    private final Plugin plugin;
    private final Field settingsField;
    private final Method settingsList;
    private final Method settingsBoolean;
    private final Method settingsString;
    private final Method nativeParse;
    private final Method nativeIdentity;
    private final Method nativeExclusion;
    private final boolean conditional;
    private final Path dataFolder;
    private final Path configPath;

    public TradeManagerBridge207(Plugin tradeManager) throws ReflectiveOperationException {
        this.plugin = Objects.requireNonNull(tradeManager, "tradeManager");
        if (!"TradeManager".equals(this.plugin.getName())) {
            throw new ReflectiveOperationException("Expected TradeManager, found " + this.plugin.getName());
        }

        if (!"2.0.2".equals(this.plugin.getDescription().getVersion())) {
            throw new ReflectiveOperationException(
                "Existing-villager migration supports TradeManager 2.0.2; found " + this.plugin.getDescription().getVersion()
            );
        }

        if (!this.plugin.isEnabled()) {
            throw new ReflectiveOperationException("TradeManager must be enabled before migration");
        }

        ClassLoader loader = this.plugin.getClass().getClassLoader();
        Class<?> main = Class.forName("me.cantbejohn.tradeManager.TradeManager", false, loader);
        if (!main.isInstance(this.plugin)) {
            throw new ReflectiveOperationException("TradeManager has an unsupported main class");
        }

        Class<?> utility = Class.forName("me.cantbejohn.tradeManager.F.C", false, loader);
        this.settingsField = main.getField("Settings");
        if (!Modifier.isStatic(this.settingsField.getModifiers())) {
            throw new ReflectiveOperationException("TradeManager.Settings is not static");
        }

        Class<?> settingsType = this.settingsField.getType();
        this.settingsList = instanceMethod(settingsType, "C", List.class, String.class);
        this.settingsBoolean = instanceMethod(settingsType, "B", Boolean.class, String.class);
        this.settingsString = instanceMethod(settingsType, "D", String.class, String.class);
        this.nativeParse = staticMethod(utility, "t", MerchantRecipe.class, String.class);
        this.nativeIdentity = staticMethod(utility, "H", String.class, String.class);
        this.nativeExclusion = staticMethod(utility, "A", boolean.class, Entity.class);
        this.conditional = conditional(utility);
        this.dataFolder = this.plugin.getDataFolder().toPath().toAbsolutePath().normalize();
        Field configFileField = main.getField("MAIN_CONFIG_FILE");
        if (Modifier.isStatic(configFileField.getModifiers()) && configFileField.getType() == String.class) {
            String configFile = (String)configFileField.get(null);
            if (configFile != null && !configFile.isBlank()) {
                this.configPath = this.dataFolder.resolve(configFile).normalize();
                if (!this.configPath.startsWith(this.dataFolder)) {
                    throw new ReflectiveOperationException("TradeManager main config is outside its data folder");
                }

                if (this.settingsField.get(null) == null) {
                    throw new ReflectiveOperationException("TradeManager live settings are unavailable");
                }
            } else {
                throw new ReflectiveOperationException("TradeManager main config filename is unavailable");
            }
        } else {
            throw new ReflectiveOperationException("Unsupported TradeManager main config field");
        }
    }

    /** Only the premium edition looks at a trade's biome, weather and time. The free one offers such a trade everywhere. */
    private static boolean conditional(Class<?> utility) {
        try {
            return utility.getField("H").getBoolean(null);
        } catch (ReflectiveOperationException | IllegalArgumentException unknown) {
            return true;
        }
    }

    public boolean conditional() {
        return this.conditional;
    }

    public TradeManagerBridge207.Snapshot snapshot() {
        this.requireEnabled();
        Object settings = this.liveSettings();
        return new TradeManagerBridge207.Snapshot(
            this.list(settings, "Villager-Trades.Weaponsmith.Custom-Trades"),
            this.list(settings, "Villager-Trades.Cleric.Custom-Trades"),
            new LinkedHashSet<>(this.list(settings, "General-Settings.Disabled-Worlds")),
            this.configPath,
            this.string(settings, "Villager-Trades.Weaponsmith.Custom-Trade-Selection-Mode"),
            this.string(settings, "Villager-Trades.Cleric.Custom-Trade-Selection-Mode")
        );
    }

    public List<String> list(String path) {
        this.requireEnabled();
        return this.list(this.liveSettings(), requirePath(path));
    }

    public boolean flag(String path) {
        this.requireEnabled();
        if (invoke(this.settingsBoolean, this.liveSettings(), "read boolean " + requirePath(path), path) instanceof Boolean result
            )
         {
            return result;
        } else {
            throw new TradeManagerBridge207.BridgeException("TradeManager returned a non-boolean value for " + path);
        }
    }

    public String string(String path) {
        this.requireEnabled();
        return this.string(this.liveSettings(), requirePath(path));
    }

    private String string(Object settings, String path) {
        Object value = invoke(this.settingsString, settings, "read string " + path, path);
        if (value != null && !(value instanceof String)) {
            throw new TradeManagerBridge207.BridgeException("TradeManager returned a non-string value for " + path);
        } else {
            return (String)value;
        }
    }

    public MerchantRecipe parse(String rule) {
        this.requireEnabled();
        requireRule(rule);
        if (invoke(this.nativeParse, null, "parse a custom trade", rule) instanceof MerchantRecipe recipe
            && !recipe.getResult().getType().isAir()) {
            return recipe;
        } else {
            throw new TradeManagerBridge207.BridgeException("TradeManager did not produce a valid custom-trade recipe");
        }
    }

    public String identity(String rule) {
        this.requireEnabled();
        requireRule(rule);
        if (invoke(this.nativeIdentity, null, "identify a custom trade", rule) instanceof String identity
            && !identity.isBlank()) {
            return identity;
        } else {
            throw new TradeManagerBridge207.BridgeException("TradeManager did not produce a custom-trade identity");
        }
    }

    public boolean shouldSkip(Villager villager) {
        if (this.isEnabled() && villager != null && !villager.isDead() && villager.isValid()) {
            if (this.list("General-Settings.Disabled-Worlds").contains(villager.getWorld().getName())) {
                return true;
            } else if (invoke(this.nativeExclusion, null, "check a villager exclusion", villager) instanceof Boolean excluded) {
                return excluded;
            } else {
                throw new TradeManagerBridge207.BridgeException("TradeManager returned an invalid villager exclusion");
            }
        } else {
            return true;
        }
    }

    public boolean isEnabled() {
        return this.plugin.isEnabled();
    }

    public Path dataFolder() {
        return this.dataFolder;
    }

    public Path configPath() {
        return this.configPath;
    }

    private Object liveSettings() {
        try {
            Object settings = this.settingsField.get(null);
            if (settings == null) {
                throw new TradeManagerBridge207.BridgeException("TradeManager live settings are unavailable");
            } else {
                return settings;
            }
        } catch (IllegalAccessException | IllegalArgumentException failure) {
            throw new TradeManagerBridge207.BridgeException("Cannot read TradeManager live settings", failure);
        }
    }

    private List<String> list(Object settings, String path) {
        if (invoke(this.settingsList, settings, "read list " + path, path) instanceof List<?> values) {
            ArrayList copy = new ArrayList(values.size());

            for (Object entry : values) {
                if (!(entry instanceof String text)) {
                    throw new TradeManagerBridge207.BridgeException("TradeManager contains a non-string list entry at " + path);
                }

                copy.add(text);
            }

            return List.copyOf(copy);
        } else {
            throw new TradeManagerBridge207.BridgeException("TradeManager returned a non-list value for " + path);
        }
    }

    private void requireEnabled() {
        if (!this.isEnabled()) {
            throw new TradeManagerBridge207.BridgeException("TradeManager is disabled; existing-villager migration stopped");
        }
    }

    private static String requirePath(String path) {
        if (path != null && !path.isBlank()) {
            return path;
        } else {
            throw new IllegalArgumentException("TradeManager settings path must not be blank");
        }
    }

    private static void requireRule(String rule) {
        if (rule == null || rule.isBlank() || rule.split("->", -1).length < 3) {
            throw new IllegalArgumentException("A complete TradeManager custom-trade rule is required");
        }
    }

    private static Method instanceMethod(Class<?> owner, String name, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = owner.getMethod(name, parameters);
        if (!Modifier.isStatic(method.getModifiers()) && result.isAssignableFrom(method.getReturnType())) {
            return method;
        } else {
            throw new ReflectiveOperationException("Unsupported TradeManager method " + owner.getName() + "." + name);
        }
    }

    private static Method staticMethod(Class<?> owner, String name, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = owner.getMethod(name, parameters);
        if (Modifier.isStatic(method.getModifiers()) && result.isAssignableFrom(method.getReturnType())) {
            return method;
        } else {
            throw new ReflectiveOperationException("Unsupported TradeManager method " + owner.getName() + "." + name);
        }
    }

    private static Object invoke(Method method, Object target, String operation, Object... arguments) {
        try {
            return method.invoke(target, arguments);
        } catch (InvocationTargetException failure) {
            Throwable cause = failure.getCause() == null ? failure : failure.getCause();
            throw new TradeManagerBridge207.BridgeException(
                "TradeManager could not " + operation + ": " + cause.getMessage(), cause
            );
        } catch (ReflectiveOperationException | IllegalArgumentException | LinkageError failure) {
            throw new TradeManagerBridge207.BridgeException("TradeManager could not " + operation, failure);
        }
    }

    public static final class BridgeException extends IllegalStateException {
        public BridgeException(String message) {
            super(message);
        }

        public BridgeException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public record Snapshot(
        List<String> weaponsmithRules,
        List<String> clericRules,
        Set<String> disabledWorlds,
        Path configPath,
        String weaponsmithSelectionMode,
        String clericSelectionMode
    ) {
        public Snapshot {
            weaponsmithRules = List.copyOf(weaponsmithRules);
            clericRules = List.copyOf(clericRules);
            disabledWorlds = Set.copyOf(disabledWorlds);
            Objects.requireNonNull(configPath, "configPath");
            weaponsmithSelectionMode = selectionMode(weaponsmithSelectionMode);
            clericSelectionMode = selectionMode(clericSelectionMode);
        }

        public Snapshot(List<String> weaponsmithRules, List<String> clericRules, Set<String> disabledWorlds, Path configPath) {
            this(weaponsmithRules, clericRules, disabledWorlds, configPath, "PERCENT", "PERCENT");
        }

        private static String selectionMode(String mode) {
            return mode != null && !mode.isBlank() ? mode.trim().toUpperCase(Locale.ROOT) : "PERCENT";
        }
    }
}
