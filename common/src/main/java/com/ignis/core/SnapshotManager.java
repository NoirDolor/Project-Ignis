package com.ignis.core;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Locale;
import java.util.stream.Stream;

public class SnapshotManager {

    // Copies the world's region files into .ignis/snapshots/<commitId>/region.
    public Result createSnapshot(String worldPath, String commitId) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        File regionDir = new File(worldPath, "region");
        if (!regionDir.isDirectory()) {
            return Result.failure("No region folder found yet. Save the world first (leave and rejoin) and try again.");
        }
        File[] regionFiles = regionDir.listFiles(File::isFile);
        if (regionFiles == null || regionFiles.length == 0) {
            return Result.failure("The region folder is empty, so there is nothing to snapshot yet.");
        }

        File snapshotRegionDir = new File(repo.snapshotDir(commitId), "region");
        if (!snapshotRegionDir.mkdirs() && !snapshotRegionDir.isDirectory()) {
            return Result.failure("Could not create the snapshot folder.");
        }
        try {
            for (File file : regionFiles) {
                Files.copy(file.toPath(), new File(snapshotRegionDir, file.getName()).toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            deleteRecursive(repo.snapshotDir(commitId));
            return Result.failure("Snapshot failed: " + e.getMessage());
        }
        return Result.success("Snapshot created.");
    }

    public static long sizeOf(File f) {
        if (f == null || !f.exists()) return 0;
        try (Stream<Path> s = Files.walk(f.toPath())) {
            return s.filter(Files::isRegularFile).mapToLong(p -> p.toFile().length()).sum();
        } catch (IOException e) {
            return 0;
        }
    }

    public static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        try (Stream<Path> s = Files.walk(f.toPath())) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // best effort
                }
            });
        } catch (IOException ignored) {
            // best effort
        }
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb);
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0);
    }
}
