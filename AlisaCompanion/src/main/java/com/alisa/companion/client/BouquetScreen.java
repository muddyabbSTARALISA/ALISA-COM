package com.alisa.companion.client;

import com.alisa.companion.menu.BouquetMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class BouquetScreen extends AbstractContainerScreen<BouquetMenu> {
    private static final int PANEL = 0xFF202024;
    private static final int INNER = 0xFF17171A;
    private static final int EDGE = 0xFF080809;

    public BouquetScreen(BouquetMenu menu, net.minecraft.world.entity.player.Inventory inventory,
                         Component title) {
        super(menu, inventory, title);
        this.imageWidth = 230;
        this.imageHeight = 222;
        this.titleLabelY = 300;
        this.inventoryLabelY = 300;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        graphics.fill(x, y, x + imageWidth, y + imageHeight, EDGE);
        graphics.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, PANEL);
        graphics.fill(x + 4, y + 4, x + imageWidth - 4, y + imageHeight - 4, INNER);

        // Central carpet drop zone.
        graphics.fill(x + 99, y + 50, x + 131, y + 82, 0xFF303036);
        graphics.renderOutline(x + 98, y + 49, 34, 34, 0xFF777780);

        // Subtle separators for the player inventory.
        graphics.fill(x + 12, y + 135, x + imageWidth - 12, y + 136, 0xFF393940);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawCenteredString(this.font, "СБОРКА БУКЕТА", imageWidth / 2, 7, 0xFFF2F2F5);
        graphics.drawCenteredString(this.font, "Перетащи ковёр в центр, затем 8 цветов",
            imageWidth / 2, 94, 0xFFBFC0CB);
        graphics.drawCenteredString(this.font, "Результат", 202, 44, 0xFFD8D8DE);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean overCarpet = mouseX >= leftPos + 99 && mouseX <= leftPos + 131
            && mouseY >= topPos + 50 && mouseY <= topPos + 82;

        ItemStack carried = this.menu.getCarried();
        if (button == 0 && overCarpet && !carried.isEmpty()
            && carried.is(BouquetMenu.FLOWERS)) {
            int targetId = this.menu.getFirstEmptyFlowerSlot();
            if (targetId >= 0) {
                Slot target = this.menu.getSlot(targetId);
                this.slotClicked(target, targetId, 0, ClickType.PICKUP);
                return true;
            }
            return true;
        }

        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
