package com.ignis.command;

import com.ignis.core.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class StatusCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ignis")
            .then(Commands.literal("status").executes(context -> {
                CommandSourceStack source = context.getSource();
                CommandSupport.save(source);
                return CommandSupport.reply(source, new CommitManager().getStatus(CommandSupport.worldPath(source)), false);
            })));
    }
}
