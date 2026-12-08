package com.whitecloud233.herobrine_companion.client.echo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.combat.echo.EchoBowUse;
import com.whitecloud233.herobrine_companion.item.EchoBowItem;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;

/** Poses the existing player/armor render passes, preserving their textures, trims and Forge layers. */
public final class EchoArcherRenderer {
    public static final ResourceLocation BOW_TEXTURE = ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, "textures/item/echo_bow_3d.png");
    private record Context(AbstractClientPlayer player, HumanoidModel<?> model, EchoBowClientState.Pose pose, float partial) { }
    private static final Context EMPTY = new Context(null, null, null, 0);
    private static final ThreadLocal<Deque<Context>> CONTEXT = ThreadLocal.withInitial(ArrayDeque::new);
    private EchoArcherRenderer() { }
    public static void clear() { CONTEXT.remove(); }
    private static Context context() { return CONTEXT.get().isEmpty() ? EMPTY : CONTEXT.get().peek(); }
    public static void push(LivingEntity entity, EntityModel<?> model, float partial) {
        EchoBowClientState.Pose pose = entity instanceof AbstractClientPlayer player && model instanceof PlayerModel<?> ? EchoBowClientState.pose(player, partial) : null;
        CONTEXT.get().push(pose == null ? EMPTY : new Context((AbstractClientPlayer) entity, (HumanoidModel<?>) model, pose, partial));
    }
    public static void pop() { if (!CONTEXT.get().isEmpty()) CONTEXT.get().pop(); }

    public static boolean model(Object object, PoseStack stack, VertexConsumer buffer, int light, int overlay,
                                int color) {
        Context context = context();
        if (context.pose == null || !(object instanceof HumanoidModel<?> model)) return false;
        String geometry;
        int variant;
        if (model instanceof PlayerModel<?>) {
            geometry = "echo_archer_player"; variant = context.player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? 1 : 0;
        } else {
            geometry = "echo_archer_armor";
            variant = model.head.visible ? 0 : model.rightArm.visible || model.leftArm.visible ? 1 : model.body.visible ? 2 : 3;
        }
        EchoModel mesh = EchoAnimationAssets.model(geometry, variant);
        float bodyYaw = net.minecraft.util.Mth.rotLerp(context.partial, context.player.yBodyRotO, context.player.yBodyRot);
        var matrices = mesh.matrices(context.pose.channels(), context.pose.draw(), context.pose.facing() - bodyYaw, false);
        mesh.render(stack, buffer, matrices, light, overlay, (color >>> 16 & 255) / 255f, (color >>> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f,
                (bone, outer) -> !(model instanceof PlayerModel<?>) || visible(context.player, bone, outer));
        return true;
    }
    private static boolean visible(AbstractClientPlayer player, String bone, boolean outer) {
        if (!outer) return true;
        PlayerModelPart part = bone.contains("head") ? PlayerModelPart.HAT : bone.contains("_arm_r") || bone.contains("_hand_r") || bone.contains("_elbow_r") ? PlayerModelPart.RIGHT_SLEEVE
                : bone.contains("_arm_l") || bone.contains("_hand_l") || bone.contains("_elbow_l") ? PlayerModelPart.LEFT_SLEEVE
                : bone.contains("_thigh_r") || bone.contains("_leg_r") || bone.contains("_foot_r") ? PlayerModelPart.RIGHT_PANTS_LEG
                : bone.contains("_thigh_l") || bone.contains("_leg_l") || bone.contains("_foot_l") ? PlayerModelPart.LEFT_PANTS_LEG : PlayerModelPart.JACKET;
        return player.isModelPartShown(part);
    }
    public static boolean held(LivingEntity entity, ItemStack item, ItemDisplayContext display, HumanoidArm arm,
                               PoseStack stack, MultiBufferSource buffers, int light, ItemInHandRenderer renderer) {
        Context context = context();
        if (context.pose == null || context.player != entity) return false;
        float bodyYaw = net.minecraft.util.Mth.rotLerp(context.partial, entity.yBodyRotO, entity.yBodyRot);
        if (item.getItem() instanceof EchoBowItem && arm == entity.getMainArm()) {
            bow(context.pose, stack, buffers, light, item.hasFoil(), false, context.pose.facing() - bodyYaw);
            return true;
        }
        if (item.isEmpty()) return false;
        // The rig holds the bow in its left hand; the other item follows the drawing hand.
        EchoModel body = EchoAnimationAssets.model("echo_archer_player", context.player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? 1 : 0);
        var matrices = body.matrices(context.pose.channels(), context.pose.draw(), context.pose.facing() - bodyYaw, false);
        Matrix4f transform = new Matrix4f(EchoModel.TO_MODEL).mul(matrices.get("echo_archer_hand_r"));
        transform.translate(-6, 12, 0).scale(16, -16, 16);
        stack.pushPose();
        try {
            stack.last().pose().mul(transform); stack.last().normal().mul(transform.normal(new org.joml.Matrix3f()));
            stack.mulPose(Axis.XP.rotationDegrees(-90)); stack.mulPose(Axis.YP.rotationDegrees(180));
            renderer.renderItem(entity, item, display, arm == HumanoidArm.LEFT, stack, buffers, light);
        } finally { stack.popPose(); }
        return true;
    }
    private static void bow(EchoBowClientState.Pose pose, PoseStack stack, MultiBufferSource buffers, int light,
                            boolean foil, boolean firstPerson, float facing) {
        EchoModel mesh = EchoAnimationAssets.model("echo_archer_bow", firstPerson ? 1 : 0);
        mesh.render(stack, ItemRenderer.getFoilBufferDirect(buffers, RenderType.entityCutoutNoCull(BOW_TEXTURE), false, foil),
                mesh.matrices(pose.channels(), pose.draw(), facing, firstPerson), light, OverlayTexture.NO_OVERLAY,
                1, 1, 1, 1, (bone, outer) -> !firstPerson || !EchoModel.isBowStringBone(bone));
    }
    public static void firstPerson(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!EchoBowUse.holdsBow(mc.player)) return;
        // Keep the offhand hidden even while dodging, stunned or otherwise unable to use the bow rig.
        if (event.getHand() != InteractionHand.MAIN_HAND) { event.setCanceled(true); return; }
        var pose = EchoBowClientState.pose(mc.player, event.getPartialTick());
        // Vanilla's bow item rendering has no arms and remains available when the authored rig yields.
        if (pose == null) return;
        event.setCanceled(true);
        PoseStack stack = event.getPoseStack();
        stack.pushPose();
        try {
            stack.mulPose(Axis.XP.rotationDegrees(event.getInterpolatedPitch()));
            stack.translate(0, -mc.player.getEyeHeight(), 0);
            stack.scale(-1, -1, 1); stack.translate(0, -1.501, 0);
            bow(pose, stack, event.getMultiBufferSource(), event.getPackedLight(), mc.player.getMainHandItem().hasFoil(), true, 0);
        } finally { stack.popPose(); }
    }
}
