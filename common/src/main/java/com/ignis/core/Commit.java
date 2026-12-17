package com.ignis.core;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One saved snapshot of the world. {@code parent} is null for the first commit on a line of history. */
public record Commit(String id, String message, long timestamp, String parent, String branch) {

    /** How a commit is shown in chat: "name" [id] */
    public String label() {
        return "\"" + message + "\" [" + id + "]";
    }

    String toJson() {
        return "{\n"
                + "  \"id\": " + MiniJson.quote(id) + ",\n"
                + "  \"message\": " + MiniJson.quote(message) + ",\n"
                + "  \"timestamp\": " + timestamp + ",\n"
                + "  \"parent\": " + (parent == null ? "null" : MiniJson.quote(parent)) + ",\n"
                + "  \"branch\": " + MiniJson.quote(branch) + "\n"
                + "}\n";
    }

    /** Reads a commit file. Understands the 1.0.0 format too. Returns null if there is no usable id. */
    static Commit fromJson(String text) {
        try {
            Map<String, Object> m = MiniJson.parseObject(text);
            String id = str(m.get("id"));
            if (id == null || id.isEmpty()) return null;
            String message = str(m.get("message"));
            String parent = str(m.get("parent"));
            if (parent != null && parent.isEmpty()) parent = null;
            String branch = str(m.get("branch"));
            long ts = m.get("timestamp") instanceof Long l ? l : 0L;
            return new Commit(id, message == null ? "" : message, ts, parent, branch == null ? "main" : branch);
        } catch (RuntimeException e) {
            return legacy(text);
        }
    }

    private static String str(Object o) {
        return o instanceof String s ? s : null;
    }

    /** 1.0.0 wrote the message without escaping, so a quote in it made the file invalid JSON. */
    private static Commit legacy(String text) {
        String id = find(text, "\"id\"\\s*:\\s*\"([^\"]*)\"");
        if (id == null || id.isEmpty()) return null;
        String message = find(text, "(?s)\"message\"\\s*:\\s*\"(.*)\"\\s*,\\s*\"timestamp\"");
        String ts = find(text, "\"timestamp\"\\s*:\\s*(\\d+)");
        String parent = find(text, "\"parent\"\\s*:\\s*\"([^\"]*)\"");
        String branch = find(text, "\"branch\"\\s*:\\s*\"([^\"]*)\"");
        return new Commit(
                id,
                message == null ? "" : message,
                ts == null ? 0L : Long.parseLong(ts),
                parent == null || parent.isEmpty() ? null : parent,
                branch == null ? "main" : branch);
    }

    private static String find(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : null;
    }
}
