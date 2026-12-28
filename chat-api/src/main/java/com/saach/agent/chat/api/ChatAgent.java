package com.saach.agent.chat.api;

import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * The agent as the chat UI sees it. Sessions are named by the caller; the agent issues
 * its own ids for them.
 *
 * <p>
 * All methods but {@link #prompt} and {@link #unprompted} may block, so callers keep them
 * off the UI thread. Those two return at once and report on whatever thread has news.
 */
public interface ChatAgent {

    /** The id of the agent runtime, e.g. {@code goose}. */
    String runtimeId();

    /**
     * Opens a session, or returns the one open under that name.
     * @return how each portable option (model, provider, mode) was resolved
     */
    List<OptionResolution> openSession(String name);

    /**
     * Sends a message in a session and streams the turn to the listener, which is told
     * {@link TurnListener#ended} once, however the turn ends.
     * @return cancels the turn
     */
    Cancellable prompt(String session, String text, TurnListener listener);

    /**
     * Listens to what the agent says in a session while no turn is running, delivered in
     * non-blank pieces once the agent has gone quiet.
     * @return stops listening
     */
    Cancellable unprompted(String session, Consumer<String> text, Consumer<Throwable> error);

    boolean canClose();

    boolean canList();

    /** Whether {@link #resume} works, by resuming or by loading the conversation. */
    boolean canResume();

    void close(String session);

    List<StoredSession> list();

    /**
     * Continues a stored conversation in a new session.
     * @throws IllegalStateException when the agent can neither resume nor load
     */
    void resume(String session, String sessionId);

    /** The agent-issued id of an open session, or null when it is not open. */
    @Nullable String sessionId(String session);

    /** Everything the agent has reported outside the protocol so far. */
    List<Notice> notices();
}
