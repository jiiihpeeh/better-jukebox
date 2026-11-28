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
 * A six-row chest menu with three extra data slots for the active disc and playback state.
 */
public class RackJukeboxMenu extends ChestMenu {
    public static final int DATA_ACTIVE_SLOT = 0;
    public static final int DATA_PLAYING = 1;
    public static final int DATA_DISC_COUNT = 2;

    private final ContainerData data;

    public RackJukeboxMenu(int syncId, Inventory inventory, ContainerData data) {
        this(syncId, inventory, new DiscOnlyContainer(), data);
    }

    private RackJukeboxMenu(int syncId, Inventory inventory, net.minecraft.world.Container container, ContainerData data) {
        super(ModMenus.RACK_JUKEBOX, syncId, inventory, container, 6);
        this.data = data;
        this.addDataSlots(data);
    }

    public static RackJukeboxMenu server(int syncId, Inventory inventory, JukeboxWithRackBlockEntity jukebox) {
        return new RackJukeboxMenu(syncId, inventory, jukebox, new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case DATA_ACTIVE_SLOT -> jukebox.getActiveSlot();
                    case DATA_PLAYING -> jukebox.getSongPlayer().isPlaying() ? 1 : 0;
                    case DATA_DISC_COUNT -> jukebox.getDiscCount();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 3;
            }
        });
    }

    public static RackJukeboxMenu client(int syncId, Inventory inventory) {
        SimpleContainerData data = new SimpleContainerData(3);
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
