package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.Cancellable;
import com.saach.agent.chat.api.ChatAgent;
import com.saach.agent.chat.api.ChatEvent;
import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessSettings;
import com.saach.agent.chat.api.Notice;
import com.saach.agent.chat.api.OptionResolution;
import com.saach.agent.chat.api.StoredSession;
import com.saach.agent.chat.api.TurnListener;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The conversation logic behind the desktop window, with no JavaFX in it: which session
 * turns run in, running and cancelling turns, starting, listing and resuming
 * conversations, the agent's notices, and switching the harness the agent runs on.
 *
 * <p>
 * Blocking agent calls run on a single background thread, in order, never on the
 * caller's. The listener is called on whatever thread has news; the UI hops to its own.
 */
public final class ChatSessionController implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChatSessionController.class);

    public interface Listener {

        /** A session is open and the next turn runs in it. */
        void sessionOpened(String name, List<OptionResolution> requested);

        void event(ChatEvent event);

        /** The turn is over, however it ended. */
        void turnEnded(boolean cancelled);

        void unprompted(String text);

        void notice(Notice notice);

        void error(String message);
    }

    private final ChatAgent agent;

    private final HarnessSettings harness;

    private final String baseSession;

    private final Listener listener;

    private final ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "acp-desktop");
        thread.setDaemon(true);
        return thread;
    });

    private final AtomicReference<@Nullable Turn> turn = new AtomicReference<>();

    private final AtomicBoolean running = new AtomicBoolean();

    private final AtomicReference<@Nullable Cancellable> listening = new AtomicReference<>();

    private final Set<Notice> seenNotices = new HashSet<>();

    private volatile String session;

    private int generation;

    public ChatSessionController(ChatAgent agent, HarnessSettings harness, String baseSession, Listener listener) {
        this.agent = agent;
        this.harness = harness;
        this.baseSession = baseSession;
        this.session = baseSession;
        this.listener = listener;
    }

    public String runtimeId() {
        return agent.runtimeId();
    }

    public String session() {
        return session;
    }

    public boolean isRunning() {
        return running.get();
    }

    /** Opens the first session ahead of the first prompt, so a misconfiguration shows now. */
    public CompletableFuture<Void> start() {
        return submit(() -> {
            open(session);
            showNewNotices();
        });
    }

    /**
     * Runs a turn.
     * @return false when a turn is already running
     */
    public boolean send(String text) {
        if (!running.compareAndSet(false, true)) {
            return false;
        }
        // Published before the prompt is sent, so a cancel that lands first marks it, and
        // the prompt's own handle is then cancelled as soon as it arrives.
        Turn current = new Turn();
        turn.set(current);
        try {
            worker.execute(() -> {
                if (current.isCancelled()) {
                    finish(current, true);
                    return;
                }
                try {
                    current.started(agent.prompt(session, text, new TurnListener() {
                        @Override
                        public void event(ChatEvent event) {
                            listener.event(event);
                        }

                        @Override
                        public void error(Throwable error) {
                            listener.error(Texts.messageOf(error));
                        }

                        @Override
                        public void ended(boolean cancelled) {
                            finish(current, cancelled);
                        }
                    }));
                } catch (RuntimeException ex) {
                    listener.error(Texts.messageOf(ex));
                    finish(current, false);
                }
            });
        } catch (RuntimeException ex) {
            listener.error(Texts.messageOf(ex));
            finish(current, false);
        }
        return true;
    }

    /** Cancels the turn in flight, if there is one. */
    public void cancel() {
        Turn current = turn.get();
        if (current != null) {
            current.cancel();
        }
    }

    public CompletableFuture<Void> newConversation() {
        return submit(() -> {
            String previous = session;
            String next = nextName();
            open(next);
            session = next;
            if (agent.canClose()) {
                try {
                    agent.close(previous);
                } catch (RuntimeException ex) {
                    LOGGER.debug("Could not close session {}: {}", previous, ex.getMessage());
                }
            }
        });
    }

    public boolean canList() {
        return agent.canList();
    }

    public boolean canResume() {
        return agent.canResume();
    }

    public CompletableFuture<List<StoredSession>> listSessions() {
        return CompletableFuture.supplyAsync(agent::list, worker);
    }

    /** The agent-issued id of the current session, once it is open. */
    public @Nullable String currentSessionId() {
        return agent.sessionId(session);
    }

    public CompletableFuture<Void> resume(String sessionId) {
        return submit(() -> {
            String next = nextName();
            agent.resume(next, sessionId);
            session = next;
            listen(next);
            listener.sessionOpened(next, List.of());
        });
    }

    /** Everything the agent has reported outside the protocol. */
    public List<Notice> notices() {
        List<Notice> notices = agent.notices();
        synchronized (seenNotices) {
            seenNotices.addAll(notices);
        }
        return notices;
    }

    /** The harness profiles, and the running one's name (null for the application's configuration). */
    public CompletableFuture<HarnessState> harnessState() {
        return CompletableFuture.supplyAsync(() -> new HarnessState(harness.profiles(), harness.active()), worker);
    }

    public CompletableFuture<List<String>> knownRuntimes() {
        return CompletableFuture.supplyAsync(harness::knownRuntimes, worker);
    }

    public CompletableFuture<Void> saveProfiles(List<HarnessProfile> profiles) {
        return submit(() -> harness.save(profiles));
    }

    /**
     * Restarts the agent on another harness: cancels the turn, and continues in a new
     * session, on the previous harness when the new one cannot start.
     * @param name a profile's name, or null for the application's configuration
     */
    public CompletableFuture<Void> switchHarness(@Nullable String name) {
        cancel();
        return submit(() -> {
            Cancellable cancellable = listening.getAndSet(null);
            if (cancellable != null) {
                cancellable.cancel();
            }
            synchronized (seenNotices) {
                seenNotices.clear();
            }
            try {
                harness.activate(name);
            } finally {
                String next = nextName();
                session = next;
                open(next);
                showNewNotices();
            }
        });
    }

    /** The harness profiles there are and which one runs. */
    public record HarnessState(
            List<HarnessProfile> profiles, @Nullable String active) {}

    @Override
    public void close() {
        cancel();
        Cancellable cancellable = listening.getAndSet(null);
        if (cancellable != null) {
            cancellable.cancel();
        }
        worker.shutdownNow();
    }

    private void finish(Turn current, boolean cancelled) {
        if (turn.compareAndSet(current, null) && running.compareAndSet(true, false)) {
            listener.turnEnded(cancelled);
            try {
                worker.execute(this::showNewNotices);
            } catch (RejectedExecutionException _) {
                // Closing: nobody is left to show them to.
            }
        }
    }

    private void open(String name) {
        List<OptionResolution> requested = agent.openSession(name).stream()
                .filter(resolution -> resolution.requested() != null)
                .toList();
        listen(name);
        listener.sessionOpened(name, requested);
    }

    private void listen(String name) {
        try {
            Cancellable next = agent.unprompted(
                    name,
                    listener::unprompted,
                    error -> LOGGER.debug("Stopped listening to session {}: {}", name, error.getMessage()));
            Cancellable previous = listening.getAndSet(next);
            if (previous != null) {
                previous.cancel();
            }
        } catch (RuntimeException ex) {
            LOGGER.debug("Cannot listen to session {}: {}", name, ex.getMessage());
        }
    }

    private void showNewNotices() {
        try {
            for (Notice notice : agent.notices()) {
                boolean fresh;
                synchronized (seenNotices) {
                    fresh = seenNotices.add(notice);
                }
                if (fresh) {
                    listener.notice(notice);
                }
            }
        } catch (RuntimeException ex) {
            LOGGER.debug("Could not read the agent's notices: {}", ex.getMessage());
        }
    }

    private String nextName() {
        return baseSession + "-" + (++generation);
    }

    private CompletableFuture<Void> submit(Runnable task) {
        return CompletableFuture.runAsync(task, worker).whenComplete((ignored, error) -> {
            if (error != null) {
                Throwable cause = error.getCause() != null ? error.getCause() : error;
                listener.error(Texts.messageOf(cause));
            }
        });
    }

    /** A turn that may be canceled before the agent has even been asked. */
    private static final class Turn implements Cancellable {

        private @Nullable Cancellable prompt;

        private boolean cancelled;

        synchronized boolean isCancelled() {
            return cancelled;
        }

        void started(Cancellable prompt) {
            synchronized (this) {
                if (!cancelled) {
                    this.prompt = prompt;
                    return;
                }
            }
            prompt.cancel();
        }

        @Override
        public void cancel() {
            Cancellable current;
            synchronized (this) {
                if (cancelled) {
                    return;
                }
                cancelled = true;
                current = prompt;
                prompt = null;
            }
            if (current != null) {
                current.cancel();
            }
        }
    }
}
