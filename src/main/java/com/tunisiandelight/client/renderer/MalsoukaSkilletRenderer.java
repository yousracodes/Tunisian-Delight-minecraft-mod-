package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.blockentity.MalsoukaSkilletBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Draws the dough film: one more quarter of the disc per dab, browning as it cooks. */
public class MalsoukaSkilletRenderer implements BlockEntityRenderer<MalsoukaSkilletBlockEntity> {
    private static final ResourceLocation FILM =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/malsouka_film");

    /** Which quarter (x, z) each dab covers, going around the pan. */
    private static final int[][] QUARTERS = { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 0, 1 } };

    private static final float[] RAW = { 1.0F, 1.0F, 1.0F };
    private static final float[] READY = { 1.0F, 0.86F, 0.62F };
    private static final float[] BURNT = { 0.38F, 0.24F, 0.14F };

    public MalsoukaSkilletRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(MalsoukaSkilletBlockEntity skillet, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(FILM);
        VertexConsumer consumer = buffer.getBuffer(RenderType.cutout());
        Matrix4f mat = poseStack.last().pose();

        float[] color = filmColor(skillet, partialTick);
        // The film loosens from the pan once it is ready to lift
        float y = (skillet.isReady() ? 1.35F : 1.1F) / 16.0F;

        for (int i = 0; i < Math.min(skillet.getDabs(), QUARTERS.length); i++) {
            float x0 = QUARTERS[i][0] * 0.5F;
            float z0 = QUARTERS[i][1] * 0.5F;
            vertex(consumer, mat, sprite, x0, y, z0 + 0.5F, color, packedLight, packedOverlay);
            vertex(consumer, mat, sprite, x0 + 0.5F, y, z0 + 0.5F, color, packedLight, packedOverlay);
            vertex(consumer, mat, sprite, x0 + 0.5F, y, z0, color, packedLight, packedOverlay);
            vertex(consumer, mat, sprite, x0, y, z0, color, packedLight, packedOverlay);
        }
    }

    private static float[] filmColor(MalsoukaSkilletBlockEntity skillet, float partialTick) {
        if (!skillet.isComplete()) {
            return RAW;
        }
        float time = skillet.getTimer() + partialTick;
        int ready = MalsoukaSkilletBlockEntity.READY_TICKS;
        if (time < ready) {
            return mix(RAW, READY, time / ready);
        }
        // Stays golden for the first half of the window, then darkens towards burnt
        float middle = (ready + MalsoukaSkilletBlockEntity.BURN_TICKS) / 2.0F;
        return mix(READY, BURNT, (time - middle) / (MalsoukaSkilletBlockEntity.BURN_TICKS - middle));
    }

    private static float[] mix(float[] from, float[] to, float amount) {
        float t = Mth.clamp(amount, 0.0F, 1.0F);
        return new float[] { Mth.lerp(t, from[0], to[0]), Mth.lerp(t, from[1], to[1]), Mth.lerp(t, from[2], to[2]) };
    }

    private static void vertex(VertexConsumer consumer, Matrix4f mat, TextureAtlasSprite sprite,
                               float x, float y, float z, float[] color, int light, int overlay) {
        consumer.vertex(mat, x, y, z)
                .color(color[0], color[1], color[2], 1.0F)
                .uv(sprite.getU(x * 16.0F), sprite.getV(z * 16.0F))
                .overlayCoords(overlay).uv2(light).normal(0, 1, 0).endVertex();
    }
}
