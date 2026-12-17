package com.ignis.core;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class DiffManager {

    private record Changes(List<String> added, List<String> removed, List<String> modified, int unchanged) {
        int total() {
            return added.size() + removed.size() + modified.size();
        }
    }

    /** Compares two commits' snapshots. */
    public Result diff(String worldPath, String idA, String labelA, String idB, String labelB) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        File a = new File(repo.snapshotDir(idA), "region");
        File b = new File(repo.snapshotDir(idB), "region");
        if (!a.isDirectory()) {
            return Result.failure("The snapshot for " + labelA + " is missing, so it can't be compared.");
        }
        if (!b.isDirectory()) {
            return Result.failure("The snapshot for " + labelB + " is missing, so it can't be compared.");
        }
        return Result.success(render(labelA, labelB, compare(a, b)));
    }

    /** Compares a commit's snapshot with the world as it is on disk right now. */
    public Result diffWithCurrent(String worldPath, String id, String label) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        File snap = new File(repo.snapshotDir(id), "region");
        File live = new File(worldPath, "region");
        if (!snap.isDirectory()) {
            return Result.failure("The snapshot for " + label + " is missing, so it can't be compared.");
        }
        if (!live.isDirectory()) {
            return Result.failure("The world's region folder was not found.");
        }
        return Result.success(render(label, "current world", compare(snap, live)));
    }

    /** Number of region files that differ from the world right now, or -1 if it can't be checked. */
    public int countChangesWithCurrent(String worldPath, String id) {
        IgnisRepo repo = new IgnisRepo(worldPath);
        File snap = new File(repo.snapshotDir(id), "region");
        File live = new File(worldPath, "region");
        if (!snap.isDirectory() || !live.isDirectory()) return -1;
        return compare(snap, live).total();
    }

    private Changes compare(File dirA, File dirB) {
        Map<String, File> a = regionFiles(dirA);
        Map<String, File> b = regionFiles(dirB);
        Set<String> names = new LinkedHashSet<>();
        names.addAll(a.keySet());
        names.addAll(b.keySet());

        List<String> added = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        List<String> modified = new ArrayList<>();
        int unchanged = 0;
        for (String name : names) {
            File fa = a.get(name);
            File fb = b.get(name);
            if (fa != null && fb != null) {
                if (sameContent(fa, fb)) unchanged++;
                else modified.add(name);
            } else if (fa != null) {
                removed.add(name);
            } else {
                added.add(name);
            }
        }
        return new Changes(added, removed, modified, unchanged);
    }

    private Map<String, File> regionFiles(File dir) {
        Map<String, File> map = new TreeMap<>();
        File[] files = dir.listFiles(f -> f.isFile() && f.getName().endsWith(".mca"));
        if (files != null) {
            for (File f : files) map.put(f.getName(), f);
        }
        return map;
    }

    /** Different size means different; same size is settled by comparing hashes. */
    private boolean sameContent(File a, File b) {
        if (a.length() != b.length()) return false;
        String ha = hash(a);
        return ha != null && ha.equals(hash(b));
    }

    private String hash(File file) {
        try (InputStream in = Files.newInputStream(file.toPath())) {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte x : md.digest()) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (IOException | NoSuchAlgorithmException e) {
            return null;
        }
    }

    /** r.X.Z.mca covers 512x512 blocks starting at X*512, Z*512. */
    private String regionToCoords(String fileName) {
        try {
            String[] parts = fileName.replace("r.", "").replace(".mca", "").split("\\.");
            int rx = Integer.parseInt(parts[0]);
            int rz = Integer.parseInt(parts[1]);
            return String.format("x[%d to %d] z[%d to %d]", rx * 512, rx * 512 + 511, rz * 512, rz * 512 + 511);
        } catch (RuntimeException e) {
            return fileName;
        }
    }

    private String render(String from, String to, Changes c) {
        StringBuilder sb = new StringBuilder();
        sb.append("Ignis Diff: ").append(from).append(" -> ").append(to).append("\n");
        sb.append("-------------------------------------------\n");
        if (c.total() == 0) {
            sb.append("No changes detected.\n");
            return sb.toString();
        }
        section(sb, "Modified regions", "~", c.modified());
        section(sb, "Added regions", "+", c.added());
        section(sb, "Removed regions", "-", c.removed());
        sb.append("-------------------------------------------\n");
        sb.append(c.total()).append(" region(s) changed, ").append(c.unchanged()).append(" unchanged.\n");
        return sb.toString();
    }

    private void section(StringBuilder sb, String title, String mark, List<String> names) {
        if (names.isEmpty()) return;
        sb.append(title).append(" (").append(names.size()).append("):\n");
        for (String name : names) {
            sb.append("  ").append(mark).append(" ").append(name).append("  ").append(regionToCoords(name)).append("\n");
        }
    }
}
