package com.alisa.companion.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Two independent debug display switches opened with the Displayator item. */
public final class AlisaDisplayatorScreen extends Screen {
    public AlisaDisplayatorScreen() {
        super(Component.literal("Отображатель"));
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(280, this.width - 40);
        int left = (this.width - buttonWidth) / 2;
        int top = this.height / 2 - 28;

        addRenderableWidget(Button.builder(visionLabel(), button -> {
            AlisaVisionDebug.toggleVision(this.minecraft == null ? null : this.minecraft.player);
            button.setMessage(visionLabel());
        }).bounds(left, top, buttonWidth, 20).build());

        addRenderableWidget(Button.builder(pathLabel(), button -> {
            AlisaVisionDebug.togglePath(this.minecraft == null ? null : this.minecraft.player);
            button.setMessage(pathLabel());
        }).bounds(left, top + 28, buttonWidth, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
            .bounds(left, top + 62, buttonWidth, 20).build());
    }

    private static Component visionLabel() {
        return Component.literal("Взгляд: " + (AlisaVisionDebug.isVisionEnabled() ? "ВКЛ" : "ВЫКЛ"));
    }

    private static Component pathLabel() {
        return Component.literal("Путь: " + (AlisaVisionDebug.isPathEnabled() ? "ВКЛ" : "ВЫКЛ"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 64, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
            Component.literal("Каждый режим включается независимо."), this.width / 2,
            this.height / 2 + 58, 0xA0A0A0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
