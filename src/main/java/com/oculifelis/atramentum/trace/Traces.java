package com.oculifelis.atramentum.trace;

import com.fundamentum.moon.Moons;
import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.data.Tables;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Reads and writes traces in loaded chunks. Changed chunks are sent to Glass wearers once, at the end of the tick. */
public final class Traces {
    public static final ToDoubleFunction<String> HALF_LIFE = Tables::halfLife;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Atramentum.ID);
    public static final Supplier<AttachmentType<TraceStore>> STORE = ATTACHMENTS.register("traces",
        () -> AttachmentType.builder(TraceStore::new).serialize(TraceStore.CODEC, s -> !s.isEmpty() || s.seeded || !s.woken.isEmpty()).build());

    /** Traces written while a Fundamentum moon is up count this many times over, in vermilion ink. */
    public static final double MOON_MULTIPLIER = 3;
    /** Tests set this to force the moon up (true) or down (false); null reads the real sky. */
    public static Boolean testMoon;

    private static final Map<ResourceKey<Level>, Set<ChunkPos>> DIRTY = new HashMap<>();

    private Traces() {}

    public static void init(IEventBus bus) {
        ATTACHMENTS.register(bus);
        NeoForge.EVENT_BUS.addListener(Traces::onLevelTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> DIRTY.clear());
    }

    /** The store of a loaded chunk (created empty on first use). */
    public static TraceStore store(LevelChunk chunk) {
        return chunk.getData(STORE);
    }

    public static TraceStore store(ServerLevel level, BlockPos pos) {
        return store(level.getChunkAt(pos));
    }

    /** True while any Fundamentum moon is up in this level. */
    public static boolean moonUp(Level level) {
        if (testMoon != null) return testMoon;
        return Moons.current(level).isPresent();
    }

    /**
     * Writes one event of a kind at a position, using the kind's weight and daily cap. Under a moon the ink is vermilion
     * and weight and cap are tripled.
     */
    public static void write(ServerLevel level, BlockPos pos, String kind) {
        Tables.Kind k = Tables.kind(kind);
        if (k == null) return;
        boolean moon = moonUp(level);
        double m = moon ? MOON_MULTIPLIER : 1;
        write(level, pos, kind, k.weight() * m, k.dailyCap() * m, moon ? TraceStore.VERMILION : TraceStore.BLACK);
    }

    /** Writes a kind with explicit weight, cap and ink (scars use this). */
    public static void write(ServerLevel level, BlockPos pos, String kind, double weight, double cap, int ink) {
        LevelChunk chunk = level.getChunkAt(pos);
        store(chunk).write(TraceStore.cell(pos), kind, weight, cap, HALF_LIFE, level.getGameTime(), ink);
        changed(level, chunk);
    }

    /** Marks a chunk's traces as changed: saved with the chunk and sent to Glass wearers this tick. */
    public static void changed(ServerLevel level, LevelChunk chunk) {
        chunk.markUnsaved();
        DIRTY.computeIfAbsent(level.dimension(), d -> new HashSet<>()).add(chunk.getPos());
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Set<ChunkPos> dirty = DIRTY.remove(level.dimension());
        if (dirty == null) return;
        for (ChunkPos pos : dirty) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
            if (chunk != null) TraceSync.sendToWatchers(level, chunk);
        }
    }
}
