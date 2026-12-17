package com.ignis.core;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class CommitManager {

    public static final int MAX_NAME_LENGTH = 64;

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    /** Result of looking a commit up by its name (or, as a fallback, its id). */
    public record Lookup(Commit commit, String error) {}

    /** The commits that belong to a branch (newest first) and the commit it was forked from. */
    record BranchView(List<Commit> own, Commit base) {}

    // ------------------------------------------------------------------ commit

    public Result createCommit(String worldPath, String rawName) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        if (!repo.exists()) return Result.failure(IgnisRepo.NOT_INITIALIZED);

        String name = normalize(rawName);
        if (name.isEmpty()) return Result.failure("Commit name cannot be empty.");
        if (name.length() > MAX_NAME_LENGTH) {
            return Result.failure("Commit name is too long (max " + MAX_NAME_LENGTH + " characters).");
        }
        for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) {
                return Result.failure("Commit name cannot contain control characters.");
            }
        }

        Map<String, Commit> all = repo.loadCommits();
        for (Commit existing : all.values()) {
            if (existing.message().trim().equalsIgnoreCase(name)) {
                return Result.failure("A commit named \"" + existing.message() + "\" already exists. "
                        + "Choose a different name, or free it with /ignis delete.");
            }
        }

        String branch = repo.currentBranch();
        String parent = repo.branchHead(branch);
        String id = newId(repo);

        // Snapshot first: if it fails we have not recorded a commit that has no data.
        Result snapshot = new SnapshotManager().createSnapshot(worldPath, id);
        if (!snapshot.ok()) return snapshot;

        Commit commit = new Commit(id, name, Instant.now().getEpochSecond(), parent.isEmpty() ? null : parent, branch);
        try {
            repo.writeCommit(commit);
            repo.setBranchHead(branch, id);
        } catch (IOException e) {
            SnapshotManager.deleteRecursive(repo.snapshotDir(id));
            repo.commitFile(id).delete();
            return Result.failure("Could not save the commit: " + e.getMessage());
        }

        long size = SnapshotManager.sizeOf(repo.snapshotDir(id));
        return Result.success("Committed " + commit.label() + " on branch " + branch
                + " (" + SnapshotManager.formatSize(size) + ").");
    }

    // ------------------------------------------------------------------ lookup

    public Lookup find(String worldPath, String ref) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        if (!repo.exists()) return new Lookup(null, IgnisRepo.NOT_INITIALIZED);

        String key = normalize(ref);
        if (key.isEmpty()) return new Lookup(null, "Commit name cannot be empty.");

        Map<String, Commit> all = repo.loadCommits();
        List<Commit> byName = new ArrayList<>();
        for (Commit c : all.values()) {
            if (c.message().trim().equalsIgnoreCase(key)) byName.add(c);
        }
        if (byName.size() == 1) return new Lookup(byName.get(0), null);
        if (byName.size() > 1) {
            StringBuilder ids = new StringBuilder();
            for (Commit c : byName) {
                if (ids.length() > 0) ids.append(", ");
                ids.append(c.id());
            }
            return new Lookup(null, "More than one commit is named \"" + key
                    + "\" (made before names had to be unique). Use an id instead: " + ids);
        }
        for (Commit c : all.values()) {
            if (c.id().equalsIgnoreCase(key)) return new Lookup(c, null);
        }
        return new Lookup(null, "No commit named \"" + key + "\". Use /ignis log all to see the names.");
    }

    /** Commit names oldest first, for tab completion. */
    public List<String> listCommitNames(String worldPath) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        List<String> names = new ArrayList<>();
        if (!repo.exists()) return names;
        for (Commit c : repo.loadCommits().values()) {
            if (!c.message().isBlank()) names.add(c.message());
        }
        return names;
    }

    // ------------------------------------------------------------------ log

    /** all = false: only the current branch's own commits. all = true: every commit on every branch. */
    public Result getLog(String worldPath, boolean all) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        if (!repo.exists()) return Result.failure(IgnisRepo.NOT_INITIALIZED);

        String branch = repo.currentBranch();
        String headId = repo.branchHead(branch);
        Map<String, Commit> commits = repo.loadCommits();
        StringBuilder sb = new StringBuilder();

        if (all) {
            if (commits.isEmpty()) return Result.success("No commits yet.");
            sb.append("All commits (").append(commits.size()).append("), oldest first:\n");
            int n = 1;
            for (Commit c : commits.values()) {
                sb.append(line(n++, c, true, c.id().equals(headId))).append("\n");
            }
            return Result.success(trimEnd(sb));
        }

        BranchView view = branchView(commits, headId, branch);
        sb.append("Branch ").append(branch).append(" - ").append(view.own().size()).append(" commit(s)");
        sb.append(", oldest first:\n");
        if (view.base() != null) {
            sb.append("  (forked from ").append(view.base().label())
                    .append(" on ").append(view.base().branch()).append(")\n");
        }
        if (view.own().isEmpty()) {
            sb.append("  No commits of its own yet.");
            if (view.base() != null) sb.append(" Active: ").append(view.base().label()).append(".");
            sb.append("\n");
            return Result.success(trimEnd(sb));
        }
        int n = 1;
        for (int i = view.own().size() - 1; i >= 0; i--) {
            Commit c = view.own().get(i);
            sb.append(line(n++, c, false, c.id().equals(headId))).append("\n");
        }
        sb.append("  (/ignis log all shows every branch)");
        return Result.success(sb.toString());
    }

    private String line(int n, Commit c, boolean showBranch, boolean active) {
        return String.format(Locale.ROOT, "%2d. %s  %s%s%s", n, c.label(), TIME.format(Instant.ofEpochSecond(c.timestamp())),
                showBranch ? "  (" + c.branch() + ")" : "", active ? "  <- active" : "");
    }

    private String trimEnd(StringBuilder sb) {
        return sb.toString().stripTrailing();
    }

    // ------------------------------------------------------------------ status

    public Result getStatus(String worldPath) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        if (!repo.exists()) return Result.failure(IgnisRepo.NOT_INITIALIZED);

        String branch = repo.currentBranch();
        String headId = repo.branchHead(branch);
        Map<String, Commit> commits = repo.loadCommits();
        Commit head = commits.get(headId);
        BranchView view = branchView(commits, headId, branch);

        StringBuilder sb = new StringBuilder("Ignis Status\n");
        sb.append("Branch: ").append(branch).append("\n");
        sb.append("Active commit: ").append(head == null ? "none yet" : head.label()).append("\n");
        sb.append("Commits on this branch: ").append(view.own().size())
                .append("   Total commits: ").append(commits.size());
        if (head != null) {
            int changed = new DiffManager().countChangesWithCurrent(worldPath, head.id());
            sb.append("\nChanges since the active commit: ");
            if (changed < 0) sb.append("unknown (its snapshot is missing)");
            else if (changed == 0) sb.append("none");
            else sb.append(changed).append(" region file(s) differ - see /ignis diff \"").append(head.message()).append("\"");
        }
        return Result.success(sb.toString());
    }

    // ------------------------------------------------------------------ delete

    public Result deleteCommit(String worldPath, String ref) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        if (!repo.exists()) return Result.failure(IgnisRepo.NOT_INITIALIZED);

        Lookup found = find(worldPath, ref);
        if (found.commit() == null) return Result.failure(found.error());
        Commit c = found.commit();

        String current = repo.currentBranch();
        for (String other : repo.branchNames()) {
            if (!other.equals(current) && c.id().equals(repo.branchHead(other))) {
                return Result.failure(c.label() + " is the latest commit of branch \"" + other + "\". "
                        + "Check out that branch and delete it there, or delete the branch first.");
            }
        }

        Map<String, Commit> all = repo.loadCommits();
        String note = "";
        try {
            if (c.id().equals(repo.branchHead(current))) {
                String newHead = c.parent() == null || !all.containsKey(c.parent()) ? "" : c.parent();
                repo.setBranchHead(current, newHead);
                Commit p = all.get(newHead);
                note = " Branch " + current + " now ends at " + (p == null ? "nothing (empty)" : p.label()) + ".";
            }
        } catch (IOException e) {
            return Result.failure("Could not update the branch: " + e.getMessage());
        }

        long freed = purge(repo, all, List.of(c));
        return Result.success("Deleted " + c.label() + ", freed " + SnapshotManager.formatSize(freed)
                + ". The name can be used again." + note);
    }

    // ------------------------------------------------------------------ shared helpers

    /** Removes commits and their snapshots; commits that pointed at them are re-linked. Returns bytes freed. */
    static long purge(IgnisRepo repo, Map<String, Commit> all, Collection<Commit> toRemove) {
        Set<String> removeIds = new HashSet<>();
        for (Commit c : toRemove) removeIds.add(c.id());

        for (Commit c : all.values()) {
            if (removeIds.contains(c.id())) continue;
            String p = c.parent();
            if (p == null || !removeIds.contains(p)) continue;
            int guard = 0;
            while (p != null && removeIds.contains(p) && guard++ < 100000) {
                Commit pc = all.get(p);
                p = pc == null ? null : pc.parent();
            }
            try {
                repo.writeCommit(new Commit(c.id(), c.message(), c.timestamp(), p, c.branch()));
            } catch (IOException ignored) {
                // leaves the old parent id in place; log tolerates a missing parent
            }
        }

        long freed = 0;
        for (Commit c : toRemove) {
            freed += SnapshotManager.sizeOf(repo.snapshotDir(c.id()));
            SnapshotManager.deleteRecursive(repo.snapshotDir(c.id()));
            repo.commitFile(c.id()).delete();
        }
        return freed;
    }

    /** Walks back from a branch's newest commit while the commits belong to that branch. */
    static BranchView branchView(Map<String, Commit> all, String headId, String branch) {
        List<Commit> own = new ArrayList<>();
        Commit base = null;
        Set<String> seen = new HashSet<>();
        String cursor = headId == null || headId.isEmpty() ? null : headId;
        while (cursor != null && seen.add(cursor)) {
            Commit c = all.get(cursor);
            if (c == null) break;
            if (c.branch().equals(branch)) {
                own.add(c);
                cursor = c.parent();
            } else {
                base = c;
                break;
            }
        }
        return new BranchView(own, base);
    }

    /** The commit with this id and everything before it. */
    static Set<String> ancestors(Map<String, Commit> all, String headId) {
        Set<String> seen = new HashSet<>();
        String cursor = headId == null || headId.isEmpty() ? null : headId;
        while (cursor != null && seen.add(cursor)) {
            Commit c = all.get(cursor);
            cursor = c == null ? null : c.parent();
        }
        return seen;
    }

    /** Trims, and removes one pair of surrounding quotes. */
    static String normalize(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length() - 1).trim();
        }
        return s;
    }

    private static String newId(IgnisRepo repo) {
        while (true) {
            String id = UUID.randomUUID().toString().substring(0, 7);
            if (!repo.commitFile(id).exists() && !repo.snapshotDir(id).exists()) return id;
        }
    }
}
