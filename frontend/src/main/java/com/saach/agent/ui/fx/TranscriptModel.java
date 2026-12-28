package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.ChatEvent;
import com.saach.agent.chat.api.PlanEntry;
import com.saach.agent.chat.api.StopReason;
import com.saach.agent.chat.api.ToolCallContent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * The conversation as shown: agent events folded into an ordered list of entries.
 *
 * <p>
 * Not thread-safe and free of JavaFX types; the UI calls it on the FX thread only.
 * Streaming text is appended to the latest entry of the same kind as long as nothing else
 * came in between, so the transcript keeps the order the agent worked in.
 */
public final class TranscriptModel {

    public sealed interface Entry {

        String id();
    }

    public record UserMessage(String id, String text) implements Entry {}

    public record AssistantMessage(String id, String markdown, boolean unprompted) implements Entry {}

    /** {@code expanded} when the turn gave no answer but this thought, so it is the answer. */
    public record Thought(String id, String text, boolean expanded) implements Entry {

        public Thought(String id, String text) {
            this(id, text, false);
        }
    }

    public record ToolCall(
            String id,
            String callId,
            String title,
            @Nullable String kind,
            String status,
            List<ToolOutput> output) implements Entry {}

    public record ToolOutput(String label, String body) {}

    public record Plan(String id, List<PlanItem> items) implements Entry {}

    public record PlanItem(String content, String status, String priority) {}

    public record Notice(String id, boolean error, String text) implements Entry {}

    public enum StatusKind {
        INFO,
        ERROR,
        CANCELLED
    }

    public record Status(String id, StatusKind kind, String text) implements Entry {}

    /** Told about every change, in the order they happen. */
    public interface Listener {

        void added(Entry entry);

        void changed(Entry entry);

        void cleared();

        default void usageChanged(ChatEvent.UsageUpdated usage) {}
    }

    private final List<Entry> entries = new ArrayList<>();

    private final List<Listener> listeners = new ArrayList<>();

    private final boolean showThoughts;

    private long nextId;

    /** Index of the entry the current turn streams into, or -1. */
    private int streaming = -1;

    /** Index of this turn's plan entry, or -1 when the turn has none yet. */
    private int planIndex = -1;

    /** Index of the first entry of the current turn. */
    private int turnStart;

    /** This turn's reasoning while thoughts are hidden, in case it turns out to be the answer. */
    private final StringBuilder hiddenThoughts = new StringBuilder();

    private ChatEvent.@Nullable UsageUpdated usage;

    public TranscriptModel(boolean showThoughts) {
        this.showThoughts = showThoughts;
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public ChatEvent.@Nullable UsageUpdated usage() {
        return usage;
    }

    public void user(String text) {
        endTurn();
        add(new UserMessage(newId(), text));
        turnStart = entries.size();
    }

    /** Text the agent sent while no turn was running. */
    public void unprompted(String text) {
        add(new AssistantMessage(newId(), text, true));
        streaming = -1;
    }

    public void apply(ChatEvent event) {
        switch (event) {
            case ChatEvent.Text(String text) -> appendText(text);
            case ChatEvent.Thought(String text) -> {
                if (showThoughts) {
                    appendThought(text);
                } else {
                    hiddenThoughts.append(text);
                }
            }
            case ChatEvent.ToolCallStarted call -> toolStarted(call);
            case ChatEvent.ToolCallUpdated update -> toolUpdated(update);
            case ChatEvent.PlanUpdated(List<PlanEntry> planEntries) -> planUpdated(planEntries);
            case ChatEvent.UsageUpdated update -> {
                usage = update;
                listeners.forEach(listener -> listener.usageChanged(update));
            }
            case ChatEvent.ModeChanged(String modeId) -> status(StatusKind.INFO, "mode: " + modeId);
            case ChatEvent.ConfigChanged() -> {
                // no action
            }
            case ChatEvent.Completed(StopReason reason) -> {
                if (reason != null && !StopReason.END_TURN.equals(reason)) {
                    status(StatusKind.INFO, "turn ended: " + reason.value().toUpperCase(Locale.ROOT));
                }
                surfaceThoughtIfUnanswered();
                endTurn();
            }
            case ChatEvent.Failed(Throwable cause) -> {
                status(StatusKind.ERROR, Texts.messageOf(cause));
                endTurn();
            }
        }
    }

    public void notice(com.saach.agent.chat.api.Notice notice) {
        add(new Notice(
                newId(), notice.severity() == com.saach.agent.chat.api.Notice.Severity.ERROR, notice.toString()));
        streaming = -1;
    }

    public void info(String text) {
        status(StatusKind.INFO, text);
    }

    public void error(String text) {
        status(StatusKind.ERROR, text);
    }

    public void cancelled() {
        status(StatusKind.CANCELLED, "cancelled");
        endTurn();
    }

    public void clear() {
        entries.clear();
        endTurn();
        turnStart = 0;
        usage = null;
        listeners.forEach(Listener::cleared);
    }

    private void endTurn() {
        streaming = -1;
        planIndex = -1;
        hiddenThoughts.setLength(0);
    }

    /**
     * Some models put their whole reply into their reasoning and send no answer text. A
     * collapsed thought would then show only its first line, so it is expanded instead.
     */
    private void surfaceThoughtIfUnanswered() {
        int last = -1;
        for (int i = Math.min(turnStart, entries.size()); i < entries.size(); i++) {
            switch (entries.get(i)) {
                case AssistantMessage message
                when !message.unprompted() -> {
                    return;
                }
                case Thought _ -> last = i;
                default -> {
                    // no default action
                }
            }
        }
        if (last >= 0) {
            Thought thought = (Thought) entries.get(last);
            replace(last, new Thought(thought.id(), thought.text(), true));
        } else if (!hiddenThoughts.isEmpty() && !hiddenThoughts.toString().isBlank()) {
            add(new Thought(newId(), hiddenThoughts.toString(), true));
        }
    }

    private void appendText(String delta) {
        if (current() instanceof AssistantMessage(String id, String markdown, boolean unprompted) && !unprompted) {
            replace(streaming, new AssistantMessage(id, markdown + delta, false));
        } else if (!delta.isBlank()) {
            add(new AssistantMessage(newId(), delta, false));
            streaming = entries.size() - 1;
        }
    }

    private void appendThought(String delta) {
        if (current() instanceof Thought(String id, String text, boolean expanded)) {
            replace(streaming, new Thought(id, text + delta, expanded));
        } else if (!delta.isBlank()) {
            add(new Thought(newId(), delta));
            streaming = entries.size() - 1;
        }
    }

    private void toolStarted(ChatEvent.ToolCallStarted call) {
        String title = call.title() == null || call.title().isBlank()
                ? "tool call"
                : call.title().strip();
        String kind = call.kind() == null ? null : call.kind().value();
        add(new ToolCall(newId(), call.id(), title, kind, "pending", List.of()));
        streaming = -1;
    }

    private void toolUpdated(ChatEvent.ToolCallUpdated update) {
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (entries.get(i)
                            instanceof
                            ToolCall(
                                    String id,
                                    String callId,
                                    String title,
                                    String kind,
                                    String oldStatus,
                                    List<ToolOutput> oldOutput)
                    && callId.equals(update.id())) {
                String status =
                        update.status() == null ? oldStatus : update.status().value();
                List<ToolOutput> output = update.content() == null ? oldOutput : outputOf(update.content());
                replace(i, new ToolCall(id, callId, title, kind, status, output));
                return;
            }
        }
    }

    private void planUpdated(List<PlanEntry> planEntries) {
        List<PlanItem> items =
                planEntries.stream().map(TranscriptModel::toPlanItem).toList();
        if (planIndex >= 0) {
            replace(planIndex, new Plan(entries.get(planIndex).id(), items));
        } else {
            add(new Plan(newId(), items));
            planIndex = entries.size() - 1;
            streaming = -1;
        }
    }

    private static PlanItem toPlanItem(PlanEntry entry) {
        return new PlanItem(
                entry.content(), entry.status().value(), entry.priority().value());
    }

    private void status(StatusKind kind, String text) {
        add(new Status(newId(), kind, text));
        streaming = -1;
    }

    private @Nullable Entry current() {
        return streaming >= 0 && streaming < entries.size() ? entries.get(streaming) : null;
    }

    private void add(Entry entry) {
        entries.add(entry);
        listeners.forEach(listener -> listener.added(entry));
    }

    private void replace(int index, Entry entry) {
        entries.set(index, entry);
        listeners.forEach(listener -> listener.changed(entry));
    }

    private String newId() {
        return "e" + (++nextId);
    }

    static List<ToolOutput> outputOf(List<ToolCallContent> content) {
        List<ToolOutput> output = new ArrayList<>();
        for (ToolCallContent item : content) {
            switch (item) {
                case ToolCallContent.Block(ToolCallContent.ContentBlock.Text(String text)) ->
                    output.add(new ToolOutput("output", text));
                case ToolCallContent.Block _ -> {
                    // only text is shown
                }
                case ToolCallContent.Diff(String path, String oldText, String newText) ->
                    output.add(new ToolOutput((oldText == null ? "new file " : "edit ") + path, newText));
                case ToolCallContent.Terminal(String terminalId) -> output.add(new ToolOutput("terminal", terminalId));
            }
        }
        return List.copyOf(output);
    }
}
