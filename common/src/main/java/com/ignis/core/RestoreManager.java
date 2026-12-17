package com.ignis.core;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class RestoreManager {

    /**
     * Replaces the world's region files with a snapshot.
     * Safe order: back up current files, stage the snapshot, swap, roll back on failure.
     */
    public Result restoreSnapshot(String worldPath, String commitId) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        File regionDir = new File(worldPath, "region");
        File snapshotRegionDir = new File(repo.snapshotDir(commitId), "region");
        File backupDir = new File(repo.root, "backup/region");
        File stagingDir = new File(repo.root, "staging/region");

        if (!snapshotRegionDir.isDirectory()) {
            return Result.failure("Snapshot for commit " + commitId + " does not exist.");
        }
        if (!regionDir.isDirectory()) {
            return Result.failure("World region folder not found.");
        }
        File[] snapshotFiles = snapshotRegionDir.listFiles(File::isFile);
        if (snapshotFiles == null || snapshotFiles.length == 0) {
            return Result.failure("Snapshot is empty or corrupted.");
        }

        // Start from clean backup and staging folders
        SnapshotManager.deleteRecursive(backupDir);
        SnapshotManager.deleteRecursive(stagingDir);
        backupDir.mkdirs();
        stagingDir.mkdirs();

        File[] currentFiles = regionDir.listFiles(File::isFile);
        if (currentFiles == null) currentFiles = new File[0];

        // 1. Back up the current world
        try {
            for (File file : currentFiles) {
                Files.copy(file.toPath(), new File(backupDir, file.getName()).toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            return Result.failure("Backup failed. Restore aborted.");
        }

        // 2. Copy the snapshot into staging
        try {
            for (File file : snapshotFiles) {
                Files.copy(file.toPath(), new File(stagingDir, file.getName()).toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            SnapshotManager.deleteRecursive(stagingDir);
            return Result.failure("Failed to prepare snapshot. Restore aborted.");
        }

        // 3. Validate staging
        File[] staged = stagingDir.listFiles(File::isFile);
        if (staged == null || staged.length != snapshotFiles.length) {
            SnapshotManager.deleteRecursive(stagingDir);
            return Result.failure("Staging failed. Restore aborted.");
        }

        // 4. Swap
        for (File file : currentFiles) {
            if (!file.delete()) {
                rollback(regionDir, backupDir);
                return Result.failure("Failed to clear the current region files. Restored the previous state.");
            }
        }
        try {
            for (File file : staged) {
                Files.move(file.toPath(), new File(regionDir, file.getName()).toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            rollback(regionDir, backupDir);
            return Result.failure("Restore failed. Rolled back to the previous state.");
        }

        SnapshotManager.deleteRecursive(stagingDir);
        return Result.success("World restored to commit " + commitId + ".");
    }

    private void rollback(File regionDir, File backupDir) {
        File[] currentFiles = regionDir.listFiles(File::isFile);
        if (currentFiles != null) {
            for (File file : currentFiles) {
                file.delete();
            }
        }
        File[] backupFiles = backupDir.listFiles(File::isFile);
        if (backupFiles != null) {
            for (File file : backupFiles) {
                try {
                    Files.copy(file.toPath(), new File(regionDir, file.getName()).toPath(),
                            StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }
}
