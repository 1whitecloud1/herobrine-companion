package com.whitecloud233.modid.herobrine_companion.client.render;

import com.llamalad7.mixinextras.MixinExtrasBootstrap;
import com.sun.source.tree.MethodTree;
import com.whitecloud233.modid.herobrine_companion.regression.SourceFixturesChecks;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

import java.io.File;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

/** Runs the real Mixin transformer against Minecraft bytecode, then exercises the production layer wrapper. */
public final class PoemLayerCompatibilityChecks {
    public static void main(String[] args) throws Exception {
        boolean redirect = args[1].equals("Redirect");
        URL[] urls = Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator))
                .map(path -> {
                    try { return Path.of(path).toUri().toURL(); }
                    catch (Exception exception) { throw new IllegalStateException(exception); }
                }).toArray(URL[]::new);
        Launch.classLoader = new LaunchClassLoader(urls);
        Launch.blackboard = new HashMap<>();
        Launch.blackboard.put("TweakClasses", new ArrayList<String>());
        Launch.blackboard.put("Tweaks", new ArrayList<>());
        MixinBootstrap.init();
        MixinEnvironment.setCompatibilityLevel(MixinEnvironment.CompatibilityLevel.JAVA_17);
        MixinExtrasBootstrap.init();
        if (redirect) Mixins.addConfiguration("poem-layers-redirect.json");
        Mixins.addConfiguration("poem-layers-production.json");
        var phase = MixinEnvironment.class.getDeclaredMethod("gotoPhase", MixinEnvironment.Phase.class);
        phase.setAccessible(true);
        phase.invoke(null, MixinEnvironment.Phase.DEFAULT);
        MixinEnvironment.getCurrentEnvironment().setSide(MixinEnvironment.Side.CLIENT);
        IMixinTransformer transformer = (IMixinTransformer) MixinEnvironment.getCurrentEnvironment().getActiveTransformer();
        String name = "net.minecraft.client.renderer.entity.LivingEntityRenderer";
        byte[] original = Launch.classLoader.getClassBytes(name);
        byte[] transformed = transformer.transformClassBytes(name, name, original);
        ClassNode node = new ClassNode();
        new ClassReader(transformed).accept(node, 0);
        check(node.methods.stream().anyMatch(method -> method.name.contains("poem$layer")), "Production wrapper was applied");
        boolean preservedRedirect = false;
        for (var method : node.methods) for (var instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && call.name.contains("preventFeatureRendering")
                    && !method.name.equals("render")) preservedRedirect = true;
        }
        check(preservedRedirect == redirect, "Operation delegates to the pre-existing redirect when present");
        Path output = Path.of(args[0], "build", "poem-layer-checks", args[1] + ".class");
        Files.createDirectories(output.getParent());
        Files.write(output, transformed);
        verifyCallbacks(Path.of(args[0]));
        System.out.println("POEM_LAYERS_" + args[1].toUpperCase() + "_OK: real Mixin transformation; visibility, argument forwarding and pose cleanup");
    }

    private static void verifyCallbacks(Path project) throws Exception {
        Path root = project.resolve("src/main/java/com/whitecloud233/modid/herobrine_companion");
        String renderer = Files.readString(root.resolve("client/render/StandalonePoemRenderer.java"));
        String method = SourceFixturesChecks.members(renderer,
                tree -> tree instanceof MethodTree member && member.getName().contentEquals("renderLayer"));
        String mixin = Files.readString(root.resolve("mixin/client/PoemLivingRendererMixin.java"));
        String handler = SourceFixturesChecks.members(mixin,
                tree -> tree instanceof MethodTree member && member.getName().contentEquals("poem$layer"));
        handler = handler.substring(handler.indexOf("private void poem$layer"))
                .replace("net.minecraft.world.entity.Entity", "LivingEntity");
        // Keep the production wrapper body unchanged; the fixtures stand in for GPU/game state only.
        String fixture = """
                public class PoemLayerFixture {
                    static boolean contextActive;
                    static Context current;
                    static Context context() { return current; }
                    static class LivingEntity { boolean invisible; boolean isInvisible() { return invisible; } }
                    static class Minecraft {
                        static final Minecraft INSTANCE = new Minecraft(); LivingEntity player;
                        static Minecraft getInstance() { return INSTANCE; }
                    }
                    static class PoseStack { int depth; void pushPose() { depth++; } void popPose() { depth--; } }
                    static class Matrix4f {
                        Matrix4f() {} Matrix4f(Object value) {} Matrix4f mul(Object value) { return this; }
                        Matrix4f invert() { return this; }
                    }
                    static Matrix4f interpolate(Matrix4f a, Matrix4f b, float weight) { return b; }
                    static void multiply(PoseStack stack, Matrix4f warp) {}
                    static class PoemMotionLibrary {
                        static PoemMotionLibrary get() { return new PoemMotionLibrary(); } int joint(String name) { return 0; }
                    }
                    static class PoemSkinMesh {
                        static Matrix4f DCC_TO_MODEL = new Matrix4f(), MODEL_TO_DCC = new Matrix4f();
                        static Matrix4f initial(Object part) { return new Matrix4f(); }
                        static Matrix4f current(Object part) { return new Matrix4f(); }
                    }
                    static class Frame { Matrix4f[] skin() { return new Matrix4f[]{new Matrix4f()}; } float weight() { return 1; } }
                    static class Model { Object head = new Object(); }
                    static class Context { LivingEntity entity; Frame frame; Model model = new Model(); }
                    static class RenderLayer<A, B> {}
                    static class HumanoidArmorLayer extends RenderLayer<Object, Object> {}
                    static class ItemInHandLayer extends RenderLayer<Object, Object> {}
                    static class HeroHeldItemLayer extends RenderLayer<Object, Object> {}
                    static class HeroEyesLayer extends RenderLayer<Object, Object> {}
                    static class HeroChargedLayer extends RenderLayer<Object, Object> {}
                    static class CustomHeadLayer extends RenderLayer<Object, Object> {}
                    static class MultiBufferSource {}
                    interface Operation<T> { T call(Object... args); }
                    static class StandalonePoemRenderer {
                        static void renderLayer(RenderLayer<?, ?> layer, PoseStack stack, LivingEntity entity, Runnable render) {
                            PoemLayerFixture.renderLayer(layer, stack, entity, render);
                        }
                    }
                """ + method + handler + """
                    static void check(boolean ok) { if (!ok) throw new AssertionError("Layer callback/pose contract"); }
                    public static void run() {
                        var entity = new LivingEntity(); var stack = new PoseStack();
                        current = new Context(); current.entity = entity; Minecraft.INSTANCE.player = entity;
                        int[] calls = {0}, visible = {0};
                        Runnable hidden = () -> { calls[0]++; }; // Apoli may deliberately omit the actual draw.
                        Runnable shown = () -> { calls[0]++; visible[0]++; };
                        renderLayer(new RenderLayer<>(), stack, entity, hidden);
                        check(calls[0] == 1 && visible[0] == 0 && stack.depth == 0);
                        contextActive = true;
                        renderLayer(new RenderLayer<>(), stack, entity, shown);
                        check(calls[0] == 2 && visible[0] == 1 && stack.depth == 0);
                        current.frame = new Frame();
                        for (var layer : new RenderLayer[]{new RenderLayer<>(), new CustomHeadLayer()}) {
                            renderLayer(layer, stack, entity, () -> { check(stack.depth == 1); hidden.run(); });
                            check(stack.depth == 0);
                            RuntimeException failure = new RuntimeException("Downstream renderer failed");
                            try { renderLayer(layer, stack, entity, () -> { throw failure; }); throw new AssertionError(); }
                            catch (RuntimeException actual) { check(actual == failure && stack.depth == 0); }
                        }
                        check(calls[0] == 4 && visible[0] == 1);
                        for (var layer : new RenderLayer[]{new HumanoidArmorLayer(), new ItemInHandLayer(),
                                new HeroHeldItemLayer(), new HeroEyesLayer(), new HeroChargedLayer()}) {
                            renderLayer(layer, stack, entity, () -> { check(stack.depth == 0); shown.run(); });
                        }
                        renderLayer(new RenderLayer<>(), stack, new LivingEntity(), shown);
                        entity.invisible = true; Minecraft.INSTANCE.player = new LivingEntity();
                        renderLayer(new RenderLayer<>(), stack, entity, () -> { check(stack.depth == 0); hidden.run(); });
                        check(calls[0] == 11 && visible[0] == 7 && stack.depth == 0);
                        var layer = new RenderLayer<>(); var buffers = new MultiBufferSource();
                        Object[] expected = {layer, stack, buffers, 15728880, entity, 1f, 2f, 3f, 4f, 5f, 6f};
                        int[] forwarded = {0};
                        new PoemLayerFixture().poem$layer(layer, stack, buffers, 15728880, entity, 1, 2, 3, 4, 5, 6, values -> {
                            check(java.util.Arrays.equals(values, expected)); forwarded[0]++; return null;
                        });
                        check(forwarded[0] == 1);
                    }
                }
                """;
        try (var compiled = SourceFixturesChecks.compile("PoemLayerFixture", fixture)) {
            compiled.type().getMethod("run").invoke(null);
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
