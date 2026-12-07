package com.oculifelis.atramentum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.data.Tables;
import com.oculifelis.atramentum.trace.ClientTraceCache;
import com.oculifelis.atramentum.trace.TraceStore;
import com.oculifelis.atramentum.trace.TraceSync;
import com.oculifelis.atramentum.trace.Traces;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Draws one glyph per trace point within 24 blocks while the local player wears the Reading Glass. The glyph and colour
 * come from the point's strongest kind, the opacity from its tier.
 */
public final class GlyphRenderer {
    private GlyphRenderer() {}

    public static final Identifier SHEET = Atramentum.id("textures/misc/glyphs.png");
    private static final double RANGE = 24;
    /** Half the quad size: 0.35 for an 8px cell, scaled by 11/8 for the 11px outlined cells so each rune pixel keeps its size. */
    private static final float SIZE = 0.35F * 11F / 8F;
    private static final int CELLS = 8;
    private static final int FULL_BRIGHT = 0xF000F0;

    private record Glyph(double x, double y, double z, int index, int argb) {}

    static void onSubmit(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !TraceSync.wearsGlass(mc.player)) return;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        long now = mc.level.getGameTime();
        List<Glyph> glyphs = new ArrayList<>();
        for (Map.Entry<Long, TraceStore> chunk : ClientTraceCache.all().entrySet()) {
            TraceStore store = chunk.getValue();
            for (long cell : store.cells()) {
                double[] c = TraceStore.centre(cell);
                double dx = c[0] - cam.x, dy = c[1] - cam.y, dz = c[2] - cam.z;
                if (dx * dx + dy * dy + dz * dz > RANGE * RANGE) continue;
                TraceStore.Reading top = store.strongest(cell, Traces.HALF_LIFE, now);
                if (top == null) continue;
                int tier = Tables.tierIndex(top.strength());
                if (tier < 0) continue;
                Tables.Kind kind = Tables.kind(top.kind());
                int colour = kind == null ? 0x2b2118 : kind.colour();
                int index = kind == null ? 0 : kind.glyph();
                int alpha = Math.round(Tables.tier(tier).alpha() * 255);
                glyphs.add(new Glyph(dx, dy, dz, index, (alpha << 24) | colour));
            }
        }
        if (glyphs.isEmpty()) return;
        var orientation = event.getLevelRenderState().cameraRenderState.orientation;
        PoseStack pose = event.getPoseStack();
        for (Glyph g : glyphs) {
            pose.pushPose();
            pose.translate(g.x, g.y, g.z);
            pose.mulPose(orientation);
            float u0 = (g.index % CELLS) / (float) CELLS, v0 = (g.index / CELLS % CELLS) / (float) CELLS;
            float u1 = u0 + 1F / CELLS, v1 = v0 + 1F / CELLS;
            int argb = g.argb;
            event.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(SHEET), (p, vc) -> {
                vc.addVertex(p, -SIZE, -SIZE, 0).setColor(argb).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(FULL_BRIGHT).setNormal(p, 0, 1, 0);
                vc.addVertex(p, SIZE, -SIZE, 0).setColor(argb).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(FULL_BRIGHT).setNormal(p, 0, 1, 0);
                vc.addVertex(p, SIZE, SIZE, 0).setColor(argb).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(FULL_BRIGHT).setNormal(p, 0, 1, 0);
                vc.addVertex(p, -SIZE, SIZE, 0).setColor(argb).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(FULL_BRIGHT).setNormal(p, 0, 1, 0);
            });
            pose.popPose();
        }
    }
}
