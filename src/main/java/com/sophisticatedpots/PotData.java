package com.sophisticatedpots;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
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

    /** Hopper pot tier, see PotTier. */
    int tier;
    /** The tier pots' extra soil and seed slots: soil, seed, soil, seed... */
    final SimpleContainer plants = new SimpleContainer(PotTier.MAX_EXTRA_PAIRS * 2);
    final int[] growth = new int[PotTier.MAX_EXTRA_PAIRS];
    /** The soil and seed each pair's growth belongs to. */
    final String[] growing = {"", "", ""};

    /** What each side of a hopper pot does, by Direction.get3DDataValue(). */
    final byte[] sides = defaultSides();
    /** Items a lowered config left no slot for; dropped at the pot. */
    final java.util.List<ItemStack> overflow = new java.util.ArrayList<>();
    private final LazyOptional<?>[] itemHandlers = new LazyOptional<?>[7];

    private static byte[] defaultSides() {
        byte[] sides = new byte[6];
        sides[Direction.DOWN.get3DDataValue()] = (byte) SideMode.OUTPUT.ordinal();
        return sides;
    }

    SideMode side(Direction side) {
        return SideMode.of(sides[side.get3DDataValue()]);
    }

    void cycleSide(Direction side, boolean backwards) {
        sides[side.get3DDataValue()] = (byte) side(side).next(backwards).ordinal();
        changed();
    }

    /** Kept per side so pipes can hold on to what they are given. */
    LazyOptional<?> itemHandler(int index, java.util.function.Supplier<LazyOptional<?>> make) {
        if (itemHandlers[index] == null) itemHandlers[index] = make.get();
        return itemHandlers[index];
    }

    PotData(BlockEntity owner) {
        this.owner = owner;
        plants.addListener(container -> changed());
    }

    boolean isClientCopy() {
        return owner == null;
    }

    private static boolean hasItems(CompoundTag contents, String key) {
        return !contents.getCompound(key).getList("Items", Tag.TAG_COMPOUND).isEmpty();
    }

    boolean hasUpgrades() {
        return tier > 0 || hasItems(contents, "upgradeInventory")
                || legacy != null && !legacy.getList("upgrades", Tag.TAG_COMPOUND).isEmpty();
    }

    boolean isEmpty() {
        return legacy == null && overflow.isEmpty() && !hasUpgrades() && !hasItems(contents, "inventory");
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
        tag.putInt("tier", tier);
        ListTag planted = new ListTag();
        for (int slot = 0; slot < plants.getContainerSize(); slot++) {
            if (plants.getItem(slot).isEmpty()) continue;
            CompoundTag entry = plants.getItem(slot).save(new CompoundTag());
            entry.putInt("Slot", slot);
            planted.add(entry);
        }
        tag.put("plants", planted);
        tag.putByteArray("sides", sides.clone());
        ListTag extra = new ListTag();
        for (ItemStack stack : overflow) {
            CompoundTag entry = stack.save(new CompoundTag());
            entry.putInt("amount", stack.getCount());
            extra.add(entry);
        }
        tag.put("overflow", extra);
        tag.putIntArray("growth", growth.clone());
        for (int i = 0; i < growing.length; i++) tag.putString("growing" + i, growing[i]);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        contents = tag.getCompound("contents").copy();
        settings = tag.getCompound("settings").copy();
        storage = null;
        legacy = null;
        tier = Math.max(0, Math.min(PotTier.MAX, tag.getInt("tier")));
        plants.clearContent();
        for (Tag t : tag.getList("plants", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            plants.setItem(entry.getInt("Slot"), ItemStack.of(entry));
        }
        byte[] modes = tag.getByteArray("sides");
        if (modes.length == sides.length) System.arraycopy(modes, 0, sides, 0, sides.length);
        overflow.clear();
        for (Tag t : tag.getList("overflow", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.of((CompoundTag) t);
            stack.setCount(((CompoundTag) t).getInt("amount"));
            if (!stack.isEmpty()) overflow.add(stack);
        }
        int[] saved = tag.getIntArray("growth");
        for (int i = 0; i < growth.length; i++) {
            growth[i] = i < saved.length ? saved[i] : 0;
            growing[i] = tag.getString("growing" + i);
        }
        if (tag.contains("upgrades") || tag.contains("stored")) {
            legacy = tag.copy();
            legacy.remove("contents");
            legacy.remove("settings");
        }
        if (owner != null && !isEmpty()) ACTIVE.put(owner, this);
    }
}
