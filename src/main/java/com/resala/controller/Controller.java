package com.resala.controller;

import java.util.Map;

// mvc: the gui sends every action to a controller
public interface Controller {

    Object handle(String action, Map<String, Object> input);
}
