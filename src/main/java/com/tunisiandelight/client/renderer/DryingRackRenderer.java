package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tunisiandelight.block.DryingRackBlock;
import com.tunisiandelight.blockentity.DryingRackBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the bundles hanging from the twine loops under the rack's top bar. */
public class DryingRackRenderer implements BlockEntityRenderer<DryingRackBlockEntity> {
    /** Centre height of a hanging bundle (just below the twine loops). */
    private static final float HANG_Y = 8.2F / 16.0F;

    public DryingRackRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(DryingRackBlockEntity rack, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        float facing = -rack.getBlockState().getValue(DryingRackBlock.FACING).toYRot();

        for (int i = 0; i < DryingRackBlockEntity.SLOTS; i++) {
            ItemStack stack = rack.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(0.5D, 0.0D, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(facing));
            // Along the bar (local X), hanging upside down like a real herb bundle
            poseStack.translate(DryingRackBlock.hangSpot(i) - 0.5D, HANG_Y, i % 2 == 0 ? -0.04D : 0.04D);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F + (i % 2 == 0 ? 6.0F : -6.0F)));
            poseStack.scale(0.32F, 0.32F, 0.32F);
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, packedLight, packedOverlay,
                    poseStack, buffer, rack.getLevel(), (int) rack.getBlockPos().asLong() + i);
            poseStack.popPose();
        }
    }
}
