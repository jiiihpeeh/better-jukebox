package dev.j_p.betterjukebox.util;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * Every vanilla wood type in 26.3, including the poplar wood added by Wilderness Bound.
 */
public enum WoodVariant {
    OAK("oak", Blocks.OAK_PLANKS, MapColor.WOOD, SoundType.WOOD),
    SPRUCE("spruce", Blocks.SPRUCE_PLANKS, MapColor.PODZOL, SoundType.WOOD),
    BIRCH("birch", Blocks.BIRCH_PLANKS, MapColor.SAND, SoundType.WOOD),
    JUNGLE("jungle", Blocks.JUNGLE_PLANKS, MapColor.DIRT, SoundType.WOOD),
    ACACIA("acacia", Blocks.ACACIA_PLANKS, MapColor.COLOR_ORANGE, SoundType.WOOD),
    DARK_OAK("dark_oak", Blocks.DARK_OAK_PLANKS, MapColor.COLOR_BROWN, SoundType.WOOD),
    MANGROVE("mangrove", Blocks.MANGROVE_PLANKS, MapColor.COLOR_RED, SoundType.WOOD),
    CHERRY("cherry", Blocks.CHERRY_PLANKS, MapColor.TERRACOTTA_WHITE, SoundType.CHERRY_WOOD),
    PALE_OAK("pale_oak", Blocks.PALE_OAK_PLANKS, MapColor.QUARTZ, SoundType.WOOD),
    POPLAR("poplar", Blocks.POPLAR_PLANKS, MapColor.COLOR_LIGHT_GRAY, SoundType.WOOD),
    BAMBOO("bamboo", Blocks.BAMBOO_PLANKS, MapColor.COLOR_YELLOW, SoundType.BAMBOO_WOOD),
    CRIMSON("crimson", Blocks.CRIMSON_PLANKS, MapColor.CRIMSON_STEM, SoundType.NETHER_WOOD),
    WARPED("warped", Blocks.WARPED_PLANKS, MapColor.WARPED_STEM, SoundType.NETHER_WOOD);

    private final String id;
    private final Block planks;
    private final MapColor mapColor;
    private final SoundType soundType;

    WoodVariant(String id, Block planks, MapColor mapColor, SoundType soundType) {
        this.id = id;
        this.planks = planks;
        this.mapColor = mapColor;
        this.soundType = soundType;
    }

    public String id() {
        return this.id;
    }

    public Block planks() {
        return this.planks;
    }

    public MapColor mapColor() {
        return this.mapColor;
    }

    public SoundType soundType() {
        return this.soundType;
    }

    public String jukeboxId() {
        return this.id + "_jukebox";
    }

    public String loopingJukeboxId() {
        return this.id + "_looping_jukebox";
    }

    public String jukeboxWithRackId() {
        return this.id + "_jukebox_with_rack";
    }
}
