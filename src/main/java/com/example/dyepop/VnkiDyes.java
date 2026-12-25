package com.example.dyepop;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

public class VnkiDyes implements ClientModInitializer {
    // Anchored to the start, so someone typing this in chat won't trigger it
    private static final Pattern ANNOUNCE = Pattern.compile(
            "^WOW! (?:\\[[^\\]]+\\] )?(\\w+) found (?:an? )?(.+? Dye)");
    private static final Pattern RARE_DROP = Pattern.compile(
            "^(?:VERY |CRAZY )?RARE DROP! \\(?(.+? Dye)");

    // Short wait so the dye can reach your inventory; the totem animation lasts 2 seconds
    private static final long DELAY_MS = 300, SHOW_MS = 2000;
    private static boolean popped, twinkled, dinged;

    // Hex colors from the Hypixel SkyBlock wiki
    private static final Map<String, Integer> COLORS = Map.ofEntries(
            Map.entry("Aquamarine Dye", 0x7FFFD4),
            Map.entry("Archfiend Dye", 0xB80036),
            Map.entry("Bingo Blue Dye", 0x002FA7),
            Map.entry("Bone Dye", 0xE3DAC9),
            Map.entry("Brass Dye", 0xB87333),
            Map.entry("Brick Red Dye", 0xCB4154),
            Map.entry("Byzantium Dye", 0x702963),
            Map.entry("Carmine Dye", 0x960018),
            Map.entry("Celadon Dye", 0xACE1AF),
            Map.entry("Celeste Dye", 0xB2FFFF),
            Map.entry("Chocolate Dye", 0x7B3F00),
            Map.entry("Cyclamen Dye", 0xF56FA1),
            Map.entry("Dark Purple Dye", 0x301934),
            Map.entry("Dung Dye", 0x4F2A2A),
            Map.entry("Emerald Dye", 0x50C878),
            Map.entry("Flame Dye", 0xE25822),
            Map.entry("Fossil Dye", 0x866F12),
            Map.entry("Frostbitten Dye", 0x09D8EB),
            Map.entry("Holly Dye", 0x3C6746),
            Map.entry("Iceberg Dye", 0x71A6D2),
            Map.entry("Jade Dye", 0x00A86B),
            Map.entry("Livid Dye", 0xCEB7AA),
            Map.entry("Mango Dye", 0xFDBE02),
            Map.entry("Matcha Dye", 0x74A12E),
            Map.entry("Midnight Dye", 0x50216C),
            Map.entry("Mocha Dye", 0x967969),
            Map.entry("Mythological Dye", 0x6F6F0C),
            Map.entry("Nadeshiko Dye", 0xF6ADC6),
            Map.entry("Necron Dye", 0xE7413C),
            Map.entry("Nyanza Dye", 0xE9FFDB),
            Map.entry("Pearlescent Dye", 0x115555),
            Map.entry("Pelt Dye", 0x50414C),
            Map.entry("Periwinkle Dye", 0xCCCCFF),
            Map.entry("Pure Black Dye", 0x000000),
            Map.entry("Pure Blue Dye", 0x0013FF),
            Map.entry("Pure White Dye", 0xFFFFFF),
            Map.entry("Pure Yellow Dye", 0xFFF700),
            Map.entry("Sangria Dye", 0xD40808),
            Map.entry("Secret Dye", 0x7D7D7D),
            Map.entry("Tentacle Dye", 0x324D6C),
            Map.entry("Treasure Dye", 0xFCD12A),
            Map.entry("Wild Strawberry Dye", 0xFF43A4));

    // Community-run list of lowest Buy It Now prices, keyed by item ID
    private static final String PRICE_URL = "https://moulberry.codes/lowestbin.json";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private static volatile JsonObject prices;
    private static long pricesFetched;

    // Settings, changed in the /vnkidyes menu
    static final String[] SOUND_NAMES = {"Totem", "Fanfare", "Twinkle", "Level-up"};
    static final boolean[] soundOn = {true, true, true, true};
    static float speed = 1f, volume = 1f;
    private static boolean openMenu;
    private static final Path CONFIG =
            FabricLoader.getInstance().getConfigDir().resolve("vnkidyes.properties");

    private static String dyeName;
    private static long startTime;

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onMessage(message.getString().replaceAll("§.", "").trim());
        });

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("vnkidyes", "popup"), VnkiDyes::render);

        load();
        fetchPrices(); // load early so the price is ready for your first drop

        // /vnkidyes opens the menu; /dyetest previews the animation
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
            dispatcher.register(ClientCommands.literal("vnkidyes").executes(ctx -> {
                openMenu = true;
                return 1;
            }));
            dispatcher.register(ClientCommands.literal("dyetest").executes(ctx -> {
                preview();
                return 1;
            }));
        });

        // Opened a tick later, so closing the chat doesn't close the menu too
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (openMenu) {
                openMenu = false;
                mc.gui.setScreen(new DyeMenu());
            }
        });
    }

    // A random dye each time, so you can check the colors
    static void preview() {
        var names = COLORS.keySet().toArray(new String[0]);
        dyeName = null;
        show(names[ThreadLocalRandom.current().nextInt(names.length)]);
    }

    private static void load() {
        if (!Files.exists(CONFIG)) return;
        Properties p = new Properties();
        try (var in = Files.newInputStream(CONFIG)) {
            p.load(in);
            speed = Math.clamp(Float.parseFloat(p.getProperty("speed", "1")), 0.5f, 2f);
            volume = Math.clamp(Float.parseFloat(p.getProperty("volume", "1")), 0f, 1f);
            for (int i = 0; i < soundOn.length; i++) {
                soundOn[i] = Boolean.parseBoolean(p.getProperty("sound" + i, "true"));
            }
        } catch (IOException | NumberFormatException e) {
            System.err.println("[VnkiDyes] Could not read settings: " + e);
        }
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("speed", String.valueOf(speed));
        p.setProperty("volume", String.valueOf(volume));
        for (int i = 0; i < soundOn.length; i++) p.setProperty("sound" + i, String.valueOf(soundOn[i]));
        try (var out = Files.newOutputStream(CONFIG)) {
            p.store(out, "vnki's dye animations");
        } catch (IOException e) {
            System.err.println("[VnkiDyes] Could not save settings: " + e);
        }
    }

    private static void onMessage(String text) {
        Matcher m = ANNOUNCE.matcher(text);
        if (m.find()) {
            // Only your own drops, not everyone in the lobby
            if (m.group(1).equals(Minecraft.getInstance().getUser().getName())) show(m.group(2));
            return;
        }
        m = RARE_DROP.matcher(text);
        if (m.find()) show(m.group(1));
    }

    private static void show(String name) {
        long now = System.currentTimeMillis();
        // Ignore a second message for the same drop
        if (name.equals(dyeName) && now - startTime < 10_000) return;
        dyeName = name;
        startTime = now;
        popped = twinkled = dinged = false;
        fetchPrices();
    }

    // Runs in the background so the game never freezes; refreshes every 5 minutes at most
    private static void fetchPrices() {
        long now = System.currentTimeMillis();
        if (now - pricesFetched < 300_000) return;
        pricesFetched = now;

        HttpRequest request = HttpRequest.newBuilder(URI.create(PRICE_URL))
                .header("User-Agent", "VnkiDyes")
                .timeout(Duration.ofSeconds(10))
                .build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenAccept(response -> {
                    if (response.statusCode() == 200) {
                        prices = JsonParser.parseString(response.body()).getAsJsonObject();
                    } else {
                        System.err.println("[VnkiDyes] Price lookup returned " + response.statusCode());
                    }
                })
                .exceptionally(error -> {
                    System.err.println("[VnkiDyes] Price lookup failed: " + error);
                    return null;
                });
    }

    private static String priceText() {
        // "Nadeshiko Dye" is DYE_NADESHIKO
        String id = "DYE_" + dyeName.replace(" Dye", "").replace(' ', '_').toUpperCase(Locale.ROOT);
        JsonObject list = prices;
        if (list == null || !list.has(id)) return "Price unavailable";
        return String.format(Locale.US, "Lowest BIN: %,d coins", list.get(id).getAsLong());
    }

    // Uses the real dye from your inventory if it's there, otherwise a magenta dye
    private static ItemStack icon(Minecraft mc) {
        if (mc.player != null) {
            for (ItemStack stack : mc.player.getInventory().getNonEquipmentItems()) {
                if (stack.getHoverName().getString().contains(dyeName)) return stack;
            }
        }
        return new ItemStack(BuiltInRegistries.ITEM.getValue(
                Identifier.withDefaultNamespace("magenta_dye")));
    }

    private static void sound(Minecraft mc, int index, SoundEvent event, float pitch) {
        if (soundOn[index] && volume > 0) mc.player.playSound(event, volume, pitch);
    }

    private static void pop(Minecraft mc) {
        sound(mc, 0, SoundEvents.TOTEM_USE, 1.0f);
        sound(mc, 1, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f);
        burst(mc, COLORS.getOrDefault(dyeName, 0xFFFFFF));
    }

    // Same motion curve as the totem, drawn here so the speed can be changed
    private static void flyingDye(GuiGraphicsExtractor graphics, Minecraft mc, float f) {
        float a = f * f, b = a * f;
        float q = (float) ((10.25f * b * a - 24.95f * a * a + 25.5f * b - 13.8f * a + 4f * f) * Math.PI);
        float swing = (float) Math.sin(q);
        float size = (Math.max(0f, swing) + 0.1f) * graphics.guiHeight() * 0.4f / 16f;
        float spin = (float) Math.toRadians(900 * Math.abs(swing));
        float flip = Math.max(0.05f, Math.abs((float) Math.cos(spin)));

        graphics.pose().pushMatrix();
        graphics.pose().translate(graphics.guiWidth() / 2f,
                graphics.guiHeight() * (0.45f + 0.2f * (1f - swing)));
        graphics.pose().rotate((float) Math.toRadians(6 * Math.cos(f * 8)));
        graphics.pose().scale(size * flip, size);
        graphics.fakeItem(icon(mc), -8, -8);
        graphics.pose().popMatrix();
    }

    // Totem particles, recolored to match the dye
    private static void burst(Minecraft mc, int rgb) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        for (int i = 0; i < 200; i++) {
            double vx = random.nextDouble(-0.6, 0.6);
            double vy = random.nextDouble(-0.4, 0.8);
            double vz = random.nextDouble(-0.6, 0.6);
            if (mc.particleEngine.createParticle(ParticleTypes.TOTEM_OF_UNDYING,
                    mc.player.getX() + vx / 2, mc.player.getY() + 1, mc.player.getZ() + vz / 2,
                    vx, vy, vz) instanceof SingleQuadParticle particle) {
                particle.setColor(r, g, b);
            }
        }
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (dyeName == null) return;
        // "age" runs faster or slower depending on the speed setting
        long real = System.currentTimeMillis() - startTime - DELAY_MS;
        long age = real < 0 ? -1 : (long) (real * speed);
        Minecraft mc = Minecraft.getInstance();
        if (age < 0 || age > SHOW_MS || mc.player == null) return;

        if (!popped) {
            popped = true;
            pop(mc);
        }
        if (!twinkled && age >= 700) {
            twinkled = true;
            sound(mc, 2, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0f);
        }
        if (!dinged && age >= 1500) {
            dinged = true;
            sound(mc, 3, SoundEvents.PLAYER_LEVELUP, 1.2f);
        }
        // Fade in and out, roughly 40% opacity at most
        float fade = Math.min(1f, Math.min(age, SHOW_MS - age) / 250f);
        int alpha = Math.max(4, (int) (105 * fade));
        int color = alpha << 24 | COLORS.getOrDefault(dyeName, 0xFFFFFF);

        int height = graphics.guiHeight();
        float scroll = age * 0.03f;
        row(graphics, mc, color, (int) (height * 0.12f), -scroll); // top moves left
        row(graphics, mc, color, (int) (height * 0.72f), scroll);  // bottom moves right

        flyingDye(graphics, mc, age / (float) SHOW_MS); // after the rows, so it's in front

        // Price under the flying dye
        graphics.centeredText(mc.font, priceText(),
                graphics.guiWidth() / 2, (int) (height * 0.65f), 0xFFFFAA00);
    }

    private static void row(GuiGraphicsExtractor graphics, Minecraft mc, int color, int y, float shift) {
        String text = dyeName.toUpperCase() + "!   ";
        float scale = 6f;
        float width = mc.font.width(text);

        graphics.pose().pushMatrix();
        graphics.pose().translate(0, y);
        graphics.pose().scale(scale, scale);
        // Start just off the left edge and repeat across the screen
        float first = ((shift % width) + width) % width - width;
        for (float x = first; x < graphics.guiWidth() / scale; x += width) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, 0);
            graphics.text(mc.font, text, 0, 0, color);
            graphics.pose().popMatrix();
        }
        graphics.pose().popMatrix();
    }
}
