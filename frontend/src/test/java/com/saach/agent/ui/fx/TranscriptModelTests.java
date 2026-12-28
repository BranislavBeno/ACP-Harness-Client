package com.saach.agent.ui.fx;

import static org.assertj.core.api.Assertions.assertThat;

import com.saach.agent.chat.api.ChatEvent;
import com.saach.agent.chat.api.PlanEntry;
import com.saach.agent.chat.api.PlanEntryPriority;
import com.saach.agent.chat.api.PlanEntryStatus;
import com.saach.agent.chat.api.StopReason;
import com.saach.agent.chat.api.ToolCallContent;
import com.saach.agent.chat.api.ToolCallStatus;
import com.saach.agent.chat.api.ToolKind;
import com.saach.agent.ui.fx.TranscriptModel.AssistantMessage;
import com.saach.agent.ui.fx.TranscriptModel.Entry;
import com.saach.agent.ui.fx.TranscriptModel.Plan;
import com.saach.agent.ui.fx.TranscriptModel.Status;
import com.saach.agent.ui.fx.TranscriptModel.StatusKind;
import com.saach.agent.ui.fx.TranscriptModel.Thought;
import com.saach.agent.ui.fx.TranscriptModel.ToolCall;
import com.saach.agent.ui.fx.TranscriptModel.UserMessage;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TranscriptModelTests {

    private final TranscriptModel model = new TranscriptModel(true);

    @Test
    void streamedTextIsAppendedUntilSomethingElseArrives() {
        model.user("hi");
        model.apply(new ChatEvent.Text("Hel"));
        model.apply(new ChatEvent.Text("lo"));
        model.apply(new ChatEvent.ToolCallStarted("c1", "Read file", ToolKind.READ));
        model.apply(new ChatEvent.Text("Done"));

        List<Entry> entries = model.entries();
        assertThat(entries).hasSize(4);
        assertThat(entries.get(0)).isInstanceOf(UserMessage.class);
        assertThat(((AssistantMessage) entries.get(1)).markdown()).isEqualTo("Hello");
        assertThat(((ToolCall) entries.get(2)).kind()).isEqualTo("read");
        assertThat(((AssistantMessage) entries.get(3)).markdown()).isEqualTo("Done");
    }

    @Test
    void thoughtIsExpandedWhenTheTurnGaveNoAnswer() {
        model.user("one");
        model.apply(new ChatEvent.Text("answered"));
        model.apply(new ChatEvent.Completed(StopReason.END_TURN));
        model.user("who are you");
        model.apply(new ChatEvent.Thought("I am goose.\nI can help with code."));
        model.apply(new ChatEvent.Completed(StopReason.END_TURN));

        Thought thought = (Thought) model.entries().get(3);
        assertThat(thought.expanded()).isTrue();
        assertThat(thought.text()).isEqualTo("I am goose.\nI can help with code.");
    }

    @Test
    void thoughtStaysCollapsedWhenTheTurnAnswered() {
        model.user("who are you");
        model.apply(new ChatEvent.Thought("They ask who I am."));
        model.apply(new ChatEvent.Text("I am goose."));
        model.apply(new ChatEvent.Completed(StopReason.END_TURN));

        assertThat(((Thought) model.entries().get(1)).expanded()).isFalse();
    }

    @Test
    void hiddenThoughtIsShownWhenTheTurnGaveNoAnswer() {
        TranscriptModel quiet = new TranscriptModel(false);
        quiet.user("who are you");
        quiet.apply(new ChatEvent.Thought("I am goose."));
        quiet.apply(new ChatEvent.Completed(StopReason.END_TURN));

        assertThat(quiet.entries()).hasSize(2);
        assertThat(((Thought) quiet.entries().get(1)).expanded()).isTrue();
    }

    @Test
    void nextTurnStartsANewAssistantMessage() {
        model.user("one");
        model.apply(new ChatEvent.Text("a"));
        model.apply(new ChatEvent.Completed(StopReason.END_TURN));
        model.user("two");
        model.apply(new ChatEvent.Text("b"));

        assertThat(model.entries()).hasSize(4);
        assertThat(((AssistantMessage) model.entries().get(3)).markdown()).isEqualTo("b");
    }

    @Test
    void toolCallUpdatesReplaceTheCallInPlace() {
        List<Entry> changed = new ArrayList<>();
        model.addListener(listener(changed));
        model.apply(new ChatEvent.ToolCallStarted("c1", null, null));
        model.apply(new ChatEvent.ToolCallUpdated(
                "c1",
                ToolCallStatus.COMPLETED,
                List.of(
                        new ToolCallContent.Block(new ToolCallContent.ContentBlock.Text("ok")),
                        new ToolCallContent.Diff("/w/a.txt", null, "new"))));

        ToolCall call = (ToolCall) model.entries().get(0);
        assertThat(call.title()).isEqualTo("tool call");
        assertThat(call.status()).isEqualTo("completed");
        assertThat(call.output())
                .containsExactly(
                        new TranscriptModel.ToolOutput("output", "ok"),
                        new TranscriptModel.ToolOutput("new file /w/a.txt", "new"));
        assertThat(changed).containsExactly(call);
    }

    @Test
    void planIsReplacedWithinATurnAndNewInTheNext() {
        model.user("go");
        model.apply(new ChatEvent.PlanUpdated(List.of(entry("a", PlanEntryStatus.IN_PROGRESS))));
        model.apply(new ChatEvent.PlanUpdated(List.of(entry("a", PlanEntryStatus.COMPLETED))));
        assertThat(model.entries()).hasSize(2);
        assertThat(((Plan) model.entries().get(1)).items().get(0).status()).isEqualTo("completed");

        model.apply(new ChatEvent.Completed(null));
        model.user("again");
        model.apply(new ChatEvent.PlanUpdated(List.of(entry("b", PlanEntryStatus.PENDING))));
        assertThat(model.entries()).hasSize(4);
    }

    @Test
    void thoughtsAreAccumulatedOrHidden() {
        model.apply(new ChatEvent.Thought("think"));
        model.apply(new ChatEvent.Thought("ing"));
        assertThat(((Thought) model.entries().get(0)).text()).isEqualTo("thinking");

        TranscriptModel hidden = new TranscriptModel(false);
        hidden.apply(new ChatEvent.Thought("secret"));
        assertThat(hidden.entries()).isEmpty();
    }

    @Test
    void terminalEventsAreReported() {
        model.apply(new ChatEvent.Completed(StopReason.MAX_TOKENS));
        model.apply(new ChatEvent.Failed(new IllegalStateException("boom")));
        model.cancelled();

        assertThat(model.entries())
                .extracting(entry -> ((Status) entry).kind())
                .containsExactly(StatusKind.INFO, StatusKind.ERROR, StatusKind.CANCELLED);
        assertThat(((Status) model.entries().get(0)).text()).isEqualTo("turn ended: MAX_TOKENS");
        assertThat(((Status) model.entries().get(1)).text()).isEqualTo("boom");
    }

    @Test
    void usageIsTrackedAndClearedWithTheTranscript() {
        ChatEvent.UsageUpdated usage = new ChatEvent.UsageUpdated(10, 100, null, null);
        model.apply(usage);
        assertThat(model.usage()).isEqualTo(usage);
        assertThat(model.entries()).isEmpty();

        model.clear();
        assertThat(model.usage()).isNull();
    }

    private static PlanEntry entry(String content, PlanEntryStatus status) {
        return new PlanEntry(content, PlanEntryPriority.MEDIUM, status);
    }

    private static TranscriptModel.Listener listener(List<Entry> changed) {
        return new TranscriptModel.Listener() {
            @Override
            public void added(Entry entry) {}

            @Override
            public void changed(Entry entry) {
                changed.add(entry);
            }

            @Override
            public void cleared() {}
        };
    }
}
