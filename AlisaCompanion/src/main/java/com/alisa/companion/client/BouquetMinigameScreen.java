package com.alisa.companion.client;

import com.alisa.companion.menu.BouquetMinigameMenu;
import com.alisa.companion.network.AlisaNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;

public final class BouquetMinigameScreen extends Screen implements MenuAccess<BouquetMinigameMenu> {
    private static final int[][] FLOWER_BASE = {
        {18, 18}, {108, 8}, {202, 18}, {10, 70},
        {210, 70}, {18, 126}, {108, 138}, {202, 126}
    };
    private int draggingFlower = -1;
    private boolean draggingThread;
    private double threadStartX;
    private double threadStartY;
    private int animationTick;

    public BouquetMinigameScreen(BouquetMinigameMenu menu,
                                 net.minecraft.world.entity.player.Inventory inventory,
                                 Component title) {
        super(title);
        this.menu = menu;
    }

    private final BouquetMinigameMenu menu;

    @Override
    public BouquetMinigameMenu getMenu() {
        return menu;
    }

    @Override
    public void tick() {
        super.tick();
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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int x = (width - 240) / 2;
        int y = (height - 178) / 2;

        graphics.fill(x, y, x + 240, y + 178, 0xFF09090C);
        graphics.fill(x + 2, y + 2, x + 238, y + 176, 0xFF24242B);
        graphics.fill(x + 4, y + 4, x + 236, y + 174, 0xFF17171C);
        graphics.drawCenteredString(font, "СБОРКА БУКЕТА", x + 120, y + 7, 0xFFF2F2F5);

        if (!menu.isThreadPhase()) {
            graphics.drawCenteredString(font, "Перетащи каждый цветок на бумагу",
                x + 120, y + 28, 0xFFD8D8DE);
            graphics.fill(x + 92, y + 59, x + 148, y + 115, 0xFF9B526A);
            graphics.fill(x + 96, y + 63, x + 144, y + 111, 0xFFB76A80);
            graphics.renderOutline(x + 91, y + 58, 58, 58, 0xFFE3A6B4);
            graphics.drawCenteredString(font, "БУМАГА", x + 120, y + 82, 0xFFFFFFFF);
            graphics.drawCenteredString(font, menu.getPlacedFlowers() + "/8",
                x + 120, y + 99, 0xFFFFFFFF);

            for (int i = 0; i < 8; i++) {
                if (menu.isFlowerPlaced(i)) continue;
                int px = x + flowerX(i);
                int py = y + flowerY(i);
                if (draggingFlower == i) {
                    px = mouseX - 8;
                    py = mouseY - 8;
                }
                graphics.fill(px - 2, py - 2, px + 18, py + 18, 0x553D3440);
                graphics.renderItem(menu.getFlower(i), px, py);
                graphics.renderItemDecorations(font, menu.getFlower(i), px, py);
            }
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
            graphics.drawCenteredString(font, "Потяни нить справа налево",
                x + 120, y + 125, 0xFFFFFFFF);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (width - 240) / 2;
        int y = (height - 178) / 2;
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        if (menu.isThreadPhase()) {
            double handleX = x + 208;
            double handleY = y + 94;
            if (Math.abs(mouseX - handleX) <= 18 && Math.abs(mouseY - handleY) <= 22) {
                draggingThread = true;
                threadStartX = mouseX;
                threadStartY = mouseY;
                return true;
            }
        } else {
            for (int i = 0; i < 8; i++) {
                if (menu.isFlowerPlaced(i)) continue;
                int px = x + flowerX(i);
                int py = y + flowerY(i);
                if (mouseX >= px - 2 && mouseX <= px + 18
                    && mouseY >= py - 2 && mouseY <= py + 18) {
                    draggingFlower = i;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        return draggingThread || draggingFlower >= 0
            || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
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

        if (draggingFlower >= 0) {
            int x = (width - 240) / 2;
            int y = (height - 178) / 2;
            boolean overPaper = mouseX >= x + 88 && mouseX <= x + 152
                && mouseY >= y + 55 && mouseY <= y + 119;
            int selected = draggingFlower;
            draggingFlower = -1;
            if (overPaper) AlisaNetwork.sendBouquetFlowerPlace(selected);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        if (minecraft != null && minecraft.player != null) minecraft.player.closeContainer();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
