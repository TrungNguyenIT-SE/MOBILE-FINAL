package com.tnbank.mobile.ui;

import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.content.res.Configuration;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.splashscreen.SplashScreen;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.tnbank.mobile.databinding.ActivityMainBinding;
import com.tnbank.mobile.R;
import com.tnbank.mobile.BuildConfig;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.domain.payment.PaymentReturnRules;
import com.tnbank.mobile.ui.theme.AppBackgroundManager;

public final class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private boolean hasObservedNetwork;
    private boolean wasOffline;
    private int topSystemInset;
    private int currentDestinationId = R.id.splashFragment;
    private boolean syncingBottomNavigation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        AppBackgroundManager.apply(this, binding.appRoot);

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        applySystemBarInsets(binding.getRoot());
        setupCustomerNavigation();
        handlePaymentReturn(getIntent());
        // Initialize CameraX while the user navigates the app. This does not open the camera
        // or request permission, but removes most provider startup work from the face dialog.
        ProcessCameraProvider.getInstance(getApplicationContext());
        AppContainer.getNetworkMonitor().observeOnline().observe(this, this::renderConnectivity);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handlePaymentReturn(intent);
    }

    private void handlePaymentReturn(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction()) || intent.getData() == null) return;
        String orderId = PaymentReturnRules.trustedOrderId(intent.getDataString(), BuildConfig.APP_LINK_HOST);
        if (orderId.isEmpty()) return;
        NavHostFragment host = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (host == null) return;
        host.getNavController().navigate(Uri.parse("tnbank://utilities/order/" + orderId));
        intent.setData(null);
    }

    private void setupCustomerNavigation() {
        NavHostFragment host = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (host == null) return;
        NavController controller = host.getNavController();
        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            if (syncingBottomNavigation) return true;
            int destination = destinationForMenu(item.getItemId());
            if (destination == 0) return false;
            if (controller.getCurrentDestination() != null
                    && controller.getCurrentDestination().getId() == destination) return true;
            if (destination == R.id.customerDashboardFragment
                    && controller.popBackStack(R.id.customerDashboardFragment, false)) return true;
            NavOptions options = new NavOptions.Builder()
                    .setLaunchSingleTop(true)
                    .setPopUpTo(R.id.customerDashboardFragment, false)
                    .build();
            controller.navigate(destination, null, options);
            return true;
        });
        controller.addOnDestinationChangedListener((ignored, destination, arguments) ->
                updateBottomNavigation(destination.getId()));
    }

    private int destinationForMenu(int itemId) {
        if (itemId == R.id.navigation_home) return R.id.customerDashboardFragment;
        if (itemId == R.id.navigation_accounts) return R.id.accountListFragment;
        if (itemId == R.id.navigation_payments) return R.id.utilitiesFragment;
        if (itemId == R.id.navigation_assistant) return R.id.chatFragment;
        if (itemId == R.id.navigation_profile) return R.id.customerProfileFragment;
        return 0;
    }

    private void updateBottomNavigation(int destinationId) {
        currentDestinationId = destinationId;
        int menuId = 0;
        if (destinationId == R.id.customerDashboardFragment) menuId = R.id.navigation_home;
        else if (destinationId == R.id.accountListFragment) menuId = R.id.navigation_accounts;
        else if (destinationId == R.id.utilitiesFragment
                || destinationId == R.id.billPaymentFragment
                || destinationId == R.id.mobileTopUpFragment
                || destinationId == R.id.flightBookingFragment
                || destinationId == R.id.movieBookingFragment
                || destinationId == R.id.hotelBookingFragment
                || destinationId == R.id.shoppingFragment
                || destinationId == R.id.utilityOrderResultFragment) menuId = R.id.navigation_payments;
        else if (destinationId == R.id.chatFragment) menuId = R.id.navigation_assistant;
        else if (destinationId == R.id.customerProfileFragment) menuId = R.id.navigation_profile;
        binding.bottomNavigation.setVisibility(menuId == 0 ? View.GONE : View.VISIBLE);
        if (menuId != 0 && binding.bottomNavigation.getSelectedItemId() != menuId) {
            syncingBottomNavigation = true;
            try {
                binding.bottomNavigation.setSelectedItemId(menuId);
            } finally {
                syncingBottomNavigation = false;
            }
        }
        applyDestinationInsets();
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
            topSystemInset = bars.top;
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            applyDestinationInsets();
            return windowInsets;
        });
    }

    private void applyDestinationInsets() {
        if (binding == null) return;
        boolean brandedEdgeToEdge = currentDestinationId == R.id.splashFragment
                || currentDestinationId == R.id.loginFragment;
        binding.navHostFragment.setPadding(0, brandedEdgeToEdge ? 0 : topSystemInset, 0, 0);
        int horizontal = Math.round(12 * getResources().getDisplayMetrics().density);
        int vertical = Math.round(10 * getResources().getDisplayMetrics().density);
        binding.offlineBanner.setPadding(horizontal, topSystemInset + vertical, horizontal, vertical);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), binding.getRoot());
        controller.setAppearanceLightStatusBars(!brandedEdgeToEdge && !night);
    }

    @Override
    protected void onDestroy() {
        binding = null;
        super.onDestroy();
    }
}
