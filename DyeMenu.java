package com.example.dyepop;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class DyeMenu extends Screen {
    private static final float[] SPEEDS = {0.5f, 0.75f, 1f, 1.5f, 2f};
    private static final float[] VOLUMES = {0.25f, 0.5f, 0.75f, 1f};
    private static final String[] TABS = {"Settings", "Completion", "Achievements"};

    private static int tab;
    private static boolean dropsOnly;
    private int page;

    public DyeMenu() {
        super(Component.literal("vnki's dye animations"));
    }

    @Override
    protected void init() {
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            add(width / 2 - 153 + i * 102, 24, 100, (tab == i ? "> " : "") + TABS[i], () -> tab = index);
        }
        if (tab == 0) settings();
        if (tab == 1) completion();
        add(width / 2 - 50, height - 24, 100, "Done", this::onClose);
    }

    private void settings() {
        int left = width / 2 - 152, right = width / 2 + 2;
        add(left, 56, 150, "Speed: " + VnkiDyes.speed + "x", () -> VnkiDyes.speed = next(SPEEDS, VnkiDyes.speed));
        add(right, 56, 150, "Volume: " + Math.round(VnkiDyes.volume * 100) + "%",
                () -> VnkiDyes.volume = next(VOLUMES, VnkiDyes.volume));
        for (int i = 0; i < VnkiDyes.SOUND_NAMES.length; i++) {
            int sound = i;
            add(i % 2 == 0 ? left : right, 78 + i / 2 * 22, 150,
                    VnkiDyes.SOUND_NAMES[i] + " sound: " + onOff(VnkiDyes.soundOn[i]),
                    () -> VnkiDyes.soundOn[sound] = !VnkiDyes.soundOn[sound]);
        }
        add(left, 122, 150, "Fireworks: " + onOff(VnkiDyes.fireworks), () -> VnkiDyes.fireworks = !VnkiDyes.fireworks);
        add(right, 122, 150, "Test animation", () -> {
            onClose();
            VnkiDyes.preview();
        });
    }

    private void completion() {
        List<String> dyes = List.copyOf(dropsOnly ? VnkiDyes.dropDyes() : VnkiDyes.allDyes());
        long owned = dyes.stream().filter(VnkiDyes.collected::contains).count();
        add(width / 2 - 100, 48, 200,
                (dropsOnly ? "No shop dyes: " : "All dyes: ") + owned + "/" + dyes.size(), () -> {
            dropsOnly = !dropsOnly;
            page = 0;
        });

        int cell = Math.min(140, (width - 10) / 3);
        int rows = Math.max(1, (height - 124) / 20);
        int perPage = rows * 3;
        int pages = Math.max(1, (dyes.size() + perPage - 1) / perPage);
        page = Math.floorMod(page, pages);
        for (int i = page * perPage; i < Math.min(dyes.size(), (page + 1) * perPage); i++) {
            String name = dyes.get(i);
            boolean has = VnkiDyes.collected.contains(name);
            int slot = i - page * perPage;
            add(width / 2 - cell * 3 / 2 + slot % 3 * cell, 72 + slot / 3 * 20, cell - 2,
                    (has ? "[x] " : "[ ] ") + name.replace(" Dye", ""),
                    () -> VnkiDyes.setCollected(name, !has));
        }
        add(width / 2 - 154, height - 24, 100, "< Page " + (page + 1) + "/" + pages, () -> page--);
        add(width / 2 + 54, height - 24, 100, "Next page >", () -> page++);
    }

    private void add(int x, int y, int w, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            VnkiDyes.save();
            // Redraw the labels, unless the button closed the menu
            if (minecraft.gui.screen() == this) rebuildWidgets();
        }).bounds(x, y, w, 20).build());
    }

    private static String onOff(boolean on) {
        return on ? "ON" : "OFF";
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
        graphics.centeredText(font, title, width / 2, 10, 0xFFFF55FF);
        if (tab != 2) return;
        int y = 56;
        for (VnkiDyes.Achievement a : VnkiDyes.ACHIEVEMENTS) {
            boolean done = a.done().getAsBoolean();
            graphics.centeredText(font, (done ? "[x] " : "[ ] ") + a.name() + " - " + a.info(),
                    width / 2, y, done ? 0xFF55FF55 : 0xFFAAAAAA);
            y += 18;
        }
    }
}
