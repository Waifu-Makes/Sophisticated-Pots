package com.sophisticatedpots;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;

/**
 * Client only: the tier colour on an upgraded pot, on the rim and the bottom corners like a barrel's.
 * Drawn over the pot, so one shape serves every colour, material and kind of botany pot.
 */
public class PotTrim {
    private static final RenderType TYPE = RenderType.entityCutoutNoCull(
            new ResourceLocation(SophisticatedPots.ID, "textures/misc/white.png"));
    /** Copper, iron, gold, diamond, netherite. */
    private static final int[] COLOURS = {0, 0xD87C56, 0xD6D6D6, 0xF4C22A, 0x46E0CE, 0x4A434B};
    private static final double RANGE = 64;
    /** How far the trim stands off the pot, so the two do not flicker. */
    private static final float LIFT = 0.03f; // in pixels

    @SubscribeEvent
    public void onUnload(WorldEvent.Unload event) {
        if (event.getWorld().isClientSide()) Net.potTiers.clear();
    }

    @SubscribeEvent
    public void render(RenderLevelLastEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || Net.potTiers.isEmpty()) return;
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        for (Map.Entry<BlockPos, Integer> entry : Net.potTiers.entrySet()) {
            BlockPos pos = entry.getKey();
            if (camera.distanceToSqr(Vec3.atCenterOf(pos)) > RANGE * RANGE) continue;
            if (!Pot.isPot(level.getBlockEntity(pos))) continue;
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            new Painter(buffers.getBuffer(TYPE), pose, COLOURS[entry.getValue()],
                    LevelRenderer.getLightColor(level, pos)).pot();
            pose.popPose();
        }
        buffers.endBatch(TYPE);
    }

    /** Paints the pot's trim one model pixel at a time. */
    private record Painter(VertexConsumer buffer, PoseStack pose, int colour, int light) {
        /** The pot's walls run from pixel 2 to 14 and up to 8. */
        void pot() {
            for (int i = 2; i < 14; i++) {
                // The top of the rim.
                top(i, 2);
                top(i, 13);
                if (i > 2 && i < 13) {
                    top(2, i);
                    top(13, i);
                }
                // One pixel down, outside.
                sides(i, 7);
                // And inside.
                if (i > 2 && i < 13) {
                    alongX(i, 7, 3, 0.8f);
                    alongX(i, 7, 13, 0.8f);
                    alongZ(i, 7, 3, 0.6f);
                    alongZ(i, 7, 13, 0.6f);
                }
            }
            // The bottom corners: three pixels along and one more up.
            for (int i = 0; i < 3; i++) {
                sides(2 + i, 0);
                sides(13 - i, 0);
            }
            sides(2, 1);
            sides(13, 1);
        }

        /** The same pixel on all four outer walls. */
        private void sides(int i, int y) {
            alongX(i, y, 2, 0.8f);
            alongX(i, y, 14, 0.8f);
            alongZ(i, y, 2, 0.6f);
            alongZ(i, y, 14, 0.6f);
        }

        private void top(int x, int z) {
            float y = 8;
            quad(shade(x, z, 1), x, y, z, x, y, z + 1, x + 1, y, z + 1, x + 1, y, z);
        }

        /** A pixel on a wall facing north or south. */
        private void alongX(int x, int y, float z, float light) {
            quad(shade(x, y, light), x, y, z, x + 1, y, z, x + 1, y + 1, z, x, y + 1, z);
        }

        /** A pixel on a wall facing east or west. */
        private void alongZ(int z, int y, float x, float light) {
            quad(shade(z, y, light), x, y, z, x, y, z + 1, x, y + 1, z + 1, x, y + 1, z);
        }

        /** A little unevenness from pixel to pixel, as on a barrel's metal. */
        private static float shade(int a, int b, float face) {
            int step = (a * 7 + b * 3) % 3;
            return face * (step == 0 ? 1 : step == 1 ? 0.9f : 1.08f);
        }

        /**
         * Lifts the pot's surfaces outwards. Faces that share an edge move it to the same place,
         * so no line of pot shows between them.
         */
        private static float side(float pixel) {
            if (pixel == 2) return 2 - LIFT;
            if (pixel == 14) return 14 + LIFT;
            if (pixel == 3) return 3 + LIFT;
            if (pixel == 13) return 13 - LIFT;
            return pixel;
        }

        private static float height(float pixel) {
            return pixel == 8 ? 8 + LIFT : pixel;
        }

        private void quad(float shade, float... corners) {
            Matrix4f matrix = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            int red = Math.min(255, (int) ((colour >> 16 & 255) * shade));
            int green = Math.min(255, (int) ((colour >> 8 & 255) * shade));
            int blue = Math.min(255, (int) ((colour & 255) * shade));
            for (int i = 0; i < 12; i += 3) {
                // Always lit as if facing up; the shade above stands in for the direction.
                buffer.vertex(matrix, side(corners[i]) / 16, height(corners[i + 1]) / 16, side(corners[i + 2]) / 16)
                        .color(red, green, blue, 255).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light).normal(normal, 0, 1, 0).endVertex();
            }
        }
    }
}
