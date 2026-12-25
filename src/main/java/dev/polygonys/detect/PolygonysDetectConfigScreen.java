package dev.polygonys.detect;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

public final class PolygonysDetectConfigScreen extends Screen {
    private static final int ROW = 26;
    private static final int DETAILS = 50;

    private final Screen parent;
    private boolean protocolTab;
    private int page;
    private Protocols.Entry open;

    public PolygonysDetectConfigScreen(Screen parent) {
        super(Component.literal("PolyDetector 1.21.11 Fabric"));
        this.parent = parent;
    }

    private int perPage() {
        return Math.max(1, (this.height - 100 - DETAILS) / ROW);
    }

    private int rowY(int index) {
        int y = 62;
        for (int i = page * perPage(); i < index; i++) {
            y += Protocols.LIST.get(i) == open ? ROW + DETAILS : ROW;
        }
        return y;
    }

    private int end() {
        return Math.min(Protocols.LIST.size(), (page + 1) * perPage());
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        button("Настройки", centerX - 102, 30, 100, () -> protocolTab = false);
        button("Протоколы (" + Protocols.LIST.size() + ")", centerX + 2, 30, 100, () -> protocolTab = true);
        if (protocolTab) {
            for (int i = page * perPage(); i < end(); i++) {
                Protocols.Entry entry = Protocols.LIST.get(i);
                button(open == entry ? "▲" : "▼", centerX + 80, rowY(i), 20,
                        () -> open = open == entry ? null : entry);
            }
            if (page > 0) button("<", centerX - 102, this.height - 28, 20, () -> page--);
            if (end() < Protocols.LIST.size()) button(">", centerX + 82, this.height - 28, 20, () -> page++);
        } else {
            int y = 62;
            for (String check : Config.CHECKS) {
                button(check + ": " + (Config.enabled(check) ? "ON" : "OFF"), centerX - 100, y, 200,
                        () -> Config.toggle(check));
                y += 22;
            }
        }
        button("Закрыть", centerX - 50, this.height - 28, 100, this::onClose);
    }

    private void button(String text, int x, int y, int width, Runnable action) {
        this.addRenderableWidget(Button.builder(Component.literal(text), b -> {
            action.run();
            if (this.minecraft.screen == this) this.rebuildWidgets();
        }).bounds(x, y, width, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, 0xFF000000);
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        if (!protocolTab) return;
        int left = this.width / 2 - 100;
        if (Protocols.LIST.isEmpty()) {
            graphics.drawCenteredString(this.font, Component.literal("Протоколов пока нет"),
                    this.width / 2, 75, 0xFF888888);
        }
        for (int i = page * perPage(); i < end(); i++) {
            Protocols.Entry e = Protocols.LIST.get(i);
            int y = rowY(i);
            PlayerFaceRenderer.draw(graphics, skin(e), left, y + 2, 16);
            graphics.drawString(this.font, e.suspect(), left + 24, y + 6, 0xFFFFFFFF);
            if (e == open) {
                text(graphics, "1) Ваш ник: " + e.reporter(), left, y + 23);
                text(graphics, "2) Ник нарушителя: " + e.suspect(), left, y + 34);
                text(graphics, "3) Дата: " + e.date(), left, y + 45);
                text(graphics, "4) Причина: " + e.reason(), left, y + 56);
            }
        }
    }

    private void text(GuiGraphics graphics, String line, int x, int y) {
        graphics.drawString(this.font, line, x, y, 0xFFCCCCCC);
    }

    /** The skin the server shows for this player; a default one if they are offline. */
    private PlayerSkin skin(Protocols.Entry entry) {
        var connection = this.minecraft.getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(entry.id());
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(entry.id());
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }
}
