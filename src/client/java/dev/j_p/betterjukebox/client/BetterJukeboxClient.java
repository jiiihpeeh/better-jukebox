package dev.j_p.betterjukebox.client;

import dev.j_p.betterjukebox.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;

public final class BetterJukeboxClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuScreens.register(ModMenus.RACK_JUKEBOX, RackJukeboxScreen::new);
    }
}
