package com.sophisticatedpots;

import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;

import java.util.ArrayList;
import java.util.List;

/** Tells JEI which parts of the screen the pot window takes up. */
final class PotJeiAreas {
    private PotJeiAreas() {}

    static void register(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(PotScreen.class, new IGuiContainerHandler<PotScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(PotScreen screen) {
                List<Rect2i> areas = new ArrayList<>();
                screen.getUpgradeSlotsRectangle().ifPresent(areas::add);
                screen.getSortButtonsRectangle().ifPresent(areas::add);
                areas.addAll(screen.getUpgradeSettingsControl().getTabRectangles());
                // With a tab open, claim everything right of the window so JEI's list steps aside.
                if (screen.getMenu().getUpgradeContainers().values().stream().anyMatch(UpgradeContainerBase::isOpen)) {
                    int right = screen.getGuiLeft() + screen.getXSize();
                    areas.add(new Rect2i(right, 0, Math.max(0, screen.width - right), screen.height));
                }
                return areas;
            }
        });
        registration.addGuiContainerHandler(PotSettingsScreen.class, new IGuiContainerHandler<PotSettingsScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(PotSettingsScreen screen) {
                List<Rect2i> areas = new ArrayList<>(screen.getSettingsTabControl().getTabRectangles());
                areas.add(screen.upgradeArea());
                return areas;
            }
        });
    }
}
