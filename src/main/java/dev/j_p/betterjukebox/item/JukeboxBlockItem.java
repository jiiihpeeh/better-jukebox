package dev.j_p.betterjukebox.item;

import dev.j_p.betterjukebox.block.SingleJukeboxBlock;
import dev.j_p.betterjukebox.block.JukeboxWithRackBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

public class JukeboxBlockItem extends BlockItem {
    public JukeboxBlockItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> consumer, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, consumer, flag);

        Block block = this.getBlock();
        if (block instanceof SingleJukeboxBlock single && single.isLooping()) {
            consumer.accept(Component.translatable("tooltip.better_jukebox.looping").withStyle(ChatFormatting.GRAY));
            consumer.accept(Component.translatable("tooltip.better_jukebox.redstone_stop").withStyle(ChatFormatting.DARK_GRAY));
        } else if (block instanceof JukeboxWithRackBlock) {
            consumer.accept(Component.translatable("tooltip.better_jukebox.rack").withStyle(ChatFormatting.GRAY));
            consumer.accept(Component.translatable("tooltip.better_jukebox.rack_open").withStyle(ChatFormatting.DARK_GRAY));
            consumer.accept(Component.translatable("tooltip.better_jukebox.rack_move").withStyle(ChatFormatting.DARK_GRAY));
            consumer.accept(Component.translatable("tooltip.better_jukebox.redstone_stop").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
