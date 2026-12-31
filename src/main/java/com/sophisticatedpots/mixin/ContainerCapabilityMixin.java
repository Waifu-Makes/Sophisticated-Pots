package com.sophisticatedpots.mixin;

import com.sophisticatedpots.PotSides;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.CapabilityItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Botany pots inherit vanilla's answer to "what is your inventory", which only knows their own
 * slots. An upgraded hopper pot gives its own instead. getCapability is Forge's, so not remapped.
 *
 * Bookshelf, which botany pots are built on, answers the same call from its own mixin. The lower
 * priority number makes this one run first; without it pipes and hoppers never reach the storage.
 */
@Mixin(value = BaseContainerBlockEntity.class, priority = 500, remap = false)
public abstract class ContainerCapabilityMixin {
    @Inject(method = "getCapability", at = @At("HEAD"), cancellable = true, remap = false)
    private <T> void sophisticatedpots$potSides(Capability<T> capability, Direction side,
                                                CallbackInfoReturnable<LazyOptional<T>> callback) {
        if (capability != CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) return;
        LazyOptional<?> handler = PotSides.handler((BlockEntity) (Object) this, side);
        if (handler != null) callback.setReturnValue(handler.cast());
    }
}
