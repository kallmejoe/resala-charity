package com.resala.gui;

/** MVC + OBSERVER (Head First's DJ View): the model calls this after every change so the view can refresh. */
public interface ModelObserver {

    void modelChanged();
}
