package com.resala.command;

// command pattern: an action we can undo
public interface Command {

    void execute();

    void undo();

    // the text on the undo button
    String describe();

    // the admin page that shows the undo button for this command, or null
    String scope();
}
