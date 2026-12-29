package com.sophisticatedpots;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/** Client only: upgrade and storage panel drawn to the left of the pot screen. */
public class PotPanel {
    private static final int COLUMNS = 5;
    private static final int WIDTH = COLUMNS * 18 + 8;
    private static final int STORED_ROWS = 3;

    private record Slot(int area, int index, int x, int y, ItemStack stack, int amount, int max) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + 18 && my >= y && my < y + 18;
        }
    }

    private static boolean shows(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> container
                && Menus.isPotMenu(container.getMenu())
                && container.getMenu().containerId == Net.stateMenu;
    }

    private static int left(AbstractContainerScreen<?> screen) {
        return Math.max(0, screen.getGuiLeft() - WIDTH - 2);
    }

    private static int height() {
        return Net.state.getBoolean("smelts") ? 138 : 118;
    }

    private static List<Slot> slots(AbstractContainerScreen<?> screen) {
        CompoundTag state = Net.state;
        int x = left(screen) + 4;
        int y = screen.getGuiTop();
        List<Slot> result = new ArrayList<>();
        ListTag upgrades = state.getList("upgrades", Tag.TAG_COMPOUND);
        for (int i = 0; i < state.getInt("slots"); i++) {
            ItemStack stack = i < upgrades.size() ? ItemStack.of(upgrades.getCompound(i)) : ItemStack.EMPTY;
            result.add(new Slot(ScreenActions.UPGRADE, i, x + i * 18, y + 15, stack, 1, 0));
        }
        ListTag stored = state.getList("stored", Tag.TAG_COMPOUND);
        for (int i = 0; i < PotData.SLOTS; i++) {
            ItemStack stack = i < stored.size() ? ItemStack.of(stored.getCompound(i)) : ItemStack.EMPTY;
            int amount = i < stored.size() ? stored.getCompound(i).getInt("amount") : 0;
            result.add(new Slot(ScreenActions.STORED, i, x + i % COLUMNS * 18, y + 58 + i / COLUMNS * 18, stack, amount,
                    i < stored.size() ? stored.getCompound(i).getInt("max") : 0));
        }
        if (state.getBoolean("smelts")) {
            ItemStack fuel = ItemStack.of(state.getCompound("fuel"));
            result.add(new Slot(ScreenActions.FUEL, 0, x + 36, y + 58 + STORED_ROWS * 18 + 3, fuel, fuel.getCount(), 0));
        }
        return result;
    }

    private static String amountText(int amount) {
        if (amount <= 1) return "";
        if (amount < 1000) return Integer.toString(amount);
        return amount < 1_000_000 ? amount / 1000 + "k" : amount / 1_000_000 + "M";
    }

    @SubscribeEvent
    public void draw(ContainerScreenEvent.DrawBackground event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        if (!shows(screen)) return;
        Minecraft mc = Minecraft.getInstance();
        PoseStack pose = event.getPoseStack();
        int x = left(screen);
        int y = screen.getGuiTop();
        GuiComponent.fill(pose, x, y, x + WIDTH, y + height(), 0xFF373737);
        GuiComponent.fill(pose, x + 1, y + 1, x + WIDTH - 1, y + height() - 1, 0xFFC6C6C6);
        mc.font.draw(pose, "Upgrades", x + 5, y + 5, 0x404040);
        mc.font.draw(pose, "Max/slot: " + amountText(Net.state.getInt("limit")), x + 5, y + 37, 0x404040);
        mc.font.draw(pose, "Storage", x + 5, y + 48, 0x404040);
        if (Net.state.getBoolean("smelts")) {
            mc.font.draw(pose, "Fuel", x + 5, y + 58 + STORED_ROWS * 18 + 8, 0x404040);
        }
        for (Slot slot : slots(screen)) {
            GuiComponent.fill(pose, slot.x(), slot.y(), slot.x() + 18, slot.y() + 18, 0xFF373737);
            boolean hover = slot.contains(event.getMouseX(), event.getMouseY());
            GuiComponent.fill(pose, slot.x() + 1, slot.y() + 1, slot.x() + 17, slot.y() + 17,
                    hover ? 0xFFC5C5C5 : 0xFF8B8B8B);
        }
        for (Slot slot : slots(screen)) {
            if (slot.stack().isEmpty()) continue;
            mc.getItemRenderer().renderAndDecorateItem(slot.stack(), slot.x() + 1, slot.y() + 1);
            mc.getItemRenderer().renderGuiItemDecorations(mc.font, slot.stack(), slot.x() + 1, slot.y() + 1,
                    amountText(slot.amount()));
        }
    }

    @SubscribeEvent
    public void tooltip(ScreenEvent.DrawScreenEvent.Post event) {
        if (!shows(event.getScreen())) return;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) event.getScreen();
        if (!screen.getMenu().getCarried().isEmpty()) return;
        for (Slot slot : slots(screen)) {
            if (!slot.stack().isEmpty() && slot.contains(event.getMouseX(), event.getMouseY())) {
                List<Component> lines = new ArrayList<>(screen.getTooltipFromItem(slot.stack()));
                if (slot.area() == ScreenActions.STORED) {
                    lines.add(new TextComponent("Count: ")
                            .append(new TextComponent(Integer.toString(slot.amount())).withStyle(ChatFormatting.DARK_AQUA))
                            .append(" / ")
                            .append(new TextComponent(Integer.toString(slot.max())).withStyle(ChatFormatting.DARK_AQUA)));
                }
                screen.renderComponentTooltip(event.getPoseStack(), lines, event.getMouseX(), event.getMouseY());
                return;
            }
        }
    }

    // Both press and release are consumed, or the game treats them as dropping the held item.
    private static boolean inside(Screen screen, double mx, double my) {
        if (!shows(screen)) return false;
        AbstractContainerScreen<?> container = (AbstractContainerScreen<?>) screen;
        int x = left(container);
        int y = container.getGuiTop();
        return mx >= x && mx < x + WIDTH && my >= y && my < y + height();
    }

    @SubscribeEvent
    public void press(ScreenEvent.MouseClickedEvent.Pre event) {
        if (!inside(event.getScreen(), event.getMouseX(), event.getMouseY())) return;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) event.getScreen();
        for (Slot slot : slots(screen)) {
            if (slot.contains(event.getMouseX(), event.getMouseY())) {
                Net.send(new Net.Click(screen.getMenu().containerId, slot.area(), slot.index(), Screen.hasShiftDown()));
                break;
            }
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void release(ScreenEvent.MouseReleasedEvent.Pre event) {
        if (inside(event.getScreen(), event.getMouseX(), event.getMouseY())) event.setCanceled(true);
    }
}
