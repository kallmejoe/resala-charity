package com.resala.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

public class ConfigManager {
    private static ConfigManager instance;
    private final Properties props;

    private ConfigManager() {
        props = new Properties();

        InputStream in = null;
        try {
            in = ConfigManager.class.getResourceAsStream("/config.properties");
            if (in == null) {
                throw new IllegalStateException("config.properties not found on classpath");
            }
            props.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read config.properties", e);
        } finally {
            try { if (in != null) in.close(); } catch (IOException ignored) {}
        }
    }
    public static synchronized ConfigManager getInstance(){
        if (instance == null){
            instance = new ConfigManager();
        }
        return  instance;
    }
    public String get(String key){
        return  props.getProperty(key);
    }

    public String get(String key, String defaultValue) {
        String value = props.getProperty(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
