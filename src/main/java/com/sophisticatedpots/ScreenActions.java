package com.sophisticatedpots;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;

/** Server side of the panel next to the pot screen. */
final class ScreenActions {
    static final int UPGRADE = 0;
    static final int STORED = 1;
    static final int FUEL = 2;
    /** Shift-click on an inventory slot: move that upgrade into the pot. */
    static final int INSTALL = 3;

    private ScreenActions() {}

    static CompoundTag snapshot(Pot pot, PotData data) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("slots", pot.upgradeSlots());
        tag.putBoolean("hopper", pot.isHopper());
        tag.putBoolean("smelts", Upgrades.smelts(data.upgrades));
        ListTag upgrades = new ListTag();
        data.upgrades.forEach(u -> upgrades.add(u.save(new CompoundTag())));
        tag.put("upgrades", upgrades);
        ListTag stored = new ListTag();
        for (PotData.Entry entry : data.stored) {
            CompoundTag item = entry.type.save(new CompoundTag());
            item.putInt("amount", entry.count);
            item.putInt("max", Upgrades.limit(data.upgrades, entry.type));
            stored.add(item);
        }
        tag.put("stored", stored);
        tag.put("fuel", data.fuel.save(new CompoundTag()));
        return tag;
    }

    static void click(ServerPlayer player, Net.Click click) {
        AbstractContainerMenu menu = player.containerMenu;
        if (player.isSpectator() || menu.containerId != click.menu() || !menu.stillValid(player)) return;
        BlockEntity be = Menus.pot(menu);
        Pot pot = be == null ? null : Pot.of(be);
        if (pot == null) return;
        PotData data = be.getCapability(SophisticatedPots.DATA).orElse(null);
        if (data == null || click.index() < 0) return;

        ItemStack carried = menu.getCarried();
        switch (click.area()) {
            case UPGRADE -> upgrade(player, menu, pot, data, carried, click);
            case STORED -> stored(player, menu, data, carried, click);
            case FUEL -> fuel(player, menu, data, carried, click);
            case INSTALL -> install(player, menu, pot, data, click.index());
            default -> {
                return;
            }
        }
        data.changed();
        menu.broadcastChanges();
    }

    private static void install(ServerPlayer player, AbstractContainerMenu menu, Pot pot, PotData data, int index) {
        if (index >= menu.slots.size() || data.upgrades.size() >= pot.upgradeSlots()) return;
        Slot slot = menu.getSlot(index);
        if (slot.container != player.getInventory() || !slot.mayPickup(player)
                || !Upgrades.accepts(slot.getItem())) {
            return;
        }
        data.upgrades.add(slot.remove(1));
        slot.setChanged();
    }

    private static void upgrade(ServerPlayer player, AbstractContainerMenu menu, Pot pot, PotData data,
                                ItemStack carried, Net.Click click) {
        if (!carried.isEmpty()) {
            if (Upgrades.accepts(carried) && data.upgrades.size() < pot.upgradeSlots()) {
                ItemStack one = carried.copy();
                one.setCount(1);
                data.upgrades.add(one);
                carried.shrink(1);
                menu.setCarried(carried);
            }
            return;
        }
        if (click.index() >= data.upgrades.size()) return;
        List<ItemStack> remaining = new ArrayList<>(data.upgrades);
        ItemStack removed = remaining.remove(click.index());
        for (PotData.Entry entry : data.stored) {
            if (entry.count > Upgrades.limit(remaining, entry.type)) {
                player.displayClientMessage(new TextComponent("Take items out of the pot first"), true);
                return;
            }
        }
        data.upgrades.remove(click.index());
        give(player, menu, removed, click.shift());
    }

    private static void stored(ServerPlayer player, AbstractContainerMenu menu, PotData data,
                               ItemStack carried, Net.Click click) {
        if (!carried.isEmpty() || click.index() >= data.stored.size()) return;
        PotData.Entry entry = data.stored.get(click.index());
        ItemStack stack = entry.type.copy();
        stack.setCount(Math.min(entry.count, stack.getMaxStackSize()));
        entry.count -= stack.getCount();
        if (entry.count <= 0) data.stored.remove(click.index());
        give(player, menu, stack, click.shift());
    }

    private static void fuel(ServerPlayer player, AbstractContainerMenu menu, PotData data,
                             ItemStack carried, Net.Click click) {
        if (carried.isEmpty()) {
            if (data.fuel.isEmpty()) return;
            give(player, menu, data.fuel, click.shift());
            data.fuel = ItemStack.EMPTY;
        } else if (PotEvents.isFuel(carried) && Upgrades.smelts(data.upgrades)
                && (data.fuel.isEmpty() || ItemStack.isSameItemSameTags(data.fuel, carried))) {
            int amount = Math.min(carried.getCount(), carried.getMaxStackSize() - data.fuel.getCount());
            if (amount <= 0) return;
            ItemStack next = carried.copy();
            next.setCount(data.fuel.getCount() + amount);
            data.fuel = next;
            carried.shrink(amount);
            menu.setCarried(carried);
        }
    }

    /** Shift-click goes to the inventory, a normal click to the cursor. */
    private static void give(ServerPlayer player, AbstractContainerMenu menu, ItemStack stack, boolean shift) {
        if (shift) {
            ItemHandlerHelper.giveItemToPlayer(player, stack);
        } else {
            menu.setCarried(stack);
        }
    }
}
