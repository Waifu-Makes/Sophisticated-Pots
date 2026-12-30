package com.sophisticatedpots;

import net.minecraft.network.chat.Component;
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
    BlockEntity blockEntity();
    int upgradeSlots();
    String namespace();
    boolean isSoil(ItemStack stack);
    boolean isSeed(ItemStack stack);
    /** The lines Botany Pots adds to a tooltip in its own window: slot 0 soil, 1 seed, -1 any other. */
    void tooltip(List<Component> lines, ItemStack stack, int slot, ItemStack partner, boolean advanced);
    /** Ticks a soil and seed take to grow in this pot, or -1 if they will not. */
    int growthTicks(ItemStack soil, ItemStack seed);
    /** One harvest of a seed growing beside the pot's own. */
    List<ItemStack> drops(Random random, ItemStack seed);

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
