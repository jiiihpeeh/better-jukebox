package dev.j_p.betterjukebox.mixin;

import dev.j_p.betterjukebox.block.SingleJukeboxBlock;
import dev.j_p.betterjukebox.block.JukeboxWithRackBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Allays also hard-code Blocks.JUKEBOX in their dance check.
 */
@Mixin(net.minecraft.world.entity.animal.allay.Allay.class)
public class AllayMixin {
    @Redirect(
            method = "shouldStopDancing",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Ljava/lang/Object;)Z")
    )
    private boolean betterjukebox$acceptVariantJukebox(BlockState state, Object ignoredBlock) {
        return state.is(Blocks.JUKEBOX)
                || state.getBlock() instanceof SingleJukeboxBlock
                || state.getBlock() instanceof JukeboxWithRackBlock;
    }
}
