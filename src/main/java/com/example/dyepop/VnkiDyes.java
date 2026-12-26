package com.example.dyepop;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
import net.minecraft.util.Mth;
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
    private static final long DELAY_MS = 300, SHOW_MS = 3000;
    private static boolean popped, dinged;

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

    // Settings, changed in the /vnkidyes menu
    static final String[] SOUND_NAMES = {"Totem", "Fanfare", "Fireworks", "Level-up"};
    static final boolean[] soundOn = {true, true, true, true};
    static float speed = 1f, volume = 1f;
    private static boolean openMenu;
    private static final Path CONFIG =
            FabricLoader.getInstance().getConfigDir().resolve("vnkidyes.properties");

    // Dyes from fire sales or the tailor shop, left out of the "drops only" list
    static final Set<String> SHOP_DYES = Stream.of(("Aurora,Black Ice,Black Opal,Dusk,Forest,Frog,Hellebore,Jerry,"
            + "Kingfisher,Lava,Lucky,Marine,Oasis,Ocean,Pastel Sky,Portal,Red Tulip,Rose,Snowflake,"
            + "Spooky,Sunflower,Sunset,Warden").split(",")).map(n -> n + " Dye").collect(Collectors.toSet());
    static final Set<String> collected = new TreeSet<>();
    static boolean fireworks = true;
    static final Set<String> chromatics = new TreeSet<>();
    static boolean dupeDye, dupeChromatic;
    private static final Map<String, Long> lastDrop = new HashMap<>();

    // NotEnoughUpdates item files, only used for the dye head skins
    private static final String ITEM_URL =
            "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/%s.json";
    private static final Pattern TEXTURE = Pattern.compile("Value:\\s*\"([A-Za-z0-9+/=]+)\"");
    private static final Map<String, String> skins = new ConcurrentHashMap<>();
    private static final Map<String, ItemStack> heads = new HashMap<>();

    private static String banner;
    private static long bannerStart;
    private static int launched, ticks;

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
        fetchSkins();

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
            // Once a second, tick off any dye sitting in your inventory
            if (++ticks % 20 == 0 && mc.player != null) {
                Set<String> all = allDyes();
                for (ItemStack stack : mc.player.getInventory().getNonEquipmentItems()) {
                    String name = stack.getHoverName().getString().replaceAll("§.", "").trim();
                    if (stack.is(Items.PLAYER_HEAD) && all.contains(name) && !collected.contains(name)) setCollected(name, true);
                }
            }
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

    static Set<String> allDyes() {
        Set<String> all = new TreeSet<>(COLORS.keySet());
        all.addAll(SHOP_DYES);
        return all;
    }

    static Set<String> dropDyes() {
        Set<String> drops = allDyes();
        drops.removeAll(SHOP_DYES);
        return drops;
    }

    record Achievement(String name, String info, BooleanSupplier done) {}

    static final List<Achievement> ACHIEVEMENTS = List.of(
            new Achievement("First Dye", "Get your first dye", () -> !collected.isEmpty()),
            new Achievement("Fraudulence", "Buy the Chocolate Dye", () -> collected.contains("Chocolate Dye")),
            new Achievement("Collector", "Collect 10 dyes", () -> collected.size() >= 10),
            new Achievement("Drop Hunter", "Every non-shop dye", () -> collected.containsAll(dropDyes())),
            new Achievement("Completionist", "Every single dye", () -> collected.containsAll(allDyes())),
            new Achievement("Seeing Double", "Drop a duplicate dye", () -> dupeDye),
            new Achievement("Shiny!", "Catch 1 chromatic", () -> !chromatics.isEmpty()),
            new Achievement("Prism", "Catch 10 chromatics", () -> chromatics.size() >= 10),
            new Achievement("Spectrum", "All non-shop chromas", () -> chromatics.containsAll(dropDyes())),
            new Achievement("Full Rainbow", "Every chromatic", () -> chromatics.containsAll(allDyes())),
            new Achievement("Double Rainbow", "Catch a duplicate", () -> dupeChromatic));

    static void setCollected(String name, boolean owned) {
        change(() -> {
            if (owned) collected.add(name);
            else collected.remove(name);
        });
    }

    // A real drop from chat: tick it off, and notice duplicates
    private static void drop(String name) {
        long now = System.currentTimeMillis();
        Long last = lastDrop.put(name, now);
        if (last != null && now - last < 10_000) return; // two messages, one drop
        change(() -> {
            if (!collected.add(name) && !name.equals("Chocolate Dye")) dupeDye = true;
        });
        show(name);
    }

    // Returns true if you already had this chromatic dye
    static boolean catchChromatic(String name) {
        boolean dupe = chromatics.contains(name);
        change(() -> {
            if (!chromatics.add(name)) dupeChromatic = true;
        });
        return dupe;
    }

    // Saves, and shows a banner for anything newly unlocked
    private static void change(Runnable update) {
        List<Achievement> locked = ACHIEVEMENTS.stream().filter(a -> !a.done().getAsBoolean()).toList();
        update.run();
        save();
        for (Achievement a : locked) {
            if (a.done().getAsBoolean()) {
                banner = "Achievement unlocked: " + a.name();
                bannerStart = System.currentTimeMillis();
            }
        }
    }

    // Downloads each dye's head skin in the background
    private static void fetchSkins() {
        HttpClient client = HttpClient.newHttpClient();
        for (String name : allDyes()) {
            // "Nadeshiko Dye" is DYE_NADESHIKO
            String id = "DYE_" + name.replace(" Dye", "").replace(' ', '_').toUpperCase(Locale.ROOT);
            // Tentacle is the odd one out
            if (name.equals("Tentacle Dye")) id = "TENTACLE_DYE";
            String file = id;
            HttpRequest request = HttpRequest.newBuilder(URI.create(String.format(ITEM_URL, file)))
                    .header("User-Agent", "VnkiDyes")
                    .timeout(Duration.ofSeconds(20))
                    .build();
            client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                    .thenAccept(response -> {
                        if (response.statusCode() != 200) {
                            System.err.println("[VnkiDyes] No head file for " + file + ": " + response.statusCode());
                            return;
                        }
                        JsonObject item = JsonParser.parseString(response.body()).getAsJsonObject();
                        Matcher m = TEXTURE.matcher(item.get("nbttag").getAsString());
                        if (m.find()) skins.put(name, m.group(1));
                        else System.err.println("[VnkiDyes] No skin in head file for " + file);
                    })
                    .exceptionally(error -> {
                        System.err.println("[VnkiDyes] Could not load head for " + file + ": " + error);
                        return null;
                    });
        }
    }

    private static void load() {
        if (!Files.exists(CONFIG)) return;
        Properties p = new Properties();
        try (var in = Files.newInputStream(CONFIG)) {
            p.load(in);
            speed = Math.clamp(Float.parseFloat(p.getProperty("speed", "1")), 0.5f, 2f);
            fireworks = Boolean.parseBoolean(p.getProperty("fireworks", "true"));
            for (String name : p.getProperty("collected", "").split(",")) {
                if (!name.isEmpty()) collected.add(name);
            }
            for (String name : p.getProperty("chromatics", "").split(",")) {
                if (!name.isEmpty()) chromatics.add(name);
            }
            dupeDye = Boolean.parseBoolean(p.getProperty("dupeDye", "false"));
            dupeChromatic = Boolean.parseBoolean(p.getProperty("dupeChromatic", "false"));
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
        p.setProperty("fireworks", String.valueOf(fireworks));
        p.setProperty("collected", String.join(",", collected));
        p.setProperty("chromatics", String.join(",", chromatics));
        p.setProperty("dupeDye", String.valueOf(dupeDye));
        p.setProperty("dupeChromatic", String.valueOf(dupeChromatic));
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
            if (m.group(1).equals(Minecraft.getInstance().getUser().getName())) {
                drop(m.group(2));
            }
            return;
        }
        m = RARE_DROP.matcher(text);
        if (m.find()) {
            drop(m.group(1));
        }
    }

    private static void show(String name) {
        long now = System.currentTimeMillis();
        // Ignore a second message for the same drop
        if (name.equals(dyeName) && now - startTime < 10_000) return;
        dyeName = name;
        startTime = now;
        popped = dinged = false;
        launched = 0;
    }

    // Your own item if you have it, otherwise the dye head from Hypixel's item list
    private static ItemStack icon(Minecraft mc) {
        if (mc.player != null) {
            for (ItemStack stack : mc.player.getInventory().getNonEquipmentItems()) {
                if (stack.getHoverName().getString().contains(dyeName)) return stack;
            }
        }
        return headFor(dyeName);
    }

    // The dye's custom head, or a magenta dye if its skin hasn't loaded
    static ItemStack headFor(String name) {
        String value = skins.get(name);
        if (value != null) return heads.computeIfAbsent(name, n -> head(value));
        return new ItemStack(BuiltInRegistries.ITEM.getValue(
                Identifier.withDefaultNamespace("magenta_dye")));
    }

    // Color used by the menu; animated dyes have no single color, so they cycle
    static int menuColor(String name) {
        Integer rgb = COLORS.get(name);
        if (rgb == null) {
            float hue = (System.currentTimeMillis() % 4000) / 4000f + Math.floorMod(name.hashCode(), 100) / 100f;
            return Mth.hsvToRgb(hue % 1f, 0.7f, 1f) & 0xFFFFFF;
        }
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        // Lighten dark dyes so they stay readable
        if (r * 3 + g * 6 + b < 900) {
            r = (r + 255) / 2;
            g = (g + 255) / 2;
            b = (b + 255) / 2;
        }
        return r << 16 | g << 8 | b;
    }

    private static ItemStack head(String value) {
        GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(value.getBytes()), "dye",
                new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value))));
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
        return stack;
    }

    // A firework explosion in the world, somewhere around you
    private static void worldFirework(Minecraft mc, int rgb) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double angle = Math.toRadians(mc.player.getYRot() + random.nextDouble(-60, 60));
        double distance = random.nextDouble(5, 9);
        double x = mc.player.getX() - Math.sin(angle) * distance;
        double y = mc.player.getY() + random.nextDouble(2, 5);
        double z = mc.player.getZ() + Math.cos(angle) * distance;
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        for (int i = 0; i < 90; i++) {
            double dx = random.nextGaussian(), dy = random.nextGaussian(), dz = random.nextGaussian();
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz) * 3;
            if (mc.particleEngine.createParticle(ParticleTypes.FIREWORK, x, y, z,
                    dx / length, dy / length, dz / length) instanceof SingleQuadParticle particle) {
                particle.setColor(r, g, b);
            }
        }
        sound(mc, 2, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f);
    }

    // Flat fireworks drawn straight onto the screen
    private static void screenFireworks(GuiGraphicsExtractor graphics, long age, int rgb) {
        for (int burst = 0; burst < 10; burst++) {
            long t = age - burst * 220L;
            if (t < 0 || t > 900) continue;
            Random random = new Random(startTime + burst);
            // Alternate left and right so the middle stays clear
            double cx = graphics.guiWidth() * ((burst % 2 == 0 ? 0.08 : 0.67) + random.nextDouble() * 0.25);
            double cy = graphics.guiHeight() * (0.15 + random.nextDouble() * 0.6);
            float f = t / 900f;
            double radius = graphics.guiHeight() * 0.18 * (1 - Math.pow(1 - f, 3));
            int alpha = Math.max(4, (int) (255 * (1 - f)));
            int color = alpha << 24 | (burst % 3 == 2 ? 0xFFFFFF : rgb);
            for (int i = 0; i < 32; i++) {
                double a = i * Math.PI / 16;
                double reach = i % 2 == 0 ? radius : radius * 0.6;
                int x = (int) (cx + Math.cos(a) * reach);
                int y = (int) (cy + Math.sin(a) * reach + 25 * f * f);
                graphics.fill(x, y, x + 2, y + 2, color);
            }
        }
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
        if (banner != null && System.currentTimeMillis() - bannerStart < 4000) {
            graphics.centeredText(Minecraft.getInstance().font, banner, graphics.guiWidth() / 2, 8, 0xFFFFD700);
        }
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
        int rgb = COLORS.getOrDefault(dyeName, 0xFFFFFF);
        if (fireworks && launched < 6 && age >= launched * 400L) {
            launched++;
            worldFirework(mc, launched % 3 == 0 ? 0xFFFFFF : rgb);
        }
        if (!dinged && age >= 2200) {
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

        if (fireworks) screenFireworks(graphics, age, COLORS.getOrDefault(dyeName, 0xFFFFFF));
        flyingDye(graphics, mc, age / (float) SHOW_MS); // after the rows, so it's in front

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
