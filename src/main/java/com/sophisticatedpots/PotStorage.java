package com.sophisticatedpots;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SortBy;
import net.p3pp3rf1y.sophisticatedcore.inventory.ITrackedContentsItemHandler;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryIOHandler;
import net.p3pp3rf1y.sophisticatedcore.renderdata.RenderInfo;
import net.p3pp3rf1y.sophisticatedcore.settings.SettingsHandler;
import net.p3pp3rf1y.sophisticatedcore.settings.memory.MemorySettingsCategory;
import net.p3pp3rf1y.sophisticatedcore.settings.nosort.NoSortSettingsCategory;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.stack.StackUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.util.InventorySorter;
import net.p3pp3rf1y.sophisticatedstorage.Config;
import net.p3pp3rf1y.sophisticatedstorage.settings.StorageSettingsHandler;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** A pot seen as a Sophisticated storage, so Core runs its upgrades exactly as in a barrel. */
final class PotStorage implements IStorageWrapper {
    private final PotData data;
    private final RenderInfo renderInfo;
    private final SettingsHandler settingsHandler;
    private final UpgradeHandler upgradeHandler;
    private CompoundTag renderNbt = new CompoundTag();
    private InventoryHandler inventoryHandler;
    private InventoryIOHandler ioHandler;
    private Runnable cachesInvalidated = () -> {};
    private int openTab = -1;
    private SortBy sortBy = SortBy.NAME;

    private PotStorage(PotData data, int upgradeSlots) {
        this.data = data;
        renderInfo = new RenderInfo(() -> data::changed) {
            @Override
            protected void serializeRenderInfo(CompoundTag tag) {
                renderNbt = tag;
            }

            @Override
            protected Optional<CompoundTag> getRenderInfoTag() {
                return Optional.of(renderNbt);
            }
        };
        settingsHandler = new StorageSettingsHandler(data.settings, data::changed,
                this::getInventoryHandler, () -> renderInfo) {
            @Override
            protected int getNumberOfDisplayItems() {
                return 1;
            }
        };
        // A Tiers pot starts with more slots of its own; a tier never takes any away.
        upgradeHandler = new UpgradeHandler(Math.max(highestSlot(data.contents, "upgradeInventory") + 1,
                Math.max(upgradeSlots, PotTier.upgradeSlots(data.tier))), this, data.contents, data::changed, this::invalidate) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.isEmpty() || super.isItemValid(slot, stack) && Upgrades.accepts(stack);
            }
        };
    }

    static PotStorage of(PotData data, int upgradeSlots) {
        if (data.storage == null) {
            if (!data.isClientCopy()) refit(data);
            PotStorage storage = new PotStorage(data, upgradeSlots);
            data.storage = storage;
            storage.takeOverLegacy();
        }
        return (PotStorage) data.storage;
    }

    private static int highestSlot(CompoundTag contents, String key) {
        int highest = -1;
        for (Tag t : contents.getCompound(key).getList("Items", Tag.TAG_COMPOUND)) {
            highest = Math.max(highest, ((CompoundTag) t).getInt("Slot"));
        }
        return highest;
    }

    /** Core forgets items in slots past the end, so a lowered config has to move them first. */
    private static void refit(PotData data) {
        int size = PotTier.slots(data.tier);
        if (highestSlot(data.contents, "inventory") >= size) {
            ListTag items = data.contents.getCompound("inventory").getList("Items", Tag.TAG_COMPOUND);
            Set<Integer> used = new HashSet<>();
            for (Tag t : items) used.add(((CompoundTag) t).getInt("Slot"));
            for (int i = items.size() - 1; i >= 0; i--) {
                CompoundTag entry = items.getCompound(i);
                if (entry.getInt("Slot") < size) continue;
                int free = 0;
                while (used.contains(free)) free++;
                if (free < size) {
                    entry.putInt("Slot", free);
                    used.add(free);
                } else {
                    ItemStack stack = ItemStack.of(entry);
                    if (entry.contains("realCount")) stack.setCount(entry.getInt("realCount"));
                    data.overflow.add(stack);
                    items.remove(i);
                }
            }
            data.changed();
        }
        for (int slot = PotTier.extraPairs(data.tier) * 2; slot < data.plants.getContainerSize(); slot++) {
            ItemStack plant = data.plants.getItem(slot);
            if (plant.isEmpty()) continue;
            data.overflow.add(plant);
            data.plants.setItem(slot, ItemStack.EMPTY);
        }
    }

    /** Moves what 0.5.0 stored in its own format into the Sophisticated handlers. */
    private void takeOverLegacy() {
        CompoundTag old = data.legacy;
        if (old == null) return;
        data.legacy = null;
        int slot = 0;
        for (Tag t : old.getList("upgrades", Tag.TAG_COMPOUND)) {
            if (slot < upgradeHandler.getSlots()) upgradeHandler.setStackInSlot(slot++, ItemStack.of((CompoundTag) t));
        }
        slot = 0;
        for (Tag t : old.getList("stored", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.of((CompoundTag) t);
            if (stack.isEmpty() || slot >= getInventoryHandler().getSlots()) continue;
            stack.setCount(((CompoundTag) t).getInt("amount"));
            getInventoryHandler().setStackInSlot(slot++, stack);
        }
        ItemStack fuel = ItemStack.of(old.getCompound("fuel"));
        if (!fuel.isEmpty()) ItemHandlerHelper.insertItemStacked(getInventoryHandler(), fuel, false);
        data.changed();
    }

    private void invalidate() {
        if (inventoryHandler != null) {
            inventoryHandler.clearListeners();
            inventoryHandler.setBaseSlotLimit(StackUpgradeItem.getInventorySlotLimit(this));
        }
        ioHandler = null;
        cachesInvalidated.run();
    }

    /** Puts one upgrade into a free slot, if Sophisticated allows it there. */
    boolean install(ItemStack stack) {
        if (!Upgrades.accepts(stack)) return false;
        IUpgradeItem<?> item = (IUpgradeItem<?>) stack.getItem();
        for (int slot = 0; slot < upgradeHandler.getSlots(); slot++) {
            if (!upgradeHandler.getStackInSlot(slot).isEmpty()) continue;
            ItemStack one = stack.copy();
            one.setCount(1);
            if (!item.canAddUpgradeTo(this, one, true, false).isSuccessful()) return false;
            upgradeHandler.setStackInSlot(slot, one);
            data.changed();
            return true;
        }
        return false;
    }

    boolean hasRoom() {
        InventoryHandler inventory = getInventoryHandler();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty() || stack.getCount() < inventory.getStackLimit(slot, stack)) return true;
        }
        return false;
    }

    @Override
    public InventoryHandler getInventoryHandler() {
        if (inventoryHandler == null) {
            inventoryHandler = new InventoryHandler(PotTier.slots(data.tier), this, data.contents, data::changed,
                    StackUpgradeItem.getInventorySlotLimit(this), Config.SERVER.stackUpgrade) {
                @Override
                protected boolean isAllowed(ItemStack stack) {
                    return true;
                }
            };
        }
        return inventoryHandler;
    }

    @Override
    public ITrackedContentsItemHandler getInventoryForUpgradeProcessing() {
        return getInventoryHandler();
    }

    @Override
    public ITrackedContentsItemHandler getInventoryForInputOutput() {
        if (ioHandler == null) ioHandler = new InventoryIOHandler(this);
        return ioHandler.getFilteredItemHandler();
    }

    @Override
    public UpgradeHandler getUpgradeHandler() {
        return upgradeHandler;
    }

    @Override
    public SettingsHandler getSettingsHandler() {
        return settingsHandler;
    }

    @Override
    public RenderInfo getRenderInfo() {
        return renderInfo;
    }

    Set<Integer> memorySlots() {
        return settingsHandler.getTypeCategory(MemorySettingsCategory.class).getSlotIndexes();
    }

    /** Slots the player marked with Memory or No Sort. */
    Set<Integer> markedSlots() {
        Set<Integer> marked = new HashSet<>();
        marked.addAll(settingsHandler.getTypeCategory(NoSortSettingsCategory.class).getNoSortSlots());
        marked.addAll(settingsHandler.getTypeCategory(MemorySettingsCategory.class).getSlotIndexes());
        return marked;
    }

    @Override
    public void sort() {
        Set<Integer> excluded = markedSlots();
        excluded.addAll(getInventoryHandler().getNoSortSlots());
        InventorySorter.sortHandler(getInventoryHandler(), switch (sortBy) {
            case COUNT -> InventorySorter.BY_COUNT;
            case TAGS -> InventorySorter.BY_TAGS;
            case NAME -> InventorySorter.BY_NAME;
        }, excluded);
    }

    @Override
    public void setSortBy(SortBy value) {
        sortBy = value;
    }

    @Override
    public SortBy getSortBy() {
        return sortBy;
    }

    @Override
    public Optional<Integer> getOpenTabId() {
        return openTab >= 0 ? Optional.of(openTab) : Optional.empty();
    }

    @Override
    public void setOpenTabId(int id) {
        openTab = id;
    }

    @Override
    public void removeOpenTabId() {
        openTab = -1;
    }

    @Override
    public void setUpgradeCachesInvalidatedHandler(Runnable handler) {
        cachesInvalidated = handler;
    }

    @Override
    public void setSaveHandler(Runnable handler) {}

    @Override
    public Optional<UUID> getContentsUuid() {
        return Optional.empty();
    }

    @Override
    public int getMainColor() {
        return -1;
    }

    @Override
    public int getAccentColor() {
        return -1;
    }

    @Override
    public void setColors(int main, int accent) {}

    @Override
    public void onContentsNbtUpdated() {}

    @Override
    public void refreshInventoryForUpgradeProcessing() {
        ioHandler = null;
    }

    @Override
    public void refreshInventoryForInputOutput() {
        ioHandler = null;
    }

    @Override
    public void setPersistent(boolean persistent) {
        getInventoryHandler().setPersistent(persistent);
        upgradeHandler.setPersistent(persistent);
    }

    @Override
    public void fillWithLoot(Player player) {}

    @Override
    public void setColumnsTaken(int columns, boolean changed) {}

    @Override
    public int getColumnsTaken() {
        // Narrows the window's rows to the tier's columns.
        return data.tier > 0 ? PotTier.width(data.tier) - PotTier.columns(data.tier) : 0;
    }

    @Override
    public int getNumberOfSlotRows() {
        return data.tier > 0 ? PotTier.rows(data.tier) : 2;
    }

    @Override
    public String getStorageType() {
        return "storage";
    }

    @Override
    public Component getDisplayName() {
        return new TextComponent("Botany Pot");
    }
}
