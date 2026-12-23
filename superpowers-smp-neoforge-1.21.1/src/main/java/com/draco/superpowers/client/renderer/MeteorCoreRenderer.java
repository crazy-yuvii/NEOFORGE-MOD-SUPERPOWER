package com.draco.superpowers.client.renderer;

import com.draco.superpowers.entity.MeteorCoreEntity;
import com.draco.superpowers.item.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class MeteorCoreRenderer extends EntityRenderer<MeteorCoreEntity> {
    public MeteorCoreRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(MeteorCoreEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
        float time = entity.tickCount + partialTick;
        int color = entity.isShielded() ? 0xFFEF4444 : entity.getPower().argbColor();

        // Tall cinematic sky beam visible across the SMP
        poseStack.pushPose();
        poseStack.translate(-0.5, 0.2, -0.5);
        BeaconRenderer.renderBeaconBeam(
            poseStack, buffer, BeaconRenderer.BEAM_LOCATION, partialTick, 1.0f,
            entity.level().getGameTime(), 0, 140, color, 0.16f, 0.22f
        );
        poseStack.popPose();

        // Hovering rotating Power Core Orb
        poseStack.pushPose();
        double bob = Math.sin(time * 0.12) * 0.18;
        poseStack.translate(0.0, 1.1 + bob, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees((time * 4.5f) % 360.0f));
        float scale = 1.55f + entity.getAbsorbProgress() * 0.5f;
        poseStack.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(
            new ItemStack(ModItems.orbFor(entity.getPower())), ItemDisplayContext.FIXED,
            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
            poseStack, buffer, entity.level(), entity.getId()
        );
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(MeteorCoreEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
