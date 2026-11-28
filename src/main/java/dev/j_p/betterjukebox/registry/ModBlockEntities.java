package dev.j_p.betterjukebox.registry;

import dev.j_p.betterjukebox.BetterJukebox;
import dev.j_p.betterjukebox.block.entity.SingleJukeboxBlockEntity;
import dev.j_p.betterjukebox.block.entity.JukeboxWithRackBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.HashSet;
import java.util.Set;

public final class ModBlockEntities {
    public static BlockEntityType<SingleJukeboxBlockEntity> SINGLE_JUKEBOX;
    public static BlockEntityType<JukeboxWithRackBlockEntity> JUKEBOX_WITH_RACK;

    private ModBlockEntities() {
    }

    public static void register() {
        Set<Block> singleBlocks = new HashSet<>();
        singleBlocks.addAll(ModBlocks.plainBlocks());
        singleBlocks.addAll(ModBlocks.loopingBlocks());

        SINGLE_JUKEBOX = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                BetterJukebox.id("single_jukebox"),
                new BlockEntityType<>(SingleJukeboxBlockEntity::new, Set.copyOf(singleBlocks))
        );

        JUKEBOX_WITH_RACK = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                BetterJukebox.id("jukebox_with_rack"),
                new BlockEntityType<>(JukeboxWithRackBlockEntity::new, Set.copyOf(ModBlocks.withRackBlocks()))
        );
    }
}
