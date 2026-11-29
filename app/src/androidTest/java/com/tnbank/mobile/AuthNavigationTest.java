package com.tnbank.mobile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;

import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.firebase.auth.FirebaseAuth;
import com.tnbank.mobile.ui.MainActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public final class AuthNavigationTest {
    @Before
    public void signOut() {
        FirebaseAuth.getInstance().signOut();
    }

    @Test
    public void guestSeesLoginAfterSplashSessionCheck() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForDestination(scenario, R.id.loginFragment);
            AtomicReference<View> loginButton = new AtomicReference<>();
            scenario.onActivity(activity -> loginButton.set(activity.findViewById(R.id.loginButton)));
            assertNotNull(loginButton.get());
        }
    }

    @Test
    public void guestCannotOpenOfficerDestinationDirectly() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForDestination(scenario, R.id.loginFragment);
            scenario.onActivity(activity -> Navigation.findNavController(
                    activity,
                    R.id.nav_host_fragment
            ).navigate(R.id.officerDashboardFragment));
            waitForDestination(scenario, R.id.loginFragment);
        }
    }

    @Test
    public void guestCannotOpenSecurityDestinationsDirectly() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForDestination(scenario, R.id.loginFragment);
            scenario.onActivity(activity -> Navigation.findNavController(
                    activity, R.id.nav_host_fragment
            ).navigate(R.id.securityFragment));
            waitForDestination(scenario, R.id.loginFragment);
            scenario.onActivity(activity -> Navigation.findNavController(
                    activity, R.id.nav_host_fragment
            ).navigate(R.id.kycReviewFragment));
            waitForDestination(scenario, R.id.loginFragment);
        }
    }

    @Test
    public void guestCannotOpenAccountManagementDestinationsDirectly() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForDestination(scenario, R.id.loginFragment);
            scenario.onActivity(activity -> {
                Bundle arguments = new Bundle();
                arguments.putString("accountId", "forbidden-account");
                Navigation.findNavController(activity, R.id.nav_host_fragment)
                        .navigate(R.id.accountDetailFragment, arguments);
            });
            waitForDestination(scenario, R.id.loginFragment);
            scenario.onActivity(activity -> Navigation.findNavController(
                    activity, R.id.nav_host_fragment
            ).navigate(R.id.savingsPolicyFragment));
            waitForDestination(scenario, R.id.loginFragment);
        }
    }

    private static void waitForDestination(ActivityScenario<MainActivity> scenario, int expectedId) {
        AtomicInteger destination = new AtomicInteger(View.NO_ID);
        for (int attempt = 0; attempt < 50; attempt++) {
            scenario.onActivity(activity -> {
                NavController controller = Navigation.findNavController(activity, R.id.nav_host_fragment);
                if (controller.getCurrentDestination() != null) {
                    destination.set(controller.getCurrentDestination().getId());
                }
            });
            if (destination.get() == expectedId) break;
            SystemClock.sleep(100);
        }
        assertEquals(expectedId, destination.get());
    }
}
