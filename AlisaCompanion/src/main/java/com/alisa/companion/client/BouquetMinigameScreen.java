package com.alisa.companion.client;

import com.alisa.companion.menu.BouquetMinigameMenu;
import com.alisa.companion.network.AlisaNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class BouquetMinigameScreen extends AbstractContainerScreen<BouquetMinigameMenu> {
    private static final int[][] FLOWER_BASE = {
        {18, 18}, {108, 8}, {202, 18}, {10, 70},
        {210, 70}, {18, 126}, {108, 138}, {202, 126}
    };
    private boolean draggingThread;
    private double threadStartX;
    private double threadStartY;
    private int animationTick;

    public BouquetMinigameScreen(BouquetMinigameMenu menu,
                                 net.minecraft.world.entity.player.Inventory inventory,
                                 Component title) {
        super(menu, inventory, title);
        imageWidth = 240;
        imageHeight = 178;
        titleLabelY = 300;
        inventoryLabelY = 300;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        animationTick++;
    }

    private int flowerX(int index) {
        double phase = animationTick * 0.075D + index * 0.91D;
        return FLOWER_BASE[index][0] + (int) Math.round(Math.sin(phase) * 7.0D);
    }

    private int flowerY(int index) {
        double phase = animationTick * 0.075D + index * 0.91D;
        return FLOWER_BASE[index][1] + (int) Math.round(Math.cos(phase * 0.83D) * 5.0D);
    }

    @Override
    protected void renderSlot(GuiGraphics graphics, Slot slot) {
        for (int i = 0; i <= 8; i++) {
            if (slot == menu.getSlot(i)) return;
        }
        super.renderSlot(graphics, slot);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF09090C);
        graphics.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, 0xFF24242B);
        graphics.fill(x + 4, y + 4, x + imageWidth - 4, y + imageHeight - 4, 0xFF17171C);

        if (!menu.isThreadPhase()) {
            // The coloured paper is a visual background only; it is not an inventory item.
            graphics.fill(x + 92, y + 59, x + 148, y + 115, 0xFF9B526A);
            graphics.fill(x + 96, y + 63, x + 144, y + 111, 0xFFB76A80);
            graphics.renderOutline(x + 91, y + 58, 58, 58, 0xFFE3A6B4);
            graphics.drawCenteredString(font, "БУМАГА", x + 120, y + 82, 0xFFFFFFFF);
            graphics.drawCenteredString(font, menu.getPlacedFlowers() + "/8", x + 120, y + 99, 0xFFFFFFFF);
        } else {
            graphics.drawCenteredString(font, "БУКЕТ СОБРАН", x + 120, y + 48, 0xFFE8B4C0);
            int lineY = y + 94;
            graphics.fill(x + 28, lineY, x + 212, lineY + 3, 0xFFBFC0CB);
            graphics.fill(x + 204, lineY - 8, x + 214, lineY + 11, 0xFFE8D7B5);
            graphics.fill(x + 198, lineY - 5, x + 204, lineY + 8, 0xFF8A765F);
            if (draggingThread) {
                int endX = Math.max(x + 28, Math.min(x + 212, mouseX));
                graphics.fill(endX, lineY + 5, x + 212, lineY + 7, 0xFFE8D7B5);
            }
            graphics.drawCenteredString(font, "Потяни нить справа налево", x + 120, y + 125, 0xFFFFFFFF);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawCenteredString(font, "СБОРКА БУКЕТА", imageWidth / 2, 7, 0xFFF2F2F5);
        if (!menu.isThreadPhase()) {
            graphics.drawCenteredString(font, "Перетащи каждый цветок на бумагу",
                imageWidth / 2, 28, 0xFFD8D8DE);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);

        if (!menu.isThreadPhase()) {
            for (int i = 0; i < 8; i++) {
                Slot slot = menu.getSlot(i);
                if (!slot.hasItem()) continue;
                int px = leftPos + flowerX(i);
                int py = topPos + flowerY(i);
                graphics.fill(px - 2, py - 2, px + 18, py + 18, 0x553D3440);
                graphics.renderItem(slot.getItem(), px, py);
                graphics.renderItemDecorations(font, slot.getItem(), px, py);
                if (mouseX >= px && mouseX < px + 16 && mouseY >= py && mouseY < py + 16) {
                    renderTooltip(graphics, slot.getItem(), mouseX, mouseY);
                }
            }
        }
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (menu.isThreadPhase() && button == 0) {
            double handleX = leftPos + 208;
            double handleY = topPos + 94;
            if (Math.abs(mouseX - handleX) <= 18 && Math.abs(mouseY - handleY) <= 22) {
                draggingThread = true;
                threadStartX = mouseX;
                threadStartY = mouseY;
                return true;
            }
        } else if (button == 0) {
            for (int i = 0; i < 8; i++) {
                Slot slot = menu.getSlot(i);
                if (!slot.hasItem()) continue;
                int px = leftPos + flowerX(i);
                int py = topPos + flowerY(i);
                if (mouseX >= px - 2 && mouseX <= px + 18
                    && mouseY >= py - 2 && mouseY <= py + 18) {
                    slotClicked(slot, i, 0, ClickType.PICKUP);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        if (draggingThread || !menu.getCarried().isEmpty()) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingThread) {
            boolean pulledAcross = mouseX < threadStartX - 90
                && Math.abs(mouseY - threadStartY) < 38;
            draggingThread = false;
            if (pulledAcross) AlisaNetwork.sendBouquetThreadPull();
            return true;
        }

        boolean overPaper = mouseX >= leftPos + 88 && mouseX <= leftPos + 152
            && mouseY >= topPos + 55 && mouseY <= topPos + 119;
        ItemStack carried = menu.getCarried();
        if (button == 0 && !menu.isThreadPhase() && overPaper
            && !carried.isEmpty()
            && carried.is(com.alisa.companion.item.BouquetPaperItem.FLOWERS)) {
            Slot target = menu.getSlot(8);
            slotClicked(target, 8, 0, ClickType.PICKUP);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
