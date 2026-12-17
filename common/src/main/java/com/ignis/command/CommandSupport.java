package com.ignis.command;

import com.ignis.core.BranchManager;
import com.ignis.core.CommitManager;
import com.ignis.core.Result;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;

/** Small helpers shared by the commands that work with commit names. */
public class CommandSupport {

    /** Tab-completion for commit names. Names with spaces are offered in quotes. */
    public static final SuggestionProvider<CommandSourceStack> COMMIT_NAMES = (context, builder) -> {
        List<String> names = new CommitManager().listCommitNames(worldPath(context.getSource()));
        return SharedSuggestionProvider.suggest(
                names.stream().map(CommandSupport::quoteIfNeeded).toList(), builder);
    };

    /** Tab-completion for branch names. */
    public static final SuggestionProvider<CommandSourceStack> BRANCH_NAMES = (context, builder) ->
            SharedSuggestionProvider.suggest(new BranchManager().listBranchNames(worldPath(context.getSource())), builder);

    /** Writes everything in memory to disk so snapshots and comparisons see the latest edits. */
    public static void save(CommandSourceStack source) {
        source.getLevel().getServer().saveEverything(true, true, true);
    }

    public static String worldPath(CommandSourceStack source) {
        return source.getLevel().getServer().getWorldPath(LevelResource.ROOT).toString();
    }

    /** Shows a Result in chat: success in normal style, failure in red. */
    public static int reply(CommandSourceStack source, Result result, boolean broadcastToOps) {
        if (result.ok()) {
            source.sendSuccess(() -> Component.literal(result.message()), broadcastToOps);
            return 1;
        }
        source.sendFailure(Component.literal(result.message()));
        return 0;
    }

    /** Names made only of simple characters can be typed as they are; anything else needs quotes. */
    static String quoteIfNeeded(String name) {
        if (name.matches("[A-Za-z0-9_.+-]+")) return name;
        return "\"" + name.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
