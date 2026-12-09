package com.oculifelis.atramentum.trace;

import net.neoforged.neoforge.network.PacketDistributor;
import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.item.ModItems;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import top.theillusivec4.curios.api.CuriosApi;

/** Sends traces to players wearing the Reading Glass: a chunk when it is watched, and again after it changes. */
public final class TraceSync {
    private TraceSync() {}

    /** Every point of one chunk; an empty list clears that chunk on the client. */
    public record ChunkTraces(long chunk, List<TraceStore.PointData> points) implements CustomPacketPayload {
        public static final Type<ChunkTraces> TYPE = new Type<>(Atramentum.id("chunk_traces"));
        public static final StreamCodec<ByteBuf, ChunkTraces> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, ChunkTraces::chunk,
            ByteBufCodecs.fromCodec(TraceStore.PointData.CODEC.listOf()), ChunkTraces::points,
            ChunkTraces::new);

        @Override
        public Type<ChunkTraces> type() {
            return TYPE;
        }
    }

    /** Forget every trace (the Glass came off). */
    public record ClearTraces(boolean all) implements CustomPacketPayload {
        public static final Type<ClearTraces> TYPE = new Type<>(Atramentum.id("clear_traces"));
        public static final StreamCodec<ByteBuf, ClearTraces> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(ClearTraces::new, ClearTraces::all);

        @Override
        public Type<ClearTraces> type() {
            return TYPE;
        }
    }

    public static void init(IEventBus bus) {
        bus.addListener(TraceSync::onRegisterPayloads);
        NeoForge.EVENT_BUS.addListener(TraceSync::onChunkSent);
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(ChunkTraces.TYPE, ChunkTraces.STREAM_CODEC,
            (p, ctx) -> ctx.enqueueWork(() -> ClientTraceCache.accept(p.chunk(), p.points())));
        registrar.playToClient(ClearTraces.TYPE, ClearTraces.STREAM_CODEC,
            (p, ctx) -> ctx.enqueueWork(ClientTraceCache::clear));
    }

    public static boolean wearsGlass(LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity).map(c -> c.isEquipped(ModItems.READING_GLASS.get())).orElse(false);
    }

    private static void onChunkSent(ChunkWatchEvent.Sent event) {
        ServerPlayer player = event.getPlayer();
        if (!wearsGlass(player)) return;
        TraceStore store = event.getChunk().getExistingDataOrNull(Traces.STORE);
        if (store != null && !store.isEmpty()) send(player, event.getChunk(), store);
    }

    static void sendToWatchers(ServerLevel level, LevelChunk chunk) {
        TraceStore store = Traces.store(chunk);
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false)) {
            if (wearsGlass(player)) send(player, chunk, store);
        }
    }

    private static void send(ServerPlayer player, LevelChunk chunk, TraceStore store) {
        PacketDistributor.sendToPlayer(player, new ChunkTraces(chunk.getPos().pack(), store.toData()));
    }

    /** The Glass went on: send every loaded chunk around the player that has traces. */
    public static void sendAround(ServerPlayer player) {
        ServerLevel level = player.level();
        ChunkPos centre = player.chunkPosition();
        int r = Math.max(2, level.getServer().getPlayerList().getViewDistance());
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(centre.x() + dx, centre.z() + dz);
                if (chunk == null) continue;
                TraceStore store = chunk.getExistingDataOrNull(Traces.STORE);
                if (store != null && !store.isEmpty()) send(player, chunk, store);
            }
        }
    }

    /** The Glass came off. */
    public static void clear(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new ClearTraces(true));
    }
}
