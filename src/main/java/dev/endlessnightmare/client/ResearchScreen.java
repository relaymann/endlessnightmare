package dev.endlessnightmare.client;

import dev.endlessnightmare.game.ResearchMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ResearchScreen extends AbstractContainerScreen<ResearchMenu> {
    public ResearchScreen(ResearchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 222;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int left = leftPos;
        int top = topPos;
        graphics.fill(left, top, left + imageWidth, top + imageHeight, 0xFF171B22);
        graphics.fill(left + 4, top + 4, left + imageWidth - 4, top + 24, 0xFF303B49);
        graphics.fill(left + 4, top + 27, left + imageWidth - 4, top + 94, 0xFF222B35);
        graphics.fill(left + 4, top + 98, left + imageWidth - 4, top + imageHeight - 4, 0xFF252D37);
        graphics.fill(left + 7, top + 7, left + imageWidth - 7, top + 8, 0xFF7F9BB7);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, "RESEARCH & DEVELOPMENT", 8, 10, 0xFFE8EDF4, false);
        graphics.drawString(font, "Select a category, then a technology", 8, 31, 0xFFB8C4D1, false);
        graphics.drawString(font, "TECHNOLOGIES · LOWEST TO HIGHEST RP", 8, 101, 0xFFB8C4D1, false);
        graphics.drawString(font, title, 8, imageHeight - 94, 0xFFE8EDF4, false);
    }
}
