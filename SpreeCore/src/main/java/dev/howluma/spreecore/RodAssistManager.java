package dev.howluma.spreecore;

import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.FishHook.HookState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerFishEvent.State;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

public final class RodAssistManager implements Listener {
    private final SpreeCorePlugin plugin;
    private final Map<UUID, RodAssistManager.Cast> active = new HashMap<>();

    RodAssistManager(SpreeCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void fish(PlayerFishEvent event) {
        UUID hookId = event.getHook().getUniqueId();
        if (event.getState() == State.FISHING) {
            if (this.plugin.getConfig().getBoolean("rod-assist.enabled", true)) {
                this.active.put(hookId, new RodAssistManager.Cast(event.getHook(), event.getPlayer()));
            }
        } else if (event.getState() == State.IN_GROUND
            || event.getState() == State.REEL_IN
            || event.getState() == State.CAUGHT_ENTITY
            || event.getState() == State.CAUGHT_FISH
            || event.getState() == State.FAILED_ATTEMPT) {
            this.active.remove(hookId);
        }
    }

    @EventHandler
    public void leave(PlayerQuitEvent event) {
        UUID leaving = event.getPlayer().getUniqueId();
        this.active.values().removeIf(c -> c.owner.equals(leaving));
    }

    private boolean validTarget(Player caster, Entity target) {
        if (target == caster || !target.isValid() || target.isDead()) {
            return false;
        }

        if (target instanceof Item || target instanceof TNTPrimed) {
            return true;
        }

        if (target instanceof Player other) {
            if (other.isDead() || other.getGameMode() == GameMode.SPECTATOR) {
                return false;
            }

            if (this.plugin.getConfig().getBoolean("rod-assist.respect-pvp-settings", true) && !caster.getWorld().getPVP()) {
                return false;
            }

            if (this.plugin.getConfig().getBoolean("rod-assist.respect-friendly-fire", true)) {
                Team team = caster.getScoreboard().getEntryTeam(caster.getName());
                if (team != null && team.hasEntry(other.getName()) && !team.allowFriendlyFire()) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private static boolean clearPath(World world, Vector start, Vector end, double contactFraction) {
        if (contactFraction <= 1.0E-5) {
            return true;
        }

        Vector direction = end.clone().subtract(start).multiply(contactFraction);
        double distance = direction.length();
        return distance <= 1.0E-5
            ? true
            : world.rayTraceBlocks(
                    new Location(world, start.getX(), start.getY(), start.getZ()),
                    direction.normalize(),
                    distance,
                    FluidCollisionMode.NEVER,
                    true
                )
                == null;
    }

    public void tick() {
        if (!this.plugin.getConfig().getBoolean("rod-assist.enabled", true)) {
            this.active.clear();
        } else {
            Iterator<RodAssistManager.Cast> iter = this.active.values().iterator();

            while (iter.hasNext()) {
                RodAssistManager.Cast cast = iter.next();
                FishHook hook = cast.hook;
                Player caster = Bukkit.getPlayer(cast.owner);
                if (caster == null
                    || !caster.isOnline()
                    || !hook.isValid()
                    || hook.getHookedEntity() != null
                    || hook.getState() == HookState.HOOKED_ENTITY) {
                    iter.remove();
                } else if (hook.getState() != HookState.UNHOOKED) {
                    cast.previous = hook.getLocation().toVector();
                } else {
                    Location loc = hook.getLocation();
                    World world = loc.getWorld();
                    if (world != null && world == caster.getWorld()) {
                        Vector now = loc.toVector();
                        Vector previous = cast.previous;
                        cast.previous = now.clone();
                        double playerMargin = RodGeometry.boundedMargin(
                            this.plugin.getConfig().getDouble("rod-assist.player-extra-margin", 0.3)
                        );
                        double itemMargin = RodGeometry.boundedMargin(
                            this.plugin.getConfig().getDouble("rod-assist.item-extra-margin", 0.35)
                        );
                        double primedTntMargin = RodGeometry.boundedMargin(
                            this.plugin.getConfig().getDouble("rod-assist.primed-tnt-extra-margin", 0.4)
                        );
                        if (!(playerMargin <= 0.0) || !(itemMargin <= 0.0) || !(primedTntMargin <= 0.0)) {
                            double maxSweep = RodGeometry.boundedSweep(
                                this.plugin.getConfig().getDouble("rod-assist.max-sweep-blocks-per-tick", 4.0)
                            );
                            if (previous.distanceSquared(now) > maxSweep * maxSweep) {
                                previous = now.clone();
                            }

                            double pad = Math.max(Math.max(playerMargin, itemMargin), primedTntMargin) + 0.7;
                            BoundingBox area = new BoundingBox(
                                Math.min(previous.getX(), now.getX()) - pad,
                                Math.min(previous.getY(), now.getY()) - pad,
                                Math.min(previous.getZ(), now.getZ()) - pad,
                                Math.max(previous.getX(), now.getX()) + pad,
                                Math.max(previous.getY(), now.getY()) + pad,
                                Math.max(previous.getZ(), now.getZ()) + pad
                            );
                            Collection<Entity> candidates = world.getNearbyEntities(
                                area,
                                targetx -> (
                                        targetx instanceof Player || targetx instanceof Item || targetx instanceof TNTPrimed
                                    )
                                    && this.validTarget(caster, targetx)
                            );
                            Entity earliestTarget = null;
                            double earliest = Double.POSITIVE_INFINITY;

                            for (Entity target : candidates) {
                                double margin = target instanceof Player
                                    ? playerMargin
                                    : (target instanceof TNTPrimed ? primedTntMargin : itemMargin);
                                if (!(margin <= 0.0)) {
                                    BoundingBox box = target.getBoundingBox();
                                    double contact = RodGeometry.firstContact(
                                        previous.getX(),
                                        previous.getY(),
                                        previous.getZ(),
                                        now.getX(),
                                        now.getY(),
                                        now.getZ(),
                                        box.getMinX(),
                                        box.getMinY(),
                                        box.getMinZ(),
                                        box.getMaxX(),
                                        box.getMaxY(),
                                        box.getMaxZ(),
                                        margin
                                    );
                                    if (Double.isFinite(contact)
                                        && !(contact >= earliest)
                                        && clearPath(world, previous, now, contact)) {
                                        earliest = contact;
                                        earliestTarget = target;
                                    }
                                }
                            }

                            if (earliestTarget != null
                                && hook.isValid()
                                && hook.getHookedEntity() == null
                                && hook.getState() == HookState.UNHOOKED) {
                                hook.setHookedEntity(earliestTarget);
                                iter.remove();
                            }
                        }
                    } else {
                        iter.remove();
                    }
                }
            }
        }
    }

    public void shutdown() {
        this.active.clear();
    }

    private static final class Cast {
        final FishHook hook;
        final UUID owner;
        Vector previous;

        Cast(FishHook hook, Player owner) {
            this.hook = hook;
            this.owner = owner.getUniqueId();
            this.previous = hook.getLocation().toVector();
        }
    }
}
