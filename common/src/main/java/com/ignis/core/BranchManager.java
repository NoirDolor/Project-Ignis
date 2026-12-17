package com.ignis.core;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class BranchManager {

    private static final Pattern VALID_NAME = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    private static final String NAME_RULES = "Branch names can only use letters, numbers, - and _ (max 32 characters).";

    /** Creates a branch pointing at a commit. Without fromRef it starts at the current branch's newest commit. */
    public Result createBranch(String worldPath, String branchName, String fromRef) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        if (!repo.exists()) return Result.failure(IgnisRepo.NOT_INITIALIZED);
        if (!VALID_NAME.matcher(branchName).matches()) return Result.failure(NAME_RULES);
        if (repo.branchExists(branchName)) return Result.failure("Branch \"" + branchName + "\" already exists.");

        Commit start = null;
        if (fromRef != null) {
            CommitManager.Lookup found = new CommitManager().find(worldPath, fromRef);
            if (found.commit() == null) return Result.failure(found.error());
            start = found.commit();
        } else {
            start = repo.loadCommits().get(repo.branchHead(repo.currentBranch()));
        }

        try {
            repo.setBranchHead(branchName, start == null ? "" : start.id());
        } catch (IOException e) {
            return Result.failure("Could not create the branch: " + e.getMessage());
        }
        return Result.success("Created branch " + branchName + " at "
                + (start == null ? "no commit yet" : start.label())
                + ". You are still on " + repo.currentBranch() + " - use /ignis checkout " + branchName + " to switch.");
    }

    /** Switches branch and loads that branch's newest commit into the world. */
    public Result checkoutBranch(String worldPath, String branchName) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        if (!repo.exists()) return Result.failure(IgnisRepo.NOT_INITIALIZED);
        if (!VALID_NAME.matcher(branchName).matches() || !repo.branchExists(branchName)) {
            return Result.failure("Branch \"" + branchName + "\" does not exist.");
        }
        if (repo.currentBranch().equals(branchName)) {
            return Result.success("Already on branch " + branchName + ".");
        }

        String headId = repo.branchHead(branchName);
        String restored = "This branch has no commits yet, so the world was left as it is.";
        if (!headId.isEmpty()) {
            Commit head = repo.loadCommits().get(headId);
            if (head == null) {
                return Result.failure("Branch \"" + branchName + "\" points to a commit that no longer exists.");
            }
            Result r = new RestoreManager().restoreSnapshot(worldPath, headId);
            if (!r.ok()) return Result.failure("Checkout cancelled: " + r.message());
            restored = "World restored to " + head.label() + ". Rejoin the world if some chunks look unchanged. "
                    + "Your previous world state is kept in .ignis/backup until the next restore or checkout.";
        }

        try {
            repo.setCurrentBranch(branchName);
        } catch (IOException e) {
            return Result.failure("The world was restored but the branch could not be switched: " + e.getMessage());
        }
        return Result.success("Switched to branch " + branchName + ". " + restored);
    }

    public Result listBranches(String worldPath) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        if (!repo.exists()) return Result.failure(IgnisRepo.NOT_INITIALIZED);
        List<String> names = repo.branchNames();
        if (names.isEmpty()) return Result.success("No branches found.");

        String current = repo.currentBranch();
        Map<String, Commit> commits = repo.loadCommits();
        StringBuilder sb = new StringBuilder("Branches:\n");
        for (String name : names) {
            Commit head = commits.get(repo.branchHead(name));
            sb.append(name.equals(current) ? "* " : "  ").append(name).append("  ->  ")
                    .append(head == null ? "(no commits)" : head.label()).append("\n");
        }
        return Result.success(sb.toString().stripTrailing());
    }

    /** Deletes a branch and the commits that exist only on it. Commits shared with other branches stay. */
    public Result deleteBranch(String worldPath, String branchName) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        if (!repo.exists()) return Result.failure(IgnisRepo.NOT_INITIALIZED);
        if (!VALID_NAME.matcher(branchName).matches() || !repo.branchExists(branchName)) {
            return Result.failure("Branch \"" + branchName + "\" does not exist.");
        }
        if (repo.currentBranch().equals(branchName)) {
            return Result.failure("Cannot delete the branch you are on. Check out another branch first.");
        }

        Map<String, Commit> all = repo.loadCommits();
        CommitManager.BranchView view = CommitManager.branchView(all, repo.branchHead(branchName), branchName);

        Set<String> needed = new HashSet<>();
        for (String other : repo.branchNames()) {
            if (!other.equals(branchName)) needed.addAll(CommitManager.ancestors(all, repo.branchHead(other)));
        }
        List<Commit> removable = view.own().stream().filter(c -> !needed.contains(c.id())).toList();

        long freed = CommitManager.purge(repo, all, removable);
        repo.branchFile(branchName).delete();

        int kept = view.own().size() - removable.size();
        return Result.success("Deleted branch " + branchName + ". Removed " + removable.size() + " commit(s), freed "
                + SnapshotManager.formatSize(freed) + "."
                + (kept > 0 ? " " + kept + " commit(s) stay because other branches build on them." : ""));
    }

    public List<String> listBranchNames(String worldPath) {
        return new IgnisRepo(worldPath).branchNames();
    }
}
