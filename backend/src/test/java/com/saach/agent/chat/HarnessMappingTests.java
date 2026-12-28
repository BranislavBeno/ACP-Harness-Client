package com.saach.agent.chat;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentclientprotocol.sdk.spec.AcpSchema;
import com.saach.agent.chat.api.ChatEvent;
import com.saach.agent.chat.api.PermissionOptionKind;
import com.saach.agent.chat.api.PermissionQuestion;
import com.saach.agent.chat.api.PlanEntry;
import com.saach.agent.chat.api.PlanEntryPriority;
import com.saach.agent.chat.api.PlanEntryStatus;
import com.saach.agent.chat.api.StopReason;
import com.saach.agent.chat.api.ToolCallContent;
import com.saach.agent.chat.api.ToolCallStatus;
import com.saach.agent.chat.api.ToolKind;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springaicommunity.acp.harness.event.AcpHarnessEvent;

class HarnessMappingTests {

    private static final AcpSchema.PermissionOption ALLOW =
            new AcpSchema.PermissionOption("allow", "Allow", AcpSchema.PermissionOptionKind.ALLOW_ONCE);

    private static final AcpSchema.PermissionOption REJECT =
            new AcpSchema.PermissionOption("reject", "Reject", AcpSchema.PermissionOptionKind.REJECT_ONCE);

    @Test
    void mapsEveryEventTheHarnessSends() {
        assertThat(HarnessMapping.event(new AcpHarnessEvent.Text("hi"))).isEqualTo(new ChatEvent.Text("hi"));
        assertThat(HarnessMapping.event(new AcpHarnessEvent.Thought("hm"))).isEqualTo(new ChatEvent.Thought("hm"));
        assertThat(HarnessMapping.event(new AcpHarnessEvent.ToolCallStarted(
                        "c1", "Run", AcpSchema.ToolKind.SWITCH_MODE, AcpSchema.ToolCallStatus.PENDING)))
                .isEqualTo(new ChatEvent.ToolCallStarted("c1", "Run", ToolKind.SWITCH_MODE, ToolCallStatus.PENDING));
        assertThat(HarnessMapping.event(new AcpHarnessEvent.ToolCallUpdated("c1", null, null)))
                .isEqualTo(new ChatEvent.ToolCallUpdated("c1", null, null));
        assertThat(HarnessMapping.event(new AcpHarnessEvent.PlanUpdated(List.of(new AcpSchema.PlanEntry(
                        "a", AcpSchema.PlanEntryPriority.HIGH, AcpSchema.PlanEntryStatus.IN_PROGRESS)))))
                .isEqualTo(new ChatEvent.PlanUpdated(
                        List.of(new PlanEntry("a", PlanEntryPriority.HIGH, PlanEntryStatus.IN_PROGRESS))));
        assertThat(HarnessMapping.event(new AcpHarnessEvent.UsageUpdated(10, 100, 0.5, "USD")))
                .isEqualTo(new ChatEvent.UsageUpdated(10, 100, 0.5, "USD"));
        assertThat(HarnessMapping.event(new AcpHarnessEvent.ModeChanged("code")))
                .isEqualTo(new ChatEvent.ModeChanged("code"));
        assertThat(HarnessMapping.event(new AcpHarnessEvent.ConfigChanged(List.of())))
                .isEqualTo(new ChatEvent.ConfigChanged());
        assertThat(HarnessMapping.event(new AcpHarnessEvent.Completed(AcpSchema.StopReason.MAX_TOKENS)))
                .isEqualTo(new ChatEvent.Completed(StopReason.MAX_TOKENS));
        assertThat(HarnessMapping.event(new AcpHarnessEvent.Completed(null))).isEqualTo(new ChatEvent.Completed(null));
        IllegalStateException boom = new IllegalStateException("boom");
        assertThat(HarnessMapping.event(new AcpHarnessEvent.Failed(boom))).isEqualTo(new ChatEvent.Failed(boom));
    }

    @Test
    void keepsValuesTheProtocolDoesNotKnow() {
        ChatEvent event = HarnessMapping.event(
                new AcpHarnessEvent.ToolCallUpdated("c1", AcpSchema.ToolCallStatus.of("waiting"), List.of()));

        assertThat(event).isEqualTo(new ChatEvent.ToolCallUpdated("c1", new ToolCallStatus("waiting"), List.of()));
    }

    @Test
    void mapsToolCallContent() {
        assertThat(HarnessMapping.content(List.of(
                        new AcpSchema.ToolCallContentBlock("content", new AcpSchema.TextContent("ok")),
                        new AcpSchema.ToolCallDiff("diff", "/w/a.txt", null, "new"),
                        new AcpSchema.ToolCallTerminal("terminal", "t1"))))
                .containsExactly(
                        new ToolCallContent.Block(new ToolCallContent.ContentBlock.Text("ok")),
                        new ToolCallContent.Diff("/w/a.txt", null, "new"),
                        new ToolCallContent.Terminal("t1"));
    }

    @Test
    void permissionPromptGetsTheFullRequestAndItsAnswerMapsBack() {
        AcpSchema.ToolCallUpdate call = new AcpSchema.ToolCallUpdate(
                "t1",
                "shell · ls",
                null,
                AcpSchema.ToolKind.EXECUTE,
                null,
                null,
                null,
                Map.of("command", "ls -la"),
                null,
                null);
        AcpSchema.RequestPermissionRequest request =
                new AcpSchema.RequestPermissionRequest("s", call, List.of(ALLOW, REJECT));
        AtomicReference<PermissionQuestion> asked = new AtomicReference<>();
        HarnessPermissionPrompt prompt = new HarnessPermissionPrompt(question -> {
            asked.set(question);
            return question.options().get(1);
        });
        org.springaicommunity.acp.harness.permission.PermissionQuestion question =
                new org.springaicommunity.acp.harness.permission.PermissionQuestion(
                        "shell", "shell · ls", AcpSchema.ToolKind.EXECUTE, List.of(ALLOW, REJECT));

        AcpSchema.PermissionOption answer = PermissionCapture.capturing((toolName, options) -> prompt.ask(question))
                .decide(request, "shell");

        assertThat(answer).isSameAs(REJECT);
        assertThat(asked.get().describe()).isEqualTo("shell · ls");
        assertThat(asked.get().kind()).isEqualTo(ToolKind.EXECUTE);
        assertThat(asked.get().rawInput()).isEqualTo(Map.of("command", "ls -la"));
        assertThat(asked.get().options().get(0).kind()).isEqualTo(PermissionOptionKind.ALLOW_ONCE);
    }

    @Test
    void cancelledPermissionPromptAnswersNothing() {
        HarnessPermissionPrompt prompt = new HarnessPermissionPrompt(question -> null);

        assertThat(prompt.ask(new org.springaicommunity.acp.harness.permission.PermissionQuestion(
                        "shell", null, null, List.of(ALLOW))))
                .isNull();
    }
}
