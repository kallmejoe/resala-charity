package com.resala.core;

/** Converts between pounds (double, used by the models) and piastres (long, stored in the database). */
public final class Money {

    private Money() {}

    public static long toMinor(double pounds) {
        return Math.round(pounds * 100);
    }

    public static double fromMinor(long piastres) {
        return piastres / 100.0;
    }
}
