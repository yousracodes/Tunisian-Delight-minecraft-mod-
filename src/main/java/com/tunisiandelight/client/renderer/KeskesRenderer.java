package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.KeskesBlock;
import com.tunisiandelight.blockentity.KeskesBlockEntity;
import com.tunisiandelight.registry.ModItems;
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

        // 1. Render couscous mound inside the upper steamer basket (grows & puffs as it steams!)
        if (keskes.getRawGrainCount() > 0 || keskes.getReadyServings() > 0) {
            float fullness = keskes.getReadyServings() > 0
                    ? (keskes.getReadyServings() / 4.0F)
                    : (0.45F + 0.55F * keskes.getProgressRatio());
            float bounce = keskes.getFluffBounceAnim() * 0.10F;

            poseStack.pushPose();
            poseStack.translate(0.5D, 0.56D + fullness * 0.16D + bounce, 0.5D);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            float scale = 0.46F + fullness * 0.20F;
            poseStack.scale(scale, scale, 0.80F + fullness * 0.45F);
            itemRenderer.renderStatic(new ItemStack(ModItems.RAW_COUSCOUS.get()),
                    ItemDisplayContext.FIXED, packedLight, packedOverlay,
                    poseStack, buffer, keskes.getLevel(), 0);
            poseStack.popPose();
        } else if (keskes.hasIngredients()) {
            // Show added stew flavor ingredients neatly on the grate when no grain is added yet
            for (int i = 0; i < KeskesBlockEntity.INGREDIENT_SLOTS; i++) {
                ItemStack stack = keskes.getIngredients().get(i);
                if (stack.isEmpty()) {
                    continue;
                }
                float angle = (i * 90.0F) + (keskes.isBoiling() ? (gameTime + partialTick) * 0.5F : 0.0F);
                double rad = Math.toRadians(angle);
                double ox = 0.5D + Math.cos(rad) * 0.14D;
                double oz = 0.5D + Math.sin(rad) * 0.14D;

                poseStack.pushPose();
                poseStack.translate(ox, 0.54D, oz);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(angle));
                poseStack.scale(0.28F, 0.28F, 0.28F);
                itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                        packedLight, packedOverlay, poseStack, buffer, keskes.getLevel(), i);
                poseStack.popPose();
            }
        }

        // 2. Render cubic cast-iron lid (rattles when steaming, hinges open at back rim!)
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
