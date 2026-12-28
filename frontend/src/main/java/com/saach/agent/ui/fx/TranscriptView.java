package com.saach.agent.ui.fx;

import com.saach.agent.ui.fx.TranscriptModel.Entry;
import java.awt.Desktop;
import java.net.URI;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javafx.animation.PauseTransition;
import javafx.concurrent.Worker;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebEvent;
import javafx.scene.web.WebView;
import javafx.util.Duration;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shows the {@link TranscriptModel} in a {@link WebView}.
 *
 * <p>
 * Changes are coalesced and pushed to the page at most every {@value #FLUSH_MILLIS} ms,
 * because a streamed answer changes with every token and re-rendering its Markdown each
 * time would starve the FX thread. Links open in the system browser, never in the view.
 */
@NullMarked
final class TranscriptView implements TranscriptModel.Listener {

    private static final Logger logger = LoggerFactory.getLogger(TranscriptView.class);

    private static final int FLUSH_MILLIS = 80;

    private static final Set<String> EXTERNAL_SCHEMES = Set.of("http", "https", "mailto");

    /**
     * Must match {@code OPEN_LINK} in {@code transcript.html}.
     */
    private static final String OPEN_LINK = "acp-open-link:";

    private final WebView webView = new WebView();

    private final TranscriptHtml html;

    private final String placeholder;

    /**
     * Entries changed since the last flush, in the order they were first added.
     */
    private final Map<String, Entry> dirty = new LinkedHashMap<>();

    private final PauseTransition flush = new PauseTransition(Duration.millis(FLUSH_MILLIS));

    private boolean loaded;

    private boolean clearPending = true;

    TranscriptView(TranscriptHtml html, String placeholder) {
        this.html = html;
        this.placeholder = placeholder;
        this.flush.setOnFinished(_ -> flush());
        webView.setContextMenuEnabled(true);
        WebEngine engine = webView.getEngine();
        engine.setOnAlert(TranscriptView::onAlert);
        engine.getLoadWorker().stateProperty().addListener((_, _, state) -> {
            if (state == Worker.State.SUCCEEDED) {
                loaded = true;
                flush();
            }
        });
        URL page = Objects.requireNonNull(getClass().getResource("/ui/transcript.html"), "ui/transcript.html");
        engine.load(page.toExternalForm());
    }

    WebView node() {
        return webView;
    }

    @Override
    public void added(Entry entry) {
        dirty.put(entry.id(), entry);
        schedule();
    }

    @Override
    public void changed(Entry entry) {
        // put, not replace: an entry that was already flushed is no longer in the map.
        dirty.put(entry.id(), entry);
        schedule();
    }

    @Override
    public void cleared() {
        dirty.clear();
        clearPending = true;
        schedule();
    }

    private void schedule() {
        if (loaded && flush.getStatus() != javafx.animation.Animation.Status.RUNNING) {
            flush.playFromStart();
        }
    }

    private void flush() {
        if (!loaded || (!clearPending && dirty.isEmpty())) {
            return;
        }
        StringBuilder script = new StringBuilder();
        if (clearPending) {
            script.append("clearAll(").append(Texts.jsString(placeholder)).append(");");
            clearPending = false;
        }
        for (Entry entry : dirty.values()) {
            script.append("upsert(")
                    .append(Texts.jsString(entry.id()))
                    .append(',')
                    .append(Texts.jsString(html.render(entry)))
                    .append(");");
        }
        dirty.clear();
        webView.getEngine().executeScript(script.toString());
    }

    /**
     * The page asks for links to be opened by raising an alert carrying {@link #OPEN_LINK}.
     */
    private static void onAlert(WebEvent<String> event) {
        String message = event.getData();
        if (message.startsWith(OPEN_LINK)) {
            open(message.substring(OPEN_LINK.length()));
        }
    }

    private static void open(String href) {
        try {
            URI uri = URI.create(href);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!EXTERNAL_SCHEMES.contains(scheme) || !Desktop.isDesktopSupported()) {
                return;
            }
            Thread.ofVirtual().start(() -> {
                try {
                    if ("mailto".equals(scheme)) {
                        Desktop.getDesktop().mail(uri);
                    } else {
                        Desktop.getDesktop().browse(uri);
                    }
                } catch (Exception ex) {
                    logger.warn("Could not open {}: {}", href, ex.getMessage());
                }
            });
        } catch (IllegalArgumentException _) {
            logger.debug("Not a link: {}", href);
        }
    }
}
