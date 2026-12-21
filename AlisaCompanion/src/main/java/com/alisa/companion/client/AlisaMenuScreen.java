package com.alisa.companion.client;

import com.alisa.companion.entity.AlisaEntity;
import com.alisa.companion.network.AlisaNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public class AlisaMenuScreen extends Screen {
    private static final int HOME = 0, HRT = 1, TSK = 2, SSS = 3, SET = 5, SHM = 6, MSG = 7;
    private static final int MENU_SIZE = 256;
    private static final double MENU_ZOOM = 2.25;
    private static final int SELECTION_SIZE = 24;
    private static final ResourceLocation MENU_TEXTURE = new ResourceLocation("alisacompanion", "textures/gui/alisa_menu.png");
    private static final ResourceLocation SELECTION_TEXTURE = new ResourceLocation("alisacompanion", "textures/gui/alisa_menu_selection.png");
    private static final int[][] CELLS = {
        {128, 69}, {85, 85}, {128, 128}, {187, 128}, {171, 171}, {128, 187}, {85, 171}
    };
    private static final int[] TARGETS = {TSK, SSS, HRT, MSG, SHM, SET, -1};
    private final int entityId;
    private boolean staying;
    private boolean teleportEnabled;
    private int page = HOME;
    private int selected = -1;
    private boolean keyboardSelection;
    private long openedAt = System.currentTimeMillis();
    private long closedAt = -1L;
    private boolean closing;

    public AlisaMenuScreen(AlisaEntity alisa) {
        super(Component.literal("Алиса"));
        entityId = alisa.getId();
        staying = alisa.isOrderedToSit();
        teleportEnabled = alisa.isTeleportEnabled();
    }

    private AlisaEntity getAlisa() {
        if (Minecraft.getInstance().level == null) return null;
        return Minecraft.getInstance().level.getEntity(entityId) instanceof AlisaEntity alisa ? alisa : null;
    }

    private double relationshipPoints() {
        AlisaEntity alisa = getAlisa();
        return alisa == null ? 0.0D : alisa.getRelationshipPoints();
    }

    private String relationshipStatus() {
        AlisaEntity alisa = getAlisa();
        return alisa == null ? "Недоступна" : alisa.getRelationshipStatus();
    }

    @Override
    protected void init() {
        if (page != HOME) initSection();
    }

    private void initSection() {
        addRenderableWidget(Button.builder(Component.literal("← Назад"), button -> {
            page = HOME;
            clearWidgets();
            selected = -1;
            keyboardSelection = false;
        }).bounds(12, 12, 78, 20).build());

        int cx = width / 2;
        int contentY = height / 2 - 4;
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
            case MSG -> addRenderableWidget(Button.builder(Component.literal("Поговорить с Алисой"),
                button -> AlisaNetwork.sendMenuAction(entityId, 3))
                .bounds(buttonX, contentY + 28, buttonWidth, 20).build());
            default -> { }
        }
    }

    private void openCell(int index) {
        if (index < 0 || index >= CELLS.length) return;
        int target = TARGETS[index];
        if (target == -1) {
            // INV deliberately skips any intermediate page and opens Alisa's real container.
            AlisaNetwork.sendMenuAction(entityId, 5);
            Minecraft.getInstance().setScreen(null);
            return;
        }
        page = target;
        clearWidgets();
        init();
    }

    private int hoveredCell(double mouseX, double mouseY) {
        double scale = menuScale() * MENU_ZOOM;
        double left = width / 2.0 - MENU_SIZE * scale / 2.0;
        double top = height / 2.0 - MENU_SIZE * scale / 2.0;
        for (int i = 0; i < CELLS.length; i++) {
            double x = left + CELLS[i][0] * scale - 12 * scale;
            double y = top + CELLS[i][1] * scale - 12 * scale;
            if (mouseX >= x && mouseX <= x + 24 * scale && mouseY >= y && mouseY <= y + 24 * scale) return i;
        }
        return -1;
    }

    private double menuScale() {
        long now = System.currentTimeMillis();
        double t = closing ? (now - closedAt) / 170.0 : (now - openedAt) / 230.0;
        t = Math.max(0.0, Math.min(1.0, t));
        if (closing) return Math.max(0.0, 1.0 - t);
        return 0.06 + 0.94 * (1.0 - Math.pow(1.0 - t, 3));
    }

    private static double easeOutBack(double t) {
        double c1 = 1.35, c3 = c1 + 1.0;
        return 1.0 + c3 * Math.pow(t - 1.0, 3) + c1 * Math.pow(t - 1.0, 2);
    }

    private void beginClose() {
        if (closing) return;
        closing = true;
        closedAt = System.currentTimeMillis();
    }

    @Override
    public void tick() {
        super.tick();
        if (closing && System.currentTimeMillis() - closedAt >= 170) Minecraft.getInstance().setScreen(null);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        if (page == HOME) {
            if (!keyboardSelection) selected = hoveredCell(mouseX, mouseY);
            renderRadialMenu(graphics);
        } else {
            renderSection(graphics);
            super.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void renderRadialMenu(GuiGraphics graphics) {
        double scale = menuScale() * MENU_ZOOM;
        if (closing && scale <= 0.01) return;
        int size = (int) Math.round(MENU_SIZE * scale);
        int left = width / 2 - size / 2;
        int top = height / 2 - size / 2;

        graphics.pose().pushPose();
        graphics.pose().translate(width / 2.0, height / 2.0, 0);
        graphics.pose().scale((float) scale, (float) scale, 1.0F);
        graphics.pose().translate(-MENU_SIZE / 2.0, -MENU_SIZE / 2.0, 0);

        // The base artwork contains no selection marker. The red frame is a separate overlay texture.
        graphics.blit(MENU_TEXTURE, 0, 0, 0, 0.0F, 0.0F, MENU_SIZE, MENU_SIZE, MENU_SIZE, MENU_SIZE);
        if (selected >= 0) {
            int x = CELLS[selected][0] - SELECTION_SIZE / 2;
            int y = CELLS[selected][1] - SELECTION_SIZE / 2;
            graphics.blit(SELECTION_TEXTURE, x, y, 0, 0.0F, 0.0F,
                SELECTION_SIZE, SELECTION_SIZE, MENU_SIZE, MENU_SIZE);
        }
        graphics.pose().popPose();
    }

    private void renderSection(GuiGraphics graphics) {
        int cx = width / 2, cy = height / 2;
        AlisaEntity alisa = getAlisa();
        double points = alisa == null ? 0.0D : alisa.getRelationshipPoints();
        int panelWidth = Math.min(390, width - 24), panelHeight = Math.min(210, height - 24);
        int left = cx - panelWidth / 2, top = cy - panelHeight / 2;
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xEE111116);
        graphics.fill(left + 2, top + 2, left + panelWidth - 2, top + panelHeight - 2, 0xFF24242B);
        graphics.drawCenteredString(font, pageTitle(), cx, top + 16, 0xFFF2F2F5);
        switch (page) {
            case HRT -> {
                graphics.drawCenteredString(font, "Отношения: " + relationshipStatus(), cx, top + 48, 0xFFF0C2D0);
                graphics.drawCenteredString(font, "Очки отношений: " + formatPoints(points) + " / 99", cx, top + 66, 0xFFFFFFFF);
                graphics.drawCenteredString(font, "HP: " + format(alisa == null ? 0 : alisa.getHealth())
                    + " / " + format(alisa == null ? 0 : alisa.getMaxHealth()), cx, top + 84, 0xFFFFFFFF);
                graphics.drawCenteredString(font, "Броня: " + (alisa == null ? 0 : alisa.getArmorValue()), cx, top + 102, 0xFFFFFFFF);
                graphics.drawCenteredString(font, "Любит шоколад и газировку", cx, top + 132, 0xFFBFC0CB);
                graphics.drawCenteredString(font, "Предпочитает чёрный и белый цвета", cx, top + 146, 0xFFBFC0CB);
            }
            case TSK -> {
                graphics.drawCenteredString(font, "Задания Алисы", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(font, "Здесь подключено текущее задание мода.", cx, top + 82, 0xFFBFC0CB);
            }
            case SSS -> {
                graphics.drawCenteredString(font, "Состояние и работа", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(font, staying ? "Сейчас: остаётся на месте" : "Сейчас: следует за игроком",
                    cx, top + 82, 0xFFBFC0CB);
            }
            case SET -> {
                graphics.drawCenteredString(font, "Настройки и дополнения", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(font, "Модели, текстуры и Alisa Content Engine", cx, top + 82, 0xFFBFC0CB);
            }
            case SHM -> {
                graphics.drawCenteredString(font, "Дом и точки Алисы", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(font, "Дом, кровати и выбор местоположения", cx, top + 82, 0xFFBFC0CB);
            }
            case MSG -> {
                graphics.drawCenteredString(font, "Сообщения и взаимодействия", cx, top + 58, 0xFFD7D7E0);
                graphics.drawCenteredString(font, "Диалоги Алисы", cx, top + 82, 0xFFBFC0CB);
            }
            default -> { }
        }
    }

    private String pageTitle() {
        return switch (page) {
            case HRT -> "HRT — Heart";
            case TSK -> "TSK — Tasks";
            case SSS -> "SSS — Sit / Sleep / Stand";
            case SET -> "SET — Settings";
            case SHM -> "SHM — Home";
            case MSG -> "MSG — Message";
            default -> "Алиса";
        };
    }

    private static String format(float value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    private static String formatPoints(double value) {
        String formatted = String.format(java.util.Locale.ROOT, "%.1f", value);
        return formatted.endsWith(".0") ? formatted.substring(0, formatted.length() - 2) : formatted;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        keyboardSelection = false;
        selected = hoveredCell(mouseX, mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (page == HOME && button == 0) {
            int cell = hoveredCell(mouseX, mouseY);
            if (cell >= 0) {
                openCell(cell);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (page == HOME) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE) {
                if (selected >= 0) openCell(selected);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT
                || keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN) {
                keyboardSelection = true;
                selected = nextCell(keyCode);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                beginClose();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private int nextCell(int keyCode) {
        if (selected < 0) return keyCode == GLFW.GLFW_KEY_UP ? 0 : 2;
        double dx = keyCode == GLFW.GLFW_KEY_LEFT ? -1 : keyCode == GLFW.GLFW_KEY_RIGHT ? 1 : 0;
        double dy = keyCode == GLFW.GLFW_KEY_UP ? -1 : keyCode == GLFW.GLFW_KEY_DOWN ? 1 : 0;
        int sx = CELLS[selected][0], sy = CELLS[selected][1];
        int best = selected;
        double bestScore = -Double.MAX_VALUE;
        for (int i = 0; i < CELLS.length; i++) {
            if (i == selected) continue;
            double vx = CELLS[i][0] - sx, vy = CELLS[i][1] - sy;
            double dot = vx * dx + vy * dy;
            if (dot <= 0) continue;
            double score = dot / Math.sqrt(vx * vx + vy * vy) - 0.22 * Math.abs(vx * dy - vy * dx) / Math.sqrt(vx * vx + vy * vy);
            if (score > bestScore) { bestScore = score; best = i; }
        }
        return best;
    }

    @Override
    public void onClose() {
        if (page != HOME) {
            page = HOME;
            clearWidgets();
            selected = -1;
            keyboardSelection = false;
        } else {
            beginClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
