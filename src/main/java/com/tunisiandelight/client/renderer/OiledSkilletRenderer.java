package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tunisiandelight.blockentity.OiledSkilletBlockEntity;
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

public class OiledSkilletRenderer implements BlockEntityRenderer<OiledSkilletBlockEntity> {
    private static final ResourceLocation WATER_STILL = new ResourceLocation("minecraft", "block/water_still");

    private static final double[][] SLOT_OFFSETS = {
            { -0.17D, -0.17D },
            {  0.17D, -0.17D },
            { -0.17D,  0.17D },
            {  0.17D,  0.17D }
    };

    public OiledSkilletRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(OiledSkilletBlockEntity skillet, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        long gameTime = skillet.getLevel() != null ? skillet.getLevel().getGameTime() : 0L;
        float oilY = skillet.getOilSurfaceY();

        // 1. Render shimmering golden cooking oil inside the Farmer's Delight skillet pan
        if (skillet.getOilLevel() > 0) {
            TextureAtlasSprite sprite = Minecraft.getInstance()
                    .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                    .apply(WATER_STILL);

            float r = 0.88F;
            float g = 0.68F;
            float b = 0.12F;
            float a = 0.88F;

            float shimmer = skillet.isHeated()
                    ? (float) Math.sin((gameTime + partialTick) * 0.45F) * 0.004F
                    : 0.0F;

            poseStack.pushPose();
            VertexConsumer consumer = buffer.getBuffer(RenderType.translucent());
            Matrix4f mat = poseStack.last().pose();
            float min = 2.0F / 16.0F;
            float max = 14.0F / 16.0F;
            float y = oilY + shimmer;

            consumer.vertex(mat, min, y, max).color(r, g, b, a).uv(sprite.getU0(), sprite.getV1()).overlayCoords(packedOverlay).uv2(packedLight).normal(0, 1, 0).endVertex();
            consumer.vertex(mat, max, y, max).color(r, g, b, a).uv(sprite.getU1(), sprite.getV1()).overlayCoords(packedOverlay).uv2(packedLight).normal(0, 1, 0).endVertex();
            consumer.vertex(mat, max, y, min).color(r, g, b, a).uv(sprite.getU1(), sprite.getV0()).overlayCoords(packedOverlay).uv2(packedLight).normal(0, 1, 0).endVertex();
            consumer.vertex(mat, min, y, min).color(r, g, b, a).uv(sprite.getU0(), sprite.getV0()).overlayCoords(packedOverlay).uv2(packedLight).normal(0, 1, 0).endVertex();
            poseStack.popPose();
        }

        // 2. Render up to 4 frying items bobbing & sizzling in the golden oil
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        for (int i = 0; i < OiledSkilletBlockEntity.FRY_SLOTS; i++) {
            ItemStack stack = skillet.getItems().get(i);
            if (stack.isEmpty()) {
                continue;
            }
            boolean frying = skillet.isHeated() && skillet.getOilLevel() > 0 && !skillet.isSlotCooked(i);
            double bob = frying ? Math.sin((gameTime + partialTick) * 0.6D + i * 1.7D) * 0.008D : 0.0D;
            float jitterRot = frying ? (float) Math.sin((gameTime + partialTick) * 0.8D + i) * 4.0F : 0.0F;

            poseStack.pushPose();
            poseStack.translate(0.5D + SLOT_OFFSETS[i][0], Math.max(0.09D, oilY + 0.01D + bob), 0.5D + SLOT_OFFSETS[i][1]);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(i * 42.0F + jitterRot));
            poseStack.scale(0.36F, 0.36F, 0.36F);
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                    packedLight, packedOverlay, poseStack, buffer, skillet.getLevel(), i);
            poseStack.popPose();
        }
    }
}
