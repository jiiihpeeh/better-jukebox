package dev.j_p.betterjukebox.block.entity;

import dev.j_p.betterjukebox.BetterJukebox;
import dev.j_p.betterjukebox.block.JukeboxWithRackBlock;
import dev.j_p.betterjukebox.registry.ModBlockEntities;
import dev.j_p.betterjukebox.util.DiscLengthDatabase;
import dev.j_p.betterjukebox.util.JukeboxAudience;
import dev.j_p.betterjukebox.util.JukeboxUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.JukeboxSongPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.stream.IntStream;

/**
 * A 54-slot jukebox. The active disc stays in its slot; the next non-empty slot is played when a song finishes.
 */
public class JukeboxWithRackBlockEntity extends BlockEntity implements WorldlyContainer {
    public static final int SLOT_COUNT = 54;
    public static final String ACTIVE_SLOT_TAG_ID = "ActiveSlot";
    public static final String TICKS_SINCE_SONG_STARTED_TAG_ID = "ticks_since_song_started";

    private static final int[] SLOTS = IntStream.range(0, SLOT_COUNT).toArray();

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final JukeboxSongPlayer songPlayer;
    private final JukeboxAudience audience = new JukeboxAudience();
    private int activeSlot = -1;
    private long songStartedAtMillis;
    private boolean redstonePaused;
    private boolean lastButtonPressed;
    private boolean removed;

    public JukeboxWithRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.JUKEBOX_WITH_RACK, pos, state);
        this.songPlayer = new JukeboxSongPlayer(this::onSongChanged, pos);
    }

    public JukeboxSongPlayer getSongPlayer() {
        return this.songPlayer;
    }

    public void onSongChanged() {
        if (this.level != null && !this.removed) {
            if (!this.level.isClientSide()) {
                this.level.updateNeighborsAt(this.getBlockPos(), this.getBlockState().getBlock());
            }
            this.setChanged();
        }
    }

    public int getActiveSlot() {
        return this.activeSlot;
    }

    public int getComparatorOutput() {
        return this.activeSlot >= 0 ? JukeboxUtil.comparatorOutput(this.items.get(this.activeSlot)) : 0;
    }

    /**
     * Progress through the current song in permille, based on wall-clock time so a
     * lagging server does not fall behind the audio.
     */
    public int getSongProgressPermille() {
        int length = DiscLengthDatabase.lengthTicks(this.activeDisc());
        if (length <= 0) {
            return 0;
        }

        long elapsed = this.songElapsedMillis();
        return (int) Math.min(1000L, elapsed * 1000L / (length * 50L));
    }

    public int getSongElapsedSeconds() {
        return (int) (this.songElapsedMillis() / 1000L);
    }

    private long songElapsedMillis() {
        if (!this.songPlayer.isPlaying()) {
            return 0L;
        }
        if (this.songStartedAtMillis > 0L) {
            return Math.max(0L, System.currentTimeMillis() - this.songStartedAtMillis);
        }
        return this.songPlayer.getTicksSinceSongStarted() * 50L;
    }

    public int getSongLengthSeconds() {
        return DiscLengthDatabase.lengthTicks(this.activeDisc()) / 20;
    }

    private ItemStack activeDisc() {
        return this.activeSlot >= 0 && this.activeSlot < SLOT_COUNT
                ? this.items.get(this.activeSlot)
                : ItemStack.EMPTY;
    }

    public int getFirstEmptySlot() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (this.items.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Move the currently playing disc to an empty slot, changing its place in the
     * playlist without restarting the song.
     */
    public boolean moveActiveDisc(int targetSlot) {
        if (this.activeSlot < 0 || this.activeSlot >= SLOT_COUNT
                || targetSlot < 0 || targetSlot >= SLOT_COUNT
                || targetSlot == this.activeSlot
                || !this.items.get(targetSlot).isEmpty()) {
            return false;
        }

        ItemStack active = this.items.get(this.activeSlot);
        if (!JukeboxUtil.isPlayableDisc(active)) {
            return false;
        }

        this.items.set(targetSlot, active);
        this.items.set(this.activeSlot, ItemStack.EMPTY);
        this.activeSlot = targetSlot;
        this.updateBlockState();
        this.setChanged();
        return true;
    }

    public int getDiscCount() {
        int count = 0;
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public void insertDisc(ItemStack stack) {
        int slot = this.getFirstEmptySlot();
        if (slot < 0 || !JukeboxUtil.isPlayableDisc(stack)) {
            return;
        }

        this.items.set(slot, stack.copyWithCount(1));
        if (this.activeSlot < 0 && this.level != null) {
            this.playSlot(slot);
        }
        this.updateBlockState();
        this.setChanged();
    }

    public void skipToNext() {
        if (this.activeSlot < 0) {
            this.startFirst();
            return;
        }

        int next = this.findNextNonEmpty(this.activeSlot);
        if (next >= 0) {
            this.playSlot(next);
        } else if (!this.items.get(this.activeSlot).isEmpty()) {
            this.playSlot(this.activeSlot);
        } else {
            this.stopPlayback();
        }
    }

    private void startFirst() {
        int slot = this.findNextNonEmpty(-1);
        if (slot >= 0) {
            this.playSlot(slot);
        } else if (this.activeSlot >= 0 || this.songPlayer.isPlaying()) {
            this.stopPlayback();
        }
    }

    private void advanceAfterFinish() {
        if (this.activeSlot < 0) {
            this.startFirst();
            return;
        }

        int next = this.findNextNonEmpty(this.activeSlot);
        JukeboxSong finished = this.songPlayer.getSong();
        BetterJukebox.LOGGER.info(
                "Rack at {} ended song (played {} ticks, effective {} ticks, declared {} ticks), active slot {}, next slot {}",
                this.getBlockPos(),
                this.songPlayer.getTicksSinceSongStarted(),
                DiscLengthDatabase.lengthTicks(this.items.get(this.activeSlot)),
                finished == null ? -1 : finished.lengthInTicks(),
                this.activeSlot,
                next);
        if (next >= 0) {
            this.playSlot(next);
        } else if (!this.items.get(this.activeSlot).isEmpty()) {
            // Only one disc, or we are at the end of the playlist: loop it.
            this.playSlot(this.activeSlot);
        } else {
            this.stopPlayback();
        }
    }

    private int findNextNonEmpty(int afterSlot) {
        for (int offset = 1; offset <= SLOT_COUNT; offset++) {
            int slot = Math.floorMod(afterSlot + offset, SLOT_COUNT);
            if (JukeboxUtil.isPlayableDisc(this.items.get(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private void playSlot(int slot) {
        if (this.level == null || slot < 0 || slot >= SLOT_COUNT) {
            return;
        }

        if (JukeboxUtil.isPausedByRedstone(this.level, this.getBlockPos())) {
            if (this.songPlayer.isPlaying()) {
                this.songPlayer.stop(this.level, this.getBlockState());
            }
            this.audience.clear();
            this.activeSlot = slot;
            this.redstonePaused = true;
            this.songStartedAtMillis = 0L;
            this.updateBlockState();
            return;
        }

        JukeboxUtil.song(this.items.get(slot)).ifPresentOrElse(holder -> {
            this.activeSlot = slot;
            this.songPlayer.play(this.level, holder);
            this.songStartedAtMillis = System.currentTimeMillis();
            this.audience.mark(this.level, this.getBlockPos());
            this.updateBlockState();
        }, this::stopPlayback);
    }

    private void stopPlayback() {
        boolean wasActive = this.activeSlot >= 0 || this.songPlayer.isPlaying();
        this.activeSlot = -1;
        this.redstonePaused = false;
        this.songStartedAtMillis = 0L;
        this.audience.clear();
        if (this.level != null) {
            this.songPlayer.stop(this.level, this.getBlockState());
        }
        if (wasActive) {
            this.updateBlockState();
            this.setChanged();
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, JukeboxWithRackBlockEntity jukebox) {
        jukebox.tick(level, state);
    }

    private void tick(Level level, BlockState state) {
        if (level.isClientSide()) {
            return;
        }

        boolean buttonPressed = JukeboxUtil.hasPressedButton(level, this.getBlockPos());
        if (buttonPressed && !this.lastButtonPressed) {
            this.skipToNext();
        }
        this.lastButtonPressed = buttonPressed;

        if (JukeboxUtil.isPausedByRedstone(level, this.getBlockPos())) {
            if (this.songPlayer.isPlaying()) {
                this.songPlayer.stop(level, state);
            }
            this.audience.clear();
            this.redstonePaused = true;
            return;
        }

        if (this.redstonePaused) {
            this.redstonePaused = false;
            if (this.activeSlot >= 0 && this.activeSlot < SLOT_COUNT
                    && JukeboxUtil.isPlayableDisc(this.items.get(this.activeSlot))) {
                this.playSlot(this.activeSlot);
            } else if (!this.isEmpty()) {
                this.startFirst();
            }
            return;
        }

        if (this.songPlayer.isPlaying()) {
            if (this.activeSlot < 0 || this.activeSlot >= SLOT_COUNT || this.items.get(this.activeSlot).isEmpty()) {
                this.stopPlayback();
                this.startFirst();
                return;
            }

            this.audience.sync(level, this.getBlockPos(), this.songPlayer);
            int effectiveTicks = DiscLengthDatabase.lengthTicks(this.items.get(this.activeSlot));
            long effectiveMillis = effectiveTicks * 50L;
            long elapsedMillis = this.songStartedAtMillis > 0L
                    ? System.currentTimeMillis() - this.songStartedAtMillis
                    : this.songPlayer.getTicksSinceSongStarted() * 50L;
            if (effectiveMillis > 0L && elapsedMillis >= effectiveMillis) {
                this.advanceAfterFinish();
            } else {
                this.songPlayer.tick(level, state);
            }
        } else if (!this.isEmpty()) {
            this.startFirst();
        }
    }

    private void onSlotChanged(int slot, ItemStack oldStack) {
        ItemStack newStack = this.items.get(slot);
        if (slot != this.activeSlot) {
            if (this.activeSlot < 0 && !newStack.isEmpty()) {
                this.playSlot(slot);
            }
            return;
        }

        if (!ItemStack.matches(oldStack, newStack)) {
            this.stopPlayback();
            if (!newStack.isEmpty()) {
                this.playSlot(slot);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ContainerHelper.loadAllItems(input, this.items);
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (!this.items.get(i).isEmpty() && !JukeboxUtil.isPlayableDisc(this.items.get(i))) {
                this.items.set(i, ItemStack.EMPTY);
            }
        }
        this.activeSlot = input.getInt(ACTIVE_SLOT_TAG_ID).orElse(-1);
        if (this.activeSlot < 0 || this.activeSlot >= SLOT_COUNT) {
            this.activeSlot = -1;
        }

        if (this.activeSlot >= 0) {
            int active = this.activeSlot;
            input.getLong(TICKS_SINCE_SONG_STARTED_TAG_ID).ifPresent(ticks ->
                    JukeboxUtil.song(this.items.get(active)).ifPresent(holder -> {
                        this.songPlayer.setSongWithoutPlaying(holder, ticks);
                        this.songStartedAtMillis = System.currentTimeMillis() - ticks * 50L;
                    }));
        }
        this.updateBlockState();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
        output.putInt(ACTIVE_SLOT_TAG_ID, this.activeSlot);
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
        }
        super.setRemoved();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null && !this.level.isClientSide()) {
            this.removed = true;
            this.audience.clear();
            this.songPlayer.stop(this.level, state);
            super.preRemoveSideEffects(pos, state);
            for (int i = 0; i < SLOT_COUNT; i++) {
                this.items.set(i, ItemStack.EMPTY);
            }
            this.activeSlot = -1;
        }
    }

    private void updateBlockState() {
        if (this.level == null) {
            return;
        }

        boolean hasRecord = this.activeSlot >= 0
                && this.activeSlot < SLOT_COUNT
                && !this.items.get(this.activeSlot).isEmpty();
        int rackCount = Math.min(this.getDiscCount(), 3);

        BlockState state = this.getBlockState();
        BlockState updated = state;
        if (updated.hasProperty(JukeboxWithRackBlock.HAS_RECORD)
                && updated.getValue(JukeboxWithRackBlock.HAS_RECORD) != hasRecord) {
            updated = updated.setValue(JukeboxWithRackBlock.HAS_RECORD, hasRecord);
        }
        if (updated.hasProperty(JukeboxWithRackBlock.RACK)
                && updated.getValue(JukeboxWithRackBlock.RACK) != rackCount) {
            updated = updated.setValue(JukeboxWithRackBlock.RACK, rackCount);
        }
        if (updated != state) {
            this.level.setBlock(this.getBlockPos(), updated, 2);
        }
    }

    // Container implementation

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < SLOT_COUNT ? this.items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot < 0 || slot >= SLOT_COUNT || amount <= 0) {
            return ItemStack.EMPTY;
        }

        ItemStack removed = ContainerHelper.removeItem(this.items, slot, amount);
        if (!removed.isEmpty()) {
            if (slot == this.activeSlot) {
                this.stopPlayback();
                this.activeSlot = slot;
                this.advanceAfterFinish();
            }
            this.updateBlockState();
            this.setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return this.removeItem(slot, this.getMaxStackSize());
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOT_COUNT) {
            return;
        }

        ItemStack oldStack = this.items.get(slot);
        ItemStack newStack = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        if (!newStack.isEmpty() && !JukeboxUtil.isPlayableDisc(newStack)) {
            return;
        }
        if (ItemStack.matches(oldStack, newStack)) {
            return;
        }

        this.items.set(slot, newStack);
        this.onSlotChanged(slot, oldStack);
        this.updateBlockState();
        this.setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot >= 0 && slot < SLOT_COUNT && this.items.get(slot).isEmpty() && JukeboxUtil.isPlayableDisc(stack);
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
        for (int i = 0; i < SLOT_COUNT; i++) {
            this.items.set(i, ItemStack.EMPTY);
        }
        this.stopPlayback();
        this.updateBlockState();
        this.setChanged();
        this.redstonePaused = false;
    }

    // WorldlyContainer implementation

    @Override
    public int[] getSlotsForFace(Direction direction) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction direction) {
        return this.canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return slot != this.activeSlot || (!this.songPlayer.isPlaying() && !this.redstonePaused);
    }
}
