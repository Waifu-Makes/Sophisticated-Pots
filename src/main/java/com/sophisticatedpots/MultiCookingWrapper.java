package com.sophisticatedpots;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.IItemHandlerSimpleInserter;
import net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogic;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ITickableUpgrade;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeWrapperBase;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeConfig;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.CookingLogic;
import net.p3pp3rf1y.sophisticatedcore.util.InventoryHelper;
import net.p3pp3rf1y.sophisticatedcore.util.RecipeHelper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Several furnaces in one upgrade. Each lane is Sophisticated's own CookingLogic, kept in a
 * sub-tag of the upgrade; all of them take their fuel, one item at a time, from one shared slot.
 */
class MultiCookingWrapper extends UpgradeWrapperBase<MultiCookingWrapper, MultiCookingItem> implements ITickableUpgrade {
    /** A lane takes only this much at a time, so the others get some too. */
    private static final int BATCH = 8;

    private final List<CookingLogic<?>> lanes = new ArrayList<>();
    private final FilterLogic inputFilter;
    private final FilterLogic fuelFilter;
    private final Predicate<ItemStack> isInput;
    private final Predicate<ItemStack> isFuel;
    private final ItemStackHandler fuel;
    private final RecipeType<? extends AbstractCookingRecipe> recipes;

    MultiCookingWrapper(IStorageWrapper storageWrapper, ItemStack upgrade, Consumer<ItemStack> saveHandler) {
        super(storageWrapper, upgrade, saveHandler);
        recipes = upgradeItem.kind.recipes();
        AutoCookingUpgradeConfig config = upgradeItem.getAutoCookingUpgradeConfig();
        inputFilter = new FilterLogic(upgrade, saveHandler, config.inputFilterSlots.get(), this::hasRecipe, "inputFilter");
        // An empty filter smelts everything; listing items narrows it to those.
        inputFilter.setAllowByDefault(true);
        inputFilter.setEmptyAllowListMatchesEverything();
        fuelFilter = new FilterLogic(upgrade, saveHandler, config.fuelFilterSlots.get(),
                s -> ForgeHooks.getBurnTime(s, recipes) > 0, "fuelFilter");
        fuelFilter.setAllowByDefault(true);
        fuelFilter.setEmptyAllowListMatchesEverything();
        isInput = s -> hasRecipe(s) && inputFilter.matchesFilter(s);
        isFuel = s -> ForgeHooks.getBurnTime(s, recipes) > 0 && fuelFilter.matchesFilter(s);

        fuel = new ItemStackHandler(1) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return isFuel.test(stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                upgrade.addTagElement("sharedFuel", serializeNBT());
                save();
            }
        };
        if (upgrade.hasTag() && upgrade.getTag().contains("sharedFuel")) {
            fuel.deserializeNBT(upgrade.getTag().getCompound("sharedFuel"));
        }
        for (int i = 0; i < upgradeItem.lanes(); i++) {
            lanes.add(lane(i, upgradeItem.kind.recipes(), config));
        }
    }

    private <R extends AbstractCookingRecipe> CookingLogic<R> lane(int index, RecipeType<R> type,
                                                                   AutoCookingUpgradeConfig config) {
        String key = "lane" + index;
        // CookingLogic keeps its state on an item stack, so each lane gets a stand-in one.
        ItemStack holder = new ItemStack(Items.STICK);
        CompoundTag saved = upgrade.hasTag() ? upgrade.getTag().getCompound(key) : new CompoundTag();
        holder.setTag(saved.copy());
        return new CookingLogic<>(holder, s -> {
            upgrade.addTagElement(key, s.getOrCreateTag().copy());
            save();
        }, isFuel, isInput, config, type, upgradeItem.kind.burnTimeModifier());
    }

    private boolean hasRecipe(ItemStack stack) {
        return recipe(stack) != null;
    }

    @SuppressWarnings("unchecked")
    private AbstractCookingRecipe recipe(ItemStack stack) {
        return RecipeHelper.getCookingRecipe(stack, (RecipeType<AbstractCookingRecipe>) recipes).orElse(null);
    }

    int laneCount() {
        return lanes.size();
    }

    CookingLogic<?> lane(int index) {
        return lanes.get(index);
    }

    /** Whether a lane would take this, going by the input filter. */
    boolean cooks(ItemStack stack) {
        return isInput.test(stack);
    }

    ItemStackHandler fuel() {
        return fuel;
    }

    FilterLogic inputFilter() {
        return inputFilter;
    }

    FilterLogic fuelFilter() {
        return fuelFilter;
    }

    @Override
    public void setEnabled(boolean enabled) {
        if (!enabled) lanes.forEach(CookingLogic::pause);
        super.setEnabled(enabled);
    }

    @Override
    public void onBeforeRemoved() {
        lanes.forEach(CookingLogic::pause);
    }

    @Override
    public void tick(@Nullable LivingEntity entity, Level world, BlockPos pos) {
        boolean restock = world.getGameTime() % 10 == 0;
        for (CookingLogic<?> lane : lanes) {
            if (restock) {
                empty(lane);
                pullInput(lane);
                pullFuel();
            }
            feed(world, lane);
            lane.tick(world);
        }
    }

    /** Sends finished items, and empty buckets, back to the pot. */
    private void empty(CookingLogic<?> lane) {
        push(lane, CookingLogic.COOK_OUTPUT_SLOT);
        ItemStack left = lane.getFuel();
        if (!left.isEmpty() && ForgeHooks.getBurnTime(left, recipes) <= 0) push(lane, CookingLogic.FUEL_SLOT);
    }

    private void push(CookingLogic<?> lane, int slot) {
        ItemStack stack = lane.getCookingInventory().getStackInSlot(slot);
        if (stack.isEmpty()) return;
        IItemHandlerSimpleInserter inventory = storageWrapper.getInventoryForUpgradeProcessing();
        int moved = stack.getCount() - inventory.insertItem(stack.copy(), false).getCount();
        if (moved > 0) lane.getCookingInventory().extractItem(slot, moved, false);
    }

    private void pullInput(CookingLogic<?> lane) {
        ItemStack current = lane.getCookInput();
        if (current.getCount() >= BATCH) return;
        ItemStack got = pull(current, isInput, BATCH - current.getCount());
        if (!got.isEmpty()) {
            got.grow(current.getCount());
            lane.setCookInput(got);
        }
    }

    private void pullFuel() {
        ItemStack current = fuel.getStackInSlot(0);
        if (!current.isEmpty() && current.getCount() >= current.getMaxStackSize() / 2) return;
        ItemStack got = pull(current, isFuel, current.isEmpty() ? BATCH : current.getMaxStackSize() / 2 - current.getCount());
        if (!got.isEmpty()) {
            got.grow(current.getCount());
            fuel.setStackInSlot(0, got);
        }
    }

    /** Takes up to the amount of the current item, or of the first one that will do. */
    private ItemStack pull(ItemStack current, Predicate<ItemStack> wanted, int amount) {
        IItemHandlerModifiable inventory = storageWrapper.getInventoryForUpgradeProcessing();
        ItemStack match = current;
        for (int slot = 0; match.isEmpty() && slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty() && wanted.test(stack)) match = stack;
        }
        if (match.isEmpty()) return ItemStack.EMPTY;
        ItemStack request = match.copy();
        request.setCount(Math.min(amount, request.getMaxStackSize()));
        return InventoryHelper.extractFromInventory(request, inventory, false);
    }

    /** Hands a lane one piece of fuel when it is about to need it. */
    private void feed(Level world, CookingLogic<?> lane) {
        if (lane.isBurning(world) || !lane.getFuel().isEmpty() || fuel.getStackInSlot(0).isEmpty()) return;
        ItemStack input = lane.getCookInput();
        AbstractCookingRecipe recipe = input.isEmpty() ? null : recipe(input);
        if (recipe == null) return;
        ItemStack result = recipe.getResultItem();
        ItemStack output = lane.getCookOutput();
        if (!output.isEmpty() && (!output.sameItem(result)
                || output.getCount() + result.getCount() > output.getMaxStackSize())) return;
        lane.setFuel(fuel.extractItem(0, 1, false));
    }
}
