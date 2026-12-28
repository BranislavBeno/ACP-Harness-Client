package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.PermissionOption;
import com.saach.agent.chat.api.PermissionPrompt;
import com.saach.agent.chat.api.PermissionQuestion;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Window;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Puts an agent's permission request to the person at the desktop, as a dialog with one
 * button per option the agent offered.
 *
 * <p>
 * Called on a client thread, which blocks until the person answers. When the turn ends
 * first, the client interrupts that thread: the dialog is taken down and the request
 * answered as canceled, as is closing the dialog.
 */
@NullMarked
public final class FxPermissionPrompt implements PermissionPrompt {

    private volatile Supplier<@Nullable Window> owner = () -> null;

    /** Told what was asked and what was answered (null for canceled). */
    private volatile BiConsumer<PermissionQuestion, @Nullable PermissionOption> decisions = (q, a) -> {};

    public void owner(Supplier<@Nullable Window> owner) {
        this.owner = owner;
    }

    public void onDecision(BiConsumer<PermissionQuestion, @Nullable PermissionOption> decisions) {
        this.decisions = decisions;
    }

    @Override
    public synchronized @Nullable PermissionOption ask(PermissionQuestion question) {
        List<PermissionOption> options = question.options();
        if (options.isEmpty() || Thread.currentThread().isInterrupted()) {
            return null;
        }
        CompletableFuture<@Nullable PermissionOption> answer = new CompletableFuture<>();
        String details = PermissionDetails.of(question);
        AtomicReference<@Nullable Dialog<@Nullable PermissionOption>> shown = new AtomicReference<>();
        Platform.runLater(() -> {
            if (answer.isDone()) {
                return;
            }
            Dialog<@Nullable PermissionOption> dialog = dialog(question, details, options);
            dialog.setOnHidden(event -> answer.complete(dialog.getResult()));
            shown.set(dialog);
            dialog.show();
        });
        PermissionOption chosen;
        try {
            chosen = answer.get();
        } catch (InterruptedException _) {
            answer.complete(null);
            Platform.runLater(() -> {
                Dialog<?> dialog = shown.get();
                if (dialog != null) {
                    dialog.close();
                }
            });
            Thread.currentThread().interrupt();
            chosen = null;
        } catch (ExecutionException _) {
            chosen = null;
        }
        decisions.accept(question, chosen);
        return chosen;
    }

    private Dialog<@Nullable PermissionOption> dialog(
            PermissionQuestion question, String details, List<PermissionOption> options) {
        Dialog<@Nullable PermissionOption> dialog = new Dialog<>();
        Window window = owner.get();
        if (window != null) {
            dialog.initOwner(window);
        }
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle("Permission request");
        dialog.setHeaderText("The agent wants to:");
        dialog.setResizable(true);
        dialog.getDialogPane().setContent(content(question, details));

        List<ButtonType> buttons = new ArrayList<>();
        for (PermissionOption option : options) {
            buttons.add(new ButtonType(
                    Texts.labelOf(option), Texts.allows(option) ? ButtonBar.ButtonData.YES : ButtonBar.ButtonData.NO));
        }
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(buttons);
        dialog.getDialogPane().getButtonTypes().add(cancel);
        // Only a one-off allow may answer to Enter; never a standing grant.
        for (int i = 0; i < buttons.size(); i++) {
            PermissionOption option = options.get(i);
            boolean once =
                    option.kind() != null && "allow_once".equals(option.kind().value());
            ((javafx.scene.control.Button) dialog.getDialogPane().lookupButton(buttons.get(i))).setDefaultButton(once);
        }
        dialog.setResultConverter(button -> {
            int index = buttons.indexOf(button);
            return index >= 0 ? options.get(index) : null;
        });
        return dialog;
    }

    /**
     * The full request, wrapped and scrollable: the agent's title, then the tool input,
     * which carries what the title leaves out (agents shorten long commands).
     */
    private static VBox content(PermissionQuestion question, String details) {
        String request = details.isBlank() ? question.describe() : question.describe() + "\n\n" + details;
        TextArea text = new TextArea(request);
        text.setEditable(false);
        text.setWrapText(true);
        text.setFocusTraversable(false);
        text.setPrefColumnCount(80);
        long rows = request.lines()
                .mapToLong(line -> Math.max(1, (line.length() + 79) / 80))
                .sum();
        text.setPrefRowCount(Math.clamp(rows + 1, 2, 20));
        text.setStyle("-fx-font-family: 'Consolas', monospace;");
        VBox.setVgrow(text, Priority.ALWAYS);

        List<String> facts = new ArrayList<>();
        if (question.kind() != null) {
            facts.add("Kind: " + question.kind().value().toLowerCase(Locale.ROOT));
        }
        if (question.toolName() != null && !question.toolName().equals(question.describe())) {
            facts.add("Tool: " + question.toolName());
        }
        VBox box = new VBox(8, text);
        if (!facts.isEmpty()) {
            box.getChildren().add(new Label(String.join("    ", facts)));
        }
        return box;
    }
}
