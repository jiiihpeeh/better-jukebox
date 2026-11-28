package dev.j_p.betterjukebox.registry;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class ModCreativeTab {
    private ModCreativeTab() {
    }

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> {
            Item anchor = Items.JUKEBOX;
            for (Item item : ModItems.PLAIN.values()) {
                entries.insertAfter(anchor, item);
                anchor = item;
            }
            for (Item item : ModItems.LOOPING.values()) {
                entries.insertAfter(anchor, item);
                anchor = item;
            }
            for (Item item : ModItems.WITH_RACK.values()) {
                entries.insertAfter(anchor, item);
                anchor = item;
            }
        });
    }
}
