package com.sophisticatedpots;

import com.ultramega.botanypotstiers.TieredBotanyPotHelper;
import com.ultramega.botanypotstiers.block.TieredBlockEntityBotanyPot;
import net.minecraft.world.Container;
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
    public String namespace() {
        return "botanypotstiers";
    }

    @Override
    public int upgradeSlots() {
        return 3 + pot.tier.ordinal(); // Elite 3, Ultra 4, Creative 5
    }
}
