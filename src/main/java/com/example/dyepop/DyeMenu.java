package com.example.dyepop;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class DyeMenu extends Screen {
    private static final float[] SPEEDS = {0.5f, 0.75f, 1f, 1.5f, 2f};
    private static final float[] VOLUMES = {0.25f, 0.5f, 0.75f, 1f};

    public DyeMenu() {
        super(Component.literal("vnki's dye animations"));
    }

    @Override
    protected void init() {
        int y = 40;
        add(y, "Speed: " + VnkiDyes.speed + "x", () -> VnkiDyes.speed = next(SPEEDS, VnkiDyes.speed));
        add(y += 22, "Volume: " + Math.round(VnkiDyes.volume * 100) + "%",
                () -> VnkiDyes.volume = next(VOLUMES, VnkiDyes.volume));
        for (int i = 0; i < VnkiDyes.SOUND_NAMES.length; i++) {
            int sound = i;
            add(y += 22, VnkiDyes.SOUND_NAMES[i] + ": " + (VnkiDyes.soundOn[i] ? "ON" : "OFF"),
                    () -> VnkiDyes.soundOn[sound] = !VnkiDyes.soundOn[sound]);
        }
        add(y += 28, "Test animation", () -> {
            onClose();
            VnkiDyes.preview();
        });
        add(y + 22, "Done", this::onClose);
    }

    private void add(int y, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            VnkiDyes.save();
            // Redraw the labels, unless the button closed the menu
            if (minecraft.gui.screen() == this) rebuildWidgets();
        }).bounds(width / 2 - 100, y, 200, 20).build());
    }

    private static float next(float[] values, float current) {
        for (float value : values) {
            if (value > current) return value;
        }
        return values[0];
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, 20, 0xFFFF55FF);
    }
}
