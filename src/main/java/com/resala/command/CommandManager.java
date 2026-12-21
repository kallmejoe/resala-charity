package com.resala.command;

import java.util.ArrayDeque;
import java.util.Deque;

/** COMMAND invoker (like Head First's RemoteControl): runs commands and remembers them for undo. */
public class CommandManager {

    private final Deque<Command> history = new ArrayDeque<>();

    public void run(Command cmd) {
        cmd.execute();
        history.addLast(cmd);
    }

    /** Undoes the most recent command; returns what was undone. */
    public String undo() {
        if (history.isEmpty()) {
            throw new IllegalStateException("Nothing to undo.");
        }
        Command last = history.removeLast();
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

    public String peek() {
        Command last = history.peekLast();
        return last == null ? null : last.describe();
    }

    /** The page scope of the command that would be undone next, or null when there is none. */
    public String nextUndoScope() {
        Command last = history.peekLast();
        return last == null ? null : last.scope();
    }
}