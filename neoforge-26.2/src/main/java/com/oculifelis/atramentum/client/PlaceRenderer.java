package com.oculifelis.atramentum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.place.WrittenPlace;
import com.oculifelis.atramentum.place.WrittenPlaces;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/** Draws each Written Place as a page lying flat on its block face, lit like the block in front of it. */
public final class PlaceRenderer {
    private PlaceRenderer() {}

    public static final Identifier PAGE = Atramentum.id("textures/misc/place.png");
    private static final int CHUNKS = 4;
    private static final float HALF = 0.35F;

    static void onSubmit(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        int cx = ((int) Math.floor(cam.x)) >> 4, cz = ((int) Math.floor(cam.z)) >> 4;
        PoseStack pose = event.getPoseStack();
        for (int dx = -CHUNKS; dx <= CHUNKS; dx++) {
            for (int dz = -CHUNKS; dz <= CHUNKS; dz++) {
                if (!(mc.level.getChunk(cx + dx, cz + dz, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
                for (WrittenPlace place : WrittenPlaces.places(chunk)) {
                    BlockPos pos = place.blockPos();
                    Direction face = place.direction();
                    int light = net.minecraft.util.LightCoordsUtil.getLightCoords(mc.level, pos.relative(face));
                    pose.pushPose();
                    pose.translate(pos.getX() + 0.5 - cam.x + face.getStepX() * 0.502,
                        pos.getY() + 0.5 - cam.y + face.getStepY() * 0.502,
                        pos.getZ() + 0.5 - cam.z + face.getStepZ() * 0.502);
                    pose.mulPose(face.getRotation());
                    event.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(PAGE), (p, vc) -> {
                        vc.addVertex(p, -HALF, 0, -HALF).setColor(0xFFFFFFFF).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light).setNormal(p, 0, 1, 0);
                        vc.addVertex(p, -HALF, 0, HALF).setColor(0xFFFFFFFF).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light).setNormal(p, 0, 1, 0);
                        vc.addVertex(p, HALF, 0, HALF).setColor(0xFFFFFFFF).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light).setNormal(p, 0, 1, 0);
                        vc.addVertex(p, HALF, 0, -HALF).setColor(0xFFFFFFFF).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light).setNormal(p, 0, 1, 0);
                    });
                    pose.popPose();
                }
            }
        }
    }
}
