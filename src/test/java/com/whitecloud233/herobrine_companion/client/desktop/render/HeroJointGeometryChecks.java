package com.whitecloud233.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.whitecloud233.herobrine_companion.client.model.HeroJointGeometry;
import com.whitecloud233.herobrine_companion.client.model.HeroModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class HeroJointGeometryChecks {
    private static int checks;
    private static final String[] UPPERS = {"right_arm", "left_arm", "right_leg", "left_leg",
            "right_sleeve", "left_sleeve", "right_pants", "left_pants"};
    private static final String[] LOWERS = {"right_arm_lower", "left_arm_lower", "right_leg_lower", "left_leg_lower",
            "right_sleeve_lower", "left_sleeve_lower", "right_pants_lower", "left_pants_lower"};
    private static final int[] CUT_ROWS = {26, 58, 26, 58, 42, 58, 42, 58};

    public static void main(String[] args) {
        for (boolean slim : new boolean[]{false, true}) {
            ModelPart source = HeroJointGeometry.createBodyLayer(slim).bakeRoot();
            ModelPart root = HeroJointGeometry.bake(source, slim);
            check(root.getChild("head") == source.getChild("head") && root.getChild("cloak") == source.getChild("cloak"),
                    "Changing joints preserves the head and cosmetic attachment parts");
            for (int i = 0; i < UPPERS.length; i++) verifyLimb(root.getChild(UPPERS[i]), LOWERS[i], CUT_ROWS[i], i >= 4);
            verifyRenderBoundary(slim);
        }
        System.out.println("HeroJointGeometryChecks: " + checks + " checks passed across normal/slim limbs, clothing and render buffers");
    }

    private static void verifyLimb(ModelPart upper, String lowerName, int cutRow, boolean clothing) {
        ModelPart lower = upper.getChild(lowerName);
        int[] count = {0};
        lower.visit(new PoseStack(), (pose, path, index, cube) -> count[0]++);
        check(count[0] == 17, "Each lower limb has a skin segment and sixteen radial plates");
        check(lower.getInitialPose().y == (lowerName.contains("arm") || lowerName.contains("sleeve") ? 4 : 6),
                "Existing elbow and knee pivots remain usable by animations");
        Capture straight = new Capture();
        lower.render(new PoseStack(), straight, 15728880, 0);
        check(straight.points.size() == 17 * 24, "The complete skinned joint renders through standard ModelPart cubes");
        float radius = clothing ? 2.25F : 2;
        for (int vertex = 24; vertex < straight.points.size(); vertex++) {
            float[] p = straight.points.get(vertex);
            float y = p[1] * 16 - lower.y, z = p[2] * 16;
            require(Math.hypot(y, z) <= radius + .001, "Joint plates must stay inside the straight limb's cross section");
            float v = straight.uvs.get(vertex)[1] * 64;
            require(v >= cutRow - .001 && v <= cutRow + .101, "Caps must sample the skin's cut row, including transparent clothing");
        }
        check(true, "Radial caps fit the source cross section and use the matching UV seam");
        for (int degrees : new int[]{-150, -100, -45, 0, 45, 100, 150}) {
            lower.xRot = (float) Math.toRadians(degrees);
            lower.yRot = .12F;
            Capture posed = new Capture();
            upper.render(new PoseStack(), posed, 15728880, 0);
            check(posed.points.size() == 18 * 24, "Wide joint bends preserve complete surface geometry");
        }
        lower.resetPose();
        check(lower.xRot == 0 && lower.yRot == 0, "Resetting a pose does not retain a previous joint bend");
    }

    private static void verifyRenderBoundary(boolean slim) {
        ModelPart.Cube probe = new ModelPart.Cube(0, 0, 0, 0, 0, 1, 1, 1,
                0, 0, 0, false, 64, 64, Set.of()) {
            @Override
            public void compile(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
                check(!(buffer instanceof Capture), "HeroModel must hide bulk-writing buffer capabilities before ModelPart.render");
                check(buffer.setColor(12, 34, 56, 78) == buffer, "Integer color calls retain the protected buffer");
                check(buffer.setColor(.2F, .4F, .6F, .8F) == buffer, "Float color calls retain the protected buffer");
                check(buffer.setWhiteAlpha(77) == buffer, "White alpha calls retain the protected buffer");
                check(buffer.setColor(color) == buffer, "Packed color calls retain the protected buffer");
                check(buffer.addVertex(pose.pose(), .25F, .5F, .75F) == buffer, "Matrix vertex calls retain the protected buffer");
                check(buffer.addVertex(pose, .25F, .5F, .75F) == buffer, "Pose vertex calls retain the protected buffer");
                check(buffer.addVertex(.25F, .5F, .75F) == buffer, "Scalar vertex calls retain the protected buffer");
                check(buffer.setUv(.25F, .75F) == buffer, "UV calls retain the protected buffer");
                check(buffer.setOverlay(overlay) == buffer, "Overlay calls retain the protected buffer");
                check(buffer.setLight(light) == buffer, "Light calls retain the protected buffer");
                check(buffer.setNormal(pose, 0, 1, 0) == buffer, "Pose normal calls retain the protected buffer");
                check(buffer.misc(VertexFormatElement.UV0, 31, 47) == buffer, "Custom attributes retain the protected buffer");
                buffer.addVertex(.25F, .5F, .75F, color, .25F, .75F, overlay, light, 0, 1, 0);
            }
        };
        ModelPart boundary = new ModelPart(List.of(probe), Map.of());
        HeroModel model = new HeroModel(HeroModel.createBodyLayer(slim).bakeRoot(), slim) {
            @Override protected Iterable<ModelPart> headParts() { return List.of(); }
            @Override protected Iterable<ModelPart> bodyParts() { return List.of(boundary); }
        };
        for (boolean young : new boolean[]{false, true}) {
            model.young = young;
            Capture first = new Capture(), second = new Capture();
            model.renderToBuffer(new PoseStack(), first, 0x00A000B0, 0x00070009, 0xCC336699);
            check(first.points.size() == 4 && first.completeVertices == 1, "The protected pass preserves complete vertex submission");
            check(first.matrixVertices == 2 && first.poseVertices == 1 && first.poseNormals == 1,
                    "The destination retains matrix and pose callbacks");
            check(Arrays.equals(first.color, new int[]{51, 102, 153, 204}), "Packed ARGB tint and alpha reach the destination unchanged");
            check(Arrays.equals(first.overlay, new int[]{9, 7}) && Arrays.equals(first.light, new int[]{176, 160}),
                    "Packed overlay and light reach the destination unchanged");
            check(first.miscElement == VertexFormatElement.UV0 && Arrays.equals(first.miscData, new int[]{31, 47}),
                    "NeoForge custom vertex attributes reach the destination unchanged");
            model.renderToBuffer(new PoseStack(), second, 0x00100020, 0x00010002, 0x3FFF7F00);
            check(second.points.size() == 4 && first.points.size() == 4, "Later render layers cannot retain an earlier destination buffer");
            check(Arrays.equals(second.color, new int[]{255, 127, 0, 63}), "Each layer retains its own tint and alpha");
            Capture untinted = new Capture();
            model.renderToBuffer(new PoseStack(), untinted, 15728880, 0);
            check(untinted.points.size() == 4 && Arrays.equals(untinted.color, new int[]{255, 255, 255, 255}),
                    "The default-color model overload also uses the protected render path");
        }
        for (boolean young : new boolean[]{false, true}) {
            HeroModel actual = new HeroModel(HeroModel.createBodyLayer(slim).bakeRoot(), slim);
            actual.young = young;
            actual.setAllVisible(false);
            ModelPart[] limbs = {actual.rightArm, actual.leftArm, actual.rightLeg, actual.leftLeg,
                    actual.rightSleeve, actual.leftSleeve, actual.rightPants, actual.leftPants};
            for (int i = 0; i < limbs.length; i++) {
                ModelPart upper = limbs[i], lower = upper.getChild(LOWERS[i]);
                upper.visible = true;
                lower.xRot = 1.2F;
                Capture visible = new Capture();
                actual.renderToBuffer(new PoseStack(), visible, 15728880, 0, 0x7FFFFFFF);
                check(visible.points.size() == 18 * 24 && visible.completeVertices == 18 * 24,
                        "The model entry point preserves every posed limb and clothing vertex");
                check(Arrays.equals(visible.color, new int[]{255, 255, 255, 127}), "Custom limb vertices preserve layer alpha");
                lower.visible = false;
                Capture upperOnly = new Capture();
                actual.renderToBuffer(new PoseStack(), upperOnly, 15728880, 0, 0xFFFFFFFF);
                check(upperOnly.points.size() == 24, "The render fallback respects hidden child limbs");
                lower.visible = true;
                upper.skipDraw = true;
                Capture lowerOnly = new Capture();
                actual.renderToBuffer(new PoseStack(), lowerOnly, 15728880, 0, 0xFFFFFFFF);
                check(lowerOnly.points.size() == 17 * 24, "The render fallback preserves skipDraw child rendering");
                upper.skipDraw = false;
                upper.visible = false;
            }
            Capture hidden = new Capture();
            actual.renderToBuffer(new PoseStack(), hidden, 15728880, 0, 0xFFFFFFFF);
            check(hidden.points.isEmpty(), "The render fallback does not reveal hidden model parts");
        }
    }

    private static final class Capture implements VertexConsumer {
        final List<float[]> points = new ArrayList<>(), uvs = new ArrayList<>();
        int[] color, overlay, light, miscData;
        VertexFormatElement miscElement;
        int completeVertices, matrixVertices, poseVertices, poseNormals;
        @Override public VertexConsumer addVertex(float x, float y, float z) {
            require(Float.isFinite(x + y + z) && Math.abs(x) < 4 && Math.abs(y) < 4 && Math.abs(z) < 4, "Finite posed vertices");
            points.add(new float[]{x, y, z}); return this;
        }
        @Override public VertexConsumer addVertex(Matrix4f pose, float x, float y, float z) {
            matrixVertices++;
            return VertexConsumer.super.addVertex(pose, x, y, z);
        }
        @Override public VertexConsumer addVertex(PoseStack.Pose pose, float x, float y, float z) {
            poseVertices++;
            return VertexConsumer.super.addVertex(pose, x, y, z);
        }
        @Override public void addVertex(float x, float y, float z, int color, float u, float v,
                                        int overlay, int light, float nx, float ny, float nz) {
            completeVertices++;
            VertexConsumer.super.addVertex(x, y, z, color, u, v, overlay, light, nx, ny, nz);
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { color = new int[]{r, g, b, a}; return this; }
        @Override public VertexConsumer setUv(float u, float v) {
            require(Float.isFinite(u + v) && u >= 0 && u <= 1 && v >= 0 && v <= 1, "UV coordinates stay on a 64-pixel skin");
            uvs.add(new float[]{u, v}); return this;
        }
        @Override public VertexConsumer setUv1(int u, int v) { overlay = new int[]{u, v}; return this; }
        @Override public VertexConsumer setUv2(int u, int v) { light = new int[]{u, v}; return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) {
            require(Math.abs(x * x + y * y + z * z - 1) < .001, "Joint faces retain correct lighting normals"); return this;
        }
        @Override public VertexConsumer setNormal(PoseStack.Pose pose, float x, float y, float z) {
            poseNormals++;
            return VertexConsumer.super.setNormal(pose, x, y, z);
        }
        @Override public VertexConsumer misc(VertexFormatElement element, int... rawData) {
            miscElement = element;
            miscData = rawData.clone();
            return this;
        }
    }

    private static void check(boolean value, String message) { require(value, message); checks++; }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
