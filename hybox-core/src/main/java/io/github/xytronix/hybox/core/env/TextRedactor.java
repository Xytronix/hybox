package io.github.xytronix.hybox.core.env;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class TextRedactor {
    private static final System.Logger LOGGER = System.getLogger(TextRedactor.class.getName());

    public static final String IPV4 = "(?<![\\d.])(?<!(?i:\\bv|version|build|release)[ =:]?)"
        + "(?:\\d{1,3}\\.){3}\\d{1,3}(?!\\.?\\d)(?![+_]|-[A-Za-z])";
    private static final String HEX = "[0-9A-Fa-f]{1,4}";
    private static final String IPV6_ADDRESS = "(?:(?:" + HEX + ":){7}" + HEX
        + "|(?:" + HEX + ":){1,6}:" + HEX
        + "|(?:" + HEX + ":){1,5}(?::" + HEX + "){1,2}"
        + "|(?:" + HEX + ":){1,4}(?::" + HEX + "){1,3}"
        + "|(?:" + HEX + ":){1,3}(?::" + HEX + "){1,4}"
        + "|(?:" + HEX + ":){1,2}(?::" + HEX + "){1,5}"
        + "|" + HEX + ":(?::" + HEX + "){1,6}"
        + "|(?:" + HEX + ":){1,7}:"
        + "|:(?::" + HEX + "){1,7})(?:%[0-9A-Za-z_.\\-]+)?";
    public static final String IPV6 = "\\[" + IPV6_ADDRESS + "\\](?::\\d{1,5})?"
        + "|(?<![\\w:.%])" + IPV6_ADDRESS + "(?![\\w:])";
    private static final String LABEL = "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?";
    private static final String TLD = "(?i:[a-z]{2}|com|net|org|info|biz|io|gg|xyz|app|dev|cloud|host|online|site"
        + "|club|games|network|tech|pro|ovh|fun|top|live|world|zone|link|store|one|svc|lan|internal|localdomain|home"
        + "|arpa)";
    private static final String SOURCE_FILE = "(?i:js|ts|kt|md|py|rs|go|sh|cs|rb|pl|ms|ns|gz|db|so|cc|el|ml|fs|ps)";
    public static final String HOST_PORT = "(?<=://)[A-Za-z0-9.-]+:\\d{1,5}(?!\\d)"
        + "|(?<![\\w.@-])(?:(?i:localhost)"
        + "|(?:" + LABEL + "\\.){2,}(?!(?i:ms|ns):)" + TLD
        + "|(?![A-Z])(?!" + LABEL + "\\." + SOURCE_FILE + ":)" + LABEL + "\\." + TLD + ")"
        + ":\\d{2,5}(?!\\d)";
    public static final String LOCAL_DOMAIN =
        "(?<![\\w.-])[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9-]+)*\\.local(?![\\w.-])";
    public static final List<String> NETWORK_PATTERNS = List.of(IPV4, IPV6, HOST_PORT, LOCAL_DOMAIN);
    private static final String SECRET_KEY = "(?:password|passwd|secret|token|api[-_]?key|credential)";
    private static final String SECRET_END = "(?=[)\\]}]*(?:[\\s\"',;&<>\\[\\\\]|$))";
    private static final String JSON_SECRET =
        "(?i)(?<=\"[\\w.-]{0,40}" + SECRET_KEY + "[\\w.-]{0,20}\"\\s{0,4}:\\s{0,4}\")(?:[^\"\\\\]|\\\\.)+";
    private static final String PLAIN_SECRET =
        "(?i)(?<=" + SECRET_KEY + "[\\w.-]{0,20}\\s{0,2}[=:]\\s{0,2})(?!\\[REDACTED\\])(?!\\d{1,3}" + SECRET_END + ")"
            + "[^\\s\"',;&<>\\[\\\\]+?" + SECRET_END;
    public static final List<String> DEFAULT_PATTERNS = List.of(
        IPV4,
        IPV6,
        HOST_PORT,
        LOCAL_DOMAIN,
        "https://(?:ptb\\.|canary\\.)?discord(?:app)?\\.com/api/(?:v\\d+/)?webhooks/[0-9]{17,20}/[A-Za-z0-9._\\-]+",
        JSON_SECRET, PLAIN_SECRET
    );
    static final List<String> PREVIOUS_DEFAULT_PATTERNS = List.of(
        "(?<!\\d)(?:\\d{1,3}\\.){3}\\d{1,3}(?!\\d)",
        "\\[(?:[0-9A-Fa-f]{0,4}:){2,7}[0-9A-Fa-f]{0,4}(?:%[0-9A-Za-z_.\\-]+)?\\](?::\\d{1,5})?",
        "https://(?:ptb\\.|canary\\.)?discord(?:app)?\\.com/api/webhooks/[0-9]{17,20}/[A-Za-z0-9._\\-]+",
        "(?i)(?<=\"password\"\\s{0,4}:\\s{0,4}\")(?:[^\"\\\\]|\\\\.)+"
    );
    private static final String REPLACEMENT = "[REDACTED]";
    private static final Pattern REDACTED_PORT = Pattern.compile(Pattern.quote(REPLACEMENT) + ":\\d{1,5}(?!\\d)");
    private static final Pattern SECRET_FIELD = Pattern.compile(SECRET_KEY, Pattern.CASE_INSENSITIVE);
    private static final Pattern QUOTED_SETTING = Pattern.compile("(?i)" + SECRET_KEY
        + "[\\w.-]{0,20}[\"']?\\h*[=:]\\h*([\"'])");
    private static final Pattern URL_AUTHORITY = Pattern.compile("(?<=://)[^/\\s?#\"<>]+@[^/\\s?#\"<>]*");

    private final List<Pattern> patterns;
    private final boolean jsonSecrets;
    private final boolean plainSecrets;

    public TextRedactor(List<String> regexes) {
        Objects.requireNonNull(regexes, "regexes");
        List<String> effective = regexes.equals(PREVIOUS_DEFAULT_PATTERNS) ? DEFAULT_PATTERNS : regexes;
        jsonSecrets = effective.contains(JSON_SECRET);
        plainSecrets = effective.contains(PLAIN_SECRET);
        List<Pattern> compiled = new ArrayList<>(effective.size());
        for (String regex : effective) {
            if (regex == null || regex.isBlank()) {
                continue;
            }
            try {
                compiled.add(Pattern.compile(regex));
            } catch (PatternSyntaxException e) {
                LOGGER.log(System.Logger.Level.WARNING,
                    "Skipping invalid redact pattern: " + regex, e);
            }
        }
        this.patterns = List.copyOf(compiled);
    }

    public String redact(String text) {
        if (text == null || text.isEmpty() || patterns.isEmpty()) {
            return text;
        }
        if (StructuredText.isDocument(text)) {
            return json(text, this::redactText);
        }
        return redactText(text);
    }

    public String json(String json, UnaryOperator<String> values) {
        return StructuredText.json(json, values, jsonSecrets ? SECRET_FIELD : null);
    }

    private String redactText(String text) {
        String original = text;
        if (plainSecrets) {
            text = quotedSettings(text);
        }
        for (Pattern p : patterns) {
            text = p.matcher(text).replaceAll(REPLACEMENT);
        }
        if (plainSecrets) {
            text = URL_AUTHORITY.matcher(text).replaceAll(REPLACEMENT);
        }
        return text.equals(original) ? text : REDACTED_PORT.matcher(text).replaceAll(REPLACEMENT);
    }

    private static String quotedSettings(String text) {
        Matcher match = QUOTED_SETTING.matcher(text);
        if (!match.find()) return text;
        StringBuilder out = new StringBuilder(text.length());
        int copied = 0;
        do {
            int start = match.end() - 1;
            char quote = text.charAt(start);
            out.append(text, copied, start).append(REPLACEMENT);
            int end = text.indexOf('\n', start);
            if (end < 0 || text.startsWith(String.valueOf(quote).repeat(3), start)) return out.toString();
            int last = text.lastIndexOf(quote, end);
            if (last <= start || text.charAt(last - 1) == '\\' || text.charAt(end - 1) == '\\') return out.toString();
            copied = end;
        } while (match.find(copied));
        return out.append(text, copied, text.length()).toString();
    }

    public byte[] redact(byte[] data) {
        if (data == null || data.length == 0 || patterns.isEmpty()) {
            return data;
        }
        String text = new String(data, StandardCharsets.UTF_8);
        String redacted = redact(text);
        if (text.equals(redacted)) {
            return data;
        }
        return redacted.getBytes(StandardCharsets.UTF_8);
    }

    public boolean hasPatterns() {
        return !patterns.isEmpty();
    }
}
