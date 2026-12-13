package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tunisiandelight.blockentity.TabounaOvenBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class TabounaOvenRenderer implements BlockEntityRenderer<TabounaOvenBlockEntity> {

    // 4 inner wall positions (offset inward from the clay walls)
    private static final float[][] WALL_OFFSETS = {
            {0.50F, 0.56F, 0.24F, 0.0F},   // North inner wall
            {0.76F, 0.56F, 0.50F, 90.0F},  // East inner wall
            {0.50F, 0.56F, 0.76F, 180.0F}, // South inner wall
            {0.24F, 0.56F, 0.50F, 270.0F}  // West inner wall
    };

    public TabounaOvenRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(TabounaOvenBlockEntity oven, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        long gameTime = oven.getLevel() != null ? oven.getLevel().getGameTime() : 0L;

        for (int i = 0; i < TabounaOvenBlockEntity.SLOT_COUNT; i++) {
            ItemStack stack = oven.getWallItem(i);
            if (stack.isEmpty()) {
                continue;
            }

            float progress = oven.getProgressRatio(i);
            boolean finished = oven.isSlotFinished(i);
            float[] offset = WALL_OFFSETS[i];

            poseStack.pushPose();
            poseStack.translate(offset[0], offset[1], offset[2]);
            poseStack.mulPose(Axis.YP.rotationDegrees(offset[3]));

            // Puff outward as dough bakes on the hot clay wall
            float xyScale = 0.34F + 0.10F * progress;
            float puffDepth = 0.65F + 0.60F * progress;

            // Finished loaves gently loosen/tilt inward so players immediately spot readiness
            if (finished) {
                float bob = (float) Math.sin((gameTime + partialTick) * 0.12F + i) * 2.5F;
                poseStack.mulPose(Axis.XP.rotationDegrees(14.0F + bob));
            } else {
                poseStack.mulPose(Axis.XP.rotationDegrees(4.0F));
            }

            poseStack.scale(xyScale, xyScale, puffDepth);

            // Show golden baked preview near completion
            ItemStack displayStack = stack;
            if (!finished && progress > 0.78F) {
                ItemStack preview = TabounaOvenBlockEntity.getBakeResult(stack);
                if (!preview.isEmpty()) {
                    displayStack = preview;
                }
            }

            itemRenderer.renderStatic(displayStack, ItemDisplayContext.FIXED,
                    packedLight, packedOverlay, poseStack, buffer, oven.getLevel(), i);
            poseStack.popPose();
        }
    }
}
