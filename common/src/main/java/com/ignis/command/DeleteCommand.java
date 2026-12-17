package com.ignis.command;

import com.ignis.core.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class DeleteCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ignis")
            .then(Commands.literal("delete")
                .then(Commands.argument("commit", StringArgumentType.string())
                    .suggests(CommandSupport.COMMIT_NAMES)
                    .executes(context -> CommandSupport.reply(context.getSource(),
                        new CommitManager().deleteCommit(CommandSupport.worldPath(context.getSource()),
                            StringArgumentType.getString(context, "commit")), true)))));
    }
}
