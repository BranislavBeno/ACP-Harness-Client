package com.saach.agent.chat.api;

import org.jspecify.annotations.Nullable;

/** What a tool call shows; mirrors ACP's {@code ToolCallContent}. */
public sealed interface ToolCallContent {

    /** A content block, e.g. the tool's text output. */
    record Block(ContentBlock content) implements ToolCallContent {}

    /** A file edit; {@code oldText} is null for a new file. */
    record Diff(String path, @Nullable String oldText, String newText) implements ToolCallContent {}

    /** A terminal the tool runs in. */
    record Terminal(String terminalId) implements ToolCallContent {}

    /** Mirrors ACP's {@code ContentBlock}; only text is carried, other kinds by type. */
    sealed interface ContentBlock {

        record Text(String text) implements ContentBlock {}

        /** An image, audio or resource block, of which only the type is kept. */
        record Other(String type) implements ContentBlock {}
    }
}
