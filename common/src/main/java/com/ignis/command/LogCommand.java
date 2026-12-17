package com.ignis.command;

import com.ignis.core.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class LogCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ignis")
            .then(Commands.literal("log")
                .executes(context -> show(context.getSource(), false))
                .then(Commands.literal("all")
                    .executes(context -> show(context.getSource(), true)))));
    }

    private static int show(CommandSourceStack source, boolean all) {
        return CommandSupport.reply(source, new CommitManager().getLog(CommandSupport.worldPath(source), all), false);
    }
}
