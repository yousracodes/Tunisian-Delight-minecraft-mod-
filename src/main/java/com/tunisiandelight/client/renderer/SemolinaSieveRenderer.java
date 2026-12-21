package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.SemolinaSieveBlock;
import com.tunisiandelight.blockentity.SemolinaSieveBlockEntity;
import com.tunisiandelight.registry.ModItems;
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
import net.minecraft.world.item.Items;
import net.minecraftforge.client.model.data.ModelData;

/**
 * Renders the Semolina Sieve (Ghorbel) with smooth orbital swirling, rim tilt,
 * phase-lagged loose grain motion, and 3-stage powder -> wet clumps -> pellets transformation.
 */
public class SemolinaSieveRenderer implements BlockEntityRenderer<SemolinaSieveBlockEntity> {
    public static final ResourceLocation SIEVE_COARSE_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/semolina_sieve_coarse");
    public static final ResourceLocation SIEVE_FINE_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/semolina_sieve_fine");
    public static final ResourceLocation GRAIN_POWDER_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/semolina_sieve_grain_powder");
    public static final ResourceLocation GRAIN_WET_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/semolina_sieve_grain_wet");
    public static final ResourceLocation GRAIN_PELLETS_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/semolina_sieve_grain_pellets");
    public static final ResourceLocation GRAIN_FLOUR_MODEL =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/semolina_sieve_grain_flour");

    public SemolinaSieveRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(SemolinaSieveBlockEntity sieve, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Minecraft mc = Minecraft.getInstance();
        float energy = sieve.getShakeEnergy(partialTick);
        float phase = sieve.getSwirlPhase(partialTick);

        float facing = 180.0F - sieve.getBlockState().getValue(SemolinaSieveBlock.FACING).toYRot();

        // Orbital swirl + subtle rim tilt + gentle vertical hop
        float swirlX = Mth.cos(phase) * 0.032F * energy;
        float swirlZ = Mth.sin(phase) * 0.032F * energy;
        float liftY = Math.abs(Mth.sin(phase * 1.5F)) * 0.014F * energy;
        float tiltX = Mth.sin(phase) * 3.5F * energy;
        float tiltZ = -Mth.cos(phase) * 3.5F * energy;

        poseStack.pushPose();
        poseStack.translate(0.5D + swirlX, liftY, 0.5D + swirlZ);
        poseStack.mulPose(Axis.YP.rotationDegrees(facing));
        poseStack.mulPose(Axis.XP.rotationDegrees(tiltX));
        poseStack.mulPose(Axis.ZP.rotationDegrees(tiltZ));
        poseStack.translate(-0.5D, 0.0D, -0.5D);

        // 1. Wooden hoop & woven mesh (cutout for transparent mesh holes)
        ResourceLocation sieveModelLoc = sieve.isFineMesh() ? SIEVE_FINE_MODEL : SIEVE_COARSE_MODEL;
        BakedModel sieveModel = mc.getModelManager().getModel(sieveModelLoc);
        mc.getBlockRenderer().getModelRenderer().renderModel(
                poseStack.last(), buffer.getBuffer(RenderType.cutout()), sieve.getBlockState(), sieveModel,
                1.0F, 1.0F, 1.0F, packedLight, packedOverlay, ModelData.EMPTY, RenderType.cutout());

        // 2. Phase-lagged contents inside the sieve
        ItemStack output = sieve.getOutput();
        ItemStack input = sieve.getInput();
        if (!output.isEmpty() || !input.isEmpty()) {
            renderContents(mc, sieve, input, output, energy, phase, poseStack, buffer, packedLight, packedOverlay);
        }

        poseStack.popPose();
    }

    private void renderContents(Minecraft mc, SemolinaSieveBlockEntity sieve,
                                ItemStack input, ItemStack output,
                                float energy, float phase,
                                PoseStack poseStack, MultiBufferSource buffer,
                                int packedLight, int packedOverlay) {
        // Grain lags slightly behind the rim's circular orbit so it looks loose & rolling
        float grainPhase = phase - 0.55F;
        float lagX = Mth.cos(grainPhase) * 0.018F * energy;
        float lagZ = Mth.sin(grainPhase) * 0.018F * energy;

        float progress = sieve.getProgressRatio();
        boolean fine = sieve.isFineMesh();
        boolean wet = sieve.isWet();

        ResourceLocation grainModelLoc = null;
        boolean bouncePellets = false;
        ItemStack overlayItem = ItemStack.EMPTY;
        float overlayScale = 0.34F;

        if (!output.isEmpty()) {
            if (output.is(ModItems.FINE_FLOUR.get())) {
                grainModelLoc = GRAIN_FLOUR_MODEL;
            } else if (output.is(ModItems.RAW_COUSCOUS.get()) || output.is(ModItems.RAW_MHAMMES.get())) {
                grainModelLoc = GRAIN_PELLETS_MODEL;
                bouncePellets = true;
            } else if (output.is(ModItems.RAW_NWASSER.get())) {
                grainModelLoc = GRAIN_POWDER_MODEL;
                overlayItem = output;
                overlayScale = 0.38F;
            } else {
                grainModelLoc = GRAIN_POWDER_MODEL;
            }
        } else if (!input.isEmpty()) {
            if (input.is(Items.WHEAT)) {
                // Wheat stalks shrink away as sifted powder/flour rises underneath
                if (progress > 0.15F) {
                    grainModelLoc = fine ? GRAIN_FLOUR_MODEL : GRAIN_POWDER_MODEL;
                }
                if (progress < 0.75F) {
                    overlayItem = input;
                    overlayScale = 0.42F * (1.0F - 0.45F * progress);
                }
            } else if (input.is(ModItems.SEMOLINA.get())) {
                if (wet) {
                    // Powder -> Wet clumps -> Rolling couscous pellets!
                    if (progress < 0.30F) {
                        grainModelLoc = GRAIN_POWDER_MODEL;
                    } else if (progress < 0.72F) {
                        grainModelLoc = GRAIN_WET_MODEL;
                    } else {
                        grainModelLoc = GRAIN_PELLETS_MODEL;
                        bouncePellets = true;
                    }
                } else {
                    grainModelLoc = (fine && progress >= 0.65F) ? GRAIN_FLOUR_MODEL : GRAIN_POWDER_MODEL;
                }
            } else {
                // Dough being shaped on the mesh into Nwasser or Mhammes
                if (progress < 0.60F) {
                    grainModelLoc = GRAIN_WET_MODEL;
                    overlayItem = input;
                    overlayScale = 0.34F * (1.0F - 0.4F * progress);
                } else if (fine) {
                    grainModelLoc = GRAIN_POWDER_MODEL;
                    overlayItem = new ItemStack(ModItems.RAW_NWASSER.get());
                    overlayScale = 0.36F;
                } else {
                    grainModelLoc = GRAIN_PELLETS_MODEL;
                    bouncePellets = true;
                }
            }
        }

        // Render the 3D grain bed model
        if (grainModelLoc != null) {
            float pelletHop = bouncePellets ? Math.abs(Mth.sin(phase * 2.0F)) * 0.018F * energy : 0.0F;
            poseStack.pushPose();
            poseStack.translate(lagX, pelletHop, lagZ);
            BakedModel grainModel = mc.getModelManager().getModel(grainModelLoc);
            mc.getBlockRenderer().getModelRenderer().renderModel(
                    poseStack.last(), buffer.getBuffer(RenderType.solid()), sieve.getBlockState(), grainModel,
                    1.0F, 1.0F, 1.0F, packedLight, packedOverlay, ModelData.EMPTY, RenderType.solid());
            poseStack.popPose();
        }

        // Optional flat item details (wheat stalks / dough / Nwasser squares)
        if (!overlayItem.isEmpty()) {
            ItemRenderer itemRenderer = mc.getItemRenderer();
            int count = Math.min(2, Math.max(1, overlayItem.getCount()));
            for (int i = 0; i < count; i++) {
                poseStack.pushPose();
                poseStack.translate(0.5D + lagX, 0.175D + i * 0.012D, 0.5D + lagZ);
                poseStack.mulPose(Axis.YP.rotationDegrees(i * 55.0F + phase * 18.0F * energy));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.scale(overlayScale, overlayScale, overlayScale);
                itemRenderer.renderStatic(overlayItem, ItemDisplayContext.FIXED, packedLight, packedOverlay,
                        poseStack, buffer, sieve.getLevel(), (int) sieve.getBlockPos().asLong() + i);
                poseStack.popPose();
            }
        }
    }
}
