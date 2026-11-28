package dev.j_p.betterjukebox.block;

import dev.j_p.betterjukebox.block.entity.JukeboxWithRackBlockEntity;
import dev.j_p.betterjukebox.menu.RackJukeboxMenu;
import dev.j_p.betterjukebox.registry.ModBlockEntities;
import dev.j_p.betterjukebox.util.JukeboxUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * A looping jukebox with 54 disc slots. It plays discs in slot order and wraps back to the start.
 */
public class JukeboxWithRackBlock extends BaseEntityBlock {
    public static final BooleanProperty HAS_RECORD = BlockStateProperties.HAS_RECORD;
    public static final IntegerProperty RACK = IntegerProperty.create("rack", 0, 3);
    public static final Component MENU_TITLE = Component.translatable("container.better_jukebox.jukebox_with_rack");

    public JukeboxWithRackBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(HAS_RECORD, false)
                .setValue(RACK, 0));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof JukeboxWithRackBlockEntity jukebox)) {
            return InteractionResult.PASS;
        }

        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                openMenu(player, jukebox);
            }
            return InteractionResult.SUCCESS;
        }

        if (!JukeboxUtil.isPlayableDisc(held)) {
            if (!level.isClientSide()) {
                openMenu(player, jukebox);
            }
            return InteractionResult.SUCCESS;
        }

        if (jukebox.getFirstEmptySlot() < 0) {
            if (!level.isClientSide()) {
                openMenu(player, jukebox);
            }
            return InteractionResult.SUCCESS;
        }

        if (!level.isClientSide()) {
            ItemStack inserted = held.consumeAndReturn(1, player);
            jukebox.insertDisc(inserted);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, state));
            player.awardStat(net.minecraft.stats.Stats.PLAY_RECORD);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof JukeboxWithRackBlockEntity jukebox)) {
            return InteractionResult.PASS;
        }

        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                jukebox.skipToNext();
            }
            return InteractionResult.SUCCESS;
        }

        if (!level.isClientSide()) {
            openMenu(player, jukebox);
        }
        return InteractionResult.SUCCESS;
    }

    private static void openMenu(Player player, JukeboxWithRackBlockEntity jukebox) {
        player.openMenu(new RackJukeboxMenu.Provider(jukebox.getBlockPos()));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        net.minecraft.world.Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new JukeboxWithRackBlockEntity(pos, state);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int ownSignal(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof JukeboxWithRackBlockEntity jukebox
                && jukebox.getSongPlayer().isPlaying() ? 15 : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof JukeboxWithRackBlockEntity jukebox
                ? jukebox.getComparatorOutput() : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HAS_RECORD, RACK);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.JUKEBOX_WITH_RACK, JukeboxWithRackBlockEntity::tick);
    }
}
