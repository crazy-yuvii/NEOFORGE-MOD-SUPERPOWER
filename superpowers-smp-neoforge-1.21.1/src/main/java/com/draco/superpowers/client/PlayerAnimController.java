package com.draco.superpowers.client;

import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.power.AnimationType;
import com.draco.superpowers.power.PowerType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

public final class PlayerAnimController {
    private static final float DEG = (float) (Math.PI / 180.0);

    public static AnimationType resolveEffectiveAnim(Player player, PlayerPowerData data, ClientPowerState.AnimInstance inst) {
        if (data.isSpinCharging()) return AnimationType.SPIN_CHARGE;
        if (inst.type == AnimationType.AWAKENING_CHARGE || inst.type == AnimationType.AWAKENING_BURST) return inst.type;
        if (inst.type != AnimationType.NONE && inst.maxDurationTicks > 0) return inst.type;
        if (data.isPhasing()) return AnimationType.PHASE_GLIDE;
        if (data.flightActive() && player.getAbilities().flying && !player.onGround()) {
            double horizSq = player.getDeltaMovement().horizontalDistanceSqr();
            return (horizSq > 0.015 || data.flightBoostTicks() > 0)
                ? AnimationType.IRON_MAN_FLY
                : AnimationType.HOVER_IDLE;
        }
        if (data.speedAuraActive() && player.isSprinting() && !player.isInWater()) {
            return AnimationType.SPEED_RUN;
        }
        if (inst.type == AnimationType.TK_GRAB) return AnimationType.TK_GRAB;
        if (data.mindReadActive() && data.activePower() == PowerType.JEAN_GREY) return AnimationType.MIND_READ;
        return inst.type;
    }

    /**
     * Applies full-body 3D transforms (Shaktimaan Spin-Up, Iron Man horizontal flight & banking,
     * levitation, speedster forward lean, crater slam dive) to 3rd-person player model ONLY.
     * 1st-person camera stays 100% steady!
     */
    public static void applyBodyTransform(Player player, PoseStack poseStack, float partialTick) {
        PlayerPowerData data = ClientPowerState.getData(player.getUUID());
        ClientPowerState.AnimInstance inst = ClientPowerState.getAnim(player.getUUID());
        AnimationType anim = resolveEffectiveAnim(player, data, inst);

        float time = player.tickCount + partialTick;

        // Smooth Iron Man flight blend factor
        float targetFly = (anim == AnimationType.IRON_MAN_FLY) ? 1.0f : 0.0f;
        inst.flyBlend = Mth.lerp(0.18f, inst.flyBlend, targetFly);

        switch (anim) {
            case SPIN_CHARGE -> {
                float prog = data.spinProgress();
                // Accelerating cyclone RPM: slow -> blistering tornado spin at 3.0s!
                float degPerFrame = 8.0f + prog * prog * 48.0f;
                inst.spinAccumDeg = (inst.spinAccumDeg + degPerFrame) % 360.0f;
                poseStack.translate(0.0, prog * 0.45, 0.0);
                poseStack.mulPose(Axis.YP.rotationDegrees(inst.spinAccumDeg));
            }
            case IRON_MAN_FLY -> {
                float pitch = Mth.clamp(player.getViewXRot(partialTick), -65.0f, 65.0f);
                float yawNow = player.getViewYRot(partialTick);
                float yawDelta = Mth.wrapDegrees(yawNow - inst.lastYaw);
                inst.lastYaw = yawNow;
                inst.bankDeg = Mth.lerp(0.15f, inst.bankDeg, Mth.clamp(yawDelta * 4.5f, -35.0f, 35.0f));

                poseStack.translate(0.0, 0.9, 0.0);
                poseStack.mulPose(Axis.XP.rotationDegrees((78.0f + pitch * 0.45f) * inst.flyBlend));
                poseStack.mulPose(Axis.ZP.rotationDegrees(inst.bankDeg * inst.flyBlend));
                poseStack.translate(0.0, -0.9, 0.0);
            }
            case HOVER_IDLE -> {
                poseStack.translate(0.0, 0.14 + Math.sin(time * 0.12) * 0.08, 0.0);
            }
            case AWAKENING_CHARGE -> {
                poseStack.translate(0.0, 0.35 + Math.sin(time * 0.18) * 0.12, 0.0);
                poseStack.mulPose(Axis.YP.rotationDegrees((time * 4.0f) % 360.0f));
            }
            case MIND_CONTROL -> {
                poseStack.translate(0.0, 0.35 + Math.sin(time * 0.2) * 0.08, 0.0);
            }
            case SPEED_RUN -> {
                poseStack.mulPose(Axis.XP.rotationDegrees(24.0f));
            }
            case SLAM_LEAP -> {
                float divePitch = player.getDeltaMovement().y < -0.1 ? 45.0f : -18.0f;
                poseStack.translate(0.0, 0.9, 0.0);
                poseStack.mulPose(Axis.XP.rotationDegrees(divePitch));
                poseStack.translate(0.0, -0.9, 0.0);
            }
            case HERO_LANDING, SLAM_IMPACT -> {
                poseStack.translate(0.0, -0.32, 0.0);
            }
            case PHASE_GLIDE -> {
                poseStack.mulPose(Axis.XP.rotationDegrees(15.0f));
                poseStack.translate(Math.sin(time * 1.4) * 0.03, 0.0, 0.0);
            }
            default -> {}
        }
    }

    /**
     * Applies smooth custom limb keyframes to head, torso, arms, and legs + syncs outer skin layers.
     */
    public static void applyLimbPose(Player player, PlayerModel<?> model, float ageInTicks) {
        PlayerPowerData data = ClientPowerState.getData(player.getUUID());
        ClientPowerState.AnimInstance inst = ClientPowerState.getAnim(player.getUUID());
        AnimationType anim = resolveEffectiveAnim(player, data, inst);
        if (anim == AnimationType.NONE) return;

        float t = inst.ageTicks + (ageInTicks - (int) ageInTicks);
        float p = inst.maxDurationTicks > 0 ? Mth.clamp(t / inst.maxDurationTicks, 0f, 1f) : 1f;

        switch (anim) {
            case SPIN_CHARGE -> {
                // Iconic Shaktimaan Spin Pose: Right arm straight skyward, Left arm braced at waist!
                model.rightArm.xRot = -175.0f * DEG;
                model.rightArm.zRot = 8.0f * DEG;
                model.leftArm.xRot = -20.0f * DEG;
                model.leftArm.zRot = -42.0f * DEG;
                model.rightLeg.xRot = 4.0f * DEG;
                model.leftLeg.xRot = -4.0f * DEG;
                model.head.xRot = -10.0f * DEG;
            }
            case IRON_MAN_FLY -> {
                // Iron Man Horizontal Flight: Arms swept ~25° back from body, head looking forward, legs straight!
                model.head.xRot = -65.0f * DEG;
                model.rightArm.xRot = 18.0f * DEG;
                model.rightArm.zRot = 24.0f * DEG;
                model.leftArm.xRot = 18.0f * DEG;
                model.leftArm.zRot = -24.0f * DEG;
                model.rightLeg.xRot = 6.0f * DEG;
                model.rightLeg.zRot = 4.0f * DEG;
                model.leftLeg.xRot = 6.0f * DEG;
                model.leftLeg.zRot = -4.0f * DEG;
            }
            case HOVER_IDLE -> {
                float breathe = Mth.sin(ageInTicks * 0.12f) * 6.0f * DEG;
                model.rightArm.xRot = 8.0f * DEG;
                model.rightArm.zRot = 20.0f * DEG + breathe;
                model.leftArm.xRot = 8.0f * DEG;
                model.leftArm.zRot = -20.0f * DEG - breathe;
                model.rightLeg.xRot = 14.0f * DEG;
                model.leftLeg.xRot = 22.0f * DEG;
            }
            case HERO_LANDING, SLAM_IMPACT -> {
                // Classic 3-Point Superhero Landing: Right fist slammed to ground, left arm swept back, kneeling!
                float ease = 1.0f - (p * p * 0.35f);
                model.body.xRot = 32.0f * DEG * ease;
                model.head.xRot = -20.0f * DEG * ease;
                model.rightArm.xRot = -55.0f * DEG * ease;
                model.rightArm.zRot = -10.0f * DEG;
                model.leftArm.xRot = 42.0f * DEG * ease;
                model.leftArm.zRot = -35.0f * DEG;
                model.rightLeg.xRot = -68.0f * DEG * ease;
                model.leftLeg.xRot = 52.0f * DEG * ease;
            }
            case SPEED_RUN -> {
                float swing = Mth.sin(ageInTicks * 1.35f);
                model.rightArm.xRot = swing * 75.0f * DEG;
                model.leftArm.xRot = -swing * 75.0f * DEG;
                model.rightLeg.xRot = -swing * 65.0f * DEG;
                model.leftLeg.xRot = swing * 65.0f * DEG;
            }
            case TIME_BLUR_BLITZ -> {
                // Blistering multi-hit alternating speedster punches!
                float punch = Mth.sin(ageInTicks * 2.6f);
                model.rightArm.xRot = (-95.0f + punch * 38.0f) * DEG;
                model.leftArm.xRot = (-95.0f - punch * 38.0f) * DEG;
                model.body.yRot = punch * 22.0f * DEG;
            }
            case TITAN_PUNCH -> {
                float swing = Mth.sin(p * (float) Math.PI);
                model.body.yRot = (-25.0f + swing * 65.0f) * DEG;
                model.rightArm.xRot = -95.0f * DEG * swing;
                model.rightArm.yRot = -25.0f * DEG * swing;
                model.leftArm.xRot = 30.0f * DEG * swing;
            }
            case SLAM_LEAP -> {
                // Both fists locked overhead ready to smash!
                model.rightArm.xRot = -165.0f * DEG;
                model.rightArm.zRot = -12.0f * DEG;
                model.leftArm.xRot = -165.0f * DEG;
                model.leftArm.zRot = 12.0f * DEG;
                model.rightLeg.xRot = 25.0f * DEG;
                model.leftLeg.xRot = -25.0f * DEG;
            }
            case FIRE_BLAST -> {
                float k = Mth.sin(p * (float) Math.PI);
                model.rightArm.xRot = (-95.0f - k * 15.0f) * DEG;
                model.rightArm.zRot = 8.0f * DEG;
                model.leftArm.xRot = 25.0f * DEG * k;
            }
            case INFERNO_NOVA -> {
                if (p < 0.4f) {
                    // Cross arms inward charging
                    model.rightArm.xRot = -60.0f * DEG;
                    model.rightArm.yRot = 42.0f * DEG;
                    model.leftArm.xRot = -60.0f * DEG;
                    model.leftArm.yRot = -42.0f * DEG;
                } else {
                    // Explosive 360 open-arm burst
                    model.rightArm.xRot = -95.0f * DEG;
                    model.rightArm.zRot = 70.0f * DEG;
                    model.leftArm.xRot = -95.0f * DEG;
                    model.leftArm.zRot = -70.0f * DEG;
                    model.head.xRot = -25.0f * DEG;
                }
            }
            case STORM_CALL -> {
                if (p < 0.5f) {
                    // Raise both arms skyward summoning lightning
                    model.rightArm.xRot = -170.0f * DEG;
                    model.rightArm.zRot = 18.0f * DEG;
                    model.leftArm.xRot = -170.0f * DEG;
                    model.leftArm.zRot = -18.0f * DEG;
                    model.head.xRot = -30.0f * DEG;
                } else {
                    // Slash downward as lightning strikes!
                    model.rightArm.xRot = -65.0f * DEG;
                    model.leftArm.xRot = -65.0f * DEG;
                }
            }
            case STEALTH_SWIPE -> {
                float s = Mth.sin(p * (float) Math.PI);
                model.rightArm.xRot = -75.0f * DEG * s;
                model.rightArm.yRot = (40.0f - p * 95.0f) * DEG;
            }
            case PHASE_GLIDE -> {
                model.rightArm.xRot = 28.0f * DEG;
                model.rightArm.zRot = 14.0f * DEG;
                model.leftArm.xRot = 28.0f * DEG;
                model.leftArm.zRot = -14.0f * DEG;
            }
            case PHANTOM_AMBUSH -> {
                float s = Mth.sin(p * (float) Math.PI);
                model.rightArm.xRot = -110.0f * DEG * s;
                model.leftArm.xRot = -85.0f * DEG * s;
            }
            case MIND_READ -> {
                // Jean Grey Mind Reading: Two fingers raised to the right temple!
                model.rightArm.xRot = -128.0f * DEG;
                model.rightArm.yRot = -24.0f * DEG;
                model.rightArm.zRot = -18.0f * DEG;
            }
            case MIND_CONTROL -> {
                // Jean Grey Mind Control: Both palms pushed forward pulsing psychic waves
                float pulse = Mth.sin(ageInTicks * 0.45f) * 8.0f * DEG;
                model.rightArm.xRot = -92.0f * DEG + pulse;
                model.rightArm.zRot = 14.0f * DEG;
                model.leftArm.xRot = -92.0f * DEG - pulse;
                model.leftArm.zRot = -14.0f * DEG;
                model.rightLeg.xRot = 14.0f * DEG;
                model.leftLeg.xRot = 20.0f * DEG;
            }
            case TK_GRAB -> {
                model.rightArm.xRot = -105.0f * DEG;
                model.rightArm.zRot = 10.0f * DEG;
            }
            case TK_THROW -> {
                float s = Mth.sin(p * (float) Math.PI);
                model.rightArm.xRot = -90.0f * DEG;
                model.rightArm.zRot = (10.0f + s * 55.0f) * DEG;
                model.leftArm.xRot = -90.0f * DEG;
                model.leftArm.zRot = (-10.0f - s * 55.0f) * DEG;
            }
            case AWAKENING_CHARGE -> {
                float wave = Mth.sin(ageInTicks * 0.25f) * 8.0f * DEG;
                model.head.xRot = -32.0f * DEG;
                model.rightArm.xRot = -115.0f * DEG;
                model.rightArm.zRot = 58.0f * DEG + wave;
                model.leftArm.xRot = -115.0f * DEG;
                model.leftArm.zRot = -58.0f * DEG - wave;
                model.rightLeg.xRot = 18.0f * DEG;
                model.leftLeg.xRot = 12.0f * DEG;
            }
            case AWAKENING_BURST -> {
                if (p < 0.3f) {
                    model.rightArm.xRot = -65.0f * DEG;
                    model.rightArm.yRot = 45.0f * DEG;
                    model.leftArm.xRot = -65.0f * DEG;
                    model.leftArm.yRot = -45.0f * DEG;
                } else {
                    model.head.xRot = -25.0f * DEG;
                    model.rightArm.xRot = -95.0f * DEG;
                    model.rightArm.zRot = 82.0f * DEG;
                    model.leftArm.xRot = -95.0f * DEG;
                    model.leftArm.zRot = -82.0f * DEG;
                }
            }
            default -> {}
        }

        // Sync outer 3D skin layers cleanly
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
}
