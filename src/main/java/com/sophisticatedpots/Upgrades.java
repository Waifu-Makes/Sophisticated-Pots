package com.sophisticatedpots;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.upgrades.compacting.CompactingUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.IAutoCookingUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.ICookingUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.filter.FilterUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.stack.StackUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.voiding.VoidUpgradeItem;

/** Which upgrades a pot takes. */
final class Upgrades {
    private Upgrades() {}

    /** Sophisticated Storage's stack, filter, void, compacting and cooking upgrades. */
    static boolean accepts(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof MultiCookingItem) return true;
        if (item.getRegistryName() == null
                || !item.getRegistryName().getNamespace().equals("sophisticatedstorage")) {
            return false;
        }
        return item instanceof StackUpgradeItem || item instanceof VoidUpgradeItem
                || item instanceof FilterUpgradeItem || item instanceof CompactingUpgradeItem
                || item instanceof ICookingUpgradeItem || item instanceof IAutoCookingUpgradeItem;
    }
}
