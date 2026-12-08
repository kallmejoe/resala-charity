package com.resala.command;

/** COMMAND (like Head First's remote-control Command): an action wrapped in an object so it can be undone. */
public interface Command {

    void execute();

    void undo();

    /** Short text for the "Undo ..." button. */
    default String describe() {
        return getClass().getSimpleName().replace("Command", "");
    }
}
