package com.sophisticatedpots;

import com.ultramega.botanypotstiers.TieredBotanyPotHelper;
import com.ultramega.botanypotstiers.block.TieredBlockEntityBotanyPot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Only loaded when Botany Pots Tiers is installed. */
record TieredPot(TieredBlockEntityBotanyPot pot) implements Pot {
    static Pot of(BlockEntity be) {
        return be instanceof TieredBlockEntityBotanyPot tiered ? new TieredPot(tiered) : null;
    }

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
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack stack : TieredBotanyPotHelper.generateDrop(random, pot.getLevel(), pot.getBlockPos(), pot, pot.getCrop())) {
            ItemStack copy = stack.copy();
            copy.setCount(copy.getCount() * pot.tier.getMultiplier());
            result.add(copy);
        }
        return result;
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
        return TieredBotanyPotHelper.findSoil(pot.getLevel(), pot.getBlockPos(), pot, stack) != null;
    }

    @Override
    public boolean isSeed(ItemStack stack) {
        return TieredBotanyPotHelper.findCrop(pot.getLevel(), pot.getBlockPos(), pot, stack) != null;
    }

    @Override
    public void tooltip(List<Component> lines, ItemStack stack, int slot, ItemStack partner, boolean advanced) {
        Level level = pot.getLevel();
        BlockPos pos = pot.getBlockPos();
        var soil = TieredBotanyPotHelper.findSoil(level, pos, pot, slot == 1 ? partner : stack);
        var crop = TieredBotanyPotHelper.findCrop(level, pos, pot, slot == 0 ? partner : stack);
        if (slot == 0) {
            if (soil == null) {
                lines.add(PotText.warning("invalid_soil"));
            } else if (crop == null) {
                lines.add(PotText.warning("missing_seed"));
            } else if (!TieredBotanyPotHelper.canCropGrow(level, pos, pot, soil, crop)) {
                lines.add(PotText.warning("incorrect_soil"));
            } else {
                lines.add(PotText.modifier(soil.getGrowthModifier(level, pos, pot, crop)));
            }
        } else if (slot == 1) {
            if (crop == null) {
                lines.add(PotText.warning("invalid_seed"));
            } else if (soil == null) {
                lines.add(PotText.warning("missing_soil"));
            } else if (!TieredBotanyPotHelper.canCropGrow(level, pos, pot, soil, crop)) {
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
        var soil = TieredBotanyPotHelper.findSoil(level, pos, pot, soilStack);
        var crop = TieredBotanyPotHelper.findCrop(level, pos, pot, seed);
        if (soil == null || crop == null || !TieredBotanyPotHelper.canCropGrow(level, pos, pot, soil, crop)) return -1;
        return TieredBotanyPotHelper.getRequiredGrowthTicks(level, pos, pot, crop, soil);
    }

    @Override
    public List<ItemStack> drops(Random random, ItemStack seed) {
        var crop = TieredBotanyPotHelper.findCrop(pot.getLevel(), pot.getBlockPos(), pot, seed);
        List<ItemStack> result = new ArrayList<>();
        if (crop == null) return result;
        for (ItemStack stack : TieredBotanyPotHelper.generateDrop(random, pot.getLevel(), pot.getBlockPos(), pot, crop)) {
            ItemStack copy = stack.copy();
            copy.setCount(copy.getCount() * pot.tier.getMultiplier());
            result.add(copy);
        }
        return result;
    }

    @Override
    public String namespace() {
        return "botanypotstiers";
    }

    @Override
    public int upgradeSlots() {
        return 3 + pot.tier.ordinal(); // Elite 3, Ultra 4, Creative 5
    }
}
