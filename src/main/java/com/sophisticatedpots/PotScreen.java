package com.sophisticatedpots;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;

/** Client only: soil and seed on the left, the twelve output slots beside them. */
public class PotScreen extends StorageScreenBase<PotMenu> {
    private static final int OUTPUT_COLUMNS = 6;
    private static final int OUTPUT_LEFT = 2; // in slots, leaving a gap after soil and seed

    PotScreen(PotMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    // Called from the super constructor, so only constants may be used here.
    @Override
    protected void updateStorageSlotsPositions() {
        for (int i = 0; i < getMenu().getNumberOfStorageInventorySlots(); i++) {
            Slot slot = getMenu().getSlot(i);
            slot.x = 8 + (2 + i % 6) * 18;
            slot.y = 18 + i / 6 * 18;
        }
    }

    @Override
    protected void drawSlotBg(PoseStack pose, int x, int y) {
        GuiHelper.renderSlotsBackground(pose, x + 7, y + 17, 1, 2);
        GuiHelper.renderSlotsBackground(pose, x + 7 + OUTPUT_LEFT * 18, y + 17, OUTPUT_COLUMNS, 2);
    }

    @Override
    protected String getStorageSettingsTabTooltip() {
        return "Pot settings";
    }
}
