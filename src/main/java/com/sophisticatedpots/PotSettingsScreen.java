package com.sophisticatedpots;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.client.gui.SettingsScreen;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageGuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.Tab;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ImageButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ItemButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.TextureBlitData;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.UV;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SettingsContainerMenu;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageBackgroundProperties;
import net.p3pp3rf1y.sophisticatedcore.settings.SettingsContainerBase;
import net.p3pp3rf1y.sophisticatedcore.settings.SettingsTab;
import net.p3pp3rf1y.sophisticatedcore.settings.StorageSettingsTabControlBase;
import net.p3pp3rf1y.sophisticatedcore.settings.itemdisplay.ItemDisplaySettingsContainer;
import net.p3pp3rf1y.sophisticatedcore.settings.main.MainSettingsContainer;
import net.p3pp3rf1y.sophisticatedcore.settings.main.MainSettingsTab;
import net.p3pp3rf1y.sophisticatedcore.settings.memory.MemorySettingsContainer;
import net.p3pp3rf1y.sophisticatedcore.settings.memory.MemorySettingsTab;
import net.p3pp3rf1y.sophisticatedcore.settings.nosort.NoSortSettingsContainer;
import net.p3pp3rf1y.sophisticatedcore.settings.nosort.NoSortSettingsTab;
import net.p3pp3rf1y.sophisticatedstorage.client.gui.StorageTranslationHelper;

import java.util.List;

/** Client only: the same settings page a barrel has, with the pot as the storage. */
public class PotSettingsScreen extends SettingsScreen {
    PotSettingsScreen(SettingsContainerMenu<?> menu, Inventory inventory, Component title) {
        super(menu, inventory, PotScreen.fit(title, ((PotSettingsMenu) menu).tier()));
    }

    private PotSettingsMenu pot() {
        return (PotSettingsMenu) menu;
    }

    @Override
    protected void init() {
        int tier = pot().tier();
        if (tier > 0 && PotTier.width(tier) == 12) {
            inventoryLabelX = 8 + background(tier).getPlayerInventoryXOffset();
        }
        int labelX = inventoryLabelX;
        super.init();
        inventoryLabelX = labelX;
        if (tier == 0) addRenderableWidget(PotScreen.recipeButton(leftPos, height));
    }

    private static StorageBackgroundProperties background(int tier) {
        if (PotTier.width(tier) == 12) {
            return PotScreen.fits(tier)
                    ? StorageBackgroundProperties.REGULAR_12_SLOT : StorageBackgroundProperties.WIDER_12_SLOT;
        }
        return PotScreen.fits(tier)
                ? StorageBackgroundProperties.REGULAR_9_SLOT : StorageBackgroundProperties.WIDER_9_SLOT;
    }

    @Override
    public int getSlotsOnLine() {
        int tier = pot().tier();
        return tier == 0 ? super.getSlotsOnLine() : PotTier.columns(tier);
    }

    // The next two run inside the super constructor, so they use only constants and the menu.
    @Override
    protected int getStorageInventoryHeight(int rows) {
        return pot().tier() == 0 ? 166 - HEIGHT_WITHOUT_STORAGE_SLOTS : rows * 18;
    }

    @Override
    protected void updateStorageSlotsPositions() {
        int tier = pot().tier();
        if (tier > 0 && PotTier.width(tier) == 12) imageWidth = 12 * 18 + 14;
        for (int i = 0; i < getMenu().getNumberOfStorageInventorySlots(); i++) {
            Slot slot = getMenu().getSlot(i);
            if (tier == 0) {
                PotScreen.placeOutput(slot, i);
            } else {
                slot.x = 8 + PotScreen.gridOffset(tier) + i % PotTier.columns(tier) * 18;
                slot.y = 18 + i / PotTier.columns(tier) * 18;
            }
        }
    }

    @Override
    protected StorageSettingsTabControlBase initializeTabControl() {
        // Right after this, the save/load/export buttons are placed next to the inventory label.
        // They are a creative feature here, so in survival they go far off screen.
        if (minecraft.player != null && !minecraft.player.isCreative()) inventoryLabelX = -10000;
        return new Tabs(this, new Position(leftPos + imageWidth, topPos + 4));
    }

    /** The same picture as the pot window, without any counts. */
    @Override
    protected void renderBg(PoseStack pose, float partialTicks, int mouseX, int mouseY) {
        int tier = pot().tier();
        if (tier > 0) {
            int rows = Math.min((imageHeight - HEIGHT_WITHOUT_STORAGE_SLOTS) / 18, PotTier.rows(tier));
            StorageGuiHelper.renderStorageBackground(new Position(leftPos, topPos), pose,
                    background(tier).getTextureName(), imageWidth, rows * 18);
            if (PotScreen.fits(tier)) {
                GuiHelper.renderSlotsBackground(pose, leftPos + 7 + PotScreen.gridOffset(tier), topPos + 17,
                        PotTier.columns(tier), rows);
            }
            return;
        }
        PotScreen.drawWindow(pose, pot().textureNamespace(), leftPos, topPos, imageWidth, imageHeight);
        itemRenderer.renderAndDecorateItem(pot().soil(), leftPos + PotScreen.INPUT_X, topPos + PotScreen.SOIL_Y);
        itemRenderer.renderAndDecorateItem(pot().seed(), leftPos + PotScreen.INPUT_X, topPos + PotScreen.SEED_Y);
    }

    @Override
    protected void sendStorageInventoryScreenOpenMessage() {
        Net.send(new Net.Click(menu.containerId, ScreenActions.BACK, 0, false));
    }

    private static final class Tabs extends StorageSettingsTabControlBase {
        private Tabs(SettingsScreen screen, Position position) {
            super(screen, position);
        }

        // Only hopper pots have sides; the tab they replace does nothing on a pot.
        @Override
        protected boolean isSettingsCategoryDisabled(String categoryName) {
            return categoryName.equals("item_display") && !((PotSettingsMenu) screen.getMenu()).hopper();
        }

        @Override
        protected Tab instantiateReturnBackTab() {
            return new BackTab(new Position(x, getTopY()), (PotSettingsScreen) screen);
        }

        @Override
        @SuppressWarnings("unchecked")
        protected <C extends SettingsContainerBase<?>, T extends SettingsTab<C>> ISettingsTabFactory<C, T>
                getSettingsTabFactory(String name) {
            ISettingsTabFactory<?, ?> factory = switch (name) {
                case "no_sort" -> (ISettingsTabFactory<NoSortSettingsContainer, NoSortSettingsTab>) NoSortSettingsTab::new;
                case "memory" -> (ISettingsTabFactory<MemorySettingsContainer, MemorySettingsTab>) MemorySettingsTab::new;
                case "item_display" -> (ISettingsTabFactory<ItemDisplaySettingsContainer, PotSideTab>) PotSideTab::new;
                default -> (ISettingsTabFactory<MainSettingsContainer, MainSettingsTab<MainSettingsContainer>>) Tabs::main;
            };
            return (ISettingsTabFactory<C, T>) factory;
        }

        /** "Storage Settings", shown with the pot's own item. */
        private static MainSettingsTab<MainSettingsContainer> main(MainSettingsContainer container,
                                                                   Position position, SettingsScreen screen) {
            StorageTranslationHelper words = StorageTranslationHelper.INSTANCE;
            var level = Minecraft.getInstance().level;
            var pos = ((PotSettingsMenu) screen.getMenu()).getBlockPosition();
            ItemStack icon = new ItemStack(level.getBlockState(pos).getBlock());
            return new MainSettingsTab<>(container, position, screen,
                    List.of(new TranslatableComponent(words.translSettingsButton("context_storage.tooltip"))),
                    new TranslatableComponent(words.translSettingsButton("context_storage")),
                    words.translSettings("storage"), words.translSettingsTooltip("storage"),
                    onClick -> new ItemButton(new Position(position.x() + 1, position.y() + 4), onClick, icon,
                            new TranslatableComponent("gui.sophisticatedstorage.narrate.global_tab_button")));
        }
    }

    private static final class BackTab extends Tab {
        private final PotSettingsScreen screen;

        private BackTab(Position position, PotSettingsScreen screen) {
            super(position, new TranslatableComponent(
                            StorageTranslationHelper.INSTANCE.translGui("back_to_storage.tooltip")),
                    onClick -> new ImageButton(new Position(position.x() + 1, position.y() + 4), Dimension.SQUARE_16,
                            new TextureBlitData(GuiHelper.ICONS, Dimension.SQUARE_256, new UV(64, 80),
                                    Dimension.SQUARE_16), onClick));
            this.screen = screen;
        }

        @Override
        protected void onTabIconClicked(int button) {
            screen.sendStorageInventoryScreenOpenMessage();
        }
    }
}
