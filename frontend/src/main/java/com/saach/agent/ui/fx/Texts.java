package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.PermissionOption;
import java.util.Locale;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Wording shared by the desktop UI. */
@NullMarked
final class Texts {

    private Texts() {}

    static String messageOf(@Nullable Throwable error) {
        if (error == null) {
            return "the turn failed";
        }
        return error.getMessage() == null ? error.toString() : error.getMessage();
    }

    static String labelOf(PermissionOption option) {
        @Nullable String byKind = option.kind() == null
                ? null
                : switch (option.kind().value()) {
                    case "allow_once" -> "Allow once";
                    case "allow_always" -> "Always allow";
                    case "reject_once" -> "Reject";
                    case "reject_always" -> "Always reject";
                    default -> null;
                };
        if (byKind != null) {
            return byKind;
        }
        if (option.name() != null && !option.name().isBlank()) {
            return option.name().strip();
        }
        return option.optionId();
    }

    static boolean allows(PermissionOption option) {
        return option.kind() != null && option.kind().value().startsWith("allow");
    }

    /** Quotes text as a JavaScript string literal, safe to splice into a script. */
    static String jsString(String text) {
        StringBuilder quoted = new StringBuilder(text.length() + 16).append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> quoted.append("\\\"");
                case '\\' -> quoted.append("\\\\");
                case '\n' -> quoted.append("\\n");
                case '\r' -> quoted.append("\\r");
                case '\t' -> quoted.append("\\t");
                default -> {
                    // Control characters and the line/paragraph separators, which end a line in JS.
                    if (c < 0x20 || c == '\u2028' || c == '\u2029') {
                        quoted.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        quoted.append(c);
                    }
                }
            }
        }
        return quoted.append('"').toString();
    }

    static String escapeHtml(String text) {
        StringBuilder out = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '&' -> out.append("&amp;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    static String firstLine(String text) {
        String stripped = text.strip();
        int newline = stripped.indexOf('\n');
        String head = newline < 0 ? stripped : stripped.substring(0, newline);
        return head.length() > 100 ? head.substring(0, 100) + "…" : head;
    }
}
