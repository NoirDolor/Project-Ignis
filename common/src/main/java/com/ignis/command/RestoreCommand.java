package com.ignis.command;

import com.ignis.core.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class RestoreCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ignis")
            .then(Commands.literal("restore")
                .then(Commands.argument("commit", StringArgumentType.string())
                    .suggests(CommandSupport.COMMIT_NAMES)
                    .executes(context -> {
                        CommandSourceStack source = context.getSource();
                        String worldPath = CommandSupport.worldPath(source);
                        CommitManager.Lookup found = new CommitManager()
                            .find(worldPath, StringArgumentType.getString(context, "commit"));
                        if (found.commit() == null) {
                            return CommandSupport.reply(source, Result.failure(found.error()), false);
                        }
                        Commit commit = found.commit();
                        CommandSupport.save(source);
                        Result result = new RestoreManager().restoreSnapshot(worldPath, commit.id());
                        if (!result.ok()) return CommandSupport.reply(source, result, false);
                        return CommandSupport.reply(source, Result.success("World restored to " + commit.label() + ". "
                            + "Rejoin the world if some chunks look unchanged. "
                            + "Your previous world state is kept in .ignis/backup until the next restore or checkout."), true);
                    }))));
    }
}
