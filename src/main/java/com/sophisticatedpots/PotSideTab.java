package com.sophisticatedpots;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import net.p3pp3rf1y.sophisticatedcore.client.gui.SettingsScreen;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ItemButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.settings.SettingsTab;
import net.p3pp3rf1y.sophisticatedcore.settings.itemdisplay.ItemDisplaySettingsContainer;

import java.util.List;
import java.util.Optional;

/**
 * Client only: the pot unfolded like a cube, each face coloured by what that side does.
 * It takes the place of the Item Display tab, which means nothing on a pot.
 */
class PotSideTab extends SettingsTab<ItemDisplaySettingsContainer> {
    PotSideTab(ItemDisplaySettingsContainer container, Position position, SettingsScreen screen) {
        super(container, position, screen, new TextComponent("Sides"),
                List.of(new TextComponent("Side Settings")), List.of(new TextComponent("Side Settings")),
                onClick -> new ItemButton(new Position(position.x() + 1, position.y() + 4), onClick,
                        new ItemStack(ForgeRegistries.ITEMS.getValue(
                                new ResourceLocation(SophisticatedPots.ID, "pot_wrench"))),
                        new TextComponent("Side Settings")));
        addHideableChild(new Cube(new Position(x + 3, y + 24), (PotSettingsMenu) screen.getMenu()));
    }

    @Override
    public Optional<Integer> getSlotOverlayColor(int slotNumber, boolean templateLoadHovered) {
        return Optional.empty();
    }

    @Override
    public void handleSlotClick(Slot slot, int mouseButton) {}

    private static final class Cube extends WidgetBase {
        private static final int STEP = 19;
        private static final int SIZE = 18;
        /** Column and row of each face, in Direction's order: down, up, north, south, west, east. */
        private static final int[][] PLACE = {{1, 2}, {1, 0}, {1, 1}, {3, 1}, {0, 1}, {2, 1}};
        private static final String[] LETTER = {"B", "T", "N", "S", "W", "E"};
        private static final String[] NAME = {"Bottom", "Top", "North", "South", "West", "East"};

        private final PotSettingsMenu menu;

        private Cube(Position position, PotSettingsMenu menu) {
            super(position, new Dimension(4 * STEP, 3 * STEP + 4 + 4 * 10));
            this.menu = menu;
        }

        private Direction faceAt(double mouseX, double mouseY) {
            for (Direction side : Direction.values()) {
                int left = x + PLACE[side.get3DDataValue()][0] * STEP;
                int top = y + PLACE[side.get3DDataValue()][1] * STEP;
                if (mouseX >= left && mouseX < left + SIZE && mouseY >= top && mouseY < top + SIZE) return side;
            }
            return null;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            Direction side = faceAt(mouseX, mouseY);
            if (side == null || button > 1) return false;
            boolean backwards = button == 1;
            menu.cycleSide(side, backwards);
            Net.send(new Net.Click(menu.containerId, ScreenActions.SIDE, side.get3DDataValue(), backwards));
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            return true;
        }

        @Override
        protected void renderBg(PoseStack pose, Minecraft minecraft, int mouseX, int mouseY) {
            Direction hovered = faceAt(mouseX, mouseY);
            for (Direction side : Direction.values()) {
                int i = side.get3DDataValue();
                int left = x + PLACE[i][0] * STEP;
                int top = y + PLACE[i][1] * STEP;
                GuiComponent.fill(pose, left, top, left + SIZE, top + SIZE, side == hovered ? 0xFFFFFFFF : 0xFF373737);
                GuiComponent.fill(pose, left + 1, top + 1, left + SIZE - 1, top + SIZE - 1, menu.side(side).colour);
                font.drawShadow(pose, LETTER[i], left + (SIZE - font.width(LETTER[i])) / 2 + 1, top + 5, 0xFFFFFF);
            }
            int top = y + 3 * STEP + 4;
            for (SideMode mode : SideMode.values()) {
                GuiComponent.fill(pose, x, top, x + 8, top + 8, mode.colour);
                font.draw(pose, mode.label, x + 12, top, 0x404040);
                top += 10;
            }
        }

        @Override
        public void renderTooltip(Screen screen, PoseStack pose, int mouseX, int mouseY) {
            Direction side = faceAt(mouseX, mouseY);
            if (side == null) return;
            Component line = new TextComponent(NAME[side.get3DDataValue()] + ": " + menu.side(side).label);
            screen.renderTooltip(pose, line, mouseX, mouseY);
        }

        @Override
        protected void renderWidget(PoseStack pose, int mouseX, int mouseY, float partialTicks) {}

        @Override
        public void updateNarration(NarrationElementOutput output) {}
    }
}
