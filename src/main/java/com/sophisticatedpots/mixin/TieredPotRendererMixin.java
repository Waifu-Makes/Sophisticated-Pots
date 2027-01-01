package com.sophisticatedpots.mixin;

import com.sophisticatedpots.PotTrim;
import com.ultramega.botanypotstiers.block.TieredBlockEntityBotanyPot;
import com.ultramega.botanypotstiers.data.displaystate.DisplayState;
import com.ultramega.botanypotstiers.data.recipes.crop.Crop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/** Leaves out the pot's one large plant when the mod draws it in a row with the extra ones. */
@Pseudo
@Mixin(targets = "com.ultramega.botanypotstiers.block.TieredBotanyPotRenderer", remap = false)
public abstract class TieredPotRendererMixin {
    // Should another version of the renderer not match, the large plant just stays.
    @Redirect(method = "render", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/ultramega/botanypotstiers/data/recipes/crop/Crop;getDisplayState(Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/core/BlockPos;Lcom/ultramega/botanypotstiers/block/TieredBlockEntityBotanyPot;)Ljava/util/List;"))
    private List<DisplayState> sophisticatedpots$crop(Crop crop, Level level, BlockPos pos, TieredBlockEntityBotanyPot pot) {
        return PotTrim.drawsAllPlants(pos) ? List.of() : crop.getDisplayState(level, pos, pot);
    }
}
