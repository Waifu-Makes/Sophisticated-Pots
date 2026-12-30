package com.sophisticatedpots;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SlotSuppliedHandler;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogic;
import net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogicContainer;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.CookingLogic;

import java.util.ArrayList;
import java.util.List;

class MultiCookingContainer extends UpgradeContainerBase<MultiCookingWrapper, MultiCookingContainer> {
    static final UpgradeContainerType<MultiCookingWrapper, MultiCookingContainer> TYPE =
            new UpgradeContainerType<>(MultiCookingContainer::new);

    final FilterLogicContainer<FilterLogic> inputFilter;
    final FilterLogicContainer<FilterLogic> fuelFilter;
    final List<Slot> inputs = new ArrayList<>();
    final List<Slot> outputs = new ArrayList<>();
    final Slot fuel;

    MultiCookingContainer(Player player, int containerId, MultiCookingWrapper wrapper,
                          UpgradeContainerType<MultiCookingWrapper, MultiCookingContainer> type) {
        super(player, containerId, wrapper, type);
        inputFilter = new FilterLogicContainer<>(() -> upgradeWrapper.inputFilter(), this, slots::add);
        fuelFilter = new FilterLogicContainer<>(() -> upgradeWrapper.fuelFilter(), this, slots::add);
        for (int i = 0; i < wrapper.laneCount(); i++) {
            int lane = i;
            inputs.add(add(new SlotSuppliedHandler(() -> upgradeWrapper.lane(lane).getCookingInventory(),
                    CookingLogic.COOK_INPUT_SLOT, -100, -100)));
            outputs.add(add(new SlotSuppliedHandler(() -> upgradeWrapper.lane(lane).getCookingInventory(),
                    CookingLogic.COOK_OUTPUT_SLOT, -100, -100) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            }));
        }
        fuel = add(new SlotSuppliedHandler(() -> upgradeWrapper.fuel(), 0, -100, -100));
    }

    private Slot add(Slot slot) {
        slots.add(slot);
        return slot;
    }

    @Override
    public void handleMessage(CompoundTag data) {
        inputFilter.handleMessage(data);
    }
}
