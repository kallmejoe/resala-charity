package com.resala.gui;

// observer pattern: the gui gets told when the data changes
public interface ModelObserver {

    void modelChanged();
}
