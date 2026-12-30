package com.sophisticatedpots;

import net.darkhax.botanypots.BotanyPotHelper;
import net.darkhax.botanypots.block.BlockEntityBotanyPot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;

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
    public void tooltip(List<Component> lines, ItemStack stack, int slot, boolean advanced) {
        Level level = pot.getLevel();
        BlockPos pos = pot.getBlockPos();
        if (slot == 0) {
            if (!pot.isValidSoil(stack)) {
                lines.add(PotText.warning("invalid_soil"));
                return;
            }
            var soil = BotanyPotHelper.findSoil(level, pos, pot, stack);
            if (soil == null) return;
            if (pot.getCrop() == null) {
                lines.add(PotText.warning("missing_seed"));
            } else if (!BotanyPotHelper.canCropGrow(level, pos, pot, soil, pot.getCrop())) {
                lines.add(PotText.warning("incorrect_soil"));
            } else {
                lines.add(PotText.modifier(soil.getGrowthModifier(level, pos, pot, pot.getCrop())));
            }
        } else if (slot == 1) {
            if (!pot.isValidSeed(stack)) lines.add(PotText.warning("invalid_seed"));
            var crop = BotanyPotHelper.findCrop(level, pos, pot, stack);
            if (crop == null) return;
            if (pot.getSoil() == null) {
                lines.add(PotText.warning("missing_soil"));
            } else if (!BotanyPotHelper.canCropGrow(level, pos, pot, pot.getSoil(), crop)) {
                lines.add(PotText.warning("incorrect_seed"));
            }
        } else {
            var soil = BotanyPotHelper.findSoil(level, pos, pot, stack);
            if (soil != null) {
                lines.add(PotText.item("soil_item"));
                if (advanced) lines.add(PotText.id("soil_id", soil.getId()));
            }
            var crop = BotanyPotHelper.findCrop(level, pos, pot, stack);
            if (crop != null) {
                lines.add(PotText.item("seed_item"));
                if (advanced) lines.add(PotText.id("crop_id", crop.getId()));
            }
        }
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
