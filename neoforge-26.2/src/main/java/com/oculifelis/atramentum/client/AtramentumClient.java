package com.oculifelis.atramentum.client;

import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.trace.ClientTraceCache;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client setup: glyphs, and dropping cached traces when the player leaves a level. */
@Mod(value = Atramentum.ID, dist = Dist.CLIENT)
public final class AtramentumClient {
    public AtramentumClient(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(GlyphRenderer::onSubmit);
        NeoForge.EVENT_BUS.addListener(PlaceRenderer::onSubmit);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientTraceCache.clear());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.Clone e) -> ClientTraceCache.clear());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) ClientTraceCache.remove(e.getChunk().getPos().pack());
        });
    }
}
