package dev.j_p.betterjukebox.registry;

import dev.j_p.betterjukebox.BetterJukebox;
import dev.j_p.betterjukebox.block.SingleJukeboxBlock;
import dev.j_p.betterjukebox.block.JukeboxWithRackBlock;
import dev.j_p.betterjukebox.util.WoodVariant;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ModBlocks {
    public static final Map<WoodVariant, Block> PLAIN = new EnumMap<>(WoodVariant.class);
    public static final Map<WoodVariant, Block> LOOPING = new EnumMap<>(WoodVariant.class);
    public static final Map<WoodVariant, Block> WITH_RACK = new EnumMap<>(WoodVariant.class);
    public static final List<Block> ALL = new ArrayList<>();

    private ModBlocks() {
    }

    public static void register() {
        for (WoodVariant wood : WoodVariant.values()) {
            Block plain = new SingleJukeboxBlock(false, properties(wood, wood.jukeboxId()));
            register(wood.jukeboxId(), plain);
            PLAIN.put(wood, plain);

            Block looping = new SingleJukeboxBlock(true, properties(wood, wood.loopingJukeboxId()));
            register(wood.loopingJukeboxId(), looping);
            LOOPING.put(wood, looping);

            Block withRack = new JukeboxWithRackBlock(properties(wood, wood.jukeboxWithRackId()));
            register(wood.jukeboxWithRackId(), withRack);
            WITH_RACK.put(wood, withRack);
        }
    }

    private static void register(String path, Block block) {
        Registry.register(BuiltInRegistries.BLOCK, BetterJukebox.id(path), block);
        ALL.add(block);
    }

    private static BlockBehaviour.Properties properties(WoodVariant wood, String path) {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.JUKEBOX)
                .mapColor(wood.mapColor())
                .sound(wood.soundType())
                .setId(ResourceKey.create(Registries.BLOCK, BetterJukebox.id(path)));
    }

    public static List<Block> plainBlocks() {
        return List.copyOf(PLAIN.values());
    }

    public static List<Block> loopingBlocks() {
        return List.copyOf(LOOPING.values());
    }

    public static List<Block> withRackBlocks() {
        return List.copyOf(WITH_RACK.values());
    }
}
