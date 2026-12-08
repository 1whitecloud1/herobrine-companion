package com.whitecloud233.uitest;

import com.mojang.blaze3d.platform.NativeImage;
import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.client.gui.*;
import com.whitecloud233.herobrine_companion.client.gui.crosschat.CrossSessionHubScreen;
import com.whitecloud233.herobrine_companion.client.gui.heroscreen.HeroScreenShaders;
import com.whitecloud233.herobrine_companion.client.gui.heroscreen.HeroUi3DHelper;
import com.whitecloud233.herobrine_companion.config.*;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.herobrine_companion.init.ModEntities;
import com.whitecloud233.herobrine_companion.world.inventory.*;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

/** Screens are opened without changing permissions, invoking tools, reading documents, or making model requests. */
@EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT)
public final class ConstructUiSmoke {
    private record Page(String name, Supplier<Screen> screen) { }
    private static final AtomicInteger HERO = new AtomicInteger(-1);
    private static final AtomicReference<Throwable> FAILURE = new AtomicReference<>();
    private static final Path OUTPUT = Path.of(System.getProperty("construct.ui.smoke.output"));
    private static int phase, ticks, age, checks, page;
    private static boolean done;
    private static HeroScreen home;
    private static List<Page> pages;

    private ConstructUiSmoke() { }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (done) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (++ticks > 5000) throw new AssertionError("UI fixture timeout in phase " + phase);
            if (FAILURE.get() != null) throw new AssertionError("World fixture failed", FAILURE.get());
            if (phase == 0) {
                if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
                check(HeroScreenShaders.bg() != null && HeroScreenShaders.orbit() != null
                        && HeroScreenShaders.decal() != null && HeroScreenShaders.doll() != null, "All four shaders registered");
                GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720);
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                mc.createWorldOpenFlows().createFreshLevel("construct_ui_" + System.currentTimeMillis(),
                        new LevelSettings("Constructivist UI fixture", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                                true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(0, false, false),
                        access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
                phase = 1;
                return;
            }
            if (mc.level == null || mc.player == null || mc.getOverlay() != null) return;
            if (phase == 1) {
                if (HERO.get() == -1) {
                    HERO.set(-2);
                    UUID owner = mc.player.getUUID();
                    mc.getSingleplayerServer().execute(() -> {
                        try {
                            var player = mc.getSingleplayerServer().getPlayerList().getPlayer(owner);
                            HeroEntity hero = ModEntities.HERO.get().create(player.serverLevel());
                            hero.setOwnerUUID(owner); hero.setNoAi(true); hero.setTrustLevel(100);
                            hero.setPos(player.getX(), player.getY(), player.getZ() + 3);
                            player.serverLevel().addFreshEntity(hero);
                            HERO.set(hero.getId());
                        } catch (Throwable error) { FAILURE.set(error); }
                    });
                }
                if (!(mc.level.getEntity(HERO.get()) instanceof HeroEntity)) return;
                home = new HeroScreen(HERO.get());
                mc.setScreen(home); age = 0; phase = 2;
                return;
            }
            if (++age < 25) return;
            age = 0;
            if (phase == 2) {
                capture(mc, "01-main-1280x720");
                Object widgets = field(home, "widgets");
                double[] point = center((float[]) field(widgets, "quadRailViewport"));
                float before = (float) field(widgets, "targetScroll");
                check(home.mouseScrolled(point[0], point[1], 0, -2), "Vertical wheel reaches transformed action rail");
                check((float) field(widgets, "targetScroll") > before, "Wheel advances the command list");
                check(home.keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0), "Keyboard scroll remains available");
                phase = 3;
            } else if (phase == 3) {
                capture(mc, "02-main-scrolled");
                Object widgets = field(home, "widgets");
                double[] point = center((float[]) field(widgets, "quadBtnSkin"));
                check(home.mouseClicked(point[0], point[1], 0), "Projected appearance button receives click");
                check(mc.screen instanceof HeroSkinScreen, "Appearance button opens skin page");
                phase = 4;
            } else if (phase == 4) {
                capture(mc, "03-appearance-navigation");
                home = new HeroScreen(HERO.get()); mc.setScreen(home); phase = 5;
            } else if (phase == 5) {
                Object widgets = field(home, "widgets");
                List<?> hits = (List<?>) field(widgets, "visibleHits");
                Object companion = null;
                for (Object hit : hits) if ((int) field(hit, "actionIndex") == 1) companion = hit;
                check(companion != null, "Companion action is visible before scrolling");
                double[] point = center((float[]) field(companion, "quad"));
                check(home.mouseClicked(point[0], point[1], 0), "Projected companion action receives click");
                check(mc.screen instanceof CompanionSettingsScreen, "Companion settings connected to main menu");
                phase = 6;
            } else if (phase == 6) {
                capture(mc, "04-companion-navigation");
                mc.screen.onClose(); check(mc.screen == home, "Companion page returns to its parent");
                GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 854, 480); phase = 7;
            } else if (phase == 7) {
                capture(mc, "05-main-854x480");
                GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1600, 900); phase = 8;
            } else if (phase == 8) {
                capture(mc, "06-main-1600x900");
                GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720);
                preparePages(mc); page = 0; mc.setScreen(pages.get(page).screen.get()); phase = 9;
            } else if (phase == 9) {
                capture(mc, String.format("page-%02d-%s", page, pages.get(page).name));
                if (++page < pages.size()) { mc.setScreen(pages.get(page).screen.get()); return; }
                mc.setScreen(null);
                report("passed: " + checks + " checks; " + (pages.size() + 6) + " screenshots");
                done = true; mc.stop();
            }
        } catch (Throwable error) {
            done = true; error.printStackTrace(); report("FAILED: " + error); mc.stop();
        }
    }

    private static void preparePages(Minecraft mc) {
        HeroEntity hero = (HeroEntity) mc.level.getEntity(HERO.get());
        ItemStack handbook = new ItemStack(Items.BOOK);
        ListTag fragments = new ListTag(); fragments.add(StringTag.valueOf("fragment_1"));
        CompoundTag data = new CompoundTag(); data.put("collected_fragments", fragments);
        handbook.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        pages = List.of(
                new Page("companion-settings", () -> new CompanionSettingsScreen(home)),
                new Page("access", () -> new CompanionAccessScreen(home)),
                new Page("capture", () -> new CompanionCaptureScreen(home)),
                new Page("desktop", () -> new DesktopPetScreen(home, HERO.get())),
                new Page("pose", () -> new HeroPoseScreen(HERO.get())),
                new Page("rewards", () -> new HeroRewardScreen(HERO.get())),
                new Page("requests", () -> new HeroRequestScreen(HERO.get())),
                new Page("config", () -> new ConfigScreen(home)),
                new Page("llm", () -> new LLMSettingsScreen(home)),
                new Page("local-model", () -> new LocalModelScreen(home)),
                new Page("api", () -> new ApiKeyInputScreen(home)),
                new Page("tts", () -> new TtsSettingsScreen(home)),
                new Page("conversations", () -> new ConversationManagerScreen(HERO.get())),
                new Page("cross-chat", () -> new CrossSessionHubScreen(HERO.get())),
                new Page("contract", () -> new HeroContractScreen(new HeroContractMenu(63, mc.player.getInventory()), mc.player.getInventory(), Component.translatable("gui.herobrine_companion.sign_contract"))),
                new Page("wardrobe", () -> new HeroWardrobeScreen(new HeroWardrobeMenu(64, mc.player.getInventory(), hero), mc.player.getInventory(), Component.translatable("gui.herobrine_companion.wardrobe_title"))),
                new Page("lore", () -> new LoreHandbookScreen(handbook)),
                new Page("approval", () -> new AgentConfirmScreen(home, UUID.randomUUID(), "ui_fixture", Map.of("fixture", "preview"), Component.literal("UI fixture — do not execute")))
        );
    }

    private static Object field(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner);
    }
    private static double[] center(float[] quad) {
        check(quad != null && quad.length == 8, "Projected hit target exists");
        double x = 0, y = 0;
        for (int i = 0; i < 4; i++) { x += quad[i * 2]; y += quad[i * 2 + 1]; }
        x /= 4; y /= 4;
        check(Double.isFinite(x) && Double.isFinite(y) && HeroUi3DHelper.pointInQuad(x, y, quad), "Projected target center is finite and clickable");
        return new double[]{x, y};
    }
    private static void capture(Minecraft mc, String name) throws Exception {
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            check(image.getWidth() > 0 && image.getHeight() > 0, "Frame dimensions available");
            Files.createDirectories(OUTPUT); image.writeToFile(OUTPUT.resolve(name + ".png"));
        }
        int error = GL11.glGetError();
        check(error == GL11.GL_NO_ERROR, name + " leaves no OpenGL error (" + error + ")");
    }
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message); checks++;
    }
    private static void report(String value) {
        try { Files.createDirectories(OUTPUT); Files.writeString(OUTPUT.resolve("result.txt"), value); }
        catch (Exception error) { error.printStackTrace(); }
        System.out.println("ConstructUiSmoke: " + value);
    }
}
