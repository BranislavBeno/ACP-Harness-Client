package com.saach.agent.ui.fx;

import static org.assertj.core.api.Assertions.assertThat;

import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessProfile.PermissionPolicy;
import java.util.List;
import org.junit.jupiter.api.Test;

class HarnessProfileFormTests {

    @Test
    void fieldsAreTrimmedAndBlankOnesUnset() {
        HarnessProfile profile = new HarnessProfileForm.Fields(
                        " work ",
                        "goose",
                        " ",
                        "",
                        "openai",
                        "",
                        "https://example.com/v1 ",
                        " ACP_API_KEY",
                        PermissionPolicy.ASK,
                        "")
                .toProfile();

        assertThat(profile)
                .isEqualTo(new HarnessProfile(
                        "work",
                        "goose",
                        null,
                        null,
                        "openai",
                        null,
                        "https://example.com/v1",
                        "ACP_API_KEY",
                        PermissionPolicy.ASK,
                        null));
        assertThat(HarnessProfileForm.Fields.of(profile).toProfile()).isEqualTo(profile);
    }

    @Test
    void reportsEveryProblem() {
        HarnessProfile valid = HarnessProfileForm.newProfile(List.of());
        HarnessProfile unnamed = valid.withName("");
        HarnessProfile bad = new HarnessProfile(
                "bad", " ", null, null, null, null, "not a url", "sk-literal-key", PermissionPolicy.ASK, null);

        assertThat(HarnessProfileForm.problems(List.of(valid))).isEmpty();
        assertThat(HarnessProfileForm.problems(List.of(valid, valid, unnamed, bad)))
                .hasSize(5)
                .anyMatch(problem -> problem.contains("More than one"))
                .anyMatch(problem -> problem.contains("no name"))
                .anyMatch(problem -> problem.contains("no runtime"))
                .anyMatch(problem -> problem.contains("environment variable"))
                .anyMatch(problem -> problem.contains("not a valid URL"));
    }

    @Test
    void newAndCopiedProfilesGetFreeNames() {
        HarnessProfile first = HarnessProfileForm.newProfile(List.of());

        assertThat(first.name()).isEqualTo("harness");
        assertThat(HarnessProfileForm.newProfile(List.of("harness", "harness 2"))
                        .name())
                .isEqualTo("harness 3");
        assertThat(HarnessProfileForm.copyOf(first, List.of("harness")).name()).isEqualTo("harness copy");
    }
}
