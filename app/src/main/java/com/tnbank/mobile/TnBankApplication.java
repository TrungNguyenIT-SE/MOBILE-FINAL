package com.tnbank.mobile;

import android.app.Application;

import com.tnbank.mobile.core.di.AppContainer;
import org.maplibre.android.MapLibre;

public final class TnBankApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        MapLibre.getInstance(this);
        AppContainer.initialize(this);
        AppContainer.getLogger().info("Application", "TNBANK started in " + BuildConfig.ENVIRONMENT);
    }
}
