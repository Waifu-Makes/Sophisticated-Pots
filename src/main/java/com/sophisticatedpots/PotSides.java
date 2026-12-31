package com.sophisticatedpots;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.p3pp3rf1y.sophisticatedcore.api.IIOFilterUpgrade;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.CookingLogic;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.ICookingUpgrade;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Set;

/** How items get in and out of an upgraded hopper pot, by side. Pipes, hoppers and the pot itself use it. */
public final class PotSides {
    private PotSides() {}

    /** TEMPORARY: what pipes ask and what they are told, once each. */
    private static final Set<String> SEEN = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static void trace(String line) {
        if (Boolean.getBoolean("sophisticatedpots.debug") && SEEN.add(line)) {
            org.apache.logging.log4j.LogManager.getLogger("sppipe").info("SPPIPE " + line);
        }
    }

    /** The handler to offer on this side, or null to leave the pot as Botany made it. */
    @Nullable
    public static LazyOptional<?> handler(BlockEntity be, @Nullable Direction side) {
        if (!SophisticatedPots.active() || !Pot.isPot(be)) return null;
        PotData seen = be.getCapability(SophisticatedPots.DATA).orElse(null);
        trace("handler " + be.getBlockPos().toShortString() + " " + side + " data=" + (seen != null)
                + " upgrades=" + (seen != null && seen.hasUpgrades()) + " hopper=" + Pot.of(be).isHopper()
                + " client=" + (be.getLevel() != null && be.getLevel().isClientSide));
        PotData data = be.getCapability(SophisticatedPots.DATA).orElse(null);
        // Normal pots never gain automation, whatever their upgrades.
        if (data == null || !data.hasUpgrades() || !Pot.of(be).isHopper()) return null;
        return data.itemHandler(side == null ? 6 : side.get3DDataValue(),
                () -> LazyOptional.of(() -> new Side(be, data, side)));
    }

    /** True when the pot's own push downwards has to be held back. */
    public static boolean blocksOwnExport(BlockEntity be) {
        if (!SophisticatedPots.active()) return false;
        PotData data = be.getCapability(SophisticatedPots.DATA).orElse(null);
        return data != null && data.hasUpgrades() && data.side(Direction.DOWN) != SideMode.OUTPUT;
    }

    /** Pushes out of Output sides and pulls into Input and Fuel sides. */
    static void transfer(Level level, BlockPos pos, BlockEntity be, PotData data) {
        for (Direction direction : Direction.values()) {
            SideMode mode = data.side(direction);
            if (mode == SideMode.NONE) continue;
            // While the gear page is open the items stay put, so there is something to mark.
            if (mode == SideMode.OUTPUT && data.settingsViewers > 0) continue;
            BlockEntity neighbour = level.getBlockEntity(pos.relative(direction));
            if (neighbour == null) continue;
            IItemHandler other = neighbour.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,
                    direction.getOpposite()).orElse(null);
            if (other == null) continue;
            Side own = new Side(be, data, direction);
            if (mode == SideMode.OUTPUT) {
                push(own, other);
            } else {
                pull(other, own);
            }
        }
    }

    private static void push(IItemHandler source, IItemHandler target) {
        int stacks = PotConfig.STACKS_PER_TRANSFER.get();
        for (int slot = 0; slot < source.getSlots() && stacks > 0; slot++) {
            ItemStack offered = source.extractItem(slot, Integer.MAX_VALUE, true);
            if (offered.isEmpty()) continue;
            int inserted = offered.getCount()
                    - ItemHandlerHelper.insertItemStacked(target, offered.copy(), false).getCount();
            if (inserted > 0) {
                source.extractItem(slot, inserted, false);
                stacks--;
            }
        }
    }

    private static void pull(IItemHandler source, IItemHandler target) {
        int stacks = PotConfig.STACKS_PER_TRANSFER.get();
        for (int slot = 0; slot < source.getSlots() && stacks > 0; slot++) {
            ItemStack offered = source.extractItem(slot, 64, true);
            if (offered.isEmpty()) continue;
            int wanted = offered.getCount() - target.insertItem(0, offered.copy(), true).getCount();
            if (wanted <= 0) continue;
            ItemStack taken = source.extractItem(slot, wanted, false);
            ItemStack rest = target.insertItem(0, taken, false);
            if (!rest.isEmpty()) ItemHandlerHelper.insertItemStacked(source, rest, false);
            stacks--;
        }
    }

    private static final class Side implements IItemHandler {
        private final BlockEntity be;
        private final PotData data;
        private final Direction side;

        private Side(BlockEntity be, PotData data, @Nullable Direction side) {
            this.be = be;
            this.data = data;
            this.side = side;
        }

        /** Asked every time: the player can change a side while a pipe holds this. */
        private SideMode mode() {
            if (be.isRemoved() || !data.hasUpgrades()) return SideMode.NONE;
            return side == null ? SideMode.OUTPUT : data.side(side);
        }

        private PotStorage storage() {
            return PotStorage.of(data, Pot.of(be).upgradeSlots());
        }

        @Override
        public int getSlots() {
            return switch (mode()) {
                case NONE -> data.hasUpgrades() && !be.isRemoved() && side != null ? 1 : 0;
                case INPUT, FUEL -> 1;
                case OUTPUT -> storage().getInventoryForInputOutput().getSlots();
            };
        }

        @Nonnull
        @Override
        public ItemStack getStackInSlot(int slot) {
            if (mode() != SideMode.OUTPUT) return ItemStack.EMPTY;
            PotStorage storage = storage();
            IItemHandler items = storage.getInventoryForInputOutput();
            if (slot < 0 || slot >= items.getSlots() || kept(storage).contains(slot)) return ItemStack.EMPTY;
            return items.getStackInSlot(slot);
        }

        /** Memorised stock stays in the pot, unless an output filter says what may leave. */
        private static Set<Integer> kept(PotStorage storage) {
            boolean filtered = storage.getUpgradeHandler().getWrappersThatImplement(IIOFilterUpgrade.class)
                    .stream().anyMatch(upgrade -> upgrade.getOutputFilter().isPresent());
            return filtered ? Set.of() : storage.memorySlots();
        }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            trace("insert " + be.getBlockPos().toShortString() + " " + side + " " + mode() + " " + stack
                    + " slot=" + slot + " sim=" + simulate);
            if (stack.isEmpty() || slot != 0) return stack;
            ItemStack result = switch (mode()) {
                case INPUT -> input(stack, simulate);
                case FUEL -> fuel(stack, simulate);
                case NONE -> passive(stack, simulate);
                case OUTPUT -> stack;
            };
            trace("inserted " + be.getBlockPos().toShortString() + " left=" + result);
            return result;
        }

        /**
         * A side with no mode still takes what a pipe or hopper brings: soil and seeds into empty
         * slots, then fuel, then things to cook. The pot itself never pulls or pushes through it.
         */
        private ItemStack passive(ItemStack stack, boolean simulate) {
            if (be.isRemoved() || !data.hasUpgrades()) return stack;
            ItemStack rest = plant(stack, simulate);
            if (rest.getCount() < stack.getCount()) return rest;
            rest = fuel(stack, simulate);
            if (rest.getCount() < stack.getCount()) return rest;
            return ingredient(stack, simulate);
        }

        /** An empty soil or seed slot first, otherwise something a furnace upgrade will cook. */
        private ItemStack input(ItemStack stack, boolean simulate) {
            ItemStack rest = plant(stack, simulate);
            return rest.getCount() < stack.getCount() ? rest : ingredient(stack, simulate);
        }

        /** Puts one into an empty soil or seed slot, if it is soil or seed. */
        private ItemStack plant(ItemStack stack, boolean simulate) {
            Pot pot = Pot.of(be);
            boolean soil = pot.isSoil(stack);
            if (soil || pot.isSeed(stack)) {
                int offset = soil ? 0 : 1;
                Container own = pot.container();
                if (own.getItem(offset).isEmpty()) {
                    if (!simulate) {
                        own.setItem(offset, one(stack));
                        own.setChanged();
                    }
                    return shrunk(stack);
                }
                for (int pair = 0; pair < PotTier.extraPairs(data.tier); pair++) {
                    if (!data.plants.getItem(pair * 2 + offset).isEmpty()) continue;
                    if (!simulate) data.plants.setItem(pair * 2 + offset, one(stack));
                    return shrunk(stack);
                }
            }
            return stack;
        }

        private ItemStack ingredient(ItemStack stack, boolean simulate) {
            PotStorage storage = storage();
            if (!cooked(storage, stack)) return stack;
            // Never more than one stack of an ingredient, so a full chest cannot clog the pot.
            IItemHandler items = storage.getInventoryForInputOutput();
            int held = 0;
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack there = items.getStackInSlot(i);
                if (ItemHandlerHelper.canItemStacksStack(there, stack)) held += there.getCount();
            }
            int room = Math.min(stack.getCount(), stack.getMaxStackSize() - held);
            if (room <= 0) return stack;
            ItemStack rest = ItemHandlerHelper.insertItemStacked(items,
                    ItemHandlerHelper.copyStackWithSize(stack, room), simulate);
            return ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - room + rest.getCount());
        }

        private static boolean cooked(PotStorage storage, ItemStack stack) {
            var upgrades = storage.getUpgradeHandler();
            return upgrades.getWrappersThatImplement(MultiCookingWrapper.class).stream()
                    .anyMatch(upgrade -> upgrade.cooks(stack))
                    || upgrades.getWrappersThatImplement(ICookingUpgrade.class).stream()
                    .anyMatch(upgrade -> upgrade instanceof AutoCookingUpgradeWrapper<?, ?, ?>
                            && upgrade.getCookingLogic().getCookingInventory()
                            .isItemValid(CookingLogic.COOK_INPUT_SLOT, stack));
        }

        private ItemStack fuel(ItemStack stack, boolean simulate) {
            var upgrades = storage().getUpgradeHandler();
            ItemStack rest = stack;
            for (MultiCookingWrapper upgrade : upgrades.getWrappersThatImplement(MultiCookingWrapper.class)) {
                if (!rest.isEmpty()) rest = upgrade.fuel().insertItem(0, rest.copy(), simulate);
            }
            for (ICookingUpgrade<?> upgrade : upgrades.getWrappersThatImplement(ICookingUpgrade.class)) {
                var slots = upgrade.getCookingLogic().getCookingInventory();
                if (!rest.isEmpty() && ForgeHooks.getBurnTime(rest, null) > 0) {
                    rest = slots.insertItem(CookingLogic.FUEL_SLOT, rest.copy(), simulate);
                }
            }
            return rest;
        }

        private static ItemStack one(ItemStack stack) {
            return ItemHandlerHelper.copyStackWithSize(stack, 1);
        }

        private static ItemStack shrunk(ItemStack stack) {
            return ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - 1);
        }

        @Nonnull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack held = getStackInSlot(slot);
            if (slot == 0) {
                trace("extract " + be.getBlockPos().toShortString() + " " + side + " " + mode() + " held=" + held
                        + " raw=" + (mode() == SideMode.OUTPUT
                        ? storage().getInventoryForInputOutput().getStackInSlot(0) : null)
                        + " slots=" + getSlots());
            }
            if (held.isEmpty() || amount <= 0) return ItemStack.EMPTY;
            return storage().getInventoryForInputOutput()
                    .extractItem(slot, Math.min(amount, held.getMaxStackSize()), simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return mode() == SideMode.OUTPUT ? storage().getInventoryForInputOutput().getSlotLimit(slot) : 64;
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return mode() != SideMode.OUTPUT;
        }
    }
}
