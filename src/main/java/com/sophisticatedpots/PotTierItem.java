package com.sophisticatedpots;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Right-clicked onto a hopper pot one tier below. */
class PotTierItem extends Item {
    final int tier;

    PotTierItem(int tier) {
        super(new Item.Properties().tab(PotItems.TAB));
        this.tier = tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(new TranslatableComponent(getDescriptionId() + ".tooltip", PotTier.slots(this.tier),
                PotTier.upgradeSlots(this.tier), PotTier.extraPairs(this.tier)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
