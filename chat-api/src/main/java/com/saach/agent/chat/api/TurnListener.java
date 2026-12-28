package com.saach.agent.chat.api;

import org.jspecify.annotations.Nullable;

/** Told about one turn, in order. */
public interface TurnListener {

    void event(@Nullable ChatEvent event);

    /** The turn failed; {@link #ended} follows. */
    void error(@Nullable Throwable error);

    /** The turn is over, however it ended; {@code cancelled} when it was canceled. */
    void ended(boolean cancelled);
}
