package com.draco.superpowers.power;

import com.draco.superpowers.entity.FallingMeteorEntity;
import com.draco.superpowers.entity.MeteorCoreEntity;
import com.draco.superpowers.entity.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class MeteorManager {
    public enum Difficulty {
        EASY(2, 35.0, 6.0),
        NORMAL(3, 55.0, 8.0),
        HARD(4, 80.0, 10.5),
        EXTREME(6, 120.0, 13.5);

        public final int guardianCount;
        public final double guardianHp;
        public final double guardianDamage;

        Difficulty(int guardianCount, double guardianHp, double guardianDamage) {
            this.guardianCount = guardianCount;
            this.guardianHp = guardianHp;
            this.guardianDamage = guardianDamage;
        }

        public static Difficulty byName(String raw) {
            if (raw == null || raw.isEmpty()) return HARD;
            for (Difficulty d : values()) {
                if (d.name().equalsIgnoreCase(raw)) return d;
            }
            return HARD;
        }
    }

    public static void tickServer(MinecraftServer server) {
        // Reserved for scheduled SMP meteor events if expanded later
    }

    public static void spawnMeteor(ServerLevel sl, Vec3 targetPos, PowerType power, int craterRadius, Difficulty difficulty) {
        if (power == null) {
            PowerType[] all = PowerType.values();
            power = all[ThreadLocalRandom.current().nextInt(all.length)];
        }

        // Snap Y to safe surface if targetPos is inside solid blocks
        BlockPos bp = BlockPos.containing(targetPos);
        int surfaceY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bp.getX(), bp.getZ());
        double finalY = targetPos.y < surfaceY - 4 ? targetPos.y : surfaceY;
        Vec3 impact = new Vec3(targetPos.x, finalY, targetPos.z);

        FallingMeteorEntity meteor = ModEntities.FALLING_METEOR.get().create(sl);
        if (meteor == null) return;

        // Spawn 95 blocks up and angled diagonally for dramatic sky streak
        double offsetX = ThreadLocalRandom.current().nextDouble(-28.0, 28.0);
        double offsetZ = ThreadLocalRandom.current().nextDouble(-28.0, 28.0);
        meteor.setPos(impact.x + offsetX, impact.y + 95.0, impact.z + offsetZ);
        meteor.configure(power, impact, craterRadius, difficulty);
        sl.addFreshEntity(meteor);

        sl.getServer().getPlayerList().broadcastSystemMessage(
            Component.literal("☄ INCOMING METEOR! ")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                .append(Component.literal(power.displayName() + " Core").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" [" + difficulty.name() + "] striking at ")
                    .withStyle(ChatFormatting.YELLOW))
                .append(Component.literal("X=" + (int) impact.x + ", Y=" + (int) impact.y + ", Z=" + (int) impact.z)
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)),
            false
        );
    }

    public static void spawnLandedCore(ServerLevel sl, Vec3 pos, PowerType power, Difficulty difficulty) {
        List<UUID> guardians = new ArrayList<>();
        int count = difficulty.guardianCount;

        for (int i = 0; i < count; i++) {
            double angle = (i / (double) count) * Math.PI * 2.0;
            double gx = pos.x + Math.cos(angle) * 4.5;
            double gz = pos.z + Math.sin(angle) * 4.5;
            Mob mob = createGuardian(sl, power, difficulty, i == 0);
            if (mob != null) {
                mob.setPos(gx, pos.y + 0.5, gz);
                mob.setPersistenceRequired();
                sl.addFreshEntity(mob);
                guardians.add(mob.getUUID());
            }
        }

        MeteorCoreEntity core = ModEntities.METEOR_CORE.get().create(sl);
        if (core != null) {
            core.setPos(pos.x, pos.y, pos.z);
            core.setup(power, guardians);
            sl.addFreshEntity(core);
        }
    }

    private static Mob createGuardian(ServerLevel sl, PowerType power, Difficulty diff, boolean isChampion) {
        Mob mob;
        if (!isChampion && power == PowerType.ELEMENTAL && ThreadLocalRandom.current().nextBoolean()) {
            Blaze b = EntityType.BLAZE.create(sl);
            mob = b;
        } else if (!isChampion && (power == PowerType.FLIGHT || power == PowerType.SPEED) && ThreadLocalRandom.current().nextBoolean()) {
            Breeze br = EntityType.BREEZE.create(sl);
            mob = br;
        } else {
            WitherSkeleton ws = EntityType.WITHER_SKELETON.create(sl);
            if (ws != null) {
                ws.setItemSlot(EquipmentSlot.HEAD, new ItemStack(isChampion ? Items.NETHERITE_HELMET : Items.DIAMOND_HELMET));
                ws.setItemSlot(EquipmentSlot.CHEST, new ItemStack(isChampion ? Items.NETHERITE_CHESTPLATE : Items.DIAMOND_CHESTPLATE));
                ws.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(isChampion ? Items.NETHERITE_SWORD : Items.DIAMOND_SWORD));
                ws.setDropChance(EquipmentSlot.HEAD, 0.0f);
                ws.setDropChance(EquipmentSlot.CHEST, 0.0f);
                ws.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
            }
            mob = ws;
        }

        if (mob == null) return null;

        double hp = diff.guardianHp * (isChampion ? 1.5 : 1.0);
        var maxHpAttr = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHpAttr != null) maxHpAttr.setBaseValue(hp);
        mob.setHealth((float) hp);

        var dmgAttr = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmgAttr != null) dmgAttr.setBaseValue(diff.guardianDamage);

        mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 99999, 0, false, false));
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 99999, 0, false, false));

        String title = isChampion ? "☄ " + power.displayName() + " Champion" : "☄ Meteor Guardian";
        mob.setCustomName(Component.literal(title).withStyle(isChampion ? ChatFormatting.GOLD : ChatFormatting.RED, ChatFormatting.BOLD));
        mob.setCustomNameVisible(true);
        return mob;
    }

    public static int clearAllMeteors(ServerLevel sl) {
        int removed = 0;
        List<Entity> toRemove = new ArrayList<>();
        for (Entity e : sl.getAllEntities()) {
            if (e instanceof MeteorCoreEntity core) {
                for (UUID gid : core.getGuardianUuids()) {
                    Entity g = sl.getEntity(gid);
                    if (g != null) toRemove.add(g);
                }
                toRemove.add(core);
            } else if (e instanceof FallingMeteorEntity) {
                toRemove.add(e);
            }
        }
        for (Entity e : toRemove) {
            e.discard();
            removed++;
        }
        return removed;
    }
}
