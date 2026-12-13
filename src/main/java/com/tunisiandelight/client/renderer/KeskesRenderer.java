package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.blockentity.KeskesBlockEntity;
import com.tunisiandelight.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

public class KeskesRenderer implements BlockEntityRenderer<KeskesBlockEntity> {
    private static final ResourceLocation METAL_TEX =
            new ResourceLocation(TunisianDelight.MOD_ID, "block/keskes_metal");

    public KeskesRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(KeskesBlockEntity keskes, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        long gameTime = keskes.getLevel() != null ? keskes.getLevel().getGameTime() : 0L;
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();

        // 1. Render couscous mound inside the steamer (grows & puffs as it steams!)
        if (keskes.getRawGrainCount() > 0 || keskes.getReadyServings() > 0) {
            float fullness = keskes.getReadyServings() > 0
                    ? (keskes.getReadyServings() / 4.0F)
                    : (0.45F + 0.55F * keskes.getProgressRatio());
            float bounce = keskes.getFluffBounceAnim() * 0.14F;

            poseStack.pushPose();
            poseStack.translate(0.5D, 0.24D + fullness * 0.22D + bounce, 0.5D);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            float scale = 0.45F + fullness * 0.22F;
            poseStack.scale(scale, scale, 0.9F + fullness * 0.6F);
            itemRenderer.renderStatic(new ItemStack(ModItems.RAW_COUSCOUS.get()),
                    ItemDisplayContext.FIXED, packedLight, packedOverlay,
                    poseStack, buffer, keskes.getLevel(), 0);
            poseStack.popPose();
        }

        // 2. Render animated conical metal lid (rattles when steaming, tilts aside when opened!)
        float openFactor = keskes.getLidOpenAnim();
        float rattleTilt = 0.0F;
        float rattleLift = 0.0F;
        if (keskes.isSteaming() && openFactor < 0.1F) {
            float t = (gameTime + partialTick) * 0.9F;
            rattleTilt = (float) Math.sin(t) * 3.2F;
            rattleLift = Math.abs((float) Math.sin(t * 0.5F)) * 0.018F;
        }

        poseStack.pushPose();
        // Hinge around the back edge of the Keskes rim when opening
        poseStack.translate(0.5D, 11.0D / 16.0D + rattleLift, 13.5D / 16.0D);
        poseStack.mulPose(Axis.XP.rotationDegrees(-openFactor * 72.0F + rattleTilt));
        poseStack.translate(-0.5D, 0.0D, -13.5D / 16.0D);

        TextureAtlasSprite metal = Minecraft.getInstance()
                .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(METAL_TEX);
        VertexConsumer vc = buffer.getBuffer(RenderType.solid());

        // Lid rim disk (2..14, y 0..1.2)
        drawBox(poseStack, vc, metal, 2.0F / 16.0F, 0.0F, 2.0F / 16.0F, 14.0F / 16.0F, 1.2F / 16.0F, 14.0F / 16.0F, packedLight, packedOverlay);
        // Lid dome tier (4..12, y 1.2..2.8)
        drawBox(poseStack, vc, metal, 4.0F / 16.0F, 1.2F / 16.0F, 4.0F / 16.0F, 12.0F / 16.0F, 2.8F / 16.0F, 12.0F / 16.0F, packedLight, packedOverlay);
        // Lid knob handle (7..9, y 2.8..4.4)
        drawBox(poseStack, vc, metal, 7.0F / 16.0F, 2.8F / 16.0F, 7.0F / 16.0F, 9.0F / 16.0F, 4.4F / 16.0F, 9.0F / 16.0F, packedLight, packedOverlay);

        poseStack.popPose();
    }

    private static void drawBox(PoseStack poseStack, VertexConsumer vc, TextureAtlasSprite sprite,
                                float x1, float y1, float z1, float x2, float y2, float z2,
                                int light, int overlay) {
        Matrix4f m = poseStack.last().pose();
        float u0 = sprite.getU0(), u1 = sprite.getU1();
        float v0 = sprite.getV0(), v1 = sprite.getV1();

        // Top
        quad(vc, m, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, u0, v0, u1, v1, 0, 1, 0, light, overlay);
        // Bottom
        quad(vc, m, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, u0, v0, u1, v1, 0, -1, 0, light, overlay);
        // North
        quad(vc, m, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, u0, v0, u1, v1, 0, 0, -1, light, overlay);
        // South
        quad(vc, m, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, u0, v0, u1, v1, 0, 0, 1, light, overlay);
        // West
        quad(vc, m, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, u0, v0, u1, v1, -1, 0, 0, light, overlay);
        // East
        quad(vc, m, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, u0, v0, u1, v1, 1, 0, 0, light, overlay);
    }

    private static void quad(VertexConsumer vc, Matrix4f m,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float x4, float y4, float z4,
                             float u0, float v0, float u1, float v1,
                             float nx, float ny, float nz,
                             int light, int overlay) {
        vc.vertex(m, x1, y1, z1).color(1f, 1f, 1f, 1f).uv(u0, v1).overlayCoords(overlay).uv2(light).normal(nx, ny, nz).endVertex();
        vc.vertex(m, x2, y2, z2).color(1f, 1f, 1f, 1f).uv(u1, v1).overlayCoords(overlay).uv2(light).normal(nx, ny, nz).endVertex();
        vc.vertex(m, x3, y3, z3).color(1f, 1f, 1f, 1f).uv(u1, v0).overlayCoords(overlay).uv2(light).normal(nx, ny, nz).endVertex();
        vc.vertex(m, x4, y4, z4).color(1f, 1f, 1f, 1f).uv(u0, v0).overlayCoords(overlay).uv2(light).normal(nx, ny, nz).endVertex();
    }
}
