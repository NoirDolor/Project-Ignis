package com.ignis.command;

import com.ignis.core.CommitManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;

public class CommitCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("ignis")
                .then(Commands.literal("commit")
                    .then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(context -> {
                            String name = StringArgumentType.getString(context, "name");
                            ServerLevel level = context.getSource().getLevel();
                            String worldPath = CommandSupport.worldPath(context.getSource());
                            // Write the world to disk first so the snapshot has your latest edits
                            level.getServer().saveEverything(true, true, true);
                            return CommandSupport.reply(context.getSource(),
                                new CommitManager().createCommit(worldPath, name), true);
                        })
                    )
                )
        );
    }
}
