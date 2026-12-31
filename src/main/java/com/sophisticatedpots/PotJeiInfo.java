package com.sophisticatedpots;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The help pages shown when looking one of the mod's items up in JEI. */
final class PotJeiInfo {
    private PotJeiInfo() {}

    static void register(IRecipeRegistration registration) {
        page(registration, "tiers", id -> ours(id) && id.getPath().endsWith("_pot_upgrade"));
        page(registration, "furnaces", id -> ours(id) && id.getPath().contains("_auto_"));
        page(registration, "wrench", id -> ours(id) && id.getPath().equals("pot_wrench"));
        // Also on the hopper pots themselves, where the sides are.
        page(registration, "sides", id -> ours(id) && id.getPath().equals("pot_wrench")
                || id.getNamespace().startsWith("botanypots") && id.getPath().contains("hopper"));
    }

    private static boolean ours(ResourceLocation id) {
        return id.getNamespace().equals(SophisticatedPots.ID);
    }

    private static void page(IRecipeRegistration registration, String name, Predicate<ResourceLocation> wanted) {
        List<ItemStack> items = new ArrayList<>();
        ForgeRegistries.ITEMS.getValues().forEach(item -> {
            if (wanted.test(item.getRegistryName())) items.add(new ItemStack(item));
        });
        if (items.isEmpty()) return;
        registration.addIngredientInfo(items, VanillaTypes.ITEM_STACK,
                new TranslatableComponent("jei." + SophisticatedPots.ID + "." + name));
    }
}
