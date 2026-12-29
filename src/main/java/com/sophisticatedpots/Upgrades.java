package com.sophisticatedpots;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogic;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoSmeltingUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.SmeltingUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.filter.FilterUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.stack.StackUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.voiding.VoidUpgradeItem;

import java.lang.reflect.Method;
import java.util.List;

/** The only class touching Sophisticated Core; loaded only when Core is installed. */
final class Upgrades {
    private Upgrades() {}

    /** Only Sophisticated Storage's upgrades can be installed, not the Backpacks ones. */
    static boolean accepts(ItemStack stack) {
        Item item = stack.getItem();
        if (item.getRegistryName() == null
                || !item.getRegistryName().getNamespace().equals("sophisticatedstorage")) {
            return false;
        }
        return item instanceof StackUpgradeItem || item instanceof VoidUpgradeItem
                || item instanceof FilterUpgradeItem || isSmelting(item);
    }

    private static boolean isSmelting(Item item) {
        return item instanceof SmeltingUpgradeItem || item instanceof AutoSmeltingUpgradeItem;
    }

    static boolean smelts(List<ItemStack> upgrades) {
        return upgrades.stream().anyMatch(u -> isSmelting(u.getItem()));
    }

    /** Stack upgrades multiply each other, as in Sophisticated storages. */
    static int limit(List<ItemStack> upgrades, ItemStack stack) {
        return limit(upgrades, stack.getMaxStackSize());
    }

    static int limit(List<ItemStack> upgrades, int base) {
        double limit = base;
        if (limit > 1) {
            for (ItemStack upgrade : upgrades) {
                if (upgrade.getItem() instanceof StackUpgradeItem item) limit *= multiplier(item);
            }
        }
        return (int) Math.max(1, Math.min(limit, 1_000_000_000));
    }

    private static double multiplier(StackUpgradeItem item) {
        try {
            Method method = StackUpgradeItem.class.getDeclaredMethod("getStackSizeMultiplier");
            method.setAccessible(true);
            return (double) method.invoke(item);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unsupported Sophisticated Core version", e);
        }
    }

    /** False if any filter upgrade blocks this drop. */
    static boolean passesFilters(List<ItemStack> upgrades, ItemStack drop) {
        for (ItemStack upgrade : upgrades) {
            if (upgrade.getItem() instanceof FilterUpgradeItem item) {
                FilterLogic filter = new FilterLogic(upgrade.copy(), s -> {}, item.getFilterSlotCount());
                if (!filter.matchesFilter(drop)) return false;
            }
        }
        return true;
    }

    enum Voiding { NONE, OVERFLOW, ALL }

    static Voiding voiding(List<ItemStack> upgrades, ItemStack drop) {
        Voiding result = Voiding.NONE;
        for (ItemStack upgrade : upgrades) {
            if (upgrade.getItem() instanceof VoidUpgradeItem item) {
                FilterLogic filter = new FilterLogic(upgrade.copy(), s -> {}, item.getFilterSlotCount());
                filter.setAllowByDefault(true);
                if (!filter.matchesFilter(drop)) continue;
                boolean overflowOnly = !item.isVoidAnythingEnabled()
                        || upgrade.getTag() != null && upgrade.getTag().getBoolean("shouldVoidOverflow");
                if (!overflowOnly) return Voiding.ALL;
                result = Voiding.OVERFLOW;
            }
        }
        return result;
    }
}
