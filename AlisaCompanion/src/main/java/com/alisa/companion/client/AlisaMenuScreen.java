package com.alisa.companion.client;

import com.alisa.companion.entity.AlisaEntity;
import com.alisa.companion.network.AlisaNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class AlisaMenuScreen extends Screen {
    private static final int HOME = 0;
    private static final int HRT = 1;
    private static final int TSK = 2;
    private static final int SSS = 3;
    private static final int INV = 4;
    private static final int SET = 5;
    private static final int SHM = 6;
    private static final int MSG = 7;

    private final int entityId;
    private final String relationship;
    private final double relationshipPoints;
    private final float health;
    private final float maxHealth;
    private final int armor;
    private boolean staying;
    private boolean teleportEnabled;
    private int page = HOME;

    public AlisaMenuScreen(AlisaEntity alisa) {
        super(Component.literal("Алиса"));
        this.entityId = alisa.getId();
        this.relationship = alisa.getRelationshipStatus();
        this.relationshipPoints = alisa.getRelationshipPoints();
        this.health = alisa.getHealth();
        this.maxHealth = alisa.getMaxHealth();
        this.armor = alisa.getArmorValue();
        this.staying = alisa.isOrderedToSit();
        this.teleportEnabled = alisa.isTeleportEnabled();
    }

    @Override
    protected void init() {
        if (page == HOME) {
            initHome();
        } else {
            initSection();
        }
    }

    private void initHome() {
        int cx = this.width / 2;
        int cy = this.height / 2;
        int rx = Math.max(105, Math.min(150, this.width / 2 - 62));
        int ry = Math.max(72, Math.min(108, this.height / 2 - 48));
        int buttonWidth = 104;
        int buttonHeight = 30;

        addHomeButton("TSK — Задания", TSK, cx, cy, -90, rx, ry, buttonWidth, buttonHeight);
        addHomeButton("SSS — Поведение", SSS, cx, cy, -30, rx, ry, buttonWidth, buttonHeight);
        addHomeButton("INV — Инвентарь", INV, cx, cy, 30, rx, ry, buttonWidth, buttonHeight);
        addHomeButton("SET — Настройки", SET, cx, cy, 90, rx, ry, buttonWidth, buttonHeight);
        addHomeButton("SHM — Дом", SHM, cx, cy, 150, rx, ry, buttonWidth, buttonHeight);
        addHomeButton("MSG — Диалоги", MSG, cx, cy, 210, rx, ry, buttonWidth, buttonHeight);

        addRenderableWidget(Button.builder(Component.literal("♥  HRT"), button -> openPage(HRT))
            .bounds(cx - 42, cy - 15, 84, 30).build());
    }

    private void addHomeButton(String label, int targetPage, int cx, int cy, int angleDegrees,
                               int rx, int ry, int buttonWidth, int buttonHeight) {
        double angle = Math.toRadians(angleDegrees);
        int x = cx + (int) Math.round(Math.cos(angle) * rx) - buttonWidth / 2;
        int y = cy + (int) Math.round(Math.sin(angle) * ry) - buttonHeight / 2;
        addRenderableWidget(Button.builder(Component.literal(label), button -> openPage(targetPage))
            .bounds(x, y, buttonWidth, buttonHeight).build());
    }

    private void initSection() {
        addRenderableWidget(Button.builder(Component.literal("← Назад"), button -> goBack())
            .bounds(12, 12, 78, 20).build());

        int cx = this.width / 2;
        int contentY = this.height / 2 - 4;
        int buttonWidth = 220;
        int buttonX = cx - buttonWidth / 2;

        switch (page) {
            case TSK -> addRenderableWidget(Button.builder(
                Component.literal("Запросить задание / статус"),
                button -> AlisaNetwork.sendMenuAction(entityId, 2))
                .bounds(buttonX, contentY + 28, buttonWidth, 20).build());

            case SSS -> {
                addRenderableWidget(Button.builder(
                    Component.literal(staying ? "Начать следовать за игроком" : "Остаться здесь"),
                    button -> {
                        staying = !staying;
                        button.setMessage(Component.literal(staying
                            ? "Начать следовать за игроком" : "Остаться здесь"));
                        AlisaNetwork.sendMenuAction(entityId, 4);
                    }).bounds(buttonX, contentY + 18, buttonWidth, 20).build());

                addRenderableWidget(Button.builder(
                    Component.literal("Автотелепортация: " + (teleportEnabled ? "вкл." : "выкл.")),
                    button -> {
                        teleportEnabled = !teleportEnabled;
                        button.setMessage(Component.literal("Автотелепортация: "
                            + (teleportEnabled ? "вкл." : "выкл.")));
                        AlisaNetwork.sendMenuAction(entityId, 6);
                    }).bounds(buttonX, contentY + 48, buttonWidth, 20).build());
            }

            case INV -> addRenderableWidget(Button.builder(
                Component.literal("Открыть инвентарь Алисы"),
                button -> AlisaNetwork.sendMenuAction(entityId, 5))
                .bounds(buttonX, contentY + 28, buttonWidth, 20).build());

            case MSG -> addRenderableWidget(Button.builder(
                Component.literal("Поговорить с Алисой"),
                button -> AlisaNetwork.sendMenuAction(entityId, 3))
                .bounds(buttonX, contentY + 28, buttonWidth, 20).build());

            default -> { }
        }
    }

    private void openPage(int target) {
        page = target;
        clearWidgets();
        init();
    }

    private void goBack() {
        openPage(HOME);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        int cx = this.width / 2;
        int cy = this.height / 2;

        if (page == HOME) {
            int panelWidth = Math.min(430, this.width - 24);
            int panelHeight = Math.min(270, this.height - 24);
            int left = cx - panelWidth / 2;
            int top = cy - panelHeight / 2;
            graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xD9101015);
            graphics.fill(left + 2, top + 2, left + panelWidth - 2, top + panelHeight - 2, 0xCC24242B);
            graphics.drawCenteredString(this.font, "KAWAII-KAIWAI", cx, top + 12, 0xFFF2F2F5);
            graphics.drawCenteredString(this.font, "Меню Алисы", cx, top + 25, 0xFFBFC0CB);

            int centerX = cx - 42;
            int centerY = cy - 15;
            boolean hoveringHeart = mouseX >= centerX && mouseX <= centerX + 84
                && mouseY >= centerY && mouseY <= centerY + 30;
            if (hoveringHeart) {
                int cardX = Math.min(this.width - 164, cx + 55);
                int cardY = Math.max(8, cy - 44);
                graphics.fill(cardX, cardY, cardX + 154, cardY + 78, 0xF018181F);
                graphics.drawString(this.font, "Отношения: " + relationship, cardX + 7, cardY + 7, 0xFFF0C2D0);
                graphics.drawString(this.font, "Очки: " + relationshipPoints + " / 99", cardX + 7, cardY + 22, 0xFFFFFFFF);
                graphics.drawString(this.font, "HP: " + format(health) + " / " + format(maxHealth), cardX + 7, cardY + 37, 0xFFFFFFFF);
                graphics.drawString(this.font, "Броня: " + armor, cardX + 7, cardY + 52, 0xFFBFC0CB);
            }

            graphics.drawCenteredString(this.font, "Выбери раздел", cx, Math.min(this.height - 15, cy + 126), 0xFFBFC0CB);
        } else {
            int panelWidth = Math.min(390, this.width - 24);
            int panelHeight = Math.min(210, this.height - 24);
            int left = cx - panelWidth / 2;
            int top = cy - panelHeight / 2;
            graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xEE111116);
            graphics.fill(left + 2, top + 2, left + panelWidth - 2, top + panelHeight - 2, 0xFF24242B);
            graphics.drawCenteredString(this.font, pageTitle(), cx, top + 16, 0xFFF2F2F5);
            renderSectionText(graphics, cx, top);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderSectionText(GuiGraphics graphics, int cx, int top) {
        switch (page) {
            case HRT -> {
                graphics.drawCenteredString(this.font, "Отношения: " + relationship, cx, top + 48, 0xFFF0C2D0);
                graphics.drawCenteredString(this.font, "Очки отношений: " + relationshipPoints + " / 99", cx, top + 66, 0xFFFFFFFF);
                graphics.drawCenteredString(this.font, "HP: " + format(health) + " / " + format(maxHealth), cx, top + 84, 0xFFFFFFFF);
                graphics.drawCenteredString(this.font, "Броня: " + armor, cx, top + 102, 0xFFFFFFFF);
                graphics.drawCenteredString(this.font, "Любит шоколад и газировку", cx, top + 132, 0xFFBFC0CB);
                graphics.drawCenteredString(this.font, "Предпочитает чёрный и белый цвета", cx, top + 146, 0xFFBFC0CB);
            }
            case TSK -> {
                graphics.drawCenteredString(this.font, "Задания Алисы", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, "Здесь пока подключено текущее задание мода.", cx, top + 82, 0xFFBFC0CB);
                graphics.drawCenteredString(this.font, "Интерфейс двух списков будет следующим этапом.", cx, top + 98, 0xFFBFC0CB);
            }
            case SSS -> {
                graphics.drawCenteredString(this.font, "Состояние и работа", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, staying ? "Сейчас: остаётся на месте" : "Сейчас: следует за игроком",
                    cx, top + 82, 0xFFBFC0CB);
                graphics.drawCenteredString(this.font, "Расширенные состояния и работы добавим отдельно.", cx, top + 98, 0xFFBFC0CB);
            }
            case INV -> {
                graphics.drawCenteredString(this.font, "Личные вещи Алисы", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, "Открой инвентарь кнопкой ниже.", cx, top + 82, 0xFFBFC0CB);
                graphics.drawCenteredString(this.font, "Расширенная экипировка и хотбар ещё впереди.", cx, top + 98, 0xFFBFC0CB);
            }
            case SET -> {
                graphics.drawCenteredString(this.font, "Настройки и дополнения", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, "Здесь появятся модели, текстуры и Alisa Content Engine.", cx, top + 82, 0xFFBFC0CB);
                graphics.drawCenteredString(this.font, "Раздел будет наполняться по мере готовности.", cx, top + 98, 0xFFBFC0CB);
            }
            case SHM -> {
                graphics.drawCenteredString(this.font, "Дом и точки Алисы", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, "Здесь будут мини-карта, кровати и выбор дома.", cx, top + 82, 0xFFBFC0CB);
                graphics.drawCenteredString(this.font, "Система точек пока не подключена.", cx, top + 98, 0xFFBFC0CB);
            }
            case MSG -> {
                graphics.drawCenteredString(this.font, "Сообщения и взаимодействия", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(this.font, "Диалоги будут открываться по уровню и условиям.", cx, top + 82, 0xFFBFC0CB);
                graphics.drawCenteredString(this.font, "Пока доступно базовое приветствие Алисы.", cx, top + 98, 0xFFBFC0CB);
            }
            default -> { }
        }
    }

    private String pageTitle() {
        return switch (page) {
            case HRT -> "HRT — Heart";
            case TSK -> "TSK — Tasks";
            case SSS -> "SSS — Sit / Sleep / Stand";
            case INV -> "INV — Inventory";
            case SET -> "SET — Settings";
            case SHM -> "SHM — Set Home";
            case MSG -> "MSG — Message";
            default -> "Алиса";
        };
    }

    private static String format(float value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
