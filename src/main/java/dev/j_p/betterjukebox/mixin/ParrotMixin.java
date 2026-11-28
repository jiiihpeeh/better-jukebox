package dev.j_p.betterjukebox.mixin;

import dev.j_p.betterjukebox.block.SingleJukeboxBlock;
import dev.j_p.betterjukebox.block.JukeboxWithRackBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Parrots hard-code Blocks.JUKEBOX when checking whether their dance partner still exists.
 */
@Mixin(net.minecraft.world.entity.animal.parrot.Parrot.class)
public class ParrotMixin {
    @Redirect(
            method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Ljava/lang/Object;)Z")
    )
    private boolean betterjukebox$acceptVariantJukebox(BlockState state, Object ignoredBlock) {
        return state.is(Blocks.JUKEBOX)
                || state.getBlock() instanceof SingleJukeboxBlock
                || state.getBlock() instanceof JukeboxWithRackBlock;
    }
}
