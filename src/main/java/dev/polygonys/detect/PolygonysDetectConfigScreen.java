package dev.polygonys.detect;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PolygonysDetectConfigScreen extends Screen {
    private final Screen parent;

    public PolygonysDetectConfigScreen(Screen parent) {
        super(Component.literal("Polygonys Detect"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int y = this.height / 2;

        this.addRenderableWidget(Button.builder(
                Component.literal("Detection modules — coming soon"),
                button -> {}
        ).bounds(centerX - 110, y - 18, 220, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Close"),
                button -> this.minecraft.setScreen(this.parent)
        ).bounds(centerX - 50, y + 12, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 35, 0xFFB7A0FF);
        graphics.drawCenteredString(
                this.font,
                Component.literal("Starter build: settings and detection are being developed."),
                this.width / 2,
                55,
                0xFFCFCFCF
        );
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }
}
