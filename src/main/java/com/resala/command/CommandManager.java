package com.resala.command;

import java.util.Stack;

/** COMMAND invoker (like Head First's RemoteControl): runs commands and remembers them for undo. */
public class CommandManager {

    private final Stack<Command> history = new Stack<>();

    public void run(Command cmd) {
        cmd.execute();
        history.push(cmd);
    }

    /** Undoes the most recent command; returns what was undone. */
    public String undo() {
        if (history.isEmpty()) {
            throw new IllegalStateException("Nothing to undo.");
        }
        Command last = history.pop();
        last.undo();
        return last.describe();
    }

    public boolean canUndo() {
        return !history.isEmpty();
    }

    public String peek() {
        return history.isEmpty() ? null : history.peek().describe();
    }
}
