package com.sophisticatedpots;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.client.gui.SettingsScreen;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.Tab;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ImageButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ItemButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.TextureBlitData;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.UV;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SettingsContainerMenu;
import net.p3pp3rf1y.sophisticatedcore.settings.SettingsContainerBase;
import net.p3pp3rf1y.sophisticatedcore.settings.SettingsTab;
import net.p3pp3rf1y.sophisticatedcore.settings.StorageSettingsTabControlBase;
import net.p3pp3rf1y.sophisticatedcore.settings.itemdisplay.ItemDisplaySettingsContainer;
import net.p3pp3rf1y.sophisticatedcore.settings.itemdisplay.ItemDisplaySettingsTab;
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
        super(menu, inventory, PotScreen.fit(title));
    }

    private PotSettingsMenu pot() {
        return (PotSettingsMenu) menu;
    }

    @Override
    protected void init() {
        int labelX = inventoryLabelX;
        super.init();
        inventoryLabelX = labelX;
        addRenderableWidget(PotScreen.recipeButton(leftPos, height));
    }

    // The next two run inside the super constructor, so they use only constants and the menu.
    @Override
    protected int getStorageInventoryHeight(int rows) {
        return 166 - HEIGHT_WITHOUT_STORAGE_SLOTS;
    }

    @Override
    protected void updateStorageSlotsPositions() {
        for (int i = 0; i < getMenu().getNumberOfStorageInventorySlots(); i++) {
            PotScreen.placeOutput(getMenu().getSlot(i), i);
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
        PotScreen.drawWindow(pose, pot().textureNamespace(), leftPos, topPos, imageWidth, imageHeight);
        drawUpgrades(pose);
        itemRenderer.renderAndDecorateItem(pot().soil(), leftPos + PotScreen.INPUT_X, topPos + PotScreen.SOIL_Y);
        itemRenderer.renderAndDecorateItem(pot().seed(), leftPos + PotScreen.INPUT_X, topPos + PotScreen.SEED_Y);
    }

    private void drawUpgrades(PoseStack pose) {
        int slots = pot().upgradeSlotCount();
        int x = leftPos - StorageScreenBase.UPGRADE_INVENTORY_OFFSET;
        int height = 6 + slots * 16;
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, GuiHelper.GUI_CONTROLS);
        blit(pose, x, topPos, 0, 0, 26, 4);
        blit(pose, x, topPos + 4, 0, 4, 25, height - 4);
        blit(pose, x, topPos + height, 0, 198, 25, 6);
        for (int i = 0; i < slots; i++) {
            ItemStack upgrade = pot().getStorageWrapper().getUpgradeHandler().getStackInSlot(i);
            itemRenderer.renderAndDecorateItem(upgrade, leftPos - 14, topPos + 6 + i * 16);
        }
    }

    /** The upgrade column, so JEI keeps clear of it. */
    Rect2i upgradeArea() {
        return new Rect2i(leftPos - StorageScreenBase.UPGRADE_INVENTORY_OFFSET, topPos, 26,
                12 + pot().upgradeSlotCount() * 16);
    }

    @Override
    protected void sendStorageInventoryScreenOpenMessage() {
        Net.send(new Net.Click(menu.containerId, ScreenActions.BACK, 0, false));
    }

    private static final class Tabs extends StorageSettingsTabControlBase {
        private Tabs(SettingsScreen screen, Position position) {
            super(screen, position);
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
                case "item_display" -> (ISettingsTabFactory<ItemDisplaySettingsContainer, ItemDisplaySettingsTab>) ItemDisplaySettingsTab::new;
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
