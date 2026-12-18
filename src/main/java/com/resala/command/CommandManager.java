package com.resala.command;

import java.util.ArrayList;
import java.util.List;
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

    /** Forgets every command. Called at login and logout, so nobody can undo another person's work. */
    public void clear() {
        history.clear();
    }

    public boolean canUndo() {
        return !history.isEmpty();
    }

    /** What can be undone, newest first (the top of the stack comes first). */
    public List<String> describeAll() {
        List<String> all = new ArrayList<>();
        for (int i = history.size() - 1; i >= 0; i--) {
            all.add(history.get(i).describe());
        }
        return all;
    }

    public String peek() {
        return history.isEmpty() ? null : history.peek().describe();
    }
}
