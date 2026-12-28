package com.saach.agent.chat;

import com.agentclientprotocol.sdk.spec.AcpSchema;
import com.saach.agent.chat.api.ChatEvent;
import com.saach.agent.chat.api.Notice;
import com.saach.agent.chat.api.OptionResolution;
import com.saach.agent.chat.api.PermissionOption;
import com.saach.agent.chat.api.PermissionOptionKind;
import com.saach.agent.chat.api.PermissionQuestion;
import com.saach.agent.chat.api.PlanEntry;
import com.saach.agent.chat.api.PlanEntryPriority;
import com.saach.agent.chat.api.PlanEntryStatus;
import com.saach.agent.chat.api.StopReason;
import com.saach.agent.chat.api.StoredSession;
import com.saach.agent.chat.api.ToolCallContent;
import com.saach.agent.chat.api.ToolCallStatus;
import com.saach.agent.chat.api.ToolKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springaicommunity.acp.harness.event.AcpHarnessEvent;
import org.springaicommunity.acp.harness.runtime.AcpHarnessNotice;

/** Translates the ACP harness's types into the chat API's mirrors of them. */
@NullMarked
final class HarnessMapping {

    private HarnessMapping() {}

    /** @return the event, or null for a kind of event this client does not know */
    static ChatEvent event(AcpHarnessEvent event) {
        return switch (event) {
            case AcpHarnessEvent.Text(String text) -> new ChatEvent.Text(Objects.toString(text, ""));
            case AcpHarnessEvent.Thought(String text) -> new ChatEvent.Thought(Objects.toString(text, ""));
            case AcpHarnessEvent.ToolCallStarted(
                    String id,
                    String title,
                    AcpSchema.ToolKind kind,
                    AcpSchema.ToolCallStatus status) ->
                new ChatEvent.ToolCallStarted(id, title, toolKind(kind), status(status));
            case AcpHarnessEvent.ToolCallUpdated(
                    String id,
                    AcpSchema.ToolCallStatus status,
                    List<AcpSchema.ToolCallContent> content) ->
                new ChatEvent.ToolCallUpdated(id, status(status), content == null ? null : content(content));
            case AcpHarnessEvent.PlanUpdated(List<AcpSchema.PlanEntry> entries) ->
                new ChatEvent.PlanUpdated(
                        entries.stream().map(HarnessMapping::planEntry).toList());
            case AcpHarnessEvent.UsageUpdated(
                    long contextUsed,
                    long contextSize,
                    Double costAmount,
                    String costCurrency) ->
                new ChatEvent.UsageUpdated(contextUsed, contextSize, costAmount, costCurrency);
            case AcpHarnessEvent.ModeChanged(String modeId) -> new ChatEvent.ModeChanged(modeId);
            case AcpHarnessEvent.ConfigChanged _ -> new ChatEvent.ConfigChanged();
            case AcpHarnessEvent.Completed(AcpSchema.StopReason reason) ->
                new ChatEvent.Completed(reason == null ? null : new StopReason(reason.value()));
            case AcpHarnessEvent.Failed(Throwable cause) -> new ChatEvent.Failed(cause);
        };
    }

    static List<ToolCallContent> content(List<AcpSchema.ToolCallContent> content) {
        List<ToolCallContent> mapped = new ArrayList<>();
        for (AcpSchema.ToolCallContent item : content) {
            switch (item) {
                case AcpSchema.ToolCallContentBlock block ->
                    mapped.add(new ToolCallContent.Block(
                            block.content() instanceof AcpSchema.TextContent text
                                    ? new ToolCallContent.ContentBlock.Text(Objects.toString(text.text(), ""))
                                    : new ToolCallContent.ContentBlock.Other(typeOf(block.content()))));
                case AcpSchema.ToolCallDiff diff ->
                    mapped.add(new ToolCallContent.Diff(
                            Objects.toString(diff.path(), ""), diff.oldText(), Objects.toString(diff.newText(), "")));
                case AcpSchema.ToolCallTerminal terminal ->
                    mapped.add(new ToolCallContent.Terminal(Objects.toString(terminal.terminalId(), "")));
                default -> {
                    // not shown
                }
            }
        }
        return List.copyOf(mapped);
    }

    static Notice notice(AcpHarnessNotice notice) {
        return new Notice(Notice.Severity.valueOf(notice.severity().name()), notice.subject(), notice.detail());
    }

    static OptionResolution resolution(org.springaicommunity.acp.harness.config.OptionResolution resolution) {
        return new OptionResolution(
                String.valueOf(resolution.option()),
                resolution.requested(),
                resolution.applied(),
                OptionResolution.Mechanism.valueOf(resolution.mechanism().name()),
                resolution.detail());
    }

    static StoredSession storedSession(org.springaicommunity.acp.harness.session.StoredSession session) {
        return new StoredSession(session.sessionId(), session.cwd(), session.title(), session.updatedAt());
    }

    static PermissionOption permissionOption(AcpSchema.PermissionOption option) {
        return new PermissionOption(
                option.optionId(),
                option.name(),
                new PermissionOptionKind(option.kind().value()));
    }

    /**
     * @param request the raw request the question was made from, which carries the tool's
     * full input; null when it was not captured
     */
    static PermissionQuestion question(
            org.springaicommunity.acp.harness.permission.PermissionQuestion question,
            AcpSchema.@Nullable RequestPermissionRequest request) {
        AcpSchema.ToolCallUpdate call = request == null ? null : request.toolCall();
        return new PermissionQuestion(
                question.toolName(),
                question.title(),
                toolKind(question.kind()),
                question.options().stream()
                        .map(HarnessMapping::permissionOption)
                        .toList(),
                call == null ? null : call.rawInput(),
                call == null || call.content() == null ? null : content(call.content()));
    }

    static @Nullable ToolKind toolKind(AcpSchema.@Nullable ToolKind kind) {
        if (kind == null) {
            return null;
        }
        try {
            return ToolKind.valueOf(kind.name());
        } catch (IllegalArgumentException _) {
            return ToolKind.OTHER;
        }
    }

    private static @Nullable ToolCallStatus status(AcpSchema.@Nullable ToolCallStatus status) {
        return status == null ? null : new ToolCallStatus(status.value());
    }

    private static PlanEntry planEntry(AcpSchema.PlanEntry entry) {
        return new PlanEntry(
                Objects.toString(entry.content(), ""),
                new PlanEntryPriority(entry.priority().value()),
                new PlanEntryStatus(entry.status().value()));
    }

    private static String typeOf(AcpSchema.@Nullable ContentBlock block) {
        if (block == null) {
            return "unknown";
        }
        String name = block.getClass().getSimpleName();
        return name.endsWith("Content")
                ? name.substring(0, name.length() - "Content".length()).toLowerCase(Locale.ROOT)
                : name;
    }
}
