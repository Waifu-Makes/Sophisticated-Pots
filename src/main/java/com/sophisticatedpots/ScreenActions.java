package com.sophisticatedpots;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Installing the first upgrade from the botany pot's own screen. */
final class ScreenActions {
    /** Click on an empty upgrade slot with the upgrade on the cursor. */
    static final int UPGRADE = 0;
    /** Shift-click on an inventory slot. */
    static final int INSTALL = 1;
    /** The arrow on the settings page. */
    static final int BACK = 2;

    /** A side on the gear page's side tab; shift goes backwards. */
    static final int SIDE = 3;

    private ScreenActions() {}

    static CompoundTag snapshot(Pot pot) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("slots", pot.upgradeSlots());
        return tag;
    }

    static void click(ServerPlayer player, Net.Click click) {
        AbstractContainerMenu menu = player.containerMenu;
        if (player.isSpectator() || menu.containerId != click.menu() || !menu.stillValid(player)) return;
        if (click.area() == BACK) {
            if (menu instanceof PotSettingsMenu settings) back(player, settings);
            return;
        }
        if (click.area() == SIDE) {
            if (menu instanceof PotSettingsMenu settings && click.index() >= 0 && click.index() < 6) {
                settings.cycleSide(Direction.from3DDataValue(click.index()), click.shift());
            }
            return;
        }
        BlockEntity be = Menus.pot(menu);
        Pot pot = be == null ? null : Pot.of(be);
        if (pot == null) return;
        PotData data = be.getCapability(SophisticatedPots.DATA).orElse(null);
        if (data == null || click.index() < 0) return;
        PotStorage storage = PotStorage.of(data, pot.upgradeSlots());

        if (click.area() == UPGRADE) {
            ItemStack carried = menu.getCarried();
            if (!storage.install(carried)) return;
            carried.shrink(1);
            menu.setCarried(carried);
        } else if (click.area() == INSTALL && click.index() < menu.slots.size()) {
            Slot slot = menu.getSlot(click.index());
            if (slot.container != player.getInventory() || !slot.mayPickup(player)
                    || !storage.install(slot.getItem())) {
                return;
            }
            slot.remove(1);
            slot.setChanged();
        }
        menu.broadcastChanges();
    }

    private static void back(ServerPlayer player, PotSettingsMenu settings) {
        BlockEntity be = player.level.getBlockEntity(settings.getBlockPosition());
        Pot pot = be == null ? null : Pot.of(be);
        if (pot == null) return;
        be.getCapability(SophisticatedPots.DATA).ifPresent(data -> PotMenu.open(player, be, pot, data));
    }
}
