package com.sophisticatedpots;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

import java.util.List;
import java.util.Random;

/** Common view of a normal or tiered botany pot. */
interface Pot {
    boolean ready();
    boolean isHopper();
    List<ItemStack> drops(Random random);
    void resetGrowth();
    Container container();
    int upgradeSlots();
    String namespace();
    boolean isSoil(ItemStack stack);
    boolean isSeed(ItemStack stack);

    static boolean isPot(BlockEntity be) {
        return of(be) != null;
    }

    static Pot of(BlockEntity be) {
        if (be instanceof net.darkhax.botanypots.block.BlockEntityBotanyPot pot) {
            return new NormalPot(pot);
        }
        return ModList.get().isLoaded("botanypotstiers") ? TieredPot.of(be) : null;
    }
}
