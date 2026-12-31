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
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

/** Only loaded by Jade: the tier, the side looked at and how far each plant has grown. */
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
        ListTag plants = new ListTag();
        add(plants, pot.container().getItem(1), pot.progress());
        for (int pair = 0; pair < PotTier.extraPairs(data.tier); pair++) {
            ItemStack soil = data.plants.getItem(pair * 2);
            ItemStack seed = data.plants.getItem(pair * 2 + 1);
            int needed = soil.isEmpty() || seed.isEmpty() ? -1 : pot.growthTicks(soil, seed);
            add(plants, seed, needed <= 0 ? -1 : (int) Math.min(100, data.growth[pair] * 100L / needed));
        }
        own.put("plants", plants);
        tag.put(KEY, own);
    }

    private static void add(ListTag plants, ItemStack seed, int progress) {
        if (seed.isEmpty()) return;
        CompoundTag plant = new CompoundTag();
        plant.put("seed", seed.save(new CompoundTag()));
        plant.putInt("progress", progress);
        plants.add(plant);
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
        for (Tag entry : own.getList("plants", Tag.TAG_COMPOUND)) {
            CompoundTag plant = (CompoundTag) entry;
            Component name = ItemStack.of(plant.getCompound("seed")).getHoverName();
            int progress = plant.getInt("progress");
            tooltip.add(progress < 0
                    ? new TranslatableComponent("jade." + KEY + ".stalled", name)
                    : new TranslatableComponent("jade." + KEY + ".growing", name, progress));
        }
    }
}
