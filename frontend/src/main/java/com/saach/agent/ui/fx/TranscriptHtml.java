package com.saach.agent.ui.fx;

import static com.saach.agent.ui.fx.Texts.escapeHtml;

import com.saach.agent.ui.fx.TranscriptModel.Entry;
import java.util.Locale;
import org.jspecify.annotations.NullMarked;

/**
 * One transcript entry as an HTML fragment. Only assistant text is treated as Markdown;
 * everything else is escaped verbatim.
 */
@NullMarked
final class TranscriptHtml {

    private final MarkdownRenderer markdown;

    TranscriptHtml(MarkdownRenderer markdown) {
        this.markdown = markdown;
    }

    String render(Entry entry) {
        String id = escapeHtml(entry.id());
        return switch (entry) {
            case TranscriptModel.UserMessage user ->
                "<div class=\"entry user\" id=\"" + id + "\"><div class=\"bubble\">" + escapeHtml(user.text())
                        + "</div></div>";
            case TranscriptModel.AssistantMessage assistant ->
                "<div class=\"entry assistant"
                        + (assistant.unprompted() ? " unprompted" : "") + "\" id=\"" + id + "\">"
                        + (assistant.unprompted() ? "<div class=\"meta\">the agent, between turns</div>" : "")
                        + "<div class=\"bubble markdown\">" + markdown.render(assistant.markdown()) + "</div></div>";
            case TranscriptModel.Thought thought ->
                "<div class=\"entry thought\" id=\"" + id + "\">"
                        + "<details data-k=\"t\"" + (thought.expanded() ? " open" : "")
                        + "><summary><span class=\"kind\">thought</span> " + escapeHtml(Texts.firstLine(thought.text()))
                        + "</summary><pre>" + escapeHtml(thought.text().strip()) + "</pre></details></div>";
            case TranscriptModel.ToolCall call -> toolCall(id, call);
            case TranscriptModel.Plan plan -> plan(id, plan);
            case TranscriptModel.Notice notice ->
                "<div class=\"entry notice" + (notice.error() ? " error" : "") + "\" id=\"" + id + "\">⚠ agent: "
                        + escapeHtml(notice.text()) + "</div>";
            case TranscriptModel.Status status ->
                "<div class=\"entry status "
                        + status.kind().name().toLowerCase(Locale.ROOT) + "\" id=\"" + id + "\">"
                        + escapeHtml(status.text()) + "</div>";
        };
    }

    private static String toolCall(String id, TranscriptModel.ToolCall call) {
        StringBuilder html =
                new StringBuilder("<div class=\"entry tool\" id=\"").append(id).append("\">");
        html.append("<details data-k=\"c\"><summary>")
                .append("<span class=\"badge ")
                .append(escapeHtml(call.status()))
                .append("\">")
                .append(escapeHtml(statusLabel(call.status())))
                .append("</span> ");
        if (call.kind() != null) {
            html.append("<span class=\"kind\">").append(escapeHtml(call.kind())).append("</span> ");
        }
        html.append(escapeHtml(call.title())).append("</summary>");
        if (call.output().isEmpty()) {
            html.append("<div class=\"meta\">no output</div>");
        }
        for (TranscriptModel.ToolOutput output : call.output()) {
            html.append("<div class=\"meta\">")
                    .append(escapeHtml(output.label()))
                    .append("</div><pre>")
                    .append(escapeHtml(output.body()))
                    .append("</pre>");
        }
        return html.append("</details></div>").toString();
    }

    private static String plan(String id, TranscriptModel.Plan plan) {
        long done = plan.items().stream()
                .filter(item -> "completed".equals(item.status()))
                .count();
        StringBuilder html =
                new StringBuilder("<div class=\"entry plan\" id=\"").append(id).append("\">");
        html.append("<div class=\"meta\">plan · ")
                .append(done)
                .append("/")
                .append(plan.items().size())
                .append(" done</div><ul>");
        for (TranscriptModel.PlanItem item : plan.items()) {
            html.append("<li class=\"")
                    .append(escapeHtml(item.status()))
                    .append("\"><span class=\"mark\">")
                    .append(
                            switch (item.status()) {
                                case "completed" -> "✔";
                                case "in_progress" -> "▶";
                                default -> "○";
                            })
                    .append("</span> ")
                    .append(escapeHtml(item.content()));
            if ("high".equals(item.priority())) {
                html.append(" <span class=\"prio\">high</span>");
            }
            html.append("</li>");
        }
        return html.append("</ul></div>").toString();
    }

    private static String statusLabel(String status) {
        return switch (status) {
            case "pending" -> "pending";
            case "in_progress" -> "running";
            case "completed" -> "done";
            case "failed" -> "failed";
            default -> status;
        };
    }
}
