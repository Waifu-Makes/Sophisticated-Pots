package com.sophisticatedpots;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerRegistry;

import java.util.ArrayList;
import java.util.List;

/** The pot's own upgrades: elite, ultra and creative auto smelting, smoking and blasting. */
final class PotItems {
    /** The mod's own page in the creative menu. */
    static final CreativeModeTab TAB = new CreativeModeTab(SophisticatedPots.ID) {
        @Override
        public ItemStack makeIcon() {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(SophisticatedPots.ID, "tab_icon")));
        }
    };

    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SophisticatedPots.ID);
    private static final List<RegistryObject<MultiCookingItem>> COOKING = new ArrayList<>();

    static {
        for (CookingKind kind : CookingKind.values()) {
            add("elite", kind, () -> PotConfig.ELITE_LANES.get());
            add("ultra", kind, () -> PotConfig.ULTRA_LANES.get());
            add("creative", kind, () -> PotConfig.CREATIVE_LANES.get());
        }
    }

    static {
        for (int tier = 1; tier <= PotTier.MAX; tier++) {
            int level = tier;
            ITEMS.register(PotTier.NAMES[tier] + "_pot_upgrade", () -> new PotTierItem(level));
        }
    }

    static {
        ITEMS.register("pot_wrench", PotWrenchItem::new);
    }

    static {
        // Only there to be drawn on the creative tab.
        ITEMS.register("tab_icon", () -> new Item(new Item.Properties()));
    }

    private PotItems() {}

    private static void add(String tier, CookingKind kind, java.util.function.Supplier<Integer> lanes) {
        String name = tier + "_auto_" + kind.name().toLowerCase(java.util.Locale.ROOT) + "_upgrade";
        COOKING.add(ITEMS.register(name, () -> new MultiCookingItem(kind, lanes)));
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() ->
                COOKING.forEach(item -> UpgradeContainerRegistry.register(item.getId(), MultiCookingContainer.TYPE))));
    }
}
