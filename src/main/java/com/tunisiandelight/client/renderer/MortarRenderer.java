package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.MortarBlock;
import com.tunisiandelight.blockentity.MortarBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.data.ModelData;

/**
 * Draws the mortar's contents and its pestle.
 * At rest the pestle leans against the rim; on each pound it straightens, lifts up
 * and slams down into the bowl, then settles back against the rim.
 */
public class MortarRenderer implements BlockEntityRenderer<MortarBlockEntity> {
    public static final ResourceLocation PESTLE_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/harissa_mortar_pestle");

    private static final float BOWL_FLOOR = 2.05F / 16.0F;
    private static final float REST_TILT = 20.0F;      // degrees, leaning on the rim
    private static final float LIFT = 5.0F / 16.0F;    // how high the pestle rises before striking
    private static final float SETTLE_TICKS = 6.0F;    // time to lean back against the rim

    public MortarRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(MortarBlockEntity mortar, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Minecraft mc = Minecraft.getInstance();
        ItemRenderer itemRenderer = mc.getItemRenderer();
        float facing = 180.0F - mortar.getBlockState().getValue(MortarBlock.FACING).toYRot();

        // ---- Contents: ingredients flatten as they are pounded; then the result ----
        ItemStack output = mortar.getOutput();
        float crush = mortar.getGrindRatio();
        for (int i = 0; i < MortarBlockEntity.SLOTS; i++) {
            ItemStack stack = output.isEmpty() ? mortar.getIngredient(i) : (i == 0 ? output : ItemStack.EMPTY);
            if (stack.isEmpty()) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(0.5D, BOWL_FLOOR + i * 0.004D, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 90.0F + 25.0F));
            if (output.isEmpty()) {
                poseStack.translate(0.06D, 0.0D, 0.0D);
            }
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            float scale = output.isEmpty() ? 0.30F * (1.0F - 0.35F * crush) : 0.36F;
            poseStack.scale(scale, scale, scale);
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, packedLight, packedOverlay,
                    poseStack, buffer, mortar.getLevel(), (int) mortar.getBlockPos().asLong() + i);
            poseStack.popPose();
        }

        // ---- Pestle animation ----
        float t = mortar.getTicksSincePound(partialTick);
        float lift = 0.0F;
        float tilt;
        if (t < MortarBlockEntity.POUND_TICKS) {
            float x = t / MortarBlockEntity.POUND_TICKS;
            // rise smoothly for 60% of the stroke, then drop fast
            lift = x < 0.6F
                    ? Mth.sin(x / 0.6F * Mth.HALF_PI) * LIFT
                    : Mth.cos((x - 0.6F) / 0.4F * Mth.HALF_PI) * LIFT;
            tilt = REST_TILT * Math.max(0.0F, 1.0F - t / 1.5F); // snaps upright as you grab it
        } else {
            float settle = Math.min(1.0F, (t - MortarBlockEntity.POUND_TICKS) / SETTLE_TICKS);
            tilt = REST_TILT * settle * settle;
        }

        poseStack.pushPose();
        poseStack.translate(0.5D, BOWL_FLOOR + lift, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(facing));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-tilt)); // lean toward the rim
        poseStack.translate(-0.5D, 0.0D, -0.5D);

        BakedModel pestle = mc.getModelManager().getModel(PESTLE_MODEL);
        mc.getBlockRenderer().getModelRenderer().renderModel(
                poseStack.last(), buffer.getBuffer(RenderType.solid()), mortar.getBlockState(), pestle,
                1.0F, 1.0F, 1.0F, packedLight, packedOverlay, ModelData.EMPTY, RenderType.solid());
        poseStack.popPose();
    }
}
