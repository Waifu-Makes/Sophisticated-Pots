package com.sophisticatedpots;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/** Client only: the upgrade column beside the pot screen and the upgraded storage inside it. */
public class PotPanel {
    private static final int COLUMN_WIDTH = 26;
    private static final int STORAGE_COLUMNS = 4;
    // Item positions of a hopper pot's own output slots; a basic pot has room a bit further right.
    private static final int HOPPER_X = 80;
    private static final int BASIC_X = 100;
    private static final int STORAGE_Y = 17;

    private boolean swallowRelease;

    /** x and y are the top left of the 18x18 slot frame. */
    private record Cell(int area, int index, int x, int y, ItemStack stack, int amount, int max) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + 18 && my >= y && my < y + 18;
        }
    }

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

    private static int upgradeSlots() {
        return Math.max(Net.state.getInt("slots"), Net.state.getList("upgrades", Tag.TAG_COMPOUND).size());
    }

    private static int columnHeight() {
        return 8 + upgradeSlots() * 18 + (Net.state.getBoolean("smelts") ? 22 : 0);
    }

    private static boolean inColumn(AbstractContainerScreen<?> screen, double mx, double my) {
        int x = columnLeft(screen);
        int y = columnTop(screen);
        return mx >= x && mx < x + COLUMN_WIDTH - 1 && my >= y && my < y + columnHeight();
    }

    /** The storage only exists once the pot is upgraded (or still holds something). */
    private static List<Cell> cells(AbstractContainerScreen<?> screen) {
        CompoundTag state = Net.state;
        List<Cell> result = new ArrayList<>();
        int x = columnLeft(screen) + 4;
        int y = columnTop(screen) + 4;
        ListTag upgrades = state.getList("upgrades", Tag.TAG_COMPOUND);
        int upgradeSlots = upgradeSlots();
        for (int i = 0; i < upgradeSlots; i++) {
            ItemStack stack = i < upgrades.size() ? ItemStack.of(upgrades.getCompound(i)) : ItemStack.EMPTY;
            result.add(new Cell(ScreenActions.UPGRADE, i, x, y + i * 18, stack, 1, 0));
        }
        if (state.getBoolean("smelts")) {
            ItemStack fuel = ItemStack.of(state.getCompound("fuel"));
            result.add(new Cell(ScreenActions.FUEL, 0, x, y + upgradeSlots * 18 + 4, fuel, fuel.getCount(), 0));
        }
        ListTag stored = state.getList("stored", Tag.TAG_COMPOUND);
        if (upgrades.isEmpty() && stored.isEmpty()) return result;
        int left = screen.getGuiLeft() + (state.getBoolean("hopper") ? HOPPER_X : BASIC_X) - 1;
        int top = screen.getGuiTop() + STORAGE_Y - 1;
        for (int i = 0; i < PotData.SLOTS; i++) {
            CompoundTag item = i < stored.size() ? stored.getCompound(i) : new CompoundTag();
            result.add(new Cell(ScreenActions.STORED, i,
                    left + i % STORAGE_COLUMNS * 18, top + i / STORAGE_COLUMNS * 18,
                    i < stored.size() ? ItemStack.of(item) : ItemStack.EMPTY,
                    item.getInt("amount"), item.getInt("max")));
        }
        return result;
    }

    private static String amountText(int amount) {
        if (amount <= 1) return "";
        if (amount < 1000) return Integer.toString(amount);
        return amount < 1_000_000 ? amount / 1000 + "k" : amount / 1_000_000 + "M";
    }

    /** A tab growing out of the window's left edge, shaped like the one on Sophisticated storages. */
    private static void drawTab(PoseStack pose, int left, int top, int right, int bottom) {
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
        Minecraft mc = Minecraft.getInstance();
        PoseStack pose = event.getPoseStack();
        int x = columnLeft(screen);
        int y = columnTop(screen);
        drawTab(pose, x, y, screen.getGuiLeft() + 3, y + columnHeight());
    }

    // Slots are drawn after the pot's own, so nothing left in those can cover the items or counts.
    @SubscribeEvent
    public void drawSlots(ContainerScreenEvent.DrawForeground event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        if (!shows(screen)) return;
        Minecraft mc = Minecraft.getInstance();
        PoseStack pose = event.getPoseStack();
        List<Cell> cells = cells(screen);
        // The foreground is already offset to the window's corner.
        int dx = -screen.getGuiLeft();
        int dy = -screen.getGuiTop();

        RenderSystem.disableDepthTest();
        for (Cell cell : cells) {
            int x = cell.x() + dx;
            int y = cell.y() + dy;
            GuiComponent.fill(pose, x, y, x + 17, y + 17, 0xFF373737);
            GuiComponent.fill(pose, x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
            boolean hover = cell.contains(event.getMouseX(), event.getMouseY());
            GuiComponent.fill(pose, x + 1, y + 1, x + 17, y + 17, hover ? 0xFFC5C5C5 : 0xFF8B8B8B);
            if (cell.area() == ScreenActions.UPGRADE && cell.stack().isEmpty()) {
                drawDashes(pose, x + 2, y + 2);
            }
        }
        RenderSystem.enableDepthTest();

        // Above the pot's slot items, below the item held on the cursor.
        float previous = mc.getItemRenderer().blitOffset;
        mc.getItemRenderer().blitOffset = 110;
        for (Cell cell : cells) {
            if (cell.stack().isEmpty()) continue;
            int x = cell.x() + dx + 1;
            int y = cell.y() + dy + 1;
            mc.getItemRenderer().renderAndDecorateItem(cell.stack(), x, y);
            mc.getItemRenderer().renderGuiItemDecorations(mc.font, cell.stack(), x, y, amountText(cell.amount()));
        }
        mc.getItemRenderer().blitOffset = previous;
    }

    @SubscribeEvent
    public void tooltip(ScreenEvent.DrawScreenEvent.Post event) {
        if (!shows(event.getScreen())) return;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) event.getScreen();
        if (!screen.getMenu().getCarried().isEmpty()) return;
        for (Cell cell : cells(screen)) {
            if (!cell.stack().isEmpty() && cell.contains(event.getMouseX(), event.getMouseY())) {
                List<Component> lines = new ArrayList<>(screen.getTooltipFromItem(cell.stack()));
                if (cell.area() == ScreenActions.STORED) {
                    lines.add(new TextComponent("Count: ")
                            .append(new TextComponent(Integer.toString(cell.amount())).withStyle(ChatFormatting.DARK_AQUA))
                            .append(" / ")
                            .append(new TextComponent(Integer.toString(cell.max())).withStyle(ChatFormatting.DARK_AQUA)));
                }
                screen.renderComponentTooltip(event.getPoseStack(), lines, event.getMouseX(), event.getMouseY());
                return;
            }
        }
    }

    // Both press and release are consumed, or the game treats them as dropping the held item.
    @SubscribeEvent
    public void press(ScreenEvent.MouseClickedEvent.Pre event) {
        swallowRelease = false;
        if (!shows(event.getScreen())) return;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) event.getScreen();
        int menu = screen.getMenu().containerId;
        double mx = event.getMouseX();
        double my = event.getMouseY();

        for (Cell cell : cells(screen)) {
            if (cell.contains(mx, my)) {
                Net.send(new Net.Click(menu, cell.area(), cell.index(), Screen.hasShiftDown()));
                swallowRelease = true;
                event.setCanceled(true);
                return;
            }
        }
        if (inColumn(screen, mx, my)) {
            swallowRelease = true;
            event.setCanceled(true);
            return;
        }

        var slot = screen.getSlotUnderMouse();
        if (event.getButton() == 0 && Screen.hasShiftDown() && screen.getMenu().getCarried().isEmpty()
                && slot != null && slot.container instanceof Inventory && Upgrades.accepts(slot.getItem())
                && Net.state.getList("upgrades", Tag.TAG_COMPOUND).size() < Net.state.getInt("slots")) {
            Net.send(new Net.Click(menu, ScreenActions.INSTALL, screen.getMenu().slots.indexOf(slot), true));
            swallowRelease = true;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void release(ScreenEvent.MouseReleasedEvent.Pre event) {
        if (swallowRelease) {
            swallowRelease = false;
            event.setCanceled(true);
        }
    }
}
