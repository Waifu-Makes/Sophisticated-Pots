package com.sophisticatedpots.mixin;

import com.sophisticatedpots.PotSides;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A hopper pot whose bottom is not an Output must not push downwards by itself. */
@Pseudo
@Mixin(targets = "com.ultramega.botanypotstiers.block.TieredBlockEntityBotanyPot", remap = false)
public abstract class TieredPotExportMixin {
    @Inject(method = "attemptExport", at = @At("HEAD"), cancellable = true, remap = false)
    private void sophisticatedpots$keep(CallbackInfo callback) {
        if (PotSides.blocksOwnExport((BlockEntity) (Object) this)) callback.cancel();
    }
}
