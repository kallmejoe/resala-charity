package com.resala.command;

import java.util.Stack;

// runs commands and keeps them so we can undo the last one
public class CommandManager {

    private final Stack<Command> history = new Stack<>();

    public void run(Command cmd) {
        cmd.execute();
        history.push(cmd);
    }

    public String undo() {
        if (history.isEmpty()) {
            throw new IllegalStateException("Nothing to undo.");
        }
        Command last = history.pop();
        last.undo();
        return last.describe();
    }

    // called on login and logout, so no one undoes someone else's work
    public void clear() {
        history.clear();
    }

    public boolean canUndo() {
        return !history.isEmpty();
    }

    public String peek() {
        return history.isEmpty() ? null : history.peek().describe();
    }

    public String nextUndoScope() {
        return history.isEmpty() ? null : history.peek().scope();
    }
}
