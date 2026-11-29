package dev.j_p.betterjukebox;

import dev.j_p.betterjukebox.command.JukeboxCommand;
import dev.j_p.betterjukebox.registry.ModBlockEntities;
import dev.j_p.betterjukebox.registry.ModBlocks;
import dev.j_p.betterjukebox.registry.ModCreativeTab;
import dev.j_p.betterjukebox.registry.ModItems;
import dev.j_p.betterjukebox.registry.ModMenus;
import dev.j_p.betterjukebox.util.DiscLengthDatabase;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BetterJukebox implements ModInitializer {
    public static final String MOD_ID = "better_jukebox";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModBlocks.register();
        ModBlockEntities.register();
        ModItems.register();
        ModMenus.register();
        ModCreativeTab.register();
        DiscLengthDatabase.register();
        JukeboxCommand.register();
        LOGGER.info("Better Jukeboxes loaded with {} jukebox variants.", ModBlocks.ALL.size());
    }
}
