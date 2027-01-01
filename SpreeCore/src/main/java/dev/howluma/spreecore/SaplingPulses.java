package dev.howluma.spreecore;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Oak saplings give observers an update at random times, also without light. Nothing is scanned while the server runs:
 * saplings are found when they are placed and when their chunk loads, and wait in a queue for their next turn.
 */
final class SaplingPulses implements Listener {
    private static final String PATH = "oak-saplings.";
    private final JavaPlugin plugin;
    private final PriorityQueue<Pulse> queue = new PriorityQueue<>(Comparator.comparingInt(Pulse::due));
    /** The next turn of every sapling, by chunk. A turn in the queue that is not in here any more is skipped. */
    private final Map<Place, Map<BlockPos, Pulse>> chunks = new HashMap<>();

    private record Place(UUID world, long chunk) {
    }

    private record Pulse(int due, Place place, BlockPos at) {
    }

    private SaplingPulses(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    static void install(JavaPlugin plugin) {
        SaplingPulses pulses = new SaplingPulses(plugin);
        Bukkit.getPluginManager().registerEvents(pulses, plugin);
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                pulses.find(chunk);
            }
        }

        Bukkit.getScheduler().runTaskTimer(plugin, pulses::tick, 1L, 1L);
    }

    /** Ticks until the next update. */
    static int delay(int minimum, int maximum, double random) {
        int from = Math.max(1, minimum) * 20;
        int to = Math.max(from, maximum * 20);
        return from + (int)((to - from + 1) * random);
    }

    private static Place place(Chunk chunk) {
        return new Place(chunk.getWorld().getUID(), chunk.getChunkKey());
    }

    private void tick() {
        int now = Bukkit.getCurrentTick();
        while (!this.queue.isEmpty() && this.queue.peek().due() - now <= 0) {
            Pulse pulse = this.queue.poll();
            Map<BlockPos, Pulse> saplings = this.chunks.get(pulse.place());
            if (saplings == null || saplings.get(pulse.at()) != pulse) {
                continue;
            }

            if (this.pulse(pulse)) {
                this.wait(pulse.place(), pulse.at());
            } else {
                saplings.remove(pulse.at());
                if (saplings.isEmpty()) {
                    this.chunks.remove(pulse.place());
                }
            }
        }
    }

    /** False when the sapling is gone. */
    private boolean pulse(Pulse pulse) {
        World world = Bukkit.getWorld(pulse.place().world());
        BlockPos at = pulse.at();
        if (world == null || !world.isChunkLoaded(at.getX() >> 4, at.getZ() >> 4)) {
            return false;
        }

        ServerLevel level = ((CraftWorld)world).getHandle();
        BlockState state = level.getBlockState(at);
        if (!state.is(Blocks.OAK_SAPLING)) {
            return false;
        }

        // Redstone stands still in chunks at the edge of the loaded area, so their saplings wait for another turn.
        if (this.plugin.getConfig().getBoolean(PATH + "observer-updates", true) && level.shouldTickBlocksAt(at)) {
            // What neighbors get when a block changes, without changing the sapling.
            state.updateNeighbourShapes(level, at, Block.UPDATE_CLIENTS);
        }

        return true;
    }

    private void wait(Place place, BlockPos at) {
        int delay = delay(
            this.plugin.getConfig().getInt(PATH + "minimum-seconds", 60),
            this.plugin.getConfig().getInt(PATH + "maximum-seconds", 180),
            ThreadLocalRandom.current().nextDouble()
        );
        Pulse pulse = new Pulse(Bukkit.getCurrentTick() + delay, place, at);
        this.chunks.computeIfAbsent(place, key -> new HashMap<>()).put(at, pulse);
        this.queue.add(pulse);
    }

    private void find(Chunk chunk) {
        World world = chunk.getWorld();
        LevelChunk handle = ((CraftWorld)world).getHandle().getChunkSource().getChunkNow(chunk.getX(), chunk.getZ());
        if (handle == null) {
            return;
        }

        LevelChunkSection[] sections = handle.getSections();
        for (int index = 0; index < sections.length; index++) {
            LevelChunkSection section = sections[index];
            // Looks only at the list of block types in this section. Almost no section has saplings.
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(Blocks.OAK_SAPLING))) {
                continue;
            }

            int bottom = handle.getSectionYFromSectionIndex(index) << 4;
            for (int cell = 0; cell < 4096; cell++) {
                int x = cell & 15;
                int z = cell >> 4 & 15;
                int y = cell >> 8;
                if (section.getBlockState(x, y, z).is(Blocks.OAK_SAPLING)) {
                    this.wait(place(chunk), new BlockPos((chunk.getX() << 4) + x, bottom + y, (chunk.getZ() << 4) + z));
                }
            }
        }
    }

    @EventHandler
    public void load(ChunkLoadEvent event) {
        this.find(event.getChunk());
    }

    @EventHandler
    public void unload(ChunkUnloadEvent event) {
        this.chunks.remove(place(event.getChunk()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void place(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getType() == Material.OAK_SAPLING) {
            Chunk chunk = event.getBlockPlaced().getChunk();
            this.wait(place(chunk), new BlockPos(event.getBlockPlaced().getX(), event.getBlockPlaced().getY(), event.getBlockPlaced().getZ()));
        }
    }
}
