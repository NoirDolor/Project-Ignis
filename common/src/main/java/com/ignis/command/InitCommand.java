package com.ignis.command;

import com.ignis.core.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class InitCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ignis")
            .then(Commands.literal("init").executes(context -> {
                CommandSourceStack source = context.getSource();
                String worldPath = CommandSupport.worldPath(source);
                if (RepositoryValidator.isRepository(worldPath)) {
                    return CommandSupport.reply(source, Result.failure("Ignis repository already initialized."), false);
                }
                new RepositoryManager().initRepository(worldPath);
                return CommandSupport.reply(source, Result.success("Ignis repository initialized."), true);
            })));
    }
}
