package com.tunisiandelight.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.PlatedFoodBlock;
import com.tunisiandelight.blockentity.PlatedFoodBlockEntity;
import com.tunisiandelight.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.Map;

public class PlatedFoodRenderer implements BlockEntityRenderer<PlatedFoodBlockEntity> {

    private static Map<Item, ResourceLocation> moundTextures;

    public PlatedFoodRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static ResourceLocation getMoundTexture(Item item) {
        if (moundTextures == null) {
            moundTextures = Map.of(
                    ModItems.LAMB_COUSCOUS.get(), new ResourceLocation(TunisianDelight.MOD_ID, "block/dish_lamb_couscous"),
                    ModItems.CHICKEN_COUSCOUS.get(), new ResourceLocation(TunisianDelight.MOD_ID, "block/dish_chicken_couscous"),
                    ModItems.FISH_COUSCOUS.get(), new ResourceLocation(TunisianDelight.MOD_ID, "block/dish_fish_couscous"),
                    ModItems.VEGETABLE_COUSCOUS.get(), new ResourceLocation(TunisianDelight.MOD_ID, "block/dish_vegetable_couscous"),
                    ModItems.MLOUKHIA.get(), new ResourceLocation(TunisianDelight.MOD_ID, "block/dish_mloukhia"),
                    ModItems.SLATA_MECHOUIA.get(), new ResourceLocation(TunisianDelight.MOD_ID, "block/dish_slata_mechouia"),
                    ModItems.OMMEK_HOURIA.get(), new ResourceLocation(TunisianDelight.MOD_ID, "block/dish_ommek_houria")
            );
        }
        return moundTextures.get(item);
    }

    @Override
    public void render(PlatedFoodBlockEntity plated, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemStack stack = plated.getFoodItem();
        if (stack.isEmpty()) {
            return;
        }

        Direction facing = plated.getBlockState().getValue(PlatedFoodBlock.FACING);
        ResourceLocation moundTex = getMoundTexture(stack.getItem());

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.translate(-0.5D, 0.0D, -0.5D);

        if (moundTex != null) {
            // Render a real 3D stepped food mound textured directly from this dish's item colors
            TextureAtlasSprite sprite = Minecraft.getInstance()
                    .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                    .apply(moundTex);
            VertexConsumer vc = buffer.getBuffer(RenderType.solid());

            // Base food layer inside the ceramic plate rim (3..13, y 1.0..3.4)
            drawBox(poseStack, vc, sprite,
                    3.0F / 16.0F, 1.0F / 16.0F, 3.0F / 16.0F,
                    13.0F / 16.0F, 3.4F / 16.0F, 13.0F / 16.0F,
                    packedLight, packedOverlay);

            // Raised central mound / garnish dome (4.5..11.5, y 3.4..4.8) — flatter for Mloukhia stew
            boolean isStew = stack.is(ModItems.MLOUKHIA.get());
            if (!isStew) {
                drawBox(poseStack, vc, sprite,
                        4.5F / 16.0F, 3.4F / 16.0F, 4.5F / 16.0F,
                        11.5F / 16.0F, 4.8F / 16.0F, 11.5F / 16.0F,
                        packedLight, packedOverlay);
            }
        } else {
            // Flat / hand-held foods (Brik, Mlawi, Khobz Tabouna, Makroudh, Yoyo, Tajine Slice) rest in 3D on the plate
            ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
            poseStack.translate(0.5D, 1.6D / 16.0D, 0.5D);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.scale(0.62F, 0.62F, 0.85F);
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                    packedLight, packedOverlay, poseStack, buffer, plated.getLevel(), 0);
        }

        poseStack.popPose();
    }

    private static void drawBox(PoseStack poseStack, VertexConsumer vc, TextureAtlasSprite sprite,
                                float x1, float y1, float z1, float x2, float y2, float z2,
                                int light, int overlay) {
        Matrix4f m = poseStack.last().pose();
        float u0 = sprite.getU0(), u1 = sprite.getU1();
        float v0 = sprite.getV0(), v1 = sprite.getV1();

        quad(vc, m, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, u0, v0, u1, v1, 0, 1, 0, light, overlay);
        quad(vc, m, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, u0, v0, u1, v1, 0, 0, -1, light, overlay);
        quad(vc, m, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, u0, v0, u1, v1, 0, 0, 1, light, overlay);
        quad(vc, m, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, u0, v0, u1, v1, -1, 0, 0, light, overlay);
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
