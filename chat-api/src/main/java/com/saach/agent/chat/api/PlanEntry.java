package com.saach.agent.chat.api;

/** One step of the agent's plan; mirrors ACP's {@code PlanEntry}. */
public record PlanEntry(String content, PlanEntryPriority priority, PlanEntryStatus status) {}
