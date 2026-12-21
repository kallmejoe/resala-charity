package com.resala.command;

/** COMMAND (like Head First's remote-control Command): an action wrapped in an object so it can be undone. */
public interface Command {

    void execute();

    void undo();

    /** Short text for the "Undo ..." button. */
    default String describe() {
        return getClass().getSimpleName().replace("Command", "");
    }

    /**
     * The admin page this command's undo arrow belongs to (e.g. "VOLUNTEERS"), or null when the
     * undo is not tied to a page. The page asks for this instead of guessing from describe() text.
     */
    default String scope() {
        return null;
    }
}
