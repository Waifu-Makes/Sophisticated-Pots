package com.sophisticatedpots;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;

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

    static Component fit(Component title) {
        Font font = Minecraft.getInstance().font;
        String text = title.getString();
        if (font.width(text) <= TITLE_WIDTH) return title;
        return new TextComponent(font.plainSubstrByWidth(text, TITLE_WIDTH - font.width("...")) + "...");
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(recipeButton(leftPos, height));
    }

    /** The botany pot screen's recipe button, which does nothing there either. */
    static ImageButton recipeButton(int left, int screenHeight) {
        return new ImageButton(left + 13, screenHeight / 2 - 49, 20, 18, 0, 0, 19, RECIPE_BUTTON, button -> {});
    }

    // Upgraded pots, basic ones too, use the hopper pot's layout: it has room for the outputs.
    static void placeOutput(Slot slot, int index) {
        slot.x = 80 + index % 4 * 18;
        slot.y = 17 + index / 4 * 18;
    }

    static final int INPUT_X = 44;
    static final int SOIL_Y = 48;
    static final int SEED_Y = 22; // seed above soil

    static void drawWindow(PoseStack pose, String namespace, int x, int y, int width, int height) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0,
                new ResourceLocation(namespace, "textures/gui/container/hopper_botany_pot_gui.png"));
        GuiComponent.blit(pose, x, y, 0, 0, width, height, 256, 256);
    }

    // The next two run inside the super constructor, so they use only constants and the menu.
    @Override
    protected int getStorageInventoryHeight(int rows) {
        return HEIGHT - HEIGHT_WITHOUT_STORAGE_SLOTS;
    }

    @Override
    protected void updateStorageSlotsPositions() {
        for (int i = 0; i < getMenu().getNumberOfStorageInventorySlots(); i++) {
            placeOutput(getMenu().getSlot(i), i);
        }
        for (Slot slot : getMenu().upgradeSlots) {
            if (slot instanceof PotMenu.PotSlot) {
                slot.x = INPUT_X;
                slot.y = slot.getContainerSlot() == 0 ? SOIL_Y : SEED_Y;
            }
        }
    }

    @Override
    public void drawInventoryBg(PoseStack pose, int x, int y, ResourceLocation ignored) {
        drawWindow(pose, getMenu().textureNamespace(), x, y, imageWidth, imageHeight);
    }

    @Override
    protected void drawSlotBg(PoseStack pose, int x, int y) {
        // The window texture already has its slots.
    }

    @Override
    protected String getStorageSettingsTabTooltip() {
        return "Pot settings";
    }
}
