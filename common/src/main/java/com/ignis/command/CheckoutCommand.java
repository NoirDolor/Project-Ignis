package com.ignis.command;

import com.ignis.core.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class CheckoutCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ignis")
            .then(Commands.literal("checkout")
                .then(Commands.argument("branch", StringArgumentType.word())
                    .suggests(CommandSupport.BRANCH_NAMES)
                    .executes(context -> {
                        CommandSourceStack source = context.getSource();
                        CommandSupport.save(source);
                        return CommandSupport.reply(source, new BranchManager().checkoutBranch(
                            CommandSupport.worldPath(source), StringArgumentType.getString(context, "branch")), true);
                    }))));
    }
}
