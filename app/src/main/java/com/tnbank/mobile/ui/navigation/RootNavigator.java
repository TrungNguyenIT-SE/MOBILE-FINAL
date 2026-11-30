package com.tnbank.mobile.ui.navigation;

import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.tnbank.mobile.R;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.domain.model.UserSession;

public final class RootNavigator {
    private RootNavigator() {
    }

    public static void routeSession(Fragment fragment, UserSession session) {
        int destination = R.id.loginFragment;
        if (session != null && session.isActive()) {
            if (session.getRole() == UserRole.CUSTOMER) destination = session.mustChangePassword()
                    ? R.id.firstLoginPasswordFragment : R.id.customerDashboardFragment;
            if (session.getRole() == UserRole.OFFICER) destination = R.id.officerDashboardFragment;
        }
        navigateRoot(fragment, destination);
    }

    public static boolean requireRole(Fragment fragment, UserRole requiredRole) {
        UserSession session = AppContainer.getAuthRepository().getCachedSession();
        if (session.isActive() && session.getRole() == requiredRole &&
                !(requiredRole == UserRole.CUSTOMER && session.mustChangePassword())) return true;
        routeSession(fragment, session);
        return false;
    }

    public static void navigateRoot(Fragment fragment, int destination) {
        if (!fragment.isAdded()) return;
        NavController controller = NavHostFragment.findNavController(fragment);
        if (controller.getCurrentDestination() != null
                && controller.getCurrentDestination().getId() == destination) return;
        NavOptions options = new NavOptions.Builder()
                .setPopUpTo(controller.getGraph().getStartDestinationId(), true)
                .build();
        controller.navigate(destination, null, options);
    }
}
