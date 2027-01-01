package com.sophisticatedpots;

import mcp.mobius.waila.api.BlockAccessor;
import mcp.mobius.waila.api.IComponentProvider;
import mcp.mobius.waila.api.IServerDataProvider;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientRegistration;
import mcp.mobius.waila.api.IWailaCommonRegistration;
import mcp.mobius.waila.api.IWailaPlugin;
import mcp.mobius.waila.api.TooltipPosition;
import mcp.mobius.waila.api.WailaPlugin;
import mcp.mobius.waila.api.config.IPluginConfig;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

/** Only loaded by Jade: the tier and the side looked at. */
@WailaPlugin
public class PotJadePlugin implements IWailaPlugin, IComponentProvider, IServerDataProvider<BlockEntity> {
    private static final String KEY = SophisticatedPots.ID;

    @Override
    public void register(IWailaCommonRegistration registration) {
        if (!SophisticatedPots.active()) return;
        registration.registerBlockDataProvider(this, net.darkhax.botanypots.block.BlockEntityBotanyPot.class);
        if (ModList.get().isLoaded("botanypotstiers")) TieredJade.data(registration, this);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        if (!SophisticatedPots.active()) return;
        registration.registerComponentProvider(this, TooltipPosition.BODY,
                net.darkhax.botanypots.block.BlockBotanyPot.class);
        if (ModList.get().isLoaded("botanypotstiers")) TieredJade.client(registration, this);
    }

    /** Kept apart so nothing of Botany Pots Tiers is touched without it. */
    private static final class TieredJade {
        static void data(IWailaCommonRegistration registration, PotJadePlugin plugin) {
            registration.registerBlockDataProvider(plugin,
                    com.ultramega.botanypotstiers.block.TieredBlockEntityBotanyPot.class);
        }

        static void client(IWailaClientRegistration registration, PotJadePlugin plugin) {
            registration.registerComponentProvider(plugin, TooltipPosition.BODY,
                    com.ultramega.botanypotstiers.block.TieredBlockBotanyPot.class);
        }
    }

    @Override
    public void appendServerData(CompoundTag tag, ServerPlayer player, Level level, BlockEntity be,
                                 boolean showDetails) {
        Pot pot = Pot.of(be);
        PotData data = be.getCapability(SophisticatedPots.DATA).orElse(null);
        if (pot == null || data == null) return;
        CompoundTag own = new CompoundTag();
        own.putInt("tier", data.tier);
        if (pot.isHopper() && data.hasUpgrades()) own.putByteArray("sides", data.sides.clone());
        tag.put(KEY, own);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag own = accessor.getServerData().getCompound(KEY);
        int tier = own.getInt("tier");
        if (tier > 0 && tier <= PotTier.MAX) {
            tooltip.add(new TranslatableComponent("jade." + KEY + ".tier",
                    new TranslatableComponent("jade." + KEY + ".tier." + PotTier.NAMES[tier])));
        }
        byte[] sides = own.getByteArray("sides");
        Direction side = accessor.getSide();
        if (sides.length == 6 && side != null) {
            SideMode mode = SideMode.of(sides[side.get3DDataValue()]);
            Component label = new TextComponent(mode.label)
                    .withStyle(style -> style.withColor(mode.colour & 0xFFFFFF));
            tooltip.add(new TranslatableComponent("jade." + KEY + ".side." + side.getName(), label));
        }
    }
}
