package com.saach.agent.ui.desktop;

import com.saach.agent.ui.fx.FxDesktop;
import java.util.function.Function;
import org.jspecify.annotations.NullMarked;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;

/**
 * Ties the desktop window's lifecycle to the application's: the window opens once the
 * application is ready, closing the window closes the application (which stops the
 * agent), and closing the application (Ctrl-C in its terminal, say) closes the window.
 */
@NullMarked
final class DesktopLauncher {

    private final FxDesktop desktop;

    private final ConfigurableApplicationContext context;

    /** @param desktop makes the window, given what to run when the person leaves */
    DesktopLauncher(Function<Runnable, FxDesktop> desktop, ConfigurableApplicationContext context) {
        this.desktop = desktop.apply(context::close);
        this.context = context;
    }

    @EventListener
    void onReady(ApplicationReadyEvent event) {
        if (event.getApplicationContext() == context) {
            desktop.start();
        }
    }

    @EventListener
    void onClosed(ContextClosedEvent event) {
        if (event.getApplicationContext() == context) {
            desktop.close();
        }
    }
}
