package com.tunisiandelight.client.screen;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.blockentity.KanounBlockEntity;
import com.tunisiandelight.menu.KanounMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class KanounScreen extends AbstractContainerScreen<KanounMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(TunisianDelight.MOD_ID, "textures/gui/container/kanoun.png");

    // Sprite locations in kanoun.png (right of the 176x166 panel)
    private static final int FLAME_U = 176, FLAME_V = 0, FLAME_SIZE = 14;
    private static final int BAR_U = 176, BAR_V = 14, BAR_W = 16, BAR_H = 3;
    // Where they go on the panel
    private static final int FLAME_X = 81, FLAME_Y = 41;
    private static final int BAR_Y = KanounMenu.GRILL_Y + 18;

    public KanounScreen(KanounMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight);

        if (menu.isLit()) {
            int h = menu.getBurnScaled(FLAME_SIZE - 1);
            graphics.blit(TEXTURE, x + FLAME_X, y + FLAME_Y + (FLAME_SIZE - 1) - h,
                    FLAME_U, FLAME_V + (FLAME_SIZE - 1) - h, FLAME_SIZE, h + 1);
        }

        for (int i = 0; i < KanounBlockEntity.GRILL_SLOTS; i++) {
            int w = menu.getCookScaled(i, BAR_W);
            if (w > 0) {
                graphics.blit(TEXTURE, x + KanounMenu.GRILL_X + i * 18, y + BAR_Y, BAR_U, BAR_V, w, BAR_H);
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
