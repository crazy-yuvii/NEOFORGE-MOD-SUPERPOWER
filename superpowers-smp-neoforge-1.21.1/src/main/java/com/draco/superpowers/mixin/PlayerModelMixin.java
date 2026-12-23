package com.draco.superpowers.mixin;

import com.draco.superpowers.client.PlayerAnimController;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim", at = @At("TAIL"), require = 0)
    private void superpowerssmp$applyCustomPose(
        T entity, float limbSwing, float limbSwingAmount, float ageInTicks,
        float netHeadYaw, float headPitch, CallbackInfo ci
    ) {
        if (entity instanceof Player player) {
            PlayerAnimController.applyLimbPose(player, (PlayerModel<?>) (Object) this, ageInTicks);
        }
    }
}
