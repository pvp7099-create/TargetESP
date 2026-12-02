package com.targetesp;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

public class TargetESPScreen extends Screen {
    private final Screen parent;

    public TargetESPScreen(Screen parent) {
        super(Text.literal("TargetESP Settings"));
        this.parent = parent;
    }

    private static Text styleText() {
        return Text.literal("Style: " + TargetESPConfig.style.label);
    }

    private static Text colorText() {
        return Text.literal("Color: " + TargetESPConfig.COLOR_NAMES[TargetESPConfig.color]);
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = this.height / 2 - 60;

        addDrawableChild(ButtonWidget.builder(styleText(), b -> {
            TargetESPConfig.style = TargetESPConfig.style.next();
            b.setMessage(styleText());
        }).dimensions(cx - 100, y, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(colorText(), b -> {
            TargetESPConfig.color = (TargetESPConfig.color + 1) % TargetESPConfig.COLORS.length;
            b.setMessage(colorText());
        }).dimensions(cx - 100, y + 26, 200, 20).build());

        addDrawableChild(new ValueSlider(cx - 100, y + 52, 200, 20, "Glow",
                0.2f, 2.0f, TargetESPConfig.glow, v -> TargetESPConfig.glow = v));

        addDrawableChild(new ValueSlider(cx - 100, y + 78, 200, 20, "Animation Speed",
                0.2f, 3.0f, TargetESPConfig.speed, v -> TargetESPConfig.speed = v));

        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(cx - 100, y + 110, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.height / 2 - 85, 0xFFFFFF);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() {
        TargetESPConfig.save();
        if (this.client != null) this.client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static class ValueSlider extends SliderWidget {
        private final String label;
        private final float min, max;
        private final Consumer<Float> setter;

        ValueSlider(int x, int y, int w, int h, String label, float min, float max, float current, Consumer<Float> setter) {
            super(x, y, w, h, Text.empty(), (current - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.setter = setter;
            updateMessage();
        }

        private float real() {
            return min + (float) this.value * (max - min);
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(label + ": " + String.format("%.2f", real())));
        }

        @Override
        protected void applyValue() {
            setter.accept(real());
        }
    }
}
