package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.PermissionQuestion;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * What a tool call asking for permission will actually do. Agents shorten the title they
 * ask with (goose cuts a shell command to its first few words); the full input travels
 * alongside it in the question.
 */
@NullMarked
final class PermissionDetails {

    private PermissionDetails() {}

    /** The tool call's raw input and any content it carries, or empty. */
    static String of(PermissionQuestion question) {
        List<String> parts = new ArrayList<>();
        String input = format(question.rawInput());
        if (!input.isBlank()) {
            parts.add(input);
        }
        if (question.content() != null) {
            TranscriptModel.outputOf(question.content())
                    .forEach(output -> parts.add(output.label() + ":\n" + output.body()));
        }
        return String.join("\n\n", parts).strip();
    }

    private static String format(@Nullable Object value) {
        return switch (value) {
            case null -> "";
            case Map<?, ?> map ->
                map.entrySet().stream()
                        .filter(entry -> entry.getValue() != null)
                        .map(entry -> {
                            String text = inline(entry.getValue());
                            return entry.getKey() + (text.startsWith("\n") ? ":" : ": ") + text;
                        })
                        .collect(Collectors.joining("\n"));
            default -> inline(value);
        };
    }

    private static String inline(Object value) {
        return switch (value) {
            case String text -> text.contains("\n") ? "\n" + text : text;
            case Collection<?> items -> items.stream().map(String::valueOf).collect(Collectors.joining(" "));
            default -> String.valueOf(value);
        };
    }
}
