package com.whitecloud233.modid.herobrine_companion.client.echo;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoArcherClips;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Exercises the production mesh and keyframe sampler across wide/slim bodies, viewmodels, armor and bows. */
public final class EchoModelChecks {
    private static int vertices, checks;
    private static final VertexConsumer CAPTURE = new VertexConsumer() {
        public VertexConsumer vertex(double x, double y, double z) {
            require(Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z), "finite posed vertex");
            require(Math.abs(x) < 10 && Math.abs(y) < 10 && Math.abs(z) < 10, "bounded posed vertex"); return this;
        }
        public VertexConsumer color(int r, int g, int b, int a) { return this; }
        public VertexConsumer uv(float u, float v) { require(Float.isFinite(u) && Float.isFinite(v), "finite texture coordinate"); return this; }
        public VertexConsumer overlayCoords(int u, int v) { return this; }
        public VertexConsumer uv2(int u, int v) { return this; }
        public VertexConsumer normal(float x, float y, float z) { require(Float.isFinite(x + y + z), "finite posed normal"); return this; }
        public void endVertex() { vertices++; }
        public void defaultColor(int r, int g, int b, int a) { }
        public void unsetDefaultColor() { }
    };
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0], "src/main/resources/assets/herobrine_companion/echo_bow");
        for (int clip = 1; clip <= 14; clip++) {
            var timing = EchoArcherClips.get(clip);
            String file = timing.name().substring(timing.name().lastIndexOf('.') + 1);
            var animation = JsonParser.parseString(Files.readString(root.resolve("animations/" + file + ".animation.json")))
                    .getAsJsonObject().getAsJsonObject("animations").getAsJsonObject(timing.name());
            for (double at : new double[]{0, timing.start(), timing.start() + timing.fire(), timing.end()}) {
                var channels = EchoAnimationAssets.sampleDocument(animation, at);
                for (String geometry : new String[]{"echo_archer_player", "echo_archer_viewmodel", "echo_archer_bow", "echo_archer_armor", "poem_trial_echo_bow"}) {
                    var document = JsonParser.parseString(Files.readString(root.resolve("geometry/" + geometry + ".geo.json"))).getAsJsonObject();
                    for (EchoModel mesh : EchoModel.parse(document)) {
                        int before = vertices;
                        var matrices = mesh.matrices(channels, 20, 35, geometry.equals("echo_archer_viewmodel"));
                        mesh.render(new PoseStack(), CAPTURE, matrices, 15728880, 0, 1, 1, 1, 1, (name, outer) -> true);
                        require(vertices > before && (vertices - before) % 4 == 0, "complete quad mesh");
                    }
                }
            }
        }
        System.out.println("EchoModelChecks: " + checks + " checks passed across " + vertices + " posed vertices");
    }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
