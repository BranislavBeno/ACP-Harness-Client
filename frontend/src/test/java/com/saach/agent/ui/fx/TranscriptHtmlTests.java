package com.saach.agent.ui.fx;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class TranscriptHtmlTests {

    private final TranscriptHtml html = new TranscriptHtml(new MarkdownRenderer());

    @Test
    void rendersAssistantMarkdown() {
        String rendered =
                html.render(new TranscriptModel.AssistantMessage("e1", "**bold**\n\n| a |\n|---|\n| 1 |", false));

        assertThat(rendered)
                .contains("id=\"e1\"")
                .contains("<strong>bold</strong>")
                .contains("<table>");
    }

    @Test
    void escapesHtmlFromTheAgent() {
        String rendered = html.render(new TranscriptModel.AssistantMessage(
                "e1", "<script>alert(1)</script>\n\nsee [x](javascript:void)", false));

        assertThat(rendered)
                .doesNotContain("<script>")
                .doesNotContain("href=\"javascript")
                .contains("&lt;script&gt;")
                .contains("href=\"\">x</a>");
    }

    @Test
    void escapesUserTextAndToolOutputVerbatim() {
        assertThat(html.render(new TranscriptModel.UserMessage("e1", "**<b>**")))
                .contains("**&lt;b&gt;**");
        assertThat(html.render(new TranscriptModel.ToolCall(
                        "e2",
                        "c",
                        "run <x>",
                        "execute",
                        "failed",
                        List.of(new TranscriptModel.ToolOutput("output", "a < b")))))
                .contains("run &lt;x&gt;")
                .contains("a &lt; b")
                .contains("class=\"badge failed\"");
    }

    @Test
    void quotesTextAsJavaScriptStringLiteral() {
        assertThat(Texts.jsString("say \"hi\"\\\n</script>\u2028\u0001"))
                .isEqualTo("\"say \\\"hi\\\"\\\\\\n</script>\\u2028\\u0001\"");
    }
}
