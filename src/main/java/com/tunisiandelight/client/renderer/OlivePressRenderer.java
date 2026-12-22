package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.OlivePressBlock;
import com.tunisiandelight.blockentity.OlivePressBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.data.ModelData;

/**
 * Draws the moving parts of the Olive Press: the pressing plate (lowered), the screw and handle
 * (lowered and turned three full times per pressing), the olives in the basin turning into mash, and the oil
 * level rising in the glass jar.
 */
public class OlivePressRenderer implements BlockEntityRenderer<OlivePressBlockEntity> {
    public static final ResourceLocation PLATE_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/olive_press_plate");
    public static final ResourceLocation SCREW_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/olive_press_screw");
    public static final ResourceLocation OLIVES_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/olive_press_olives");
    public static final ResourceLocation MASH_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/olive_press_mash");
    public static final ResourceLocation OIL_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/olive_press_oil");

    // All in model pixels, for the north-facing model
    private static final float SCREW_X = 8.0F / 16.0F;
    private static final float SCREW_Z = 10.0F / 16.0F;
    /** How far the plate travels from raised (bottom at y 8) to pressed (bottom at y 5). */
    private static final float PLATE_TRAVEL = 3.0F / 16.0F;
    private static final float TURNS_PER_PRESSING = 3.0F;
    private static final float BASIN_FLOOR = 4.0F / 16.0F;
    private static final float JAR_FLOOR = 0.5F / 16.0F;

    public OlivePressRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(OlivePressBlockEntity press, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Minecraft mc = Minecraft.getInstance();
        float facing = 180.0F - press.getBlockState().getValue(OlivePressBlock.FACING).toYRot();
        float depth = press.getShownDepth(partialTick);

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(facing));
        poseStack.translate(-0.5D, 0.0D, -0.5D);

        // ---- Plate: straight down (it never turns, so it can't clip the basin walls) ----
        poseStack.pushPose();
        poseStack.translate(0.0D, -depth * PLATE_TRAVEL, 0.0D);
        renderModel(mc, press, PLATE_MODEL, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();

        // ---- Screw and handle: down and around, three turns per pressing ----
        poseStack.pushPose();
        poseStack.translate(SCREW_X, -depth * PLATE_TRAVEL, SCREW_Z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-depth * TURNS_PER_PRESSING * 360.0F));
        poseStack.translate(-SCREW_X, 0.0D, -SCREW_Z);
        renderModel(mc, press, SCREW_MODEL, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();

        // ---- Basin contents: whole olives, crushed to mash as the plate comes down ----
        int olives = press.getOlives().getCount();
        if (depth >= 0.5F || press.isDripping()) {
            renderModel(mc, press, MASH_MODEL, poseStack, buffer, packedLight, packedOverlay);
        } else if (olives > 0) {
            float fill = 0.35F + 0.65F * olives / OlivePressBlockEntity.MAX_OLIVES;
            poseStack.pushPose();
            poseStack.translate(0.0D, BASIN_FLOOR, 0.0D);
            poseStack.scale(1.0F, fill, 1.0F);
            poseStack.translate(0.0D, -BASIN_FLOOR, 0.0D);
            renderModel(mc, press, OLIVES_MODEL, poseStack, buffer, packedLight, packedOverlay);
            poseStack.popPose();
        }

        // ---- Oil level in the jar ----
        float oil = press.getShownOil(partialTick) / OlivePressBlockEntity.MAX_OIL;
        if (oil > 0.01F) {
            poseStack.pushPose();
            poseStack.translate(0.0D, JAR_FLOOR, 0.0D);
            poseStack.scale(1.0F, oil, 1.0F);
            poseStack.translate(0.0D, -JAR_FLOOR, 0.0D);
            renderModel(mc, press, OIL_MODEL, poseStack, buffer, packedLight, packedOverlay);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void renderModel(Minecraft mc, OlivePressBlockEntity press, ResourceLocation location,
                                    PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        BakedModel model = mc.getModelManager().getModel(location);
        mc.getBlockRenderer().getModelRenderer().renderModel(
                poseStack.last(), buffer.getBuffer(RenderType.cutout()), press.getBlockState(), model,
                1.0F, 1.0F, 1.0F, packedLight, packedOverlay, ModelData.EMPTY, RenderType.cutout());
    }
}
