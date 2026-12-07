package com.oculifelis.atramentum.trace;

import com.oculifelis.atramentum.data.Tables;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Ancient traces: the first time a chunk inside a listed structure loads, a few of its cells get old traces from the
 * {@code ancient} table. A chunk is seeded once; the flag is saved with its traces. Loading only queues the chunk; the
 * work happens a few chunks per tick, so no structure lookup runs inside chunk loading.
 */
public final class Ancient {
    private Ancient() {}

    /** Queued chunks handled per level per tick. */
    public static final int PER_TICK = 4;

    private static final Map<ResourceKey<Level>, ArrayDeque<ChunkPos>> QUEUE = new HashMap<>();

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Ancient::onLoad);
        NeoForge.EVENT_BUS.addListener(Ancient::onLevelTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> QUEUE.clear());
    }

    private static void onLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        if (Tables.ancient().isEmpty() || !chunk.hasAnyStructureReferences()) return;
        if (Traces.store(chunk).seeded) return;
        QUEUE.computeIfAbsent(level.dimension(), d -> new ArrayDeque<>()).add(chunk.getPos());
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ArrayDeque<ChunkPos> queue = QUEUE.get(level.dimension());
        if (queue == null) return;
        for (int n = 0; n < PER_TICK && !queue.isEmpty(); n++) {
            ChunkPos pos = queue.poll();
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
            if (chunk != null) seed(level, chunk, matches(level, chunk));
        }
    }

    /** Every ancient row whose structure covers part of this chunk, with the covering piece boxes. */
    public static Map<Tables.Ancient, List<BoundingBox>> matches(ServerLevel level, LevelChunk chunk) {
        Map<Tables.Ancient, List<BoundingBox>> out = new LinkedHashMap<>();
        Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        ChunkPos cp = chunk.getPos();
        int x0 = cp.getMinBlockX(), z0 = cp.getMinBlockZ(), x1 = cp.getMaxBlockX(), z1 = cp.getMaxBlockZ();
        for (var ref : chunk.getAllReferences().entrySet()) {
            Structure structure = ref.getKey();
            List<Tables.Ancient> rows = new ArrayList<>();
            for (Tables.Ancient row : Tables.ancient()) {
                if (structureMatches(registry, structure, row.structure())) rows.add(row);
            }
            if (rows.isEmpty() || ref.getValue().isEmpty()) continue;
            List<BoundingBox> boxes = new ArrayList<>();
            level.structureManager().fillStartsForStructure(structure, ref.getValue(), start -> {
                for (StructurePiece piece : start.getPieces()) {
                    BoundingBox b = piece.getBoundingBox();
                    if (b.intersects(x0, z0, x1, z1)) boxes.add(b);
                }
            });
            if (boxes.isEmpty()) continue;
            for (Tables.Ancient row : rows) out.computeIfAbsent(row, r -> new ArrayList<>()).addAll(boxes);
        }
        return out;
    }

    private static boolean structureMatches(Registry<Structure> registry, Structure structure, String filter) {
        if (filter == null || filter.isEmpty()) return false;
        boolean isTag = filter.startsWith("#");
        Identifier id = Identifier.tryParse(isTag ? filter.substring(1) : filter);
        if (id == null) return false;
        if (!isTag) return id.equals(registry.getKey(structure));
        return registry.wrapAsHolder(structure).is(TagKey.create(Registries.STRUCTURE, id));
    }

    /**
     * Lays down the ancient traces of each row inside its boxes and marks the chunk seeded. Does nothing for a chunk that
     * is already seeded or has no rows. Returns the number of cells written.
     */
    public static int seed(ServerLevel level, LevelChunk chunk, Map<Tables.Ancient, List<BoundingBox>> rows) {
        TraceStore store = Traces.store(chunk);
        if (store.seeded || rows.isEmpty()) return 0;
        ChunkPos cp = chunk.getPos();
        int x0 = cp.getMinBlockX(), z0 = cp.getMinBlockZ(), x1 = cp.getMaxBlockX(), z1 = cp.getMaxBlockZ();
        long now = level.getGameTime();
        int written = 0;
        for (var e : rows.entrySet()) {
            Tables.Ancient row = e.getKey();
            String kind = row.kind().toString();
            if (Tables.kind(kind) == null) continue;
            RandomSource random = RandomSource.create(level.getSeed() ^ cp.pack() * 31L ^ kind.hashCode());
            List<BoundingBox> boxes = e.getValue();
            for (int n = 0; n < row.perChunk() && !boxes.isEmpty(); n++) {
                BoundingBox b = boxes.get(random.nextInt(boxes.size()));
                int bx0 = Math.max(b.minX(), x0), bx1 = Math.min(b.maxX(), x1);
                int bz0 = Math.max(b.minZ(), z0), bz1 = Math.min(b.maxZ(), z1);
                if (bx0 > bx1 || bz0 > bz1) continue;
                BlockPos pos = new BlockPos(bx0 + random.nextInt(bx1 - bx0 + 1), b.minY() + random.nextInt(b.getYSpan()),
                    bz0 + random.nextInt(bz1 - bz0 + 1));
                long cell = TraceStore.cell(pos);
                double have = store.strength(cell, kind, Traces.HALF_LIFE, now);
                store.put(cell, kind, have + row.count(), now);
                written++;
            }
        }
        store.seeded = true;
        Traces.changed(level, chunk);
        return written;
    }
}
