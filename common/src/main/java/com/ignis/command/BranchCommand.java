package com.ignis.command;

import com.ignis.core.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class BranchCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ignis")
            .then(Commands.literal("branch")
                .executes(context -> CommandSupport.reply(context.getSource(),
                    new BranchManager().listBranches(CommandSupport.worldPath(context.getSource())), false))
                .then(Commands.literal("delete")
                    .then(Commands.argument("name", StringArgumentType.word())
                        .suggests(CommandSupport.BRANCH_NAMES)
                        .executes(context -> CommandSupport.reply(context.getSource(),
                            new BranchManager().deleteBranch(CommandSupport.worldPath(context.getSource()),
                                StringArgumentType.getString(context, "name")), true))))
                .then(Commands.argument("name", StringArgumentType.word())
                    .executes(context -> CommandSupport.reply(context.getSource(),
                        new BranchManager().createBranch(CommandSupport.worldPath(context.getSource()),
                            StringArgumentType.getString(context, "name"), null), true))
                    .then(Commands.literal("from")
                        .then(Commands.argument("commit", StringArgumentType.string())
                            .suggests(CommandSupport.COMMIT_NAMES)
                            .executes(context -> CommandSupport.reply(context.getSource(),
                                new BranchManager().createBranch(CommandSupport.worldPath(context.getSource()),
                                    StringArgumentType.getString(context, "name"),
                                    StringArgumentType.getString(context, "commit")), true)))))));
    }
}
