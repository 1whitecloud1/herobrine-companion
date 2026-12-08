package com.whitecloud233.modid.herobrine_companion.client.model;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ports the reference Herobrine's sixteen rigid radial plates to the existing Java joint pivots. */
public final class HeroJointGeometry {
    private static final int PLATES = 16;
    private static final String[] ROOT_PARTS = {"head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg",
            "right_sleeve", "left_sleeve", "right_pants", "left_pants", "jacket", "ear", "cloak"};
    private record Limb(String name, String lower, float x, float y, float width, float pivotX, float pivotY,
                        float elbow, int u, int v, float pad) { }

    private HeroJointGeometry() { }

    private static List<Limb> limbs(boolean slim) {
        float width = slim ? 3 : 4, rightX = slim ? -2 : -3, shoulderY = slim ? 2.5F : 2;
        return List.of(
                new Limb("right_arm", "right_arm_lower", rightX, -2, width, -5, shoulderY, 4, 40, 16, 0),
                new Limb("left_arm", "left_arm_lower", -1, -2, width, 5, shoulderY, 4, 32, 48, 0),
                new Limb("right_leg", "right_leg_lower", -2, 0, 4, -1.9F, 12, 6, 0, 16, 0),
                new Limb("left_leg", "left_leg_lower", -2, 0, 4, 1.9F, 12, 6, 16, 48, 0),
                new Limb("right_sleeve", "right_sleeve_lower", rightX, -2, width, -5, shoulderY, 4, 40, 32, .25F),
                new Limb("left_sleeve", "left_sleeve_lower", -1, -2, width, 5, shoulderY, 4, 48, 48, .25F),
                new Limb("right_pants", "right_pants_lower", -2, 0, 4, -1.9F, 12, 6, 0, 32, .25F),
                new Limb("left_pants", "left_pants_lower", -2, 0, 4, 1.9F, 12, 6, 0, 48, .25F));
    }

    public static LayerDefinition createBodyLayer(boolean slim) {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, slim);
        for (Limb limb : limbs(slim)) {
            PartDefinition upper = mesh.getRoot().addOrReplaceChild(limb.name(), CubeListBuilder.create()
                            .texOffs(limb.u(), limb.v()).addBox(limb.x(), limb.y(), -2, limb.width(), 6, 4,
                                    new CubeDeformation(limb.pad())), PartPose.offset(limb.pivotX(), limb.pivotY(), 0));
            upper.addOrReplaceChild(limb.lower(), CubeListBuilder.create().texOffs(limb.u(), limb.v() + 6)
                            .addBox(limb.x(), 0, -2, limb.width(), 6, 4, new CubeDeformation(limb.pad())),
                    PartPose.offset(0, limb.elbow(), 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** Standard ModelParts keep animation, clothing and third-party render layers on the same hierarchy. */
    public static ModelPart bake(ModelPart source, boolean slim) {
        Map<String, ModelPart> children = new LinkedHashMap<>();
        for (String name : ROOT_PARTS) if (source.hasChild(name)) children.put(name, source.getChild(name));
        for (Limb limb : limbs(slim)) {
            ModelPart original = source.getChild(limb.name());
            ModelPart lower = posed(new ModelPart(lowerCubes(limb), Map.of()), original.getChild(limb.lower()));
            var upperCubes = List.<ModelPart.Cube>of(new HeroSkinCube(limb.x(), limb.y(), -2, limb.width(), 6, 4,
                    limb.pad(), 0, skinUv(limb, false)));
            children.put(limb.name(), posed(new ModelPart(upperCubes, Map.of(limb.lower(), lower)), original));
        }
        return posed(new ModelPart(List.of(), children), source);
    }

    private static ModelPart posed(ModelPart target, ModelPart source) {
        target.setInitialPose(source.getInitialPose());
        target.copyFrom(source);
        target.visible = source.visible;
        target.skipDraw = source.skipDraw;
        return target;
    }

    private static List<ModelPart.Cube> lowerCubes(Limb limb) {
        List<ModelPart.Cube> cubes = new ArrayList<>();
        cubes.add(new HeroSkinCube(limb.x(), 0, -2, limb.width(), 6, 4, limb.pad(), 0, skinUv(limb, true)));
        float radius = 2 + limb.pad() - .015F;
        float width = limb.width() + limb.pad() * 2 - .03F;
        float thickness = (float) (2 * radius * Math.tan(Math.PI / (PLATES * 2))) + .012F;
        for (int i = 0; i < PLATES; i++) {
            float angle = (float) ((i + .5) * Math.PI / PLATES);
            float[][] uv = skinUv(limb, true);
            float cut = limb.v() + 10;
            // Only the skin row at the actual cut is stretched over the round joint.
            for (int face = 2; face < 6; face++) { uv[face][1] = cut; uv[face][3] = cut + .1F; }
            float[] arc = uv[Math.cos(angle) >= 0 ? 5 : 3];
            uv[0] = arc.clone();
            uv[1] = arc.clone();
            cubes.add(new HeroSkinCube(limb.x() - limb.pad() + .015F, -thickness / 2, 0,
                    width, thickness, radius, 0, angle, uv));
        }
        return List.copyOf(cubes);
    }

    private static float[][] skinUv(Limb limb, boolean lower) {
        float u = limb.u(), v = limb.v(), w = limb.width(), cut = v + 10;
        float top = lower ? cut : v + 4, bottom = top + 6;
        // Face order follows ModelPart.Cube: top, bottom, west, north, east, south (Y points down).
        return new float[][]{
                lower ? rect(u + 4, cut, u + 4 + w, cut + .1F) : rect(u + 4, v, u + 4 + w, v + 4),
                lower ? rect(u + 4 + w, v + 4, u + 4 + w * 2, v) : rect(u + 4, cut - .1F, u + 4 + w, cut),
                rect(u, top, u + 4, bottom), rect(u + 4, top, u + 4 + w, bottom),
                rect(u + 4 + w, top, u + 8 + w, bottom), rect(u + 8 + w, top, u + 8 + w * 2, bottom)};
    }

    private static float[] rect(float u, float v, float endU, float endV) { return new float[]{u, v, endU, endV}; }
}
