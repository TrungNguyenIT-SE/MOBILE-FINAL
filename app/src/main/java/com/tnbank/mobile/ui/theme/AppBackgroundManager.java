package com.tnbank.mobile.ui.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.tnbank.mobile.R;

public final class AppBackgroundManager {
    public static final int CLASSIC = 0;
    public static final int AURORA = 1;
    public static final int LOTUS = 2;
    private static final String PREFERENCES = "tnbank_appearance";
    private static final String KEY_BACKGROUND = "app_background";

    private AppBackgroundManager() { }

    public static int selected(Context context) {
        return preferences(context).getInt(KEY_BACKGROUND, CLASSIC);
    }

    public static void select(Context context, int value) {
        int safeValue = value >= CLASSIC && value <= LOTUS ? value : CLASSIC;
        preferences(context).edit().putInt(KEY_BACKGROUND, safeValue).apply();
    }

    public static void apply(Context context, View target) {
        target.setBackgroundResource(backgroundResource(selected(context)));
    }

    @DrawableRes
    public static int backgroundResource(int value) {
        if (value == AURORA) return R.drawable.bg_app_theme_aurora;
        if (value == LOTUS) return R.drawable.bg_app_theme_lotus;
        return R.drawable.bg_app_theme_classic;
    }

    @StringRes
    public static int labelResource(int value) {
        if (value == AURORA) return R.string.background_theme_aurora;
        if (value == LOTUS) return R.string.background_theme_lotus;
        return R.string.background_theme_classic;
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }
}
