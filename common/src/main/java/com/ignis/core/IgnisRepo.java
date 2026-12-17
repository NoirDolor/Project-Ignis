package com.ignis.core;

import java.io.File;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Paths and small file helpers for one world's .ignis folder. */
final class IgnisRepo {

    static final String NOT_INITIALIZED = "Ignis repository not initialized. Run /ignis init first.";

    final File root;
    final File commitsDir;
    final File branchesDir;
    final File snapshotsDir;
    final File headFile;

    IgnisRepo(String worldPath) {
        root = new File(worldPath, ".ignis");
        commitsDir = new File(root, "commits");
        branchesDir = new File(root, "branches");
        snapshotsDir = new File(root, "snapshots");
        headFile = new File(root, "HEAD");
    }

    boolean exists() {
        return root.isDirectory();
    }

    File snapshotDir(String id) {
        return new File(snapshotsDir, id);
    }

    File commitFile(String id) {
        return new File(commitsDir, id + ".json");
    }

    File branchFile(String branch) {
        return new File(branchesDir, branch);
    }

    String currentBranch() {
        String s = readFirstLine(headFile);
        return s.isEmpty() ? "main" : s;
    }

    /** Id of the newest commit on a branch, or "" if it has none. */
    String branchHead(String branch) {
        return readFirstLine(branchFile(branch));
    }

    boolean branchExists(String branch) {
        return branchFile(branch).isFile();
    }

    void setBranchHead(String branch, String commitId) throws IOException {
        branchesDir.mkdirs();
        Files.writeString(branchFile(branch).toPath(), commitId == null ? "" : commitId);
    }

    void setCurrentBranch(String branch) throws IOException {
        Files.writeString(headFile.toPath(), branch);
    }

    List<String> branchNames() {
        List<String> names = new ArrayList<>();
        File[] files = branchesDir.listFiles(File::isFile);
        if (files != null) {
            for (File f : files) names.add(f.getName());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /** All commits, oldest first. */
    Map<String, Commit> loadCommits() {
        List<Commit> list = new ArrayList<>();
        File[] files = commitsDir.listFiles((dir, name) -> name.endsWith(".json"));
        if (files != null) {
            for (File f : files) {
                Commit c = Commit.fromJson(readText(f));
                if (c != null) list.add(c);
            }
        }
        list.sort(Comparator.comparingLong(Commit::timestamp).thenComparing(Commit::id));
        Map<String, Commit> map = new LinkedHashMap<>();
        for (Commit c : list) map.put(c.id(), c);
        return map;
    }

    void writeCommit(Commit c) throws IOException {
        commitsDir.mkdirs();
        Files.writeString(commitFile(c.id()).toPath(), c.toJson());
    }

    static String readFirstLine(File f) {
        String text = readText(f);
        int nl = text.indexOf('\n');
        return (nl >= 0 ? text.substring(0, nl) : text).trim();
    }

    /** UTF-8, falling back to Latin-1 for files 1.0.0 wrote with the Windows default encoding. */
    static String readText(File f) {
        try {
            return Files.readString(f.toPath(), StandardCharsets.UTF_8);
        } catch (CharacterCodingException e) {
            try {
                return new String(Files.readAllBytes(f.toPath()), StandardCharsets.ISO_8859_1);
            } catch (IOException ex) {
                return "";
            }
        } catch (IOException e) {
            return "";
        }
    }
}
