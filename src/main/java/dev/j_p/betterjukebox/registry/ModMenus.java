package dev.j_p.betterjukebox.registry;

import dev.j_p.betterjukebox.BetterJukebox;
import dev.j_p.betterjukebox.menu.RackJukeboxMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.MenuType;

public final class ModMenus {
    public static MenuType<RackJukeboxMenu> RACK_JUKEBOX;

    private ModMenus() {
    }

    public static void register() {
        RACK_JUKEBOX = Registry.register(
                BuiltInRegistries.MENU,
                BetterJukebox.id("jukebox_with_rack"),
                new ExtendedMenuType<>(
                        (syncId, inventory, pos) -> {
                            if (!inventory.player.level().isClientSide()
                                    && inventory.player.level().getBlockEntity(pos) instanceof dev.j_p.betterjukebox.block.entity.JukeboxWithRackBlockEntity jukebox) {
                                return RackJukeboxMenu.server(syncId, inventory, jukebox);
                            }
                            return RackJukeboxMenu.client(syncId, inventory);
                        },
                        BlockPos.STREAM_CODEC
                )
        );
    }
}
