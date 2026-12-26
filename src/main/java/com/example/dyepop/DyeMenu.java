package com.example.dyepop;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public class DyeMenu extends Screen {
    private static final String[] TABS = {"Settings", "Completion", "Chromatic", "Achievements"};
    private static final int CARD = 0xE61E1E24, EDGE = 0xFF3A3A44, WHITE = 0xFFFFFFFF, GRAY = 0xFF9A9AA6,
            GREEN = 0xFF55DD66, RED = 0xFFDD5555, PINK = 0xFFFF55FF;

    private static int tab;
    private static boolean dropsOnly;
    private int page;

    // The rare chromatic dye, and the show you get for catching it
    private Button prize;
    private String prizeName;
    private long prizeStart, showStart, lastRoll;
    private boolean duplicate;

    // The golden dye and the chromatic boost it can give
    private Button goldButton;
    private long goldStart, lastGoldRoll;
    private static int multiplier = 1;
    private static long boostEnd;
    private static String goldMessage = "";
    private static long goldMessageEnd;
    private int mouseAtX, mouseAtY;

    // Head pixels from your skin: right, front, left, then the outer layer in the same order
    private static final int[][] SKIN = {
            {0xFF0F0E0F,0xFF0F0F0E,0xFF0F0F0F,0xFF0F0F0E,0xFF0F0F0E,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0E0F,0xFF131212,0xFF0E0F0F,0xFF121212,0xFF131212,0xFF0F0F0F,0xFF121213,0xFF0F0F0E,0xFF0F0F0F,0xFF121212,0xFF0F0F0F,0xFF121212,0xFF121212,0xFF0F0F0F,0xFF121212,0xFF0F0F0F,0xFF0E0F0F,0xFF121212,0xFF0F0F0F,0xFF121212,0xFF121212,0xFF0F0F0F,0xFF131212,0xFF0B0B0B,0xFF0B0B0B,0xFF131212,0xFF0F0F0F,0xFF131213,0xFF121212,0xFF0F0F0F,0xFF121312,0xFF070707,0xFF0B0B0B,0xFF0E0F0F,0xFF0B0B0B,0xFF0F0F0F,0xFF0F0F0F,0xFF010000,0xFF000000,0xFF070607,0xFF060707,0xFF0D0D0D,0xFF0B0B0B,0xFF0D0D0D,0xFF0D0D0D,0xFF000000,0xFF000000,0xFF060707,0xFF070707,0xFF0B0B0B,0xFF070707,0xFF0B0B0A,0xFF0B0B0B,0xFF070707,0xFF000000,0xFF000000},
            {0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0E,0xFF0F0F0E,0xFF0F0E0F,0xFF0E0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0E0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0E0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0E0F0F,0xFF0F0F0F,0xFF0F0E0F,0xFF0F0E0F,0xFF0F0E0F,0xFF0A0B0B,0xFF0B0B0A,0xFF000000,0xFF000000,0xFF000000,0xFF000000,0xFF0B0B0B,0xFF0B0B0B,0xFF070706,0xFF000000,0xFF010000,0xFF000100,0xFF000000,0xFF000000,0xFF010000,0xFF070707,0xFF070707,0xFF000000,0xFF000100,0xFF000001,0xFF000000,0xFF000000,0xFF000000,0xFF070706,0xFF060606,0xFF000000,0xFF010000,0xFF000000,0xFF000000,0xFF000000,0xFF000000,0xFF070607,0xFF000000,0xFF000000,0xFF010000,0xFF000000,0xFF000000,0xFF000000,0xFF000000,0xFF000000},
            {0xFF0F0F0E,0xFF0E0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0F0F,0xFF0F0E0F,0xFF121212,0xFF0F0F0F,0xFF121212,0xFF131312,0xFF0F0F0F,0xFF121312,0xFF0F0F0F,0xFF0F0F0F,0xFF121213,0xFF0F0E0F,0xFF121212,0xFF131212,0xFF0F0E0F,0xFF121213,0xFF0F0F0F,0xFF0B0B0A,0xFF121212,0xFF0F0F0F,0xFF121312,0xFF121212,0xFF0F0E0F,0xFF121313,0xFF0F0F0F,0xFF070607,0xFF121213,0xFF0F0F0F,0xFF121212,0xFF121212,0xFF0F0F0F,0xFF121212,0xFF0B0B0B,0xFF070606,0xFF000000,0xFF000000,0xFF0F0F0F,0xFF0F0F0F,0xFF0B0B0A,0xFF0F0F0F,0xFF0B0B0B,0xFF070707,0xFF000000,0xFF000000,0xFF0D0D0D,0xFF0C0C0D,0xFF0B0B0B,0xFF0D0D0D,0xFF060706,0xFF000000,0xFF000001,0xFF070707,0xFF0B0B0B,0xFF0B0B0B,0xFF070707,0xFF0A0B0B,0xFF060707},
            {0xFF0F0F0F,0xFF0E0F0F,0,0,0,0,0,0,0xFF0F0F0E,0xFF121313,0,0,0,0,0,0,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF0F0F0F,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0xFF070707,0xFF0B0B0B,0,0,0,0,0,0,0xFF070707,0xFF070707,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
            {0,0,0,0,0,0,0,0,0,0,0xFF0F0F0F,0xFF121212,0xFF121212,0xFF0F0F0F,0,0,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0,0xFF121212,0xFF0B0B0B,0xFF121212,0xFF121312,0xFF0B0B0B,0xFF121212,0,0xFF070707,0xFF0C0D0D,0,0xFF0D0D0D,0xFF0D0D0C,0,0xFF0D0D0D,0xFF070707,0xFF070706,0,0,0,0,0,0,0xFF070707,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
            {0,0,0,0,0,0,0xFF0F0E0E,0xFF0F0F0E,0,0,0,0,0,0,0xFF121212,0xFF0F0F0F,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0xFF70B2FF,0,0,0,0,0,0,0,0xFF70B2FF,0xFF060707,0,0,0,0,0,0,0,0xFF070707,0,0,0,0,0,0,0xFF0B0B0B,0,0,0,0,0,0,0,0xFF060707,0,0,0,0,0,0,0,0},
    };


    // Every clickable thing is an ordinary button with our own drawing on top
    private interface Painter {
        void paint(GuiGraphicsExtractor graphics, boolean hovered);
    }

    private record Spot(AbstractWidget button, Painter painter) {}

    private final List<Spot> spots = new ArrayList<>();

    public DyeMenu() {
        super(Component.literal("vnki's Dye Animations"));
    }

    private int panelWidth() {
        return Math.min(420, width - 60);
    }

    private int left() {
        return (width - panelWidth()) / 2;
    }

    @Override
    protected void init() {
        spots.clear();
        // Added first so they get the click even when over another button
        goldButton = Button.builder(Component.empty(), b -> catchGold()).bounds(0, -60, 40, 40).build();
        goldButton.visible = false;
        goldButton.setAlpha(0);
        addRenderableWidget(goldButton);
        prize = Button.builder(Component.empty(), b -> catchPrize()).bounds(0, -40, 34, 34).build();
        prize.visible = false;
        prize.setAlpha(0); // the dye itself is drawn over it
        addRenderableWidget(prize);
        int tabWidth = panelWidth() / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            pill(left() + i * tabWidth, 22, tabWidth - 3, TABS[i], () -> tab == index ? PINK : EDGE, () -> tab = index);
        }
        if (tab == 0) settings();
        if (tab == 1 || tab == 2) completion();
        spot(width / 2 - 60, height - 29, 120, 27, this::onClose, (g, hovered) -> {
            box(g, width / 2 - 60, height - 29, 120, 27, hovered ? 0xFF34343E : CARD, hovered ? PINK : EDGE);
            g.centeredText(font, "DONE", width / 2, height - 19, WHITE);
        });
    }

    private void settings() {
        // Speed goes from 0.25x to 3x in steps of 0.05, volume from 0% to 100% in steps of 1
        slider(0, "Speed", (VnkiDyes.speed - 0.25) / 2.75,
                v -> VnkiDyes.speed = Math.round((0.25 + v * 2.75) * 20) / 20f, () -> VnkiDyes.speed + "x");
        slider(1, "Volume", VnkiDyes.volume, v -> VnkiDyes.volume = Math.round(v * 100) / 100f,
                () -> Math.round(VnkiDyes.volume * 100) + "%");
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

    // An ordinary slider does the dragging, and our card is drawn over it
    private void slider(int slot, String name, double start, java.util.function.DoubleConsumer change,
                        java.util.function.Supplier<String> value) {
        int w = panelWidth() / 2 - 3;
        int x = left() + slot % 2 * (w + 6);
        int y = 46 + slot / 2 * 34;
        AbstractSliderButton slider = new AbstractSliderButton(x + 4, y + 16, w - 8, 14, Component.empty(), start) {
            @Override
            protected void updateMessage() {
            }

            @Override
            protected void applyValue() {
                change.accept(this.value);
            }
        };
        addRenderableWidget(slider);
        spots.add(new Spot(slider, (g, hovered) -> {
            box(g, x, y, w, 31, CARD, hovered ? PINK : EDGE);
            g.text(font, name + ": " + value.get(), x + 7, y + 5, WHITE);
            // The handle moves inside the same area you drag
            int from = x + 8, length = w - 16;
            double amount = name.equals("Speed") ? (VnkiDyes.speed - 0.25) / 2.75 : VnkiDyes.volume;
            int knob = from + (int) (amount * length);
            g.fill(from, y + 21, from + length, y + 24, EDGE);
            g.fill(from, y + 21, knob, y + 24, PINK);
            g.fill(knob - 2, y + 17, knob + 2, y + 28, WHITE);
        }));
    }

    @Override
    public void removed() {
        VnkiDyes.save(); // keeps the slider settings
        super.removed();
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

    private Set<String> owned() {
        return tab == 2 ? VnkiDyes.chromatics : VnkiDyes.collected;
    }

    private void completion() {
        boolean chroma = tab == 2;
        List<String> dyes = List.copyOf(dropsOnly ? VnkiDyes.dropDyes() : VnkiDyes.allDyes());
        pill(left(), 44, 110, dropsOnly ? "No shop dyes" : "All dyes", () -> PINK, () -> {
            dropsOnly = !dropsOnly;
            page = 0;
        });

        int cols = Math.max(2, panelWidth() / 104);
        int w = panelWidth() / cols - 3;
        int rows = Math.max(1, (height - 96) / 29);
        int perPage = rows * cols;
        int pages = Math.max(1, (dyes.size() + perPage - 1) / perPage);
        page = Math.floorMod(page, pages);
        for (int i = page * perPage; i < Math.min(dyes.size(), (page + 1) * perPage); i++) {
            String name = dyes.get(i);
            int slot = i - page * perPage;
            int x = left() + slot % cols * (w + 3);
            int y = 64 + slot / cols * 29;
            // Chromatic dyes can only be caught, so clicking their cards does nothing
            Runnable click = chroma ? () -> {} : () -> VnkiDyes.setCollected(name, !VnkiDyes.collected.contains(name));
            spot(x, y, w, 26, click, (g, hovered) -> {
                boolean has = owned().contains(name);
                int rgb;
                if (chroma) {
                    // Grey until caught, then moving rainbow
                    rgb = has ? rainbow(Math.floorMod(name.hashCode(), 100) / 100f) & 0xFFFFFF : 0x666670;
                } else {
                    rgb = darken(VnkiDyes.menuColor(name), has ? 0.85f : 0.55f);
                }
                box(g, x, y, w, 26, CARD, hovered ? WHITE : 0xFF000000 | rgb);
                g.fill(x + 1, y + 1, x + w - 1, y + 25, (has ? 0x45000000 : 0x18000000) | rgb);
                g.fill(x + 1, y + 1, x + 4, y + 25, 0xFF000000 | rgb);
                g.fakeItem(VnkiDyes.headFor(name), x + 7, y + 5);
                String label = font.plainSubstrByWidth(name.replace(" Dye", ""), w - 29);
                g.text(font, label, x + 26, y + 4, has ? 0xFF000000 | rgb : GRAY);
                g.text(font, has ? "✔ Owned" : "Missing", x + 26, y + 15, has ? GREEN : GRAY);
            });
        }
        arrow(left() - 26, "<", () -> page--);
        arrow(left() + panelWidth() + 4, ">", () -> page++);
    }

    private void arrow(int x, String label, Runnable action) {
        int y = height / 2 - 17;
        spot(x, y, 22, 34, action, (g, hovered) -> {
            box(g, x, y, 22, 34, hovered ? 0xFF34343E : CARD, hovered ? PINK : EDGE);
            g.centeredText(font, label, x + 11, y + 13, WHITE);
        });
    }

    private static int darken(int rgb, float amount) {
        return (int) ((rgb >> 16 & 255) * amount) << 16 | (int) ((rgb >> 8 & 255) * amount) << 8
                | (int) ((rgb & 255) * amount);
    }

    private static int rainbow(float offset) {
        float hue = (System.currentTimeMillis() % 3000) / 3000f + offset;
        return 0xFF000000 | Mth.hsvToRgb(hue % 1f, 0.75f, 1f);
    }

    private void pill(int x, int y, int w, String label, java.util.function.IntSupplier accent, Runnable action) {
        spot(x, y, w, 18, action, (g, hovered) -> {
            box(g, x, y, w, 18, hovered ? 0xFF34343E : CARD, accent.getAsInt());
            g.centeredText(font, label, x + w / 2, y + 5, WHITE);
        });
    }

    private void spot(int x, int y, int w, int h, Runnable action, Painter painter) {
        Button button = Button.builder(Component.empty(), b -> {
            if (showStart != 0) return; // nothing is clickable during the show
            if (prize.visible && Math.abs(mouseAtX - prize.getX() - 17) < 28
                    && Math.abs(mouseAtY - prize.getY() - 17) < 28) {
                catchPrize();
                return;
            }
            if (goldButton.visible && Math.abs(mouseAtX - goldButton.getX() - 20) < 32
                    && Math.abs(mouseAtY - goldButton.getY() - 20) < 32) {
                catchGold();
                return;
            }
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
            String name = dyes.get(fall.nextInt(dyes.size()));
            ItemStack stack = VnkiDyes.headFor(name);
            float y = fallen % span - 40;
            glow(g, (int) x, (int) y, (int) (size * 8), VnkiDyes.menuColor(name));
            head(g, stack, x, y, size, angle);
        }
    }

    // The pile along the bottom, rising towards both corners
    private void cushion(GuiGraphicsExtractor g, List<String> dyes) {
        Random random = new Random(42); // same seed, so the pile stays still
        for (int column = 0; column <= width; column += 11) {
            double fromMiddle = Math.abs(column * 2.0 / width - 1);
            double top = 30 + height * 0.36 * Math.pow(fromMiddle, 3);
            for (double up = 0; up < top; up += 10) {
                float x = column + random.nextFloat() * 8 - 4;
                float y = (float) (height - up + random.nextFloat() * 6 - 3);
                head(g, VnkiDyes.headFor(dyes.get(random.nextInt(dyes.size()))), x, y,
                        1.1f + random.nextFloat() * 0.5f, random.nextFloat() * 2 - 1);
            }
        }
    }

    // Once a second there is a 2% chance for a chromatic dye to appear
    private void chromatic(GuiGraphicsExtractor g, List<String> dyes) {
        long now = System.currentTimeMillis();
        if (prizeName == null) {
            if (now - lastRoll < 1000) return;
            lastRoll = now;
            Random random = new Random();
            // 2% a second, multiplied while a gold boost is running
            int boost = now < boostEnd ? multiplier : 1;
            if (random.nextInt(1000) >= 20 * boost) return;
            prizeName = dyes.get(random.nextInt(dyes.size()));
            prizeStart = now;
        }
        float age = (now - prizeStart) / 1000f;
        float x = width * (0.5f + 0.4f * (float) Math.sin(age * 0.9 + prizeStart % 7));
        float y = -20 + age * 26;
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

    // 0.2% a second: ten times rarer than a chromatic dye
    private void golden(GuiGraphicsExtractor g) {
        long now = System.currentTimeMillis();
        if (goldStart == 0) {
            goldButton.visible = false;
            if (now - lastGoldRoll < 1000) return;
            lastGoldRoll = now;
            if (new Random().nextInt(1000) >= 2) return;
            goldStart = now;
        }
        float age = (now - goldStart) / 1000f;
        float x = width * (0.5f - 0.38f * (float) Math.sin(age * 1.1 + goldStart % 5));
        float y = -30 + age * 30;
        if (y > height + 30) {
            goldStart = 0;
            goldButton.visible = false;
            return;
        }
        goldButton.setPosition((int) x - 20, (int) y - 20);
        goldButton.visible = true;

        // Big pulsing glow: gold outside, yellow inside
        int pulse = (int) (Math.sin(age * 5) * 4);
        glow(g, (int) x, (int) y, 54 + pulse, 0xFFAA00);
        glow(g, (int) x, (int) y, 40 + pulse, 0xFFD700);
        glow(g, (int) x, (int) y, 26, 0xFFFF55);
        VnkiDyes.drawDye(g, VnkiDyes.GOLD, x, y, 3.2f, age * 2.5f);
    }

    private void catchGold() {
        if (showStart != 0 || goldStart == 0) return;
        goldStart = 0;
        goldButton.visible = false;
        long now = System.currentTimeMillis();
        int reward = new Random().nextInt(4);
        if (reward == 0) {
            // A free chromatic dye, with the usual show
            List<String> dyes = List.copyOf(VnkiDyes.allDyes());
            prizeName = dyes.get(new Random().nextInt(dyes.size()));
            goldMessage = "GOLD DYE: free chromatic!";
            catchPrize();
        } else {
            multiplier = reward == 1 ? 2 : reward == 2 ? 3 : 5;
            boostEnd = now + (multiplier == 5 ? 20_000 : 30_000);
            goldMessage = "GOLD DYE: " + multiplier + "x chromatic chance!";
            if (VnkiDyes.soundOn[3] && minecraft.player != null) {
                minecraft.player.playSound(SoundEvents.PLAYER_LEVELUP, VnkiDyes.volume, 1.5f);
            }
        }
        goldMessageEnd = now + 3500;
    }

    // The reward message and the boost countdown
    private void boostText(GuiGraphicsExtractor g) {
        long now = System.currentTimeMillis();
        g.nextStratum();
        if (now < goldMessageEnd) {
            int w = font.width(goldMessage) + 16;
            box(g, width / 2 - w / 2, 30, w, 16, 0xFF2A2208, 0xFFFFD700);
            g.centeredText(font, goldMessage, width / 2, 34, 0xFFFFD700);
        }
        if (now < boostEnd) {
            String text = multiplier + "x chromatic: " + (boostEnd - now + 999) / 1000 + "s";
            int w = font.width(text) + 16;
            box(g, width / 2 - w / 2, 49, w, 16, 0xFF2A2208, 0xFFFFAA00);
            g.centeredText(font, text, width / 2, 53, 0xFFFFFF55);
        }
    }

    private void catchPrize() {
        if (showStart != 0 || prizeName == null) return;
        showStart = System.currentTimeMillis();
        duplicate = VnkiDyes.catchChromatic(prizeName);
        prize.visible = false;
        if (VnkiDyes.soundOn[1] && minecraft.player != null) {
            minecraft.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, VnkiDyes.volume, 1.2f);
        }
    }

    // Rainbow rays, a coin-flipping head and small heads flying out past the screen
    private void show(GuiGraphicsExtractor g) {
        float t = (System.currentTimeMillis() - showStart) / 3500f;
        if (prizeName == null || t >= 1) {
            if (showStart != 0) prizeName = null;
            showStart = 0;
            return;
        }
        float cx = width / 2f, cy = height / 2f;
        float fade = t < 0.7f ? 1 : (1 - t) / 0.3f; // fades out over the last second
        g.fill(0, 0, width, height, (int) (170 * fade) << 24);
        for (int ray = 0; ray < 16; ray++) {
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().rotate(ray * 0.3927f + t * 2);
            int color = (int) (120 * fade) << 24 | Mth.hsvToRgb((ray / 16f + t * 2) % 1f, 0.8f, 1f);
            g.fill(0, -6, width, 6, color);
            g.pose().popMatrix();
        }
        for (int i = 0; i < 18; i++) {
            float a = i * 0.349f + t * 1.5f;
            float out = 0.15f + t * t * 1.3f; // speeds up and leaves the screen
            head(g, VnkiDyes.headFor(prizeName), cx + (float) Math.cos(a) * out * width * 0.6f,
                    cy + (float) Math.sin(a) * out * height * 0.6f, 1 + t * 3, a + t * 8);
        }

        // Spins fast, then settles facing you, and shrinks away at the end
        float size = 7 * Math.min(1, t * 4) * fade;
        float turn = (1 - (float) Math.pow(1 - Math.min(1, t / 0.7f), 3)) * 6 * (float) Math.PI;
        float middle = cy + (1 - fade) * 24 + (float) Math.sin(t * 12) * 4; // sinks as it fades
        glow(g, (int) cx, (int) middle, (int) (size * 11), rainbow(0) & 0xFFFFFF);
        if (!VnkiDyes.drawDye(g, prizeName, cx, middle, size * 1.2f, turn + 0.6f)) {
            g.pose().pushMatrix();
            g.pose().translate(cx, middle);
            g.pose().scale(size, size);
            g.fakeItem(VnkiDyes.headFor(prizeName), -8, -8);
            g.pose().popMatrix();
        }

        int alpha = Math.max(4, (int) (255 * fade)) << 24;
        g.centeredText(font, "CHROMATIC " + prizeName.toUpperCase() + "!", width / 2, height / 2 + 66,
                alpha | (rainbow(0) & 0xFFFFFF));
        if (duplicate) g.centeredText(font, "DUPLICATE", width / 2, height / 2 + 79, alpha | 0xAAAAAA);
    }

    // A soft glow made of see-through layers
    private static void glow(GuiGraphicsExtractor g, int x, int y, int radius, int rgb) {
        for (int layer = 3; layer >= 1; layer--) {
            int r = radius * (layer + 1) / 3, edge = r / 2;
            g.fill(x - r, y - edge, x + r, y + edge, 0x14000000 | rgb);
            g.fill(x - edge, y - r, x + edge, y + r, 0x14000000 | rgb);
        }
    }

    // Your head in the corner, turning gently from side to side
    private void myHead(GuiGraphicsExtractor g) {
        float yaw = (float) Math.sin(System.currentTimeMillis() / 900.0) * 0.5f;
        int cx = 42, cy = height - 42;
        // Drawn twice for a stronger white glow
        glow(g, cx, cy, 40, 0xFFFFFF);
        glow(g, cx, cy, 30, 0xFFFFFF);
        for (int layer = 0; layer < 2; layer++) {
            float pixel = layer == 0 ? 5f : 5.625f; // the outer layer sits slightly outside
            float side = Math.abs((float) Math.sin(yaw)), front = (float) Math.cos(yaw);
            float left = -4 * (side + front) * pixel;
            if (yaw > 0) {
                face(g, SKIN[layer * 3], cx + left, cy - 4 * pixel, side * pixel, pixel, 0.7f);
                face(g, SKIN[layer * 3 + 1], cx + left + 8 * side * pixel, cy - 4 * pixel, front * pixel, pixel, 1);
            } else {
                face(g, SKIN[layer * 3 + 1], cx + left, cy - 4 * pixel, front * pixel, pixel, 1);
                face(g, SKIN[layer * 3 + 2], cx + left + 8 * front * pixel, cy - 4 * pixel, side * pixel, pixel, 0.7f);
            }
        }
    }

    private static void face(GuiGraphicsExtractor g, int[] pixels, float x, float y, float w, float h, float shade) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(w, h);
        for (int i = 0; i < 64; i++) {
            int c = pixels[i];
            if (c == 0) continue;
            int color = (c & 0xFF000000) | (int) ((c >> 16 & 255) * shade) << 16
                    | (int) ((c >> 8 & 255) * shade) << 8 | (int) ((c & 255) * shade);
            g.fill(i % 8, i / 8, i % 8 + 1, i / 8 + 1, color);
        }
        g.pose().popMatrix();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x99101018);
        List<String> dyes = List.copyOf(VnkiDyes.allDyes());
        rain(g, dyes);
        g.nextStratum();
        cushion(g, dyes);
        g.nextStratum(); // everything after this is drawn above the dyes

        mouseAtX = mouseX;
        mouseAtY = mouseY;
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.nextStratum(); // and this covers the plain buttons
        for (Spot spot : spots) spot.painter().paint(g, spot.button().isHovered());

        box(g, left(), 3, panelWidth(), 17, CARD, EDGE);
        g.centeredText(font, title, width / 2, 8, PINK);
        boosts(g, mouseX, mouseY);
        if (tab == 1 || tab == 2) progress(g);
        if (tab == 3) achievements(g);
        myHead(g);

        // Drawn last so they sit on top of the menu
        g.nextStratum();
        if (showStart == 0) {
            chromatic(g, dyes);
            golden(g);
        } else {
            goldButton.visible = false;
        }
        show(g);
        boostText(g);
    }

    // This year's boosted dyes, at the right of the title bar
    private void boosts(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        String[] dyes = VnkiDyes.boosted();
        if (dyes == null) {
            g.text(font, "Boosts: ?", left() + panelWidth() - 52, 8, GRAY);
            return;
        }
        String hover = null;
        for (int i = 0; i < 3; i++) {
            int x = left() + panelWidth() - 96 + i * 32;
            String rate = i == 2 ? "3x" : "2x";
            g.fakeItem(VnkiDyes.headFor(dyes[i] + " Dye"), x, 3);
            g.text(font, rate, x + 17, 8, i == 2 ? 0xFFFFAA00 : GREEN);
            if (mouseX >= x && mouseX < x + 30 && mouseY >= 3 && mouseY < 20) {
                hover = dyes[i] + " Dye " + rate + " (Year " + VnkiDyes.skyblockYear() + ")";
            }
        }
        // Name of the dye you're pointing at
        if (hover != null) {
            g.nextStratum();
            int w = font.width(hover) + 10, x = left() + panelWidth() - w;
            box(g, x, 21, w, 16, 0xFF1E1E24, PINK);
            g.text(font, hover, x + 5, 25, WHITE);
        }
    }

    private void progress(GuiGraphicsExtractor g) {
        List<String> dyes = List.copyOf(dropsOnly ? VnkiDyes.dropDyes() : VnkiDyes.allDyes());
        int owned = (int) dyes.stream().filter(owned()::contains).count();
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
        int w = panelWidth() / 2 - 3, i = 0;
        for (VnkiDyes.Achievement a : VnkiDyes.ACHIEVEMENTS) {
            int x = left() + i % 2 * (w + 6), y = 46 + i / 2 * 26;
            boolean done = a.done().getAsBoolean();
            int color = colors[i++ % colors.length];
            box(g, x, y, w, 24, CARD, done ? color : EDGE);
            g.fill(x + 1, y + 1, x + 4, y + 23, color);
            g.text(font, a.name(), x + 8, y + 3, color);
            g.text(font, font.plainSubstrByWidth(a.info(), w - 22), x + 8, y + 13, GRAY);
            if (done) g.text(font, "✔", x + w - 11, y + 3, GREEN);
        }
    }
}
