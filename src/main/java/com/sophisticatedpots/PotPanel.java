package com.sophisticatedpots;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;


/** Client only: the empty upgrade column beside a pot that has no upgrades yet. */
public class PotPanel {
    private static final int COLUMN_WIDTH = 26;

    private boolean swallowRelease;

    private static boolean shows(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> container
                && Menus.isPotMenu(container.getMenu())
                && container.getMenu().containerId == Net.stateMenu;
    }

    private static int columnLeft(AbstractContainerScreen<?> screen) {
        return screen.getGuiLeft() - COLUMN_WIDTH + 1;
    }

    private static int columnTop(AbstractContainerScreen<?> screen) {
        return screen.getGuiTop() + 4;
    }

    private static int columnHeight() {
        return 8 + Net.state.getInt("slots") * 18;
    }

    private static boolean inColumn(AbstractContainerScreen<?> screen, double mx, double my) {
        int x = columnLeft(screen);
        int y = columnTop(screen);
        return mx >= x && mx < x + COLUMN_WIDTH - 1 && my >= y && my < y + columnHeight();
    }

    /** A tab growing out of the window's left edge, shaped like the one on Sophisticated storages. */
    static void drawTab(PoseStack pose, int left, int top, int right, int bottom) {
        // Outline with clipped corners, then the face running into the window.
        GuiComponent.fill(pose, left + 2, top, right - 3, bottom, 0xFF000000);
        GuiComponent.fill(pose, left, top + 2, left + 2, bottom - 2, 0xFF000000);
        GuiComponent.fill(pose, left + 1, top + 1, left + 2, bottom - 1, 0xFF000000);
        GuiComponent.fill(pose, left + 1, top + 2, right, bottom - 2, 0xFFC6C6C6);
        GuiComponent.fill(pose, left + 2, top + 1, right - 3, bottom - 1, 0xFFC6C6C6);
        GuiComponent.fill(pose, left + 2, top + 1, right - 1, top + 3, 0xFFFFFFFF);
        GuiComponent.fill(pose, left + 1, top + 2, left + 3, bottom - 3, 0xFFFFFFFF);
        GuiComponent.fill(pose, left + 3, bottom - 3, right - 3, bottom - 1, 0xFF555555);
    }

    /** Dashed square marking an empty upgrade slot. */
    private static void drawDashes(PoseStack pose, int x, int y) {
        for (int i = 0; i < 14; i += 4) {
            int end = Math.min(i + 2, 14);
            GuiComponent.fill(pose, x + i, y, x + end, y + 1, 0xFF373737);
            GuiComponent.fill(pose, x + i, y + 13, x + end, y + 14, 0xFF373737);
            GuiComponent.fill(pose, x, y + i, x + 1, y + end, 0xFF373737);
            GuiComponent.fill(pose, x + 13, y + i, x + 14, y + end, 0xFF373737);
        }
    }

    @SubscribeEvent
    public void draw(ContainerScreenEvent.DrawBackground event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        if (!shows(screen)) return;
        PoseStack pose = event.getPoseStack();
        int x = columnLeft(screen);
        int y = columnTop(screen);
        drawTab(pose, x, y, screen.getGuiLeft() + 3, y + columnHeight());
        for (int i = 0; i < Net.state.getInt("slots"); i++) {
            int left = x + 4;
            int top = y + 4 + i * 18;
            GuiComponent.fill(pose, left, top, left + 17, top + 17, 0xFF373737);
            GuiComponent.fill(pose, left + 1, top + 1, left + 18, top + 18, 0xFFFFFFFF);
            GuiComponent.fill(pose, left + 1, top + 1, left + 17, top + 17, 0xFF8B8B8B);
            drawDashes(pose, left + 2, top + 2);
        }
    }

    /** Writes a pair's growth, small and centred, under its slots. */
    static void drawProgress(PoseStack pose, int menu, int pair, int centre, int top) {
        if (menu != Net.progressMenu || pair >= Net.progress.length || Net.progress[pair] < 0) return;
        Font font = Minecraft.getInstance().font;
        String text = Net.progress[pair] + "%";
        pose.pushPose();
        pose.translate(centre, top, 0);
        pose.scale(0.7f, 0.7f, 1);
        font.draw(pose, text, -font.width(text) / 2f, 0, 0x404040);
        pose.popPose();
    }

    /** Botany Pots' own window, under the soil and seed. An upgraded pot's window does its own. */
    @SubscribeEvent
    public void foreground(ContainerScreenEvent.DrawForeground event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        if (!Menus.isPotMenu(screen.getMenu())) return;
        Slot soil = screen.getMenu().getSlot(0);
        Slot seed = screen.getMenu().getSlot(1);
        drawProgress(event.getPoseStack(), screen.getMenu().containerId, 0, soil.x + 8, Math.max(soil.y, seed.y) + 18);
    }

    // Both press and release are consumed, or the game treats them as dropping the held item.
    @SubscribeEvent
    public void press(ScreenEvent.MouseClickedEvent.Pre event) {
        swallowRelease = false;
        if (!shows(event.getScreen())) return;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) event.getScreen();
        int menu = screen.getMenu().containerId;
        var slot = screen.getSlotUnderMouse();

        if (inColumn(screen, event.getMouseX(), event.getMouseY())) {
            Net.send(new Net.Click(menu, ScreenActions.UPGRADE, 0, false));
        } else if (event.getButton() == 0 && Screen.hasShiftDown() && screen.getMenu().getCarried().isEmpty()
                && slot != null && slot.container instanceof Inventory && Upgrades.accepts(slot.getItem())) {
            Net.send(new Net.Click(menu, ScreenActions.INSTALL, screen.getMenu().slots.indexOf(slot), true));
        } else {
            return;
        }
        swallowRelease = true;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void release(ScreenEvent.MouseReleasedEvent.Pre event) {
        if (swallowRelease) {
            swallowRelease = false;
            event.setCanceled(true);
        }
    }
}
