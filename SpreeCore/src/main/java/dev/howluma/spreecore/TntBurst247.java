package dev.howluma.spreecore;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class TntBurst247 implements Listener {
    private final JavaPlugin plugin;
    private final Map<UUID, TntBurst247.Window> placements = new HashMap<>();
    private final Map<UUID, TntBurst247.Window> ignitions = new HashMap<>();
    private long lastCleanup;
    private static final String PATH = "combat.tnt.burst-limit.";

    private TntBurst247(JavaPlugin var1) {
        this.plugin = var1;
        this.lastCleanup = System.nanoTime();
    }

    public static void install(JavaPlugin var0) {
    }

    private boolean enabled() {
        return this.plugin.getConfig().getBoolean("combat.tnt.burst-limit.enabled", true);
    }

    private int amount() {
        return Math.max(1, Math.min(128, this.plugin.getConfig().getInt("combat.tnt.burst-limit.max-tnt", 3)));
    }

    private long interval() {
        return Math.max(1, Math.min(3600, this.plugin.getConfig().getInt("combat.tnt.burst-limit.window-seconds", 15)))
            * 1000000000L;
    }

    private boolean exempt(Player var1) {
        return var1 == null || var1.getGameMode() == GameMode.CREATIVE || var1.hasPermission("spree.rules.bypass");
    }

    private static Player igniter(TNTPrimeEvent var0) {
        Entity var1 = var0.getPrimingEntity();
        if (var1 instanceof Player var5) {
            return var5;
        } else {
            return var1 instanceof Projectile var2 && var2.getShooter() instanceof Player var4 ? var4 : null;
        }
    }

    private void cleanup(long var1, long var3) {
        if (var1 - this.lastCleanup >= 60000000000L) {
            this.lastCleanup = var1;
            this.placements.values().removeIf(var4 -> var4.empty(var1, var3));
            this.ignitions.values().removeIf(var4 -> var4.empty(var1, var3));
        }
    }

    private boolean blocked(Player var1, Map<UUID, TntBurst247.Window> var2, String var3) {
        if (this.enabled() && !this.exempt(var1)) {
            long var4 = System.nanoTime();
            long var6 = this.interval();
            this.cleanup(var4, var6);
            TntBurst247.Window var8 = (TntBurst247.Window)var2.get(var1.getUniqueId());
            if (var8 == null) {
                return false;
            }

            int var9 = this.amount();
            long var10 = var8.waitNanos(var4, var6, var9);
            if (var10 <= 0L) {
                return false;
            }

            if (var8.canWarn(var4)) {
                long var12 = (var10 + 999999999L) / 1000000000L;
                Text.action(var1, "&cTNT limit reached &7| &f" + var3 + " again in &b" + var12 + "s");
            }

            return true;
        } else {
            return false;
        }
    }

    private void record(Player var1, Map<UUID, TntBurst247.Window> var2) {
        if (this.enabled() && !this.exempt(var1)) {
            long var3 = System.nanoTime();
            long var5 = this.interval();
            this.cleanup(var3, var5);
            var2.computeIfAbsent(var1.getUniqueId(), var0 -> new TntBurst247.Window()).record(var3, var5);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void checkPlacement(BlockPlaceEvent var1) {
        if (var1.canBuild()
            && var1.getBlockPlaced().getType() == Material.TNT
            && this.blocked(var1.getPlayer(), this.placements, "Place TNT")) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordPlacement(BlockPlaceEvent var1) {
        if (var1.canBuild() && var1.getBlockPlaced().getType() == Material.TNT) {
            this.record(var1.getPlayer(), this.placements);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void checkIgnition(TNTPrimeEvent var1) {
        if (this.blocked(igniter(var1), this.ignitions, "Ignite TNT")) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordIgnition(TNTPrimeEvent var1) {
        this.record(igniter(var1), this.ignitions);
    }

    public static String appendLimitText(String var0, Map<?, ?> var1) {
        Object var2 = var1.get(Material.TNT);
        return var0 + ", TNT: " + (var2 == null ? 128 : var2);
    }

    static final class Window {
        private final ArrayDeque<Long> uses = new ArrayDeque<>();
        private long lastWarn;
        private boolean warned;

        private void prune(long var1, long var3) {
            while (!this.uses.isEmpty() && var1 - this.uses.peekFirst() >= var3) {
                this.uses.removeFirst();
            }
        }

        boolean empty(long var1, long var3) {
            this.prune(var1, var3);
            return this.uses.isEmpty();
        }

        long waitNanos(long var1, long var3, int var5) {
            this.prune(var1, var3);
            if (this.uses.size() < var5) {
                return 0L;
            }

            int var6 = this.uses.size() - var5;
            Iterator var7 = this.uses.iterator();

            while (var6-- > 0) {
                var7.next();
            }

            return Math.max(0L, var3 - (var1 - (Long)var7.next()));
        }

        void record(long var1, long var3) {
            this.prune(var1, var3);
            this.uses.addLast(var1);
        }

        boolean canWarn(long var1) {
            if (this.warned && var1 - this.lastWarn < 500000000L) {
                return false;
            }

            this.warned = true;
            this.lastWarn = var1;
            return true;
        }
    }
}
