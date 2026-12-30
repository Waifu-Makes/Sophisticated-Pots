package com.sophisticatedpots;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeSettingsTab;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogic;
import net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogicContainer;
import net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogicControl;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.CookingLogic;

/** Client only: input filter, the lanes side by side with the fuel slot, fuel filter. */
class MultiCookingTab extends UpgradeSettingsTab<MultiCookingContainer> {
    private final FilterLogicControl<FilterLogic, FilterLogicContainer<FilterLogic>> inputFilter;
    private final FilterLogicControl<FilterLogic, FilterLogicContainer<FilterLogic>> fuelFilter;
    private final Lanes lanes;

    MultiCookingTab(MultiCookingContainer container, Position position, StorageScreenBase<?> screen) {
        super(container, position, screen, new TranslatableComponent(key(container) + ".tab"),
                new TranslatableComponent(key(container) + ".tab"));
        CookingKind kind = ((MultiCookingItem) container.getUpgradeStack().getItem()).kind;
        inputFilter = addHideableChild(new FilterLogicControl.Advanced(screen, new Position(x + 3, y + 24),
                container.inputFilter, kind.config().inputFilterSlotsInRow.get()));
        lanes = addHideableChild(new Lanes(new Position(x + 3, y + 84), container));
        fuelFilter = addHideableChild(new FilterLogicControl<>(screen, new Position(x + 3, y + 142),
                container.fuelFilter, kind.config().fuelFilterSlotsInRow.get()));
    }

    private static String key(MultiCookingContainer container) {
        return container.getUpgradeStack().getItem().getDescriptionId();
    }

    @Override
    protected void moveSlotsToTab() {
        inputFilter.moveSlotsToView();
        lanes.moveSlotsToView(screen.getGuiLeft(), screen.getGuiTop());
        fuelFilter.moveSlotsToView();
    }

    private static final class Lanes extends WidgetBase {
        private final MultiCookingContainer container;

        private Lanes(Position position, MultiCookingContainer container) {
            super(position, new Dimension(container.inputs.size() * 18 + 22, 54));
            this.container = container;
        }

        private int fuelX() {
            return x + container.inputs.size() * 18 + 4;
        }

        void moveSlotsToView(int left, int top) {
            for (int i = 0; i < container.inputs.size(); i++) {
                place(container.inputs.get(i), x + i * 18 - left, y - top);
                place(container.outputs.get(i), x + i * 18 - left, y + 36 - top);
            }
            place(container.fuel, fuelX() - left, y - top);
        }

        private static void place(Slot slot, int left, int top) {
            slot.x = left + 1;
            slot.y = top + 1;
        }

        @Override
        protected void renderBg(PoseStack pose, Minecraft minecraft, int mouseX, int mouseY) {
            Level world = minecraft.level;
            if (world == null) return;
            float flame = 0;
            for (int i = 0; i < container.inputs.size(); i++) {
                int left = x + i * 18;
                GuiHelper.renderSlotsBackground(pose, left, y, 1, 1);
                GuiHelper.renderSlotsBackground(pose, left, y + 36, 1, 1);
                CookingLogic<?> lane = container.getUpgradeWrapper().lane(i);
                GuiComponent.fill(pose, left + 7, y + 20, left + 11, y + 34, 0xFF8B8B8B);
                if (lane.isCooking()) {
                    int done = (int) (14 * progress(world, lane.getCookTimeFinish(), lane.getCookTimeTotal()));
                    GuiComponent.fill(pose, left + 7, y + 20, left + 11, y + 20 + done, 0xFFFFFFFF);
                }
                if (lane.isBurning(world)) {
                    flame = Math.max(flame, 1 - progress(world, lane.getBurnTimeFinish(), lane.getBurnTimeTotal()));
                }
            }
            GuiHelper.renderSlotsBackground(pose, fuelX(), y, 1, 1);
            // How much of the longest burning piece of fuel is left.
            GuiComponent.fill(pose, fuelX() + 6, y + 20, fuelX() + 12, y + 34, 0xFF8B8B8B);
            GuiComponent.fill(pose, fuelX() + 6, y + 34 - (int) (14 * flame), fuelX() + 12, y + 34, 0xFFFF9A1F);
        }

        private static float progress(Level world, long finish, int total) {
            if (total <= 0) return 0;
            return Math.min(1, Math.max(0, 1 - (float) (finish - world.getGameTime()) / total));
        }

        @Override
        public void render(PoseStack pose, int mouseX, int mouseY, float partialTicks) {
            renderBg(pose, Minecraft.getInstance(), mouseX, mouseY);
        }

        @Override
        public void updateNarration(NarrationElementOutput output) {}
    }
}
