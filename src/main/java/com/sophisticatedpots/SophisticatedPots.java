package com.sophisticatedpots;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(SophisticatedPots.ID)
public class SophisticatedPots {
    public static final String ID = "sophisticatedpots";
    static final Capability<PotData> DATA = CapabilityManager.get(new CapabilityToken<>() {});

    /** Upgrades only work with both Sophisticated mods installed. */
    static boolean active() {
        return ModList.get().isLoaded("sophisticatedcore") && ModList.get().isLoaded("sophisticatedstorage");
    }

    public SophisticatedPots() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, PotConfig.SPEC);
        FMLJavaModLoadingContext.get().getModEventBus()
                .addListener((RegisterCapabilitiesEvent e) -> e.register(PotData.class));
        // Always attached, so stored data survives even if Core is temporarily missing.
        MinecraftForge.EVENT_BUS.addGenericListener(BlockEntity.class, SophisticatedPots::attach);
        // Without Sophisticated Core and Storage the pots behave exactly as normal.
        if (active()) {
            Net.register();
            PotSettingsMenu.init();
            PotItems.register(FMLJavaModLoadingContext.get().getModEventBus());
            PotMenu.MENUS.register(FMLJavaModLoadingContext.get().getModEventBus());
            MinecraftForge.EVENT_BUS.register(new PotEvents());
            if (FMLEnvironment.dist.isClient()) {
                ClientSetup.register(FMLJavaModLoadingContext.get().getModEventBus());
            }
        }
    }

    private static void attach(AttachCapabilitiesEvent<BlockEntity> event) {
        BlockEntity be = event.getObject();
        if (Pot.isPot(be)) {
            event.addCapability(new ResourceLocation(ID, "data"), new PotData(be));
        }
    }
}
