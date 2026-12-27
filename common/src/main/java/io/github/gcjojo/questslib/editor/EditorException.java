package io.github.gcjojo.questslib.editor;

import io.github.gcjojo.questslib.QuestsLib;
import lombok.Getter;

import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/** An error shown in the editor, with its HTTP status. */
@Getter
public final class EditorException extends RuntimeException {
    private final int status;

    public EditorException(int status, String message) {
        super(message);
        this.status = status;
    }

    /** Logs the unexpected errors. */
    static EditorException from(Throwable error) {
        Throwable cause = error;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException) && cause.getCause() != null) cause = cause.getCause();
        if (cause instanceof EditorException known) return known;
        if (cause instanceof IllegalArgumentException) return new EditorException(400, cause.getMessage());
        QuestsLib.printException("Quest editor request failed", cause);
        return new EditorException(500, cause.toString());
    }
}
