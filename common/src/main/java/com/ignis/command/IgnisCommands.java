package com.ignis.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** Registers every /ignis command. Both the NeoForge and the Fabric entrypoint call registerAll. */
public class IgnisCommands {

    /** Permission level needed to use /ignis (4 = operators with full permissions). */
    public static final int REQUIRED_LEVEL = 4;

    public static void registerAll(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Must come first: when several classes register "ignis", the first root's permission check is the one kept.
        dispatcher.register(Commands.literal("ignis").requires(IgnisCommands::allowed));

        InitCommand.register(dispatcher);
        CommitCommand.register(dispatcher);
        LogCommand.register(dispatcher);
        BranchCommand.register(dispatcher);
        CheckoutCommand.register(dispatcher);
        StatusCommand.register(dispatcher);
        RestoreCommand.register(dispatcher);
        DiffCommand.register(dispatcher);
        DeleteCommand.register(dispatcher);
    }

    /** Operators, or the owner of a singleplayer world even when cheats are off. */
    private static boolean allowed(CommandSourceStack source) {
        if (source.hasPermission(REQUIRED_LEVEL)) return true;
        return source.getEntity() instanceof ServerPlayer player
                && source.getServer().isSingleplayerOwner(player.getGameProfile());
    }
}
