package github.yifei.heliolune.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import github.yifei.heliolune.gameplay.HelioluneEclipseWarp;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Unprivileged command triggered by clicking the eclipse warp chat message.
 * All validation happens in {@link HelioluneEclipseWarp#warp(ServerPlayer, MinecraftServer)}.
 */
public final class HelioluneEclipseWarpCommand {
    private HelioluneEclipseWarpCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(HelioluneEclipseWarp.COMMAND_NAME)
                .executes(HelioluneEclipseWarpCommand::run));
    }

    private static int run(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        if (server == null) {
            source.sendFailure(Component.translatable("heliolune.command.no_server"));
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.translatable("heliolune.eclipse.warp.player_only"));
            return 0;
        }
        HelioluneEclipseWarp.WarpResult result = HelioluneEclipseWarp.warp(player, server);
        switch (result.status()) {
            case OK -> {
                HelioluneEclipseWarp.Target target = result.target();
                source.sendSuccess(() -> Component.translatable("heliolune.eclipse.warp.success",
                        target.blockX(), target.blockY(), target.blockZ()), false);
                return Command.SINGLE_SUCCESS;
            }
            case DISABLED -> source.sendFailure(
                    Component.translatable("heliolune.eclipse.warp.disabled"));
            case NO_ACTIVE_ECLIPSE -> source.sendFailure(
                    Component.translatable("heliolune.eclipse.warp.no_active"));
            case NOT_OVERWORLD -> source.sendFailure(
                    Component.translatable("heliolune.eclipse.warp.not_overworld"));
            case NOT_ALLOWED -> source.sendFailure(
                    Component.translatable("heliolune.eclipse.warp.not_allowed"));
            case NO_TARGET -> source.sendFailure(
                    Component.translatable("heliolune.eclipse.warp.no_target"));
            case FAILED -> source.sendFailure(
                    Component.translatable("heliolune.eclipse.warp.failed"));
        }
        return 0;
    }
}
