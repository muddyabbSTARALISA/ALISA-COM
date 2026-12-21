package com.alisa.companion.client;

import com.alisa.companion.menu.AlisaInventoryMenu;
import com.alisa.companion.client.AlisaMenuScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

public class AlisaInventoryScreen extends AbstractContainerScreen<AlisaInventoryMenu> {
    private static final int PANEL = 0xFF202024;
    private static final int INNER = 0xFF17171A;
    private static final int EDGE = 0xFF080809;
    private static final int SLOT = 0xFF101012;
    private static final int SLOT_EDGE = 0xFF35353A;

    public AlisaInventoryScreen(AlisaInventoryMenu menu, net.minecraft.world.entity.player.Inventory inventory,
                                Component title) {
        super(menu, inventory, title);
        this.imageWidth = 232;
        this.imageHeight = 256;
        this.titleLabelY = 300;
        this.inventoryLabelY = 300;
    }

    private void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, EDGE);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, PANEL);
        graphics.fill(x + 3, y + 3, x + width - 3, y + height - 3, INNER);
        graphics.renderOutline(x + 2, y + 2, width - 4, height - 4, 0xFF414146);
    }

    private void slot(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, EDGE);
        graphics.fill(x + 1, y + 1, x + 17, y + 17, SLOT_EDGE);
        graphics.fill(x + 2, y + 2, x + 16, y + 16, SLOT);
    }

    @Override
    public void onClose() {
        var alisa = menu.getAlisa();
        super.onClose();
        if (alisa != null && alisa.isAlive()) {
            Minecraft.getInstance().setScreen(new AlisaMenuScreen(alisa));
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        panel(graphics, x, y, imageWidth, imageHeight);
        // Верхняя секция — инвентарь Алисы, нижняя — инвентарь игрока.
        panel(graphics, x + 4, y + 82, 224, 82);
        panel(graphics, x + 4, y + 172, 224, 80);

        // Слоты брони и второй руки.
        for (int i = 0; i < 4; i++) slot(graphics, x + 7, y + 8 + i * 18);
        slot(graphics, x + 126, y + 63);

        // Сетка крафта 2x2 и выход.
        for (int row = 0; row < 2; row++) {
            for (int column = 0; column < 2; column++) {
                slot(graphics, x + 147 + column * 18, y + 19 + row * 18);
            }
        }
        slot(graphics, x + 203, y + 28);
        graphics.drawString(this.font, "→", x + 184, y + 31, 0xFF77777D, false);

        // Две сетки 9x4.
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 9; column++) {
                slot(graphics, x + 27 + column * 18, y + 84 + row * 18);
                slot(graphics, x + 27 + column * 18, y + 174 + row * 18);
            }
        }

        // Модель Алисы в центре верхней части.
        if (menu.getAlisa() != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                graphics, x + 105, y + 78, 38,
                x + 105 - mouseX, y + 58 - mouseY, menu.getAlisa());
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Компактный макет без текстовых заголовков, как на пользовательском эскизе.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);

        int selected = menu.getSelectedHotbarSlot();
        int x = leftPos + 27 + (selected % 9) * 18;
        int y = topPos + 84 + 3 * 18;
        graphics.renderOutline(x, y, 18, 18, 0xFFB7B7C0);

        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
