package com.tnbank.mobile.core.logging;

import android.util.Log;

import com.tnbank.mobile.BuildConfig;

public final class AndroidAppLogger implements AppLogger {
    private static final String PREFIX = "TNBANK/";

    @Override
    public void debug(String tag, String message) {
        if (BuildConfig.ENABLE_VERBOSE_LOGGING) {
            Log.d(PREFIX + tag, message);
        }
    }

    @Override
    public void info(String tag, String message) {
        if (BuildConfig.ENABLE_VERBOSE_LOGGING) {
            Log.i(PREFIX + tag, message);
        }
    }

    @Override
    public void warning(String tag, String message) {
        Log.w(PREFIX + tag, message);
    }

    @Override
    public void error(String tag, String message, Throwable throwable) {
        Log.e(PREFIX + tag, message, throwable);
    }
}
