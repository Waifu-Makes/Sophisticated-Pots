package com.sophisticatedpots;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Upgrades, fuel and stored drops of one pot. Saved together with the pot. */
public class PotData implements ICapabilitySerializable<CompoundTag> {
    /** Pots that currently have at least one upgrade. */
    static final Map<BlockEntity, PotData> ACTIVE = new ConcurrentHashMap<>();
    static final int SLOTS = 12;

    /** Counts are kept apart from the stack because item NBT only holds a byte. */
    static final class Entry {
        final ItemStack type;
        int count;

        Entry(ItemStack stack, int count) {
            this.type = stack.copy();
            this.type.setCount(1);
            this.count = count;
        }
    }

    private final BlockEntity owner;
    private final LazyOptional<PotData> self = LazyOptional.of(() -> this);
    final List<ItemStack> upgrades = new ArrayList<>();
    final List<Entry> stored = new ArrayList<>();
    ItemStack fuel = ItemStack.EMPTY;
    int burnLeft;

    PotData(BlockEntity owner) {
        this.owner = owner;
    }

    void changed() {
        if (upgrades.isEmpty() && stored.isEmpty() && fuel.isEmpty()) {
            ACTIVE.remove(owner);
        } else {
            ACTIVE.put(owner, this);
        }
        owner.setChanged();
    }

    boolean hasRoom() {
        return stored.size() < SLOTS
                || stored.stream().anyMatch(e -> e.count < Upgrades.limit(upgrades, e.type));
    }

    /** Adds as much as fits, using at most maxSlots slots for this item; returns what did not fit. */
    int insert(ItemStack stack, int limit, int maxSlots) {
        int left = stack.getCount();
        int used = 0;
        for (Entry entry : stored) {
            if (ItemStack.isSameItemSameTags(entry.type, stack)) {
                used++;
                int moved = Math.max(0, Math.min(left, limit - entry.count));
                entry.count += moved;
                left -= moved;
            }
        }
        while (left > 0 && stored.size() < SLOTS && used < maxSlots) {
            int moved = Math.min(left, limit);
            stored.add(new Entry(stack, moved));
            left -= moved;
            used++;
        }
        return left;
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> capability, @Nullable Direction side) {
        return SophisticatedPots.DATA.orEmpty(capability, self);
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        ListTag upgradeList = new ListTag();
        upgrades.forEach(u -> upgradeList.add(u.save(new CompoundTag())));
        tag.put("upgrades", upgradeList);
        ListTag storedList = new ListTag();
        for (Entry entry : stored) {
            CompoundTag item = entry.type.save(new CompoundTag());
            item.putInt("amount", entry.count);
            storedList.add(item);
        }
        tag.put("stored", storedList);
        tag.put("fuel", fuel.save(new CompoundTag()));
        tag.putInt("burnLeft", burnLeft);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        upgrades.clear();
        stored.clear();
        for (Tag t : tag.getList("upgrades", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.of((CompoundTag) t);
            if (!stack.isEmpty()) upgrades.add(stack);
        }
        for (Tag t : tag.getList("stored", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.of((CompoundTag) t);
            if (!stack.isEmpty()) stored.add(new Entry(stack, ((CompoundTag) t).getInt("amount")));
        }
        fuel = ItemStack.of(tag.getCompound("fuel"));
        burnLeft = tag.getInt("burnLeft");
        if (!upgrades.isEmpty() || !stored.isEmpty() || !fuel.isEmpty()) ACTIVE.put(owner, this);
    }
}
