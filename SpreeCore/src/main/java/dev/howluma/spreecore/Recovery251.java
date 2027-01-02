package dev.howluma.spreecore;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class Recovery251 {
    private static volatile boolean warn_legendary_normalizeMeta;
    private static volatile boolean warn_features_clearPlayer;
    private static volatile boolean warn_features_phaseWeb;
    private static volatile boolean warn_legendary_normalizeStack;
    private static volatile boolean warn_legendary_bypassAttempt;
    private static volatile boolean warn_legendary_overlayAllowed;
    private static volatile boolean warn_legendary_clearIfHolding;
    private static volatile boolean warn_legendary_onHeld;
    private static volatile boolean warn_features_install;
    private static volatile boolean warn_features_shutdown;
    private static volatile boolean warn_features_reload;

    public static boolean legendary_normalizeMeta(Object var0, String var1) {
        try {
            return LegendaryPolish249.normalizeMeta(var0, var1);
        } catch (LinkageError | RuntimeException var3) {
            if (!warn_legendary_normalizeMeta) {
                warn_legendary_normalizeMeta = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: legendary_normalizeMeta; using safe fallback. Please report this stack trace.",
                        var3
                    );
            }

            return false;
        }
    }

    public static void features_clearPlayer(Player var0) {
        try {
            SpreeFeatures250.clearPlayer(var0);
        } catch (LinkageError | RuntimeException var2) {
            if (!warn_features_clearPlayer) {
                warn_features_clearPlayer = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: features_clearPlayer; using safe fallback. Please report this stack trace.",
                        var2
                    );
            }
        }
    }

    public static boolean features_phaseWeb(JavaPlugin var0, Player var1) {
        try {
            return SpreeFeatures250.phaseWeb(var0, var1);
        } catch (LinkageError | RuntimeException var3) {
            if (!warn_features_phaseWeb) {
                warn_features_phaseWeb = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: features_phaseWeb; using safe fallback. Please report this stack trace.",
                        var3
                    );
            }

            return false;
        }
    }

    public static boolean legendary_normalizeStack(Object var0, String var1) {
        try {
            return LegendaryPolish249.normalizeStack(var0, var1);
        } catch (LinkageError | RuntimeException var3) {
            if (!warn_legendary_normalizeStack) {
                warn_legendary_normalizeStack = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: legendary_normalizeStack; using safe fallback. Please report this stack trace.",
                        var3
                    );
            }

            return false;
        }
    }

    public static boolean legendary_bypassAttempt(Object var0) {
        try {
            return LegendaryPolish249.bypassAttempt(var0);
        } catch (LinkageError | RuntimeException var2) {
            if (!warn_legendary_bypassAttempt) {
                warn_legendary_bypassAttempt = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: legendary_bypassAttempt; using safe fallback. Please report this stack trace.",
                        var2
                    );
            }

            return false;
        }
    }

    public static boolean legendary_overlayAllowed(Object var0) {
        try {
            return LegendaryPolish249.overlayAllowed(var0);
        } catch (LinkageError | RuntimeException var2) {
            if (!warn_legendary_overlayAllowed) {
                warn_legendary_overlayAllowed = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: legendary_overlayAllowed; using safe fallback. Please report this stack trace.",
                        var2
                    );
            }

            return true;
        }
    }

    public static void legendary_clearIfHolding(Object var0) {
        try {
            LegendaryPolish249.clearIfHolding(var0);
        } catch (LinkageError | RuntimeException var2) {
            if (!warn_legendary_clearIfHolding) {
                warn_legendary_clearIfHolding = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: legendary_clearIfHolding; using safe fallback. Please report this stack trace.",
                        var2
                    );
            }
        }
    }

    public static void legendary_onHeld(Object var0) {
        try {
            LegendaryPolish249.onHeld(var0);
        } catch (LinkageError | RuntimeException var2) {
            if (!warn_legendary_onHeld) {
                warn_legendary_onHeld = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: legendary_onHeld; using safe fallback. Please report this stack trace.",
                        var2
                    );
            }
        }
    }

    public static void features_install(JavaPlugin var0) {
        try {
            SpreeFeatures250.install(var0);
        } catch (LinkageError | RuntimeException var2) {
            if (!warn_features_install) {
                warn_features_install = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: features_install; using safe fallback. Please report this stack trace.",
                        var2
                    );
            }
        }
    }

    public static void features_shutdown(JavaPlugin var0) {
        try {
            SpreeFeatures250.shutdown(var0);
        } catch (LinkageError | RuntimeException var2) {
            if (!warn_features_shutdown) {
                warn_features_shutdown = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: features_shutdown; using safe fallback. Please report this stack trace.",
                        var2
                    );
            }
        }
    }

    public static void features_reload(JavaPlugin var0) {
        try {
            SpreeFeatures250.reload(var0);
        } catch (LinkageError | RuntimeException var2) {
            if (!warn_features_reload) {
                warn_features_reload = true;
                Logger.getLogger("SpreeCore")
                    .log(
                        Level.SEVERE,
                        "[Recovery251] Optional feature failed: features_reload; using safe fallback. Please report this stack trace.",
                        var2
                    );
            }
        }
    }
}
