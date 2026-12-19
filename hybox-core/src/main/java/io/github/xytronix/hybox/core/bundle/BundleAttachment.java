package io.github.xytronix.hybox.core.bundle;

import java.util.Objects;

/**
 * Binary attachment to include in the incident bundle zip.
 */
public record BundleAttachment(String pathInZip, byte[] data) {
    public BundleAttachment {
        Objects.requireNonNull(pathInZip, "pathInZip");
        Objects.requireNonNull(data, "data");
        if (pathInZip.isBlank()) {
            throw new IllegalArgumentException("pathInZip must be non-blank.");
        }
        if (pathInZip.startsWith("/")) {
            throw new IllegalArgumentException("pathInZip must be relative.");
        }
        if (pathInZip.contains("\\")) {
            throw new IllegalArgumentException("pathInZip must use forward slashes.");
        }
        String[] segments = pathInZip.split("/");
        for (String segment : segments) {
            if (segment.isEmpty()) {
                throw new IllegalArgumentException("pathInZip must be normalized.");
            }
            if (segment.equals(".") || segment.equals("..")) {
                throw new IllegalArgumentException("pathInZip must not contain dot segments.");
            }
        }
    }
    public boolean isText() {
        return isText(pathInZip);
    }

    public static boolean isText(String pathInZip) {
        int dot = pathInZip.lastIndexOf('.');
        return dot >= 0 && java.util.Set.of(".txt", ".json", ".html", ".log", ".properties",
            ".xml", ".yaml", ".yml", ".toml", ".cfg", ".csv")
            .contains(pathInZip.substring(dot).toLowerCase(java.util.Locale.ROOT));
    }
}
