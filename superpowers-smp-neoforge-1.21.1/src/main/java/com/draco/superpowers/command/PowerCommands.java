package com.draco.superpowers.command;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.power.MeteorManager;
import com.draco.superpowers.power.PowerType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class PowerCommands {
    private static final SuggestionProvider<CommandSourceStack> POWER_SUGGESTIONS = (ctx, builder) -> {
        List<String> names = new ArrayList<>();
        names.add("random");
        for (PowerType p : PowerType.values()) names.add(p.id());
        return SharedSuggestionProvider.suggest(names, builder);
    };

    private static final SuggestionProvider<CommandSourceStack> DIFF_SUGGESTIONS = (ctx, builder) ->
        SharedSuggestionProvider.suggest(List.of("easy", "normal", "hard", "extreme"), builder);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // /meteor spawn <power|random> [pos] [craterRadius] [difficulty]
        // /meteor aim <power|random> [craterRadius] [difficulty]
        // /meteor clear
        dispatcher.register(Commands.literal("meteor")
            .requires(src -> src.hasPermission(2))
            .then(Commands.literal("spawn")
                .then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_SUGGESTIONS)
                    .executes(ctx -> spawnAt(ctx.getSource(), StringArgumentType.getString(ctx, "power"),
                        ctx.getSource().getPosition(), 4, "hard"))
                    .then(Commands.argument("pos", Vec3Argument.vec3())
                        .executes(ctx -> spawnAt(ctx.getSource(), StringArgumentType.getString(ctx, "power"),
                            Vec3Argument.getVec3(ctx, "pos"), 4, "hard"))
                        .then(Commands.argument("craterRadius", IntegerArgumentType.integer(0, 12))
                            .executes(ctx -> spawnAt(ctx.getSource(), StringArgumentType.getString(ctx, "power"),
                                Vec3Argument.getVec3(ctx, "pos"), IntegerArgumentType.getInteger(ctx, "craterRadius"), "hard"))
                            .then(Commands.argument("difficulty", StringArgumentType.word()).suggests(DIFF_SUGGESTIONS)
                                .executes(ctx -> spawnAt(ctx.getSource(), StringArgumentType.getString(ctx, "power"),
                                    Vec3Argument.getVec3(ctx, "pos"),
                                    IntegerArgumentType.getInteger(ctx, "craterRadius"),
                                    StringArgumentType.getString(ctx, "difficulty"))))))))
            .then(Commands.literal("aim")
                .then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_SUGGESTIONS)
                    .executes(ctx -> spawnAim(ctx.getSource(), StringArgumentType.getString(ctx, "power"), 4, "hard"))
                    .then(Commands.argument("craterRadius", IntegerArgumentType.integer(0, 12))
                        .executes(ctx -> spawnAim(ctx.getSource(), StringArgumentType.getString(ctx, "power"),
                            IntegerArgumentType.getInteger(ctx, "craterRadius"), "hard"))
                        .then(Commands.argument("difficulty", StringArgumentType.word()).suggests(DIFF_SUGGESTIONS)
                            .executes(ctx -> spawnAim(ctx.getSource(), StringArgumentType.getString(ctx, "power"),
                                IntegerArgumentType.getInteger(ctx, "craterRadius"),
                                StringArgumentType.getString(ctx, "difficulty")))))))
            .then(Commands.literal("clear")
                .executes(ctx -> {
                    int n = MeteorManager.clearAllMeteors(ctx.getSource().getLevel());
                    ctx.getSource().sendSuccess(() -> Component.literal("Cleared " + n + " meteor entities & guardians.").withStyle(ChatFormatting.YELLOW), true);
                    return n;
                }))
        );

        // /powers give|remove|clear|list|config
        dispatcher.register(Commands.literal("powers")
            .requires(src -> src.hasPermission(2))
            .then(Commands.literal("give")
                .then(Commands.argument("player", EntityArgument.player())
                    .then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_SUGGESTIONS)
                        .executes(ctx -> {
                            ServerPlayer sp = EntityArgument.getPlayer(ctx, "player");
                            PowerType p = PowerType.byId(StringArgumentType.getString(ctx, "power"));
                            if (p == null) {
                                ctx.getSource().sendFailure(Component.literal("Unknown power. Use: flight, speed, strength, elemental, phasing, jean_grey"));
                                return 0;
                            }
                            PlayerPowerData updated = ModAttachments.get(sp).withAddedTier(p, ModConfig.INSTANCE.maxPowerTier);
                            ModAttachments.set(sp, updated);
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                "Granted " + p.displayName() + " (Tier " + updated.getTier(p) + ") to " + sp.getGameProfile().getName()
                            ).withStyle(ChatFormatting.GREEN), true);
                            return 1;
                        }))))
            .then(Commands.literal("remove")
                .then(Commands.argument("player", EntityArgument.player())
                    .then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_SUGGESTIONS)
                        .executes(ctx -> {
                            ServerPlayer sp = EntityArgument.getPlayer(ctx, "player");
                            PowerType p = PowerType.byId(StringArgumentType.getString(ctx, "power"));
                            if (p == null) return 0;
                            ModAttachments.set(sp, ModAttachments.get(sp).withRemovedTier(p));
                            ctx.getSource().sendSuccess(() -> Component.literal("Removed 1 tier of " + p.displayName()).withStyle(ChatFormatting.YELLOW), true);
                            return 1;
                        }))))
            .then(Commands.literal("clear")
                .then(Commands.argument("player", EntityArgument.player())
                    .executes(ctx -> {
                        ServerPlayer sp = EntityArgument.getPlayer(ctx, "player");
                        ModAttachments.set(sp, PlayerPowerData.EMPTY);
                        ctx.getSource().sendSuccess(() -> Component.literal("Cleared all powers for " + sp.getGameProfile().getName()).withStyle(ChatFormatting.YELLOW), true);
                        return 1;
                    })))
            .then(Commands.literal("config")
                .then(Commands.literal("pvpDrop")
                    .then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(ctx -> {
                            ModConfig.INSTANCE.pvpDropOrbOnDeath = BoolArgumentType.getBool(ctx, "enabled");
                            ModConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("pvpDrop = " + ModConfig.INSTANCE.pvpDropOrbOnDeath).withStyle(ChatFormatting.AQUA), true);
                            return 1;
                        })))
                .then(Commands.literal("griefing")
                    .then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(ctx -> {
                            ModConfig.INSTANCE.allowBlockGriefing = BoolArgumentType.getBool(ctx, "enabled");
                            ModConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("griefing = " + ModConfig.INSTANCE.allowBlockGriefing).withStyle(ChatFormatting.AQUA), true);
                            return 1;
                        })))
                .then(Commands.literal("ritualSeconds")
                    .then(Commands.argument("seconds", IntegerArgumentType.integer(3, 25))
                        .executes(ctx -> {
                            ModConfig.INSTANCE.ritualSeconds = IntegerArgumentType.getInteger(ctx, "seconds");
                            ModConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("ritualSeconds = " + ModConfig.INSTANCE.ritualSeconds + "s").withStyle(ChatFormatting.AQUA), true);
                            return 1;
                        })))
                .then(Commands.literal("energyRegen")
                    .then(Commands.argument("multiplier", FloatArgumentType.floatArg(0.2f, 5.0f))
                        .executes(ctx -> {
                            ModConfig.INSTANCE.energyRegenMultiplier = FloatArgumentType.getFloat(ctx, "multiplier");
                            ModConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("energyRegen = " + ModConfig.INSTANCE.energyRegenMultiplier + "x").withStyle(ChatFormatting.AQUA), true);
                            return 1;
                        }))))
        );
    }

    private static int spawnAt(CommandSourceStack src, String powerName, Vec3 pos, int crater, String diffName) {
        ServerLevel sl = src.getLevel();
        PowerType p = "random".equalsIgnoreCase(powerName) ? null : PowerType.byId(powerName);
        if (!"random".equalsIgnoreCase(powerName) && p == null) {
            src.sendFailure(Component.literal("Unknown power: " + powerName));
            return 0;
        }
        MeteorManager.spawnMeteor(sl, pos, p, crater, MeteorManager.Difficulty.byName(diffName));
        return 1;
    }

    private static int spawnAim(CommandSourceStack src, String powerName, int crater, String diffName) {
        if (!(src.getEntity() instanceof ServerPlayer sp)) {
            return spawnAt(src, powerName, src.getPosition(), crater, diffName);
        }
        Vec3 eye = sp.getEyePosition();
        Vec3 end = eye.add(sp.getLookAngle().scale(150.0));
        BlockHitResult hit = sp.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, sp));
        Vec3 target = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : end;
        return spawnAt(src, powerName, target, crater, diffName);
    }
}
