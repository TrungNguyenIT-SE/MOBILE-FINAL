package com.tnbank.mobile.core.network;

import androidx.lifecycle.LiveData;

public interface NetworkMonitor {
    boolean isOnline();

    LiveData<Boolean> observeOnline();
}
