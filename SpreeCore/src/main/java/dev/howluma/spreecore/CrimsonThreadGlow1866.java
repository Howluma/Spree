package dev.howluma.spreecore;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.scoreboard.Team.Option;
import org.bukkit.scoreboard.Team.OptionStatus;

public final class CrimsonThreadGlow1866 {
    private static final Logger LOG = Logger.getLogger("SpreeCore.CrimsonThread");
    private static final Map<UUID, CrimsonThreadGlow1866.Mark> MARKS = new HashMap<>();
    private static final Set<String> WARNED = new HashSet<>();
    private static final DustOptions RED = new DustOptions(Color.fromRGB(255, 42, 74), 1.4F);
    private static final DustOptions PALE = new DustOptions(Color.fromRGB(255, 200, 205), 1.05F);
    private static Field threadsField;
    private static Field casterField;
    private static Field targetField;
    private static Field expiryField;
    private static CrimsonThreadGlow1866.Packets packets;
    private static boolean packetsUnavailable;

    private CrimsonThreadGlow1866() {
    }

    public static void sync() {
        try {
            if (threadsField == null) {
                threadsField = field(CrimsonThreadBridge.class, "THREADS");
                Class var0 = Class.forName("dev.howluma.spreecore.CrimsonThreadBridge$ThreadState");
                casterField = field(var0, "caster");
                targetField = field(var0, "target");
                expiryField = field(var0, "markedUntil");
            }

            Map var13 = (Map)threadsField.get(null);
            HashSet var1 = new HashSet();
            long var2 = System.currentTimeMillis();

            for (Object var4 : new ArrayList(var13.values())) {
                Object var6 = casterField.get(var4);
                Object var7 = targetField.get(var4);
                if (var6 instanceof Player var8
                    && var7 instanceof Player var9
                    && expiryField.getLong(var4) > var2
                    && available(var8)
                    && available(var9)
                    && var8.getWorld().equals(var9.getWorld())
                    && var8.canSee(var9)) {
                    UUID var10 = var8.getUniqueId();
                    var1.add(var10);
                    CrimsonThreadGlow1866.Mark var11 = MARKS.get(var10);
                    if (var11 != null && !var11.target.getUniqueId().equals(var9.getUniqueId())) {
                        var11.close();
                        MARKS.remove(var10);
                        var11 = null;
                    }

                    if (var11 == null) {
                        var11 = new CrimsonThreadGlow1866.Mark(var8, var9);
                        MARKS.put(var10, var11);
                    }

                    var11.refresh(var2);
                }
            }

            for (UUID var14 : new ArrayList<>(MARKS.keySet())) {
                if (!var1.contains(var14)) {
                    MARKS.remove(var14).close();
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError var12) {
            warn("mark synchronization", var12);
            shutdown();
        }
    }

    public static void shutdown() {
        for (CrimsonThreadGlow1866.Mark var0 : new ArrayList<>(MARKS.values())) {
            var0.close();
        }

        MARKS.clear();
    }

    private static boolean available(Player var0) {
        return var0.isOnline() && !var0.isDead() && var0.isValid();
    }

    private static Field field(Class<?> var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getDeclaredField(var1);
        var2.setAccessible(true);
        return var2;
    }

    private static CrimsonThreadGlow1866.Packets packets() {
        if (packets == null && !packetsUnavailable) {
            try {
                packets = new CrimsonThreadGlow1866.Packets();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError var1) {
                packetsUnavailable = true;
                warn("red outline unavailable; target particle marker remains active", var1);
            }
        }

        return packets;
    }

    private static void warn(String var0, Throwable var1) {
        if (WARNED.add(var0)) {
            LOG.warning("[Crimson Thread] " + var0 + ": " + var1);
        }
    }

    private static final class Mark {
        final Player caster;
        final Player target;
        final String teamName = "scct_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Scoreboard dummy;
        Scoreboard visibleBoard;
        Team overlay;
        boolean sent;
        long lastFlags;
        long lastTeam;
        long lastParticles;

        Mark(Player var1, Player var2) {
            this.caster = var1;
            this.target = var2;
        }

        void refresh(long var1) {
            if (var1 - this.lastParticles >= 220L) {
                this.marker();
                this.lastParticles = var1;
            }

            CrimsonThreadGlow1866.Packets var3 = CrimsonThreadGlow1866.packets();
            if (var3 != null) {
                try {
                    Scoreboard var4 = this.caster.getScoreboard();
                    if (this.sent && this.visibleBoard == var4) {
                        if (var1 - this.lastTeam >= 600L) {
                            this.copyAppearance(var4.getEntryTeam(this.target.getName()));
                            var3.send(this.caster, var3.teamPacket(this.dummy, this.teamName, false));
                            var3.send(this.caster, var3.joinPacket(this.dummy, this.teamName, this.target.getName()));
                            this.lastTeam = var1;
                        }
                    } else {
                        if (this.sent) {
                            this.restore(var3);
                        }

                        if (this.dummy == null) {
                            this.dummy = Bukkit.getScoreboardManager().getNewScoreboard();
                            this.overlay = this.dummy.registerNewTeam(this.teamName);
                            this.overlay.addEntry(this.target.getName());
                        }

                        this.visibleBoard = var4;
                        this.copyAppearance(var4.getEntryTeam(this.target.getName()));
                        var3.send(this.caster, var3.teamPacket(this.dummy, this.teamName, true));
                        this.sent = true;
                        this.lastTeam = var1;
                    }

                    if (var1 - this.lastFlags >= 75L) {
                        var3.sendFlags(this.caster, this.target, true);
                        this.lastFlags = var1;
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError var5) {
                    CrimsonThreadGlow1866.warn("outline packet; particle marker remains active", var5);
                    this.close();
                }
            }
        }

        void copyAppearance(Team var1) {
            if (var1 != null) {
                this.overlay.setDisplayName(var1.getDisplayName());
                this.overlay.setPrefix(var1.getPrefix());
                this.overlay.setSuffix(var1.getSuffix());
                this.overlay.setAllowFriendlyFire(var1.allowFriendlyFire());
                this.overlay.setCanSeeFriendlyInvisibles(var1.canSeeFriendlyInvisibles());
                Option[] var5;
                int var4 = (var5 = Option.values()).length;

                for (int var3 = 0; var3 < var4; var3++) {
                    Option var2 = var5[var3];
                    this.overlay.setOption(var2, var1.getOption(var2));
                }
            } else {
                this.overlay.setDisplayName(this.teamName);
                this.overlay.setPrefix("");
                this.overlay.setSuffix("");
                this.overlay.setAllowFriendlyFire(true);
                this.overlay.setCanSeeFriendlyInvisibles(false);
                Option[] var9;
                int var8 = (var9 = Option.values()).length;

                for (int var7 = 0; var7 < var8; var7++) {
                    Option var6 = var9[var7];
                    this.overlay.setOption(var6, OptionStatus.ALWAYS);
                }
            }

            this.overlay.setColor(ChatColor.RED);
        }

        void marker() {
            if (OwnParticles.hidden(this.caster)) {
                return;
            }

            try {
                Location var1 = this.target.getLocation().add(0.0, 0.12, 0.0);

                for (int var2 = 0; var2 < 14; var2++) {
                    double var3 = (Math.PI * 2) * var2 / 14.0;
                    this.caster
                        .spawnParticle(
                            Particle.DUST,
                            var1.clone().add(Math.cos(var3) * 0.66, 0.0, Math.sin(var3) * 0.66),
                            1,
                            0.0,
                            0.0,
                            0.0,
                            0.0,
                            CrimsonThreadGlow1866.RED
                        );
                }

                Location var7 = this.target.getLocation().add(0.0, this.target.getHeight() + 0.42, 0.0);

                for (int var8 = 0; var8 < 5; var8++) {
                    double var4 = var8 * 0.07;
                    this.caster
                        .spawnParticle(
                            Particle.DUST,
                            var7.clone().add(-var4, var4, 0.0),
                            1,
                            0.0,
                            0.0,
                            0.0,
                            0.0,
                            CrimsonThreadGlow1866.PALE
                        );
                    this.caster
                        .spawnParticle(
                            Particle.DUST, var7.clone().add(var4, var4, 0.0), 1, 0.0, 0.0, 0.0, 0.0, CrimsonThreadGlow1866.PALE
                        );
                }
            } catch (RuntimeException | LinkageError var6) {
                CrimsonThreadGlow1866.warn("target marker particles", var6);
            }
        }

        void restore(CrimsonThreadGlow1866.Packets var1) throws ReflectiveOperationException {
            if (this.sent && this.caster.isOnline()) {
                var1.send(this.caster, var1.removePacket(this.dummy, this.teamName));
                this.sent = false;
                Scoreboard var2 = this.caster.getScoreboard();
                Team var3 = var2.getEntryTeam(this.target.getName());
                if (var3 != null) {
                    var1.send(this.caster, var1.joinPacket(var2, var3.getName(), this.target.getName()));
                }

                if (this.caster.getWorld().equals(this.target.getWorld())) {
                    var1.sendFlags(this.caster, this.target, false);
                }
            } else {
                this.sent = false;
            }
        }

        void close() {
            try {
                if (CrimsonThreadGlow1866.packets != null) {
                    this.restore(CrimsonThreadGlow1866.packets);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError var9) {
                CrimsonThreadGlow1866.warn("restoring current team and glowing state", var9);
            } finally {
                this.sent = false;
                if (this.overlay != null) {
                    try {
                        this.overlay.unregister();
                    } catch (IllegalStateException var8) {
                    }
                }

                this.overlay = null;
                this.dummy = null;
                this.visibleBoard = null;
            }
        }
    }

    private static final class Packets {
        final Method getHandle;
        final Method getBoardHandle;
        final Method getNativeTeam;
        final Method addTeam;
        final Method removeTeam;
        final Method joinTeam;
        final Object addAction;
        final Field connection;
        final Method sendPacket;
        final Method getEntityData;
        final Object flagsAccessor;
        final Method getData;
        final Method createValue;
        final Constructor<?> metadata;

        Packets() throws ReflectiveOperationException {
            Class var1 = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer");
            Class var2 = Class.forName("org.bukkit.craftbukkit.scoreboard.CraftScoreboard");
            Class var3 = Class.forName("net.minecraft.world.scores.Scoreboard");
            Class var4 = Class.forName("net.minecraft.world.scores.PlayerTeam");
            Class var5 = Class.forName("net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket");
            Class var6 = Class.forName("net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket$Action");
            Class var7 = Class.forName("net.minecraft.world.entity.Entity");
            Class var8 = Class.forName("net.minecraft.network.syncher.EntityDataAccessor");
            Class var9 = Class.forName("net.minecraft.network.syncher.SynchedEntityData");
            Class var10 = Class.forName("net.minecraft.network.syncher.SynchedEntityData$DataValue");
            this.getHandle = var1.getMethod("getHandle");
            this.getBoardHandle = var2.getMethod("getHandle");
            this.getNativeTeam = var3.getMethod("getPlayerTeam", String.class);
            this.addTeam = var5.getMethod("createAddOrModifyPacket", var4, boolean.class);
            this.removeTeam = var5.getMethod("createRemovePacket", var4);
            this.joinTeam = var5.getMethod("createPlayerPacket", var4, String.class, var6);
            this.addAction = Enum.valueOf(var6, "ADD");
            this.connection = Class.forName("net.minecraft.server.level.ServerPlayer").getField("connection");
            this.sendPacket = Class.forName("net.minecraft.server.network.ServerCommonPacketListenerImpl")
                .getMethod("send", Class.forName("net.minecraft.network.protocol.Packet"));
            this.getEntityData = var7.getMethod("getEntityData");
            this.flagsAccessor = CrimsonThreadGlow1866.field(var7, "DATA_SHARED_FLAGS_ID").get(null);
            this.getData = var9.getMethod("get", var8);
            this.createValue = var10.getMethod("create", var8, Object.class);
            this.metadata = Class.forName("net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket")
                .getConstructor(int.class, List.class);
        }

        Object nativeTeam(Scoreboard var1, String var2) throws ReflectiveOperationException {
            Object var3 = this.getNativeTeam.invoke(this.getBoardHandle.invoke(var1), var2);
            if (var3 == null) {
                throw new IllegalStateException("Team disappeared: " + var2);
            } else {
                return var3;
            }
        }

        Object teamPacket(Scoreboard var1, String var2, boolean var3) throws ReflectiveOperationException {
            return this.addTeam.invoke(null, this.nativeTeam(var1, var2), var3);
        }

        Object removePacket(Scoreboard var1, String var2) throws ReflectiveOperationException {
            return this.removeTeam.invoke(null, this.nativeTeam(var1, var2));
        }

        Object joinPacket(Scoreboard var1, String var2, String var3) throws ReflectiveOperationException {
            return this.joinTeam.invoke(null, this.nativeTeam(var1, var2), var3, this.addAction);
        }

        void send(Player var1, Object var2) throws ReflectiveOperationException {
            this.sendPacket.invoke(this.connection.get(this.getHandle.invoke(var1)), var2);
        }

        void sendFlags(Player var1, Player var2, boolean var3) throws ReflectiveOperationException {
            Object var4 = this.getHandle.invoke(var2);
            Object var5 = this.getEntityData.invoke(var4);
            byte var6 = ((Number)this.getData.invoke(var5, this.flagsAccessor)).byteValue();
            if (var3) {
                var6 = (byte)(var6 | 64);
            }

            Object var7 = this.createValue.invoke(null, this.flagsAccessor, var6);
            this.send(var1, this.metadata.newInstance(var2.getEntityId(), List.of(var7)));
        }
    }
}
