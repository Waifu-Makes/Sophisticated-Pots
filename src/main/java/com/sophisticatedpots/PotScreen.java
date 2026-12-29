package com.sophisticatedpots;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;

/** Client only: the botany pot's own window, with Sophisticated's upgrade column and tabs around it. */
public class PotScreen extends StorageScreenBase<PotMenu> {
    /** The height of the botany pot's window. */
    private static final int HEIGHT = 166;
    private static final int TITLE_WIDTH = 130; // up to the sort buttons
    private static final ResourceLocation RECIPE_BUTTON =
            new ResourceLocation("textures/gui/recipe_button.png");

    PotScreen(PotMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, fit(title));
    }

    private static Component fit(Component title) {
        Font font = Minecraft.getInstance().font;
        String text = title.getString();
        if (font.width(text) <= TITLE_WIDTH) return title;
        return new TextComponent(font.plainSubstrByWidth(text, TITLE_WIDTH - font.width("...")) + "...");
    }

    @Override
    protected void init() {
        super.init();
        // The botany pot screen's recipe button, which does nothing there either.
        addRenderableWidget(new ImageButton(leftPos + (getMenu().isHopper() ? 13 : 33), height / 2 - 49,
                20, 18, 0, 0, 19, RECIPE_BUTTON, button -> {}));
    }

    // The next two run inside the super constructor, so they use only constants and the menu.
    @Override
    protected int getStorageInventoryHeight(int rows) {
        return HEIGHT - HEIGHT_WITHOUT_STORAGE_SLOTS;
    }

    @Override
    protected void updateStorageSlotsPositions() {
        boolean hopper = getMenu().isHopper();
        // Where a hopper pot has its outputs; a basic pot has room a bit further right.
        int left = hopper ? 80 : 100;
        for (int i = 0; i < getMenu().getNumberOfStorageInventorySlots(); i++) {
            Slot slot = getMenu().getSlot(i);
            slot.x = left + i % 4 * 18;
            slot.y = 17 + i / 4 * 18;
        }
        for (Slot slot : getMenu().upgradeSlots) {
            if (slot instanceof PotMenu.PotSlot) {
                slot.x = hopper ? 44 : 80;
                slot.y = slot.getContainerSlot() == 0 ? 48 : 22; // seed above soil
            }
        }
    }

    @Override
    public void drawInventoryBg(PoseStack pose, int x, int y, ResourceLocation ignored) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, new ResourceLocation(getMenu().textureNamespace(),
                "textures/gui/container/" + (getMenu().isHopper() ? "hopper_" : "") + "botany_pot_gui.png"));
        blit(pose, x, y, 0, 0, imageWidth, imageHeight);
    }

    @Override
    protected void drawSlotBg(PoseStack pose, int x, int y) {
        // The hopper texture already has its output slots.
        if (!getMenu().isHopper()) GuiHelper.renderSlotsBackground(pose, x + 99, y + 16, 4, 3);
    }

    @Override
    protected String getStorageSettingsTabTooltip() {
        return "Pot settings";
    }
}
