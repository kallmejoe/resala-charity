package com.resala.command;

// command pattern: an action we can undo
public interface Command {

    void execute();

    void undo();

    default String describe() {
        return getClass().getSimpleName().replace("Command", "");
    }

    // the admin page that shows the undo button for this command
    default String scope() {
        return null;
    }
}
