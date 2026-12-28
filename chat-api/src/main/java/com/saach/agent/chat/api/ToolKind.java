package com.saach.agent.chat.api;

/** What a tool call does; mirrors ACP's {@code ToolKind}. */
public enum ToolKind {
    READ("read"),
    EDIT("edit"),
    DELETE("delete"),
    MOVE("move"),
    SEARCH("search"),
    EXECUTE("execute"),
    THINK("think"),
    FETCH("fetch"),
    SWITCH_MODE("switch_mode"),
    OTHER("other");

    private final String value;

    ToolKind(String value) {
        this.value = value;
    }

    /** The protocol's name for it. */
    public String value() {
        return value;
    }
}
