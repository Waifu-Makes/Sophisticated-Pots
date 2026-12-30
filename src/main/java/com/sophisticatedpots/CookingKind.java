package com.sophisticatedpots;

import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeConfig;
import net.p3pp3rf1y.sophisticatedstorage.Config;

/** Which furnace a multi-lane upgrade stands in for; speeds and settings are Storage's own. */
enum CookingKind {
    SMELTING, SMOKING, BLASTING;

    RecipeType<? extends AbstractCookingRecipe> recipes() {
        return switch (this) {
            case SMELTING -> RecipeType.SMELTING;
            case SMOKING -> RecipeType.SMOKING;
            case BLASTING -> RecipeType.BLASTING;
        };
    }

    float burnTimeModifier() {
        return this == SMELTING ? 1f : 0.5f;
    }

    AutoCookingUpgradeConfig config() {
        return switch (this) {
            case SMELTING -> Config.SERVER.autoSmeltingUpgrade;
            case SMOKING -> Config.SERVER.autoSmokingUpgrade;
            case BLASTING -> Config.SERVER.autoBlastingUpgrade;
        };
    }
}
