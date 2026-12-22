package com.resala.controller;

import com.resala.gui.ModelObserver;

import java.util.ArrayList;
import java.util.List;

// observer pattern: the controllers call this after a change, and the window redraws
public class ModelSubject {

    private final List<ModelObserver> observers = new ArrayList<>();

    public void registerObserver(ModelObserver o) {
        if (!observers.contains(o)) {
            observers.add(o);
        }
    }

    public void removeObserver(ModelObserver o) {
        observers.remove(o);
    }

    public void notifyObservers() {
        for (ModelObserver o : List.copyOf(observers)) {
            o.modelChanged();
        }
    }
}
