package dev.j_p.betterjukebox.menu;

import dev.j_p.betterjukebox.block.entity.JukeboxWithRackBlockEntity;
import dev.j_p.betterjukebox.registry.ModMenus;
import dev.j_p.betterjukebox.util.JukeboxUtil;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * A six-row chest menu with six extra data slots for the active disc, playback state and song progress.
 */
public class RackJukeboxMenu extends ChestMenu {
    public static final int DATA_ACTIVE_SLOT = 0;
    public static final int DATA_PLAYING = 1;
    public static final int DATA_DISC_COUNT = 2;
    public static final int DATA_PROGRESS = 3;
    public static final int DATA_ELAPSED_SECONDS = 4;
    public static final int DATA_LENGTH_SECONDS = 5;
    public static final int DATA_COUNT = 6;

    private final ContainerData data;
    private final JukeboxWithRackBlockEntity jukebox;

    public RackJukeboxMenu(int syncId, Inventory inventory, ContainerData data) {
        this(syncId, inventory, new DiscOnlyContainer(), data);
    }

    private RackJukeboxMenu(int syncId, Inventory inventory, net.minecraft.world.Container container, ContainerData data) {
        super(ModMenus.RACK_JUKEBOX, syncId, inventory, container, 6);
        this.data = data;
        this.jukebox = container instanceof JukeboxWithRackBlockEntity rack ? rack : null;
        this.addDataSlots(data);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.jukebox != null && id >= 100 && id < 100 + JukeboxWithRackBlockEntity.SLOT_COUNT) {
            if (this.jukebox.moveActiveDisc(id - 100)) {
                this.broadcastChanges();
                return true;
            }
        }
        return false;
    }

    public static RackJukeboxMenu server(int syncId, Inventory inventory, JukeboxWithRackBlockEntity jukebox) {
        return new RackJukeboxMenu(syncId, inventory, jukebox, new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case DATA_ACTIVE_SLOT -> jukebox.getActiveSlot();
                    case DATA_PLAYING -> jukebox.getSongPlayer().isPlaying() ? 1 : 0;
                    case DATA_DISC_COUNT -> jukebox.getDiscCount();
                    case DATA_PROGRESS -> jukebox.getSongProgressPermille();
                    case DATA_ELAPSED_SECONDS -> jukebox.getSongElapsedSeconds();
                    case DATA_LENGTH_SECONDS -> jukebox.getSongLengthSeconds();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        });
    }

    public static RackJukeboxMenu client(int syncId, Inventory inventory) {
        SimpleContainerData data = new SimpleContainerData(DATA_COUNT);
        data.set(DATA_ACTIVE_SLOT, -1);
        return new RackJukeboxMenu(syncId, inventory, data);
    }

    public int getActiveSlot() {
        return this.data.get(DATA_ACTIVE_SLOT);
    }

    public boolean isPlaying() {
        return this.data.get(DATA_PLAYING) != 0;
    }

    public int getDiscCount() {
        return this.data.get(DATA_DISC_COUNT);
    }

    public int getProgress() {
        return this.data.get(DATA_PROGRESS);
    }

    public int getElapsedSeconds() {
        return this.data.get(DATA_ELAPSED_SECONDS);
    }

    public int getLengthSeconds() {
        return this.data.get(DATA_LENGTH_SECONDS);
    }

    public static final class Provider implements ExtendedMenuProvider<BlockPos> {
        private final BlockPos pos;

        public Provider(BlockPos pos) {
            this.pos = pos;
        }

        @Override
        public BlockPos getScreenOpeningData(ServerPlayer player) {
            return this.pos;
        }

        @Override
        public Component getDisplayName() {
            return dev.j_p.betterjukebox.block.JukeboxWithRackBlock.MENU_TITLE;
        }

        @Override
        public RackJukeboxMenu createMenu(int syncId, Inventory inventory, Player player) {
            if (!player.level().isClientSide()
                    && player.level().getBlockEntity(this.pos) instanceof JukeboxWithRackBlockEntity jukebox) {
                return RackJukeboxMenu.server(syncId, inventory, jukebox);
            }
            return RackJukeboxMenu.client(syncId, inventory);
        }
    }

    /**
     * Client-side backing container. The server sends the actual slot contents.
     */
    private static final class DiscOnlyContainer extends SimpleContainer {
        private DiscOnlyContainer() {
            super(JukeboxWithRackBlockEntity.SLOT_COUNT);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return this.getItem(slot).isEmpty() && JukeboxUtil.isPlayableDisc(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
