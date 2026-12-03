package com.alisa.companion.client;

import com.alisa.companion.entity.AlisaEntity;
import com.alisa.companion.network.AlisaNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class AlisaMenuScreen extends Screen {
    private static final int PAGE_COMMUNICATION = 0;
    private static final int PAGE_INVENTORY = 1;
    private static final int PAGE_RELATIONSHIP = 2;
    private static final int PAGE_QUESTS = 3;

    private final int entityId;
    private final String relationship;
    private final double points;
    private boolean staying;
    private boolean teleportEnabled;
    private int page = PAGE_COMMUNICATION;

    public AlisaMenuScreen(AlisaEntity alisa) {
        super(Component.literal("Алиса"));
        this.entityId = alisa.getId();
        this.relationship = alisa.getRelationshipStatus();
        this.points = alisa.getRelationshipPoints();
        this.staying = alisa.isOrderedToSit();
        this.teleportEnabled = alisa.isTeleportEnabled();
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int top = this.height / 2 - 62;
        int tabWidth = 78;
        int gap = 4;
        int tabsLeft = cx - (tabWidth * 4 + gap * 3) / 2;

        addTab("Общение", PAGE_COMMUNICATION, tabsLeft, top, tabWidth);
        addTab("Инвентарь", PAGE_INVENTORY, tabsLeft + tabWidth + gap, top, tabWidth);
        addTab("Отношения", PAGE_RELATIONSHIP, tabsLeft + (tabWidth + gap) * 2, top, tabWidth);
        addTab("Задания", PAGE_QUESTS, tabsLeft + (tabWidth + gap) * 3, top, tabWidth);

        int buttonWidth = 190;
        int buttonX = cx - buttonWidth / 2;
        int contentY = top + 42;

        switch (page) {
            case PAGE_COMMUNICATION -> {
                addRenderableWidget(Button.builder(Component.literal("Поговорить"),
                    button -> AlisaNetwork.sendMenuAction(entityId, 3))
                    .bounds(buttonX, contentY, buttonWidth, 20).build());

                addRenderableWidget(Button.builder(
                    Component.literal(staying ? "Снова следовать за мной" : "Остаться здесь"),
                    button -> {
                        staying = !staying;
                        button.setMessage(Component.literal(staying
                            ? "Снова следовать за мной" : "Остаться здесь"));
                        AlisaNetwork.sendMenuAction(entityId, 4);
                    }).bounds(buttonX, contentY + 28, buttonWidth, 20).build());

                addRenderableWidget(Button.builder(
                    Component.literal("Автотелепортация: " + (teleportEnabled ? "вкл." : "выкл.")),
                    button -> {
                        teleportEnabled = !teleportEnabled;
                        button.setMessage(Component.literal("Автотелепортация: "
                            + (teleportEnabled ? "вкл." : "выкл.")));
                        AlisaNetwork.sendMenuAction(entityId, 6);
                    }).bounds(buttonX, contentY + 56, buttonWidth, 20).build());
            }
            case PAGE_INVENTORY -> {
                addRenderableWidget(Button.builder(Component.literal("Открыть инвентарь Алисы"),
                    button -> AlisaNetwork.sendMenuAction(entityId, 5))
                    .bounds(buttonX, contentY + 12, buttonWidth, 20).build());
            }
            case PAGE_RELATIONSHIP -> {
                addRenderableWidget(Button.builder(Component.literal("Показать подробный статус"),
                    button -> AlisaNetwork.sendMenuAction(entityId, 1))
                    .bounds(buttonX, contentY + 30, buttonWidth, 20).build());
            }
            case PAGE_QUESTS -> {
                addRenderableWidget(Button.builder(Component.literal("Получить задание / статус"),
                    button -> AlisaNetwork.sendMenuAction(entityId, 2))
                    .bounds(buttonX, contentY + 30, buttonWidth, 20).build());
            }
            default -> { }
        }
    }

    private void addTab(String label, int targetPage, int x, int y, int width) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            page = targetPage;
            clearWidgets();
            init();
        }).bounds(x, y, width, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        int cx = this.width / 2;
        int cy = this.height / 2;
        int panelWidth = 350;
        int panelHeight = 190;
        int left = cx - panelWidth / 2;
        int top = cy - 82;

        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xEE111116);
        graphics.fill(left + 2, top + 2, left + panelWidth - 2, top + panelHeight - 2, 0xFF24242B);
        graphics.fill(left + 7, top + 7, left + panelWidth - 7, top + 31, 0xFF17171D);

        graphics.drawCenteredString(this.font, "АЛИСА", cx, top + 14, 0xFFF2F2F5);

        switch (page) {
            case PAGE_COMMUNICATION -> {
                graphics.drawCenteredString(this.font, "Общение и поведение", cx, cy - 17, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, staying ? "Сейчас: остаётся на месте" : "Сейчас: следует за владельцем",
                    cx, cy + 69, 0xFFB8B8C5);
            }
            case PAGE_INVENTORY -> {
                graphics.drawCenteredString(this.font, "Личные вещи Алисы", cx, cy - 17, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, "Здесь можно хранить предметы компаньона.",
                    cx, cy + 69, 0xFFB8B8C5);
            }
            case PAGE_RELATIONSHIP -> {
                graphics.drawCenteredString(this.font, "Отношения", cx, cy - 17, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, points + " / 99  ·  " + relationship,
                    cx, cy + 8, 0xFFF0A0BD);
                graphics.drawCenteredString(this.font, "Прогресс сохраняется вместе с миром.",
                    cx, cy + 69, 0xFFB8B8C5);
            }
            case PAGE_QUESTS -> {
                graphics.drawCenteredString(this.font, "Задания Алисы", cx, cy - 17, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, "Запроси новое задание или посмотри текущий статус.",
                    cx, cy + 69, 0xFFB8B8C5);
            }
            default -> { }
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
