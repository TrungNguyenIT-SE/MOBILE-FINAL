package com.tnbank.mobile.core.logging;

public interface AppLogger {
    void debug(String tag, String message);

    void info(String tag, String message);

    void warning(String tag, String message);

    void error(String tag, String message, Throwable throwable);
}
