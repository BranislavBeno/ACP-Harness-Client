package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.ChatAgent;
import com.saach.agent.chat.api.HarnessSettings;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The desktop chat window's lifecycle: starts JavaFX and opens the window on
 * {@link #start}, and takes both down on {@link #close}. Closing the window (or choosing
 * Exit) calls the {@code onExit} hook, which is expected to stop the agent and the
 * application.
 *
 * <p>
 * Uses {@link Platform#startup} rather than a {@code javafx.application.Application}
 * subclass, which the JavaFX launcher refuses to start from the class path.
 */
public final class FxDesktop {

    private static final Logger LOGGER = LoggerFactory.getLogger(FxDesktop.class);

    /**
     * How the window looks.
     * @param title the window title
     * @param session the name of the first session; later ones are numbered
     * @param showThoughts whether the agent's surfaced reasoning appears in the transcript
     */
    public record Options(String title, String session, boolean showThoughts) {}

    private final ChatAgent agent;

    private final HarnessSettings harness;

    private final FxPermissionPrompt permissions;

    private final Options options;

    private final Runnable onExit;

    private final AtomicBoolean started = new AtomicBoolean();

    private final AtomicBoolean stopping = new AtomicBoolean();

    private volatile @Nullable ChatWindow window;

    /**
     * @param onExit called once, on a separate non-daemon thread, when the person leaves
     * or the UI cannot start; it may block, e.g. to stop the agent
     */
    public FxDesktop(
            ChatAgent agent,
            HarnessSettings harness,
            FxPermissionPrompt permissions,
            Options options,
            Runnable onExit) {
        this.agent = agent;
        this.harness = harness;
        this.permissions = permissions;
        this.options = options;
        this.onExit = onExit;
    }

    /** Starts JavaFX, if it is not running yet, and opens the window. Only the first call counts. */
    public void start() {
        if (!started.compareAndSet(false, true)) {
            return;
        }
        try {
            Platform.startup(this::open);
        } catch (IllegalStateException _) {
            Platform.runLater(this::open);
        } catch (RuntimeException | UnsatisfiedLinkError ex) {
            LOGGER.error("Could not start the desktop UI", ex);
            exit();
        }
    }

    /** Closes the window and stops JavaFX, for when the application is going away anyway. */
    public void close() {
        if (!started.get()) {
            return;
        }
        stopping.set(true);
        ChatWindow current = window;
        if (current != null) {
            current.dispose();
        }
        Platform.exit();
    }

    private void open() {
        try {
            Platform.setImplicitExit(false);
            Stage stage = new Stage();
            ChatWindow chat = new ChatWindow(
                    stage,
                    agent,
                    harness,
                    permissions,
                    options.title(),
                    options.session(),
                    options.showThoughts(),
                    this::exit);
            stage.setOnCloseRequest(closing -> exit());
            window = chat;
            chat.show();
        } catch (RuntimeException ex) {
            LOGGER.error("Could not open the desktop UI", ex);
            exit();
        }
    }

    /** Leaves: runs the exit hook off the FX thread, since stopping the agent blocks. */
    private void exit() {
        if (!stopping.compareAndSet(false, true)) {
            return;
        }
        ChatWindow current = window;
        if (current != null) {
            current.dispose();
        }
        Thread closer = new Thread(
                () -> {
                    try {
                        onExit.run();
                    } finally {
                        Platform.exit();
                    }
                },
                "acp-desktop-exit");
        closer.setDaemon(false);
        closer.start();
    }
}
