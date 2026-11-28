package dev.j_p.betterjukebox.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class JukeboxUtil {
    private JukeboxUtil() {
    }

    public static boolean isPlayableDisc(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.JUKEBOX_PLAYABLE) && JukeboxSong.fromStack(stack).isPresent();
    }

    public static Optional<Holder<JukeboxSong>> song(ItemStack stack) {
        return JukeboxSong.fromStack(stack);
    }

    /**
     * True once the song has played its declared length. Vanilla adds 20 ticks of
     * end padding before stopping; looping jukeboxes should not wait for that.
     */
    public static boolean atSongEnd(@Nullable JukeboxSong song, long ticksSinceStart) {
        return song != null && ticksSinceStart >= song.lengthInTicks();
    }

    public static int comparatorOutput(ItemStack stack) {
        return JukeboxSong.fromStack(stack)
                .map(Holder::value)
                .map(JukeboxSong::comparatorOutput)
                .orElse(0);
    }

    public static void popOut(Level level, BlockPos pos, ItemStack stack) {
        if (level.isClientSide() || stack.isEmpty()) {
            return;
        }

        Vec3 itemPos = Vec3.atLowerCornerWithOffset(pos, 0.5, 1.01, 0.5)
                .offsetRandomXZ(level.getRandom(), 0.7F);
        ItemEntity entity = new ItemEntity(level, itemPos.x(), itemPos.y(), itemPos.z(), stack.copy());
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }
}
