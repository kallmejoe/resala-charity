package com.resala.core;

// the database saves money in piastres
public final class Money {

    private Money() {}

    public static long toMinor(double pounds) {
        return Math.round(pounds * 100);
    }

    public static double fromMinor(long piastres) {
        return piastres / 100.0;
    }
}
