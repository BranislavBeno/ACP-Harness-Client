package com.saach.agent.ui.fx;

import static org.assertj.core.api.Assertions.assertThat;

import com.saach.agent.chat.api.PermissionOption;
import com.saach.agent.chat.api.PermissionOptionKind;
import com.saach.agent.chat.api.PermissionQuestion;
import com.saach.agent.chat.api.ToolCallContent;
import com.saach.agent.chat.api.ToolKind;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class PermissionDetailsTests {

    private static final PermissionOption ALLOW =
            new PermissionOption("allow", "Allow", PermissionOptionKind.ALLOW_ONCE);

    @Test
    void detailsShowTheFullToolInput() {
        String command = "Get-Date; Write-Output 'a long command the title cuts off'\nGet-ChildItem";

        String details = PermissionDetails.of(question(Map.of("command", command), null));

        assertThat(details).isEqualTo("command:\n" + command);
    }

    @Test
    void detailsAddWhatTheToolCallCarries() {
        String details =
                PermissionDetails.of(question("ls", List.of(new ToolCallContent.Diff("/w/a.txt", "old", "new"))));

        assertThat(details).isEqualTo("ls\n\nedit /w/a.txt:\nnew");
    }

    @Test
    void detailsAreEmptyWithoutInputOrContent() {
        assertThat(PermissionDetails.of(question(null, null))).isEmpty();
    }

    private static PermissionQuestion question(@Nullable Object rawInput, @Nullable List<ToolCallContent> content) {
        return new PermissionQuestion(
                "shell", "shell · Get-Date...", ToolKind.EXECUTE, List.of(ALLOW), rawInput, content);
    }
}
