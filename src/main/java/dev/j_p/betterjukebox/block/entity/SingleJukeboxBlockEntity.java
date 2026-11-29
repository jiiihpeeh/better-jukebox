package dev.j_p.betterjukebox.block.entity;

import dev.j_p.betterjukebox.block.SingleJukeboxBlock;
import dev.j_p.betterjukebox.registry.ModBlockEntities;
import dev.j_p.betterjukebox.util.DiscLengthDatabase;
import dev.j_p.betterjukebox.util.JukeboxAudience;
import dev.j_p.betterjukebox.util.JukeboxUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.JukeboxSongPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * One-disc jukebox. The looping flag comes from the block, so plain and looping variants share this entity.
 */
public class SingleJukeboxBlockEntity extends BlockEntity implements Container {
    public static final String SONG_ITEM_TAG_ID = "RecordItem";
    public static final String TICKS_SINCE_SONG_STARTED_TAG_ID = "ticks_since_song_started";

    private ItemStack item = ItemStack.EMPTY;
    private final JukeboxSongPlayer songPlayer;
    private final JukeboxAudience audience = new JukeboxAudience();
    private final boolean looping;
    private long songStartedAtMillis;
    private boolean redstonePaused;
    private boolean lastButtonPressed;
    private boolean removed;

    public SingleJukeboxBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SINGLE_JUKEBOX, pos, state);
        this.looping = state.getBlock() instanceof SingleJukeboxBlock block && block.isLooping();
        this.songPlayer = new JukeboxSongPlayer(this::onSongChanged, pos);
    }

    public JukeboxSongPlayer getSongPlayer() {
        return this.songPlayer;
    }

    private void playSong(Level level, Holder<JukeboxSong> holder) {
        this.songPlayer.play(level, holder);
        this.songStartedAtMillis = System.currentTimeMillis();
    }

    public void onSongChanged() {
        if (this.level != null && !this.removed) {
            if (!this.level.isClientSide()) {
                this.level.updateNeighborsAt(this.getBlockPos(), this.getBlockState().getBlock());
            }
            this.setChanged();
        }
    }

    public void setTheItem(ItemStack stack) {
        if (!stack.isEmpty() && !JukeboxUtil.isPlayableDisc(stack)) {
            return;
        }
        this.item = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        this.updateHasRecord(!this.item.isEmpty());

        if (this.level != null) {
            if (this.looping && JukeboxUtil.isPausedByRedstone(this.level, this.getBlockPos())) {
                if (this.songPlayer.isPlaying()) {
                    this.songPlayer.stop(this.level, this.getBlockState());
                    this.songStartedAtMillis = 0L;
                }
                this.audience.clear();
                this.redstonePaused = true;
            } else {
                JukeboxUtil.song(this.item).ifPresentOrElse(
                        holder -> {
                            this.playSong(this.level, holder);
                            this.audience.mark(this.level, this.getBlockPos());
                        },
                        () -> {
                            this.songPlayer.stop(this.level, this.getBlockState());
                            this.songStartedAtMillis = 0L;
                            this.audience.clear();
                        }
                );
            }
        }
        this.setChanged();
    }

    public ItemStack getTheItem() {
        return this.item;
    }

    public void popOutTheItem() {
        if (this.level == null || this.level.isClientSide() || this.item.isEmpty()) {
            return;
        }

        ItemStack popped = this.item;
        this.item = ItemStack.EMPTY;
        this.redstonePaused = false;
        this.audience.clear();
        this.updateHasRecord(false);
        this.songPlayer.stop(this.level, this.getBlockState());
        this.songStartedAtMillis = 0L;
        JukeboxUtil.popOut(this.level, this.getBlockPos(), popped);
        this.setChanged();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SingleJukeboxBlockEntity jukebox) {
        jukebox.tick(level, state);
    }

    private void tick(Level level, BlockState state) {
        if (level.isClientSide()) {
            return;
        }

        if (this.looping) {
            boolean buttonPressed = JukeboxUtil.hasPressedButton(level, this.getBlockPos());
            if (buttonPressed && !this.lastButtonPressed) {
                JukeboxUtil.song(this.item).ifPresent(holder -> {
                    this.redstonePaused = false;
                    this.playSong(level, holder);
                    this.audience.mark(level, this.getBlockPos());
                });
            }
            this.lastButtonPressed = buttonPressed;

            if (JukeboxUtil.isPausedByRedstone(level, this.getBlockPos())) {
                if (this.songPlayer.isPlaying()) {
                    this.songPlayer.stop(level, state);
                    this.songStartedAtMillis = 0L;
                }
                this.audience.clear();
                this.redstonePaused = true;
                return;
            }
        }

        if (this.redstonePaused) {
            this.redstonePaused = false;
            if (!this.item.isEmpty()) {
                JukeboxUtil.song(this.item).ifPresent(holder -> {
                    this.playSong(level, holder);
                    this.audience.mark(level, this.getBlockPos());
                });
            }
            return;
        }

        if (this.item.isEmpty()) {
            this.audience.clear();
            if (this.songPlayer.isPlaying()) {
                this.songPlayer.stop(level, state);
                this.songStartedAtMillis = 0L;
            }
            return;
        }

        if (this.songPlayer.isPlaying()) {
            this.audience.sync(level, this.getBlockPos(), this.songPlayer);
            int effectiveTicks = DiscLengthDatabase.lengthTicks(this.item);
            long effectiveMillis = effectiveTicks * 50L;
            long elapsedMillis = this.songStartedAtMillis > 0L
                    ? System.currentTimeMillis() - this.songStartedAtMillis
                    : this.songPlayer.getTicksSinceSongStarted() * 50L;
            if (this.looping && effectiveMillis > 0L && elapsedMillis >= effectiveMillis) {
                // Restart at the declared song length instead of waiting for vanilla's 20-tick end padding.
                JukeboxUtil.song(this.item).ifPresent(holder -> {
                    this.playSong(level, holder);
                    this.audience.mark(level, this.getBlockPos());
                });
            } else {
                this.songPlayer.tick(level, state);
            }
        } else if (this.looping) {
            JukeboxUtil.song(this.item).ifPresent(holder -> {
                this.playSong(level, holder);
                this.audience.mark(level, this.getBlockPos());
            });
        }
    }

    public int getComparatorOutput() {
        return JukeboxUtil.comparatorOutput(this.item);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.item = input.read(SONG_ITEM_TAG_ID, ItemStack.CODEC).orElse(ItemStack.EMPTY);
        if (!this.item.isEmpty() && !JukeboxUtil.isPlayableDisc(this.item)) {
            this.item = ItemStack.EMPTY;
        }
        input.getLong(TICKS_SINCE_SONG_STARTED_TAG_ID).ifPresent(ticks ->
                JukeboxUtil.song(this.item).ifPresent(holder -> {
                    this.songPlayer.setSongWithoutPlaying(holder, ticks);
                    this.songStartedAtMillis = System.currentTimeMillis() - ticks * 50L;
                }));
        this.updateHasRecord(!this.item.isEmpty());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.item.isEmpty()) {
            output.store(SONG_ITEM_TAG_ID, ItemStack.CODEC, this.item);
        }
        if (this.songPlayer.getSong() != null) {
            output.putLong(TICKS_SINCE_SONG_STARTED_TAG_ID, this.songPlayer.getTicksSinceSongStarted());
        }
    }

    @Override
    public void setRemoved() {
        this.removed = true;
        this.audience.clear();
        if (this.level != null) {
            this.songPlayer.stop(this.level, this.getBlockState());
            this.songStartedAtMillis = 0L;
        }
        super.setRemoved();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null && !this.level.isClientSide()) {
            this.removed = true;
            this.audience.clear();
            this.songPlayer.stop(this.level, state);
            this.songStartedAtMillis = 0L;
            super.preRemoveSideEffects(pos, state);
            this.item = ItemStack.EMPTY;
        }
    }

    private void updateHasRecord(boolean hasRecord) {
        if (this.level == null) {
            return;
        }
        BlockState state = this.getBlockState();
        if (state.hasProperty(SingleJukeboxBlock.HAS_RECORD) && state.getValue(SingleJukeboxBlock.HAS_RECORD) != hasRecord) {
            this.level.setBlock(this.getBlockPos(), state.setValue(SingleJukeboxBlock.HAS_RECORD, hasRecord), 2);
        }
    }

    // Container implementation

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return this.item.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == 0 ? this.item : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot != 0 || this.item.isEmpty()) {
            return ItemStack.EMPTY;
        }

        ItemStack removed = this.item.split(amount);
        if (this.item.isEmpty()) {
            this.item = ItemStack.EMPTY;
            this.redstonePaused = false;
            this.audience.clear();
            if (this.level != null) {
                this.songPlayer.stop(this.level, this.getBlockState());
                this.songStartedAtMillis = 0L;
            }
            this.updateHasRecord(false);
        }
        this.setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return this.removeItem(slot, this.getMaxStackSize());
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == 0) {
            this.setTheItem(stack);
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == 0 && this.item.isEmpty() && JukeboxUtil.isPlayableDisc(stack);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
        super.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        if (!this.item.isEmpty()) {
            this.item = ItemStack.EMPTY;
            this.redstonePaused = false;
            this.audience.clear();
            if (this.level != null) {
                this.songPlayer.stop(this.level, this.getBlockState());
                this.songStartedAtMillis = 0L;
            }
            this.updateHasRecord(false);
            this.setChanged();
        }
    }
}
