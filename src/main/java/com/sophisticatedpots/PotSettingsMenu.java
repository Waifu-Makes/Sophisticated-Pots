package com.sophisticatedpots;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.RegistryObject;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SettingsContainerMenu;

/** The gear tab's page: Sophisticated's slot settings for the pot's output slots. */
public class PotSettingsMenu extends SettingsContainerMenu<PotStorage> {
    static final RegistryObject<MenuType<PotSettingsMenu>> TYPE = PotMenu.MENUS.register("pot_settings",
            () -> IForgeMenuType.create(PotSettingsMenu::fromBuffer));

    private final BlockPos pos;
    private final PotData data;
    private final Player viewer;
    private final int tier;
    /** Server only: the settings the client was last told about. */
    private CompoundTag sent;
    /** Client only: what the window shows besides the output slots. */
    private String textureNamespace = "";
    private ItemStack soil = ItemStack.EMPTY;
    private ItemStack seed = ItemStack.EMPTY;

    /** Client only: whether this pot has sides to set, and what they do. */
    private boolean hopper;

    private PotSettingsMenu(int id, Player player, BlockPos pos, PotData data, int upgradeSlots) {
        super(TYPE.get(), id, player, PotStorage.of(data, upgradeSlots));
        this.pos = pos;
        this.data = data;
        this.viewer = player;
        this.tier = data.tier;
        this.sent = data.settings.copy();
    }

    /** Makes sure the menu type above is registered in time. */
    static void init() {}

    static void open(ServerPlayer player, BlockEntity be, Pot pot, PotData data) {
        NetworkHooks.openGui(player, new SimpleMenuProvider((id, inventory, p) -> {
            data.viewers++;
            data.settingsViewers++;
            return new PotSettingsMenu(id, p, be.getBlockPos(), data, pot.upgradeSlots());
        }, be.getBlockState().getBlock().getName()), buffer -> {
            buffer.writeBlockPos(be.getBlockPos());
            buffer.writeVarInt(data.tier);
            // The count in use, which can be above the tier's after a config change.
            buffer.writeVarInt(PotStorage.of(data, pot.upgradeSlots()).getUpgradeHandler().getSlots());
            buffer.writeNbt(data.contents);
            buffer.writeNbt(data.settings);
            buffer.writeUtf(pot.namespace());
            buffer.writeItem(pot.container().getItem(0));
            buffer.writeItem(pot.container().getItem(1));
            buffer.writeBoolean(pot.isHopper());
            buffer.writeByteArray(data.sides.clone());
        });
    }

    private static PotSettingsMenu fromBuffer(int id, Inventory inventory, FriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        int tier = buffer.readVarInt();
        int upgradeSlots = buffer.readVarInt();
        PotData copy = new PotData(null);
        copy.tier = tier;
        copy.contents = buffer.readAnySizeNbt();
        copy.settings = buffer.readAnySizeNbt();
        PotSettingsMenu menu = new PotSettingsMenu(id, inventory.player, pos, copy, upgradeSlots);
        menu.textureNamespace = buffer.readUtf();
        menu.soil = buffer.readItem();
        menu.seed = buffer.readItem();
        menu.hopper = buffer.readBoolean();
        byte[] sides = buffer.readByteArray(copy.sides.length);
        System.arraycopy(sides, 0, copy.sides, 0, Math.min(sides.length, copy.sides.length));
        return menu;
    }

    boolean hopper() {
        return hopper;
    }

    SideMode side(net.minecraft.core.Direction side) {
        return data.side(side);
    }

    void cycleSide(net.minecraft.core.Direction side, boolean backwards) {
        data.cycleSide(side, backwards);
    }

    int tier() {
        return tier;
    }

    String textureNamespace() {
        return textureNamespace;
    }

    ItemStack soil() {
        return soil;
    }

    ItemStack seed() {
        return seed;
    }

    @Override
    public BlockPos getBlockPosition() {
        return pos;
    }

    // The page works on a copy of the settings, so the server has to send every change.
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer instanceof ServerPlayer player && !data.settings.equals(sent)) {
            sent = data.settings.copy();
            Net.send(player, new Net.Settings(containerId, sent));
        }
    }

    /** Runs on the client before each frame. */
    @Override
    public void detectSettingsChangeAndReload() {
        if (Net.settingsMenu != containerId) return;
        Net.settingsMenu = -1;
        getStorageWrapper().getSettingsHandler().reloadFrom(Net.settings);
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
        if (player.level.isClientSide) return;
        data.viewers--;
        data.settingsViewers--;
    }
}
