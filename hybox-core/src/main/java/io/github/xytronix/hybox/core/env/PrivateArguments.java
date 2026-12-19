package io.github.xytronix.hybox.core.env;

import java.util.regex.Pattern;

public final class PrivateArguments {
    private static final Pattern BOOT_COMMAND = Pattern.compile("(?i)(?<![^\\s\"'])--?boot-command(?:=|\\s+)");
    private static final Pattern PRIVATE_ARGUMENT = Pattern.compile(
        "(?i)(?<![^\\s\"'])(--?(?:owner-name|owner-uuid|session-token|identity-token|bind|b"
            + "|[\\w.-]*(?:token|secret|password|passwd|credential|api-?key)[\\w.-]*)"
            + "|-D[\\w.-]*(?:token|secret|password|passwd|credential|api-?key)[\\w.-]*)(=|\\s+)"
            + "(\"[^\"]*\"|'[^']*'|\\[REDACTED\\](?![^\\s\"'])|[^\\s\"']++(?:(?=\\h+[^\\s-])[^\\r\\n]*)?|[^\\r\\n]+)");

    private PrivateArguments() {
    }

    public static String mask(String command) {
        if (command == null || command.isEmpty()) {
            return command;
        }
        var boot = BOOT_COMMAND.matcher(command);
        if (boot.find()) command = command.substring(0, boot.end()) + "[REDACTED]";
        return PRIVATE_ARGUMENT.matcher(command).replaceAll("$1$2[REDACTED]");
    }
}
