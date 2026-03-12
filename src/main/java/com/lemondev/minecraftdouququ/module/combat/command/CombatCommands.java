package com.lemondev.minecraftdouququ.module.combat.command;

import com.lemondev.minecraftdouququ.module.combat.runtime.CombatRuntime;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import java.util.Collection;

public final class CombatCommands {
    private CombatCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register(CombatCommands::registerInternal);
    }

    private static void registerInternal(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess registryAccess, CommandManager.RegistrationEnvironment environment) {
        dispatcher.register(CommandManager.literal("douququ")
                .requires(source -> source.getEntity() == null || source.getEntity() instanceof ServerPlayerEntity)
                .then(CommandManager.literal("reset")
                        .executes(CombatCommands::resetSelf)
                        .then(CommandManager.argument("targets", EntityArgumentType.players())
                                .executes(CombatCommands::resetTargets))
                        .then(CommandManager.literal("all")
                                .executes(CombatCommands::resetAll)))
                .then(CommandManager.literal("duel")
                        .then(CommandManager.literal("status")
                                .executes(CombatCommands::duelStatus))
                        .then(CommandManager.literal("power")
                                .executes(CombatCommands::duelPower)))
                .then(CommandManager.literal("config")
                        .then(CommandManager.literal("reload")
                                .executes(CombatCommands::reloadConfig))));
    }

    private static int resetSelf(CommandContext<ServerCommandSource> context) {
        if (!(context.getSource().getEntity() instanceof ServerPlayerEntity player)) {
            context.getSource().sendError(Text.literal("控制台请使用 /douququ reset <targets>"));
            return 0;
        }
        CombatRuntime.get().resetPlayer(player, 0);
        context.getSource().sendFeedback(() -> Text.literal("已重置自身战斗数据"), false);
        return 1;
    }

    private static int resetTargets(CommandContext<ServerCommandSource> context) {
        Collection<ServerPlayerEntity> players;
        try {
            players = EntityArgumentType.getPlayers(context, "targets");
        } catch (CommandSyntaxException e) {
            context.getSource().sendError(Text.literal("目标玩家解析失败"));
            return 0;
        }
        for (ServerPlayerEntity player : players) {
            CombatRuntime.get().resetPlayer(player, 0);
        }
        context.getSource().sendFeedback(() -> Text.literal("已重置玩家数量: " + players.size()), true);
        return players.size();
    }

    private static int resetAll(CommandContext<ServerCommandSource> context) {
        CombatRuntime.get().resetAll(context.getSource().getServer());
        context.getSource().sendFeedback(() -> Text.literal("已重置全部战斗数据与阵营标记"), true);
        return 1;
    }

    private static int duelStatus(CommandContext<ServerCommandSource> context) {
        var server = context.getSource().getServer();
        CombatRuntime.DuelSnapshot snapshot = CombatRuntime.get().duelSnapshot(server);
        CombatRuntime.DuelPowerSnapshot power = CombatRuntime.get().duelPowerSnapshot(server);
        context.getSource().sendFeedback(() -> Text.literal(
                "当前决斗状态 - 红方存活: " + snapshot.redAlive()
                        + "，蓝方存活: " + snapshot.blueAlive()
                        + "，当前胜者: " + snapshot.winner()
                        + "，红方战力: " + String.format("%.0f", power.redPower())
                        + "，蓝方战力: " + String.format("%.0f", power.bluePower())
                        + "，战力差: " + String.format("%.1f%%", power.diffPercent())), false);
        return 1;
    }

    private static int duelPower(CommandContext<ServerCommandSource> context) {
        CombatRuntime.DuelPowerSnapshot power = CombatRuntime.get().duelPowerSnapshot(context.getSource().getServer());
        context.getSource().sendFeedback(() -> Text.literal(
                "战力评估 - 红方: " + String.format("%.0f", power.redPower())
                        + "，蓝方: " + String.format("%.0f", power.bluePower())
                        + "，领先阵营: " + power.leader()
                        + "，差值: " + String.format("%.1f%%", power.diffPercent())), false);
        return 1;
    }

    private static int reloadConfig(CommandContext<ServerCommandSource> context) {
        var report = CombatRuntime.get().reloadGrowthConfig(context.getSource().getServer());
        context.getSource().sendFeedback(() -> Text.literal(
                "已热重载成长配置 - 生物配置: " + report.loadedProfiles()
                        + "，管理员覆盖: " + report.adminOverrides()
                        + "，管理员配置启用: " + (report.adminConfigEnabled() ? "是" : "否")), true);
        return 1;
    }
}
