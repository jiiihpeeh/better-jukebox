package dev.j_p.betterjukebox.registry;

import dev.j_p.betterjukebox.BetterJukebox;
import dev.j_p.betterjukebox.item.JukeboxBlockItem;
import dev.j_p.betterjukebox.util.WoodVariant;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ModItems {
    public static final Map<WoodVariant, BlockItem> PLAIN = new EnumMap<>(WoodVariant.class);
    public static final Map<WoodVariant, BlockItem> LOOPING = new EnumMap<>(WoodVariant.class);
    public static final Map<WoodVariant, BlockItem> WITH_RACK = new EnumMap<>(WoodVariant.class);
    public static final List<BlockItem> ALL = new ArrayList<>();

    private ModItems() {
    }

    public static void register() {
        for (WoodVariant wood : WoodVariant.values()) {
            BlockItem plain = register(ModBlocks.PLAIN.get(wood));
            PLAIN.put(wood, plain);

            BlockItem looping = register(ModBlocks.LOOPING.get(wood));
            LOOPING.put(wood, looping);

            BlockItem withRack = register(ModBlocks.WITH_RACK.get(wood));
            WITH_RACK.put(wood, withRack);
        }
    }

    private static BlockItem register(Block block) {
        Item.Properties properties = new Item.Properties()
                .setId(ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block)))
                .useBlockDescriptionPrefix();
        BlockItem item = new JukeboxBlockItem(block, properties);
        Registry.register(BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK.getKey(block), item);
        ALL.add(item);
        return item;
    }
}
