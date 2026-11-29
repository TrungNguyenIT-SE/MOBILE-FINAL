package com.tnbank.mobile;

import android.app.Application;

import com.tnbank.mobile.core.di.AppContainer;

public final class TnBankApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AppContainer.initialize(this);
        AppContainer.getLogger().info("Application", "TNBANK started in " + BuildConfig.ENVIRONMENT);
    }
}
