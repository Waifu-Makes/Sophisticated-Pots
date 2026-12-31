package com.sophisticatedpots;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;

/** Only loaded by JEI. */
@JeiPlugin
public class PotJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(SophisticatedPots.ID, "jei");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (SophisticatedPots.active()) PotJeiInfo.register(registration);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // The pot window only exists with Core and Storage installed.
        if (ModList.get().isLoaded("sophisticatedcore") && ModList.get().isLoaded("sophisticatedstorage")) {
            PotJeiAreas.register(registration);
        }
    }
}
