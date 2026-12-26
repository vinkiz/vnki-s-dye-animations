package com.example.dyepop;

import net.minecraft.network.chat.Component;
import com.mojang.brigadier.arguments.StringArgumentType;
import org.joml.Matrix3x2f;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletableFuture;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import com.mojang.blaze3d.platform.NativeImage;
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
    private static final long DELAY_MS = 300, SHOW_MS = 5000;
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
    // Bought with chocolate, bingo points or bits, so they never drop either
    private static final Set<String> BOUGHT_DYES =
            Set.of("Chocolate Dye", "Bingo Blue Dye", "Pure White Dye", "Pure Black Dye");

    // Only dyes you can actually drop get the drop animation
    private static Set<String> animatedDyes() {
        Set<String> dyes = dropDyes();
        dyes.removeAll(BOUGHT_DYES);
        return dyes;
    }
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
            // /dyetest necron, /dyetest wild strawberry, /dyetest random
            dispatcher.register(ClientCommands.literal("dyetest")
                    .executes(ctx -> {
                        preview();
                        return 1;
                    })
                    .then(ClientCommands.argument("dye", StringArgumentType.greedyString())
                            .suggests((ctx, builder) -> {
                                String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
                                Stream.concat(Stream.of("random"), animatedDyes().stream().map(VnkiDyes::shortName))
                                        .filter(option -> option.startsWith(typed))
                                        .forEach(builder::suggest);
                                return builder.buildFuture();
                            })
                            .executes(ctx -> {
                                String wanted = shortName(StringArgumentType.getString(ctx, "dye"));
                                if (wanted.equals("random")) {
                                    preview();
                                    return 1;
                                }
                                for (String name : animatedDyes()) {
                                    if (shortName(name).equals(wanted)) {
                                        dyeName = null;
                                        show(name);
                                        return 1;
                                    }
                                }
                                ctx.getSource().sendError(Component.literal("No drop dye called " + wanted));
                                return 0;
                            })));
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

    // "Wild Strawberry Dye" and "wild_strawberry" both become "wild strawberry"
    private static String shortName(String name) {
        return name.toLowerCase(Locale.ROOT).replace('_', ' ').replaceAll(" dye$", "").trim();
    }

    // Vincent's picks by SkyBlock year: two 2x dyes, then the 3x dye (from the Hypixel SkyBlock Wiki)
    private static final Map<Integer, String[]> BOOSTS = Map.of(
            534, new String[] {"Brass", "Emerald", "Frostbitten"},
            535, new String[] {"Aquamarine", "Celeste", "Matcha"},
            536, new String[] {"Pelt", "Wild Strawberry", "Archfiend"},
            538, new String[] {"Dung", "Pearlescent", "Carmine"},
            539, new String[] {"Celadon", "Flame", "Secret"},
            540, new String[] {"Archfiend", "Jade", "Periwinkle"},
            541, new String[] {"Bone", "Dark Purple", "Celadon"});

    // SkyBlock started on 11 June 2019 and a SkyBlock year lasts 124 real hours
    static int skyblockYear() {
        return (int) ((System.currentTimeMillis() / 1000 - 1560275700L) / 446400) + 1;
    }

    // The three boosted dyes this year, or null if the mod has no data for it
    static String[] boosted() {
        return BOOSTS.get(skyblockYear());
    }

    // A random dye each time, so you can check the colors
    static void preview() {
        var names = COLORS.keySet().stream().filter(n -> !BOUGHT_DYES.contains(n)).toArray(String[]::new);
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
        if (animatedDyes().contains(name)) show(name); // bought dyes aren't drops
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

    private static final Path HEAD_CACHE =
            FabricLoader.getInstance().getConfigDir().resolve("vnkidyes-heads.properties");
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    // Head pixels for the big animation: front, right, left, back, top, then the outer layer
    private static final Map<String, int[][]> faces = new ConcurrentHashMap<>();
    private static final int[][] FACE_AT = {{8, 8}, {0, 8}, {16, 8}, {24, 8}, {8, 0}};

    // Loads every dye head, using the saved copy when there is one
    private static void fetchSkins() {
        Properties saved = new Properties();
        if (Files.exists(HEAD_CACHE)) {
            try (var in = Files.newInputStream(HEAD_CACHE)) {
                saved.load(in);
            } catch (IOException e) {
                System.err.println("[VnkiDyes] Could not read saved heads: " + e);
            }
        }
        int delay = 0;
        for (String name : allDyes()) {
            String value = saved.getProperty(name);
            if (value != null) {
                skins.put(name, value);
                later(delay, () -> fetchPixels(name, value, 1));
            } else {
                later(delay, () -> fetchHead(name, 1));
            }
            delay += 100; // spread out, so the servers don't turn us away
        }
    }

    private static void later(long millis, Runnable task) {
        CompletableFuture.delayedExecutor(millis, TimeUnit.MILLISECONDS).execute(task);
    }

    private static <T> CompletableFuture<HttpResponse<T>> get(String url, HttpResponse.BodyHandler<T> body) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "VnkiDyes")
                .timeout(Duration.ofSeconds(20))
                .build();
        return CLIENT.sendAsync(request, body).thenApply(response -> {
            if (response.statusCode() != 200) throw new IllegalStateException("status " + response.statusCode());
            return response;
        });
    }

    private static void fetchHead(String name, int attempt) {
        // "Nadeshiko Dye" is DYE_NADESHIKO, with two exceptions
        String id = switch (name) {
            case "Tentacle Dye" -> "TENTACLE_DYE";
            case "Brass Dye" -> "DYE_COPPER"; // Brass was renamed from Copper
            default -> "DYE_" + name.replace(" Dye", "").replace(' ', '_').toUpperCase(Locale.ROOT);
        };
        get(String.format(ITEM_URL, id), HttpResponse.BodyHandlers.ofString())
                .thenAccept(response -> {
                    JsonObject item = JsonParser.parseString(response.body()).getAsJsonObject();
                    Matcher m = TEXTURE.matcher(item.get("nbttag").getAsString());
                    if (!m.find()) throw new IllegalStateException("no skin in item file");
                    skins.put(name, m.group(1));
                    saveHeads();
                    fetchPixels(name, m.group(1), 1);
                })
                .exceptionally(error -> {
                    if (attempt < 5) later(attempt * 4000L, () -> fetchHead(name, attempt + 1));
                    else System.err.println("[VnkiDyes] Gave up on the head for " + id + ": " + error);
                    return null;
                });
    }

    private static synchronized void saveHeads() {
        Properties p = new Properties();
        p.putAll(skins);
        try (var out = Files.newOutputStream(HEAD_CACHE)) {
            p.store(out, "vnki's dye heads");
        } catch (IOException e) {
            System.err.println("[VnkiDyes] Could not save heads: " + e);
        }
    }

    // Downloads the skin picture itself, so it can be drawn sharp at any size
    private static void fetchPixels(String name, String value, int attempt) {
        String json = new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
        String url = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures")
                .getAsJsonObject("SKIN").get("url").getAsString().replace("http://", "https://");
        get(url, HttpResponse.BodyHandlers.ofByteArray())
                .thenAccept(response -> {
                    try (NativeImage image = NativeImage.read(response.body())) {
                        int[][] result = new int[10][64];
                        for (int face = 0; face < 10; face++) {
                            int x = FACE_AT[face % 5][0] + (face < 5 ? 0 : 32), y = FACE_AT[face % 5][1];
                            for (int i = 0; i < 64; i++) result[face][i] = image.getPixel(x + i % 8, y + i / 8);
                        }
                        faces.put(name, result);
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .exceptionally(error -> {
                    if (attempt < 5) later(attempt * 4000L, () -> fetchPixels(name, value, attempt + 1));
                    else System.err.println("[VnkiDyes] Gave up on the skin for " + name + ": " + error);
                    return null;
                });
    }

    // Each face: top-left corner, direction across, direction down, direction it points
    private static final float[][][] CUBE = {
            {{-4, -4, 4}, {1, 0, 0}, {0, 1, 0}, {0, 0, 1}},
            {{-4, -4, -4}, {0, 0, 1}, {0, 1, 0}, {-1, 0, 0}},
            {{4, -4, 4}, {0, 0, -1}, {0, 1, 0}, {1, 0, 0}},
            {{4, -4, -4}, {-1, 0, 0}, {0, 1, 0}, {0, 0, -1}},
            {{-4, -4, -4}, {1, 0, 0}, {0, 0, 1}, {0, -1, 0}}};
    private static final float TILT = 0.45f;

    // A real 3D head made of flat squares, so it never gets blurry or blocky when big
    static boolean drawDye(GuiGraphicsExtractor graphics, String name, float cx, float cy, float pixel, float yaw) {
        int[][] data = faces.get(name);
        if (data == null || pixel <= 0.05f) return data != null;
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        float tc = (float) Math.cos(TILT), ts = (float) Math.sin(TILT);
        for (int layer = 0; layer < 2; layer++) {
            float size = pixel * (layer == 0 ? 1 : 1.125f);
            for (int face = 0; face < 5; face++) {
                float[] o = CUBE[face][0], u = CUBE[face][1], v = CUBE[face][2], n = CUBE[face][3];
                // Skip faces pointing away from you
                if (-n[1] * ts + (-n[0] * sin + n[2] * cos) * tc <= 0.001f) continue;
                float[] p = project(o, cos, sin, tc, ts), a = project(u, cos, sin, tc, ts),
                        b = project(v, cos, sin, tc, ts);
                float shade = face == 4 ? 1f : face == 0 ? 0.92f : 0.75f;
                graphics.pose().pushMatrix();
                graphics.pose().translate(cx + p[0] * size, cy + p[1] * size);
                graphics.pose().mul(new Matrix3x2f(a[0] * size, a[1] * size, b[0] * size, b[1] * size, 0, 0));
                int[] pixels = data[layer * 5 + face];
                for (int i = 0; i < 64; i++) {
                    int c = pixels[i];
                    if (c >>> 24 == 0) continue;
                    int color = (c & 0xFF000000) | (int) ((c >> 16 & 255) * shade) << 16
                            | (int) ((c >> 8 & 255) * shade) << 8 | (int) ((c & 255) * shade);
                    graphics.fill(i % 8, i / 8, i % 8 + 1, i / 8 + 1, color);
                }
                graphics.pose().popMatrix();
            }
        }
        return true;
    }

    static final String GOLD = "Gold Dye";

    static {
        int[] shades = {0xFFFFD700, 0xFFFFC21A, 0xFFFFE55C, 0xFFE6A800, 0xFFFFF3A0};
        int[][] gold = new int[10][64]; // the outer layer stays empty
        Random random = new Random(7);
        for (int face = 0; face < 5; face++) {
            for (int i = 0; i < 64; i++) {
                boolean edge = i < 8 || i >= 56 || i % 8 == 0 || i % 8 == 7;
                gold[face][i] = edge ? 0xFFB8860B : shades[random.nextInt(shades.length)];
            }
        }
        faces.put(GOLD, gold);
    }

    private static float[] project(float[] point, float cos, float sin, float tc, float ts) {
        float x = point[0] * cos + point[2] * sin;
        float z = -point[0] * sin + point[2] * cos;
        return new float[] {x, point[1] * tc + z * ts};
    }

    // Gold coins tumbling down from the top of the screen
    private static void coins(GuiGraphicsExtractor graphics, long age) {
        for (int i = 0; i < 110; i++) {
            Random random = new Random(startTime + i * 977L);
            random.nextInt();
            long t = age - random.nextInt(1800);
            if (t < 0) continue;
            float seconds = t / 1000f;
            float x = random.nextFloat() * graphics.guiWidth();
            float y = -10 + seconds * (60 + random.nextFloat() * 70) + seconds * seconds * 60;
            if (y > graphics.guiHeight() + 10) continue;
            float width = Math.max(0.15f, Math.abs((float) Math.cos(seconds * 7 + i))); // spinning
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y);
            graphics.pose().scale(width * 1.8f, 1.8f);
            // Yellow glow in three see-through layers
            for (int r = 11; r >= 7; r -= 2) {
                graphics.fill(-r, -r / 2, r, r / 2, 0x1CFFEE33);
                graphics.fill(-r / 2, -r, r / 2, r, 0x1CFFEE33);
            }
            graphics.fill(-3, -5, 3, 5, 0xFFB8860B);
            graphics.fill(-5, -3, 5, 3, 0xFFB8860B);
            graphics.fill(-3, -4, 3, 4, 0xFFFFD700);
            graphics.fill(-4, -3, 4, 3, 0xFFFFD700);
            graphics.fill(-1, -2, 1, 2, 0xFFFFF3A0);
            graphics.pose().popMatrix();
        }
    }

    private static void load() {
        if (!Files.exists(CONFIG)) return;
        Properties p = new Properties();
        try (var in = Files.newInputStream(CONFIG)) {
            p.load(in);
            speed = Math.clamp(Float.parseFloat(p.getProperty("speed", "1")), 0.25f, 3f);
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
        for (int burst = 0; burst < 18; burst++) {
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
        float cx = graphics.guiWidth() / 2f, cy = graphics.guiHeight() * (0.45f + 0.2f * (1f - swing));

        // Starts turned a little so it ends showing two sides
        if (drawDye(graphics, dyeName, cx, cy, size * 1.2f, spin + 0.6f)) return;

        // Skin not loaded yet: fall back to the item icon
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().scale(size * Math.max(0.05f, Math.abs((float) Math.cos(spin))), size);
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
        if (fireworks && launched < 10 && age >= launched * 400L) {
            launched++;
            worldFirework(mc, launched % 3 == 0 ? 0xFFFFFF : rgb);
        }
        if (!dinged && age >= 3800) {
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
        coins(graphics, age);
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
