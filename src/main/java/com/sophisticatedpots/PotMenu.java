package com.sophisticatedpots;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.p3pp3rf1y.sophisticatedcore.common.gui.ISyncedContainer;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeHandler;
import net.p3pp3rf1y.sophisticatedcore.util.NoopStorageWrapper;

import java.util.Optional;

/** The window of an upgraded pot: Sophisticated's storage menu plus soil and seed. */
public class PotMenu extends StorageContainerMenuBase<PotStorage> implements ISyncedContainer {
    static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.CONTAINERS, SophisticatedPots.ID);
    static final RegistryObject<MenuType<PotMenu>> TYPE = MENUS.register("pot",
            () -> IForgeMenuType.create(PotMenu::fromBuffer));

    private final BlockPos pos;
    private final PotData data;
    private final boolean hopper;
    private final String textureNamespace;
    private final int tier;

    private PotMenu(int id, Player player, BlockPos pos, PotData data, int upgradeSlots, Container soil) {
        super(TYPE.get(), id, player, prepare(data, upgradeSlots, soil), NoopStorageWrapper.INSTANCE, -1, false);
        this.pos = pos;
        this.data = data;
        this.tier = data.tier;
        Pot pot = Pot.of(player.level.getBlockEntity(pos));
        this.hopper = pot != null && pot.isHopper();
        this.textureNamespace = pot == null ? "botanypots" : pot.namespace();
    }

    int tier() {
        return tier;
    }

    boolean isHopper() {
        return hopper;
    }

    /** The mod whose pot window textures this pot uses. */
    String textureNamespace() {
        return textureNamespace;
    }

    // Soil and seed have to be known while the super constructor is still adding slots.
    private static final ThreadLocal<Planting> PLANTING = new ThreadLocal<>();

    private record Planting(Container main, Container extra, int extraPairs) {}

    private static PotStorage prepare(PotData data, int upgradeSlots, Container soil) {
        // The client only mirrors the slots, so it gets an empty container of its own.
        Container extra = data.isClientCopy() ? new SimpleContainer(data.plants.getContainerSize()) : data.plants;
        PLANTING.set(new Planting(soil, extra, PotTier.extraPairs(data.tier)));
        return PotStorage.of(data, upgradeSlots);
    }

    static void open(ServerPlayer player, BlockEntity be, Pot pot, PotData data) {
        PotStorage.of(data, pot.upgradeSlots());
        NetworkHooks.openGui(player, new SimpleMenuProvider((id, inventory, p) -> {
            data.viewers++;
            return new PotMenu(id, p, be.getBlockPos(), data, pot.upgradeSlots(), pot.container());
        }, be.getBlockState().getBlock().getName()), buffer -> {
            buffer.writeBlockPos(be.getBlockPos());
            buffer.writeVarInt(data.tier);
            buffer.writeVarInt(PotStorage.of(data, pot.upgradeSlots()).getUpgradeHandler().getSlots());
            buffer.writeNbt(data.contents);
            buffer.writeNbt(data.settings);
        });
    }

    private static PotMenu fromBuffer(int id, Inventory inventory, FriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        int tier = buffer.readVarInt();
        int upgradeSlots = buffer.readVarInt();
        PotData copy = new PotData(null);
        copy.tier = tier;
        copy.contents = buffer.readAnySizeNbt();
        copy.settings = buffer.readAnySizeNbt();
        return new PotMenu(id, inventory.player, pos, copy, upgradeSlots, new SimpleContainer(2));
    }

    /** A soil (even slot) or seed (odd slot); pair 0 is the pot's own. */
    final class PotSlot extends Slot {
        private final Player viewer;

        final int pair;

        private PotSlot(Container container, int slot, int pair, Player viewer) {
            super(container, slot, 8, 18 + slot * 18);
            this.pair = pair;
            this.viewer = viewer;
        }

        boolean isSoil() {
            return getContainerSlot() % 2 == 0;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            BlockEntity be = viewer.level.getBlockEntity(pos);
            Pot pot = be == null ? null : Pot.of(be);
            return pot != null && (isSoil() ? pot.isSoil(stack) : pot.isSeed(stack));
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    // Added ahead of the upgrade tabs' slots, so their order survives upgrades being swapped.
    @Override
    protected void addUpgradeSettingsContainers(Player player) {
        if (upgradeSlots.stream().noneMatch(slot -> slot instanceof PotSlot)) {
            Planting planting = PLANTING.get();
            addUpgradeSlot(new PotSlot(planting.main(), 0, 0, player));
            addUpgradeSlot(new PotSlot(planting.main(), 1, 0, player));
            for (int pair = 1; pair <= planting.extraPairs(); pair++) {
                addUpgradeSlot(new PotSlot(planting.extra(), pair * 2 - 2, pair, player));
                addUpgradeSlot(new PotSlot(planting.extra(), pair * 2 - 1, pair, player));
            }
        }
        super.addUpgradeSettingsContainers(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (slot instanceof PotSlot) {
            ItemStack stack = slot.getItem().copy();
            if (!stack.isEmpty() && player.getInventory().add(stack)) slot.set(stack);
            return ItemStack.EMPTY;
        }
        if (slot.container == player.getInventory() && !slot.getItem().isEmpty()) {
            for (Slot target : upgradeSlots) {
                if (target instanceof PotSlot && !target.hasItem() && target.mayPlace(slot.getItem())) {
                    target.set(slot.remove(1));
                    return ItemStack.EMPTY;
                }
            }
        }
        return super.quickMoveStack(player, index);
    }

    @Override
    protected StorageUpgradeSlot instantiateUpgradeSlot(UpgradeHandler handler, int slot) {
        return new StorageUpgradeSlot(handler, slot) {};
    }

    @Override
    public Optional<BlockPos> getBlockPosition() {
        return Optional.of(pos);
    }

    @Override
    public void openSettings() {
        if (isClientSide()) {
            sendToServer(tag -> tag.putString("action", "openSettings"));
            return;
        }
        BlockEntity be = player.level.getBlockEntity(pos);
        Pot pot = be == null ? null : Pot.of(be);
        if (pot != null) PotSettingsMenu.open((ServerPlayer) player, be, pot, data);
    }

    @Override
    protected boolean storageItemHasChanged() {
        return false;
    }

    @Override
    public boolean detectSettingsChangeAndReload() {
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = player.level.getBlockEntity(pos);
        return be != null && !be.isRemoved() && Pot.isPot(be) && data.tier == tier
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level.isClientSide) data.viewers--;
    }
}
