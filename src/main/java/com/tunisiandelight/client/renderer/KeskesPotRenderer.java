package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tunisiandelight.blockentity.KeskesPotBlockEntity;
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

public class KeskesPotRenderer implements BlockEntityRenderer<KeskesPotBlockEntity> {
    private static final ResourceLocation WATER_STILL = new ResourceLocation("minecraft", "block/water_still");

    public KeskesPotRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(KeskesPotBlockEntity pot, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        long gameTime = pot.getLevel() != null ? pot.getLevel().getGameTime() : 0L;
        float liquidY = pot.getLiquidHeight();

        // 1. Render water / simmering broth surface
        if (pot.getWaterLevel() > 0) {
            TextureAtlasSprite sprite = Minecraft.getInstance()
                    .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                    .apply(WATER_STILL);

            // Clear blue water when plain; warm spiced broth tint when ingredients are simmering
            float r = pot.hasIngredients() ? 0.82F : 0.24F;
            float g = pot.hasIngredients() ? 0.42F : 0.56F;
            float b = pot.hasIngredients() ? 0.16F : 0.88F;
            float a = pot.hasIngredients() ? 0.92F : 0.80F;

            float boilRipple = pot.isBoiling()
                    ? (float) Math.sin((gameTime + partialTick) * 0.35F) * 0.008F
                    : 0.0F;

            poseStack.pushPose();
            VertexConsumer consumer = buffer.getBuffer(RenderType.translucent());
            Matrix4f mat = poseStack.last().pose();
            float min = 3.5F / 16.0F;
            float max = 12.5F / 16.0F;
            float y = liquidY + boilRipple;

            consumer.vertex(mat, min, y, max).color(r, g, b, a).uv(sprite.getU0(), sprite.getV1()).overlayCoords(packedOverlay).uv2(packedLight).normal(0, 1, 0).endVertex();
            consumer.vertex(mat, max, y, max).color(r, g, b, a).uv(sprite.getU1(), sprite.getV1()).overlayCoords(packedOverlay).uv2(packedLight).normal(0, 1, 0).endVertex();
            consumer.vertex(mat, max, y, min).color(r, g, b, a).uv(sprite.getU1(), sprite.getV0()).overlayCoords(packedOverlay).uv2(packedLight).normal(0, 1, 0).endVertex();
            consumer.vertex(mat, min, y, min).color(r, g, b, a).uv(sprite.getU0(), sprite.getV0()).overlayCoords(packedOverlay).uv2(packedLight).normal(0, 1, 0).endVertex();
            poseStack.popPose();
        }

        // 2. Render floating stew ingredients inside the pot
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        for (int i = 0; i < KeskesPotBlockEntity.INGREDIENT_SLOTS; i++) {
            ItemStack stack = pot.getIngredients().get(i);
            if (stack.isEmpty()) {
                continue;
            }
            float angle = (i * 90.0F) + (pot.isBoiling() ? (gameTime + partialTick) * 0.6F : 0.0F);
            double rad = Math.toRadians(angle);
            double ox = 0.5D + Math.cos(rad) * 0.14D;
            double oz = 0.5D + Math.sin(rad) * 0.14D;
            double bob = pot.isBoiling() ? Math.sin((gameTime + partialTick) * 0.25D + i) * 0.015D : 0.0D;

            poseStack.pushPose();
            poseStack.translate(ox, Math.max(0.18D, liquidY - 0.02D + bob), oz);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(angle));
            poseStack.scale(0.28F, 0.28F, 0.28F);
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                    packedLight, packedOverlay, poseStack, buffer, pot.getLevel(), i);
            poseStack.popPose();
        }
    }
}
