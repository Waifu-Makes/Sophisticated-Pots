package com.sophisticatedpots.mixin;

import com.sophisticatedpots.PotTrim;
import net.darkhax.botanypots.block.BlockEntityBotanyPot;
import net.darkhax.botanypots.data.displaystate.DisplayState;
import net.darkhax.botanypots.data.recipes.crop.Crop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/** Leaves out the pot's one large plant when the mod draws it in a row with the extra ones. */
@Mixin(targets = "net.darkhax.botanypots.block.BotanyPotRenderer", remap = false)
public abstract class BotanyPotRendererMixin {
    // Should another version of the renderer not match, the large plant just stays.
    @Redirect(method = "render", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/darkhax/botanypots/data/recipes/crop/Crop;getDisplayState(Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/darkhax/botanypots/block/BlockEntityBotanyPot;)Ljava/util/List;"))
    private List<DisplayState> sophisticatedpots$crop(Crop crop, Level level, BlockPos pos, BlockEntityBotanyPot pot) {
        return PotTrim.drawsAllPlants(pos) ? List.of() : crop.getDisplayState(level, pos, pot);
    }
}
