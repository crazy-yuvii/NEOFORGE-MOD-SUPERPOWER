package com.draco.superpowers.client.renderer;

import com.draco.superpowers.entity.FallingMeteorEntity;
import com.draco.superpowers.item.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class FallingMeteorRenderer extends EntityRenderer<FallingMeteorEntity> {
    private static final ItemStack MAGMA = new ItemStack(Items.MAGMA_BLOCK);

    public FallingMeteorRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(FallingMeteorEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
        float rot = (entity.tickCount + partialTick) * 14.0f;

        poseStack.pushPose();
        poseStack.translate(0.0, 0.9, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(rot));
        poseStack.mulPose(Axis.XP.rotationDegrees(rot * 0.7f));
        poseStack.scale(2.6f, 2.6f, 2.6f);
        Minecraft.getInstance().getItemRenderer().renderStatic(
            MAGMA, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
            poseStack, buffer, entity.level(), entity.getId()
        );
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0.0, 0.9, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(-rot * 1.4f));
        poseStack.scale(3.1f, 3.1f, 3.1f);
        Minecraft.getInstance().getItemRenderer().renderStatic(
            new ItemStack(ModItems.orbFor(entity.getPower())), ItemDisplayContext.FIXED,
            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
            poseStack, buffer, entity.level(), entity.getId()
        );
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(FallingMeteorEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
