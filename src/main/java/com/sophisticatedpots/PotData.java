package com.sophisticatedpots;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Saved upgrades and items of one pot. No Sophisticated types here, so it loads without them. */
public class PotData implements ICapabilitySerializable<CompoundTag> {
    /** Pots that currently hold upgrades or upgraded items. */
    static final Map<BlockEntity, PotData> ACTIVE = new ConcurrentHashMap<>();

    /** Null for the client's copy inside an open screen. */
    private final BlockEntity owner;
    private final LazyOptional<PotData> self = LazyOptional.of(() -> this);
    CompoundTag contents = new CompoundTag();
    CompoundTag settings = new CompoundTag();
    /** Data written by 0.5.0 and older, until the pot's storage takes it over. */
    CompoundTag legacy;
    /** The live PotStorage, created on demand. */
    Object storage;
    /** A harvest that found no slot willing to take it; kept so it is not rolled again. */
    java.util.List<net.minecraft.world.item.ItemStack> waiting;
    int viewers;
    /** Players on the gear page; a hopper pot holds its items so there is something to mark. */
    int settingsViewers;

    PotData(BlockEntity owner) {
        this.owner = owner;
    }

    private static boolean hasItems(CompoundTag contents, String key) {
        return !contents.getCompound(key).getList("Items", Tag.TAG_COMPOUND).isEmpty();
    }

    boolean hasUpgrades() {
        return hasItems(contents, "upgradeInventory")
                || legacy != null && !legacy.getList("upgrades", Tag.TAG_COMPOUND).isEmpty();
    }

    boolean isEmpty() {
        return legacy == null && !hasUpgrades() && !hasItems(contents, "inventory");
    }

    void changed() {
        if (owner == null) return;
        if (isEmpty()) {
            ACTIVE.remove(owner);
        } else {
            ACTIVE.put(owner, this);
        }
        owner.setChanged();
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> capability, @Nullable Direction side) {
        return SophisticatedPots.DATA.orEmpty(capability, self);
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = legacy == null ? new CompoundTag() : legacy.copy();
        tag.put("contents", contents.copy());
        tag.put("settings", settings.copy());
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        contents = tag.getCompound("contents").copy();
        settings = tag.getCompound("settings").copy();
        storage = null;
        legacy = null;
        if (tag.contains("upgrades") || tag.contains("stored")) {
            legacy = tag.copy();
            legacy.remove("contents");
            legacy.remove("settings");
        }
        if (owner != null && !isEmpty()) ACTIVE.put(owner, this);
    }
}
