package com.tunisiandelight.client.screen;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.blockentity.KeskesBlockEntity;
import com.tunisiandelight.menu.KeskesMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class KeskesScreen extends AbstractContainerScreen<KeskesMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(TunisianDelight.MOD_ID, "textures/gui/container/keskes.png");
    private static final ResourceLocation RECIPE_BOOK =
            new ResourceLocation("textures/gui/recipe_book.png");
    private static final ResourceLocation RECIPE_BUTTON =
            new ResourceLocation("textures/gui/recipe_button.png");

    // Sprites in keskes.png (right of the 176x166 panel)
    private static final int ARROW_U = 176, ARROW_V = 0, ARROW_W = 24, ARROW_H = 16;
    private static final int STEAM_U = 176, STEAM_V = 16, STEAM_SIZE = 14;
    private static final int CROSS_U = 176, CROSS_V = 32, CROSS_SIZE = 9;
    // Where they go on the panel
    private static final int ARROW_X = 120, ARROW_Y = 25;
    private static final int STEAM_X = 99, STEAM_Y = 45;
    // Lower pot gauge: water (blue) or tomato sauce (red), one notch per portion
    private static final int GAUGE_X = 50, GAUGE_Y = 54, GAUGE_W = 34, GAUGE_H = 16;

    private static final int WATER_COLOR = 0xFF3F76E4;
    private static final int WATER_SHINE = 0xFF6F9BF0;
    private static final int SAUCE_COLOR = 0xFFB8321E;
    private static final int SAUCE_SHINE = 0xFFD9573A;

    // Recipe book panel (vanilla recipe book background, 147x166, left of the Keskes panel)
    private static final int BOOK_W = 147;
    private static final int BOOK_GAP = 2;
    private static final int ROWS_PER_PAGE = 5;
    private static final int ROW_Y = 26, ROW_H = 22;
    private static final int RESULT_X = 9, BASKET_X = 32, BROTH_X = 50, PARTS_X = 68, CELL = 18;
    private static final int PAGE_Y = 137, PAGE_BACK_X = 38, PAGE_FORWARD_X = 93;

    /** Remembered between openings, like the vanilla recipe book. */
    private static boolean bookOpen = false;
    private static int page = 0;

    private Button lidButton;
    private List<KeskesRecipeBook.Entry> recipes = List.of();

    public KeskesScreen(KeskesMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        // Clear of the lower pot's frame (rows 12-73 of the panel)
        titleLabelY = 4;
        inventoryLabelY = 75;
    }

    @Override
    protected void init() {
        super.init();
        recipes = KeskesRecipeBook.build();
        page = Math.min(page, pageCount() - 1);
        if (bookOpen) {
            leftPos = Math.max(BOOK_W + BOOK_GAP, (width - imageWidth) / 2 + (BOOK_W + BOOK_GAP) / 2);
        }

        lidButton = addRenderableWidget(Button.builder(lidLabel(), button -> {
                    if (minecraft != null && minecraft.gameMode != null) {
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, KeskesMenu.BUTTON_LID);
                    }
                })
                .bounds(leftPos + 120, topPos + 4, 46, 14)
                .build());

        addRenderableWidget(new ImageButton(leftPos + 4, topPos + 34, 20, 18, 0, 0, 19, RECIPE_BUTTON,
                button -> {
                    bookOpen = !bookOpen;
                    rebuildWidgets();
                }));
    }

    private int bookLeft() {
        return leftPos - BOOK_W - BOOK_GAP;
    }

    private int pageCount() {
        return Math.max(1, (recipes.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
    }

    private Component lidLabel() {
        return Component.translatable(menu.isLidClosed()
                ? "gui.tunisiandelight.keskes.open_lid"
                : "gui.tunisiandelight.keskes.close_lid");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (lidButton != null) {
            lidButton.setMessage(lidLabel());
        }
    }

    // ---- Drawing ----

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight);

        // Lower pot liquid
        int water = menu.getWaterLevel();
        if (water > 0) {
            int w = GAUGE_W * water / KeskesBlockEntity.MAX_WATER;
            boolean sauce = menu.hasSauce();
            graphics.fill(x + GAUGE_X, y + GAUGE_Y, x + GAUGE_X + w, y + GAUGE_Y + GAUGE_H,
                    sauce ? SAUCE_COLOR : WATER_COLOR);
            graphics.fill(x + GAUGE_X, y + GAUGE_Y + 2, x + GAUGE_X + w, y + GAUGE_Y + 3,
                    sauce ? SAUCE_SHINE : WATER_SHINE);
        }

        // Steam rising into the basket
        if (menu.isReceivingSteam()) {
            graphics.blit(TEXTURE, x + STEAM_X, y + STEAM_Y, STEAM_U, STEAM_V, STEAM_SIZE, STEAM_SIZE);
        }

        // Progress arrow, or a red cross when the basket holds something no recipe matches
        if (menu.getReadyServings() > 0) {
            graphics.blit(TEXTURE, x + ARROW_X, y + ARROW_Y, ARROW_U, ARROW_V, ARROW_W, ARROW_H);
        } else {
            int w = menu.getProgressScaled(ARROW_W);
            if (w > 0) {
                graphics.blit(TEXTURE, x + ARROW_X, y + ARROW_Y, ARROW_U, ARROW_V, w, ARROW_H);
            }
            KeskesBlockEntity.SteamResult result = menu.getKeskes().resolveOutput();
            if (menu.getKeskes().getRawGrainCount() > 0 && result.output() == null) {
                graphics.blit(TEXTURE, x + ARROW_X + 7, y + ARROW_Y + 3, CROSS_U, CROSS_V, CROSS_SIZE, CROSS_SIZE);
            }
        }

        if (bookOpen) {
            renderBook(graphics, mouseX, mouseY);
        }
    }

    private void renderBook(GuiGraphics graphics, int mouseX, int mouseY) {
        int bx = bookLeft();
        int by = topPos;
        graphics.blit(RECIPE_BOOK, bx, by, 1, 1, BOOK_W, imageHeight);
        graphics.fill(bx + 8, by + 8, bx + 32, by + 24, 0xFF373737); // hide the search icon
        graphics.drawString(font, Component.translatable("gui.tunisiandelight.keskes_book.title"),
                bx + 11, by + 12, 0xFFFFFF, false);

        long cycle = Util.getMillis() / 1000L;
        int first = page * ROWS_PER_PAGE;
        for (int row = 0; row < ROWS_PER_PAGE && first + row < recipes.size(); row++) {
            KeskesRecipeBook.Entry entry = recipes.get(first + row);
            int ry = by + ROW_Y + row * ROW_H;

            cell(graphics, bx + RESULT_X, ry, true);
            renderStack(graphics, entry.result(), bx + RESULT_X, ry);
            graphics.drawString(font, "=", bx + RESULT_X + CELL + 1, ry + 5, 0xC6C6C6, false);

            cell(graphics, bx + BASKET_X, ry, false);
            renderStack(graphics, pick(entry.basket(), cycle), bx + BASKET_X, ry);

            cell(graphics, bx + BROTH_X, ry, false);
            renderStack(graphics, pick(entry.broth().icons(), cycle), bx + BROTH_X, ry);

            for (int i = 0; i < entry.parts().size(); i++) {
                int px = bx + PARTS_X + i * CELL;
                cell(graphics, px, ry, false);
                // offset the cycle per slot so two "vegetable" slots show different kinds
                renderStack(graphics, pick(entry.parts().get(i).options(), cycle + i), px, ry);
            }
        }

        // Page arrows (vanilla recipe book sprites) and page number
        if (pageCount() > 1) {
            int ay = by + PAGE_Y;
            if (page > 0) {
                boolean hover = over(mouseX, mouseY, bx + PAGE_BACK_X, ay, 12, 17);
                graphics.blit(RECIPE_BOOK, bx + PAGE_BACK_X, ay, hover ? 14 : 1, 226, 12, 17);
            }
            if (page < pageCount() - 1) {
                boolean hover = over(mouseX, mouseY, bx + PAGE_FORWARD_X, ay, 12, 17);
                graphics.blit(RECIPE_BOOK, bx + PAGE_FORWARD_X, ay, hover ? 14 : 1, 208, 12, 17);
            }
            String label = (page + 1) + "/" + pageCount();
            graphics.drawString(font, label, bx + 73 - font.width(label) / 2, ay + 5, 0xFFFFFF, false);
        }
    }

    /** An 18x18 vanilla-style slot frame with its item area at (x+1, y+1). */
    private static void cell(GuiGraphics graphics, int x, int y, boolean result) {
        graphics.fill(x, y, x + 18, y + 18, result ? 0xFFCEA03C : 0xFF373737);
        graphics.fill(x + 1, y + 1, x + 18, y + 18, result ? 0xFF8C641E : 0xFFFFFFFF);
        graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }

    private void renderStack(GuiGraphics graphics, ItemStack stack, int cellX, int cellY) {
        graphics.renderItem(stack, cellX + 1, cellY + 1);
        graphics.renderItemDecorations(font, stack, cellX + 1, cellY + 1);
    }

    private static ItemStack pick(ItemStack[] options, long cycle) {
        if (options.length == 0) {
            return ItemStack.EMPTY;
        }
        return options[(int) (Math.floorMod(cycle, options.length))];
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        renderKeskesTooltips(graphics, mouseX, mouseY);
        if (bookOpen) {
            renderBookTooltips(graphics, mouseX, mouseY);
        }
    }

    // ---- Tooltips ----

    private boolean over(int mouseX, int mouseY, int px, int py, int w, int h) {
        return mouseX >= px && mouseX < px + w && mouseY >= py && mouseY < py + h;
    }

    private boolean overPanel(int mouseX, int mouseY, int px, int py, int w, int h) {
        return over(mouseX, mouseY, leftPos + px, topPos + py, w, h);
    }

    private void renderKeskesTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        KeskesBlockEntity keskes = menu.getKeskes();

        if (overPanel(mouseX, mouseY, GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H)) {
            int water = menu.getWaterLevel();
            if (water <= 0) {
                lines.add(Component.translatable("tooltip.tunisiandelight.keskes.pot_empty"));
            } else {
                lines.add(Component.translatable(menu.hasSauce()
                                ? "tooltip.tunisiandelight.keskes.sauce"
                                : "tooltip.tunisiandelight.keskes.water",
                        water, KeskesBlockEntity.MAX_WATER));
            }
            lines.add(Component.translatable("tooltip.tunisiandelight.keskes.liquid_hint").withStyle(ChatFormatting.GRAY));
        } else if (overPanel(mouseX, mouseY, ARROW_X, ARROW_Y, ARROW_W, ARROW_H)) {
            int servings = menu.getReadyServings();
            if (servings > 0) {
                lines.add(Component.translatable("tooltip.tunisiandelight.keskes.ready",
                        servings, new ItemStack(keskes.getReadyOutputItem()).getHoverName()));
                lines.add(Component.translatable("tooltip.tunisiandelight.keskes.ready_hint").withStyle(ChatFormatting.GRAY));
            } else {
                KeskesBlockEntity.SteamResult result = keskes.resolveOutput();
                if (result.output() != null) {
                    lines.add(Component.translatable("tooltip.tunisiandelight.keskes.makes",
                            new ItemStack(result.output()).getHoverName()));
                    if (!menu.isReceivingSteam()) {
                        lines.add(Component.translatable("tooltip.tunisiandelight.keskes.no_steam").withStyle(ChatFormatting.RED));
                    } else if (!menu.isLidClosed()) {
                        lines.add(Component.translatable("tooltip.tunisiandelight.keskes.lid_open").withStyle(ChatFormatting.YELLOW));
                    }
                } else if (result.problem() != null) {
                    lines.add(result.problem().copy().withStyle(
                            keskes.getRawGrainCount() > 0 ? ChatFormatting.RED : ChatFormatting.GRAY));
                }
            }
        } else if (overPanel(mouseX, mouseY, STEAM_X, STEAM_Y, STEAM_SIZE, STEAM_SIZE)) {
            lines.add(Component.translatable(menu.isReceivingSteam()
                    ? "tooltip.tunisiandelight.keskes.steam_on"
                    : "tooltip.tunisiandelight.keskes.no_steam"));
        } else if (menu.getCarried().isEmpty() && hoveredSlot != null && minecraft != null
                && hoveredSlot.container != minecraft.player.getInventory()) {
            int index = hoveredSlot.getSlotIndex();
            if (index == KeskesBlockEntity.MEAL_SLOT && hoveredSlot.hasItem()) {
                lines.add(Component.translatable("tooltip.tunisiandelight.keskes.ready_hint").withStyle(ChatFormatting.GRAY));
            } else if (!hoveredSlot.hasItem()) {
                if (index < KeskesBlockEntity.INGREDIENT_SLOTS) {
                    lines.add(Component.translatable("tooltip.tunisiandelight.keskes.slot.stew"));
                } else if (index == KeskesBlockEntity.BASKET_SLOT) {
                    lines.add(Component.translatable("tooltip.tunisiandelight.keskes.slot.basket"));
                } else if (index == KeskesBlockEntity.LIQUID_SLOT) {
                    lines.add(Component.translatable("tooltip.tunisiandelight.keskes.slot.liquid"));
                } else if (index == KeskesBlockEntity.BOWL_SLOT) {
                    lines.add(Component.translatable("tooltip.tunisiandelight.keskes.slot.bowl"));
                } else if (index == KeskesBlockEntity.MEAL_SLOT) {
                    lines.add(Component.translatable("tooltip.tunisiandelight.keskes.slot.meal"));
                }
            }
        }

        if (!lines.isEmpty()) {
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    private void renderBookTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        int bx = bookLeft();
        long cycle = Util.getMillis() / 1000L;
        int first = page * ROWS_PER_PAGE;
        for (int row = 0; row < ROWS_PER_PAGE && first + row < recipes.size(); row++) {
            KeskesRecipeBook.Entry entry = recipes.get(first + row);
            int ry = topPos + ROW_Y + row * ROW_H;
            List<Component> lines = new ArrayList<>();

            if (over(mouseX, mouseY, bx + RESULT_X, ry, CELL, CELL)) {
                lines.add(entry.result().getHoverName());
                lines.add(Component.translatable("tooltip.tunisiandelight.keskes_book.servings",
                        entry.result().getCount()).withStyle(ChatFormatting.GRAY));
            } else if (over(mouseX, mouseY, bx + BASKET_X, ry, CELL, CELL)) {
                ItemStack grain = pick(entry.basket(), cycle);
                lines.add(grain.getHoverName());
                lines.add(Component.translatable("tooltip.tunisiandelight.keskes_book.basket").withStyle(ChatFormatting.GRAY));
            } else if (over(mouseX, mouseY, bx + BROTH_X, ry, CELL, CELL)) {
                lines.add(Component.translatable("tooltip.tunisiandelight.keskes_book.broth." + entry.broth().key));
                lines.add(Component.translatable("tooltip.tunisiandelight.keskes_book.broth_hint").withStyle(ChatFormatting.GRAY));
            } else {
                for (int i = 0; i < entry.parts().size(); i++) {
                    if (over(mouseX, mouseY, bx + PARTS_X + i * CELL, ry, CELL, CELL)) {
                        KeskesRecipeBook.Part part = entry.parts().get(i);
                        lines.add(pick(part.options(), cycle + i).getHoverName());
                        if (part.noteKey() != null) {
                            lines.add(Component.translatable(part.noteKey()).withStyle(ChatFormatting.GRAY));
                        }
                    }
                }
            }
            if (!lines.isEmpty()) {
                graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
                return;
            }
        }
    }

    // ---- Book input ----

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (bookOpen && button == 0 && pageCount() > 1) {
            int bx = bookLeft();
            int ay = topPos + PAGE_Y;
            if (page > 0 && over((int) mouseX, (int) mouseY, bx + PAGE_BACK_X, ay, 12, 17)) {
                page--;
                return true;
            }
            if (page < pageCount() - 1 && over((int) mouseX, (int) mouseY, bx + PAGE_FORWARD_X, ay, 12, 17)) {
                page++;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (bookOpen && over((int) mouseX, (int) mouseY, bookLeft(), topPos, BOOK_W, imageHeight)) {
            page = Math.max(0, Math.min(pageCount() - 1, page - (int) Math.signum(delta)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        boolean inBook = bookOpen && over((int) mouseX, (int) mouseY, bookLeft(), topPos, BOOK_W, imageHeight);
        return !inBook && super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button);
    }
}
