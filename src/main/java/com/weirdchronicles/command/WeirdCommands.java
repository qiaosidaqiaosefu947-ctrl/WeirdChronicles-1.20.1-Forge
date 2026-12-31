package com.weirdchronicles.command;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.registry.ModDimensions;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.weirdchronicles.dimension.DemonSealTowerService;
import com.weirdchronicles.dimension.DimensionStructureService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

public class WeirdCommands {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("wc")
            .requires(src -> src.hasPermission(2))
            .then(Commands.literal("tp")
                .then(Commands.argument("dimension", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        java.util.List<String> dims = new java.util.ArrayList<>(ModDimensions.ALL.keySet());
                        dims.add(0, "overworld");
                        return SharedSuggestionProvider.suggest(dims, builder);
                    })
                    .executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                        String dimName = StringArgumentType.getString(ctx, "dimension");
                        ResourceKey<Level> key = "overworld".equals(dimName) ? Level.OVERWORLD : ModDimensions.ALL.get(dimName);
                        if (key == null) {
                            ctx.getSource().sendFailure(Component.translatable("command." + WeirdChroniclesMod.MOD_ID + ".tp.fail", dimName));
                            return 0;
                        }
                        ServerLevel target = player.server.getLevel(key);
                        if (target == null) {
                            ctx.getSource().sendFailure(Component.translatable("command." + WeirdChroniclesMod.MOD_ID + ".tp.fail", dimName));
                            return 0;
                        }
                        if (!"overworld".equals(dimName)) {
                            DimensionStructureService.ensureDimensionStructures(target, dimName);
                        }
                        double tx = 0.5, ty = 100.0, tz = 0.5;
                        if ("demon_seal".equals(dimName)) {
                            tx = 32.5; ty = 5.0; tz = 32.5;
                        } else if ("naihe_bridge".equals(dimName)) {
                            tx = 28.5; ty = 70.0; tz = 17.5;
                        } else {
                            target.getChunk(0, 0);
                            int topY = target.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
                            ty = Math.max(target.getMinBuildHeight() + 4, topY + 1);
                        }
                        player.teleportTo(target, tx, ty, tz, player.getYRot(), player.getXRot());
                        ctx.getSource().sendSuccess(() -> Component.translatable("command." + WeirdChroniclesMod.MOD_ID + ".tp.success", dimName), false);
                        return 1;
                    })))
            .then(Commands.literal("tower")
                .then(Commands.argument("floor", IntegerArgumentType.integer(1, 12))
                    .executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                        DemonSealTowerService.joinFloor(player, IntegerArgumentType.getInteger(ctx, "floor"));
                        return 1;
                    })))
            .then(Commands.literal("info")
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                        int[] m = data.getMoney();
                        ctx.getSource().sendSuccess(() -> Component.literal(
                            String.format("境界: %s %d级 (见闻 %d) | 货币: %d金 %d银 %d铜 | 护盾: %.0f/%.0f",
                                data.getRankTitle(), data.getRankLevel(), data.getRankExp(),
                                m[2], m[1], m[0], data.getCurrentShield(), data.getMaxShield())
                        ), false);
                    });
                    return 1;
                }))
        );
    }
}
