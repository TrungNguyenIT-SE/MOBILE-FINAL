package com.tnbank.mobile.ui;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.tnbank.mobile.databinding.ActivityMainBinding;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.di.AppContainer;

public final class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private boolean hasObservedNetwork;
    private boolean wasOffline;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        applySystemBarInsets(binding.getRoot());
        AppContainer.getNetworkMonitor().observeOnline().observe(this, this::renderConnectivity);
    }

    private void renderConnectivity(Boolean onlineValue) {
        boolean online = Boolean.TRUE.equals(onlineValue);
        binding.offlineBanner.setVisibility(online ? View.GONE : View.VISIBLE);
        if (hasObservedNetwork && online && wasOffline) {
            binding.getRoot().announceForAccessibility(getString(R.string.online_again));
        }
        if (hasObservedNetwork && !online && !wasOffline) {
            binding.offlineBanner.announceForAccessibility(getString(R.string.offline_banner));
        }
        hasObservedNetwork = true;
        wasOffline = !online;
    }

    private void applySystemBarInsets(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return windowInsets;
        });
    }

    @Override
    protected void onDestroy() {
        binding = null;
        super.onDestroy();
    }
}
