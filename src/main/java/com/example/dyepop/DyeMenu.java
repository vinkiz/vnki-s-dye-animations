package com.example.dyepop;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public class DyeMenu extends Screen {
    private static final float[] SPEEDS = {0.5f, 0.75f, 1f, 1.5f, 2f};
    private static final float[] VOLUMES = {0.25f, 0.5f, 0.75f, 1f};
    private static final String[] TABS = {"Settings", "Completion", "Achievements"};
    private static final int CARD = 0xE61E1E24, EDGE = 0xFF3A3A44, WHITE = 0xFFFFFFFF, GRAY = 0xFF9A9AA6,
            GREEN = 0xFF55DD66, RED = 0xFFDD5555, PINK = 0xFFFF55FF;

    private static int tab;
    private static boolean dropsOnly;
    private int page;

    // The rare chromatic dye, and the show you get for catching it
    private Button prize;
    private String prizeName;
    private long prizeStart, showStart, lastRoll;

    // Every clickable thing is an ordinary button with our own drawing on top
    private interface Painter {
        void paint(GuiGraphicsExtractor graphics, boolean hovered);
    }

    private record Spot(Button button, Painter painter) {}

    private final List<Spot> spots = new ArrayList<>();

    public DyeMenu() {
        super(Component.literal("vnki's dye animations"));
    }

    private int panelWidth() {
        return Math.min(420, width - 12);
    }

    private int left() {
        return (width - panelWidth()) / 2;
    }

    @Override
    protected void init() {
        spots.clear();
        // Added first so it gets the click even when it's over another button
        prize = Button.builder(Component.empty(), b -> catchPrize()).bounds(0, -40, 34, 34).build();
        prize.visible = false;
        prize.setAlpha(0); // the dye itself is drawn over it
        addRenderableWidget(prize);
        int third = panelWidth() / 3;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            pill(left() + i * third, 22, third - 3, TABS[i], () -> tab == index ? PINK : EDGE, () -> tab = index);
        }
        if (tab == 0) settings();
        if (tab == 1) completion();
        pill(width / 2 - 40, height - 20, 80, "Done", () -> EDGE, this::onClose);
    }

    private void settings() {
        setting(0, "Speed", "Animation speed", () -> VnkiDyes.speed + "x", () -> EDGE,
                () -> VnkiDyes.speed = next(SPEEDS, VnkiDyes.speed));
        setting(1, "Volume", "All mod sounds", () -> Math.round(VnkiDyes.volume * 100) + "%", () -> EDGE,
                () -> VnkiDyes.volume = next(VOLUMES, VnkiDyes.volume));
        for (int i = 0; i < VnkiDyes.SOUND_NAMES.length; i++) {
            int sound = i;
            toggle(2 + i, VnkiDyes.SOUND_NAMES[i], "Play this sound", () -> VnkiDyes.soundOn[sound],
                    () -> VnkiDyes.soundOn[sound] = !VnkiDyes.soundOn[sound]);
        }
        toggle(6, "Fireworks", "Screen and world", () -> VnkiDyes.fireworks,
                () -> VnkiDyes.fireworks = !VnkiDyes.fireworks);
        setting(7, "Preview", "Random dye", () -> "Test", () -> PINK, () -> {
            onClose();
            VnkiDyes.preview();
        });
    }

    private void toggle(int slot, String name, String info, java.util.function.BooleanSupplier on, Runnable action) {
        setting(slot, name, info, () -> on.getAsBoolean() ? "ON" : "OFF",
                () -> on.getAsBoolean() ? GREEN : RED, action);
    }

    // A card with a title, a description and a control, two to a row
    private void setting(int slot, String name, String info, java.util.function.Supplier<String> value,
                         java.util.function.IntSupplier accent, Runnable action) {
        int w = panelWidth() / 2 - 3;
        int x = left() + slot % 2 * (w + 6);
        int y = 46 + slot / 2 * 34;
        spot(x, y, w, 31, action, (g, hovered) -> {
            box(g, x, y, w, 31, CARD, hovered ? PINK : EDGE);
            g.text(font, name, x + 7, y + 6, WHITE);
            g.text(font, font.plainSubstrByWidth(info, w - 62), x + 7, y + 18, GRAY);
            box(g, x + w - 52, y + 7, 45, 17, 0xFF2A2A32, accent.getAsInt());
            g.centeredText(font, value.get(), x + w - 29, y + 12, WHITE);
        });
    }

    private void completion() {
        List<String> dyes = List.copyOf(dropsOnly ? VnkiDyes.dropDyes() : VnkiDyes.allDyes());
        pill(left(), 44, 110, dropsOnly ? "No shop dyes" : "All dyes", () -> PINK, () -> {
            dropsOnly = !dropsOnly;
            page = 0;
        });

        int cols = Math.max(2, panelWidth() / 104);
        int w = panelWidth() / cols - 3;
        int rows = Math.max(1, (height - 90) / 29);
        int perPage = rows * cols;
        int pages = Math.max(1, (dyes.size() + perPage - 1) / perPage);
        page = Math.floorMod(page, pages);
        for (int i = page * perPage; i < Math.min(dyes.size(), (page + 1) * perPage); i++) {
            String name = dyes.get(i);
            int slot = i - page * perPage;
            int x = left() + slot % cols * (w + 3);
            int y = 64 + slot / cols * 29;
            spot(x, y, w, 26, () -> VnkiDyes.setCollected(name, !VnkiDyes.collected.contains(name)), (g, hovered) -> {
                boolean has = VnkiDyes.collected.contains(name);
                int rgb = VnkiDyes.menuColor(name);
                box(g, x, y, w, 26, CARD, hovered ? WHITE : 0xFF000000 | rgb);
                g.fill(x + 1, y + 1, x + w - 1, y + 25, (has ? 0x70000000 : 0x28000000) | rgb);
                g.fill(x + 1, y + 1, x + 4, y + 25, 0xFF000000 | rgb);
                g.fakeItem(VnkiDyes.headFor(name), x + 7, y + 5);
                String label = font.plainSubstrByWidth(name.replace(" Dye", ""), w - 29);
                g.text(font, label, x + 26, y + 4, 0xFF000000 | rgb);
                g.text(font, has ? "✔ Owned" : "Missing", x + 26, y + 15, has ? GREEN : GRAY);
            });
        }
        pill(left(), height - 20, 70, "< Back", () -> EDGE, () -> page--);
        pill(left() + panelWidth() - 70, height - 20, 70, "Next >", () -> EDGE, () -> page++);
    }

    private void pill(int x, int y, int w, String label, java.util.function.IntSupplier accent, Runnable action) {
        spot(x, y, w, 18, action, (g, hovered) -> {
            box(g, x, y, w, 18, hovered ? 0xFF34343E : CARD, accent.getAsInt());
            g.centeredText(font, label, x + w / 2, y + 5, WHITE);
        });
    }

    private void spot(int x, int y, int w, int h, Runnable action, Painter painter) {
        Button button = Button.builder(Component.empty(), b -> {
            action.run();
            VnkiDyes.save();
            // Lay the screen out again, unless the button closed the menu
            if (minecraft.gui.screen() == this) rebuildWidgets();
        }).bounds(x, y, w, h).build();
        addRenderableWidget(button);
        spots.add(new Spot(button, painter));
    }

    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int edge) {
        g.fill(x, y, x + w, y + h, edge);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    // A dye head at any size and angle, centred on x, y
    private static void head(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size, float angle) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate(angle);
        g.pose().scale(size, size);
        g.fakeItem(stack, -8, -8);
        g.pose().popMatrix();
    }

    // Dye heads falling behind the menu, each with its own path, size and spin
    private void rain(GuiGraphicsExtractor g, List<String> dyes) {
        long now = System.currentTimeMillis() % 3_600_000L;
        for (int i = 0; i < 40; i++) {
            Random fixed = new Random(i * 7919L);
            float speed = 18 + fixed.nextFloat() * 42; // pixels per second
            float fallen = now * speed / 1000f + fixed.nextFloat() * 1000;
            int span = height + 80;
            // A new random dye and position every time it starts over
            Random fall = new Random(i * 31L + (long) (fallen / span) * 104729L);
            fall.nextInt(); // the first value of a new Random is barely random
            float x = fall.nextFloat() * width + (float) Math.sin(now / 700.0 + i) * 8;
            float size = 1.2f + fall.nextFloat() * 1.3f;
            float angle = fall.nextFloat() * 6.28f + now / 1000f * (fall.nextFloat() * 3 - 1.5f);
            ItemStack stack = VnkiDyes.headFor(dyes.get(fall.nextInt(dyes.size())));
            head(g, stack, x, fallen % span - 40, size, angle);
        }
    }

    // The pile along the bottom, rising towards both corners
    private void cushion(GuiGraphicsExtractor g, List<String> dyes) {
        Random random = new Random(42); // same seed, so the pile stays still
        for (int column = 0; column <= width; column += 11) {
            double fromMiddle = Math.abs(column * 2.0 / width - 1);
            double top = 12 + height * 0.32 * Math.pow(fromMiddle, 3);
            for (double up = 0; up < top; up += 10) {
                float x = column + random.nextFloat() * 8 - 4;
                float y = (float) (height - up + random.nextFloat() * 6 - 3);
                head(g, VnkiDyes.headFor(dyes.get(random.nextInt(dyes.size()))), x, y,
                        1.1f + random.nextFloat() * 0.5f, random.nextFloat() * 2 - 1);
            }
        }
    }

    // Once a second there is a 3% chance for a chromatic dye to appear
    private void chromatic(GuiGraphicsExtractor g, List<String> dyes) {
        long now = System.currentTimeMillis();
        if (prizeName == null) {
            if (now - lastRoll < 1000) return;
            lastRoll = now;
            Random random = new Random();
            if (random.nextInt(100) >= 3) return;
            prizeName = dyes.get(random.nextInt(dyes.size()));
            prizeStart = now;
        }
        float age = (now - prizeStart) / 1000f;
        float x = width * (0.5f + 0.4f * (float) Math.sin(age * 0.9 + prizeStart % 7));
        float y = -20 + age * 45;
        if (y > height + 20) {
            prizeName = null;
            prize.visible = false;
            return;
        }
        prize.setPosition((int) x - 17, (int) y - 17);
        prize.visible = true;

        // Rainbow glow: a turning ring of colored squares
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12 + age * 2;
            int color = 0xFF000000 | Mth.hsvToRgb((i / 24f + age) % 1f, 0.8f, 1f);
            int radius = 17 + (i % 2) * 4;
            int px = (int) (x + Math.cos(a) * radius), py = (int) (y + Math.sin(a) * radius);
            g.fill(px - 2, py - 2, px + 2, py + 2, color);
        }
        head(g, VnkiDyes.headFor(prizeName), x, y, 2.4f, (float) Math.sin(age * 4) * 0.3f);
    }

    private void catchPrize() {
        showStart = System.currentTimeMillis();
        prize.visible = false;
        if (VnkiDyes.soundOn[1] && minecraft.player != null) {
            minecraft.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, VnkiDyes.volume, 1.2f);
        }
    }

    // Rainbow rays, a giant spinning head and a ring of heads bursting out
    private void show(GuiGraphicsExtractor g) {
        float t = (System.currentTimeMillis() - showStart) / 3000f;
        if (prizeName == null || t >= 1) {
            if (showStart != 0) prizeName = null;
            showStart = 0;
            return;
        }
        float cx = width / 2f, cy = height / 2f;
        g.fill(0, 0, width, height, (int) (170 * (1 - t)) << 24);
        for (int ray = 0; ray < 16; ray++) {
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().rotate(ray * 0.3927f + t * 3);
            int color = (int) (150 * (1 - t)) << 24 | Mth.hsvToRgb((ray / 16f + t * 2) % 1f, 0.8f, 1f);
            g.fill(0, -7, width, 7, color);
            g.pose().popMatrix();
        }
        float out = 1 - (float) Math.pow(1 - t, 3);
        for (int i = 0; i < 14; i++) {
            float a = i * 0.4488f + t * 2;
            head(g, VnkiDyes.headFor(prizeName), cx + (float) Math.cos(a) * out * width * 0.45f,
                    cy + (float) Math.sin(a) * out * height * 0.45f, 2f, a * 3);
        }
        head(g, VnkiDyes.headFor(prizeName), cx, cy, 7 * Math.min(1, t * 4), t * 12.566f);
        int rainbow = 0xFF000000 | Mth.hsvToRgb((t * 4) % 1f, 0.7f, 1f);
        g.centeredText(font, "CHROMATIC " + prizeName.toUpperCase() + "!", width / 2, height / 2 + 66, rainbow);
    }

    private static float next(float[] values, float current) {
        for (float value : values) {
            if (value > current) return value;
        }
        return values[0];
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x99101018);
        List<String> dyes = List.copyOf(VnkiDyes.allDyes());
        rain(g, dyes);
        g.nextStratum();
        cushion(g, dyes);
        g.nextStratum(); // everything after this is drawn above the dyes

        super.extractRenderState(g, mouseX, mouseY, delta);
        g.nextStratum(); // and this covers the plain buttons
        for (Spot spot : spots) spot.painter().paint(g, spot.button().isHovered());

        box(g, left(), 3, panelWidth(), 17, CARD, EDGE);
        g.centeredText(font, title, width / 2, 8, PINK);
        if (tab == 1) progress(g);
        if (tab == 2) achievements(g);

        // Drawn last so they sit on top of the menu
        g.nextStratum();
        if (showStart == 0) chromatic(g, dyes);
        show(g);
    }

    private void progress(GuiGraphicsExtractor g) {
        List<String> dyes = List.copyOf(dropsOnly ? VnkiDyes.dropDyes() : VnkiDyes.allDyes());
        int owned = (int) dyes.stream().filter(VnkiDyes.collected::contains).count();
        int x = left() + 114, w = panelWidth() - 114;
        box(g, x, 44, w, 18, CARD, EDGE);
        String text = owned + "/" + dyes.size() + " (" + owned * 100 / Math.max(1, dyes.size()) + "%)";
        g.text(font, text, x + 6, 49, GREEN);
        int start = x + 12 + font.width(text), length = x + w - 6 - start;
        if (length <= 0) return;
        g.fill(start, 51, start + length, 55, EDGE);
        // Rainbow fill
        for (int i = 0; i < length * owned / Math.max(1, dyes.size()); i++) {
            g.fill(start + i, 51, start + i + 1, 55,
                    0xFF000000 | Mth.hsvToRgb(i / (float) length * 0.85f, 0.75f, 1f));
        }
    }

    private void achievements(GuiGraphicsExtractor g) {
        int[] colors = {0xFF55FF55, 0xFFFFAA00, 0xFF5599FF, 0xFFFF55FF, 0xFF55FFFF};
        int y = 46, i = 0;
        for (VnkiDyes.Achievement a : VnkiDyes.ACHIEVEMENTS) {
            boolean done = a.done().getAsBoolean();
            int color = colors[i++ % colors.length];
            box(g, left(), y, panelWidth(), 28, CARD, done ? color : EDGE);
            g.fill(left() + 1, y + 1, left() + 4, y + 27, color);
            g.text(font, a.name(), left() + 10, y + 5, color);
            g.text(font, a.info(), left() + 10, y + 17, GRAY);
            g.text(font, done ? "✔ Unlocked" : "Locked", left() + panelWidth() - 68, y + 10, done ? GREEN : GRAY);
            y += 31;
        }
    }
}
