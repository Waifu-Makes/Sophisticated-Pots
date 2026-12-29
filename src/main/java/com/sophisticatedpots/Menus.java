package com.sophisticatedpots;

import net.darkhax.botanypots.block.inv.BotanyPotMenu;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

/** Recognises the two pot menus. */
final class Menus {
    private Menus() {}

    static boolean isPotMenu(AbstractContainerMenu menu) {
        return menu instanceof BotanyPotMenu
                || ModList.get().isLoaded("botanypotstiers") && TieredMenus.is(menu);
    }

    /** Server side only: the pot a menu belongs to. */
    static BlockEntity pot(AbstractContainerMenu menu) {
        if (menu instanceof BotanyPotMenu normal) return normal.getPotInventory().getPotEntity();
        return ModList.get().isLoaded("botanypotstiers") ? TieredMenus.pot(menu) : null;
    }
}
