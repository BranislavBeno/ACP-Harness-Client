package com.saach.agent.chat.api;

import java.util.Objects;

/**
 * Something the agent reported outside the protocol, e.g. a misconfiguration it logged;
 * mirrors the harness's {@code AcpHarnessNotice}.
 */
public record Notice(Severity severity, String subject, String detail) {

    public enum Severity {
        WARNING,
        ERROR
    }

    public Notice {
        Objects.requireNonNull(severity, "severity");
        subject = subject == null ? "" : subject.strip();
        detail = detail == null ? "" : detail.strip();
    }

    @Override
    public String toString() {
        return subject.isEmpty() ? detail : subject + ": " + detail;
    }
}
