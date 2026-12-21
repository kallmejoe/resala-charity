package com.resala.gui;

import java.util.Map;

// mvc: the gui sends every action here
public interface Controller {

    Object handle(String action, Map<String, Object> input);
}
