package com.sophisticatedpots;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeGuiManager;

/** Client only. */
final class ClientSetup {
    private ClientSetup() {}

    static void register(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.register(new PotPanel());
        modBus.addListener((FMLClientSetupEvent event) ->
                event.enqueueWork(() -> {
                    UpgradeGuiManager.registerTab(MultiCookingContainer.TYPE, MultiCookingTab::new);
                    MenuScreens.register(PotMenu.TYPE.get(), PotScreen::new);
                    MenuScreens.register(PotSettingsMenu.TYPE.get(), PotSettingsScreen::new);
                }));
    }
}
