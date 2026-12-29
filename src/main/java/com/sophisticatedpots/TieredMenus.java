package com.sophisticatedpots;

import com.ultramega.botanypotstiers.block.inv.TieredBotanyPotMenu;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Only loaded when Botany Pots Tiers is installed. */
final class TieredMenus {
    private TieredMenus() {}

    static boolean is(AbstractContainerMenu menu) {
        return menu instanceof TieredBotanyPotMenu;
    }

    static BlockEntity pot(AbstractContainerMenu menu) {
        return menu instanceof TieredBotanyPotMenu tiered ? tiered.getPotInventory().getPotEntity() : null;
    }
}
