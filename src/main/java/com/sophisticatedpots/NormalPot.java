package com.sophisticatedpots;

import net.darkhax.botanypots.BotanyPotHelper;
import net.darkhax.botanypots.block.BlockEntityBotanyPot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

record NormalPot(BlockEntityBotanyPot pot) implements Pot {
    @Override
    public boolean isHopper() {
        return pot.isHopper();
    }

    @Override
    public boolean ready() {
        return pot.isCropHarvestable() && pot.getCrop() != null;
    }

    @Override
    public List<ItemStack> drops(Random random) {
        return BotanyPotHelper.generateDrop(random, pot.getLevel(), pot.getBlockPos(), pot, pot.getCrop());
    }

    @Override
    public void resetGrowth() {
        pot.resetGrowth();
    }

    @Override
    public BlockEntity blockEntity() {
        return pot;
    }

    @Override
    public Container container() {
        return pot.getInventory();
    }

    @Override
    public boolean isSoil(ItemStack stack) {
        return BotanyPotHelper.findSoil(pot.getLevel(), pot.getBlockPos(), pot, stack) != null;
    }

    @Override
    public boolean isSeed(ItemStack stack) {
        return BotanyPotHelper.findCrop(pot.getLevel(), pot.getBlockPos(), pot, stack) != null;
    }

    @Override
    public void tooltip(List<Component> lines, ItemStack stack, int slot, ItemStack partner, boolean advanced) {
        Level level = pot.getLevel();
        BlockPos pos = pot.getBlockPos();
        var soil = BotanyPotHelper.findSoil(level, pos, pot, slot == 1 ? partner : stack);
        var crop = BotanyPotHelper.findCrop(level, pos, pot, slot == 0 ? partner : stack);
        if (slot == 0) {
            if (soil == null) {
                lines.add(PotText.warning("invalid_soil"));
            } else if (crop == null) {
                lines.add(PotText.warning("missing_seed"));
            } else if (!BotanyPotHelper.canCropGrow(level, pos, pot, soil, crop)) {
                lines.add(PotText.warning("incorrect_soil"));
            } else {
                lines.add(PotText.modifier(soil.getGrowthModifier(level, pos, pot, crop)));
            }
        } else if (slot == 1) {
            if (crop == null) {
                lines.add(PotText.warning("invalid_seed"));
            } else if (soil == null) {
                lines.add(PotText.warning("missing_soil"));
            } else if (!BotanyPotHelper.canCropGrow(level, pos, pot, soil, crop)) {
                lines.add(PotText.warning("incorrect_seed"));
            }
        } else {
            if (soil != null) {
                lines.add(PotText.item("soil_item"));
                if (advanced) lines.add(PotText.id("soil_id", soil.getId()));
            }
            if (crop != null) {
                lines.add(PotText.item("seed_item"));
                if (advanced) lines.add(PotText.id("crop_id", crop.getId()));
            }
        }
    }

    @Override
    public int growthTicks(ItemStack soilStack, ItemStack seed) {
        Level level = pot.getLevel();
        BlockPos pos = pot.getBlockPos();
        var soil = BotanyPotHelper.findSoil(level, pos, pot, soilStack);
        var crop = BotanyPotHelper.findCrop(level, pos, pot, seed);
        if (soil == null || crop == null || !BotanyPotHelper.canCropGrow(level, pos, pot, soil, crop)) return -1;
        return BotanyPotHelper.getRequiredGrowthTicks(level, pos, pot, crop, soil);
    }

    @Override
    public boolean hasSoil() {
        return pot.getSoil() != null;
    }

    @Override
    public int progress() {
        if (pot.getSoil() == null || pot.getCrop() == null || !pot.areGrowthConditionsMet()) return -1;
        int needed = pot.getInventory().getRequiredGrowthTime();
        return needed <= 0 ? -1 : Math.max(0, Math.min(100, pot.getGrowthTime() * 100 / needed));
    }

    @Override
    public float growth(float partialTick) {
        int needed = pot.getInventory().getRequiredGrowthTime();
        return needed <= 0 ? 0 : Math.max(0, Math.min(1, (pot.getGrowthTime() + partialTick) / needed));
    }

    @Override
    public void drawPlant(ItemStack soilStack, ItemStack seed, float progress, com.mojang.blaze3d.vertex.PoseStack pose,
                          net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        Level level = pot.getLevel();
        BlockPos pos = pot.getBlockPos();
        var soil = BotanyPotHelper.findSoil(level, pos, pot, soilStack);
        var crop = BotanyPotHelper.findCrop(level, pos, pot, seed);
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        if (soil != null) {
            pose.pushPose();
            pose.scale(0.3f, 0.04f, 0.3f);
            pose.translate(-0.5, 0, -0.5);
            net.darkhax.botanypots.data.displaystate.render.DisplayStateRenderer.renderState(
                    soil.getDisplayState(level, pos, pot), pose, level, pos, buffers, light, overlay, progress);
            pose.popPose();
        }
        if (soil != null && crop != null && BotanyPotHelper.canCropGrow(level, pos, pot, soil, crop)) {
            float size = 0.28f * (0.4f + 0.6f * progress);
            pose.pushPose();
            pose.translate(0, 0.04, 0);
            pose.scale(size, size, size);
            pose.translate(-0.5, 0, -0.5);
            for (var state : crop.getDisplayState(level, pos, pot)) {
                net.darkhax.botanypots.data.displaystate.render.DisplayStateRenderer.renderState(
                        state, pose, level, pos, buffers, light, overlay, progress);
                pose.translate(0, 1, 0);
            }
            pose.popPose();
        }
    }

    @Override
    public List<ItemStack> drops(Random random, ItemStack seed) {
        var crop = BotanyPotHelper.findCrop(pot.getLevel(), pot.getBlockPos(), pot, seed);
        List<ItemStack> result = new ArrayList<>();
        if (crop == null) return result;
        for (ItemStack stack : BotanyPotHelper.generateDrop(random, pot.getLevel(), pot.getBlockPos(), pot, crop)) {
            ItemStack copy = stack.copy();
            result.add(copy);
        }
        return result;
    }

    @Override
    public String namespace() {
        return "botanypots";
    }

    @Override
    public int upgradeSlots() {
        return 1; // like a wooden barrel
    }
}
