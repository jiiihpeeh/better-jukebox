package dev.j_p.betterjukebox.client;

import dev.j_p.betterjukebox.block.entity.JukeboxWithRackBlockEntity;
import dev.j_p.betterjukebox.menu.RackJukeboxMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class RackJukeboxScreen extends AbstractContainerScreen<RackJukeboxMenu> {
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int ROWS = 6;

    public RackJukeboxScreen(RackJukeboxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 114 + ROWS * 18);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (doubleClick && event.button() == 0 && this.hoveredSlot != null) {
            Slot slot = this.hoveredSlot;
            if (slot.index >= 0 && slot.index < JukeboxWithRackBlockEntity.SLOT_COUNT
                    && slot.getItem().isEmpty()
                    && this.menu.getCarried().isEmpty()) {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 100 + slot.index);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        int xo = (this.width - this.imageWidth) / 2;
        int yo = (this.height - this.imageHeight) / 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, xo, yo, 0.0F, 0.0F,
                this.imageWidth, ROWS * 18 + 17, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, xo, yo + ROWS * 18 + 17, 0.0F, 126.0F,
                this.imageWidth, 96, 256, 256);

        int progress = this.menu.getProgress();
        if (this.menu.isPlaying() || progress > 0) {
            int barX = xo + 7;
            int barY = yo + 14;
            int barWidth = this.imageWidth - 14;

            graphics.fill(barX, barY, barX + barWidth, barY + 3, 0x80000000);
            if (progress > 0) {
                int filled = Math.max(1, barWidth * progress / 1000);
                graphics.fill(barX, barY, barX + filled, barY + 3, 0xFFFFD700);
            }

            String time = formatTime(this.menu.getElapsedSeconds()) + " / " + formatTime(this.menu.getLengthSeconds());
            graphics.text(this.font, time, barX + barWidth - this.font.width(time), yo + 5, 0xFFE8D48A);
        }

        int active = this.menu.getActiveSlot();
        if (active < 0 || active >= ROWS * 9) {
            return;
        }

        int slotX = xo + 7 + (active % 9) * 18;
        int slotY = yo + 17 + (active / 9) * 18;
        int fill = this.menu.isPlaying() ? 0x66FFD700 : 0x6690A0A0;
        int border = this.menu.isPlaying() ? 0xFFFFD700 : 0xFFB0C0C0;

        graphics.fill(slotX, slotY, slotX + 18, slotY + 18, fill);
        graphics.fill(slotX, slotY, slotX + 18, slotY + 1, border);
        graphics.fill(slotX, slotY + 17, slotX + 18, slotY + 18, border);
        graphics.fill(slotX, slotY, slotX + 1, slotY + 18, border);
        graphics.fill(slotX + 17, slotY, slotX + 18, slotY + 18, border);
    }

    private static String formatTime(int seconds) {
        int clamped = Math.max(0, seconds);
        return String.format(java.util.Locale.ROOT, "%d:%02d", clamped / 60, clamped % 60);
    }
}
