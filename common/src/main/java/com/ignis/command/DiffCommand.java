package com.ignis.command;

import com.ignis.core.Commit;
import com.ignis.core.CommitManager;
import com.ignis.core.DiffManager;
import com.ignis.core.Result;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class DiffCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("ignis")
                .then(Commands.literal("diff")
                    .then(Commands.argument("commit", StringArgumentType.string())
                        .suggests(CommandSupport.COMMIT_NAMES)

                        // /ignis diff "<commit>"  ->  that commit compared with the world right now
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            String worldPath = CommandSupport.worldPath(source);
                            CommitManager.Lookup found = new CommitManager()
                                .find(worldPath, StringArgumentType.getString(context, "commit"));
                            if (found.commit() == null) {
                                return CommandSupport.reply(source, Result.failure(found.error()), false);
                            }
                            Commit commit = found.commit();
                            // Write the world to disk first so the comparison sees your latest edits
                            source.getLevel().getServer().saveEverything(true, true, true);
                            return CommandSupport.reply(source,
                                new DiffManager().diffWithCurrent(worldPath, commit.id(), commit.label()), false);
                        })

                        // /ignis diff "<commit>" "<other>"  ->  two commits compared with each other
                        .then(Commands.argument("other", StringArgumentType.string())
                            .suggests(CommandSupport.COMMIT_NAMES)
                            .executes(context -> {
                                CommandSourceStack source = context.getSource();
                                String worldPath = CommandSupport.worldPath(source);
                                CommitManager manager = new CommitManager();
                                CommitManager.Lookup a = manager.find(worldPath, StringArgumentType.getString(context, "commit"));
                                if (a.commit() == null) {
                                    return CommandSupport.reply(source, Result.failure(a.error()), false);
                                }
                                CommitManager.Lookup b = manager.find(worldPath, StringArgumentType.getString(context, "other"));
                                if (b.commit() == null) {
                                    return CommandSupport.reply(source, Result.failure(b.error()), false);
                                }
                                return CommandSupport.reply(source, new DiffManager().diff(worldPath,
                                    a.commit().id(), a.commit().label(),
                                    b.commit().id(), b.commit().label()), false);
                            })
                        )
                    )
                )
        );
    }
}
