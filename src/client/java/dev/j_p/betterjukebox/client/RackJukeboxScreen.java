package dev.j_p.betterjukebox.client;

import dev.j_p.betterjukebox.menu.RackJukeboxMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public final class RackJukeboxScreen extends AbstractContainerScreen<RackJukeboxMenu> {
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int ROWS = 6;

    public RackJukeboxScreen(RackJukeboxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 114 + ROWS * 18);
        this.inventoryLabelY = this.imageHeight - 94;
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
}
