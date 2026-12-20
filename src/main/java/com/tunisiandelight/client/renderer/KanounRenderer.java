package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tunisiandelight.block.KanounBlock;
import com.tunisiandelight.blockentity.KanounBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the food lying flat on the kanoun's grill rack. */
public class KanounRenderer implements BlockEntityRenderer<KanounBlockEntity> {
    private static final float GRILL_TOP = 10.6F / 16.0F;

    public KanounRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(KanounBlockEntity kanoun, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        float facing = -kanoun.getBlockState().getValue(KanounBlock.FACING).toYRot();

        for (int i = 0; i < KanounBlockEntity.GRILL_SLOTS; i++) {
            ItemStack stack = kanoun.getGrillItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            double[] spot = KanounBlock.grillSpot(i);

            poseStack.pushPose();
            poseStack.translate(spot[0], GRILL_TOP, spot[1]);
            poseStack.mulPose(Axis.YP.rotationDegrees(facing + i * 90.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F)); // lay flat on the rack
            poseStack.scale(0.3F, 0.3F, 0.3F);
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, packedLight, packedOverlay,
                    poseStack, buffer, kanoun.getLevel(), (int) kanoun.getBlockPos().asLong() + i);
            poseStack.popPose();
        }
    }
}
