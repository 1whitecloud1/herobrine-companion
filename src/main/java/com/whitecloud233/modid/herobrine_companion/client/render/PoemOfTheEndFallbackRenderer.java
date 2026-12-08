package com.whitecloud233.modid.herobrine_companion.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;

/**
 * 终末之诗的回退渲染器（玩家未安装 GeckoLib 时使用）。
 *
 * <p>渲染 {@code models/item/poem_of_the_end_base.json}，由当前物品贴图的
 * 透明轮廓自动生成薄片模型（通过 {@code ModelEvent.RegisterAdditional} 注册烘焙）。
 * 保留原模型的 display、厚度和深度原点，贴图尺寸或轮廓变化时无需重写几何。</p>
 */
public final class PoemOfTheEndFallbackRenderer extends BlockEntityWithoutLevelRenderer {

    // 与 ClientModSetup 中 RegisterAdditional 注册的路径一致（不带 "item/" 前缀）
    private static final ModelResourceLocation BASE_MODEL =
            new ModelResourceLocation(HerobrineCompanion.MODID, "poem_of_the_end_base", "inventory");
    private static final float FLAT_DEPTH_SCALE = 0.125F;

    public PoemOfTheEndFallbackRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        ModelManager modelManager = Minecraft.getInstance().getItemRenderer().getItemModelShaper().getModelManager();
        BakedModel baseModel = modelManager.getModel(BASE_MODEL);

        poseStack.pushPose();
        // 入口矩阵 = translate(-0.5)。抵消后施加原模型 display，再补回 -0.5，
        // 最终组合与 vanilla 对普通模型的处理完全一致：display ∘ translate(-0.5)。
        poseStack.translate(0.5F, 0.5F, 0.5F);
        baseModel.applyTransform(context, poseStack, false);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        // Vanilla generates the sprite at z=7.5..8.5 model units; the original
        // display poses expect z=0..0.125. Preserve that depth without fixing UVs
        // or the outline to a particular texture resolution.
        poseStack.translate(0.0F, 0.0F, -7.5F / 16.0F * FLAT_DEPTH_SCALE);
        poseStack.scale(1.0F, 1.0F, FLAT_DEPTH_SCALE);

        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        for (BakedModel pass : baseModel.getRenderPasses(stack, false)) {
            for (RenderType renderType : pass.getRenderTypes(stack, false)) {
                VertexConsumer vertexConsumer = ItemRenderer.getFoilBufferDirect(bufferSource, renderType, true, stack.hasFoil());
                itemRenderer.renderModelLists(pass, stack, packedLight, packedOverlay, poseStack, vertexConsumer);
            }
        }
        // The GUI keeps its existing small icon. World/hand fallback models use the block atlas UVs.
        if (context != ItemDisplayContext.GUI && PoemOutlineEffect.enabled()) {
            VertexConsumer outline = PoemOutlineEffect.buffer(bufferSource, TextureAtlas.LOCATION_BLOCKS);
            for (BakedModel pass : baseModel.getRenderPasses(stack, false)) {
                itemRenderer.renderModelLists(pass, stack, packedLight, packedOverlay, poseStack, outline);
            }
        }
        poseStack.popPose();
    }
}
