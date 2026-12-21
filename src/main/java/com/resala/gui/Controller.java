package com.resala.gui;

import java.util.Map;

/**
 * MVC + STRATEGY (Head First's ControllerInterface): the view hands every user action to its controller
 * through this interface, so the controller could be swapped without touching the view.
 */
public interface Controller {

    /** Runs one user action (e.g. "donate") with the values the user typed; returns the result, if any. */
    Object handle(String action, Map<String, Object> input);
}
