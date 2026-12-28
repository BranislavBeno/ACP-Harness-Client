package com.saach.agent.chat.api;

/** Stops something in flight. Calling it more than once does no harm. */
@FunctionalInterface
public interface Cancellable {

    void cancel();
}
