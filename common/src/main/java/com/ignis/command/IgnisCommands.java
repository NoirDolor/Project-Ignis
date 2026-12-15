package com.ignis.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

public class IgnisCommands {
    public static void registerAll(CommandDispatcher<CommandSourceStack> dispatcher) {
        InitCommand.register(dispatcher);
        CommitCommand.register(dispatcher);
        LogCommand.register(dispatcher);
        BranchCommand.register(dispatcher);
        CheckoutCommand.register(dispatcher);
        StatusCommand.register(dispatcher);
        RestoreCommand.register(dispatcher);
        DiffCommand.register(dispatcher);
    }
}