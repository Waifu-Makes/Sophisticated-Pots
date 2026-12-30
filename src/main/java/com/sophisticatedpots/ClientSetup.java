package com.sophisticatedpots;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeGuiManager;

/** Client only. */
final class ClientSetup {
    private ClientSetup() {}

    static void register(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.register(new PotPanel());
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::potTooltip);
        modBus.addListener((FMLClientSetupEvent event) ->
                event.enqueueWork(() -> {
                    UpgradeGuiManager.registerTab(MultiCookingContainer.TYPE, MultiCookingTab::new);
                    MenuScreens.register(PotMenu.TYPE.get(), PotScreen::new);
                    MenuScreens.register(PotSettingsMenu.TYPE.get(), PotSettingsScreen::new);
                }));
    }

    /** Adds Botany Pots' soil and seed hints inside the upgraded pot's window. */
    private static void potTooltip(ItemTooltipEvent event) {
        if (!(Minecraft.getInstance().screen instanceof PotScreen screen)) return;
        Slot hovered = screen.getSlotUnderMouse();
        if (hovered == null || hovered.getItem() != event.getItemStack() || Minecraft.getInstance().level == null) return;
        BlockEntity be = screen.getMenu().getBlockPosition()
                .map(Minecraft.getInstance().level::getBlockEntity).orElse(null);
        Pot pot = be == null ? null : Pot.of(be);
        if (pot == null) return;
        int slot = hovered instanceof PotMenu.PotSlot ? hovered.getContainerSlot() : -1;
        pot.tooltip(event.getToolTip(), event.getItemStack(), slot, event.getFlags().isAdvanced());
    }
}
