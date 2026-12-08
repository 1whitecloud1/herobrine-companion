package com.whitecloud233.herobrine_companion.client.echo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Inventory icon and the standalone, undeformed 3D item; player poses own held rendering. */
public final class EchoBowItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final net.minecraft.client.resources.model.ModelResourceLocation ICON = net.minecraft.client.resources.model.ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, "item/echo_bow_icon"));
    public EchoBowItemRenderer() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }
    @Override public void renderByItem(ItemStack item, ItemDisplayContext display, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        stack.pushPose();
        try {
            // ItemRenderer already moved the custom renderer's origin to the lower corner.
            stack.translate(.5, .5, .5);
            if (display == ItemDisplayContext.GUI) {
                Minecraft mc = Minecraft.getInstance();
                mc.getItemRenderer().render(item, display, false, stack, buffers, light, overlay, mc.getModelManager().getModel(ICON));
                return;
            }
            // The standalone asset is grip-centered; undo the player-space 24-unit vertical offset.
            stack.translate(0, -1.5, 0);
            // The Bedrock item basis faces across Z; Java item displays use an XY face.
            stack.mulPose(Axis.YP.rotationDegrees(-90));
            EchoModel mesh = EchoAnimationAssets.model("poem_trial_echo_bow", 0);
            boolean firstPerson = display.firstPerson();
            mesh.render(stack, ItemRenderer.getFoilBufferDirect(buffers, RenderType.entityCutoutNoCull(EchoArcherRenderer.BOW_TEXTURE), false, item.hasFoil()),
                    mesh.matrices(Map.of(), 2, 0, false), light, overlay,
                    1, 1, 1, 1, (bone, outer) -> !firstPerson || !EchoModel.isBowStringBone(bone));
        } finally { stack.popPose(); }
    }
}
