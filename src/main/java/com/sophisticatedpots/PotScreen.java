package com.sophisticatedpots;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageBackgroundProperties;

import java.util.Optional;

/** Client only: the botany pot's own window, with Sophisticated's upgrade column and tabs around it. */
public class PotScreen extends StorageScreenBase<PotMenu> {
    /** The height of the botany pot's window. */
    private static final int HEIGHT = 166;
    private static final int TITLE_WIDTH = 130; // up to the sort buttons
    private static final ResourceLocation RECIPE_BUTTON =
            new ResourceLocation("textures/gui/recipe_button.png");

    PotScreen(PotMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, fit(title, menu.tier()));
    }

    static Component fit(Component title, int tier) {
        // A 12 wide window has three more slots of room before the buttons.
        int limit = tier > 0 && PotTier.width(tier) == 12 ? TITLE_WIDTH + 3 * 18 : TITLE_WIDTH;
        Font font = Minecraft.getInstance().font;
        String text = title.getString();
        if (font.width(text) <= limit) return title;
        return new TextComponent(font.plainSubstrByWidth(text, limit - font.width("...")) + "...");
    }

    @Override
    protected void init() {
        super.init();
        if (getMenu().tier() == 0) addRenderableWidget(recipeButton(leftPos, height));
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
        return getMenu().tier() == 0 ? HEIGHT - HEIGHT_WITHOUT_STORAGE_SLOTS : rows * 18;
    }

    @Override
    protected void updateStorageSlotsPositions() {
        int tier = getMenu().tier();
        if (tier > 0 && PotTier.width(tier) == 12) {
            // Sophisticated picks 9 wide up to 81 slots, which netherite's 6 rows of 12 is under.
            storageBackgroundProperties = StorageBackgroundProperties.REGULAR_12_SLOT;
            imageWidth = 12 * 18 + 14;
        }
        int offset = tier > 0 ? gridOffset(tier) : 0;
        for (int i = 0; i < getMenu().getNumberOfStorageInventorySlots(); i++) {
            Slot slot = getMenu().getSlot(i);
            if (tier == 0) {
                placeOutput(slot, i);
            } else {
                slot.x = 8 + offset + i % PotTier.columns(tier) * 18;
                slot.y = 18 + i / PotTier.columns(tier) * 18;
            }
        }
        for (Slot slot : getMenu().upgradeSlots) {
            if (!(slot instanceof PotMenu.PotSlot plant)) continue;
            if (tier == 0) {
                slot.x = INPUT_X;
                slot.y = plant.isSoil() ? SOIL_Y : SEED_Y;
            } else {
                // Pairs side by side under the upgrades, each seed above its soil.
                slot.x = panelX() + 5 + plant.pair * 18;
                slot.y = panelTop() + 5 + (plant.isSoil() ? 18 : 0);
            }
        }
    }

    /** Centres a narrow grid, unless it has to scroll. */
    static int gridOffset(int tier) {
        return fits(tier) ? (PotTier.width(tier) - PotTier.columns(tier)) * 9 : 0;
    }

    static boolean fits(int tier) {
        int height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        return (height - HEIGHT_WITHOUT_STORAGE_SLOTS) / 18 >= PotTier.rows(tier);
    }

    private int pairs() {
        return 1 + PotTier.extraPairs(getMenu().tier());
    }

    /** Relative to the window, which the panel grows out of to the left. */
    private int panelX() {
        return -(pairs() * 18 + 8);
    }

    private int panelTop() {
        return getUpgradeHeight() + 4;
    }

    private static final int PANEL_HEIGHT = 2 * 18 + 8 + 8; // the last 8 for the growth figures

    Optional<Rect2i> getPlantPanelRectangle() {
        if (getMenu().tier() == 0) return Optional.empty();
        return Optional.of(new Rect2i(leftPos + panelX(), topPos + panelTop(), -panelX(), PANEL_HEIGHT));
    }

    @Override
    public void drawInventoryBg(PoseStack pose, int x, int y, ResourceLocation texture) {
        if (getMenu().tier() == 0) {
            drawWindow(pose, getMenu().textureNamespace(), x, y, imageWidth, imageHeight);
            return;
        }
        super.drawInventoryBg(pose, x, y, texture);
        int top = y + panelTop();
        PotPanel.drawTab(pose, x + panelX(), top, x + 3, top + PANEL_HEIGHT);
        GuiHelper.renderSlotsBackground(pose, x + panelX() + 4, top + 4, pairs(), 2);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    @Override
    protected void drawSlotBg(PoseStack pose, int x, int y) {
        int tier = getMenu().tier();
        // The botany window texture already has its slots.
        if (tier == 0) return;
        GuiHelper.renderSlotsBackground(pose, x + 7 + gridOffset(tier), y + 17, PotTier.columns(tier), PotTier.rows(tier));
    }

    @Override
    protected void renderLabels(PoseStack pose, int mouseX, int mouseY) {
        super.renderLabels(pose, mouseX, mouseY);
        int menu = getMenu().containerId;
        if (getMenu().tier() == 0) {
            PotPanel.drawProgress(pose, menu, 0, INPUT_X + 8, SOIL_Y + 18);
            return;
        }
        for (int pair = 0; pair < pairs(); pair++) {
            PotPanel.drawProgress(pose, menu, pair, panelX() + 5 + pair * 18 + 8, panelTop() + 42);
        }
    }

    @Override
    protected String getStorageSettingsTabTooltip() {
        return "Pot settings";
    }
}
