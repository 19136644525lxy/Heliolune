package github.yifei.heliolune;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Updates existing {@code .properties} files in place. Existing values, comments
 * and unknown options are preserved; missing options from the bundled default
 * template are appended with their comments. Used to migrate old client/server
 * configurations automatically when a new version adds or changes defaults.
 */
public final class ConfigFileUpdater {
    public record Result(boolean changed, List<String> updated, List<String> added) {
        public static final Result UNCHANGED = new Result(false, List.of(), List.of());
    }

    private record Option(String key, String defaultValue, List<String> comments) {
    }

    private ConfigFileUpdater() {
    }

    /**
     * Applies explicit value updates and appends any template options missing
     * from {@code properties}. The property map is updated in memory even if
     * writing the file fails, so the current session still uses the new values.
     */
    public static Result apply(Path file, Properties properties, Map<String, String> updates, String template)
            throws IOException {
        Map<String, Option> options = parseTemplate(template);
        List<String> lines = Files.exists(file)
                ? new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8))
                : new ArrayList<>();
        List<String> updated = new ArrayList<>();
        List<String> added = new ArrayList<>();

        for (Map.Entry<String, String> update : updates.entrySet()) {
            String key = update.getKey();
            String value = update.getValue();
            properties.setProperty(key, value);
            boolean replaced = false;
            for (int i = 0; i < lines.size(); i++) {
                if (isActiveKeyLine(lines.get(i), key)) {
                    lines.set(i, key + "=" + value);
                    replaced = true;
                }
            }
            if (replaced) {
                updated.add(key);
            } else {
                appendOption(lines, optionFor(options, key, value));
                added.add(key);
            }
        }

        for (Option option : options.values()) {
            if (properties.containsKey(option.key())) {
                continue;
            }
            properties.setProperty(option.key(), option.defaultValue());
            appendOption(lines, option);
            added.add(option.key());
        }

        if (updated.isEmpty() && added.isEmpty()) {
            return Result.UNCHANGED;
        }
        writeLines(file, lines);
        return new Result(true, List.copyOf(updated), List.copyOf(added));
    }

    public static int parseVersion(String value) {
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static Option optionFor(Map<String, Option> options, String key, String value) {
        Option known = options.get(key);
        if (known != null) {
            return new Option(key, value, known.comments());
        }
        return new Option(key, value, List.of("# " + key + ": added automatically by Heliolune"));
    }

    private static void appendOption(List<String> lines, Option option) {
        if (!lines.isEmpty() && !lines.get(lines.size() - 1).isBlank()) {
            lines.add("");
        }
        lines.addAll(option.comments());
        lines.add(option.key() + "=" + option.defaultValue());
    }

    private static boolean isActiveKeyLine(String line, String key) {
        String trimmed = line.strip();
        if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) {
            return false;
        }
        int separator = -1;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c == '=' || c == ':') {
                separator = i;
                break;
            }
        }
        return separator > 0 && trimmed.substring(0, separator).trim().equals(key);
    }

    private static Map<String, Option> parseTemplate(String template) {
        LinkedHashMap<String, Option> options = new LinkedHashMap<>();
        List<String> comments = new ArrayList<>();
        for (String line : template.split("\\R")) {
            String trimmed = line.strip();
            if (trimmed.isEmpty()) {
                comments.clear();
                continue;
            }
            if (trimmed.startsWith("#") || trimmed.startsWith("!")) {
                comments.add(line);
                continue;
            }
            int separator = line.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            String key = line.substring(0, separator).trim();
            String value = line.substring(separator + 1).trim();
            options.putIfAbsent(key, new Option(key, value, List.copyOf(comments)));
            comments.clear();
        }
        return options;
    }

    private static void writeLines(Path file, List<String> lines) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        StringBuilder content = new StringBuilder();
        for (String line : lines) {
            content.append(line).append('\n');
        }
        Files.writeString(file, content.toString(), StandardCharsets.UTF_8);
    }
}
