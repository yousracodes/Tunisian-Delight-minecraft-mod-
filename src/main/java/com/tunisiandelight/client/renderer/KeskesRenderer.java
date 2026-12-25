package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.KeskesBlock;
import com.tunisiandelight.blockentity.KeskesBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

public class KeskesRenderer implements BlockEntityRenderer<KeskesBlockEntity> {
    public static final ResourceLocation LID_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/keskes_lid");

    private static final double LID_REST_Y = 14.0D / 16.0D;
    private static final double LID_HINGE_Z = 14.0D / 16.0D;

    public KeskesRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(KeskesBlockEntity keskes, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        long gameTime = keskes.getLevel() != null ? keskes.getLevel().getGameTime() : 0L;
        Minecraft mc = Minecraft.getInstance();
        ItemRenderer itemRenderer = mc.getItemRenderer();

        // 1. Render the grain mound inside the upper steamer basket (grows & puffs as it steams!)
        ItemStack grain = keskes.getShownGrain();
        double moundTop = 0.54D;
        if (!grain.isEmpty() && (keskes.getRawGrainCount() > 0 || keskes.getReadyServings() > 0)) {
            float fullness = keskes.getReadyServings() > 0
                    ? Math.min(1.0F, (float) keskes.getReadyServings() / KeskesBlockEntity.MAX_SERVINGS)
                    : (0.45F + 0.55F * keskes.getProgressRatio());
            float bounce = keskes.getFluffBounceAnim() * 0.10F;
            moundTop = 0.56D + fullness * 0.16D + bounce;

            poseStack.pushPose();
            poseStack.translate(0.5D, moundTop, 0.5D);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            float scale = 0.46F + fullness * 0.20F;
            poseStack.scale(scale, scale, 0.80F + fullness * 0.45F);
            itemRenderer.renderStatic(grain.copyWithCount(1),
                    ItemDisplayContext.FIXED, packedLight, packedOverlay,
                    poseStack, buffer, keskes.getLevel(), 0);
            poseStack.popPose();
        }

        // 2. Show every stew ingredient in a ring, laid on the grain (or on the grate with no grain yet)
        if (keskes.hasShownIngredients()) {
            boolean onGrain = keskes.getRawGrainCount() > 0 || keskes.getReadyServings() > 0;
            double ringY = onGrain ? moundTop + 0.035D : 0.54D;
            double radius = onGrain ? 0.20D : 0.16D;
            float spin = keskes.isBoiling() ? (gameTime + partialTick) * 0.5F : 0.0F;
            for (int i = 0; i < KeskesBlockEntity.INGREDIENT_SLOTS; i++) {
                ItemStack stack = keskes.getShownIngredient(i);
                if (stack.isEmpty()) {
                    continue;
                }
                float angle = i * (360.0F / KeskesBlockEntity.INGREDIENT_SLOTS) + spin;
                double rad = Math.toRadians(angle);
                double ox = 0.5D + Math.cos(rad) * radius;
                double oz = 0.5D + Math.sin(rad) * radius;

                poseStack.pushPose();
                poseStack.translate(ox, ringY + (i % 2) * 0.004D, oz);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(angle));
                poseStack.scale(0.24F, 0.24F, 0.24F);
                itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                        packedLight, packedOverlay, poseStack, buffer, keskes.getLevel(), i + 1);
                poseStack.popPose();
            }
        }

        // 3. Render cubic cast-iron lid (rattles when steaming, hinges open at back rim!)
        float openFactor = keskes.getLidOpenAnim();
        float rattleTilt = 0.0F;
        float rattleLift = 0.0F;
        if (keskes.isSteaming() && openFactor < 0.1F) {
            float t = (gameTime + partialTick) * 0.9F;
            rattleTilt = (float) Math.sin(t) * 2.4F;
            rattleLift = Math.abs((float) Math.sin(t * 0.5F)) * 0.015F;
        }

        BlockState state = keskes.getBlockState();
        Direction facing = state.hasProperty(KeskesBlock.FACING) ? state.getValue(KeskesBlock.FACING) : Direction.NORTH;
        float facingYRot = 180.0F - facing.toYRot();

        poseStack.pushPose();
        // Match blockstate horizontal facing
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(facingYRot));
        poseStack.translate(-0.5D, 0.0D, -0.5D);

        // Seat lid on top of steamer rim (Y=14/16) and hinge open around back rim edge (Z=14/16)
        poseStack.translate(0.5D, LID_REST_Y + rattleLift, LID_HINGE_Z);
        poseStack.mulPose(Axis.XP.rotationDegrees(-openFactor * 74.0F + rattleTilt));
        poseStack.translate(-0.5D, 0.0D, -LID_HINGE_Z);

        BakedModel lidModel = mc.getModelManager().getModel(LID_MODEL);
        BlockRenderDispatcher blockRenderer = mc.getBlockRenderer();
        blockRenderer.getModelRenderer().renderModel(
                poseStack.last(),
                buffer.getBuffer(RenderType.solid()),
                state,
                lidModel,
                1.0F, 1.0F, 1.0F,
                packedLight,
                packedOverlay,
                ModelData.EMPTY,
                RenderType.solid()
        );

        poseStack.popPose();
    }
}
