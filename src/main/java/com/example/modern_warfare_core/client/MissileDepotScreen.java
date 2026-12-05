package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.menu.MissileDepotMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class MissileDepotScreen extends AbstractContainerScreen<MissileDepotMenu> {
    public MissileDepotScreen(MissileDepotMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 148;
        this.titleLabelX = 8;
        this.titleLabelY = 7;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 54;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // Tactical metal panel
        g.fill(x - 1, y - 1, x + this.imageWidth + 1, y + this.imageHeight + 1, 0xFF0A1012);
        g.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF1A2529);
        g.renderOutline(x, y, this.imageWidth, this.imageHeight, 0xFF5A787F);
        g.fill(x + 1, y + 1, x + this.imageWidth - 1, y + 19, 0xFF23363C);

        // Subtitle bar
        Component hint = Component.translatable("screen.modern_warfare_core.missile_depot.hint");
        g.drawString(this.font, hint, x + this.imageWidth - 8 - this.font.width(hint), y + 7, 0xFF9AB4B8, false);

        // 9 depot slots
        for (int col = 0; col < 9; col++) {
            drawSlotBox(g, x + 7 + col * 18, y + 27, 0xFF4F8892);
        }

        // Player inventory 3x9
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(g, x + 7 + col * 18, y + 65 + row * 18, 0xFF42555A);
            }
        }

        // Player hotbar 1x9
        for (int col = 0; col < 9; col++) {
            drawSlotBox(g, x + 7 + col * 18, y + 123, 0xFF42555A);
        }
    }

    private void drawSlotBox(GuiGraphics g, int sx, int sy, int borderColor) {
        g.fill(sx, sy, sx + 18, sy + 18, 0xFF0D1417);
        g.renderOutline(sx, sy, 18, 18, borderColor);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF55EEFF, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFB0C4C8, false);
    }
}
