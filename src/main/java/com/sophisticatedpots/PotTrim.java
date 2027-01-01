package com.sophisticatedpots;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelLastEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;

/**
 * Client only: what is drawn over an upgraded pot. The tier colour on the rim and the bottom corners
 * like a barrel's, the plants of a pot with extra pairs, and the side colours while a wrench is held.
 * One shape serves every colour, material and kind of botany pot.
 */
public class PotTrim {
    private static final RenderType TYPE = RenderType.entityCutoutNoCull(
            new ResourceLocation(SophisticatedPots.ID, "textures/misc/white.png"));
    /** Copper, iron, gold, diamond, netherite. */
    private static final int[] COLOURS = {0, 0xD87C56, 0xD6D6D6, 0xF4C22A, 0x46E0CE, 0x4A434B};
    private static final double RANGE = 64;
    /** Where the plants stand, as parts of the block: the pot's own first, then the extra pairs. */
    private static final float[][] PLACES = {{0.34f, 0.34f}, {0.66f, 0.66f}, {0.66f, 0.34f}, {0.34f, 0.66f}};
    /** How far the trim stands off the pot, so the two do not flicker. */
    private static final float LIFT = 0.03f; // in pixels

    @SubscribeEvent
    public void onUnload(WorldEvent.Unload event) {
        if (event.getWorld().isClientSide()) Net.pots.clear();
    }

    /** The server describes the pots again when the chunk comes back. */
    @SubscribeEvent
    public void onChunkUnload(ChunkEvent.Unload event) {
        if (!event.getWorld().isClientSide()) return;
        ChunkPos chunk = event.getChunk().getPos();
        Net.pots.keySet().removeIf(pos -> new ChunkPos(pos).equals(chunk));
    }

    @SubscribeEvent
    public void render(RenderLevelLastEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || Net.pots.isEmpty()) return;
        boolean wrench = player.getMainHandItem().is(PotEvents.WRENCHES)
                || player.getOffhandItem().is(PotEvents.WRENCHES);
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        for (Map.Entry<BlockPos, Net.Seen> entry : Net.pots.entrySet()) {
            BlockPos pos = entry.getKey();
            if (camera.distanceToSqr(Vec3.atCenterOf(pos)) > RANGE * RANGE) continue;
            BlockEntity be = level.getBlockEntity(pos);
            Pot pot = be == null ? null : Pot.of(be);
            if (pot == null) continue;
            Net.Seen seen = entry.getValue();
            int light = LevelRenderer.getLightColor(level, pos);
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            if (seen.tier() > 0) {
                new Painter(buffers.getBuffer(TYPE), pose, COLOURS[seen.tier()], light).pot();
            }
            plants(level, pot, pos, seen, pose, buffers, light, event.getPartialTick());
            if (wrench && seen.sides().length == 6) {
                // Full brightness, so the colours read the same at night.
                for (Direction side : Direction.values()) {
                    int colour = SideMode.of(seen.sides()[side.get3DDataValue()]).colour & 0xFFFFFF;
                    new Painter(buffers.getBuffer(TYPE), pose, colour, LightTexture.FULL_BRIGHT).mark(side);
                }
            }
            pose.popPose();
        }
        buffers.endBatch();
    }

    /**
     * True when this pot has extra plants to show. Botany's one large plant is then left out (see the
     * renderer mixins) so that all of them can be drawn the same size.
     */
    public static boolean drawsAllPlants(BlockPos pos) {
        Net.Seen seen = Net.pots.get(pos);
        return seen != null && seen.plants().stream().anyMatch(plant -> !plant.seed().isEmpty());
    }

    /** The pot's own plant and the extra ones, two by two. */
    private static void plants(Level level, Pot pot, BlockPos pos, Net.Seen seen, PoseStack pose, MultiBufferSource buffers,
                               int light, float partialTick) {
        if (!drawsAllPlants(pos)) return;
        // Standing on the pot's own soil, or on the floor of an empty pot.
        float ground = pot.hasSoil() ? 0.4f : 0.07f;
        for (int pair = 0; pair <= seen.plants().size() && pair < PLACES.length; pair++) {
            ItemStack soil;
            ItemStack seed;
            float progress;
            if (pair == 0) {
                soil = pot.container().getItem(0);
                seed = pot.container().getItem(1);
                progress = pot.growth(partialTick);
            } else {
                Net.Plant plant = seen.plants().get(pair - 1);
                soil = plant.soil();
                seed = plant.seed();
                // Carried on from the last message; the server adds its ticks every tenth one.
                float since = Math.max(0, Math.min(10, level.getGameTime() - seen.time() + partialTick));
                progress = plant.needed() <= 0 ? 0 : Math.min(1, (plant.growth() + since) / plant.needed());
            }
            if (soil.isEmpty() && seed.isEmpty()) continue;
            pose.pushPose();
            pose.translate(PLACES[pair][0], ground, PLACES[pair][1]);
            pot.drawPlant(soil, seed, progress, pose, buffers, light);
            pose.popPose();
        }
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

        /**
         * The mark for one side while a wrench is held: a square in the middle of a wall, the four
         * corners of the rim for the top and a line along the foot of every wall for the bottom.
         */
        void mark(Direction side) {
            if (side == Direction.UP) {
                for (int x : new int[] {2, 13}) {
                    for (int z : new int[] {2, 13}) {
                        flat(x, 8.1f, z);
                    }
                }
                return;
            }
            if (side == Direction.DOWN) {
                for (int i = 5; i < 11; i++) sides(i, 0);
                return;
            }
            for (int i = 6; i < 10; i++) {
                for (int y = 2; y < 6; y++) {
                    switch (side) {
                        case NORTH -> alongX(i, y, 2 - LIFT, 1);
                        case SOUTH -> alongX(i, y, 14 + LIFT, 1);
                        case WEST -> alongZ(i, y, 2 - LIFT, 1);
                        default -> alongZ(i, y, 14 + LIFT, 1);
                    }
                }
            }
        }

        private void flat(float x, float y, float z) {
            quad(1, x, y, z, x, y, z + 1, x + 1, y, z + 1, x + 1, y, z);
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
